package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** LE Audio: Common Audio Service 0x1853, excluding hearing aids 0x1854, ported from upstream `le_audio_device`. */
class LeAudioDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if ("1853" !in shortUuids(ctx)) return
        if ("1854" in shortUuids(ctx)) return
        ctx.detectedType = ctx.detectedType ?: "LE Audio Device"
        ctx.bleClass = ctx.bleClass ?: "Audio"
        ctx.icon = ctx.icon ?: "audio-headset"
        ctx.intel.add("LE AUDIO")
    }

    private fun shortUuid(u: String): String? {
        val t = u.trim().uppercase().removePrefix("0X")
        return when {
            t.length == 4 && t.all { it in "0123456789ABCDEF" } -> t
            t.length >= 8 && t.startsWith("0000") && t.substring(4, 8).all { it in "0123456789ABCDEF" } -> t.substring(4, 8)
            t.contains('-') -> shortUuid(t.substringBefore('-'))
            else -> null
        }
    }
    private fun shortUuids(ctx: DecodeContext): Set<String> =
        (ctx.serviceUuids.mapNotNull { shortUuid(it) } + ctx.serviceData.keys.mapNotNull { shortUuid(it) }).toSet()
}
