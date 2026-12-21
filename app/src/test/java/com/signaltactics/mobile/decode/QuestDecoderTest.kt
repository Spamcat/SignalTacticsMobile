package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestDecoderTest {
    private val decoder = QuestDecoder()

    private fun ctx(
        mfg: Map<Int, ByteArray> = emptyMap(),
        serviceData: Map<String, ByteArray> = emptyMap(),
        name: String? = null,
        serviceUuids: List<String> = emptyList(),
    ) = DecodeContext(address = "AA:BB:CC:DD:EE:FF", name = name, rssi = -70,
        manufacturerData = mfg, serviceData = serviceData, serviceUuids = serviceUuids)

    private fun ascii(s: String) = s.toByteArray(Charsets.US_ASCII)

    private fun svcHex(hex: String) = ByteArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    @Test fun `058E serial is reported as SN`() {
        val c = ctx(mfg = mapOf(0x058E to ascii("1ABC23DEF456")))
        decoder.decode(c)
        assertEquals("Meta / Oculus Quest", c.detectedType)
        assertTrue(c.intel.contains("SN: 1ABC23DEF456"))
    }

    @Test fun `short or non-alnum serial is not reported`() {
        val short = ctx(mfg = mapOf(0x058E to ascii("ABC12")))
        decoder.decode(short)
        assertFalse(short.intel.any { it.startsWith("SN:") })
        assertEquals("Meta / Oculus Quest", short.detectedType)

        val punct = ctx(mfg = mapOf(0x058E to ascii("1ABC-23DEF4")))
        decoder.decode(punct)
        assertFalse(punct.intel.any { it.startsWith("SN:") })
    }

    @Test fun `2301 in FEB8 service data means off face asleep`() {
        val c = ctx(serviceData = mapOf("FEB8" to svcHex("00230100")))
        decoder.decode(c)
        assertEquals("STATUS: OFF FACE / ASLEEP", c.state)
        assertTrue(c.intel.contains("STATUS: OFF FACE / ASLEEP"))
    }

    @Test fun `2300 and 2302 in FEB8 mean in use active`() {
        for (code in listOf("2300", "2302")) {
            val c = ctx(serviceData = mapOf("0000FEB8-0000-1000-8000-00805F9B34FB" to svcHex("00${code}00")))
            decoder.decode(c)
            assertEquals("STATUS: IN USE / ACTIVE", c.state)
        }
    }

    @Test fun `state codes without FEB8 give no state`() {
        val c = ctx(serviceData = mapOf("FE9F" to svcHex("00230100")))
        decoder.decode(c)
        assertNull(c.state)
        assertFalse(c.intel.any { it.contains("OFF FACE") || it.contains("IN USE") })
    }

    @Test fun `no data at all leaves ctx untouched`() {
        val c = ctx()
        decoder.decode(c)
        assertNull(c.detectedType)
        assertNull(c.state)
    }
}
