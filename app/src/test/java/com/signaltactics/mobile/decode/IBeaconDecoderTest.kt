package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IBeaconDecoderTest {
    private val decoder = IBeaconDecoder()

    private fun hexBytes(hex: String): ByteArray =
        hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun ctx(payload: ByteArray) = DecodeContext(
        address = "AA:BB:CC:DD:EE:FF", rssi = -70,
        manufacturerData = mapOf(0x004C to payload),
    )

    // Payload without company id: 0215 | UUID(16) | major BE | minor BE | txPower signed.
    @Test fun `25-byte-with-id equivalent 23-byte payload decodes uuid major minor txpower`() {
        val c = ctx(hexBytes("0215" + "00112233445566778899aabbccddeeff" + "0001" + "0002" + "c5"))
        decoder.decode(c)
        assertEquals("iBeacon", c.detectedType)
        assertTrue(c.intel.contains("UUID: 00112233-4455-6677-8899-AABBCCDDEEFF"))
        assertTrue(c.intel.contains("MAJOR: 1"))
        assertTrue(c.intel.contains("MINOR: 2"))
        assertTrue(c.intel.contains("TXPOWER: -59 dBm"))
        assertEquals("STATUS: IBEACON (MAJOR 1 / MINOR 2)", c.state)
    }

    @Test fun `25-byte payload with trailing padding still decodes`() {
        val c = ctx(hexBytes("0215" + "00112233445566778899aabbccddeeff" + "0001" + "0002" + "c5" + "0000"))
        decoder.decode(c)
        assertEquals("iBeacon", c.detectedType)
        assertTrue(c.intel.contains("TXPOWER: -59 dBm"))
    }

    @Test fun `positive txpower and multi-byte major`() {
        val c = ctx(hexBytes("0215" + "ffffffffffffffffffffffffffffffff" + "1234" + "abcd" + "10"))
        decoder.decode(c)
        assertTrue(c.intel.contains("MAJOR: 4660"))
        assertTrue(c.intel.contains("MINOR: 43981"))
        assertTrue(c.intel.contains("TXPOWER: 16 dBm"))
    }

    @Test fun `non-0215 payload is untouched`() {
        val c = ctx(hexBytes("071901142071aa9631000848e46443887f0a000000611fb4fd3a53"))
        decoder.decode(c)
        assertNull(c.detectedType)
        assertNull(c.state)
    }

    @Test fun `short payload is untouched`() {
        val c = ctx(hexBytes("0215" + "0011"))
        decoder.decode(c)
        assertNull(c.detectedType)
    }

    @Test fun `wrong company id is untouched`() {
        val c = DecodeContext(address = "AA:BB:CC:DD:EE:FF", rssi = -70,
            manufacturerData = mapOf(0x004D to hexBytes("0215" + "00112233445566778899aabbccddeeff" + "0001" + "0002" + "c5")))
        decoder.decode(c)
        assertNull(c.detectedType)
    }
}
