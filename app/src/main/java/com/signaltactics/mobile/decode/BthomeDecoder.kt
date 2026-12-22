package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/**
 * BTHome v2, ported from sensor-ble `devices/bthome.js` (`decodeBTHome`,
 * service UUID "fcd2"). Header byte: bit 0 = encrypted (unsupported),
 * bits 5-7 = version (must be 2), bit 1 = MAC included (6 bytes,
 * reversed). Then variable datapoints: id byte followed by a
 * little-endian value of the documented size.
 *
 * Common datapoints (sensor-ble definitions, verified against its tests):
 * 0x01 battery uint8 %; 0x02 temperature int16 LE /100 °C;
 * 0x03 humidity uint16 LE /100 %; 0x04 pressure uint24 LE /100 hPa;
 * 0x0A energy uint24 LE /1000 kWh (not pressure — pressure is 0x04);
 * 0x0C voltage uint16 LE /1000 V; 0x05 illuminance uint24 LE /100 lux;
 * 0x12 co2 uint16 LE ppm; 0x10 power binary; 0x00 packetId uint8.
 * Also ported: 0x3A button, 0x3C dimmer, 0x53 text, 0x54 raw,
 * 0x50 timestamp, 0xF0 devicetype, 0xF1 fwversion4, 0xF2 fwversion3.
 * Unknown ids stop the scan, keeping earlier values (source returns {}).
 */
class BthomeDecoder : Decoder {

    override fun decode(ctx: DecodeContext) {
        val data = serviceData(ctx, "FCD2") ?: return
        if (data.size < 4) return
        if ((data[0].toInt() and 0x01) != 0) return // encrypted
        if (((data[0].toInt() and 0xE0) shr 5) != 2) return // not BTHome v2
        var offset = 1
        val values = mutableListOf<String>()
        if ((data[0].toInt() and 0x02) != 0) { // MAC included
            if (data.size < 7) return
            val mac = data.copyOfRange(1, 7).reversedArray()
            values.add("macAddress: " + mac.joinToString(":") { "%02x".format(it.toInt() and 0xFF) })
            offset = 7
        }
        while (offset < data.size) {
            val id = data[offset].toInt() and 0xFF
            val remaining = data.size - offset - 1
            when (id) {
                0x00 -> if (remaining >= 1) { values.add("packetId: ${u8(data, offset + 1)}"); offset += 2 } else break
                0x01 -> if (remaining >= 1) { values.add("battery_percent: ${u8(data, offset + 1)}"); offset += 2 } else break
                0x02 -> if (remaining >= 2) { values.add("temperature_C: ${int16LE(data, offset + 1) / 100.0}"); offset += 3 } else break
                0x03 -> if (remaining >= 2) { values.add("humidity_percent: ${uint16LE(data, offset + 1) / 100.0}"); offset += 3 } else break
                0x04 -> if (remaining >= 3) { values.add("pressure_hPa: ${uint24LE(data, offset + 1) / 100.0}"); offset += 4 } else break
                0x0A -> if (remaining >= 3) { values.add("energy_kWh: ${uint24LE(data, offset + 1) / 1000.0}"); offset += 4 } else break
                0x0C -> if (remaining >= 2) { values.add("voltage_V: ${uint16LE(data, offset + 1) / 1000.0}"); offset += 3 } else break
                0x05 -> if (remaining >= 3) { values.add("illuminance_lux: ${uint24LE(data, offset + 1) / 100.0}"); offset += 4 } else break
                0x12 -> if (remaining >= 2) { values.add("co2_ppm: ${uint16LE(data, offset + 1)}"); offset += 3 } else break
                0x10 -> if (remaining >= 1) { values.add("power: ${u8(data, offset + 1) == 0x01}"); offset += 2 } else break
                0x3A -> if (remaining >= 1) {
                    val event = BUTTON_EVENTS[u8(data, offset + 1)]
                    if (event != null) values.add("button: $event")
                    offset += 2
                } else break
                0x3C -> if (remaining >= 2) {
                    val event = when (u8(data, offset + 1)) { 1 -> "RotateLeft"; 2 -> "RotateRight"; else -> null }
                    if (event != null) values.add("dimmer$event: ${u8(data, offset + 2)}")
                    offset += 3
                } else break
                0x50 -> if (remaining >= 4) { values.add("timestamp: ${uint32LE(data, offset + 1)}"); offset += 5 } else break
                0x53 -> {
                    if (remaining < 1) break
                    val len = u8(data, offset + 1)
                    if (remaining < 1 + len) break
                    values.add("text: " + String(data.copyOfRange(offset + 2, offset + 2 + len), Charsets.UTF_8))
                    offset += 2 + len
                }
                0x54 -> {
                    if (remaining < 1) break
                    val len = u8(data, offset + 1)
                    if (remaining < 1 + len) break
                    values.add("raw: " + data.copyOfRange(offset + 2, offset + 2 + len)
                        .joinToString("") { "%02x".format(it.toInt() and 0xFF) })
                    offset += 2 + len
                }
                0xF0 -> if (remaining >= 2) { values.add("devicetype: ${uint16LE(data, offset + 1)}"); offset += 3 } else break
                0xF1 -> if (remaining >= 4) {
                    values.add("fwversion4: ${u8(data, offset + 4)}.${u8(data, offset + 3)}.${u8(data, offset + 2)}.${u8(data, offset + 1)}")
                    offset += 5
                } else break
                0xF2 -> if (remaining >= 3) {
                    values.add("fwversion3: ${u8(data, offset + 3)}.${u8(data, offset + 2)}.${u8(data, offset + 1)}")
                    offset += 4
                } else break
                else -> break // unknown datapoint: stop, keep earlier values
            }
        }
        if (values.isEmpty()) return
        ctx.detectedType = "BTHome Sensor"
        ctx.intel.addAll(values)
        emit(ctx, "BTHOME: " + values.joinToString(", "))
    }

    private fun emit(ctx: DecodeContext, state: String) {
        ctx.state = state
        ctx.intel.add(state)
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
    private fun int16LE(b: ByteArray, i: Int) =
        ((b[i].toInt() and 0xFF) or ((b[i + 1].toInt() and 0xFF) shl 8)).let { if (it >= 0x8000) it - 0x10000 else it }
    private fun uint16LE(b: ByteArray, i: Int) = (b[i].toInt() and 0xFF) or ((b[i + 1].toInt() and 0xFF) shl 8)
    private fun uint24LE(b: ByteArray, i: Int) =
        (b[i].toInt() and 0xFF) or ((b[i + 1].toInt() and 0xFF) shl 8) or ((b[i + 2].toInt() and 0xFF) shl 16)
    private fun uint32LE(b: ByteArray, i: Int) =
        (b[i].toInt() and 0xFF) or ((b[i + 1].toInt() and 0xFF) shl 8) or
            ((b[i + 2].toInt() and 0xFF) shl 16) or ((b[i + 3].toInt() and 0xFF) shl 24)

    private companion object {
        val BUTTON_EVENTS = mapOf(
            0x01 to "press", 0x02 to "double_press", 0x03 to "triple_press",
            0x04 to "long_press", 0x05 to "long_double_press", 0x06 to "long_triple_press",
            0x80 to "hold_press",
        )
    }
}
