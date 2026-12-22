package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TileTrackerDecoderTest {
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

    @Test fun `company 067C is Tile Tracker`() {
        val c = ctx(manufacturerData = mfg(0x067C, "0102"))
        TileTrackerDecoder().decode(c)
        assertEquals("Tile Tracker", c.detectedType)
        assertEquals("network-wireless", c.icon)
        assertTrue(c.intel.contains("TILE TRACKER"))
    }
    @Test fun `FEED service UUID is Tile Tracker`() {
        val c = ctx(serviceUuids = listOf(uuid16("FEED")))
        TileTrackerDecoder().decode(c)
        assertEquals("Tile Tracker", c.detectedType)
        assertTrue(c.intel.contains("TILE TRACKER"))
    }
    @Test fun `short FEED in serviceData is Tile Tracker`() {
        val c = ctx(serviceData = mapOf("FEED" to hexBytes("01")))
        TileTrackerDecoder().decode(c)
        assertEquals("Tile Tracker", c.detectedType)
    }
    @Test fun `other company and UUID untouched`() {
        val c = ctx(manufacturerData = mfg(0x1234, "01"), serviceUuids = listOf(uuid16("FE01")))
        TileTrackerDecoder().decode(c); untouched(c)
    }

}
