package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuuviTagDecoderTest {
    private fun ctx(cid: Int = 0x0499) = DecodeContext(address = "AA:BB:CC:DD:EE:FF", rssi = -70,
        manufacturerData = mapOf(cid to byteArrayOf(0x01)))
    @Test fun `0499 is Ruuvi Sensor`() {
        val c = ctx(); RuuviTagDecoder().decode(c)
        assertEquals("Ruuvi Sensor", c.detectedType)
        assertEquals("network-wireless", c.icon)
        assertNull(c.bleClass)
        assertTrue(c.intel.contains("RUUVI TAG"))
    }
    @Test fun `wrong company id leaves ctx untouched`() {
        val c = ctx(cid = 0x0498); RuuviTagDecoder().decode(c)
        assertNull(c.detectedType); assertEquals(emptyList<String>(), c.intel)
    }
    @Test fun `preserves preset type and icon`() {
        val c = DecodeContext(address = "AA:BB:CC:DD:EE:FF", rssi = -70,
            manufacturerData = mapOf(0x0499 to byteArrayOf(1)), detectedType = "Preset", icon = "preset")
        RuuviTagDecoder().decode(c)
        assertEquals("Preset", c.detectedType); assertEquals("preset", c.icon)
        assertTrue(c.intel.contains("RUUVI TAG"))
    }
}
