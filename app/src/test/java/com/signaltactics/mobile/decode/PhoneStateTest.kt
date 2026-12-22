package com.signaltactics.mobile.decode

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PhoneStateTest {
    private val phone = PhoneState()
    private val addr = "TEST-PHONE"
    private val ni = { status: Int, tag: String ->
        "NEARBY INFO RAW: STATUS ${"%02X".format(status)} FLAGS 1C TAG $tag"
    }
    private val handoff = "HANDOFF: SEQ 0x00B9, CLIPBOARD COPY NO"
    private val foreground = "APP IN FOREGROUND: SPOTIFY (PHONE UNLOCKED)"

    private fun lockTags(tags: List<String>) = tags.filter { it.startsWith("PHONE:") }

    private fun learn(status: Int, tag: String, t: Long = 10_000L) {
        phone.applyLockState(addr, mutableListOf(ni(status, tag), handoff), t)
        phone.applyLockState(addr, mutableListOf(foreground), t + 500L)
    }

    @Before fun reset() = phone.reset()

    @Test fun `learns and reads - 0x33 unlocked, 0x3B locked`() {
        learn(0x33, "AABBCC")
        assertEquals(
            PhoneState.State.Calibrated("AABBCC", 0x00, 10_500L), phone.stateFor(addr))
        assertEquals(listOf("PHONE: LOCKED"),
            lockTags(phone.applyLockState(addr, mutableListOf(ni(0x3B, "AABBCC")), 20_000L)))
        assertEquals(listOf("PHONE: UNLOCKED"),
            lockTags(phone.applyLockState(addr, mutableListOf(ni(0x33, "AABBCC")), 21_000L)))
    }

    @Test fun `handoff enters PendingHandoff, foreground within 3s calibrates`() {
        phone.applyLockState(addr, mutableListOf(ni(0x33, "AABBCC"), handoff), 10_000L)
        assertEquals(
            PhoneState.State.PendingHandoff("AABBCC", 10_000L, 0x00), phone.stateFor(addr))
        phone.applyLockState(addr, mutableListOf(foreground), 12_999L)
        assertEquals(
            PhoneState.State.Calibrated("AABBCC", 0x00, 12_999L), phone.stateFor(addr))
        assertEquals(listOf("PHONE: LOCKED"),
            lockTags(phone.applyLockState(addr, mutableListOf(ni(0x3B, "AABBCC")), 20_000L)))
    }

    @Test fun `no label before learning`() {
        assertEquals(PhoneState.State.Uncalibrated, phone.stateFor(addr))
        assertEquals(emptyList<String>(),
            lockTags(phone.applyLockState(addr, mutableListOf(ni(0x3B, "AABBCC")), 1_000L)))
        assertEquals(PhoneState.State.Uncalibrated, phone.stateFor(addr))
    }

    @Test fun `new key period gives no label and expires calibration on tag change`() {
        learn(0x33, "AABBCC")
        assertEquals(emptyList<String>(),
            lockTags(phone.applyLockState(addr, mutableListOf(ni(0x3B, "DDEEFF")), 30_000L)))
        assertEquals(PhoneState.State.Uncalibrated, phone.stateFor(addr))
        // A handoff burst for the new tag becomes a pending handoff, not a label.
        phone.applyLockState(addr, mutableListOf(ni(0x33, "DDEEFF"), handoff), 31_000L)
        assertEquals(
            PhoneState.State.PendingHandoff("DDEEFF", 31_000L, 0x00), phone.stateFor(addr))
        phone.applyLockState(addr, mutableListOf(foreground), 31_500L)
        assertEquals(
            PhoneState.State.Calibrated("DDEEFF", 0x00, 31_500L), phone.stateFor(addr))
        assertEquals(listOf("PHONE: LOCKED"),
            lockTags(phone.applyLockState(addr, mutableListOf(ni(0x3B, "DDEEFF")), 32_000L)))
    }

    @Test fun `learning needs a recent handoff burst`() {
        phone.applyLockState(addr, mutableListOf(ni(0x33, "AABBCC")), 10_000L) // no Handoff
        assertEquals(PhoneState.State.Uncalibrated, phone.stateFor(addr))
        phone.applyLockState(addr, mutableListOf(foreground), 10_500L)
        assertEquals(PhoneState.State.Uncalibrated, phone.stateFor(addr))
        phone.applyLockState(addr, mutableListOf(ni(0x33, "AABBCC"), handoff), 20_000L)
        phone.applyLockState(addr, mutableListOf(foreground), 30_000L) // 10 s later
        assertEquals(PhoneState.State.Uncalibrated, phone.stateFor(addr))
    }

    @Test fun `foreground alone forces unlocked and never gives both labels`() {
        phone.states[addr] = PhoneState.State.Calibrated("AABBCC", 0x00, 0L)
        val tags = phone.applyLockState(addr, mutableListOf(ni(0x3B, "AABBCC"), foreground), 5_000L)
        assertEquals(listOf("PHONE: UNLOCKED"), lockTags(tags))
        // foreground with no prior Nearby Info at all still unlocks
        val alone = phone.applyLockState("OTHER", mutableListOf(foreground), 5_000L)
        assertEquals(listOf("PHONE: UNLOCKED"), lockTags(alone))
        assertEquals(PhoneState.State.Uncalibrated, phone.stateFor("OTHER"))
    }

    @Test fun `foreground exactly 3s after handoff calibrates, 3s+1 does not`() {
        phone.applyLockState(addr, mutableListOf(ni(0x33, "AABBCC"), handoff), 10_000L)
        phone.applyLockState(addr, mutableListOf(foreground), 13_000L)
        assertEquals(
            PhoneState.State.Calibrated("AABBCC", 0x00, 13_000L), phone.stateFor(addr))

        phone.reset()
        phone.applyLockState(addr, mutableListOf(ni(0x33, "AABBCC"), handoff), 10_000L)
        phone.applyLockState(addr, mutableListOf(foreground), 13_001L)
        assertEquals(PhoneState.State.Uncalibrated, phone.stateFor(addr))
    }

    @Test fun `calibration expires after 24h`() {
        learn(0x33, "AABBCC") // calibratedAtMs = 10_500
        val at24h = 10_500L + PhoneState.CALIBRATION_EXPIRY_MS
        assertEquals(listOf("PHONE: LOCKED"),
            lockTags(phone.applyLockState(addr, mutableListOf(ni(0x3B, "AABBCC")), at24h)))
        assertTrue(phone.stateFor(addr) is PhoneState.State.Calibrated)
        assertEquals(emptyList<String>(),
            lockTags(phone.applyLockState(addr, mutableListOf(ni(0x3B, "AABBCC")), at24h + 1L)))
        assertEquals(PhoneState.State.Uncalibrated, phone.stateFor(addr))
    }

    @Test fun `negative and skewed packet times are rejected`() {
        // Negative packet time: no label, no transition, foreground not forced.
        assertEquals(emptyList<String>(),
            lockTags(phone.applyLockState(addr, mutableListOf(ni(0x33, "AABBCC"), handoff), -1L)))
        assertEquals(PhoneState.State.Uncalibrated, phone.stateFor(addr))
        assertEquals(emptyList<String>(),
            lockTags(phone.applyLockState(addr, mutableListOf(foreground), -1L)))

        // Skewed foreground: earlier than the pending handoff, so no calibration
        // (foreground still forces UNLOCKED, but state stays Uncalibrated).
        phone.applyLockState(addr, mutableListOf(ni(0x33, "AABBCC"), handoff), 10_000L)
        val skewedFg = phone.applyLockState(addr, mutableListOf(foreground), 9_999L)
        assertEquals(listOf("PHONE: UNLOCKED"), lockTags(skewedFg))
        assertEquals(PhoneState.State.Uncalibrated, phone.stateFor(addr))

        // Skewed Nearby Info: earlier than the calibration time expires it.
        learn(0x33, "AABBCC") // calibratedAtMs = 10_500
        assertEquals(emptyList<String>(),
            lockTags(phone.applyLockState(addr, mutableListOf(ni(0x3B, "AABBCC")), 5_000L)))
        assertEquals(PhoneState.State.Uncalibrated, phone.stateFor(addr))
        // stateFor(address, nowMs) judges expiry/skew by packet time only.
        learn(0x33, "AABBCC")
        assertEquals(PhoneState.State.Uncalibrated, phone.stateFor(addr, 5_000L))
        assertTrue(phone.stateFor(addr, 20_000L) is PhoneState.State.Calibrated)
    }

    @Test fun `applyTo sets ctx state from intel`() {
        learn(0x33, "AABBCC")
        val ctx = ctxWithIntel(ni(0x3B, "AABBCC"))
        phone.applyTo(ctx)
        assertEquals("PHONE: LOCKED", ctx.state)
        assertTrue(ctx.intel.contains("PHONE: LOCKED"))
    }

    @Test fun `applyTo rejects negative packet time`() {
        val ctx = ctxWithIntel(ni(0x3B, "AABBCC"), timestampMs = -1L)
        phone.applyTo(ctx)
        assertEquals(null, ctx.state)
        assertFalse(ctx.intel.any { it.startsWith("PHONE:") })
    }

    private fun ctxWithIntel(vararg tags: String, timestampMs: Long = 20_000L) =
        com.signaltactics.mobile.data.DecodeContext(
            address = addr, timestampMs = timestampMs, intel = tags.toMutableList())
}
