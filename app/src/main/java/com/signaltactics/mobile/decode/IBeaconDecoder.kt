package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/**
 * iBeacon, ported from Theengs `iBeacon_json.h` (Apple company 0x004C,
 * condition "4c000215"). The Theengs condition length 50 is hex chars,
 * i.e. 25 bytes including the company id; the payload here excludes the
 * id, so it is 23 bytes (25-byte payloads with trailing padding are
 * also accepted). Byte offsets are relative to the payload without the
 * id: type/length `02 15` at 0-1, UUID 16 bytes at 2, major BE int16
 * at 18, minor BE int16 at 20, txPower signed byte at 22.
 * Source labels preserved: brand "GENERIC", model "iBeacon",
 * model_id "IBEACON", properties uuid / major / minor / txpower.
 */
class IBeaconDecoder : Decoder {

    override fun decode(ctx: DecodeContext) {
        val payload = ctx.manufacturerData[COMPANY_ID] ?: return
        if (payload.size < 23) return
        if (payload[0] != 0x02.toByte() || payload[1] != 0x15.toByte()) return
        ctx.detectedType = "iBeacon"
        val uuidHex = payload.copyOfRange(2, 18).joinToString("") { "%02X".format(it.toInt() and 0xFF) }
        val uuid = "${uuidHex.substring(0, 8)}-${uuidHex.substring(8, 12)}-${uuidHex.substring(12, 16)}-" +
            "${uuidHex.substring(16, 20)}-${uuidHex.substring(20, 32)}"
        val major = uint16BE(payload, 18)
        val minor = uint16BE(payload, 20)
        val txPower = payload[22].toInt() // signed byte
        ctx.intel.add("UUID: $uuid")
        ctx.intel.add("MAJOR: $major")
        ctx.intel.add("MINOR: $minor")
        ctx.intel.add("TXPOWER: $txPower dBm")
        emit(ctx, "STATUS: IBEACON (MAJOR $major / MINOR $minor)")
    }

    private fun emit(ctx: DecodeContext, state: String) {
        ctx.state = state
        ctx.intel.add(state)
    }

    private fun uint16BE(b: ByteArray, i: Int) = ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)

    companion object {
        const val COMPANY_ID = 0x004C
    }
}
