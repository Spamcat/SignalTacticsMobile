package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TuyaSmartDecoderTest {
    private fun ctx(cid: Int = 0x07D0, uuid: String? = null) = DecodeContext(address = "AA:BB:CC:DD:EE:FF", rssi = -70,
        manufacturerData = mapOf(cid to byteArrayOf(1)),
        serviceUuids = if (uuid == null) emptyList() else listOf(uuid))
    @Test fun `A201 with company decodes`() {
        val c = ctx(uuid = "0000A201-0000-1000-8000-00805F9B34FB"); TuyaSmartDecoder().decode(c)
        assertEquals("Tuya Smart Device", c.detectedType); assertEquals("network-wireless", c.icon)
        assertEquals("Smart Home", c.bleClass); assertTrue(c.intel.contains("TUYA (0xA201)"))
    }
    @Test fun `company without A201 leaves ctx untouched`() {
        val c = ctx(); TuyaSmartDecoder().decode(c); assertNull(c.detectedType)
    }
    @Test fun `A201 alone without company leaves ctx untouched`() {
        val c = DecodeContext(address = "AA:BB:CC:DD:EE:FF", rssi = -70, serviceUuids = listOf("A201"))
        TuyaSmartDecoder().decode(c); assertNull(c.detectedType)
    }
}
