package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuwidoRemoteDecoderTest {
    private fun ctx(cid: Int? = 0x027F, uuid: String? = null) = DecodeContext(address = "AA:BB:CC:DD:EE:FF", rssi = -70,
        manufacturerData = if (cid == null) emptyMap() else mapOf(cid to byteArrayOf(1)),
        serviceUuids = if (uuid == null) emptyList() else listOf(uuid))
    @Test fun `company 027F decodes`() {
        val c = ctx(); RuwidoRemoteDecoder().decode(c)
        assertEquals("ruwido TV Remote Control", c.detectedType); assertEquals("Remote Control", c.bleClass)
        assertTrue(c.intel.contains("RUWIDO"))
    }
    @Test fun `FE0B alone decodes`() {
        val c = ctx(cid = null, uuid = "FE0B"); RuwidoRemoteDecoder().decode(c)
        assertEquals("ruwido TV Remote Control", c.detectedType)
    }
    @Test fun `neither selector leaves ctx untouched`() {
        val c = ctx(cid = 0x027E); RuwidoRemoteDecoder().decode(c); assertNull(c.detectedType)
    }
}
