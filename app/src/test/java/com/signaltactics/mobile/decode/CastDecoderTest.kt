package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CastDecoderTest {
    private val decoder = CastDecoder()

    private fun ctx(companyId: Int?, name: String?) = DecodeContext(
        address = "AA:BB:CC:DD:EE:FF", name = name, rssi = -70,
        manufacturerData = if (companyId == null) emptyMap() else mapOf(companyId to byteArrayOf(0x01)),
    )

    @Test fun `00E0 with TV name is awake cast ready`() {
        val c = ctx(0x00E0, "Living Room TV")
        decoder.decode(c)
        assertEquals("Android TV / Set-Top Box", c.detectedType)
        assertEquals("video-display", c.icon)
        assertEquals("STATUS: AWAKE / CAST READY", c.state)
        assertTrue(c.intel.contains("STATUS: AWAKE / CAST READY"))
    }

    @Test fun `01A6 with chromecast name matches`() {
        val c = ctx(0x01A6, "Chromecast Ultra")
        decoder.decode(c)
        assertEquals("STATUS: AWAKE / CAST READY", c.state)
    }

    @Test fun `all name keywords match case-insensitively`() {
        for (name in listOf("TELIA Box", "altibox", "My BOX", "Google Chromecast")) {
            val c = ctx(0x00E0, name)
            decoder.decode(c)
            assertEquals("STATUS: AWAKE / CAST READY", c.state)
        }
    }

    @Test fun `company id without keyword does nothing`() {
        val c = ctx(0x00E0, "Kitchen Speaker")
        decoder.decode(c)
        assertNull(c.detectedType)
        assertNull(c.state)
    }

    @Test fun `keyword name without company id does nothing`() {
        val c = ctx(null, "Living Room TV")
        decoder.decode(c)
        assertNull(c.detectedType)
        assertNull(c.state)
    }
}
