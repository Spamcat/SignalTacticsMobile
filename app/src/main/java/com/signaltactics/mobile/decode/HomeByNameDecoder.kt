package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Home equipment by advertised name, ported from upstream `home_by_name`. */
class HomeByNameDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val name = ctx.name ?: return
        for ((rx, label, tag) in PATTERNS) {
            if (rx.containsMatchIn(name)) {
                val cls = if ("Charger" in label) "EV Charger" else if ("Light" in label) "Lighting" else "Appliance"
                ctx.detectedType = ctx.detectedType ?: label
                ctx.bleClass = ctx.bleClass ?: cls
                ctx.intel.add(tag)
                return
            }
        }
    }

    private companion object {
        val PATTERNS = listOf(
            Triple(Regex("^PAX Calima", RegexOption.IGNORE_CASE), "PAX Calima Bathroom Fan", "PAX"),
            Triple(Regex("^HeruIQ", RegexOption.IGNORE_CASE), "HERU Ventilation Unit (Ostberg)", "OSTBERG / HERU IQ"),
            Triple(Regex("^Futurehome Charge", RegexOption.IGNORE_CASE), "Futurehome Charge EV Charger", "FUTUREHOME"),
            Triple(Regex("^Intellivent SKY", RegexOption.IGNORE_CASE), "Fresh Intellivent SKY Bathroom Fan", "FRESH INTELLIVENT"),
            Triple(Regex("^Nanoleaf", RegexOption.IGNORE_CASE), "Nanoleaf Smart Light", "NANOLEAF"),
        )
    }
}
