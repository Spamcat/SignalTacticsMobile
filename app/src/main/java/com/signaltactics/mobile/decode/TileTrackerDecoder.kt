package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Tile trackers: company 0x067C, or legacy service UUID 0xFEED, ported from upstream `tile_tracker`. */
class TileTrackerDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val hasMfg = ctx.manufacturerData.containsKey(0x067C)
        val hasUuid = ctx.serviceUuids.any { shortUuid(it) == "FEED" || it.contains("Tile", ignoreCase = true) } ||
            ctx.serviceData.keys.any { shortUuid(it) == "FEED" }
        if (!hasMfg && !hasUuid) return
        ctx.detectedType = ctx.detectedType ?: "Tile Tracker"
        ctx.icon = ctx.icon ?: "network-wireless"
        ctx.intel.add("TILE TRACKER")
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
}
