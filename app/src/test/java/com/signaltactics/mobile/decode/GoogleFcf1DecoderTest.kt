package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleFcf1DecoderTest {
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

    @Test fun `FCF1 with type byte`() {
        val c = ctx(serviceUuids = listOf(uuid16("FCF1")), serviceData = mapOf("FCF1" to hexBytes("04FF")))
        GoogleFcf1Decoder().decode(c)
        assertEquals("Android Device (Google 0xFCF1)", c.detectedType)
        assertTrue(c.intel.contains("GOOGLE 0xFCF1"))
        assertTrue(c.intel.contains("FCF1 TYPE: 04"))
    }
    @Test fun `FCF1 without serviceData has no type tag`() {
        val c = ctx(serviceUuids = listOf("FCF1"))
        GoogleFcf1Decoder().decode(c)
        assertEquals("Android Device (Google 0xFCF1)", c.detectedType)
        assertEquals(listOf("GOOGLE 0xFCF1"), c.intel)
    }
    @Test fun `other UUID untouched`() {
        val c = ctx(serviceUuids = listOf(uuid16("FCF0")))
        GoogleFcf1Decoder().decode(c); untouched(c)
    }

}
