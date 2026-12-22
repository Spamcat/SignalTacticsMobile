package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Nespresso Vertuo machines (company 0x2502, name must confirm VERTUO). Ported from upstream `decoders/passive.py`. */
class NespressoVertuoDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if (!ctx.manufacturerData.containsKey(0x2502)) return
        if ("VERTUO" !in (ctx.name ?: "").uppercase()) return
        if (ctx.detectedType == null) ctx.detectedType = "Nespresso Vertuo"
        if (ctx.bleClass == null) ctx.bleClass = "Appliance"
        ctx.intel.add("NESPRESSO VERTUO")
    }
}
