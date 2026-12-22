package com.signaltactics.mobile.scan

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AdStructureParserTest {

    private fun ad(vararg parts: ByteArray): ByteArray {
        val out = mutableListOf<Byte>()
        for (part in parts) {
            out.add(part.size.toByte())
            out.addAll(part.toList())
        }
        return out.toByteArray()
    }

    @Test
    fun parsesNameTxPowerAndManufacturer() {
        val bytes = ad(
            byteArrayOf(0x09.toByte()) + "TestDev".toByteArray(),          // complete local name
            byteArrayOf(0x0A.toByte(), 0xEC.toByte()),                     // txPower -20
            byteArrayOf(0xFF.toByte(), 0x4C.toByte(), 0x00.toByte(), 0x01.toByte(), 0x02.toByte()),   // Apple 0x004C, data 01 02
        )
        val parsed = BleScanner.parseAdStructures(bytes)
        assertEquals("TestDev", parsed.name)
        assertEquals(-20, parsed.txPower)
        assertArrayEquals(byteArrayOf(0x01, 0x02), parsed.manufacturerData[0x004C])
    }

    @Test
    fun parses16BitServiceUuidAndServiceData() {
        val bytes = ad(
            byteArrayOf(0x03.toByte(), 0x0D.toByte(), 0x18.toByte()),               // 0x180D
            byteArrayOf(0x16.toByte(), 0x0D.toByte(), 0x18.toByte(), 0xAA.toByte()),// service data for 0x180D
        )
        val parsed = BleScanner.parseAdStructures(bytes)
        assertEquals(listOf("0000180d-0000-1000-8000-00805f9b34fb"), parsed.serviceUuids)
        assertArrayEquals(
            byteArrayOf(0xAA.toByte()),
            parsed.serviceData["0000180d-0000-1000-8000-00805f9b34fb"],
        )
    }

    @Test
    fun parses32BitServiceUuid() {
        val bytes = ad(
            byteArrayOf(0x06.toByte(), 0x78.toByte(), 0x56.toByte(), 0x34.toByte(), 0x12.toByte()), // 0x12345678
        )
        val parsed = BleScanner.parseAdStructures(bytes)
        assertEquals(listOf("12345678-0000-1000-8000-00805f9b34fb"), parsed.serviceUuids)
    }

    @Test
    fun parses128BitServiceUuid() {
        val bytes = ad(
            byteArrayOf(0x07.toByte(),
                0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08,
                0x09, 0x0A, 0x0B, 0x0C, 0x0D, 0x0E, 0x0F, 0x10,
            ),
        )
        val parsed = BleScanner.parseAdStructures(bytes)
        assertEquals(
            listOf("100f0e0d-0c0b-0a09-0807-060504030201"),
            parsed.serviceUuids,
        )
    }

    @Test
    fun parses128BitServiceData() {
        val bytes = ad(
            byteArrayOf(0x20.toByte(),
                0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08,
                0x09, 0x0A, 0x0B, 0x0C, 0x0D, 0x0E, 0x0F, 0x10,
                0xAA.toByte(),
            ),
        )
        val parsed = BleScanner.parseAdStructures(bytes)
        assertArrayEquals(
            byteArrayOf(0xAA.toByte()),
            parsed.serviceData["100f0e0d-0c0b-0a09-0807-060504030201"],
        )
    }

    @Test
    fun malformedTailIsDropped() {
        val bytes = byteArrayOf(0x05.toByte(), 0x09.toByte(), 'A'.code.toByte(), 'B'.code.toByte()) // truncated
        val parsed = BleScanner.parseAdStructures(bytes)
        assertNull(parsed.name)
    }

    @Test
    fun emptyInputYieldsEmpty() {
        val parsed = BleScanner.parseAdStructures(ByteArray(0))
        assertNull(parsed.name)
        assertEquals(emptyMap<Int, ByteArray>(), parsed.manufacturerData)
    }
}
