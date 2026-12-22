package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Microsoft (0x0006): Swift Pair beacons, ported from upstream `microsoft_swift_pair`. */
class MicrosoftSwiftPairDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val payloadHex = ctx.mfgHex(0x0006) ?: return
        ctx.detectedType = ctx.detectedType ?: "Microsoft Device"
        ctx.icon = ctx.icon ?: "computer"
        if (payloadHex.length >= 2 && payloadHex.substring(0, 2) in setOf("01", "02", "03")) {
            ctx.intel.add("SWIFT PAIR (pairing)")
        }
    }
}
