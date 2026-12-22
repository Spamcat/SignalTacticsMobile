package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickShareDecoderTest {
    private fun hexBytes(hex: String): ByteArray =
        hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun ctx(
        name: String? = null,
        manufacturerData: Map<Int, ByteArray> = emptyMap(),
        serviceUuids: List<String> = emptyList(),
        serviceData: Map<String, ByteArray> = emptyMap(),
        detectedType: String? = null,
    ): DecodeContext = DecodeContext(
        address = "AA:BB:CC:DD:EE:FF",
        name = name,
        rssi = -70,
        manufacturerData = manufacturerData,
        serviceUuids = serviceUuids,
        serviceData = serviceData,
        detectedType = detectedType,
    )

    private fun mfg(id: Int, hex: String) = mapOf(id to hexBytes(hex))
    private fun uuid16(short: String) = "0000${short}-0000-1000-8000-00805F9B34FB"
    private fun untouched(c: DecodeContext) {
        assertNull(c.detectedType); assertNull(c.state); assertEquals(emptyList<String>(), c.intel)
    }

    // 15 bytes: header 0x41 (v2, 1 slot) + 10 bloom bytes + 4 hash bytes = 30 hex
    private fun payload(header: String) = header + "00".repeat(10) + "AABBCCDD"

    @Test fun `v2 one slot hash`() {
        val c = ctx(serviceUuids = listOf(uuid16("FEF3")), serviceData = mapOf("FEF3" to hexBytes(payload("41"))))
        QuickShareDecoder().decode(c)
        assertEquals("Quick Share Device (Android / Nearby)", c.detectedType)
        assertTrue(c.intel.contains("GOOGLE NEARBY / QUICK SHARE"))
        assertTrue(c.intel.contains("NEARBY V2: 1 SLOT(S)"))
        assertTrue(c.intel.contains("NEARBY ADV HASH: AABBCCDD"))
        assertTrue(c.intel.none { it.startsWith("NEARBY DATA") })
    }
    @Test fun `extended adv flag`() {
        val c = ctx(serviceUuids = listOf("FEF3"), serviceData = mapOf("FEF3" to hexBytes(payload("51"))))
        QuickShareDecoder().decode(c)
        assertTrue(c.intel.contains("NEARBY V2: 1 SLOT(S), EXTENDED ADV"))
    }
    @Test fun `non-v2 header`() {
        val c = ctx(serviceUuids = listOf(uuid16("FEF3")), serviceData = mapOf("FEF3" to hexBytes(payload("21"))))
        QuickShareDecoder().decode(c)
        assertTrue(c.intel.contains("NEARBY HDR: VERSION 1 (NOT V2, NOT DECODED)"))
        assertTrue(c.intel.none { it.startsWith("NEARBY V2") })
    }
    @Test fun `extra bytes are encrypted data`() {
        val c = ctx(serviceUuids = listOf(uuid16("FEF3")), serviceData = mapOf("FEF3" to hexBytes(payload("41") + "FF".repeat(3))))
        QuickShareDecoder().decode(c)
        assertTrue(c.intel.contains("NEARBY DATA: 1 BYTES (ENCRYPTED)"))
    }
    @Test fun `short payload only base tag`() {
        val c = ctx(serviceUuids = listOf(uuid16("FEF3")), serviceData = mapOf("FEF3" to hexBytes("41")))
        QuickShareDecoder().decode(c)
        assertEquals(listOf("GOOGLE NEARBY / QUICK SHARE"), c.intel)
    }
    @Test fun `other UUID untouched`() {
        val c = ctx(serviceUuids = listOf(uuid16("FEF4")))
        QuickShareDecoder().decode(c); untouched(c)
    }

}
