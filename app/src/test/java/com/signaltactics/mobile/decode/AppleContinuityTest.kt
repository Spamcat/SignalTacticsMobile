package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppleContinuityTest {
    private val decoder = AppleContinuityDecoder()

    private fun ctx(
        payloadHex: String,
        txPower: Int? = -59,
        name: String? = null,
        serviceUuids: List<String> = emptyList(),
        timestampMs: Long = 0L,
    ) = DecodeContext(
        address = "AA:BB:CC:DD:EE:FF",
        name = name,
        txPower = txPower,
        rssi = -70,
        timestampMs = timestampMs,
        manufacturerData = if (payloadHex.isEmpty()) emptyMap() else mapOf(0x004C to hex(payloadHex)),
        serviceUuids = serviceUuids,
    )

    private fun hex(s: String): ByteArray {
        val clean = s.replace(" ", "")
        return ByteArray(clean.length / 2) { clean.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }

    @Test fun `no 004C leaves ctx untouched`() {
        val c = ctx("")
        decoder.decode(c)
        assertEquals(null, c.detectedType)
        assertTrue(c.intel.isEmpty())
    }

    @Test fun `tlvs parses type length body`() {
        val tlvs = AppleContinuity.tlvs(hex("0F021B33 10 05 33 1C AA BB CC"))
        // first TLV: type 0x0F, body [0x1B, 0x33]; second: type 0x10, body 5 bytes
        assertEquals(2, tlvs.size)
        assertEquals(0x0F, tlvs[0].type)
        assertTrue(tlvs[0].body.contentEquals(byteArrayOf(0x1B.toByte(), 0x33.toByte())))
        assertEquals(0x10, tlvs[1].type)
        assertEquals(5, tlvs[1].body.size)
    }

    @Test fun `tlvs type 0x01 is length-less 16-byte body`() {
        // 0x01 followed by 16 bytes (first is the would-be length position), then 0x12 0x02 ..
        val tlvs = AppleContinuity.tlvs(hex("01" + "00".repeat(15) + "40" + "12020304"))
        assertEquals(2, tlvs.size)
        assertEquals(0x01, tlvs[0].type)
        assertEquals(16, tlvs[0].body.size)
        assertEquals(0x40.toByte(), tlvs[0].body[15])
        assertEquals(0x12, tlvs[1].type)
        assertTrue(tlvs[1].body.contentEquals(byteArrayOf(0x03.toByte(), 0x04.toByte())))
    }

    @Test fun `tlvs stops at zero type zero length`() {
        val tlvs = AppleContinuity.tlvs(hex("12020304" + "0000" + "0F021B33"))
        assertEquals(1, tlvs.size)
    }

    @Test fun `watch on wrist when txPower 0 and wrist bit set`() {
        // status 0xB3 has 0x20, flags 0x9C has 0x80 -> ON WRIST
        val c = ctx("1005B39CAABBCC", txPower = 0)
        decoder.decode(c)
        assertEquals("Apple Watch", c.detectedType)
        assertEquals("STATUS: ON WRIST / UNLOCKED", c.state)
        assertTrue(c.intel.contains("STATUS: ON WRIST / UNLOCKED"))
    }

    @Test fun `watch off wrist when wrist bit clear`() {
        val c = ctx("1005331CAABBCC", txPower = 0)
        decoder.decode(c)
        assertEquals("Apple Watch", c.detectedType)
        assertEquals("STATUS: OFF WRIST / LOCKED", c.state)
    }

    @Test fun `watch never matches when txPower is null or non-zero`() {
        val nullTx = ctx("1005B39CAABBCC", txPower = null)
        decoder.decode(nullTx)
        assertFalse(nullTx.intel.contains("STATUS: ON WRIST / UNLOCKED"))
        assertTrue(nullTx.detectedType != "Apple Watch")

        val nonzero = ctx("1005B39CAABBCC", txPower = -59)
        decoder.decode(nonzero)
        assertTrue(nonzero.detectedType != "Apple Watch")
    }

    @Test fun `nearby info without wrist bit is Apple Device with raw tag`() {
        val c = ctx("1005" + "11" + "1C" + "AABBCC") // status 0x11: no 0x20
        decoder.decode(c)
        assertEquals("Apple Device", c.detectedType)
        assertTrue(c.intel.any { it.startsWith("NEARBY INFO RAW: STATUS 11 FLAGS 1C TAG AABBCC") })
    }

    @Test fun `airtag offline beacon when length is 0x19`() {
        val c = ctx("1219" + "00".repeat(25))
        decoder.decode(c)
        assertTrue(c.intel.contains("ACTIVE: FINDMY OFFLINE BEACON"))
        assertFalse(c.intel.contains("ACTIVE: FINDMY"))
    }

    @Test fun `airtag 2-byte form gives only FINDMY`() {
        val c = ctx("12020304")
        decoder.decode(c)
        assertTrue(c.intel.contains("ACTIVE: FINDMY"))
        assertFalse(c.intel.contains("ACTIVE: FINDMY OFFLINE BEACON"))
        assertEquals("Apple Find My Device", c.detectedType)
    }

    @Test fun `handoff and foreground calibrate phone lock via PhoneState`() {
        val phone = PhoneState()
        val dec = AppleContinuityDecoder(phone)
        // Nearby Info status 0x33, tagged, with Handoff TLV (0C 0E ...)
        val ni = ctx("1005331CAABBCC" + "0C0E" + "00" + "B900" + "00" + "0000000000000000000000",
            timestampMs = 10_000L)
        dec.decode(ni)
        assertTrue(ni.intel.any { it.startsWith("HANDOFF:") })
        // Foreground packet: overflow TLV 0x01 + Spotify UUID, 0.5 s later
        val fg = ctx("01" + "00".repeat(15) + "40",
            serviceUuids = listOf("3E1D50CD-7E3E-427D-8E1C-B78AA87FE624"),
            timestampMs = 10_500L)
        dec.decode(fg)
        assertTrue(fg.intel.any { it.startsWith("APP IN FOREGROUND:") })
        assertEquals("PHONE: UNLOCKED", fg.state)
        // Now a 0x3B packet with same tag -> LOCKED
        val locked = ctx("10053B1CAABBCC", timestampMs = 20_000L)
        dec.decode(locked)
        assertEquals("PHONE: LOCKED", locked.state)
    }

    @Test fun `no phone label before calibration`() {
        val c = ctx("10053B1CAABBCC", timestampMs = 1_000L)
        decoder.decode(c)
        assertFalse(c.intel.any { it.startsWith("PHONE:") })
        assertEquals(null, c.state)
    }

    @Test fun `airplay target decoded from TLV`() {
        val c = ctx("0906" + "02" + "01" + "C0A80102")
        decoder.decode(c)
        assertTrue(c.intel.contains("AIRPLAY TARGET: 192.168.1.2"))
        assertEquals("AirPlay Target", c.detectedType)
    }

    @Test fun `nearby action decoded`() {
        val c = ctx("0F021B33")
        decoder.decode(c)
        assertTrue(c.intel.contains("NEARBY ACTION: Share Sheet / AirDrop Ready"))
    }

    private fun calibrate(dec: AppleContinuityDecoder) {
        dec.decode(ctx("1005331CAABBCC" + "0C0E" + "00" + "B900" + "00" + "0000000000000000000000",
            timestampMs = 10_000L))
        dec.decode(ctx("01" + "00".repeat(15) + "40",
            serviceUuids = listOf("3E1D50CD-7E3E-427D-8E1C-B78AA87FE624"),
            timestampMs = 10_500L))
    }

    @Test fun `calibration expires on tag change via decoder`() {
        val phone = PhoneState()
        val dec = AppleContinuityDecoder(phone)
        calibrate(dec)
        val newTag = ctx("10053B1CDDEEFF", timestampMs = 20_000L)
        dec.decode(newTag)
        assertFalse(newTag.intel.any { it.startsWith("PHONE:") })
        assertEquals(PhoneState.State.Uncalibrated, phone.stateFor("AA:BB:CC:DD:EE:FF"))
    }

    @Test fun `calibration expires after 24h via decoder`() {
        val phone = PhoneState()
        val dec = AppleContinuityDecoder(phone)
        calibrate(dec) // calibratedAtMs = 10_500
        val at24h = 10_500L + PhoneState.CALIBRATION_EXPIRY_MS
        val still = ctx("10053B1CAABBCC", timestampMs = at24h)
        dec.decode(still)
        assertEquals("PHONE: LOCKED", still.state)
        val expired = ctx("10053B1CAABBCC", timestampMs = at24h + 1L)
        dec.decode(expired)
        assertFalse(expired.intel.any { it.startsWith("PHONE:") })
        assertEquals(null, expired.state)
    }

    @Test fun `foreground-only forces UNLOCKED via decoder`() {
        val fg = ctx("01" + "00".repeat(15) + "40",
            serviceUuids = listOf("3E1D50CD-7E3E-427D-8E1C-B78AA87FE624"),
            timestampMs = 5_000L)
        decoder.decode(fg)
        assertTrue(fg.intel.any { it.startsWith("APP IN FOREGROUND:") })
        assertEquals("PHONE: UNLOCKED", fg.state)
    }

    @Test fun `negative and skewed packet times rejected via decoder`() {
        val neg = ctx("10053B1CAABBCC", timestampMs = -1L)
        decoder.decode(neg)
        assertFalse(neg.intel.any { it.startsWith("PHONE:") })
        val negFg = ctx("01" + "00".repeat(15) + "40",
            serviceUuids = listOf("3E1D50CD-7E3E-427D-8E1C-B78AA87FE624"),
            timestampMs = -1L)
        decoder.decode(negFg)
        assertFalse(negFg.intel.any { it.startsWith("PHONE:") })

        val phone = PhoneState()
        val dec = AppleContinuityDecoder(phone)
        calibrate(dec) // calibratedAtMs = 10_500
        val skewed = ctx("10053B1CAABBCC", timestampMs = 5_000L)
        dec.decode(skewed)
        assertFalse(skewed.intel.any { it.startsWith("PHONE:") })
        assertEquals(PhoneState.State.Uncalibrated, phone.stateFor("AA:BB:CC:DD:EE:FF"))
    }
}
