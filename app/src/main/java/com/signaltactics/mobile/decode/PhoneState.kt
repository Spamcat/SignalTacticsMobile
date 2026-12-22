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
 * Explicit per-address state machine, driven only by the packet's
 * [timestampMs] (never the wall clock, so no clock skew):
 *   Uncalibrated --HANDOFF Nearby Info--> PendingHandoff
 *   PendingHandoff --foreground within 3s--> Calibrated
 *   Calibrated --tag change or age > 24h--> Uncalibrated (or PendingHandoff
 *     if the packet itself carries HANDOFF)
 * Negative packet times, and packet times earlier than the recorded
 * pending/calibration time, are rejected (state expires, no label).
 */
class PhoneState {
    sealed class State {
        data object Uncalibrated : State()
        data class PendingHandoff(
            val tag: String,
            val timeMs: Long,
            val unlockedBitValue: Int,
        ) : State()
        data class Calibrated(
            val tag: String,
            val unlockedBitValue: Int,
            val calibratedAtMs: Long,
        ) : State()
    }

    /** Single per-address state; absent means [State.Uncalibrated]. */
    val states: MutableMap<String, State> = mutableMapOf()

    fun stateFor(address: String): State = states[address] ?: State.Uncalibrated

    /** [stateFor] with expiry/skew judged at packet time [nowMs]. */
    fun stateFor(address: String, nowMs: Long): State {
        if (nowMs < 0) return State.Uncalibrated
        return when (val s = stateFor(address)) {
            is State.Calibrated ->
                if (nowMs - s.calibratedAtMs < 0 || nowMs - s.calibratedAtMs > CALIBRATION_EXPIRY_MS)
                    State.Uncalibrated else s
            is State.PendingHandoff ->
                if (nowMs - s.timeMs < 0) State.Uncalibrated else s
            State.Uncalibrated -> State.Uncalibrated
        }
    }

    fun reset() = states.clear()

    /** Add `PHONE: LOCKED` / `PHONE: UNLOCKED` to [tags] in place when known. */
    fun applyLockState(address: String, tags: MutableList<String>, nowMs: Long): MutableList<String> {
        // Negative packet times are rejected outright: no transition, no label.
        if (nowMs < 0) return tags

        // Expire by packet time only: skewed (earlier) or >24h-old calibrations
        // fall back to Uncalibrated before this packet is considered.
        var state = stateFor(address, nowMs)

        val ni = nearbyInfo(tags)
        if (ni != null) {
            val (status, tag) = ni
            val hasHandoff = tags.any { it.startsWith("HANDOFF:") }
            state = when (state) {
                is State.Calibrated ->
                    if (state.tag == tag) state
                    else if (hasHandoff) State.PendingHandoff(tag, nowMs, status and LOCK_BIT)
                    else State.Uncalibrated
                is State.PendingHandoff, State.Uncalibrated ->
                    if (hasHandoff) State.PendingHandoff(tag, nowMs, status and LOCK_BIT)
                    else State.Uncalibrated
            }
            if (state is State.Calibrated && state.tag == tag) {
                tags.add(
                    if ((status and LOCK_BIT) == state.unlockedBitValue) "PHONE: UNLOCKED" else "PHONE: LOCKED"
                )
            }
        }

        if (tags.any { it.startsWith("APP IN FOREGROUND:") }) {
            val pending = state as? State.PendingHandoff
            state = when {
                pending != null && 0L <= nowMs - pending.timeMs &&
                    nowMs - pending.timeMs <= LOCK_CAL_WINDOW_MS ->
                    State.Calibrated(pending.tag, pending.unlockedBitValue, nowMs)
                pending != null -> State.Uncalibrated // window missed: pending expires
                else -> state
            }
            // An app on screen outranks an older calibration: never both labels.
            while ("PHONE: LOCKED" in tags) tags.remove("PHONE: LOCKED")
            if ("PHONE: UNLOCKED" !in tags) tags.add("PHONE: UNLOCKED")
        }

        states[address] = state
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
        const val CALIBRATION_EXPIRY_MS = 24L * 60L * 60L * 1000L

        private val NI_RAW = Regex("""NEARBY INFO RAW: STATUS ([0-9A-F]{2}) FLAGS [0-9A-F]{2} TAG ([0-9A-F]{6})""")

        /** (status byte, 3-byte tag hex) from a packet's tags, or null. */
        fun nearbyInfo(tags: Iterable<String>): Pair<Int, String>? =
            tags.mapNotNull { NI_RAW.matchEntire(it) }.firstOrNull()
                ?.let { it.groupValues[1].toInt(16) to it.groupValues[2] }
    }
}
