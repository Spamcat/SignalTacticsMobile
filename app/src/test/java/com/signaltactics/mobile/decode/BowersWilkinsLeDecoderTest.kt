package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BowersWilkinsLeDecoderTest {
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

    @Test fun `014F is Bowers and Wilkins LE`() {
        val c = ctx(manufacturerData = mfg(0x014F, "01"))
        BowersWilkinsLeDecoder().decode(c)
        assertEquals("Bowers & Wilkins (LE)", c.detectedType)
        assertEquals("audio-headset", c.icon)
        assertEquals("Audio / Headphones", c.bleClass)
        assertTrue(c.intel.contains("B&W GROUP (0x014F)"))
    }
    @Test fun `refines Google Fast Pair label`() {
        val c = ctx(detectedType = "Google Fast Pair Device", manufacturerData = mfg(0x014F, "01"))
        BowersWilkinsLeDecoder().decode(c)
        assertEquals("Bowers & Wilkins (LE)", c.detectedType)
    }
    @Test fun `does not override richer type`() {
        val c = ctx(detectedType = "LE_BWHP", manufacturerData = mfg(0x014F, "01"))
        BowersWilkinsLeDecoder().decode(c)
        assertEquals("LE_BWHP", c.detectedType)
        assertTrue(c.intel.contains("B&W GROUP (0x014F)"))
    }
    @Test fun `wrong company untouched`() {
        val c = ctx(manufacturerData = mfg(0x014E, "01"))
        BowersWilkinsLeDecoder().decode(c); untouched(c)
    }

}
