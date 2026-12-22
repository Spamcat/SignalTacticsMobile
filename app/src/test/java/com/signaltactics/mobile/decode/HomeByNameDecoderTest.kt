package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeByNameDecoderTest {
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

    @Test fun `all home names with classes`() {
        fun check(name: String, type: String, cls: String, tag: String) {
            val c = ctx(name = name)
            HomeByNameDecoder().decode(c)
            assertEquals(type, c.detectedType); assertEquals(cls, c.bleClass)
            assertTrue(c.intel.contains(tag))
        }
        check("PAX Calima 2", "PAX Calima Bathroom Fan", "Appliance", "PAX")
        check("HeruIQ123", "HERU Ventilation Unit (Ostberg)", "Appliance", "OSTBERG / HERU IQ")
        check("Futurehome Charge 1", "Futurehome Charge EV Charger", "EV Charger", "FUTUREHOME")
        check("Intellivent SKY 1", "Fresh Intellivent SKY Bathroom Fan", "Appliance", "FRESH INTELLIVENT")
        check("Nanoleaf Aurora", "Nanoleaf Smart Light", "Lighting", "NANOLEAF")
        check("pax calima", "PAX Calima Bathroom Fan", "Appliance", "PAX")
    }
    @Test fun `negative names`() {
        for (n in listOf("PAX", "My Nanoleaf", "Heru", "Futurehome", "Intellivent")) {
            val c = ctx(name = n)
            HomeByNameDecoder().decode(c); untouched(c)
        }
    }

}
