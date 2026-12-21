package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** One TLV from an Apple Continuity payload. */
data class Tlv(val type: Int, val body: ByteArray) {
    override fun equals(other: Any?) =
        other is Tlv && type == other.type && body.contentEquals(other.body)

    override fun hashCode() = 31 * type + body.contentHashCode()
}

/**
 * Port of upstream `decoders/apple_continuity.py` (`tlvs()` + the clear-text
 * parts of `describe()`) and the Apple branch of `decoders/passive.py`
 * (company 0x004C): Apple Watch wrist state, Find My / AirTag, Nearby Info
 * and Handoff, with lock state via [PhoneState].
 */
object AppleContinuity {
    const val COMPANY_ID = 0x004C

    val MSG_TYPES = mapOf(
        0x01 to "Overflow Area", 0x02 to "iBeacon", 0x03 to "AirPrint",
        0x05 to "AirDrop", 0x06 to "HomeKit", 0x07 to "Proximity Pairing",
        0x08 to "Hey Siri", 0x09 to "AirPlay Target", 0x0A to "AirPlay Source",
        0x0B to "Magic Switch", 0x0C to "Handoff", 0x0D to "Tethering Target (Wi-Fi settings)",
        0x0E to "Tethering Source (Instant Hotspot)", 0x0F to "Nearby Action",
        0x10 to "Nearby Info", 0x12 to "Find My",
    )

    val NEARBY_ACTIONS = mapOf(
        0x01 to "Apple TV Setup", 0x04 to "Mobile Backup", 0x05 to "Watch Setup",
        0x06 to "Apple TV Pair", 0x07 to "Internet Relay", 0x08 to "Wi-Fi Password",
        0x09 to "iOS Setup", 0x0A to "Repair", 0x0B to "Speaker Setup", 0x0C to "Apple Pay",
        0x0D to "Whole Home Audio Setup", 0x0E to "Developer Tools Pairing Request",
        0x0F to "Answered Call", 0x10 to "Ended Call", 0x11 to "DD Ping", 0x12 to "DD Pong",
        0x13 to "Remote Auto Fill", 0x14 to "Companion Link Proximity",
        0x15 to "Remote Management", 0x16 to "Remote Auto Fill Pong", 0x17 to "Remote Display",
        0x33 to "Share Sheet / AirDrop Ready",
    )

    val APP_UUIDS = mapOf(
        "3E1D50CD-7E3E-427D-8E1C-B78AA87FE624" to "Spotify",
    )

    private val PP_MODELS = mapOf(0x0E20 to "AirPods Pro")

    const val AIRPLAY_PORT = 7000

    /** `[(type, body), ...]` from an Apple manufacturer payload. */
    fun tlvs(payload: ByteArray): List<Tlv> {
        val b = payload
        val out = mutableListOf<Tlv>()
        var i = 0
        while (i + 2 <= b.size) {
            val t = b[i].toInt() and 0xFF
            val ln = b[i + 1].toInt() and 0xFF
            if (t == 0x01) {
                // Overflow area: no length byte, a fixed 16-byte bitmap starting
                // at the byte after the type (upstream slices b[i+1:i+17]).
                out.add(Tlv(t, b.copyOfRange(i + 1, minOf(i + 17, b.size))))
                i += 17
                continue
            }
            if (t == 0 && ln == 0) break
            out.add(Tlv(t, b.copyOfRange(i + 2, minOf(i + 2 + ln, b.size))))
            i += 2 + ln
        }
        return out
    }

    /** Hex-string form, mirroring upstream `tlvs(hexstr)`. */
    fun tlvs(hex: String): List<Tlv> {
        val s = hex.filter { it in "0123456789abcdefABCDEF".toSet() }.let { if (it.length % 2 != 0) it.dropLast(1) else it }
        val bytes = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
        return tlvs(bytes)
    }

