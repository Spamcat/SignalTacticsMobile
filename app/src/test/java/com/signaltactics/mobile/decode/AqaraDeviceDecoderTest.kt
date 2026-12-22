package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AqaraDeviceDecoderTest {
    private fun ctx(cid: Int? = 0x0B27, uuid: String? = null) = DecodeContext(address = "AA:BB:CC:DD:EE:FF", rssi = -70,
        manufacturerData = if (cid == null) emptyMap() else mapOf(cid to byteArrayOf(1)),
        serviceUuids = if (uuid == null) emptyList() else listOf(uuid))
    @Test fun `company 0B27 decodes`() {
        val c = ctx(); AqaraDeviceDecoder().decode(c)
        assertEquals("Aqara Smart Home", c.detectedType); assertEquals("Smart Home", c.bleClass)
        assertTrue(c.intel.contains("LUMI / AQARA"))
    }
    @Test fun `FCB9 alone decodes`() {
        val c = ctx(cid = null, uuid = "0000FCB9-0000-1000-8000-00805F9B34FB"); AqaraDeviceDecoder().decode(c)
        assertEquals("Aqara Smart Home", c.detectedType)
    }
    @Test fun `neither selector leaves ctx untouched`() {
        val c = ctx(cid = 0x0B28); AqaraDeviceDecoder().decode(c); assertNull(c.detectedType)
    }
}
