package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlejdMeshDecoderTest {
    private fun hexBytes(h: String) = ByteArray(h.length / 2) { h.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    private fun ctx(address: String = "DC:E6:E2:45:05:0B", name: String? = "P mesh", payloadHex: String = "010203040B0545E2E6DCAABBCCDDEEFF" + "FF", uuids: List<String> = emptyList()) =
        DecodeContext(address = address, name = name, rssi = -70,
            manufacturerData = if (payloadHex.isEmpty()) emptyMap() else mapOf(0x0377 to hexBytes(payloadHex)), serviceUuids = uuids)
    @Test fun `full 17-byte payload decodes node mesh and raw`() {
        val c = ctx(); PlejdMeshDecoder().decode(c)
        assertEquals("Plejd Lighting (mesh node)", c.detectedType); assertEquals("Lighting", c.bleClass)
        assertTrue(c.intel.contains("PLEJD MESH")); assertTrue(c.intel.contains("NODE MAC: DC:E6:E2:45:05:0B"))
        assertFalse(c.intel.contains("NODE MAC DIFFERS FROM ADDRESS"))
        assertTrue(c.intel.contains("MESH: PLEJD AABBCCDDEEFF (CANDIDATE)"))
        assertTrue(c.intel.contains("PLEJD RAW: HDR 01020304 B16 FF"))
    }
    @Test fun `address differing from node is flagged`() {
        val c = ctx(address = "AA:BB:CC:DD:EE:FF"); PlejdMeshDecoder().decode(c)
        assertTrue(c.intel.contains("NODE MAC DIFFERS FROM ADDRESS"))
    }
    @Test fun `short payload tags only`() {
        val c = ctx(payloadHex = "0102"); PlejdMeshDecoder().decode(c)
        assertEquals("Plejd Lighting (mesh node)", c.detectedType)
        assertTrue(c.intel.contains("PLEJD MESH")); assertFalse(c.intel.any { it.startsWith("NODE MAC:") })
    }
    @Test fun `name P mesh alone tags`() {
        val c = ctx(payloadHex = "", name = "P mesh"); PlejdMeshDecoder().decode(c)
        assertEquals("Plejd Lighting (mesh node)", c.detectedType); assertTrue(c.intel.contains("PLEJD MESH"))
    }
    @Test fun `Plejd UUID alone tags`() {
        val c = ctx(name = "Other", payloadHex = "", uuids = listOf("31BA0001-6085-4726-BE45-040C957391B5")); PlejdMeshDecoder().decode(c)
        assertEquals("Plejd Lighting (mesh node)", c.detectedType)
    }
    @Test fun `no selector leaves ctx untouched`() {
        val c = ctx(name = "Other", payloadHex = ""); PlejdMeshDecoder().decode(c); assertNull(c.detectedType)
    }
}
