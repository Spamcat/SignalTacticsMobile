package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** VeSync / Etekcity appliances (company 0x06D0), model in the name. Ported from upstream `decoders/passive.py`. */
class VesyncDeviceDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if (!ctx.manufacturerData.containsKey(0x06D0)) return
        val name = (ctx.name ?: "").trim()
        val label = if (name.uppercase().startsWith("CAF-")) "Cosori Air Fryer (VeSync)" else "VeSync Appliance (Levoit / Cosori)"
        if (ctx.detectedType == null) ctx.detectedType = label
        if (ctx.bleClass == null) ctx.bleClass = "Appliance"
        ctx.intel.add("ETEKCITY / VESYNC")
        if (name.isNotEmpty()) ctx.intel.add("MODEL: $name")
    }
}
