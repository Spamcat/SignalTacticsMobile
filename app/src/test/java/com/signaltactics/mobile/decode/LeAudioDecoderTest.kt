package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LeAudioDecoderTest {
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

    @Test fun `1853 is LE Audio`() {
        val c = ctx(serviceUuids = listOf(uuid16("1853")))
        LeAudioDecoder().decode(c)
        assertEquals("LE Audio Device", c.detectedType)
        assertEquals("Audio", c.bleClass)
        assertEquals("audio-headset", c.icon)
        assertTrue(c.intel.contains("LE AUDIO"))
    }
    @Test fun `1854 hearing aid excluded`() {
        val c = ctx(serviceUuids = listOf(uuid16("1853"), uuid16("1854")))
        LeAudioDecoder().decode(c); untouched(c)
    }
    @Test fun `no 1853 untouched`() {
        val c = ctx(serviceUuids = listOf(uuid16("1854")))
        LeAudioDecoder().decode(c); untouched(c)
    }
    @Test fun `1853 in serviceData`() {
        val c = ctx(serviceData = mapOf("1853" to hexBytes("01")))
        LeAudioDecoder().decode(c)
        assertEquals("LE Audio Device", c.detectedType)
    }

}
