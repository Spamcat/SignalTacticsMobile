package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HaminaClipDecoderTest {
    private fun ctx(name: String? = null, uuids: List<String> = emptyList(), presetType: String? = null,
        intel: MutableList<String> = mutableListOf(), presetClass: String? = null, presetIcon: String? = null) =
        DecodeContext(address = "AA:BB:CC:DD:EE:FF", name = name, rssi = -70, serviceUuids = uuids,
            detectedType = presetType, intel = intel, bleClass = presetClass, icon = presetIcon)
    @Test fun `Hamina Tusk with full UUID decodes`() {
        val c = ctx("Hamina Tusk", listOf("a4bcfea8-e582-47ec-a8a8-90a3683f0d49")); HaminaClipDecoder().decode(c)
        assertEquals("Hamina Clip (Wi-Fi Survey Device)", c.detectedType)
        assertEquals("Wi-Fi Survey Tool", c.bleClass); assertEquals("network-wireless", c.icon)
        assertTrue(c.intel.contains("WI-FI SURVEY: HAMINA CLIP"))
    }
    @Test fun `Clip serial name decodes`() {
        val c = ctx("Clip-00028"); HaminaClipDecoder().decode(c)
        assertEquals("Hamina Clip (Wi-Fi Survey Device)", c.detectedType)
    }
    @Test fun `old Hamina Wi-Fi tool label is relabelled`() {
        val c = ctx("Hamina Tusk", presetType = "Hamina Wi-Fi/BLE Tool"); HaminaClipDecoder().decode(c)
        assertEquals("Hamina Clip (Wi-Fi Survey Device)", c.detectedType)
    }
    @Test fun `other preset type preserved and HAMINA HARDWARE removed`() {
        val c = ctx("Hamina Tusk", presetType = "Other", intel = mutableListOf("HAMINA HARDWARE", "WI-FI SURVEY: HAMINA CLIP"))
        HaminaClipDecoder().decode(c)
        assertEquals("Other", c.detectedType)
        assertFalse(c.intel.contains("HAMINA HARDWARE"))
        assertEquals(1, c.intel.count { it == "WI-FI SURVEY: HAMINA CLIP" })
    }
    @Test fun `Clip with two digits leaves ctx untouched`() {
        val c = ctx("Clip-12"); HaminaClipDecoder().decode(c); assertNull(c.detectedType)
    }
}
