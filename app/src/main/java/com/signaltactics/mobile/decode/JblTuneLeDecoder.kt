package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** JBL Tune (LE, Airoha): company 0x0011 only when name or 0xFDDF service data agrees, ported from upstream `jbl_tune_le`. */
class JblTuneLeDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if (!ctx.manufacturerData.containsKey(0x0011)) return
        val nameUpper = (ctx.name ?: "").uppercase()
        val svcHex = ctx.serviceData.entries.joinToString(" | ") {
            "${it.key.uppercase()}:${it.value.joinToString("") { "%02X".format(it.toInt() and 0xFF) }}"
        }.uppercase()
        val nameHit = "JBL" in nameUpper || "TUNE" in nameUpper
        val fddfHit = "FDDF" in svcHex
        if (!nameHit && !fddfHit) return
        val label = if (nameHit) ctx.name!! else "JBL Tune series (LE)"
        ctx.detectedType = ctx.detectedType ?: label
        ctx.icon = ctx.icon ?: "audio-headset"
        ctx.bleClass = ctx.bleClass ?: "Audio / Headphones"
        ctx.intel.add("AIROHA LE AUDIO")
        ctx.intel.add("MFG CID 0x0011 (Widcomm legacy, not Harman 0x0057)")
    }
}
