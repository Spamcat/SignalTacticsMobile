package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Car Connectivity Consortium Digital Key (0xFFF5 or ^CCC\d name), ported from upstream `car_digital_key`. */
class CarDigitalKeyDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val nameHit = Regex("^CCC\\d", RegexOption.IGNORE_CASE).containsMatchIn(ctx.name ?: "")
        if ("FFF5" !in shortUuids(ctx) && !nameHit) return
        ctx.detectedType = ctx.detectedType ?: "Car (Digital Key)"
        ctx.bleClass = ctx.bleClass ?: "Vehicle"
        ctx.intel.add("CCC DIGITAL KEY")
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
