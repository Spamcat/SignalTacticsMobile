package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** HP devices (company 0x0065); 0xFE78 service means printer. Ported from upstream `decoders/passive.py`. */
class HpPrinterDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if (!ctx.manufacturerData.containsKey(0x0065) && !hasUuid(ctx, "FE78")) return
        if (hasUuid(ctx, "FE78")) {
            if (ctx.detectedType == null) ctx.detectedType = "HP Printer"
            if (ctx.bleClass == null) ctx.bleClass = "Printer"
        } else {
            if (ctx.detectedType == null) ctx.detectedType = "HP Device"
        }
        ctx.intel.add("HP (0x0065)")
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
