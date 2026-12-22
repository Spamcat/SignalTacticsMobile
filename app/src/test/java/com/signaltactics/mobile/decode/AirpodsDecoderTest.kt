package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AirpodsDecoderTest {
    private val decoder = AirPodsDecoder()

    private fun hexBytes(hex: String): ByteArray =
        hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun ctx(payloadHex: String) = DecodeContext(
        address = "AA:BB:CC:DD:EE:FF", rssi = -70,
        manufacturerData = mapOf(0x004C to hexBytes(payloadHex)),
    )

    // sensor-ble devices/airpods.js tests, with the 4c00 company id stripped.
    @Test fun `071901 status fixture 1 decodes model and flags`() {
        val c = ctx("071901142071aa9631000848e46443887f0a000000611fb4fd3a53")
        decoder.decode(c)
        assertEquals("Apple AirPods / Beats", c.detectedType)
        assertTrue(c.intel.contains("MODEL: AirPodsPro2 Lightning"))
        assertTrue(c.intel.contains("LEFT_STATUS: 2"))
        assertTrue(c.intel.contains("RIGHT_STATUS: 0"))
        assertTrue(c.intel.contains("CASE_STATUS: 1"))
        assertTrue(c.intel.contains("CHARGE_LEFT: true"))
        assertTrue(c.intel.contains("CHARGE_RIGHT: true"))
        assertTrue(c.intel.contains("CHARGE_CASE: true"))
        assertTrue(c.intel.contains("IN_EAR_LEFT: false"))
        assertTrue(c.intel.contains("IN_EAR_RIGHT: false"))
    }

    @Test fun `071901 status fixture 2 case status 3`() {
        val c = ctx("071901142073aa9631000848e46443887f0a000000611f7973725a")
        decoder.decode(c)
        assertTrue(c.intel.contains("CASE_STATUS: 3"))
        assertTrue(c.intel.contains("MODEL: AirPodsPro2 Lightning"))
    }

    @Test fun `unknown model id stays Unknown`() {
        // Change model id 1420 -> 9920 (unlisted), keep rest of fixture 1.
        val c = ctx("071901992071aa9631000848e46443887f0a000000611fb4fd3a53")
        decoder.decode(c)
        assertTrue(c.intel.contains("MODEL: Unknown"))
    }

    @Test fun `type 07 proximity-pairing battery format`() {
        // 07 05 01 <model 0e20> <flags> <byte4: right nibble 8, left nibble 7>
        val c = ctx("0705010e200187")
        decoder.decode(c)
        assertEquals("Apple AirPods / Beats", c.detectedType)
        assertTrue(c.intel.contains("MODEL: AirPods Pro"))
        assertTrue(c.intel.contains("BATTERY: L 70% R 80%"))
    }

    @Test fun `type 06 is unverified and left untouched`() {
        val c = ctx("0605" + "0000000000")
        decoder.decode(c)
        assertNull(c.detectedType)
        assertNull(c.state)
    }

    @Test fun `non-0719 type 07 is untouched`() {
        val c = ctx("0719011420")
        // Too short for the hex-index status decode (needs 12 hex chars).
        decoder.decode(c)
        assertNull(c.detectedType)
    }

    @Test fun `wrong company id is untouched`() {
        val c = DecodeContext(address = "AA:BB:CC:DD:EE:FF", rssi = -70,
            manufacturerData = mapOf(0x004D to hexBytes("071901142071aa9631000848e46443887f0a000000611fb4fd3a53")))
        decoder.decode(c)
        assertNull(c.detectedType)
    }
}
