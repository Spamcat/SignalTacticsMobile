package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MiBandDecoderTest {
    private val decoder = MiBandDecoder()

    private fun hexBytes(hex: String): ByteArray =
        hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun ctx(mfg: Map<Int, ByteArray> = emptyMap(), serviceData: Map<String, ByteArray> = emptyMap()) =
        DecodeContext(address = "AA:BB:CC:DD:EE:FF", rssi = -70,
            manufacturerData = mfg, serviceData = serviceData)

    @Test fun `52-hex manufacturer payload sets type and device`() {
        val payload = ByteArray(26) { (it % 16).toByte() }
        payload[0] = 0x57; payload[1] = 0x01; payload[2] = 0x02
        val c = ctx(mfg = mapOf(0x0157 to payload))
        decoder.decode(c)
        assertEquals("Xiaomi/Amazfit Mi Band", c.detectedType)
        assertTrue(c.intel.contains("MODEL: MB/SW"))
        assertTrue(c.intel.contains("DEVICE: Xiaomi/Amazfit Tracker"))
    }

    @Test fun `act_bpm from manufacturer byte 5 when hex prefix 570102 and not FF`() {
        val payload = ByteArray(26)
        payload[0] = 0x57; payload[1] = 0x01; payload[2] = 0x02
        payload[5] = 72 // hex offset 10
        val c = ctx(mfg = mapOf(0x0157 to payload))
        decoder.decode(c)
        assertTrue(c.intel.contains("ACT_BPM: 72 bpm"))
    }

    @Test fun `act_bpm skipped when byte 5 is FF`() {
        val payload = ByteArray(26)
        payload[0] = 0x57; payload[1] = 0x01; payload[2] = 0x02
        payload[5] = 0xFF.toByte()
        val c = ctx(mfg = mapOf(0x0157 to payload))
        decoder.decode(c)
        assertTrue(c.intel.none { it.startsWith("ACT_BPM") })
    }

    @Test fun `act_bpm skipped when prefix is not 570102`() {
        val payload = ByteArray(26)
        payload[0] = 0x57; payload[1] = 0x01; payload[2] = 0x03
        payload[5] = 72
        val c = ctx(mfg = mapOf(0x0157 to payload))
        decoder.decode(c)
        assertTrue(c.intel.none { it.startsWith("ACT_BPM") })
    }

    @Test fun `52-byte payload act_bpm is BE uint16 at byte 10`() {
        val payload = ByteArray(52)
        payload[0] = 0x57; payload[1] = 0x01; payload[2] = 0x02
        payload[10] = 0; payload[11] = 72
        val c = ctx(mfg = mapOf(0x0157 to payload))
        decoder.decode(c)
        assertTrue(c.intel.contains("ACT_BPM: 72 bpm"))
        // byte 10 == 0xFF guard
        payload[10] = 0xFF.toByte(); payload[11] = 0xFF.toByte()
        val c2 = ctx(mfg = mapOf(0x0157 to payload))
        decoder.decode(c2)
        assertTrue(c2.intel.none { it.startsWith("ACT_BPM") })
    }

    @Test fun `steps from 4-byte service data LE int32`() {
        val payload = ByteArray(26)
        payload[0] = 0x57; payload[1] = 0x01
        val c = ctx(mfg = mapOf(0x0157 to payload),
            serviceData = mapOf("FEE0" to hexBytes("2c01 0000".replace(" ", ""))))
        decoder.decode(c)
        assertTrue(c.intel.contains("STEPS: 300"))
        assertEquals("STEPS: 300", c.state)
    }

    @Test fun `steps from 8-byte service data reads first LE int32`() {
        val payload = ByteArray(26)
        payload[0] = 0x57; payload[1] = 0x01
        val c = ctx(mfg = mapOf(0x0157 to payload),
            serviceData = mapOf("FEE0" to hexBytes("2c01000000000000")))
        decoder.decode(c)
        assertTrue(c.intel.contains("STEPS: 300"))
    }

    @Test fun `wrong company id leaves ctx untouched`() {
        val c = ctx(mfg = mapOf(0x0158 to ByteArray(26)))
        decoder.decode(c)
        assertNull(c.detectedType)
        assertNull(c.state)
    }

    @Test fun `manufacturer without 5701 prefix leaves ctx untouched`() {
        val c = ctx(mfg = mapOf(0x0157 to hexBytes("0102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f20212223242526")))
        decoder.decode(c)
        assertNull(c.detectedType)
    }
}
