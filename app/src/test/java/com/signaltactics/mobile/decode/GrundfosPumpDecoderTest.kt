package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GrundfosPumpDecoderTest {
    private fun ctx(uuid: String = "0000FE5D-0000-1000-8000-00805F9B34FB", presetType: String? = null, presetClass: String? = null, presetIcon: String? = null) =
        DecodeContext(address = "AA:BB:CC:DD:EE:FF", rssi = -70,
            serviceUuids = listOf(uuid), detectedType = presetType, bleClass = presetClass, icon = presetIcon)
    @Test fun `service FE5D decodes`() {
        val c = ctx()
        GrundfosPumpDecoder().decode(c)
        assertEquals("Grundfos Pump", c.detectedType)
        assertEquals("Appliance", c.bleClass)
        
        assertTrue(c.intel.contains("GRUNDFOS"))
    }
    @Test fun `other service UUID leaves ctx untouched`() {
        val c = ctx(uuid = "0000FE00-0000-1000-8000-00805F9B34FB")
        GrundfosPumpDecoder().decode(c)
        assertNull(c.detectedType)
        assertEquals(emptyList<String>(), c.intel)
    }
    @Test fun `preserves preset type class and icon`() {
        val c = ctx(presetType = "Preset", presetClass = "PresetClass", presetIcon = "preset-icon")
        GrundfosPumpDecoder().decode(c)
        assertEquals("Preset", c.detectedType)
        assertEquals("PresetClass", c.bleClass)
        assertEquals("preset-icon", c.icon)
        assertTrue(c.intel.contains("GRUNDFOS"))
    }
}
