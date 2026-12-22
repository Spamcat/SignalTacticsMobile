package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JblTuneLeDecoderTest {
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

    @Test fun `JBL name uses advertised name as label`() {
        val c = ctx(name = "JBL Tune 770NC-LE", manufacturerData = mfg(0x0011, "0102"))
        JblTuneLeDecoder().decode(c)
        assertEquals("JBL Tune 770NC-LE", c.detectedType)
        assertEquals("audio-headset", c.icon)
        assertEquals("Audio / Headphones", c.bleClass)
        assertTrue(c.intel.contains("AIROHA LE AUDIO"))
        assertTrue(c.intel.contains("MFG CID 0x0011 (Widcomm legacy, not Harman 0x0057)"))
    }
    @Test fun `TUNE name also matches`() {
        val c = ctx(name = "My TUNE buds", manufacturerData = mfg(0x0011, "01"))
        JblTuneLeDecoder().decode(c)
        assertEquals("My TUNE buds", c.detectedType)
    }
    @Test fun `FDDF service data gives generic label`() {
        val c = ctx(manufacturerData = mfg(0x0011, "01"), serviceData = mapOf("FDDF" to hexBytes("0102")))
        JblTuneLeDecoder().decode(c)
        assertEquals("JBL Tune series (LE)", c.detectedType)
    }
    @Test fun `bare 0011 untouched`() {
        val c = ctx(name = "Unknown", manufacturerData = mfg(0x0011, "01"))
        JblTuneLeDecoder().decode(c); untouched(c)
    }
    @Test fun `JBL name without 0011 untouched`() {
        val c = ctx(name = "JBL Speaker", manufacturerData = mfg(0x0057, "01"))
        JblTuneLeDecoder().decode(c); untouched(c)
    }

}
