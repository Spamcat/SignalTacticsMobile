package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BthomeDecoderTest {
    private val decoder = BthomeDecoder()

    private fun hexBytes(hex: String): ByteArray =
        hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun ctx(hex: String, key: String = "fcd2") = DecodeContext(
        address = "AA:BB:CC:DD:EE:FF", rssi = -70,
        serviceData = mapOf(key to hexBytes(hex)),
    )

    @Test fun `packetId temperature humidity pressure power co2`() {
        val c = ctx("40000902ac0d03a00f04f28f0105d91300100112b804")
        decoder.decode(c)
        assertEquals("BTHome Sensor", c.detectedType)
        assertTrue(c.intel.contains("packetId: 9"))
        assertTrue(c.intel.contains("temperature_C: 35.0"))
        assertTrue(c.intel.contains("humidity_percent: 40.0"))
        assertTrue(c.intel.contains("pressure_hPa: 1023.86"))
        assertTrue(c.intel.contains("power: true"))
        assertTrue(c.intel.contains("co2_ppm: 1208"))
        assertTrue(c.state!!.startsWith("BTHOME:"))
    }

    @Test fun `battery 0x01 is uint8 percent`() {
        val c = ctx("4400ca01643a00")
        decoder.decode(c)
        assertTrue(c.intel.contains("packetId: 202"))
        assertTrue(c.intel.contains("battery_percent: 100"))
    }

    @Test fun `mac-included header reverses mac`() {
        val c = ctx("4248ca433932a5002f03a00f04f28f015312424c41424c4164646164617364617358595a5403313233")
        decoder.decode(c)
        assertTrue(c.intel.contains("macAddress: a5:32:39:43:ca:48"))
        assertTrue(c.intel.contains("packetId: 47"))
        assertTrue(c.intel.contains("humidity_percent: 40.0"))
        assertTrue(c.intel.contains("pressure_hPa: 1023.86"))
    }

    @Test fun `button dimmer text raw`() {
        val c = ctx("403a013c020653034142435403313233")
        decoder.decode(c)
        assertTrue(c.intel.contains("button: press"))
        assertTrue(c.intel.contains("dimmerRotateRight: 6"))
        assertTrue(c.intel.contains("text: ABC"))
        assertTrue(c.intel.contains("raw: 313233"))
    }

    @Test fun `devicetype and firmware versions`() {
        val c = ctx("44f00100f100010204f2000106")
        decoder.decode(c)
        assertTrue(c.intel.contains("devicetype: 1"))
        assertTrue(c.intel.contains("fwversion4: 4.2.1.0"))
        assertTrue(c.intel.contains("fwversion3: 6.1.0"))
    }

    @Test fun `negative temperature and energy 0x0A`() {
        // 40 | packetId 00 02 | temp 02 <int16 LE -550> | energy 0a <uint24 LE 1234>
        val c = ctx("40000202dafd0ad20400")
        decoder.decode(c)
        assertTrue(c.intel.contains("temperature_C: -5.5"))
        assertTrue(c.intel.contains("energy_kWh: 1.234"))
    }

    @Test fun `encrypted header is untouched`() {
        val c = ctx("41000902ac0d")
        decoder.decode(c)
        assertNull(c.detectedType)
    }

    @Test fun `non-v2 header is untouched`() {
        val c = ctx("00000902ac0d")
        decoder.decode(c)
        assertNull(c.detectedType)
    }

    @Test fun `too short is untouched`() {
        val c = ctx("40")
        decoder.decode(c)
        assertNull(c.detectedType)
    }

    @Test fun `full UUID key FCD2 works`() {
        val c = ctx("4400ca01643a00", key = "0000FCD2-0000-1000-8000-00805F9B34FB")
        decoder.decode(c)
        assertEquals("BTHome Sensor", c.detectedType)
        assertTrue(c.intel.contains("battery_percent: 100"))
    }

    @Test fun `truncated text field stops without hanging`() {
        val c = ctx("40000553")
        decoder.decode(c)
        assertTrue(c.intel.contains("packetId: 5"))
    }

    @Test fun `unknown datapoint stops but keeps earlier values`() {
        val c = ctx("40000902ac0d99ff")
        decoder.decode(c)
        assertTrue(c.intel.contains("packetId: 9"))
        assertTrue(c.intel.contains("temperature_C: 35.0"))
    }
}
