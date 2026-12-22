package com.signaltactics.mobile.store

import com.signaltactics.mobile.data.Advertisement
import com.signaltactics.mobile.data.DecodeContext
import com.signaltactics.mobile.data.DeviceUi
import com.signaltactics.mobile.data.Event
import com.signaltactics.mobile.decode.AirthingsMonitorDecoder
import com.signaltactics.mobile.decode.AirPodsDecoder
import com.signaltactics.mobile.decode.AqaraDeviceDecoder
import com.signaltactics.mobile.decode.AugustLockDecoder
import com.signaltactics.mobile.decode.AppleContinuityDecoder
import com.signaltactics.mobile.decode.BthomeDecoder
import com.signaltactics.mobile.decode.TileTrackerDecoder
import com.signaltactics.mobile.decode.SamsungFindDecoder
import com.signaltactics.mobile.decode.SamsungApplianceDecoder
import com.signaltactics.mobile.decode.QuickShareDecoder
import com.signaltactics.mobile.decode.NintendoDeviceDecoder
import com.signaltactics.mobile.decode.MicrosoftSwiftPairDecoder
import com.signaltactics.mobile.decode.LeAudioDecoder
import com.signaltactics.mobile.decode.JblTuneLeDecoder
import com.signaltactics.mobile.decode.HomeByNameDecoder
import com.signaltactics.mobile.decode.HisenseTvRemoteDecoder
import com.signaltactics.mobile.decode.GoogleFcf1Decoder
import com.signaltactics.mobile.decode.DultTrackerDecoder
import com.signaltactics.mobile.decode.CarDigitalKeyDecoder
import com.signaltactics.mobile.decode.CarByNameDecoder
import com.signaltactics.mobile.decode.BowersWilkinsLeDecoder
import com.signaltactics.mobile.decode.BoseAudioDecoder
import com.signaltactics.mobile.decode.AudioByNameDecoder
import com.signaltactics.mobile.decode.CastDecoder
import com.signaltactics.mobile.decode.Clock
import com.signaltactics.mobile.decode.DanalockDecoder
import com.signaltactics.mobile.decode.DecoderRegistry
import com.signaltactics.mobile.decode.EaseeChargerDecoder
import com.signaltactics.mobile.decode.EpsonDeviceDecoder
import com.signaltactics.mobile.decode.FallbackDecoder
import com.signaltactics.mobile.decode.GoveeDeviceDecoder
import com.signaltactics.mobile.decode.GrundfosPumpDecoder
import com.signaltactics.mobile.decode.HaminaClipDecoder
import com.signaltactics.mobile.decode.HpPrinterDecoder
import com.signaltactics.mobile.decode.HusqvarnaDeviceDecoder
import com.signaltactics.mobile.decode.IBeaconDecoder
import com.signaltactics.mobile.decode.InnohomeDecoder
import com.signaltactics.mobile.decode.JabraHeadsetDecoder
import com.signaltactics.mobile.decode.KalmanFilter
import com.signaltactics.mobile.decode.LgTvDecoder
import com.signaltactics.mobile.decode.MitsubishiElectricDecoder
import com.signaltactics.mobile.decode.NespressoVertuoDecoder
import com.signaltactics.mobile.decode.ObdelevenDecoder
import com.signaltactics.mobile.decode.PhilipsHueDecoder
import com.signaltactics.mobile.decode.PlejdMeshDecoder
import com.signaltactics.mobile.decode.PhoneState
import com.signaltactics.mobile.decode.MiBandDecoder
import com.signaltactics.mobile.decode.QuestDecoder
import com.signaltactics.mobile.decode.RuuviTagDecoder
import com.signaltactics.mobile.decode.RuwidoRemoteDecoder
import com.signaltactics.mobile.decode.SamsungTvDecoder
import com.signaltactics.mobile.decode.TeltonikaGpsDecoder
import com.signaltactics.mobile.decode.TuyaSmartDecoder
import com.signaltactics.mobile.decode.VesyncDeviceDecoder
import com.signaltactics.mobile.decode.XiaomiThSensorDecoder
import com.signaltactics.mobile.decode.ZaptecChargerDecoder
import com.signaltactics.mobile.decode.calcDist
import com.signaltactics.mobile.decode.distanceFromRef
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** Explicit per-device lifecycle. [Active] = seen recently; [CastSilent]
 * = a Cast device silent past [DeviceStore.CAST_SILENCE_MS] (state falls
 * back to `UNKNOWN`); [Expired] = unseen past [DeviceStore.EXPIRY_MS]
 * (removed from the snapshot). */
