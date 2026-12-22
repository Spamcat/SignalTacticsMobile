package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SamsungApplianceDecoderTest {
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

    @Test fun `16 hex ending 04020808 is appliance`() {
        // "FR01" ASCII + tail
        val c = ctx(name = "Fridge", manufacturerData = mfg(0x0075, "4652303104020808"))
        SamsungApplianceDecoder().decode(c)
        assertEquals("Samsung Appliance", c.detectedType)
        assertEquals("Appliance", c.bleClass)
        assertTrue(c.intel.contains("SAMSUNG APPLIANCE CODE: FR01"))
    }
    @Test fun `TV 4204 frame untouched`() {
        val c = ctx(manufacturerData = mfg(0x0075, "420420000000000000"))
        SamsungApplianceDecoder().decode(c); untouched(c)
    }
    @Test fun `wrong tail untouched`() {
        val c = ctx(manufacturerData = mfg(0x0075, "4652303104020809"))
        SamsungApplianceDecoder().decode(c); untouched(c)
    }
    @Test fun `existing type preserved`() {
        val c = ctx(detectedType = "Samsung SmartTV", manufacturerData = mfg(0x0075, "4652303104020808"))
        SamsungApplianceDecoder().decode(c)
        assertEquals("Samsung SmartTV", c.detectedType)
        assertTrue(c.intel.contains("SAMSUNG APPLIANCE CODE: FR01"))
    }

}
