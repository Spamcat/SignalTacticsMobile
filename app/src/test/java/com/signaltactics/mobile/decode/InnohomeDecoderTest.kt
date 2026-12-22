package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InnohomeDecoderTest {
    private fun ctx(cid: Int = 0x0A73, presetType: String? = null, presetClass: String? = null, presetIcon: String? = null) =
        DecodeContext(address = "AA:BB:CC:DD:EE:FF", rssi = -70,
            manufacturerData = mapOf(cid to byteArrayOf(0x01)),
            detectedType = presetType, bleClass = presetClass, icon = presetIcon)
    @Test fun `company 0A73 decodes`() {
        val c = ctx()
        InnohomeDecoder().decode(c)
        assertEquals("Innohome Safety Device", c.detectedType)
        assertEquals("Smart Home", c.bleClass)
        
        assertTrue(c.intel.contains("INNOHOME"))
        assertNull(c.state)
    }
    @Test fun `wrong company id leaves ctx untouched`() {
        val c = ctx(cid = 0x0A72)
        InnohomeDecoder().decode(c)
        assertNull(c.detectedType)
        assertEquals(emptyList<String>(), c.intel)
    }
    @Test fun `preserves preset type class and icon`() {
        val c = ctx(presetType = "Preset", presetClass = "PresetClass", presetIcon = "preset-icon")
        InnohomeDecoder().decode(c)
        assertEquals("Preset", c.detectedType)
        assertEquals("PresetClass", c.bleClass)
        assertEquals("preset-icon", c.icon)
        assertTrue(c.intel.contains("INNOHOME"))
    }
}
