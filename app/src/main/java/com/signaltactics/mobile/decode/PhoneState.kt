package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/**
 * Kotlin port of upstream `st_phone_state.apply_lock_state` (lock state only;
 * mobile-data / shown-state helpers are out of scope for this task).
 *
 * Nearby Info status bit 0x08 flips on every lock/unlock, but which value
 * means "unlocked" changes when the phone rotates keys. A Nearby Info packet
 * sent with a HANDOFF tag, followed within [LOCK_CAL_WINDOW_MS] by an
 * "APP IN FOREGROUND" packet, calibrates the bit for that 3-byte tag.
 * A foreground packet alone always forces `PHONE: UNLOCKED`; a new tag
 * invalidates the calibration, so uncalibrated packets get no label.
 *
 * All state is per-instance (upstream used module globals); tests use a
 * fresh instance or [reset].
 */
class PhoneState {
    data class Calibration(val tag: String, val unlockedBitValue: Int)

    data class LastNi(
        val timeMs: Long,
        val tag: String,
        val status: Int,
        val withHandoff: Boolean,
    )

    val lockCal: MutableMap<String, Calibration> = mutableMapOf()
    val lastNi: MutableMap<String, LastNi> = mutableMapOf()

    fun reset() {
        lockCal.clear()
        lastNi.clear()
    }

    /** Add `PHONE: LOCKED` / `PHONE: UNLOCKED` to [tags] in place when known. */
    fun applyLockState(address: String, tags: MutableList<String>, nowMs: Long): MutableList<String> {
        val ni = nearbyInfo(tags)
        if (ni != null) {
            val (status, tag) = ni
            lastNi[address] = LastNi(nowMs, tag, status, tags.any { it.startsWith("HANDOFF:") })
            val cal = lockCal[address]
            if (cal != null && cal.tag == tag) {
                tags.add(if ((status and LOCK_BIT) == cal.unlockedBitValue) "PHONE: UNLOCKED" else "PHONE: LOCKED")
            }
        }
        if (tags.any { it.startsWith("APP IN FOREGROUND:") }) {
            val last = lastNi[address]
            if (last != null && last.withHandoff && 0L <= nowMs - last.timeMs && nowMs - last.timeMs <= LOCK_CAL_WINDOW_MS) {
                lockCal[address] = Calibration(last.tag, last.status and LOCK_BIT)
            }
            // An app on screen outranks an older calibration: never both labels.
            while ("PHONE: LOCKED" in tags) tags.remove("PHONE: LOCKED")
            if ("PHONE: UNLOCKED" !in tags) tags.add("PHONE: UNLOCKED")
        }
        return tags
    }

    /** [applyLockState] on a context's intel, then reflect a PHONE label in [DecodeContext.state]. */
    fun applyTo(ctx: DecodeContext) {
        applyLockState(ctx.address, ctx.intel, ctx.timestampMs)
        ctx.intel.filter { it.startsWith("PHONE: ") }.lastOrNull()?.let { ctx.state = it }
    }

    companion object {
        const val LOCK_CAL_WINDOW_MS = 3_000L
        const val LOCK_BIT = 0x08

        private val NI_RAW = Regex("""NEARBY INFO RAW: STATUS ([0-9A-F]{2}) FLAGS [0-9A-F]{2} TAG ([0-9A-F]{6})""")

        /** (status byte, 3-byte tag hex) from a packet's tags, or null. */
        fun nearbyInfo(tags: Iterable<String>): Pair<Int, String>? =
            tags.mapNotNull { NI_RAW.matchEntire(it) }.firstOrNull()
                ?.let { it.groupValues[1].toInt(16) to it.groupValues[2] }
    }
}
