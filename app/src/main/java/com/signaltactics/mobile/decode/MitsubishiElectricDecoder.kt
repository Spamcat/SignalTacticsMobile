package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Mitsubishi Electric (company 0x0014); MELCloud heat-pump adapters named L/A_MitsubishiAdp. Ported from upstream `decoders/passive.py`. */
class MitsubishiElectricDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if (!ctx.manufacturerData.containsKey(0x0014)) return
        val name = ctx.name ?: ""
        if ("MITSUBISHIADP" in name.uppercase().replace(" ", "")) {
            if (ctx.detectedType == null) ctx.detectedType = "Mitsubishi Electric Heat Pump Wi-Fi Adapter"
            if (ctx.bleClass == null) ctx.bleClass = "Smart Home"
            ctx.intel.add("MITSUBISHI ELECTRIC / MELCLOUD")
        } else {
            if (ctx.detectedType == null) ctx.detectedType = "Mitsubishi Electric Device"
            ctx.intel.add("MITSUBISHI ELECTRIC")
        }
    }
}
