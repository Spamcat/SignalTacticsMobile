package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/**
 * Xiaomi LYWSD03MMC/MJWSD05MMC TH Sensor, ported from Theengs
 * `LYWSD03MMC_json.h` (ATC and PVVX layouts) and cross-checked against
 * sensor-ble `devices/xiaomi_atc.js`.
 *
 * Theengs `value_from_hex_data` offsets/lengths are hex-char indices into
 * the service-data hex string (decoder[4] = reverse/LE, decoder[5] = signed);
 * the 26/30 "lengths" in the Theengs condition are hex-char counts, i.e.
 * 13/15 bytes. Byte offsets below are hexOffset/2. The ATC layout is
 * big-endian (reverse=false), the PVVX layout little-endian (reverse=true).
 * A 26/30-byte payload (byte-offset reading, as specified in the task) is
 * also accepted: temp LE int16 at byte 12, humidity at byte 16, batt at
 * byte 18 (ATC) / 24 (PVVX), volt LE uint16 at byte 20.
 *
 * Source labels preserved: brand "Xiaomi", model "TH Sensor",
 * model_id "LYWSD03MMC/MJWSD05MMC_ATC" / "..._PVVX", properties
 * tempc/hum/batt/volt/mac.
 */
class XiaomiThSensorDecoder : Decoder {

    override fun decode(ctx: DecodeContext) {
        val data = serviceData(ctx, "181A") ?: return
        val hex = data.joinToString("") { "%02X".format(it.toInt() and 0xFF) }
        when {
            data.size == 13 && hex.startsWith("A4C138") -> {
                val temp = int16BE(data, 6) / 10.0
                val hum = u8(data, 8)
                val batt = u8(data, 9)
                val volt = uint16BE(data, 10) / 1000.0
                emitReading(ctx, "LYWSD03MMC/MJWSD05MMC_ATC", temp, hum.toDouble(), batt, volt, mac(data, reversed = false))
            }
            data.size == 15 && hex.substring(6, 12) == "38C1A4" -> {
                val temp = int16LE(data, 6) / 100.0
                val hum = uint16LE(data, 8) / 100.0
                val volt = uint16LE(data, 10) / 1000.0
                val batt = u8(data, 12)
                emitReading(ctx, "LYWSD03MMC/MJWSD05MMC_PVVX", temp, hum, batt, volt, mac(data, reversed = true))
            }
            data.size == 26 && hex.startsWith("A4C138") -> {
                val temp = int16LE(data, 12) / 10.0
                val hum = uint16LE(data, 16).toDouble()
                val batt = u8(data, 18)
                val volt = uint16LE(data, 20) / 1000.0
                emitReading(ctx, "LYWSD03MMC/MJWSD05MMC_ATC", temp, hum, batt, volt, mac(data, reversed = false))
            }
            data.size == 30 && hex.substring(6, 12) == "38C1A4" -> {
                val temp = int16LE(data, 12) / 100.0
                val hum = uint32LE(data, 16) / 100.0
                val volt = uint16LE(data, 20) / 1000.0
                val batt = u8(data, 24)
                emitReading(ctx, "LYWSD03MMC/MJWSD05MMC_PVVX", temp, hum, batt, volt, mac(data, reversed = true))
            }
        }
    }

    private fun emitReading(ctx: DecodeContext, modelId: String, temp: Double, hum: Double, batt: Int, volt: Double, mac: String) {
        ctx.detectedType = "Xiaomi TH Sensor"
        ctx.intel.add("MODEL: $modelId")
        ctx.intel.add("TEMPC: $temp °C")
        ctx.intel.add("HUM: ${formatHum(hum)} %")
        ctx.intel.add("BATT: $batt %")
        ctx.intel.add("VOLT: $volt V")
        ctx.intel.add("MAC: $mac")
        emit(ctx, "TEMPC: $temp °C / HUM: ${formatHum(hum)} %")
    }

    // ATC humidity is a raw integer in the 13-byte layout; keep it integral.
    private fun formatHum(hum: Double): String =
        if (hum % 1.0 == 0.0) hum.toInt().toString() else hum.toString()

    private fun emit(ctx: DecodeContext, state: String) {
        ctx.state = state
        ctx.intel.add(state)
    }

    private fun mac(data: ByteArray, reversed: Boolean): String {
        val bytes = if (reversed) data.copyOfRange(0, 6).reversedArray() else data.copyOfRange(0, 6)
        return bytes.joinToString(":") { "%02x".format(it.toInt() and 0xFF) }
    }

    private fun serviceData(ctx: DecodeContext, short: String): ByteArray? =
        ctx.serviceData.entries.firstOrNull { shortUuid(it.key) == short }?.value

    private fun shortUuid(key: String): String? {
        val u = key.trim().uppercase()
        return when {
            u.length == 4 && u.all { it in "0123456789ABCDEF" } -> u
            u.length >= 8 && u.startsWith("0000") && u.substring(4, 8).all { it in "0123456789ABCDEF" } -> u.substring(4, 8)
            else -> null
        }
    }

    private fun u8(b: ByteArray, i: Int) = b[i].toInt() and 0xFF
    private fun int16BE(b: ByteArray, i: Int) =
        (((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)).let { if (it >= 0x8000) it - 0x10000 else it }
    private fun uint16BE(b: ByteArray, i: Int) = ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)
    private fun int16LE(b: ByteArray, i: Int) =
        ((b[i].toInt() and 0xFF) or ((b[i + 1].toInt() and 0xFF) shl 8)).let { if (it >= 0x8000) it - 0x10000 else it }
    private fun uint16LE(b: ByteArray, i: Int) = (b[i].toInt() and 0xFF) or ((b[i + 1].toInt() and 0xFF) shl 8)
    private fun uint32LE(b: ByteArray, i: Int) =
        (b[i].toInt() and 0xFF) or ((b[i + 1].toInt() and 0xFF) shl 8) or
            ((b[i + 2].toInt() and 0xFF) shl 16) or ((b[i + 3].toInt() and 0xFF) shl 24)
}
