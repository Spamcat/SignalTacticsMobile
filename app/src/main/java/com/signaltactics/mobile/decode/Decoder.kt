package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Mutates [ctx] in place, like upstream's `run_passive()` decoders. */
fun interface Decoder {
    fun decode(ctx: DecodeContext)
}
