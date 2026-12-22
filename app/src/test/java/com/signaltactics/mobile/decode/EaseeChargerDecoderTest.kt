package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EaseeChargerDecoderTest {
    private fun ctx(name: String? = null, cid: Int? = 0x0C2E) = DecodeContext(address = "AA:BB:CC:DD:EE:FF", name = name, rssi = -70,
        manufacturerData = if (cid == null) emptyMap() else mapOf(cid to byteArrayOf(1)))
    @Test fun `EHL serial is Charge Lite with SERIAL`() {
        val c = ctx("EHL123456"); EaseeChargerDecoder().decode(c)
        assertEquals("Easee Charge Lite EV Charger", c.detectedType); assertEquals("EV Charger", c.bleClass)
        assertTrue(c.intel.contains("EASEE")); assertTrue(c.intel.contains("SERIAL: EHL123456"))
    }
    @Test fun `EH serial is EV Charger`() {
        val c = ctx("EH123456"); EaseeChargerDecoder().decode(c)
        assertEquals("Easee EV Charger", c.detectedType); assertTrue(c.intel.contains("SERIAL: EH123456"))
    }
    @Test fun `company alone with non-EH name is generic without SERIAL`() {
        val c = ctx("Foo"); EaseeChargerDecoder().decode(c)
        assertEquals("Easee EV Charger", c.detectedType); assertTrue(c.intel.contains("EASEE"))
        assertFalse(c.intel.any { it.startsWith("SERIAL:") })
    }
    @Test fun `five digits without company leaves ctx untouched`() {
        val c = ctx("EH12345", cid = null); EaseeChargerDecoder().decode(c); assertNull(c.detectedType)
    }
    @Test fun `lowercase ehl name decodes`() {
        val c = ctx("ehl123456", cid = null); EaseeChargerDecoder().decode(c)
        assertEquals("Easee Charge Lite EV Charger", c.detectedType); assertTrue(c.intel.contains("SERIAL: EHL123456"))
    }
}
