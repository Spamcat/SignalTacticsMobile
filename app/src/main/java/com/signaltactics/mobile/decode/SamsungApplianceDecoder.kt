package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Samsung appliance beacon (0x0075, 16 hex chars ending 04020808), ported from upstream `samsung_appliance`. */
class SamsungApplianceDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val pay = ctx.mfgHex(0x0075) ?: return
        if (pay.length != 16 || !pay.endsWith("04020808")) return
        ctx.detectedType = ctx.detectedType ?: "Samsung Appliance"
        ctx.bleClass = ctx.bleClass ?: "Appliance"
        val code = asciiPrintable(pay.substring(0, 8))
        if (code.isNotEmpty()) ctx.intel.add("SAMSUNG APPLIANCE CODE: " + code)
    }

    private fun asciiPrintable(hex: String): String {
        if (hex.length % 2 != 0 || !hex.all { it in "0123456789ABCDEF" }) return ""
        val text = hex.chunked(2).joinToString("") { it.toInt(16).toChar().toString() }
        return text.filter { it.code in 32..126 }.trim()
    }
}
