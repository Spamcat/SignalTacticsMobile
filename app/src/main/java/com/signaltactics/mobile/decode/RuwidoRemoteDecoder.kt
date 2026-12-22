package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** ruwido TV remotes (company 0x027F / service 0xFE0B). Ported from upstream `decoders/passive.py`. */
class RuwidoRemoteDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if (!ctx.manufacturerData.containsKey(0x027F) && !hasUuid(ctx, "FE0B")) return
        if (ctx.detectedType == null) ctx.detectedType = "ruwido TV Remote Control"
        if (ctx.bleClass == null) ctx.bleClass = "Remote Control"
        ctx.intel.add("RUWIDO")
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
