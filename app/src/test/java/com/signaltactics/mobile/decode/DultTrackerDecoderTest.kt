package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DultTrackerDecoderTest {
    private fun hexBytes(hex: String): ByteArray =
        hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun ctx(
        name: String? = null,
        manufacturerData: Map<Int, ByteArray> = emptyMap(),
        serviceUuids: List<String> = emptyList(),
        serviceData: Map<String, ByteArray> = emptyMap(),
        detectedType: String? = null,
    ): DecodeContext = DecodeContext(
        address = "AA:BB:CC:DD:EE:FF",
        name = name,
        rssi = -70,
        manufacturerData = manufacturerData,
        serviceUuids = serviceUuids,
        serviceData = serviceData,
        detectedType = detectedType,
    )

    private fun mfg(id: Int, hex: String) = mapOf(id to hexBytes(hex))
    private fun uuid16(short: String) = "0000${short}-0000-1000-8000-00805F9B34FB"
    private fun untouched(c: DecodeContext) {
        assertNull(c.detectedType); assertNull(c.state); assertEquals(emptyList<String>(), c.intel)
    }

    @Test fun `01 near owner Apple`() {
        val c = ctx(serviceUuids = listOf(uuid16("FCB2")), serviceData = mapOf("FCB2" to hexBytes("0101")))
        DultTrackerDecoder().decode(c)
        assertEquals("Location Tracker (Apple Find My)", c.detectedType)
        assertEquals("Tracker", c.bleClass)
        assertEquals("STATE: NEAR OWNER", c.state)
        assertTrue(c.intel.contains("DULT TRACKER"))
        assertTrue(c.intel.contains("STATE: NEAR OWNER"))
    }
    @Test fun `02 separated Google`() {
        val c = ctx(serviceUuids = listOf("FCB2"), serviceData = mapOf("FCB2" to hexBytes("0200")))
        DultTrackerDecoder().decode(c)
        assertEquals("Location Tracker (Google Find Hub)", c.detectedType)
        assertEquals("STATE: SEPARATED FROM OWNER", c.state)
        assertTrue(c.intel.contains("STATE: SEPARATED FROM OWNER"))
    }
    @Test fun `unknown network generic`() {
        val c = ctx(serviceUuids = listOf(uuid16("FCB2")), serviceData = mapOf("FCB2" to hexBytes("FF01")))
        DultTrackerDecoder().decode(c)
        assertEquals("Location Tracker (DULT)", c.detectedType)
        assertEquals("STATE: NEAR OWNER", c.state)
    }
    @Test fun `short payload no state`() {
        val c = ctx(serviceUuids = listOf(uuid16("FCB2")), serviceData = mapOf("FCB2" to hexBytes("01")))
        DultTrackerDecoder().decode(c)
        assertEquals("Location Tracker (Apple Find My)", c.detectedType)
        assertNull(c.state)
    }
    @Test fun `no FCB2 untouched`() {
        val c = ctx(serviceUuids = listOf(uuid16("FCB3")))
        DultTrackerDecoder().decode(c); untouched(c)
    }

}
