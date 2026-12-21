package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/**
 * Android TV / Cast: company 0x00E0 or 0x01A6 **and** a TV/BOX-like name
 * (upstream `decoders/passive.py`, Android TV decoder). Silence handling
 * (>60 s) belongs to the store, not the decoder.
 */
class CastDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val hasCompany = COMPANY_IDS.any { ctx.manufacturerData.containsKey(it) }
        val nameUpper = (ctx.name ?: "").uppercase()
        if (hasCompany && KEYWORDS.any { it in nameUpper }) {
            ctx.detectedType = "Android TV / Set-Top Box"
            ctx.icon = "video-display"
            ctx.state = "STATUS: AWAKE / CAST READY"
            ctx.intel.add(ctx.state!!)
        }
    }

    companion object {
        val COMPANY_IDS = setOf(0x00E0, 0x01A6)
        val KEYWORDS = listOf("TV", "BOX", "ALTIBOX", "TELIA", "CHROMECAST")
    }
}
