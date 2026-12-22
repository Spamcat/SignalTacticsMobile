package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Nintendo accessories (0x0553), ported from upstream `nintendo_device`. */
class NintendoDeviceDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if (!ctx.manufacturerData.containsKey(0x0553)) return
        val label = if ("POKEMON GO" in (ctx.name ?: "").uppercase()) "Pokemon GO Plus +" else "Nintendo Device"
        ctx.detectedType = ctx.detectedType ?: label
        ctx.intel.add("NINTENDO")
    }
}
