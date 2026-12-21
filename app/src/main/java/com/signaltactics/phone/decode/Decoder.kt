package com.signaltactics.phone.decode

import com.signaltactics.phone.data.DecodeContext

/** Mutates [ctx] in place, like upstream's `run_passive()` decoders. */
fun interface Decoder {
    fun decode(ctx: DecodeContext)
}
