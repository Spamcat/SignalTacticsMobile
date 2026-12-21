package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FallbackDecoderTest {
    private val decoder = FallbackDecoder()

    private fun ctx(
        name: String? = null,
        serviceUuids: List<String> = emptyList(),
        detectedType: String? = null,
    ) = DecodeContext(address = "AA:BB:CC:DD:EE:FF", name = name, rssi = -70,
        serviceUuids = serviceUuids, detectedType = detectedType)

    @Test fun `already-typed device is left alone`() {
        val c = ctx(name = "Living Room TV", detectedType = "Samsung SmartTV")
        decoder.decode(c)
        assertEquals("Samsung SmartTV", c.detectedType)
        assertNull(c.state)
    }

    @Test fun `TV-like name gives generic TV type, no state`() {
        val c = ctx(name = "WebOS TV")
        decoder.decode(c)
        assertEquals("Smart TV / STB", c.detectedType)
        assertNull(c.state)
    }

    @Test fun `flipper and smartthings names`() {
        assertEquals("Flipper Zero", ctx(name = "Flipper Zero").also { decoder.decode(it) }.detectedType)
        assertEquals("Samsung SmartThings", ctx(name = "SmartThings Hub").also { decoder.decode(it) }.detectedType)
    }

    @Test fun `service UUIDs give generic types, no state`() {
        val fe9f = ctx(serviceUuids = listOf("0000FE9F-0000-1000-8000-00805F9B34FB"))
        decoder.decode(fe9f)
        assertEquals("Google Beacon", fe9f.detectedType)
        assertNull(fe9f.state)

        val feb8 = ctx(serviceUuids = listOf("FEB8"))
        decoder.decode(feb8)
        assertEquals("Meta Quest / Meta Device", feb8.detectedType)
        assertNull(feb8.state)
    }

    @Test fun `named but unknown device is generic BLE, no state`() {
        val c = ctx(name = "Random Gadget")
        decoder.decode(c)
        assertEquals("Generic BLE Device", c.detectedType)
        assertNull(c.state)
    }

    @Test fun `unnamed device is unknown, no state`() {
        val c = ctx()
        decoder.decode(c)
        assertEquals("Unknown BLE Device", c.detectedType)
        assertNull(c.state)
    }
}
