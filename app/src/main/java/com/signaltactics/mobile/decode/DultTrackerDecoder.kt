package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** DULT location trackers (service data 0xFCB2), ported from upstream `dult_tracker`. */
class DultTrackerDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if ("FCB2" !in shortUuids(ctx)) return
        val p = svcPayload(ctx, "FCB2")
        val net = if (p.length >= 2) NETWORKS[p.substring(0, 2)] else null
        val label = if (net != null) "Location Tracker ($net)" else "Location Tracker (DULT)"
        ctx.detectedType = ctx.detectedType ?: label
        ctx.bleClass = ctx.bleClass ?: "Tracker"
        ctx.intel.add("DULT TRACKER")
        if (p.length >= 4) {
            val near = try { p.substring(2, 4).toInt(16) and 1 } catch (e: Exception) { return }
            val state = if (near != 0) "STATE: NEAR OWNER" else "STATE: SEPARATED FROM OWNER"
            ctx.state = state
            ctx.intel.add(state)
        }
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

    private companion object {
        val NETWORKS = mapOf("01" to "Apple Find My", "02" to "Google Find Hub")
    }
}
