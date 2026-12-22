package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZaptecChargerDecoderTest {
    private fun ctx(name: String?) = DecodeContext(address = "AA:BB:CC:DD:EE:FF", name = name, rssi = -70)
    @Test fun `ZCS is Pro with station`() {
        val c = ctx("ZCS123456 P2"); ZaptecChargerDecoder().decode(c)
        assertEquals("Zaptec Pro EV Charger", c.detectedType); assertEquals("EV Charger", c.bleClass)
        assertTrue(c.intel.contains("STATION: P2"))
    }
    @Test fun `GPN is Go2 without station`() {
        val c = ctx("GPN123456"); ZaptecChargerDecoder().decode(c)
        assertEquals("Zaptec Go2 EV Charger", c.detectedType)
        assertFalse(c.intel.any { it.startsWith("STATION:") })
    }
    @Test fun `ZAP is Go with spaced station`() {
        val c = ctx("ZAP123456 Garage"); ZaptecChargerDecoder().decode(c)
        assertEquals("Zaptec Go EV Charger", c.detectedType); assertTrue(c.intel.contains("STATION: Garage"))
    }
    @Test fun `unknown prefix leaves ctx untouched`() {
        val c = ctx("XYZ123456"); ZaptecChargerDecoder().decode(c); assertNull(c.detectedType)
    }
}
