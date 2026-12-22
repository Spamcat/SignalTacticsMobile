package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Easee EV chargers (company 0x0C2E, serial-named). Ported from upstream `decoders/passive.py`. */
class EaseeChargerDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val nameRaw = ctx.name ?: ""
        val gated = ctx.manufacturerData.containsKey(0x0C2E) ||
            Regex("^EHL?\\d{6}$", RegexOption.IGNORE_CASE).containsMatchIn(nameRaw)
        if (!gated) return
        val name = nameRaw.trim().uppercase()
        if (!ctx.manufacturerData.containsKey(0x0C2E) && !name.startsWith("EH")) return
        val label = if (name.startsWith("EHL")) "Easee Charge Lite EV Charger" else "Easee EV Charger"
        if (ctx.detectedType == null) ctx.detectedType = label
        if (ctx.bleClass == null) ctx.bleClass = "EV Charger"
        ctx.intel.add("EASEE")
        if (Regex("E[A-Z]{1,2}\\d{6}", RegexOption.IGNORE_CASE).matches(name)) ctx.intel.add("SERIAL: $name")
    }
}
