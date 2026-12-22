package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VesyncDeviceDecoderTest {
    private fun ctx(name: String? = null, cid: Int = 0x06D0) = DecodeContext(address = "AA:BB:CC:DD:EE:FF", name = name, rssi = -70,
        manufacturerData = mapOf(cid to byteArrayOf(1)))
    @Test fun `CAF model is Cosori Air Fryer`() {
        val c = ctx("CAF-P583S-KEU"); VesyncDeviceDecoder().decode(c)
        assertEquals("Cosori Air Fryer (VeSync)", c.detectedType); assertEquals("Appliance", c.bleClass)
        assertTrue(c.intel.contains("ETEKCITY / VESYNC")); assertTrue(c.intel.contains("MODEL: CAF-P583S-KEU"))
    }
    @Test fun `other model is VeSync Appliance`() {
        val c = ctx("LAPA-101"); VesyncDeviceDecoder().decode(c)
        assertEquals("VeSync Appliance (Levoit / Cosori)", c.detectedType); assertTrue(c.intel.contains("MODEL: LAPA-101"))
    }
    @Test fun `blank name has no MODEL tag`() {
        val c = ctx(null); VesyncDeviceDecoder().decode(c)
        assertEquals("VeSync Appliance (Levoit / Cosori)", c.detectedType); assertFalse(c.intel.any { it.startsWith("MODEL:") })
    }
    @Test fun `wrong company leaves ctx untouched`() {
        val c = ctx("CAF-1", cid = 0x06D1); VesyncDeviceDecoder().decode(c); assertNull(c.detectedType)
    }
}
