package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** OBDeleven diagnostic dongles, named "OBDeleven <generation>". Ported from upstream `decoders/passive.py`. */
class ObdelevenDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if (!Regex("^OBDeleven", RegexOption.IGNORE_CASE).containsMatchIn(ctx.name ?: "")) return
        if (ctx.detectedType == null) ctx.detectedType = "OBDeleven OBD-II Diagnostic Dongle"
        if (ctx.bleClass == null) ctx.bleClass = "Vehicle"
        ctx.intel.add("OBDELEVEN")
    }
}
