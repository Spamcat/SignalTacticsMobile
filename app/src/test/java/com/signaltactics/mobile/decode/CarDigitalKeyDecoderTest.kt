package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarDigitalKeyDecoderTest {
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

    @Test fun `FFF5 service UUID`() {
        val c = ctx(serviceUuids = listOf(uuid16("FFF5")))
        CarDigitalKeyDecoder().decode(c)
        assertEquals("Car (Digital Key)", c.detectedType)
        assertEquals("Vehicle", c.bleClass)
        assertTrue(c.intel.contains("CCC DIGITAL KEY"))
    }
    @Test fun `CCC digit name`() {
        val c = ctx(name = "CCC3")
        CarDigitalKeyDecoder().decode(c)
        assertEquals("Car (Digital Key)", c.detectedType)
        assertTrue(c.intel.contains("CCC DIGITAL KEY"))
    }
    @Test fun `negative names and UUIDs`() {
        for (n in listOf("CCC", "MyCCC3", "CCCA")) {
            val c = ctx(name = n)
            CarDigitalKeyDecoder().decode(c); untouched(c)
        }
        val c = ctx(serviceUuids = listOf(uuid16("FFF4")))
        CarDigitalKeyDecoder().decode(c); untouched(c)
    }

}
