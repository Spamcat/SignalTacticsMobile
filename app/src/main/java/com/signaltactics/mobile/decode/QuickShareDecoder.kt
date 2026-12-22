package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Android Quick Share / Nearby (0xFEF3), ported from upstream `quick_share`. */
class QuickShareDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if ("FEF3" !in shortUuids(ctx)) return
        ctx.detectedType = ctx.detectedType ?: "Quick Share Device (Android / Nearby)"
        ctx.intel.add("GOOGLE NEARBY / QUICK SHARE")
        val p = svcPayload(ctx, "FEF3")
        if (p.length < 30) return
        val b0 = try { p.substring(0, 2).toInt(16) } catch (e: Exception) { return }
        val version = b0 shr 5
        val extended = (b0 shr 4) and 1
        val slots = b0 and 0x0F
        if (version != 2) {
            ctx.intel.add("NEARBY HDR: VERSION $version (NOT V2, NOT DECODED)")
            return
        }
        ctx.intel.add("NEARBY V2: $slots SLOT(S)" + (if (extended != 0) ", EXTENDED ADV" else ""))
        ctx.intel.add("NEARBY ADV HASH: " + p.substring(22, 30))
        val rest = p.length / 2 - 17
        if (rest > 0) ctx.intel.add("NEARBY DATA: $rest BYTES (ENCRYPTED)")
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
