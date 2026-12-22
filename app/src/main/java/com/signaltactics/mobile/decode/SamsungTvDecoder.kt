package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Time source, injected so stateful stores (e.g. [com.signaltactics.mobile.store.DeviceStore]) can be tested with a fake clock. */
fun interface Clock {
    fun nowMs(): Long
}

/**
 * Explicit per-address state for a Samsung TV, keyed by address.
 * Transitions are driven solely by the packet's [DecodeContext.timestampMs]
 * (no wall clock), and expired entries are pruned individually.
 */
enum class SamsungTvState {
    Active, Recent, Art, Standby, Idle, DeepSleep,
}

/**
 * Samsung TV (company `0x0075`) and deep-sleep SOC radio (`0x001D` / `0x000F`),
 * ported from upstream `decoders/passive.py`.
 *
 * State machine per address:
 * `20` -> Active; `01` with a fresh Active entry -> Recent (still reported
 * ACTIVE); `01` after expiry -> Art (FRAME name) or Standby; `80` -> Idle;
 * deep-sleep payload -> DeepSleep, suppressed while a fresh Active/Recent/Art
 * entry exists. Entries older than [ACTIVE_WINDOW_MS] are pruned on each
 * packet; the cap is enforced by pruning the eldest entry, never by clearing.
 */
class SamsungTvDecoder : Decoder {

    internal data class Entry(val state: SamsungTvState, val timestampMs: Long)

    internal val entries = LinkedHashMap<String, Entry>()

    override fun decode(ctx: DecodeContext) {
        val now = ctx.timestampMs
        prune(now)
        val samsungHex = ctx.mfgHex(0x0075)
        if (samsungHex != null && samsungHex.startsWith("4204")) {
            ctx.detectedType = "Samsung SmartTV"
            if (samsungHex.length >= 8) {
                val stateByte = samsungHex.substring(6, 8)
                when (stateByte) {
                    "20" -> {
                        remember(ctx.address, SamsungTvState.Active, now)
                        emit(ctx, "STATUS: SCREEN ON / ACTIVE")
                    }
                    "01" -> {
                        val entry = entries[ctx.address]
                        if (entry?.state == SamsungTvState.Active) {
                            remember(ctx.address, SamsungTvState.Recent, now)
                            emit(ctx, "STATUS: SCREEN ON / ACTIVE")
                        } else if ((ctx.name ?: "").uppercase().contains("FRAME")) {
                            remember(ctx.address, SamsungTvState.Art, now)
                            emit(ctx, "STATUS: ART MODE / STANDBY")
                        } else {
                            remember(ctx.address, SamsungTvState.Standby, now)
                            emit(ctx, "STATUS: STANDBY / SCREEN OFF")
                        }
                    }
                    "80" -> {
                        remember(ctx.address, SamsungTvState.Idle, now)
                        emit(ctx, "STATUS: IDLE / BACKGROUND")
                    }
                    else -> emit(ctx, "STATUS: UNKNOWN (0x$stateByte)")
                }
            }
            return
        }

        for (companyId in intArrayOf(0x001D, 0x000F)) {
            if (ctx.mfgHex(companyId) == "00014C") {
                val entry = entries[ctx.address]
                if (entry != null && entry.state in setOf(
                    SamsungTvState.Active, SamsungTvState.Recent, SamsungTvState.Art,
                )) return
                ctx.detectedType = if (
                    listOf("TV", "FRAME", "SAMSUNG").any {
                        (ctx.name ?: "").uppercase().contains(it)
                    }
                ) {
                    "Samsung SmartTV"
                } else {
                    "SmartTV Radio (Deep Sleep)"
                }
                remember(ctx.address, SamsungTvState.DeepSleep, now)
                emit(ctx, "STATUS: DEEP SLEEP (SOC OFF)")
                return
            }
        }
    }

    private fun prune(now: Long) {
        val iterator = entries.entries.iterator()
        while (iterator.hasNext()) {
            if (now - iterator.next().value.timestampMs >= ACTIVE_WINDOW_MS) iterator.remove()
        }
    }

    private fun remember(address: String, state: SamsungTvState, now: Long) {
        prune(now)
        if (!entries.containsKey(address) && entries.size >= MAX_TRACKED) {
            entries.remove(entries.entries.first().key)
        }
        entries.remove(address)
        entries[address] = Entry(state, now)
    }

    private fun emit(ctx: DecodeContext, state: String) {
        ctx.state = state
        ctx.intel.add(state)
    }

    companion object {
        private const val ACTIVE_WINDOW_MS = 120_000L
        private const val MAX_TRACKED = 5000
    }
}