    /** Tags for one TLV, porting `describe()`'s clear-text fields. */
    fun describe(t: Int, body: ByteArray): List<String> {
        val tags = mutableListOf<String>()
        when {
            t == 0x09 && body.size >= 6 -> {
                val ip = (2 until 6).joinToString(".") { (body[it].toInt() and 0xFF).toString() }
                val port = if (body.size >= 8 && ((body[6].toInt() and 0xFF) * 256 + (body[7].toInt() and 0xFF)) == AIRPLAY_PORT) ":7000" else ""
                tags += "AIRPLAY TARGET: $ip$port"
                tags += "AIRPLAY RAW: FLAGS ${"%02X".format(body[0].toInt() and 0xFF)} SEED ${"%02X".format(body[1].toInt() and 0xFF)} LEN ${body.size}"
                tags += "STATUS: AIRPLAY READY"
            }
            t == 0x09 && body.size == 1 -> {
                tags += "STATUS: OFF NETWORK"
                tags += "AIRPLAY RAW: FLAGS ${"%02X".format(body[0].toInt() and 0xFF)} LEN 1"
            }
            t == 0x0F && body.size >= 2 -> {
                val name = NEARBY_ACTIONS[body[1].toInt() and 0xFF]
                tags += if (name != null) "NEARBY ACTION: $name" else "NEARBY ACTION: TYPE 0x${"%02X".format(body[1].toInt() and 0xFF)}"
            }
            t == 0x07 && body.size >= 5 && body[0] == 0x01.toByte() -> {
                val model = ((body[1].toInt() and 0xFF) * 256 + (body[2].toInt() and 0xFF))
                tags += PP_MODELS[model]?.let { "MODEL: $it" } ?: "PP MODEL ID: 0x${"%04X".format(model)}"
                val right = (body[4].toInt() and 0xFF) shr 4
                val left = body[4].toInt() and 0x0F
                if (left <= 10 && right <= 10) tags += "BATTERY: L ${left * 10}% R ${right * 10}%"
            }
            t == 0x07 -> tags += "PROXIMITY PAIRING (ENCRYPTED FORMAT)"
            t == 0x01 && body.size == 16 -> {
                val bits = (0 until 128).filter { n -> body[n / 8].toInt() and (0x80 shr (n % 8)) != 0 }
                if (bits.isNotEmpty()) tags += "OVERFLOW AREA (BACKGROUND APPS): BIT " + bits.joinToString(", ")
            }
            t == 0x0C && body.size >= 4 -> {
                val seq = (body[1].toInt() and 0xFF) + ((body[2].toInt() and 0xFF) shl 8)
                tags += "HANDOFF: SEQ 0x${"%04X".format(seq)}, CLIPBOARD COPY ${if (body[0] != 0.toByte()) "YES" else "NO"}"
            }
            t == 0x12 && body.size == 2 ->
                tags += "FIND MY: STATUS ${"%02X".format(body[0].toInt() and 0xFF)}, KEY BITS ${body[1].toInt() and 0x03}"
            t == 0x10 && body.size >= 2 -> {
                var raw = "NEARBY INFO RAW: STATUS ${"%02X".format(body[0].toInt() and 0xFF)} FLAGS ${"%02X".format(body[1].toInt() and 0xFF)}"
                val tagged = (body[1].toInt() and 0x10) != 0 && body.size >= 5
                if (tagged) {
                    raw += " TAG " + (2 until 5).joinToString("") { "%02X".format(body[it].toInt() and 0xFF) }
                    if (body.size > 5) raw += " EXTRA " + (5 until body.size).joinToString("") { "%02X".format(body[it].toInt() and 0xFF) }
                }
                tags += raw
                if (tagged) {
                    tags += if ((body[1].toInt() and 0x04) != 0) "WI-FI: ON" else "WI-FI: OFF / DISCONNECTED"
                    if ((body[1].toInt() and 0x02) != 0) tags += "MOBILE DATA: ON"
                }
            }
        }
        return tags
    }
}

