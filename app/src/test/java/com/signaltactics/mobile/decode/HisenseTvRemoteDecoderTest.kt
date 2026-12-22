package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HisenseTvRemoteDecoderTest {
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

    private fun remotePayload(model: String) = hexBytes("FFFF") + model.toByteArray()

    @Test fun `ERF model in FFFF payload`() {
        val c = ctx(manufacturerData = mapOf(0x000D to remotePayload("ERF2W38V1.01")))
        HisenseTvRemoteDecoder().decode(c)
        assertEquals("Hisense TV Remote", c.detectedType)
        assertEquals("video-display", c.icon)
        assertEquals("Remote Control", c.bleClass)
        assertTrue(c.intel.contains("MODEL: ERF2W38V1.01"))
        assertTrue(c.intel.contains("HISENSE REMOTE (HID, wakes on keypress)"))
    }
    @Test fun `HISENSE name without model`() {
        val c = ctx(name = "Hisense Remote", manufacturerData = mfg(0x000D, "FFFF0102"))
        HisenseTvRemoteDecoder().decode(c)
        assertEquals("Hisense TV Remote", c.detectedType)
        assertTrue(c.intel.contains("HISENSE REMOTE (HID, wakes on keypress)"))
        assertTrue(c.intel.none { it.startsWith("MODEL:") })
    }
    @Test fun `generic TI device untouched`() {
        val c = ctx(name = "TI Sensor", manufacturerData = mfg(0x000D, "FFFF0102"))
        HisenseTvRemoteDecoder().decode(c); untouched(c)
    }
    @Test fun `ERF model without FFFF prefix`() {
        val c = ctx(manufacturerData = mapOf(0x000D to "ERF2W38".toByteArray()))
        HisenseTvRemoteDecoder().decode(c)
        assertEquals("Hisense TV Remote", c.detectedType)
        assertTrue(c.intel.contains("MODEL: ERF2W38"))
    }

}
