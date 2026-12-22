package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarByNameDecoderTest {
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

    private fun car(name: String, type: String, tag: String) {
        val c = ctx(name = name)
        CarByNameDecoder().decode(c)
        assertEquals(type, c.detectedType)
        assertEquals("Vehicle", c.bleClass)
        assertTrue(c.intel.contains(tag))
    }
    @Test fun `all makes`() {
        car("BYD BLE3", "Car (BYD)", "CAR: BYD")
        car("Zeekr851", "Car (Zeekr)", "CAR: ZEEKR")
        car("NIO BLE Key 7C", "Car (NIO)", "CAR: NIO")
        car("VOLVO330", "Car (Volvo)", "CAR: VOLVO")
        car("EX90", "Car (Volvo)", "CAR: VOLVO")
        car("EX30", "Car (Volvo)", "CAR: VOLVO")
        car("Polestar2", "Car (Polestar)", "CAR: POLESTAR")
        car("Polestar 2", "Car (Polestar)", "CAR: POLESTAR")
        car("byd ble3", "Car (BYD)", "CAR: BYD")
    }
    @Test fun `negative names`() {
        for (n in listOf("BYD", "Zeekr", "VOLVO", "EX31", "EX900", "Polestar", "My VOLVO330", "NIO Key")) {
            val c = ctx(name = n)
            CarByNameDecoder().decode(c); untouched(c)
        }
    }

}
