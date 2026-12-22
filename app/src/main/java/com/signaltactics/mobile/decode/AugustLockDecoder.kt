package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** August / Yale locks (company 0x01D1 / service 0xFE24). Ported from upstream `decoders/passive.py`. */
class AugustLockDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if (!ctx.manufacturerData.containsKey(0x01D1) && !hasUuid(ctx, "FE24")) return
        if (ctx.detectedType == null) ctx.detectedType = "August / Yale Smart Lock"
        if (ctx.bleClass == null) ctx.bleClass = "Smart Home"
        ctx.intel.add("AUGUST HOME")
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
