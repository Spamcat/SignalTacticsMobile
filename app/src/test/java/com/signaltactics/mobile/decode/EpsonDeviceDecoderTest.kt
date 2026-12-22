package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpsonDeviceDecoderTest {
    private fun ctx(name: String? = null, cid: Int = 0x0040) = DecodeContext(address = "AA:BB:CC:DD:EE:FF", name = name, rssi = -70,
        manufacturerData = mapOf(cid to byteArrayOf(1)))
    @Test fun `ET prefix is Epson Printer`() {
        val c = ctx("ET-2850"); EpsonDeviceDecoder().decode(c)
        assertEquals("Epson Printer", c.detectedType); assertEquals("Printer", c.bleClass); assertTrue(c.intel.contains("EPSON (0x0040)"))
    }
    @Test fun `L1 prefix is printer and other name is generic`() {
        val l = ctx("L1800"); EpsonDeviceDecoder().decode(l); assertEquals("Epson Printer", l.detectedType)
        val g = ctx("Random"); EpsonDeviceDecoder().decode(g); assertEquals("Epson Device", g.detectedType); assertNull(g.bleClass)
    }
    @Test fun `wrong company leaves ctx untouched`() {
        val c = ctx("ET-1", cid = 0x0041); EpsonDeviceDecoder().decode(c); assertNull(c.detectedType)
    }
}
