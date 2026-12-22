package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AirthingsMonitorDecoderTest {
    private fun leBytes(v: Long): ByteArray = ByteArray(4) { ((v shr (8 * it)) and 0xFF).toByte() }
    private fun ctx(serial: Long = 29001234L, payload: ByteArray? = null) = DecodeContext(
        address = "AA:BB:CC:DD:EE:FF", rssi = -70,
        manufacturerData = mapOf(0x0334 to (payload ?: leBytes(serial))))
    @Test fun `2900 serial is Wave with SERIAL tag`() {
        val c = ctx(29001234L); AirthingsMonitorDecoder().decode(c)
        assertEquals("Airthings Wave Air Quality Sensor", c.detectedType)
        assertEquals("Sensor", c.bleClass)
        assertTrue(c.intel.contains("SERIAL: 29001234")); assertTrue(c.intel.contains("AIRTHINGS"))
    }
    @Test fun `2920 is Wave Mini and 321 is Wave Enhance`() {
        val mini = ctx(29209999L); AirthingsMonitorDecoder().decode(mini)
        assertEquals("Airthings Wave Mini Air Quality Sensor", mini.detectedType)
        val enhance = ctx(32112345L); AirthingsMonitorDecoder().decode(enhance)
        assertEquals("Airthings Wave Enhance Air Quality Sensor", enhance.detectedType)
        assertTrue(enhance.intel.contains("SERIAL: 32112345"))
    }
    @Test fun `unknown prefix is generic without SERIAL`() {
        val c = ctx(99991234L); AirthingsMonitorDecoder().decode(c)
        assertEquals("Airthings Air Quality Sensor", c.detectedType)
        assertFalse(c.intel.any { it.startsWith("SERIAL:") })
        assertTrue(c.intel.contains("AIRTHINGS"))
    }
    @Test fun `short payload is generic`() {
        val c = ctx(payload = byteArrayOf(0x01, 0x02)); AirthingsMonitorDecoder().decode(c)
        assertEquals("Airthings Air Quality Sensor", c.detectedType)
        assertFalse(c.intel.any { it.startsWith("SERIAL:") })
    }
    @Test fun `wrong company leaves ctx untouched`() {
        val c = DecodeContext(address = "AA:BB:CC:DD:EE:FF", rssi = -70, manufacturerData = mapOf(0x0335 to leBytes(29001234L)))
        AirthingsMonitorDecoder().decode(c); assertNull(c.detectedType); assertEquals(emptyList<String>(), c.intel)
    }
}
