package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Plejd lighting mesh nodes (company 0x0377 / Plejd service UUID / name "P mesh"). Ported from upstream `decoders/passive.py`. */
class PlejdMeshDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val name = (ctx.name ?: "").trim()
        val payload = ctx.manufacturerData[0x0377]
        val p = payload?.joinToString("") { "%02X".format(it.toInt() and 0xFF) } ?: ""
        val gated = ctx.manufacturerData.containsKey(0x0377) ||
            hasFullUuid(ctx, SERVICE_UUID) ||
            Regex("^P mesh$", RegexOption.IGNORE_CASE).containsMatchIn(name)
        if (!gated) return
        if (name.uppercase() != "P MESH" && p.isEmpty() && !hasFullUuid(ctx, SERVICE_UUID)) return
        if (ctx.detectedType == null) ctx.detectedType = "Plejd Lighting (mesh node)"
        if (ctx.bleClass == null) ctx.bleClass = "Lighting"
        ctx.intel.add("PLEJD MESH")
        if (p.length != 34) return
        val node = revMac(p.substring(8, 20))
        ctx.intel.add("NODE MAC: $node")
        val addr = ctx.address.uppercase()
        if (addr.isNotEmpty() && addr != node) ctx.intel.add("NODE MAC DIFFERS FROM ADDRESS")
        ctx.intel.add("MESH: PLEJD ${p.substring(20, 32)} (CANDIDATE)")
        ctx.intel.add("PLEJD RAW: HDR ${p.substring(0, 8)} B16 ${p.substring(32, 34)}")
    }
    private fun revMac(hex12: String): String =
        (10 downTo 0 step 2).joinToString(":") { hex12.substring(it, it + 2) }
    private fun hasFullUuid(ctx: DecodeContext, full: String): Boolean =
        ctx.serviceUuids.any { it.trim().uppercase() == full.uppercase() }
    companion object { const val SERVICE_UUID = "31BA0001-6085-4726-BE45-040C957391B5" }
}
