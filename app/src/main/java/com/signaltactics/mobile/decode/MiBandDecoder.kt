package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/**
 * Xiaomi/Amazfit Mi Band / Smart Watch, ported from Theengs `Miband_json.h`.
 *
 * Manufacturer company 0x0157 (hex prefix "5701"); Theengs condition
 * "manufacturerdata = 52" is 52 hex chars = 26 bytes. Source labels
 * preserved: brand "Xiaomi/Amazfit", model "Mi Band/Smart Watch",
 * model_id "MB/SW", properties steps / act_bpm / device
 * ("Xiaomi/Amazfit Tracker") / mac.
 *
 * steps: service data of 8 hex chars (4 bytes), LE int32 at byte 0
 * (Theengs offset 0, length 4, reverse=true). An 8-byte service-data
 * payload is also accepted, reading the first LE int32.
 * act_bpm: Theengs hex offset 10, length 2 (payload byte 5), when the
 * payload hex starts "570102" and that byte is not 0xFF. A 52-byte
 * payload (byte-offset reading) is also accepted: BE uint16 at byte 10,
 * guarded by byte 10 != 0xFF.
 */
class MiBandDecoder : Decoder {

    override fun decode(ctx: DecodeContext) {
        val payload = ctx.manufacturerData[COMPANY_ID] ?: return
        val hex = payload.joinToString("") { "%02X".format(it.toInt() and 0xFF) }
        if (!hex.startsWith("5701")) return
        ctx.detectedType = "Xiaomi/Amazfit Mi Band"
        ctx.intel.add("MODEL: MB/SW")
        ctx.intel.add("DEVICE: Xiaomi/Amazfit Tracker")
        if (payload.size >= 26) {
            val mac = payload.copyOfRange(20, 26)
            ctx.intel.add("MAC: " + mac.joinToString(":") { "%02x".format(it.toInt() and 0xFF) })
        }
        var state: String? = null
        if (payload.size == 52) {
            if (hex.startsWith("570102") && payload[10] != 0xFF.toByte()) {
                val bpm = uint16BE(payload, 10)
                ctx.intel.add("ACT_BPM: $bpm bpm")
                state = "ACT_BPM: $bpm bpm"
            }
        } else if (payload.size >= 6) {
            if (hex.startsWith("570102") && payload[5] != 0xFF.toByte()) {
                val bpm = payload[5].toInt() and 0xFF
                ctx.intel.add("ACT_BPM: $bpm bpm")
                state = "ACT_BPM: $bpm bpm"
            }
        }
        val steps = stepsValue(ctx)
        if (steps != null) {
            ctx.intel.add("STEPS: $steps")
            state = "STEPS: $steps"
        }
        if (state != null) emit(ctx, state)
    }

    private fun stepsValue(ctx: DecodeContext): Int? {
        val entry = ctx.serviceData.entries
            .filter { it.value.size == 4 || it.value.size == 8 }
            .sortedWith(compareBy { shortUuid(it.key) != "FEE0" })
            .firstOrNull() ?: return null
        val b = entry.value
        return (b[0].toInt() and 0xFF) or ((b[1].toInt() and 0xFF) shl 8) or
            ((b[2].toInt() and 0xFF) shl 16) or ((b[3].toInt() and 0xFF) shl 24)
    }

    private fun emit(ctx: DecodeContext, state: String) {
        ctx.state = state
        ctx.intel.add(state)
    }

    private fun uint16BE(b: ByteArray, i: Int) = ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)

    private fun shortUuid(key: String): String? {
        val u = key.trim().uppercase()
        return when {
            u.length == 4 && u.all { it in "0123456789ABCDEF" } -> u
            u.length >= 8 && u.startsWith("0000") && u.substring(4, 8).all { it in "0123456789ABCDEF" } -> u.substring(4, 8)
            else -> null
        }
    }

    companion object {
        const val COMPANY_ID = 0x0157
    }
}
