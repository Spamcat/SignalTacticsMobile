package com.signaltactics.mobile.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdvertisementTest {
    private fun ad(mfg: ByteArray = byteArrayOf(0x42, 0x04)) = Advertisement(
        address = "AA:BB:CC:DD:EE:FF",
        name = "TestDevice",
        rssi = -70,
        txPower = -59,
        manufacturerData = mapOf(0x0075 to mfg),
        serviceUuids = listOf("0000FE0F-0000-1000-8000-00805F9B34FB"),
        serviceData = mapOf("0000FE0F-0000-1000-8000-00805F9B34FB" to byteArrayOf(1, 2, 3)),
        timestampMs = 123L,
    )

    @Test fun `equal ByteArray contents compare equal`() {
        assertEquals(ad(), ad())
    }

    @Test fun `different ByteArray contents compare unequal`() {
        assertNotEquals(ad(byteArrayOf(0x42, 0x04)), ad(byteArrayOf(0x42, 0x05)))
    }

    @Test fun `equal advertisements have equal hashCodes`() {
        assertEquals(ad().hashCode(), ad().hashCode())
    }

    @Test fun `extra manufacturer entry compares unequal`() {
        val extra = ad().copy(manufacturerData = mapOf(0x0075 to byteArrayOf(0x42, 0x04), 0x004C to byteArrayOf(1)))
        assertNotEquals(ad(), extra)
    }

    @Test fun `mfgHex formats payload uppercase`() {
        assertEquals("4204", ad().mfgHex(0x0075))
        assertNull(ad().mfgHex(0x004C))
    }

    @Test fun `DecodeContext is mutable and built from Advertisement`() {
        val ctx = DecodeContext.from(ad())
        assertEquals("AA:BB:CC:DD:EE:FF", ctx.address)
        assertEquals("TestDevice", ctx.name)
        assertEquals(-70, ctx.rssi)
        assertEquals(-59, ctx.txPower)
        assertTrue(ctx.manufacturerData[0x0075]?.contentEquals(byteArrayOf(0x42, 0x04)) == true)
        assertEquals(1, ctx.serviceUuids.size)
        assertTrue(ctx.serviceData.isNotEmpty())
        ctx.detectedType = "Samsung SmartTV"
        ctx.icon = "tv"
        ctx.vendor = "Samsung"
        ctx.bleClass = "Audio/Video"
        ctx.intel.add("STATUS: SCREEN ON / ACTIVE")
        assertEquals("Samsung SmartTV", ctx.detectedType)
        assertEquals(listOf("STATUS: SCREEN ON / ACTIVE"), ctx.intel)
    }

    @Test fun `DeviceUi and Event hold task 16 fields`() {
        val ui = DeviceUi(
            address = "AA:BB:CC:DD:EE:FF", name = "TestDevice", type = "Samsung SmartTV",
            state = "STATUS: SCREEN ON / ACTIVE", stateKind = "ON", tags = listOf("tv"),
            smoothedRssi = -69.5, distanceM = 1.0, lastSeenMs = 123L, seenCount = 2, vendor = "Samsung",
        )
        assertEquals("Samsung SmartTV", ui.type)
        assertEquals(-69.5, ui.smoothedRssi!!, 0.0)
        assertEquals(2, ui.seenCount)
        val event = Event(456L, "AA:BB:CC:DD:EE:FF", "TestDevice", null, "STATUS: SCREEN ON / ACTIVE")
        assertEquals(456L, event.timestampMs)
        assertNull(event.oldState)
        assertEquals("STATUS: SCREEN ON / ACTIVE", event.newState)
    }
}
