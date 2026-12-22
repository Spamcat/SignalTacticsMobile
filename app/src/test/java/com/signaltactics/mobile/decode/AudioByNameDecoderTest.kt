package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioByNameDecoderTest {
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

    @Test fun `Galaxy Buds strips parenthetical`() {
        val c = ctx(name = "Galaxy Buds3 Pro (LE Audio)")
        AudioByNameDecoder().decode(c)
        assertEquals("Samsung Galaxy Buds", c.detectedType)
        assertEquals("Audio", c.bleClass)
        assertEquals("audio-headset", c.icon)
        assertTrue(c.intel.contains("MODEL: Galaxy Buds3 Pro"))
    }
    @Test fun `Jabra headset`() {
        val c = ctx(name = "Jabra Evolve3 85")
        AudioByNameDecoder().decode(c)
        assertEquals("Jabra Headset", c.detectedType)
        assertTrue(c.intel.contains("MODEL: Jabra Evolve3 85"))
    }
    @Test fun `lowercase Galaxy Buds`() {
        val c = ctx(name = "galaxy buds2")
        AudioByNameDecoder().decode(c)
        assertEquals("Samsung Galaxy Buds", c.detectedType)
    }
    @Test fun `negative names`() {
        for (n in listOf("Buds", "JabraX", "My Galaxy Buds", "Jabra")) {
            val c = ctx(name = n)
            AudioByNameDecoder().decode(c); untouched(c)
        }
    }

}
