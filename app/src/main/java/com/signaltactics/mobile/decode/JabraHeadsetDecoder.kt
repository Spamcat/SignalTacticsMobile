package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Ported from upstream `decoders/passive.py`. */
class JabraHeadsetDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if (!hasUuid(ctx, "FEFF")) return
        if (ctx.detectedType == null) ctx.detectedType = "Jabra Headset"
        if (ctx.bleClass == null) ctx.bleClass = "Audio"
        if (ctx.icon == null) ctx.icon = "audio-headset"
        ctx.intel.add("GN NETCOM / JABRA")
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
