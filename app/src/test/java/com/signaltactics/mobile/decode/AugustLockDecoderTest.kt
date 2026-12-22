package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AugustLockDecoderTest {
    private fun ctx(cid: Int? = 0x01D1, uuid: String? = null) = DecodeContext(address = "AA:BB:CC:DD:EE:FF", rssi = -70,
        manufacturerData = if (cid == null) emptyMap() else mapOf(cid to byteArrayOf(1)),
        serviceUuids = if (uuid == null) emptyList() else listOf(uuid))
    @Test fun `company 01D1 decodes`() {
        val c = ctx(); AugustLockDecoder().decode(c)
        assertEquals("August / Yale Smart Lock", c.detectedType); assertEquals("Smart Home", c.bleClass)
        assertTrue(c.intel.contains("AUGUST HOME"))
    }
    @Test fun `FE24 alone decodes`() {
        val c = ctx(cid = null, uuid = "0000FE24-0000-1000-8000-00805F9B34FB"); AugustLockDecoder().decode(c)
        assertEquals("August / Yale Smart Lock", c.detectedType)
    }
    @Test fun `neither selector leaves ctx untouched`() {
        val c = ctx(cid = 0x01D2); AugustLockDecoder().decode(c)
        assertNull(c.detectedType); assertEquals(emptyList<String>(), c.intel)
    }
}
