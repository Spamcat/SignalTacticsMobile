package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Bowers & Wilkins LE audio (0x014F), refining a generic Google Fast Pair label, ported from upstream `bowers_wilkins_le`. */
class BowersWilkinsLeDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if (!ctx.manufacturerData.containsKey(0x014F)) return
        val current = ctx.detectedType ?: ""
        if (current == "" || current == "Google Fast Pair Device") {
            ctx.detectedType = "Bowers & Wilkins (LE)"
        }
        ctx.icon = ctx.icon ?: "audio-headset"
        ctx.bleClass = ctx.bleClass ?: "Audio / Headphones"
        ctx.intel.add("B&W GROUP (0x014F)")
    }
}