class AppleContinuityDecoder(private val phoneState: PhoneState = PhoneState()) : Decoder {
    override fun decode(ctx: DecodeContext) {
        val payload = ctx.manufacturerData[AppleContinuity.COMPANY_ID] ?: return
        val hex = payload.joinToString("") { "%02X".format(it.toInt() and 0xFF) }

        // Apple Watch (built-in rule): first TLV is Nearby Info, length 0x05,
        // status bit 0x20 set, and txPower exactly 0 (null never matches).
        if (hex.startsWith("1005") && payload.size >= 4 && (payload[2].toInt() and 0x20) != 0 && ctx.txPower == 0) {
            ctx.detectedType = "Apple Watch"
            ctx.state = if ((payload[3].toInt() and 0x80) != 0) "STATUS: ON WRIST / UNLOCKED" else "STATUS: OFF WRIST / LOCKED"
            ctx.intel.add(ctx.state!!)
            return
        }

        val msgs = AppleContinuity.tlvs(payload)
        if (msgs.isEmpty()) return
        ctx.intel.add(
            "APPLE: " + msgs.joinToString(" + ") {
                AppleContinuity.MSG_TYPES[it.type]?.uppercase()
                    ?: "TYPE 0x${"%02X".format(it.type)} (UNDOCUMENTED)"
            }
        )
        for ((t, body) in msgs) ctx.intel.addAll(AppleContinuity.describe(t, body))

        // Find My / AirTag: length 0x19 (body of 25 bytes) is the separated
        // offline form; the 2-byte form carries only status + key bits.
        val findMy = msgs.filter { it.type == 0x12 }
        for (fm in findMy) {
            when (fm.body.size) {
                0x19 -> {
                    ctx.detectedType = "Apple FindMy Device"
                    ctx.icon = ctx.icon ?: "network-wireless"
                    ctx.intel.add("ACTIVE: FINDMY OFFLINE BEACON")
                    if (ctx.state == null) ctx.state = "ACTIVE: FINDMY OFFLINE BEACON"
                }
                2 -> {
                    ctx.detectedType = "Apple Find My Device"
                    ctx.intel.add("ACTIVE: FINDMY")
                    if (ctx.state == null) ctx.state = "ACTIVE: FINDMY"
                }
                else -> {
                    ctx.detectedType = ctx.detectedType ?: "Apple Find My Device"
                    ctx.intel.add("ACTIVE: FINDMY")
                    if (ctx.state == null) ctx.state = "ACTIVE: FINDMY"
                }
            }
        }

        // A 128-bit service UUID in this packet means an app is in the
        // foreground (overflow type 0x01 present); this also calibrates
        // the Nearby Info lock bit via PhoneState below.
        if (msgs.any { it.type == 0x01 }) {
            val vendor = ctx.serviceUuids.filter { it.length == 36 }.sorted()
            if (vendor.isNotEmpty()) {
                val app = (AppleContinuity.APP_UUIDS[vendor.first()] ?: vendor.first()).uppercase()
                ctx.intel.add("APP IN FOREGROUND: $app (PHONE UNLOCKED)")
            }
        }

        if (ctx.detectedType == null) {
            ctx.detectedType = msgs.firstNotNullOfOrNull { tlv ->
                LABELS[tlv.type]
            } ?: "Apple Device"
        }
        // Surface a plain STATUS: tag as state when no stronger state was set.
        if (ctx.state == null) {
            ctx.intel.filter { it.startsWith("STATUS: ") }.lastOrNull()?.let { ctx.state = it }
        }

        phoneState.applyTo(ctx)
    }

    private companion object {
        // Most specific first, as in upstream's _APPLE_LABELS.
        val LABELS = mapOf(
            0x09 to "AirPlay Target",
            0x07 to "Apple AirPods / Beats",
            0x05 to "Apple AirDrop",
            0x0E to "Apple Instant Hotspot",
            0x0F to "Apple Nearby Action",
            0x0C to "Apple Device (Handoff)",
        )
    }
}
