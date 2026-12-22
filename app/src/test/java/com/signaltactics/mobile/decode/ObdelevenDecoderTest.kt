package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdelevenDecoderTest {
    private fun ctx(name: String?) = DecodeContext(address = "AA:BB:CC:DD:EE:FF", name = name, rssi = -70)
    @Test fun `OBDeleven name decodes`() {
        val c = ctx("OBDeleven 2"); ObdelevenDecoder().decode(c)
        assertEquals("OBDeleven OBD-II Diagnostic Dongle", c.detectedType); assertEquals("Vehicle", c.bleClass)
        assertTrue(c.intel.contains("OBDELEVEN"))
    }
    @Test fun `lowercase obdeleven decodes`() {
        val c = ctx("obdeleven"); ObdelevenDecoder().decode(c); assertEquals("OBDeleven OBD-II Diagnostic Dongle", c.detectedType)
    }
    @Test fun `other name leaves ctx untouched`() {
        val c = ctx("OBD"); ObdelevenDecoder().decode(c); assertNull(c.detectedType)
    }
}
