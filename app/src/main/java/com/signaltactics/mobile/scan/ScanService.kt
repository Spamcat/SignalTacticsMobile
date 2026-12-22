package com.signaltactics.mobile.scan

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.pm.ServiceInfo
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.signaltactics.mobile.data.DeviceUi
import com.signaltactics.mobile.data.Event
import com.signaltactics.mobile.store.AppDatabase
import com.signaltactics.mobile.store.DeviceSnapshot
import com.signaltactics.mobile.store.DeviceStore
import com.signaltactics.mobile.store.HistoryDao
import com.signaltactics.mobile.store.HistoryEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap

/**
 * Process-wide handle to the running scan, so `MainActivity` (and later
 * `MainViewModel`) can read the [DeviceStore] flows without holding a
 * service reference. The service sets [store] on start and clears it on
 * destroy; before/after a run the flow accessors return empty flows.
 */
object ScanHolder {
    @Volatile
    var store: DeviceStore? = null

    private val _devices = MutableStateFlow<Map<String, DeviceUi>>(emptyMap())

    /** Devices keyed by address; stable flow, forwarded from the running store. */
    val devices: StateFlow<Map<String, DeviceUi>> = _devices.asStateFlow()

    private val _events = MutableSharedFlow<Event>(replay = 0, extraBufferCapacity = 64)

    /** State-transition events; stable flow, forwarded from the running store. */
    val events: SharedFlow<Event> = _events.asSharedFlow()

    /** True while a [ScanService] has published its store. */
    val isRunning: Boolean
        get() = store != null

    fun attach(store: DeviceStore) {
        this.store = store
    }

    fun detach(store: DeviceStore) {
        if (this.store === store) {
            this.store = null
            _devices.value = emptyMap()
        }
    }

    fun publish(devices: Map<String, DeviceUi>) {
        _devices.value = devices
    }

    fun publish(event: Event) {
        _events.tryEmit(event)
    }

    /** Calibrate [address] at 1 m from its current smoothed RSSI. */
    fun calibrate(address: String): Double? = store?.calibrate(address)

    /** Clear the 1 m calibration for [address]. */
    fun resetCalibration(address: String) = store?.resetCalibration(address)
}

/**
 * Foreground BLE scan: owns a [BleScanner] and a [DeviceStore], feeds every
 * advertisement into the store, and persists history through [HistoryDao] —
 * events immediately, one snapshot per device every [SNAPSHOT_INTERVAL_MS].
 *
 * The notification channel and the 3-arg `startForeground` with
 * [ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE] are required on
 * SDK 34+; Bluetooth scanning without the type is killed in the background.
 */
class ScanService : Service() {

    /** Explicit lifecycle: [NotStarted] -> [Running] -> [Destroyed]. */
    enum class LifecycleState { NotStarted, Running, Destroyed }

    /** Explicit watchdog verdict for one tick. */
    enum class WatchdogState { Healthy, Silent, PeriodicDue }

    internal var state: LifecycleState = LifecycleState.NotStarted

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var scanner: BleScanner? = null
    private var store: DeviceStore? = null

    /** Last wall-clock time a snapshot was written for each address. */
    private val lastSnapshotMs = ConcurrentHashMap<String, Long>()
    private val snapshotLock = Any()

    @Volatile
    private var lastAdvertisementMs: Long? = null

    @Volatile
    private var lastScanRestartMs: Long? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundService()
        if (state == LifecycleState.Running) return START_STICKY
        state = LifecycleState.Running
        lastAdvertisementMs = null
        lastScanRestartMs = null

        val db = AppDatabase.getInstance(applicationContext)
        val dao: HistoryDao = db.historyDao()
        val newStore = DeviceStore()
        store = newStore
        ScanHolder.attach(newStore)

        // Forward the store's device map to the UI (stable ScanHolder flow).
        scope.launch { newStore.devices.collect { ScanHolder.publish(it) } }

        // Events: persist immediately and forward to the UI.
        scope.launch {
            newStore.events.collect { event ->
                ScanHolder.publish(event)
                dao.insertEvent(
                    HistoryEvent(
                        ts = event.timestampMs,
                        address = event.address,
                        oldState = event.oldState,
                        newState = event.newState,
                    ),
                )
            }
        }

