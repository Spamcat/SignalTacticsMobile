package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Time source, injected so the 120 s debounce can be tested with a fake clock. */
fun interface Clock {
    fun nowMs(): Long
}

/**
 * Samsung TV (company `0x0075`) and deep-sleep SOC radio (`0x001D` / `0x000F`),
 * ported from upstream `decoders/passive.py`.
 */
class SamsungTvDecoder(
    private val clock: Clock = Clock { System.currentTimeMillis() },
) : Decoder {

    private val lastActiveMs = HashMap<String, Long>()
    private val lastArtMs = HashMap<String, Long>()

    override fun decode(ctx: DecodeContext) {
        val samsungHex = ctx.mfgHex(0x0075)
        if (samsungHex != null && samsungHex.startsWith("4204")) {
            ctx.detectedType = "Samsung SmartTV"
            if (samsungHex.length >= 8) {
                val stateByte = samsungHex.substring(6, 8)
                val now = clock.nowMs()
                when (stateByte) {
                    "20" -> {
                        remember(lastActiveMs, ctx.address, now)
                        emit(ctx, "STATUS: SCREEN ON / ACTIVE")
                    }
                    "01" -> {
                        val lastActive = lastActiveMs[ctx.address] ?: 0L
                        if (now - lastActive < ACTIVE_WINDOW_MS) {
                            emit(ctx, "STATUS: SCREEN ON / ACTIVE")
                        } else if ((ctx.name ?: "").uppercase().contains("FRAME")) {
                            remember(lastArtMs, ctx.address, now)
                            emit(ctx, "STATUS: ART MODE / STANDBY")
                        } else {
                            emit(ctx, "STATUS: STANDBY / SCREEN OFF")
                        }
                    }
                    "80" -> emit(ctx, "STATUS: IDLE / BACKGROUND")
                    else -> emit(ctx, "STATUS: UNKNOWN (0x$stateByte)")
                }
            }
            return
        }

        for (companyId in intArrayOf(0x001D, 0x000F)) {
            if (ctx.mfgHex(companyId) == "00014C") {
                if (isRecentlyActive(ctx.address, clock.nowMs())) return
                ctx.detectedType = if (
                    listOf("TV", "FRAME", "SAMSUNG").any {
                        (ctx.name ?: "").uppercase().contains(it)
                    }
                ) {
                    "Samsung SmartTV"
                } else {
                    "SmartTV Radio (Deep Sleep)"
                }
                emit(ctx, "STATUS: DEEP SLEEP (SOC OFF)")
                return
            }
        }
    }

    private fun isRecentlyActive(address: String, now: Long): Boolean =
        isRecent(lastActiveMs[address], now) || isRecent(lastArtMs[address], now)

    private fun isRecent(timestamp: Long?, now: Long): Boolean =
        timestamp != null && now - timestamp < ACTIVE_WINDOW_MS

    private fun remember(map: MutableMap<String, Long>, address: String, now: Long) {
        if (map.size >= MAX_TRACKED) map.clear()
        map[address] = now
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
