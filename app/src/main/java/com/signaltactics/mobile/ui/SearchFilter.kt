package com.signaltactics.mobile.ui

import com.signaltactics.mobile.data.DeviceUi

/**
 * Whitespace-separated search tokens, all ANDed. Empty query matches all.
 * Tokens: `is:on|standby|off|stateful` (stateKind; stateful = non-null
 * state), `type:`, `name:`, `vendor:` (case-insensitive substrings), and
 * `mfg:<hex>` (substring of any manufacturer payload hex). Unknown tokens —
 * bare words, unknown `prefix:`, unknown `is:` values, empty values — match
 * nothing.
 */
object SearchFilter {

    fun filter(devices: Collection<DeviceUi>, query: String): List<DeviceUi> =
        devices.filter { matches(it, query) }

    fun matches(device: DeviceUi, query: String): Boolean {
        val tokens = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return true
        return tokens.all { matchesToken(device, it) }
    }

    private fun matchesToken(device: DeviceUi, token: String): Boolean {
        val (prefix, value) = token.split(":", limit = 2)
            .let { if (it.size == 2) it[0] to it[1] else token to null }
        return when (prefix) {
            "is" -> value?.let { matchesIs(device, it) } ?: false
            "type" -> value?.let { substringMatch(device.type, it) } ?: false
            "name" -> value?.let { substringMatch(device.name, it) } ?: false
            "vendor" -> value?.let { substringMatch(device.vendor, it) } ?: false
            "mfg" -> value?.let { matchesMfg(device, it) } ?: false
            else -> false
        }
    }

    private fun matchesIs(device: DeviceUi, value: String): Boolean = when (value.lowercase()) {
        "on" -> device.stateKind == "ON"
        "standby" -> device.stateKind == "STANDBY"
        "off" -> device.stateKind == "OFF"
        "stateful" -> device.state != null
        else -> false
    }

    private fun substringMatch(field: String?, value: String): Boolean =
        value.isNotEmpty() && field?.contains(value, ignoreCase = true) == true

    private fun matchesMfg(device: DeviceUi, value: String): Boolean {
        val needle = value.uppercase().replace(Regex("[\\s:\\-]"), "")
        return needle.isNotEmpty() &&
            device.manufacturerHex.values.any { it.uppercase().contains(needle) }
    }
}
