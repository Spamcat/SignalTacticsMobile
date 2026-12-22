package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Teltonika FM-series GPS trackers, named <model>_<serial>. Ported from upstream `decoders/passive.py`. */
class TeltonikaGpsDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val name = ctx.name ?: ""
        if (!Regex("^FM[A-Z]\\d{3}_\\d+", RegexOption.IGNORE_CASE).containsMatchIn(name)) return
        val model = Regex("^(FM[A-Z]\\d{3})", RegexOption.IGNORE_CASE).find(name)?.groupValues?.get(1)?.uppercase() ?: "FM"
        if (ctx.detectedType == null) ctx.detectedType = "Teltonika $model Vehicle GPS"
        if (ctx.bleClass == null) ctx.bleClass = "Vehicle"
        ctx.intel.add("TELTONIKA $model")
    }
}
