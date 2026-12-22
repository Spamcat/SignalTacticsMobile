package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Ruuvi environmental tags (company 0x0499), ported from upstream `decoders/passive.py`. */
class RuuviTagDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if (!ctx.manufacturerData.containsKey(0x0499)) return
        if (ctx.detectedType == null) ctx.detectedType = "Ruuvi Sensor"
        if (ctx.icon == null) ctx.icon = "network-wireless"
        ctx.intel.add("RUUVI TAG")
    }
}
