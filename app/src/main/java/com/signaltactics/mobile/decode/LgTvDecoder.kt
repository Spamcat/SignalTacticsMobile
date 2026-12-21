package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** LG Smart TV (company `0x00C4`, not `0x00C0`), ported from upstream `decoders/passive.py`. */
class LgTvDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val payload = ctx.manufacturerData[0x00C4] ?: return
        ctx.detectedType = "LG Smart TV"
        if (payload.size < 5) return
        val signature = payload.copyOfRange(2, 5).joinToString("") { "%02X".format(it) }
        val state = when {
            signature == "151317" -> "POWER: ON"
            signature == "141216" && ctx.serviceUuids.size > 2 -> "POWER: STANDBY (Ready)"
            signature == "141216" -> "POWER: DEEP STANDBY"
            else -> "STATE: $signature"
        }
        ctx.state = state
        ctx.intel.add(state)
    }
}
