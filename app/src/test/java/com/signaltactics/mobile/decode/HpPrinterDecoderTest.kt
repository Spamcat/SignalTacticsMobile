package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HpPrinterDecoderTest {
    private fun ctx(cid: Int? = 0x0065, uuid: String? = null) = DecodeContext(address = "AA:BB:CC:DD:EE:FF", rssi = -70,
        manufacturerData = if (cid == null) emptyMap() else mapOf(cid to byteArrayOf(1)),
        serviceUuids = if (uuid == null) emptyList() else listOf(uuid))
    @Test fun `FE78 means HP Printer`() {
        val c = ctx(uuid = "0000FE78-0000-1000-8000-00805F9B34FB"); HpPrinterDecoder().decode(c)
        assertEquals("HP Printer", c.detectedType); assertEquals("Printer", c.bleClass); assertTrue(c.intel.contains("HP (0x0065)"))
    }
    @Test fun `company alone without FE78 is HP Device`() {
        val c = ctx(); HpPrinterDecoder().decode(c)
        assertEquals("HP Device", c.detectedType); assertNull(c.bleClass); assertTrue(c.intel.contains("HP (0x0065)"))
    }
    @Test fun `FE78 alone without company is HP Printer`() {
        val c = ctx(cid = null, uuid = "FE78"); HpPrinterDecoder().decode(c); assertEquals("HP Printer", c.detectedType)
    }
    @Test fun `neither selector leaves ctx untouched`() {
        val c = ctx(cid = 0x0066); HpPrinterDecoder().decode(c); assertNull(c.detectedType)
    }
}
