package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Hisense TV remotes (0x000D): name HISENSE or ERF* model in the FFFF-prefixed payload, ported from upstream `hisense_tv_remote`. */
class HisenseTvRemoteDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val pay = ctx.mfgHex(0x000D) ?: return
        val nameUpper = (ctx.name ?: "").uppercase()
        val tail = if (pay.startsWith("FFFF")) pay.substring(4) else pay
        val model = asciiPrintable(tail).let { if (it.startsWith("ERF")) it else "" }
        if ("HISENSE" !in nameUpper && model.isEmpty()) return
        ctx.detectedType = ctx.detectedType ?: "Hisense TV Remote"
        ctx.icon = ctx.icon ?: "video-display"
        ctx.bleClass = ctx.bleClass ?: "Remote Control"
        if (model.isNotEmpty()) ctx.intel.add("MODEL: " + model)
        ctx.intel.add("HISENSE REMOTE (HID, wakes on keypress)")
    }

    private fun asciiPrintable(hex: String): String {
        if (hex.length % 2 != 0 || !hex.all { it in "0123456789ABCDEF" }) return ""
        val text = hex.chunked(2).joinToString("") { it.toInt(16).toChar().toString() }
        return text.filter { it.code in 32..126 }.trim()
    }
}
