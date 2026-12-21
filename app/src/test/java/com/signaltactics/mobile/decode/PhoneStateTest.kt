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
        assertEquals(listOf("PHONE: LOCKED"),
            lockTags(phone.applyLockState(addr, mutableListOf(ni(0x3B, "AABBCC")), 20_000L)))
        assertEquals(listOf("PHONE: UNLOCKED"),
            lockTags(phone.applyLockState(addr, mutableListOf(ni(0x33, "AABBCC")), 21_000L)))
    }

    @Test fun `no label before learning`() {
        assertEquals(emptyList<String>(),
            lockTags(phone.applyLockState(addr, mutableListOf(ni(0x3B, "AABBCC")), 1_000L)))
    }

    @Test fun `new key period gives no label`() {
        learn(0x33, "AABBCC")
        assertEquals(emptyList<String>(),
            lockTags(phone.applyLockState(addr, mutableListOf(ni(0x3B, "DDEEFF")), 30_000L)))
    }

    @Test fun `learning needs a recent handoff burst`() {
        phone.applyLockState(addr, mutableListOf(ni(0x33, "AABBCC")), 10_000L) // no Handoff
        phone.applyLockState(addr, mutableListOf(foreground), 10_500L)
        phone.applyLockState(addr, mutableListOf(ni(0x33, "AABBCC"), handoff), 20_000L)
        phone.applyLockState(addr, mutableListOf(foreground), 30_000L) // 10 s later
        assertFalse(phone.lockCal.containsKey(addr))
    }

    @Test fun `foreground alone forces unlocked and never gives both labels`() {
        phone.lockCal[addr] = PhoneState.Calibration("AABBCC", 0x00)
        val tags = phone.applyLockState(addr, mutableListOf(ni(0x3B, "AABBCC"), foreground), 5_000L)
        assertEquals(listOf("PHONE: UNLOCKED"), lockTags(tags))
        // foreground with no prior Nearby Info at all still unlocks
        val alone = phone.applyLockState("OTHER", mutableListOf(foreground), 5_000L)
        assertEquals(listOf("PHONE: UNLOCKED"), lockTags(alone))
    }

    @Test fun `foreground exactly 3s after handoff calibrates, 3s+1 does not`() {
        phone.applyLockState(addr, mutableListOf(ni(0x33, "AABBCC"), handoff), 10_000L)
        phone.applyLockState(addr, mutableListOf(foreground), 13_000L)
        assertTrue(phone.lockCal.containsKey(addr))

        phone.reset()
        phone.applyLockState(addr, mutableListOf(ni(0x33, "AABBCC"), handoff), 10_000L)
        phone.applyLockState(addr, mutableListOf(foreground), 13_001L)
        assertFalse(phone.lockCal.containsKey(addr))
    }

    @Test fun `applyTo sets ctx state from intel`() {
        learn(0x33, "AABBCC")
        val ctx = ctxWithIntel(ni(0x3B, "AABBCC"))
        phone.applyTo(ctx)
        assertEquals("PHONE: LOCKED", ctx.state)
        assertTrue(ctx.intel.contains("PHONE: LOCKED"))
    }

    private fun ctxWithIntel(vararg tags: String) =
        com.signaltactics.mobile.data.DecodeContext(
            address = addr, timestampMs = 20_000L, intel = tags.toMutableList())
}