        // Periodic sweep: expire / Cast-silence via tick(), then snapshot
        // any device that is due (covers devices that stop advertising).
        scope.launch {
            while (isActive) {
                delay(SNAPSHOT_INTERVAL_MS)
                newStore.tick()
                flushDueSnapshots(newStore, dao)
            }
        }

        // Watchdog: legacy scan silently dies after ~5 min on HyperOS,
        // so restart the session on silence and periodically regardless.
        scope.launch {
            while (isActive) {
                delay(WATCHDOG_INTERVAL_MS)
                val now = System.currentTimeMillis()
                val watchdog = decideWatchdog(lastAdvertisementMs, lastScanRestartMs, now)
                if (watchdog != WatchdogState.Healthy) {
                    Log.w(TAG, "Restarting scan session (watchdog=$watchdog)")
                    scanner?.restart()
                    lastScanRestartMs = now
                }
            }
        }

        try {
            val newScanner = BleScanner.create(applicationContext)
            scanner = newScanner
            lastScanRestartMs = System.currentTimeMillis()
            scope.launch {
                newScanner.advertisements.collect { ad ->
                    lastAdvertisementMs = ad.timestampMs
                    newStore.onAdvertisement(ad)
                    val ui = newStore.devices.value[ad.address]
                    if (ui != null) trySnapshot(ui, dao)
                }
            }
            newScanner.start()
        } catch (e: Exception) {
            // Bluetooth off / unsupported: stay foreground (so a later
            // onStartCommand can retry) rather than crashing the service.
            Log.w(TAG, "BleScanner unavailable", e)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scanner?.stop()
        scanner = null
        val current = store
        store = null
        if (current != null) ScanHolder.detach(current)
        lastSnapshotMs.clear()
        lastAdvertisementMs = null
        lastScanRestartMs = null
        state = LifecycleState.Destroyed
        stopForeground(STOP_FOREGROUND_REMOVE)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "BLE scan",
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
    }

    private fun startForegroundService() {
        try {
            val notification = Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .setContentTitle("SignalTactics scanning")
                .setContentText("Scanning for BLE advertisements")
                .setOngoing(true)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: SecurityException) {
            // No BLE permission granted yet: do not crash, just stop.
            stopSelf()
        }
    }

    /** Write [ui] as a snapshot if none was written for its address in the last interval. */
    private suspend fun trySnapshot(ui: DeviceUi, dao: HistoryDao): Boolean {
        val snapshot = ui.toSnapshot() ?: return false
        val now = System.currentTimeMillis()
        synchronized(snapshotLock) {
            val last = lastSnapshotMs[ui.address]
            if (last != null && now - last < SNAPSHOT_INTERVAL_MS) return false
            lastSnapshotMs[ui.address] = now
        }
        dao.insertSnapshot(snapshot)
        return true
    }

    private suspend fun flushDueSnapshots(store: DeviceStore, dao: HistoryDao) {
        val current = store.devices.value
        lastSnapshotMs.keys.retainAll(current.keys)
        for (ui in current.values) {
            trySnapshot(ui, dao)
        }
    }

    private fun DeviceUi.toSnapshot(): DeviceSnapshot? {
        val rssi = smoothedRssi?.toInt() ?: return null
        return DeviceSnapshot(
            day = dayFor(lastSeenMs),
            address = address,
            name = name,
            type = type,
            state = state,
            rssi = rssi,
            ts = lastSeenMs,
        )
    }

    private fun dayFor(ts: Long): String =
        Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).toLocalDate().toString()

    companion object {
        const val TAG = "ScanService"
        const val CHANNEL_ID = "ble_scan"
        const val NOTIFICATION_ID = 1001
        const val SNAPSHOT_INTERVAL_MS = 30_000L
        const val WATCHDOG_INTERVAL_MS = 10_000L
        const val SILENCE_RESTART_MS = 20_000L
        const val PERIODIC_RESTART_MS = 120_000L

        /** Pure watchdog decision; null timestamps mean "never" (no 0L sentinel). */
        internal fun decideWatchdog(
            lastAdvertisementMs: Long?,
            lastScanRestartMs: Long?,
            nowMs: Long,
        ): WatchdogState = when {
            lastAdvertisementMs != null && nowMs - lastAdvertisementMs > SILENCE_RESTART_MS ->
                WatchdogState.Silent
            lastScanRestartMs == null || nowMs - lastScanRestartMs > PERIODIC_RESTART_MS ->
                WatchdogState.PeriodicDue
            else -> WatchdogState.Healthy
        }
    }
}
