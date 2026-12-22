package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NintendoDeviceDecoderTest {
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

    @Test fun `Pokemon GO Plus`() {
        val c = ctx(name = "Pokemon GO Plus +", manufacturerData = mfg(0x0553, "01"))
        NintendoDeviceDecoder().decode(c)
        assertEquals("Pokemon GO Plus +", c.detectedType)
        assertTrue(c.intel.contains("NINTENDO"))
    }
    @Test fun `other Nintendo accessory`() {
        val c = ctx(name = "Nintendo Switch", manufacturerData = mfg(0x0553, "01"))
        NintendoDeviceDecoder().decode(c)
        assertEquals("Nintendo Device", c.detectedType)
    }
    @Test fun `wrong company untouched`() {
        val c = ctx(name = "Pokemon GO Plus +", manufacturerData = mfg(0x0554, "01"))
        NintendoDeviceDecoder().decode(c); untouched(c)
    }

}
