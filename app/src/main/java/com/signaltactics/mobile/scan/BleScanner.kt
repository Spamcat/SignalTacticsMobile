package com.signaltactics.mobile.scan

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanRecord
import android.content.Context
import com.signaltactics.mobile.data.Advertisement
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Minimal legacy-scan surface, so [BleScanner] can be unit-tested without a real adapter. */
interface LeScanAdapter {
    val isEnabled: Boolean
    fun startLeScan(callback: BluetoothAdapter.LeScanCallback): Boolean
    fun stopLeScan(callback: BluetoothAdapter.LeScanCallback)
}

private class BluetoothLeScanAdapter(private val adapter: BluetoothAdapter) : LeScanAdapter {
    override val isEnabled: Boolean get() = adapter.isEnabled
    override fun startLeScan(callback: BluetoothAdapter.LeScanCallback): Boolean = adapter.startLeScan(callback)
    override fun stopLeScan(callback: BluetoothAdapter.LeScanCallback) = adapter.stopLeScan(callback)
}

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
    private val adapter: LeScanAdapter,
) {
    private val _advertisements = MutableSharedFlow<Advertisement>(
        replay = 0,
        extraBufferCapacity = 64,
    )

    /** Every parsed advertisement, in arrival order. */
    val advertisements: SharedFlow<Advertisement> = _advertisements.asSharedFlow()

    private val callback = BluetoothAdapter.LeScanCallback { device, rssi, recordBytes ->
        onResult(device.address, recordBytes, rssi, System.currentTimeMillis())
    }

    @Volatile
    private var scanning = false

    @Volatile
    private var _lastResultMs: Long? = null

    /** Timestamp of the most recent scan callback, or null if none has arrived. */
    val lastResultMs: Long?
        get() = _lastResultMs

    val isScanning: Boolean
        get() = scanning

    /** Start scanning; returns true only if the adapter actually started a scan. */
    fun start(): Boolean {
        if (scanning) return true
        if (!adapter.isEnabled) return false
        scanning = adapter.startLeScan(callback)
        return scanning
    }

    fun stop() {
        if (!scanning) return
        adapter.stopLeScan(callback)
        scanning = false
    }

    /** Restart the scan session (legacy scan silently dies after ~5 min on HyperOS). */
    fun restart() {
        stop()
        start()
    }

    /** Record one callback result: stamp [lastResultMs] and forward the parsed advertisement. */
    internal fun onResult(address: String, recordBytes: ByteArray, rssi: Int, timestampMs: Long) {
        _lastResultMs = timestampMs
        _advertisements.tryEmit(fromLeScanAddress(address, recordBytes, rssi, timestampMs))
    }

    companion object {
        fun create(context: Context): BleScanner {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            return BleScanner(BluetoothLeScanAdapter(manager.adapter))
        }

        fun fromLeScanAddress(
            address: String,
            recordBytes: ByteArray,
            rssi: Int,
            timestampMs: Long = System.currentTimeMillis(),
        ): Advertisement {
            val parsed = parseAdStructures(recordBytes)
            return Advertisement(
                address = address,
                name = parsed.name,
                rssi = rssi,
                txPower = parsed.txPower,
                manufacturerData = parsed.manufacturerData,
                serviceUuids = parsed.serviceUuids,
                serviceData = parsed.serviceData,
                timestampMs = timestampMs,
            )
        }

        /** Parse one legacy scan result's raw AD bytes. */
        fun fromLeScan(
            device: BluetoothDevice,
            recordBytes: ByteArray,
            rssi: Int,
            timestampMs: Long = System.currentTimeMillis(),
        ): Advertisement {
            val parsed = parseAdStructures(recordBytes)
            val manufacturerData: Map<Int, ByteArray> = parsed.manufacturerData
            val serviceUuids: List<String> = parsed.serviceUuids
            val serviceData: Map<String, ByteArray> = parsed.serviceData
            return Advertisement(
                address = device.address,
                name = parsed.name ?: device.name,
                rssi = rssi,
                txPower = parsed.txPower,
                manufacturerData = manufacturerData,
                serviceUuids = serviceUuids,
                serviceData = serviceData,
                timestampMs = timestampMs,
            )
        }

        internal data class Parsed(
            val name: String?,
            val txPower: Int?,
            val manufacturerData: Map<Int, ByteArray>,
            val serviceUuids: List<String>,
            val serviceData: Map<String, ByteArray>,
        )

        /** Walk length-prefixed AD structures; malformed tails are dropped. */
        internal fun parseAdStructures(bytes: ByteArray): Parsed {
            var name: String? = null
            var txPower: Int? = null
            val manufacturer = linkedMapOf<Int, ByteArray>()
            val uuids = mutableListOf<String>()
            val serviceData = linkedMapOf<String, ByteArray>()
            var i = 0
            while (i + 1 < bytes.size) {
                val len = bytes[i].toInt() and 0xFF
                if (len == 0 || i + 1 + len > bytes.size) break
                val type = bytes[i + 1].toInt() and 0xFF
                val payload = bytes.copyOfRange(i + 2, i + 1 + len)
                when (type) {
                    0x08, 0x09 -> name = String(payload, Charsets.UTF_8)
                    0x0A -> if (payload.isNotEmpty()) txPower = payload[0].toInt()
                    0xFF -> if (payload.size >= 2) {
                        manufacturer[payload[1].toInt() and 0xFF shl 8 or (payload[0].toInt() and 0xFF)] =
                            payload.copyOfRange(2, payload.size)
                    }
                    0x02, 0x03 -> uuids += parseUuids(payload, 2)
                    0x06 -> uuids += parseUuids(payload, 4)
                    0x07 -> uuids += parseUuids(payload, 16)
                    0x16 -> if (payload.size >= 2) {
                        serviceData[formatUuid(payload[0].toInt() and 0xFF, payload[1].toInt() and 0xFF)] =
                            payload.copyOfRange(2, payload.size)
                    }
                    0x20 -> if (payload.size >= 16) {
                        serviceData[parseUuids(payload.copyOfRange(0, 16), 16).single()] =
                            payload.copyOfRange(16, payload.size)
                    }
                }
                i += 1 + len
            }
            return Parsed(name, txPower, manufacturer, uuids, serviceData)
        }

        private fun parseUuids(payload: ByteArray, unitBytes: Int): List<String> =
            (0 until payload.size / unitBytes).map { idx ->
                val unit = payload.copyOfRange(idx * unitBytes, (idx + 1) * unitBytes)
                if (unitBytes == 2) {
                    formatUuid(unit[0].toInt() and 0xFF, unit[1].toInt() and 0xFF)
                } else if (unitBytes == 4) {
                    // 32-bit UUID: little-endian bytes, first group is the value.
                    val hex = unit.reversed().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
                    "${hex}-0000-1000-8000-00805f9b34fb"
                } else {
                    // 128-bit UUIDs arrive little-endian; reverse byte order for display.
                    val hex = unit.reversed().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
                    "${hex.substring(0, 8)}-${hex.substring(8, 12)}-" +
                        "${hex.substring(12, 16)}-${hex.substring(16, 20)}-" +
                        hex.substring(20)
                }
            }

        private fun formatUuid(lo: Int, hi: Int): String =
            String.format("0000%04x-0000-1000-8000-00805f9b34fb", lo or (hi shl 8))
    }
}
