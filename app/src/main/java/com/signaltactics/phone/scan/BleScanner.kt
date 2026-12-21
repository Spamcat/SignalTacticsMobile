package com.signaltactics.phone.scan

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import com.signaltactics.phone.data.Advertisement
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Wraps [BluetoothLeScanner] and republishes each scan result as an
 * [Advertisement]. Verified on-device only (task 23): Android BLE types
 * are not available to JVM unit tests.
 */
class BleScanner(
    private val scanner: BluetoothLeScanner,
) {
    private val _advertisements = MutableSharedFlow<Advertisement>(
        replay = 0,
        extraBufferCapacity = 64,
    )

    /** Every parsed advertisement, in arrival order. */
    val advertisements: SharedFlow<Advertisement> = _advertisements.asSharedFlow()

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            _advertisements.tryEmit(fromScanResult(result))
        }
    }

    @Volatile
    private var scanning = false

    fun start() {
        if (scanning) return
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setMatchMode(ScanSettings.MATCH_MODE_AGGRESSIVE)
            .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
            .build()
        scanner.startScan(null, settings, callback)
        scanning = true
    }

    fun stop() {
        if (!scanning) return
        scanner.stopScan(callback)
        scanning = false
    }

    companion object {
        fun create(context: Context): BleScanner {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            val adapter: BluetoothAdapter = manager.adapter
            val scanner = adapter.getBluetoothLeScanner()
                ?: error("BluetoothLeScanner unavailable (Bluetooth off or unsupported)")
            return BleScanner(scanner)
        }

        /** Parse one [ScanResult]; a null [ScanResult.scanRecord] yields an empty payload. */
        fun fromScanResult(result: ScanResult): Advertisement {
            val record = result.scanRecord
            val manufacturerData: Map<Int, ByteArray> = record?.manufacturerSpecificData?.let { sparse ->
                (0 until sparse.size()).associate { i ->
                    sparse.keyAt(i) to sparse.valueAt(i).copyOf()
                }
            } ?: emptyMap()
            val serviceUuids: List<String> =
                record?.serviceUuids?.map { it.uuid.toString() } ?: emptyList()
            val serviceData: Map<String, ByteArray> = record?.serviceData?.entries
                ?.associate { (uuid, data) -> uuid.uuid.toString() to data.copyOf() }
                ?: emptyMap()
            return Advertisement(
                address = result.device.address,
                name = record?.deviceName ?: result.device.name,
                rssi = result.rssi,
                txPower = record?.txPowerLevel?.takeIf { it != Integer.MIN_VALUE },
                manufacturerData = manufacturerData,
                serviceUuids = serviceUuids,
                serviceData = serviceData,
                timestampMs = System.currentTimeMillis(),
            )
        }
    }
}
