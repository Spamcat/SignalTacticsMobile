package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Samsung Find (SmartTag / SmartThings Find): service data 0xFD5A, ported from upstream `samsung_find`. */
class SamsungFindDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if ("FD5A" !in shortUuids(ctx)) return
        ctx.detectedType = ctx.detectedType ?: "Samsung SmartTag / SmartThings Find"
        ctx.bleClass = ctx.bleClass ?: "Tracker"
        ctx.intel.add("SAMSUNG FIND")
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
