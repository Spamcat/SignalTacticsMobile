package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Hamina Clip Wi-Fi survey device (full service UUID or HAMINA/TUSK/CLIP-<digits> name). Ported from upstream `decoders/passive.py`. */
class HaminaClipDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val gated = ctx.serviceUuids.any { it.trim().uppercase() == UUID.uppercase() } ||
            Regex("HAMINA|TUSK|^CLIP-\\d{3,}$", RegexOption.IGNORE_CASE).containsMatchIn(ctx.name ?: "")
        if (!gated) return
        if (ctx.detectedType == null || ctx.detectedType == "Hamina Wi-Fi/BLE Tool") ctx.detectedType = "Hamina Clip (Wi-Fi Survey Device)"
        if (ctx.bleClass == null) ctx.bleClass = "Wi-Fi Survey Tool"
        if (ctx.icon == null) ctx.icon = "network-wireless"
        if ("WI-FI SURVEY: HAMINA CLIP" !in ctx.intel) ctx.intel.add("WI-FI SURVEY: HAMINA CLIP")
        while ("HAMINA HARDWARE" in ctx.intel) ctx.intel.remove("HAMINA HARDWARE")
    }
    companion object { const val UUID = "a4bcfea8-e582-47ec-a8a8-90a3683f0d49" }
}
