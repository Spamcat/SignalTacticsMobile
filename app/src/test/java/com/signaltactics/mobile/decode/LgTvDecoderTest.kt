package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LgTvDecoderTest {
    private fun hexBytes(hex: String): ByteArray =
        hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    // Signature is bytes v[2:5]: 1F 34 <sig> FD 80
    private fun ctx(
        companyId: Int = 0x00C4,
        signature: String = "151317",
        payloadHex: String? = null,
        serviceUuids: List<String> = emptyList(),
    ): DecodeContext = DecodeContext(
        address = "AA:BB:CC:DD:EE:FF",
        name = "LG TV",
        rssi = -70,
        manufacturerData = mapOf(companyId to hexBytes(payloadHex ?: "1F34${signature}FD80")),
        serviceUuids = serviceUuids,
    )

    @Test fun `151317 is POWER ON`() {
        val c = ctx(signature = "151317")
        LgTvDecoder().decode(c)
        assertEquals("LG Smart TV", c.detectedType)
        assertEquals("POWER: ON", c.state)
        assertTrue(c.intel.contains("POWER: ON"))
    }

    @Test fun `141216 with more than 2 service UUIDs is STANDBY Ready`() {
        val c = ctx(
            signature = "141216",
            serviceUuids = listOf("0000180A-0000-1000-8000-00805F9B34FB", "0000FEAA-0000-1000-8000-00805F9B34FB", "0000FEAF-0000-1000-8000-00805F9B34FB"),
        )
        LgTvDecoder().decode(c)
        assertEquals("LG Smart TV", c.detectedType)
        assertEquals("POWER: STANDBY (Ready)", c.state)
        assertTrue(c.intel.contains("POWER: STANDBY (Ready)"))
    }

    @Test fun `141216 with exactly 2 service UUIDs is DEEP STANDBY`() {
        val c = ctx(signature = "141216", serviceUuids = listOf("uuid-1", "uuid-2"))
        LgTvDecoder().decode(c)
        assertEquals("POWER: DEEP STANDBY", c.state)
    }

    @Test fun `141216 without service UUIDs is DEEP STANDBY`() {
        val c = ctx(signature = "141216")
        LgTvDecoder().decode(c)
        assertEquals("POWER: DEEP STANDBY", c.state)
        assertTrue(c.intel.contains("POWER: DEEP STANDBY"))
    }

    @Test fun `other signature is STATE hex`() {
        val c = ctx(signature = "999999")
        LgTvDecoder().decode(c)
        assertEquals("LG Smart TV", c.detectedType)
        assertEquals("STATE: 999999", c.state)
        assertTrue(c.intel.contains("STATE: 999999"))
    }

    @Test fun `company 00C0 is not LG`() {
        val c = ctx(companyId = 0x00C0, signature = "151317")
        LgTvDecoder().decode(c)
        assertNull(c.detectedType)
        assertNull(c.state)
        assertEquals(emptyList<String>(), c.intel)
    }

    @Test fun `short payload sets type but no state`() {
        val c = ctx(payloadHex = "1F3415")
        LgTvDecoder().decode(c)
        assertEquals("LG Smart TV", c.detectedType)
        assertNull(c.state)
        assertEquals(emptyList<String>(), c.intel)
    }

    @Test fun `missing company id leaves ctx untouched`() {
        val c = DecodeContext(address = "AA:BB:CC:DD:EE:FF", rssi = -70)
        LgTvDecoder().decode(c)
        assertNull(c.detectedType)
        assertNull(c.state)
    }
}
