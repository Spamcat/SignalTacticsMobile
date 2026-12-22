package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Ported from upstream `decoders/passive.py`. */
class InnohomeDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if (!ctx.manufacturerData.containsKey(2675)) return
        if (ctx.detectedType == null) ctx.detectedType = "Innohome Safety Device"
        if (ctx.bleClass == null) ctx.bleClass = "Smart Home"
        ctx.intel.add("INNOHOME")
    }
    private fun hasUuid(ctx: DecodeContext, short: String): Boolean {
        val want = short.uppercase()
        fun shortOf(raw: String): String? {
            val u = raw.trim().uppercase().replace("0X", "")
            return when { u.length == 4 && u.all { it in "0123456789ABCDEF" } -> u
                u.length >= 8 && u.startsWith("0000") && u.substring(4, 8).all { it in "0123456789ABCDEF" } -> u.substring(4, 8)
                else -> null }
        }
        return ctx.serviceUuids.any { shortOf(it) == want } || ctx.serviceData.keys.any { shortOf(it) == want }
    }
}
