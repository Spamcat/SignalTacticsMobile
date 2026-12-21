package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/**
 * Meta Quest: company 0x058E carries the serial as ASCII; the face state
 * comes from service data only when it contains `FEB8` (upstream
 * `decoders/passive.py`, Quest state tracker).
 */
class QuestDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val payload = ctx.manufacturerData[COMPANY_ID]
        if (payload != null) {
            ctx.detectedType = ctx.detectedType ?: "Meta / Oculus Quest"
            val serial = payload.decodeToString().trim()
            if (serial.length > 5 && serial.all { it in '0'..'9' || it in 'A'..'Z' || it in 'a'..'z' }) {
                ctx.intel.add("SN: $serial")
            }
        }

        val svcHex = ctx.serviceData.entries.joinToString(" | ") {
            "${it.key.substringBefore('-').uppercase()}:${it.value.joinToString("") { "%02X".format(it.toInt() and 0xFF) }}"
        }
        if ("FEB8" in svcHex) {
            if (ctx.detectedType == null) ctx.detectedType = "Meta / Oculus Quest"
            val state = when {
                "2301" in svcHex -> "STATUS: OFF FACE / ASLEEP"
                "2300" in svcHex || "2302" in svcHex -> "STATUS: IN USE / ACTIVE"
                else -> null
            }
            if (state != null) {
                ctx.state = state
                ctx.intel.add(state)
            }
        }
    }

    companion object {
        const val COMPANY_ID = 0x058E
    }
}
