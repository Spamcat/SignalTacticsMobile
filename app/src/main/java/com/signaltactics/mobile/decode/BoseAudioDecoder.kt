package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Bose audio: service UUID 0xFEBE (or name), company 0x3300 untrusted alone, ported from upstream `bose_audio`. */
class BoseAudioDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if (!ctx.manufacturerData.containsKey(0x3300) && "FEBE" !in shortUuids(ctx)) return
        if ("FEBE" !in shortUuids(ctx) && "BOSE" !in (ctx.name ?: "").uppercase()) return
        ctx.detectedType = ctx.detectedType ?: "Bose Audio"
        ctx.icon = ctx.icon ?: "audio-headphones"
        ctx.bleClass = ctx.bleClass ?: "Audio"
        ctx.intel.add("BOSE")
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
