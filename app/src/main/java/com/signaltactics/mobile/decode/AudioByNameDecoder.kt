package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Audio by name: Galaxy Buds / Jabra, ported from upstream `audio_by_name`. */
class AudioByNameDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val name = (ctx.name ?: "").trim()
        if (!Regex("^(Galaxy Buds|Jabra )", RegexOption.IGNORE_CASE).containsMatchIn(name)) return
        val label = if (name.uppercase().startsWith("GALAXY BUDS")) "Samsung Galaxy Buds" else "Jabra Headset"
        ctx.detectedType = ctx.detectedType ?: label
        ctx.bleClass = ctx.bleClass ?: "Audio"
        ctx.icon = ctx.icon ?: "audio-headset"
        ctx.intel.add("MODEL: " + name.substringBefore('(').trim())
    }
}
