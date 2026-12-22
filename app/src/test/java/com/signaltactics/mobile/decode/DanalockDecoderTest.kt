package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DanalockDecoderTest {
    private fun ctx(cid: Int = 0x01C8, presetType: String? = null, presetClass: String? = null, presetIcon: String? = null) =
        DecodeContext(address = "AA:BB:CC:DD:EE:FF", rssi = -70,
            manufacturerData = mapOf(cid to byteArrayOf(0x01)),
            detectedType = presetType, bleClass = presetClass, icon = presetIcon)
    @Test fun `company 01C8 decodes`() {
        val c = ctx()
        DanalockDecoder().decode(c)
        assertEquals("Danalock Smart Lock", c.detectedType)
        assertEquals("Smart Home", c.bleClass)
        
        assertTrue(c.intel.contains("POLY-CONTROL / DANALOCK"))
        assertNull(c.state)
    }
    @Test fun `wrong company id leaves ctx untouched`() {
        val c = ctx(cid = 0x01C9)
        DanalockDecoder().decode(c)
        assertNull(c.detectedType)
        assertEquals(emptyList<String>(), c.intel)
    }
    @Test fun `preserves preset type class and icon`() {
        val c = ctx(presetType = "Preset", presetClass = "PresetClass", presetIcon = "preset-icon")
        DanalockDecoder().decode(c)
        assertEquals("Preset", c.detectedType)
        assertEquals("PresetClass", c.bleClass)
        assertEquals("preset-icon", c.icon)
        assertTrue(c.intel.contains("POLY-CONTROL / DANALOCK"))
    }
}
