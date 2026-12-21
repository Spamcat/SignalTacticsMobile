package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/**
 * Runs every registered decoder in registration order, swallowing each
 * exception so a broken decoder never crashes the scanner (upstream
 * `run_passive()`).
 */
class DecoderRegistry(decoders: List<Decoder> = emptyList()) {
    private val decoders = decoders.toMutableList()

    fun register(decoder: Decoder) {
        decoders.add(decoder)
    }

    fun runAll(ctx: DecodeContext) {
        for (decoder in decoders) {
            try {
                decoder.decode(ctx)
            } catch (e: Exception) {
                // A broken decoder must never crash the scanner.
            }
        }
    }
}
