package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class XiaomiThSensorDecoderTest {
    private val decoder = XiaomiThSensorDecoder()

    private fun hexBytes(hex: String): ByteArray =
        hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun ctx(serviceData: Map<String, ByteArray> = emptyMap()) = DecodeContext(
        address = "AA:BB:CC:DD:EE:FF", rssi = -70, serviceData = serviceData,
    )

    // sensor-ble xiaomi_atc.js fixtures (13-byte ATC / 15-byte pvvx).
    @Test fun `ATC 13-byte fixture decodes temperature humidity battery voltage`() {
        val c = ctx(mapOf("181a" to hexBytes("a4c1382f6b8e00eb2d5d0bc464")))
        decoder.decode(c)
        assertEquals("Xiaomi TH Sensor", c.detectedType)
        assertTrue(c.intel.contains("MODEL: LYWSD03MMC/MJWSD05MMC_ATC"))
        assertTrue(c.intel.contains("TEMPC: 23.5 °C"))
        assertTrue(c.intel.contains("HUM: 45 %"))
        assertTrue(c.intel.contains("BATT: 93 %"))
        assertTrue(c.intel.contains("VOLT: 3.012 V"))
        assertTrue(c.intel.contains("MAC: a4:c1:38:2f:6b:8e"))
        assertEquals("TEMPC: 23.5 °C / HUM: 45 %", c.state)
    }

    @Test fun `ATC negative temperature`() {
        val c = ctx(mapOf("181a" to hexBytes("a4c1382f6b8effc92d5d0bc464")))
        decoder.decode(c)
        assertTrue(c.intel.contains("TEMPC: -5.5 °C"))
    }

    @Test fun `PVVX 15-byte fixture decodes with reversed MAC and LE fields`() {
        val c = ctx(mapOf("181a" to hexBytes("8e6b2f38c1a42e09c611c40b5d6404")))
        decoder.decode(c)
        assertEquals("Xiaomi TH Sensor", c.detectedType)
        assertTrue(c.intel.contains("MODEL: LYWSD03MMC/MJWSD05MMC_PVVX"))
        assertTrue(c.intel.contains("TEMPC: 23.5 °C"))
        assertTrue(c.intel.contains("HUM: 45.5 %"))
        assertTrue(c.intel.contains("VOLT: 3.012 V"))
        assertTrue(c.intel.contains("BATT: 93 %"))
        assertTrue(c.intel.contains("MAC: a4:c1:38:2f:6b:8e"))
    }

    @Test fun `PVVX negative temperature`() {
        val c = ctx(mapOf("181a" to hexBytes("8e6b2f38c1a4effcc611c40b5d6404")))
        decoder.decode(c)
        assertTrue(c.intel.contains("TEMPC: -7.85 °C"))
    }

    @Test fun `26-byte ATC layout uses byte offsets 12 16 18 20`() {
        // Bytes 0-5 MAC, 12: LE int16 235 -> 23.5, 16: uint16 45, 18: batt 93, 20: LE uint16 3012.
        val bytes = ByteArray(26)
        "a4c1382f6b8e".chunked(2).forEachIndexed { i, h -> bytes[i] = h.toInt(16).toByte() }
        bytes[12] = 0xeb.toByte(); bytes[13] = 0x00
        bytes[16] = 45; bytes[18] = 93
        bytes[20] = 0xc4.toByte(); bytes[21] = 0x0b
        val c = ctx(mapOf("181A" to bytes))
        decoder.decode(c)
        assertEquals("Xiaomi TH Sensor", c.detectedType)
        assertTrue(c.intel.contains("TEMPC: 23.5 °C"))
        assertTrue(c.intel.contains("HUM: 45 %"))
        assertTrue(c.intel.contains("BATT: 93 %"))
        assertTrue(c.intel.contains("VOLT: 3.012 V"))
    }

    @Test fun `30-byte PVVX layout uses byte offsets 12 16 20 24`() {
        // PVVX prefix "38c1a4" sits at hex offset 6 (bytes 3-5), as in Theengs.
        val bytes = ByteArray(30)
        "8e6b2f38c1a4".chunked(2).forEachIndexed { i, h -> bytes[i] = h.toInt(16).toByte() }
        bytes[12] = 0x2e.toByte(); bytes[13] = 0x09 // 2350 LE -> 23.5
        bytes[16] = 0xc6.toByte(); bytes[17] = 0x11 // 4550 LE -> 45.5
        bytes[20] = 0xc4.toByte(); bytes[21] = 0x0b // 3012 LE
        bytes[24] = 93
        val c = ctx(mapOf("181a" to bytes))
        decoder.decode(c)
        assertTrue(c.intel.contains("TEMPC: 23.5 °C"))
        assertTrue(c.intel.contains("HUM: 45.5 %"))
        assertTrue(c.intel.contains("VOLT: 3.012 V"))
        assertTrue(c.intel.contains("BATT: 93 %"))
    }

    @Test fun `wrong prefix and wrong length are untouched`() {
        val wrongPrefix = ctx(mapOf("181a" to hexBytes("0102030405060708090a0b0c0d")))
        decoder.decode(wrongPrefix)
        assertNull(wrongPrefix.detectedType)
        assertNull(wrongPrefix.state)
        val short = ctx(mapOf("181a" to hexBytes("a4c1382f6b8e00eb")))
        decoder.decode(short)
        assertNull(short.detectedType)
        val otherUuid = ctx(mapOf("181b" to hexBytes("a4c1382f6b8e00eb2d5d0bc464")))
        decoder.decode(otherUuid)
        assertNull(otherUuid.detectedType)
    }
}