enum class DeviceLifecycle { Active, CastSilent, Expired }

/**
 * Per-address decoded-device store: one [KalmanFilter] per address, sticky
 * decoded state (a packet without state bytes keeps the last state),
 * smoothed RSSI / distance, and state-transition events only.
 *
 * Cast devices that go silent for over [CAST_SILENCE_MS] fall back to
 * `UNKNOWN`; devices unseen for over [EXPIRY_MS] are dropped (a reappearing
 * device starts fresh, with no stale sticky state).
 *
 * Each packet is decoded through [DecoderRegistry] (Samsung, LG, Apple
 * Continuity, Quest, Cast, Fallback — in that order) followed by
 * [PhoneState] post-processing. The shared [PhoneState] instance is also
 * injected into the Apple decoder; its second application here is
 * idempotent for state, and [DeviceUi.tags] are de-duplicated.
 *
 * `lastSeenMs` is the packet's [Advertisement.timestampMs]; [tick] (driven
 * by [clock]) applies silence/expiry, and every packet also sweeps the
 * other tracked devices at its own timestamp.
 */
class DeviceStore(
    private val clock: Clock = Clock { System.currentTimeMillis() },
    registry: DecoderRegistry? = null,
    private val phoneState: PhoneState = PhoneState(),
) {
    /** Measured 1 m reference RSSI per address (calibration). Private:
     * only [calibrate] / [resetCalibration] mutate it. */
    private val calibration: MutableMap<String, Double> = mutableMapOf()
    private val registry: DecoderRegistry = registry ?: DecoderRegistry(
        listOf(
            SamsungTvDecoder(clock),
            LgTvDecoder(),
            AppleContinuityDecoder(phoneState),
            QuestDecoder(),
            CastDecoder(),
            RuuviTagDecoder(),
            AirthingsMonitorDecoder(),
            TeltonikaGpsDecoder(),
            ZaptecChargerDecoder(),
            EaseeChargerDecoder(),
            PlejdMeshDecoder(),
            AugustLockDecoder(),
            DanalockDecoder(),
            MitsubishiElectricDecoder(),
            InnohomeDecoder(),
            VesyncDeviceDecoder(),
            GrundfosPumpDecoder(),
            HusqvarnaDeviceDecoder(),
            RuwidoRemoteDecoder(),
            ObdelevenDecoder(),
            HpPrinterDecoder(),
            EpsonDeviceDecoder(),
            NespressoVertuoDecoder(),
            TuyaSmartDecoder(),
            JabraHeadsetDecoder(),
            HaminaClipDecoder(),
            PhilipsHueDecoder(),
            AqaraDeviceDecoder(),
            GoveeDeviceDecoder(),
            MicrosoftSwiftPairDecoder(),
            TileTrackerDecoder(),
            BoseAudioDecoder(),
            JblTuneLeDecoder(),
            BowersWilkinsLeDecoder(),
            HisenseTvRemoteDecoder(),
            SamsungApplianceDecoder(),
            SamsungFindDecoder(),
            GoogleFcf1Decoder(),
            QuickShareDecoder(),
            NintendoDeviceDecoder(),
            LeAudioDecoder(),
            AudioByNameDecoder(),
            CarByNameDecoder(),
            HomeByNameDecoder(),
            DultTrackerDecoder(),
            CarDigitalKeyDecoder(),
            XiaomiThSensorDecoder(),
            MiBandDecoder(),
            IBeaconDecoder(),
            AirPodsDecoder(),
            BthomeDecoder(),
            FallbackDecoder(),
        ),
    )

    private val tracked = LinkedHashMap<String, Tracked>()

    private val _devices = MutableStateFlow<Map<String, DeviceUi>>(emptyMap())
    /** Current snapshot, keyed by address. */
    val devices: StateFlow<Map<String, DeviceUi>> = _devices.asStateFlow()

    private val _lifecycles = MutableStateFlow<Map<String, DeviceLifecycle>>(emptyMap())
    /** Lifecycle per address (kept after expiry, as [DeviceLifecycle.Expired]). */
    val lifecycles: StateFlow<Map<String, DeviceLifecycle>> = _lifecycles.asStateFlow()
    private val lastLifecycle = LinkedHashMap<String, DeviceLifecycle>()
    /** Lifecycle of [address], or null if never seen. */
    fun lifecycle(address: String): DeviceLifecycle? = lastLifecycle[address]

    private val _events = MutableSharedFlow<Event>(replay = 0, extraBufferCapacity = 64)
    /** Emitted only when a device's state actually changes. */
    val events: SharedFlow<Event> = _events.asSharedFlow()

    fun onAdvertisement(ad: Advertisement) {
        val ctx = DecodeContext.from(ad)
        registry.runAll(ctx)
        phoneState.applyTo(ctx)

        val previous = tracked[ad.address]
        // Typed sticky state: a packet with state replaces it, a state-less
        // packet preserves it (and the lifecycle / Cast flag).
        val stickyState = ctx.state ?: previous?.stickyState
        val state = stickyState
        val isCast = if (ctx.state != null) ctx.state == CAST_AWAKE_STATE
            else previous?.isCast ?: false
        val lifecycle = if (ctx.state != null) DeviceLifecycle.Active
            else previous?.lifecycle ?: DeviceLifecycle.Active
        // A state-less packet runs only Fallback, whose generic types
        // (e.g. "Smart TV / STB") must not downgrade a specific type
        // already decoded; a specific new type still upgrades a generic.
        val type = when {
            ctx.detectedType == null -> previous?.ui?.type
            previous != null && ctx.detectedType in GENERIC_TYPES &&
                previous.ui.type !in GENERIC_TYPES -> previous.ui.type
            else -> ctx.detectedType
        }
        val name = ad.name ?: previous?.ui?.name
        val filter = previous?.filter ?: KalmanFilter()
        val smoothed = filter.update(ad.rssi.toDouble())

        val ui = DeviceUi(
            address = ad.address,
            name = name,
            type = type,
            state = state,
            stateKind = stateKind(state),
            tags = ctx.intel.distinct(),
            smoothedRssi = smoothed,
            distanceM = calibration[ad.address]?.let { distanceFromRef(smoothed, it) }
                ?: calcDist(ad.rssi, ad.txPower),
            calibratedRefRssi = calibration[ad.address],
            lastSeenMs = ad.timestampMs,
            seenCount = (previous?.ui?.seenCount ?: 0) + 1,
            vendor = ctx.vendor,
            txPower = ad.txPower,
            manufacturerHex = ad.manufacturerData.entries.associate { (id, bytes) ->
                id to bytes.joinToString("") { "%02X".format(it.toInt() and 0xFF) }
            },
        )
        tracked[ad.address] = Tracked(filter, ui, lifecycle, isCast, stickyState)

        if (state != null && state != previous?.stickyState) {
            _events.tryEmit(
                Event(
                    timestampMs = ad.timestampMs,
                    address = ad.address,
                    deviceName = name,
                    oldState = previous?.stickyState,
                    newState = state,
                ),
            )
        }

        sweep(ad.timestampMs)
        publish()
    }

    /** Record the device's current smoothed RSSI as its 1 m reference. */
    fun calibrate(address: String): Double? {
        val rssi = tracked[address]?.ui?.smoothedRssi ?: return null
        calibration[address] = rssi
        val ui = tracked[address]?.ui ?: return rssi
        tracked[address] = tracked[address]!!.copy(
            ui = ui.copy(distanceM = distanceFromRef(rssi, rssi), calibratedRefRssi = rssi),
        )
        publish()
        return rssi
    }

    /** Clear the 1 m calibration for [address], falling back to txPower/default distance. */
    fun resetCalibration(address: String) {
        if (calibration.remove(address) == null) return
        val ui = tracked[address]?.ui ?: return
        val distance = ui.smoothedRssi?.let { calcDist(it.toInt(), ui.txPower) }
        tracked[address] = tracked[address]!!.copy(
            ui = ui.copy(distanceM = distance, calibratedRefRssi = null),
        )
        publish()
    }

    /** Apply Cast-silence and expiry at [Clock.nowMs] (e.g. from a timer / UI loop). */
    fun tick() {
        sweep(clock.nowMs())
        publish()
    }

    private fun sweep(nowMs: Long) {
        val iterator = tracked.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val trackedEntry = entry.value
            val ui = trackedEntry.ui
            val ageMs = nowMs - ui.lastSeenMs
            // Silence check first: a Cast device past EXPIRY_MS becomes
            // CastSilent in this sweep and Expired only on the next one.
            when {
                trackedEntry.lifecycle == DeviceLifecycle.Active && trackedEntry.isCast &&
                    ageMs > CAST_SILENCE_MS -> {
                    tracked[entry.key] = trackedEntry.copy(
                        ui = ui.copy(state = CAST_SILENT_STATE, stateKind = stateKind(CAST_SILENT_STATE)),
                        lifecycle = DeviceLifecycle.CastSilent,
                        stickyState = CAST_SILENT_STATE,
                    )
                    _events.tryEmit(
                        Event(
                            timestampMs = nowMs,
                            address = entry.key,
                            deviceName = ui.name,
                            oldState = trackedEntry.stickyState,
                            newState = CAST_SILENT_STATE,
                        ),
                    )
                }
                ageMs > EXPIRY_MS -> {
                    lastLifecycle[entry.key] = DeviceLifecycle.Expired
                    iterator.remove()
                }
            }
        }
    }

    private fun publish() {
        _devices.value = tracked.values.map { it.ui }.associateBy { it.address }
        tracked.forEach { (address, entry) -> lastLifecycle[address] = entry.lifecycle }
        _lifecycles.value = lastLifecycle.toMap()
    }

    private data class Tracked(
        val filter: KalmanFilter,
        val ui: DeviceUi,
        val lifecycle: DeviceLifecycle,
        /** Typed Cast flag (set from the decoded state at ingestion, not re-derived in sweep). */
        val isCast: Boolean,
        /** Typed sticky state: the last state-bearing packet's state, preserved across state-less packets. */
        val stickyState: String?,
    )

    companion object {
        const val CAST_SILENCE_MS = 60_000L
        const val EXPIRY_MS = 120_000L
        const val CAST_AWAKE_STATE = "STATUS: AWAKE / CAST READY"
        const val CAST_SILENT_STATE = "UNKNOWN"

        /** FallbackDecoder outputs that carry no family-specific signal. */
        private val GENERIC_TYPES = setOf(
            "Smart TV / STB", "Unknown BLE Device", "Generic BLE Device",
            "Google Nest / Chromecast", "Google Beacon", "Google Fast Pair Device",
            "Meta Quest / Meta Device", "Quick Share Device (Android / Nearby)",
        )

        /** Coarse UI colour bucket for a decoded state, or null if unrecognised. */
        fun stateKind(state: String?): String? = when {
            state == null -> null
            "UNKNOWN" in state -> "UNKNOWN"
            "OFFLINE BEACON" in state -> "FINDMY"
            "STANDBY" in state || "ART MODE" in state -> "STANDBY"
            "OFF WRIST" in state || "SCREEN OFF" in state || "DEEP SLEEP" in state -> "OFF"
            "IDLE" in state -> "IDLE"
            "ON" in state || "ACTIVE" in state || "AWAKE" in state || "UNLOCKED" in state -> "ON"
            "LOCKED" in state -> "OFF"
            else -> null
        }
    }
}
