package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NespressoVertuoDecoderTest {
    private fun ctx(name: String? = null, cid: Int = 0x2502) = DecodeContext(address = "AA:BB:CC:DD:EE:FF", name = name, rssi = -70,
        manufacturerData = mapOf(cid to byteArrayOf(1)))
    @Test fun `Vertuo name decodes`() {
        val c = ctx("Vertuo_CV6"); NespressoVertuoDecoder().decode(c)
        assertEquals("Nespresso Vertuo", c.detectedType); assertEquals("Appliance", c.bleClass)
        assertTrue(c.intel.contains("NESPRESSO VERTUO"))
    }
    @Test fun `company without VERTUO leaves ctx untouched`() {
        val c = ctx("Orig_CV1"); NespressoVertuoDecoder().decode(c); assertNull(c.detectedType)
    }
    @Test fun `wrong company leaves ctx untouched`() {
        val c = ctx("Vertuo_X", cid = 0x2503); NespressoVertuoDecoder().decode(c); assertNull(c.detectedType)
    }
}
