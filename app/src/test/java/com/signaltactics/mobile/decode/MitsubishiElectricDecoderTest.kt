package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MitsubishiElectricDecoderTest {
    private fun ctx(name: String? = null, cid: Int = 0x0014) = DecodeContext(address = "AA:BB:CC:DD:EE:FF", name = name, rssi = -70,
        manufacturerData = mapOf(cid to byteArrayOf(1)))
    @Test fun `MitsubishiAdp name is heat pump adapter`() {
        val c = ctx("L/A_MitsubishiAdp"); MitsubishiElectricDecoder().decode(c)
        assertEquals("Mitsubishi Electric Heat Pump Wi-Fi Adapter", c.detectedType); assertEquals("Smart Home", c.bleClass)
        assertTrue(c.intel.contains("MITSUBISHI ELECTRIC / MELCLOUD"))
    }
    @Test fun `other name is generic Mitsubishi device`() {
        val c = ctx("Some Device"); MitsubishiElectricDecoder().decode(c)
        assertEquals("Mitsubishi Electric Device", c.detectedType); assertNull(c.bleClass)
        assertTrue(c.intel.contains("MITSUBISHI ELECTRIC"))
    }
    @Test fun `wrong company leaves ctx untouched`() {
        val c = ctx("L/A_MitsubishiAdp", cid = 0x0015); MitsubishiElectricDecoder().decode(c); assertNull(c.detectedType)
    }
}
