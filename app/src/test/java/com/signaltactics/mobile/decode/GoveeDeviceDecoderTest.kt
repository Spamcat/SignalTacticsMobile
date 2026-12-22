package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoveeDeviceDecoderTest {
    private fun ctx(name: String?) = DecodeContext(address = "AA:BB:CC:DD:EE:FF", name = name, rssi = -70)
    @Test fun `Govee_H6061 decodes with uppercased model`() {
        val c = ctx("Govee_H6061_1A2B"); GoveeDeviceDecoder().decode(c)
        assertEquals("Govee H6061 Smart Light / Sensor", c.detectedType); assertEquals("Lighting", c.bleClass)
        assertTrue(c.intel.contains("GOVEE"))
    }
    @Test fun `GBK lowercase model uppercased`() {
        val c = ctx("GBK_h6110"); GoveeDeviceDecoder().decode(c)
        assertEquals("Govee H6110 Smart Light / Sensor", c.detectedType)
    }
    @Test fun `ihoment decodes`() {
        val c = ctx("ihoment_H5059_6B3A"); GoveeDeviceDecoder().decode(c)
        assertEquals("Govee H5059 Smart Light / Sensor", c.detectedType)
    }
    @Test fun `non-H model leaves ctx untouched`() {
        val c = ctx("Govee_X6061"); GoveeDeviceDecoder().decode(c); assertNull(c.detectedType)
    }
}
