package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SamsungTvDecoderTest {

    private fun hexBytes(hex: String): ByteArray =
        hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun ctx(
        address: String = "AA:BB:CC:DD:EE:FF",
        name: String? = "Samsung TV",
        companyId: Int = 0x0075,
        payloadHex: String = "4204200000",
        serviceUuids: List<String> = emptyList(),
        timestampMs: Long = 1_000_000L,
    ): DecodeContext = DecodeContext(
        address = address,
        name = name,
        rssi = -70,
        manufacturerData = mapOf(companyId to hexBytes(payloadHex)),
        serviceUuids = serviceUuids,
        timestampMs = timestampMs,
    )

    // State byte is hex offset 6-8 (4th byte): 42 04 00 <state> 00
    private fun samsung(
        stateByte: String,
        address: String = "AA:BB:CC:DD:EE:FF",
        name: String? = "Samsung TV",
        timestampMs: Long = 1_000_000L,
    ) = ctx(address = address, name = name, payloadHex = "420400${stateByte}00", timestampMs = timestampMs)

    @Test fun `20 sets SCREEN ON ACTIVE and type`() {
        val c = samsung("20")
        SamsungTvDecoder().decode(c)
        assertEquals("Samsung SmartTV", c.detectedType)
        assertEquals("STATUS: SCREEN ON / ACTIVE", c.state)
        assertTrue(c.intel.contains("STATUS: SCREEN ON / ACTIVE"))
    }

    @Test fun `20 records Active entry keyed by packet timestamp`() {
        val decoder = SamsungTvDecoder()
        decoder.decode(samsung("20", timestampMs = 42_000L))
        assertEquals(SamsungTvState.Active, decoder.entries["AA:BB:CC:DD:EE:FF"]?.state)
        assertEquals(42_000L, decoder.entries["AA:BB:CC:DD:EE:FF"]?.timestampMs)
    }

    @Test fun `01 within 120s of 20 stays ACTIVE and becomes Recent`() {
        val decoder = SamsungTvDecoder()
        decoder.decode(samsung("20"))
        val c = samsung("01", timestampMs = 1_000_000L + 119_999L)
        decoder.decode(c)
        assertEquals("STATUS: SCREEN ON / ACTIVE", c.state)
        assertEquals(SamsungTvState.Recent, decoder.entries["AA:BB:CC:DD:EE:FF"]?.state)
    }

    @Test fun `01 at exactly 120s is no longer within window`() {
        val decoder = SamsungTvDecoder()
        decoder.decode(samsung("20"))
        val c = samsung("01", timestampMs = 1_000_000L + 120_000L)
        decoder.decode(c)
        assertEquals("STATUS: STANDBY / SCREEN OFF", c.state)
    }

    @Test fun `01 after 120s non-FRAME is STANDBY SCREEN OFF`() {
        val decoder = SamsungTvDecoder()
        decoder.decode(samsung("20"))
        val c = samsung("01", timestampMs = 1_000_000L + 121_000L)
        decoder.decode(c)
        assertEquals("Samsung SmartTV", c.detectedType)
        assertEquals("STATUS: STANDBY / SCREEN OFF", c.state)
        assertTrue(c.intel.contains("STATUS: STANDBY / SCREEN OFF"))
        assertEquals(SamsungTvState.Standby, decoder.entries["AA:BB:CC:DD:EE:FF"]?.state)
    }

    @Test fun `01 after 120s FRAME name is ART MODE`() {
        val decoder = SamsungTvDecoder()
        decoder.decode(samsung("20", name = "Samsung Frame TV"))
        val c = samsung("01", name = "Samsung Frame TV", timestampMs = 1_000_000L + 121_000L)
        decoder.decode(c)
        assertEquals("STATUS: ART MODE / STANDBY", c.state)
        assertEquals(SamsungTvState.Art, decoder.entries["AA:BB:CC:DD:EE:FF"]?.state)
    }

    @Test fun `01 with no prior 20 is STANDBY for non-FRAME`() {
        val c = samsung("01")
        SamsungTvDecoder().decode(c)
        assertEquals("STATUS: STANDBY / SCREEN OFF", c.state)
    }

    @Test fun `01 with no prior 20 is ART MODE for lowercase frame name`() {
        val c = samsung("01", name = "My frame")
        SamsungTvDecoder().decode(c)
        assertEquals("STATUS: ART MODE / STANDBY", c.state)
    }

    @Test fun `80 is IDLE BACKGROUND`() {
        val c = samsung("80")
        val decoder = SamsungTvDecoder()
        decoder.decode(c)
        assertEquals("STATUS: IDLE / BACKGROUND", c.state)
        assertTrue(c.intel.contains("STATUS: IDLE / BACKGROUND"))
        assertEquals(SamsungTvState.Idle, decoder.entries["AA:BB:CC:DD:EE:FF"]?.state)
    }

    @Test fun `other state byte is UNKNOWN`() {
        val c = samsung("42")
        SamsungTvDecoder().decode(c)
        assertEquals("STATUS: UNKNOWN (0x42)", c.state)
    }

    @Test fun `non-4204 payload leaves ctx untouched`() {
        val c = ctx(payloadHex = "9999200000")
        SamsungTvDecoder().decode(c)
        assertNull(c.detectedType)
        assertNull(c.state)
        assertEquals(emptyList<String>(), c.intel)
    }

    @Test fun `4204 payload shorter than 8 hex chars sets type but no state`() {
        val c = ctx(payloadHex = "4204")
        SamsungTvDecoder().decode(c)
        assertEquals("Samsung SmartTV", c.detectedType)
        assertNull(c.state)
    }

    @Test fun `wrong company id leaves ctx untouched`() {
        val c = ctx(companyId = 0x0076, payloadHex = "4204200000")
        SamsungTvDecoder().decode(c)
        assertNull(c.detectedType)
        assertNull(c.state)
    }

    @Test fun `lastActive is per-address`() {
        val decoder = SamsungTvDecoder()
        decoder.decode(samsung("20", address = "AA:00:00:00:00:01"))
        val other = samsung("01", address = "AA:00:00:00:00:02", timestampMs = 1_000_000L + 60_000L)
        decoder.decode(other)
        assertEquals("STATUS: STANDBY / SCREEN OFF", other.state)
    }

    @Test fun `001D deep sleep payload`() {
        val c = ctx(companyId = 0x001D, payloadHex = "00014C")
        SamsungTvDecoder().decode(c)
        assertEquals("Samsung SmartTV", c.detectedType)
        assertEquals("STATUS: DEEP SLEEP (SOC OFF)", c.state)
        assertTrue(c.intel.contains("STATUS: DEEP SLEEP (SOC OFF)"))
    }

    @Test fun `000F deep sleep payload unnamed is SmartTV Radio`() {
        val c = ctx(companyId = 0x000F, name = "Unknown", payloadHex = "00014C")
        SamsungTvDecoder().decode(c)
        assertEquals("SmartTV Radio (Deep Sleep)", c.detectedType)
        assertEquals("STATUS: DEEP SLEEP (SOC OFF)", c.state)
    }

    @Test fun `deep sleep suppressed shortly after ACTIVE`() {
        val decoder = SamsungTvDecoder()
        decoder.decode(samsung("20"))
        val c = ctx(companyId = 0x001D, payloadHex = "00014C", timestampMs = 1_000_000L + 10_000L)
        decoder.decode(c)
        assertNull(c.detectedType)
        assertNull(c.state)
        assertEquals(emptyList<String>(), c.intel)
    }

    @Test fun `deep sleep suppressed shortly after ART MODE`() {
        val decoder = SamsungTvDecoder()
        decoder.decode(samsung("20", name = "Samsung Frame TV"))
        decoder.decode(samsung("01", name = "Samsung Frame TV", timestampMs = 1_000_000L + 200_000L))
        val c = ctx(companyId = 0x000F, name = "Samsung Frame TV", payloadHex = "00014C",
            timestampMs = 1_000_000L + 210_000L)
        decoder.decode(c)
        assertNull(c.state)
        assertEquals(emptyList<String>(), c.intel)
    }

    @Test fun `deep sleep shown after ACTIVE window expires`() {
        val decoder = SamsungTvDecoder()
        decoder.decode(samsung("20"))
        val c = ctx(companyId = 0x001D, payloadHex = "00014C", timestampMs = 1_000_000L + 121_000L)
        decoder.decode(c)
        assertEquals("STATUS: DEEP SLEEP (SOC OFF)", c.state)
    }

    @Test fun `001D non-deep-sleep payload leaves ctx untouched`() {
        val c = ctx(companyId = 0x001D, payloadHex = "00014D")
        SamsungTvDecoder().decode(c)
        assertNull(c.detectedType)
        assertNull(c.state)
    }

    @Test fun `deep sleep suppression is per-address`() {
        val decoder = SamsungTvDecoder()
        decoder.decode(samsung("20", address = "AA:00:00:00:00:01"))
        val c = ctx(address = "AA:00:00:00:00:02", companyId = 0x001D, payloadHex = "00014C")
        decoder.decode(c)
        assertEquals("STATUS: DEEP SLEEP (SOC OFF)", c.state)
    }

    @Test fun `expired entries are pruned individually, not cleared`() {
        val decoder = SamsungTvDecoder()
        decoder.decode(samsung("20", address = "AA:00:00:00:00:01"))
        decoder.decode(samsung("20", address = "AA:00:00:00:00:02", timestampMs = 1_000_000L + 10_000L))
        // At +121s the first entry is expired (age 121s) but the second is fresh (age 111s).
        val c = samsung("01", address = "AA:00:00:00:00:02", timestampMs = 1_000_000L + 121_000L)
        decoder.decode(c)
        assertEquals("STATUS: SCREEN ON / ACTIVE", c.state)
        assertEquals(1, decoder.entries.size)
    }

    @Test fun `cap prunes only the eldest entry`() {
        val decoder = SamsungTvDecoder()
        for (i in 0 until 5000) {
            decoder.decode(samsung("20", address = "AA:00:00:00:%02X:%02X".format(i / 256, i % 256)))
        }
        assertEquals(5000, decoder.entries.size)
        // One more distinct address must evict only the eldest, not clear all.
        decoder.decode(samsung("20", address = "AA:00:00:00:FF:FF", timestampMs = 1_000_001L))
        assertEquals(5000, decoder.entries.size)
        assertNull(decoder.entries["AA:00:00:00:00:00"])
        assertEquals(SamsungTvState.Active, decoder.entries["AA:00:00:00:00:01"]?.state)
    }
}
