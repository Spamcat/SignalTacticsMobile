package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MicrosoftSwiftPairDecoderTest {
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

    @Test fun `01 02 03 are SWIFT PAIR`() {
        for (b in listOf("01", "02", "03")) {
            val c = ctx(manufacturerData = mfg(0x0006, b + "FF"))
            MicrosoftSwiftPairDecoder().decode(c)
            assertEquals("Microsoft Device", c.detectedType)
            assertEquals("computer", c.icon)
            assertTrue(c.intel.contains("SWIFT PAIR (pairing)"))
        }
    }
    @Test fun `04 sets type but no SWIFT PAIR`() {
        val c = ctx(manufacturerData = mfg(0x0006, "04FF"))
        MicrosoftSwiftPairDecoder().decode(c)
        assertEquals("Microsoft Device", c.detectedType)
        assertTrue(c.intel.isEmpty())
    }
    @Test fun `wrong company leaves untouched`() {
        val c = ctx(manufacturerData = mfg(0x0007, "01FF"))
        MicrosoftSwiftPairDecoder().decode(c); untouched(c)
    }
    @Test fun `existing type preserved`() {
        val c = ctx(detectedType = "Windows PC", manufacturerData = mfg(0x0006, "01FF"))
        MicrosoftSwiftPairDecoder().decode(c)
        assertEquals("Windows PC", c.detectedType)
    }

}
