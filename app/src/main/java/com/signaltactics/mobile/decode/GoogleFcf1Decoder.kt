package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Google member UUID 0xFCF1, ported from upstream `google_fcf1`. */
class GoogleFcf1Decoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if ("FCF1" !in shortUuids(ctx)) return
        ctx.detectedType = ctx.detectedType ?: "Android Device (Google 0xFCF1)"
        ctx.intel.add("GOOGLE 0xFCF1")
        val p = svcPayload(ctx, "FCF1")
        if (p.length >= 2) ctx.intel.add("FCF1 TYPE: " + p.substring(0, 2))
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
    private fun svcPayload(ctx: DecodeContext, uuid16: String): String =
        ctx.serviceData.entries.firstOrNull { shortUuid(it.key) == uuid16 }?.value?.joinToString("") { "%02X".format(it.toInt() and 0xFF) }?.uppercase() ?: ""
}
