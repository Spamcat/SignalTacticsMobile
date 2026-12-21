package com.signaltactics.phone.scan

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanRecord
import android.content.Context
import com.signaltactics.phone.data.Advertisement
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Passive BLE scan via the legacy [BluetoothAdapter.startLeScan] API.
 *
 * The modern [android.bluetooth.le.BluetoothLeScanner.startScan] path
 * delivered zero results on the Xiaomi HyperOS 2 / Android 16 test device
 * despite an active scan (stack log: "Skipping client: matches=false" for
 * every advertisement, "Total number of results: 0"), with null and empty
 * filter lists alike. Legacy scan has no filter-matching layer, so there
 * is nothing for the vendor stack to drop. [ScanRecord] still carries
 * manufacturer/service data and txPowerLevel, so decoders are unaffected.
 */
class BleScanner(
    private val adapter: BluetoothAdapter,
) {
    private val _advertisements = MutableSharedFlow<Advertisement>(
        replay = 0,
        extraBufferCapacity = 64,
    )

    /** Every parsed advertisement, in arrival order. */
    val advertisements: SharedFlow<Advertisement> = _advertisements.asSharedFlow()

    private val callback = BluetoothAdapter.LeScanCallback { device, rssi, recordBytes ->
        val record = ScanRecord.parseFromBytes(recordBytes)
        android.util.Log.d("ST-DEBUG", "onLeScanResult ${device.address} rssi=$rssi")
        _advertisements.tryEmit(fromLeScan(device, record, rssi))
    }

    @Volatile
    private var scanning = false

    fun start() {
        if (scanning) return
        if (!adapter.isEnabled) error("Bluetooth off")
        adapter.startLeScan(callback)
        android.util.Log.d("ST-DEBUG", "startLeScan called")
        scanning = true
    }

    fun stop() {
        if (!scanning) return
        adapter.stopLeScan(callback)
        scanning = false
    }

    companion object {
        fun create(context: Context): BleScanner {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            return BleScanner(manager.adapter)
        }

        /** Parse one legacy scan result; a null [ScanRecord] yields an empty payload. */
        fun fromLeScan(device: BluetoothDevice, record: ScanRecord?, rssi: Int): Advertisement {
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
                address = device.address,
                name = record?.deviceName ?: device.name,
                rssi = rssi,
                txPower = record?.txPowerLevel?.takeIf { it != Integer.MIN_VALUE },
                manufacturerData = manufacturerData,
                serviceUuids = serviceUuids,
                serviceData = serviceData,
                timestampMs = System.currentTimeMillis(),
            )
        }
    }
}
