package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoseAudioDecoderTest {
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

    @Test fun `FEBE service UUID is Bose Audio`() {
        val c = ctx(serviceUuids = listOf(uuid16("FEBE")))
        BoseAudioDecoder().decode(c)
        assertEquals("Bose Audio", c.detectedType)
        assertEquals("audio-headphones", c.icon)
        assertEquals("Audio", c.bleClass)
        assertTrue(c.intel.contains("BOSE"))
    }
    @Test fun `3300 with BOSE name is Bose Audio`() {
        val c = ctx(name = "SoundLink Flex", manufacturerData = mfg(0x3300, "01"))
        // name does not contain BOSE: needs FEBE too, so this is negative below
        BoseAudioDecoder().decode(c); untouched(c)
        val c2 = ctx(name = "BOSE SoundLink", manufacturerData = mfg(0x3300, "01"))
        BoseAudioDecoder().decode(c2)
        assertEquals("Bose Audio", c2.detectedType)
        assertTrue(c2.intel.contains("BOSE"))
    }
    @Test fun `3300 alone is unverified`() {
        val c = ctx(manufacturerData = mfg(0x3300, "01"))
        BoseAudioDecoder().decode(c); untouched(c)
    }
    @Test fun `short FEBE in serviceData is Bose Audio`() {
        val c = ctx(serviceData = mapOf("FEBE" to hexBytes("01")))
        BoseAudioDecoder().decode(c)
        assertEquals("Bose Audio", c.detectedType)
    }

}
