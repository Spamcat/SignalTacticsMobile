package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/**
 * Last-resort identification from advertised name / service UUIDs only.
 * Never sets [DecodeContext.state] and never overrides a type already
 * decoded by a more specific decoder.
 */
class FallbackDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if (ctx.detectedType != null) return
        val nameUpper = (ctx.name ?: "").uppercase()
        ctx.detectedType = when {
            "TV" in nameUpper || "FRAME" in nameUpper || "WEBOS" in nameUpper ||
                "TELIA" in nameUpper || "BOX" in nameUpper || "STB" in nameUpper ->
                "Smart TV / STB"
            "SMARTTHINGS" in nameUpper -> "Samsung SmartThings"
            "FLIPPER" in nameUpper -> "Flipper Zero"
            "WH-" in nameUpper || "WF-" in nameUpper || "SONY" in nameUpper -> "Sony Audio Device"
            else -> uuidType(ctx.serviceUuids) ?: if (ctx.name.isNullOrBlank()) "Unknown BLE Device" else "Generic BLE Device"
        }
    }

    private fun uuidType(uuids: List<String>): String? {
        val shorts = uuids.mapNotNull { shortUuid(it) }.toSet()
        return when {
            "FEA0" in shorts && "FE9F" in shorts -> "Google Nest / Chromecast"
            "FE9F" in shorts -> "Google Beacon"
            "FE26" in shorts || "FE2C" in shorts -> "Google Fast Pair Device"
            "FEB8" in shorts -> "Meta Quest / Meta Device"
            "FEF3" in shorts -> "Quick Share Device (Android / Nearby)"
            else -> null
        }
    }

    /** 16-bit short form of a SIG-base UUID, a 4-hex value, or null. */
    private fun shortUuid(uuid: String): String? {
        val u = uuid.trim().uppercase()
        return when {
            u.length == 4 && u.all { it in "0123456789ABCDEF" } -> u
            u.length >= 8 && u.startsWith("0000") && u.substring(4, 8).all { it in "0123456789ABCDEF" } -> u.substring(4, 8)
            else -> null
        }
    }
}
