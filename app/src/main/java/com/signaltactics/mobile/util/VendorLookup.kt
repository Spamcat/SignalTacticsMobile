package com.signaltactics.mobile.util

import android.content.Context

/**
 * OUI prefix lookup from the bundled `assets/oui.csv` (IEEE
 * https://standards-oui.ieee.org/oui/oui.csv — MA-L rows, first 3 octets).
 *
 * Locally-administered / multicast addresses are refused before lookup,
 * like upstream `st_vendor.get_vendor`: first octet `& 0x03 != 0`
 * (0x01 multicast, 0x02 / 0x03 locally administered) yields no vendor,
 * even if the prefix happens to exist in the table.
 */
class VendorLookup(private val table: Map<String, String>) {

    fun lookup(address: String): String? {
        val prefix = globallyUniquePrefix(address) ?: return null
        return table[prefix]
    }

    companion object {
        /** Prefix (first 3 octets, uppercase hex) iff address is globally unique, else null. */
        fun globallyUniquePrefix(address: String): String? {
            val octets = address.split(":", "-", ".").filter { it.isNotBlank() }
            if (octets.size < 3) return null
            val first = octets[0].toIntOrNull(16) ?: return null
            if ((first and 0x03) != 0) return null
            val prefix = octets.take(3).joinToString("") {
                it.padStart(2, '0').uppercase()
            }
            return if (prefix.all { it in "0123456789ABCDEF" } && prefix.length == 6) prefix else null
        }

        /** Parse oui.csv lines into prefix -> organisation. Header and malformed rows are skipped. */
        fun parse(lines: Iterable<String>): Map<String, String> {
            val result = HashMap<String, String>()
            for (line in lines) {
                val fields = parseCsvLine(line)
                if (fields.size < 3) continue
                val prefix = fields[1].trim().uppercase()
                val org = fields[2].trim()
                if (prefix.length == 6 && prefix.all { it in "0123456789ABCDEF" } && org.isNotBlank()) {
                    result.putIfAbsent(prefix, org)
                }
            }
            return result
        }

        fun fromAssets(context: Context): VendorLookup {
            val lines = context.assets.open("oui.csv").bufferedReader().use { it.readLines() }
            return VendorLookup(parse(lines))
        }

        /** Split one CSV line, honouring double-quoted fields (commas inside quotes are data). */
        fun parseCsvLine(line: String): List<String> {
            val fields = mutableListOf<String>()
            val current = StringBuilder()
            var inQuotes = false
            var i = 0
            while (i < line.length) {
                val c = line[i]
                when {
                    inQuotes && c == '"' && i + 1 < line.length && line[i + 1] == '"' -> {
                        current.append('"'); i += 2
                    }
                    c == '"' -> { inQuotes = !inQuotes; i++ }
                    !inQuotes && c == ',' -> { fields.add(current.toString()); current.setLength(0); i++ }
                    else -> { current.append(c); i++ }
                }
            }
            fields.add(current.toString())
            return fields
        }
    }
}
