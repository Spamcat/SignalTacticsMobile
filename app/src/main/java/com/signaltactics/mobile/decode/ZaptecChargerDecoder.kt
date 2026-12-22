package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Zaptec EV chargers, named by 9-char serial (first 3 chars = product line). Ported from upstream `decoders/passive.py`. */
class ZaptecChargerDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val rawName = ctx.name ?: ""
        if (!Regex("^(ZCS|ZPR|ZCH|ZPG|ZAP|ZGB|ZAG|GPN|GPG)\\d{6}\\b", RegexOption.IGNORE_CASE).containsMatchIn(rawName)) return
        val name = rawName.trim()
        val line = LINES[name.substring(0, minOf(3, name.length)).uppercase()]
        val label = if (line != null) "Zaptec $line EV Charger" else "Zaptec EV Charger"
        if (ctx.detectedType == null) ctx.detectedType = label
        if (ctx.bleClass == null) ctx.bleClass = "EV Charger"
        if (name.length > 9) {
            val station = name.substring(9).trim()
            if (station.isNotEmpty()) ctx.intel.add("STATION: $station")
        }
    }
    companion object {
        private val LINES = mapOf("ZCS" to "Pro", "ZPR" to "Pro", "ZCH" to "Pro", "ZPG" to "Pro", "ZAP" to "Go", "ZGB" to "Go", "ZAG" to "Go", "GPN" to "Go2", "GPG" to "Go2")
    }
}
