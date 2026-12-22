package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Govee lights/sensors, named <Govee|GBK|ihoment>_<H-model>_<id>. Ported from upstream `decoders/passive.py`. */
class GoveeDeviceDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val name = ctx.name ?: ""
        if (!Regex("^(Govee|GBK|ihoment)_H\\w+", RegexOption.IGNORE_CASE).containsMatchIn(name)) return
        val model = Regex("^(?:Govee|GBK|ihoment)_(H\\w+?)(?:_|$)", RegexOption.IGNORE_CASE).find(name)?.groupValues?.get(1) ?: return
        if (ctx.detectedType == null) ctx.detectedType = "Govee ${model.uppercase()} Smart Light / Sensor"
        if (ctx.bleClass == null) ctx.bleClass = "Lighting"
        ctx.intel.add("GOVEE")
    }
}
