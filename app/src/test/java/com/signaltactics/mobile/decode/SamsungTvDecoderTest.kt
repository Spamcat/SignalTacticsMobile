package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SamsungTvDecoderTest {
    private class FakeClock(var now: Long = 1_000_000L) : Clock {
        override fun nowMs(): Long = now
    }

    private fun hexBytes(hex: String): ByteArray =
        hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun ctx(
        address: String = "AA:BB:CC:DD:EE:FF",
        name: String? = "Samsung TV",
        companyId: Int = 0x0075,
        payloadHex: String = "4204200000",
        serviceUuids: List<String> = emptyList(),
    ): DecodeContext = DecodeContext(
        address = address,
        name = name,
        rssi = -70,
        manufacturerData = mapOf(companyId to hexBytes(payloadHex)),
        serviceUuids = serviceUuids,
    )

    // State byte is hex offset 6-8 (4th byte): 42 04 00 <state> 00
    private fun samsung(stateByte: String, address: String = "AA:BB:CC:DD:EE:FF", name: String? = "Samsung TV") =
        ctx(address = address, name = name, payloadHex = "420400${stateByte}00")

    @Test fun `20 sets SCREEN ON ACTIVE and type`() {
        val c = samsung("20")
        SamsungTvDecoder(FakeClock()).decode(c)
        assertEquals("Samsung SmartTV", c.detectedType)
        assertEquals("STATUS: SCREEN ON / ACTIVE", c.state)
        assertTrue(c.intel.contains("STATUS: SCREEN ON / ACTIVE"))
    }

    @Test fun `01 within 120s of 20 stays ACTIVE`() {
        val clock = FakeClock(1_000_000L)
        val decoder = SamsungTvDecoder(clock)
        decoder.decode(samsung("20"))
        clock.now = 1_000_000L + 119_999L
        val c = samsung("01")
        decoder.decode(c)
        assertEquals("STATUS: SCREEN ON / ACTIVE", c.state)
    }

    @Test fun `01 at exactly 120s is no longer within window`() {
        val clock = FakeClock(1_000_000L)
        val decoder = SamsungTvDecoder(clock)
        decoder.decode(samsung("20"))
        clock.now = 1_000_000L + 120_000L
        val c = samsung("01")
        decoder.decode(c)
        assertEquals("STATUS: STANDBY / SCREEN OFF", c.state)
    }

    @Test fun `01 after 120s non-FRAME is STANDBY SCREEN OFF`() {
        val clock = FakeClock(1_000_000L)
        val decoder = SamsungTvDecoder(clock)
        decoder.decode(samsung("20"))
        clock.now = 1_000_000L + 121_000L
        val c = samsung("01")
        decoder.decode(c)
        assertEquals("Samsung SmartTV", c.detectedType)
        assertEquals("STATUS: STANDBY / SCREEN OFF", c.state)
        assertTrue(c.intel.contains("STATUS: STANDBY / SCREEN OFF"))
    }

    @Test fun `01 after 120s FRAME name is ART MODE`() {
        val clock = FakeClock(1_000_000L)
        val decoder = SamsungTvDecoder(clock)
        decoder.decode(samsung("20", name = "Samsung Frame TV"))
        clock.now = 1_000_000L + 121_000L
        val c = samsung("01", name = "Samsung Frame TV")
        decoder.decode(c)
        assertEquals("STATUS: ART MODE / STANDBY", c.state)
    }

    @Test fun `01 with no prior 20 is STANDBY for non-FRAME`() {
        val c = samsung("01")
        SamsungTvDecoder(FakeClock()).decode(c)
        assertEquals("STATUS: STANDBY / SCREEN OFF", c.state)
    }

    @Test fun `01 with no prior 20 is ART MODE for lowercase frame name`() {
        val c = samsung("01", name = "My frame")
        SamsungTvDecoder(FakeClock()).decode(c)
        assertEquals("STATUS: ART MODE / STANDBY", c.state)
    }

    @Test fun `80 is IDLE BACKGROUND`() {
        val c = samsung("80")
        SamsungTvDecoder(FakeClock()).decode(c)
        assertEquals("STATUS: IDLE / BACKGROUND", c.state)
        assertTrue(c.intel.contains("STATUS: IDLE / BACKGROUND"))
    }

    @Test fun `other state byte is UNKNOWN`() {
        val c = samsung("42")
        SamsungTvDecoder(FakeClock()).decode(c)
        assertEquals("STATUS: UNKNOWN (0x42)", c.state)
    }

    @Test fun `non-4204 payload leaves ctx untouched`() {
        val c = ctx(payloadHex = "9999200000")
        SamsungTvDecoder(FakeClock()).decode(c)
        assertNull(c.detectedType)
        assertNull(c.state)
        assertEquals(emptyList<String>(), c.intel)
    }

    @Test fun `4204 payload shorter than 8 hex chars sets type but no state`() {
        val c = ctx(payloadHex = "4204")
        SamsungTvDecoder(FakeClock()).decode(c)
        assertEquals("Samsung SmartTV", c.detectedType)
        assertNull(c.state)
    }

    @Test fun `wrong company id leaves ctx untouched`() {
        val c = ctx(companyId = 0x0076, payloadHex = "4204200000")
        SamsungTvDecoder(FakeClock()).decode(c)
        assertNull(c.detectedType)
        assertNull(c.state)
    }

    @Test fun `lastActive is per-address`() {
        val clock = FakeClock(1_000_000L)
        val decoder = SamsungTvDecoder(clock)
        decoder.decode(samsung("20", address = "AA:00:00:00:00:01"))
        clock.now = 1_000_000L + 60_000L
        val other = samsung("01", address = "AA:00:00:00:00:02")
        decoder.decode(other)
        assertEquals("STATUS: STANDBY / SCREEN OFF", other.state)
    }

    @Test fun `001D deep sleep payload`() {
        val c = ctx(companyId = 0x001D, payloadHex = "00014C")
        SamsungTvDecoder(FakeClock()).decode(c)
        assertEquals("Samsung SmartTV", c.detectedType)
        assertEquals("STATUS: DEEP SLEEP (SOC OFF)", c.state)
        assertTrue(c.intel.contains("STATUS: DEEP SLEEP (SOC OFF)"))
    }

    @Test fun `000F deep sleep payload unnamed is SmartTV Radio`() {
        val c = ctx(companyId = 0x000F, name = "Unknown", payloadHex = "00014C")
        SamsungTvDecoder(FakeClock()).decode(c)
        assertEquals("SmartTV Radio (Deep Sleep)", c.detectedType)
        assertEquals("STATUS: DEEP SLEEP (SOC OFF)", c.state)
    }

    @Test fun `deep sleep suppressed shortly after ACTIVE`() {
        val clock = FakeClock(1_000_000L)
        val decoder = SamsungTvDecoder(clock)
        decoder.decode(samsung("20"))
        clock.now = 1_000_000L + 10_000L
        val c = ctx(companyId = 0x001D, payloadHex = "00014C")
        decoder.decode(c)
        assertNull(c.detectedType)
        assertNull(c.state)
        assertEquals(emptyList<String>(), c.intel)
    }

    @Test fun `deep sleep suppressed shortly after ART MODE`() {
        val clock = FakeClock(1_000_000L)
        val decoder = SamsungTvDecoder(clock)
        // Expire the 20 so the 01 becomes ART MODE.
        decoder.decode(samsung("20", name = "Samsung Frame TV"))
        clock.now = 1_000_000L + 200_000L
        decoder.decode(samsung("01", name = "Samsung Frame TV"))
        clock.now = 1_000_000L + 210_000L
        val c = ctx(companyId = 0x000F, name = "Samsung Frame TV", payloadHex = "00014C")
        decoder.decode(c)
        assertNull(c.state)
        assertEquals(emptyList<String>(), c.intel)
    }

    @Test fun `deep sleep shown after ACTIVE window expires`() {
        val clock = FakeClock(1_000_000L)
        val decoder = SamsungTvDecoder(clock)
        decoder.decode(samsung("20"))
        clock.now = 1_000_000L + 121_000L
        val c = ctx(companyId = 0x001D, payloadHex = "00014C")
        decoder.decode(c)
        assertEquals("STATUS: DEEP SLEEP (SOC OFF)", c.state)
    }

    @Test fun `001D non-deep-sleep payload leaves ctx untouched`() {
        val c = ctx(companyId = 0x001D, payloadHex = "00014D")
        SamsungTvDecoder(FakeClock()).decode(c)
        assertNull(c.detectedType)
        assertNull(c.state)
    }

    @Test fun `deep sleep suppression is per-address`() {
        val clock = FakeClock(1_000_000L)
        val decoder = SamsungTvDecoder(clock)
        decoder.decode(samsung("20", address = "AA:00:00:00:00:01"))
        val c = ctx(address = "AA:00:00:00:00:02", companyId = 0x001D, payloadHex = "00014C")
        decoder.decode(c)
        assertEquals("STATUS: DEEP SLEEP (SOC OFF)", c.state)
    }
}
