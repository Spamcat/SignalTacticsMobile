package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TeltonikaGpsDecoderTest {
    private fun ctx(name: String?) = DecodeContext(address = "AA:BB:CC:DD:EE:FF", name = name, rssi = -70)
    @Test fun `FMC880 serial name decodes`() {
        val c = ctx("FMC880_9377133_LE"); TeltonikaGpsDecoder().decode(c)
        assertEquals("Teltonika FMC880 Vehicle GPS", c.detectedType); assertEquals("Vehicle", c.bleClass)
        assertTrue(c.intel.contains("TELTONIKA FMC880"))
    }
    @Test fun `lowercase model is uppercased`() {
        val c = ctx("fmc880_123"); TeltonikaGpsDecoder().decode(c)
        assertEquals("Teltonika FMC880 Vehicle GPS", c.detectedType)
    }
    @Test fun `missing underscore serial leaves ctx untouched`() {
        val c = ctx("FMC880"); TeltonikaGpsDecoder().decode(c); assertNull(c.detectedType)
    }
    @Test fun `FM without letter leaves ctx untouched`() {
        val c = ctx("FM880_123"); TeltonikaGpsDecoder().decode(c); assertNull(c.detectedType)
    }
}
