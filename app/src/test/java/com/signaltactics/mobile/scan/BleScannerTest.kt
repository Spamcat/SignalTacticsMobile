package com.signaltactics.mobile.scan

import android.bluetooth.BluetoothAdapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BleScannerTest {

    private class FakeAdapter(var enabled: Boolean, var startResult: Boolean) : LeScanAdapter {
        override val isEnabled: Boolean get() = enabled
        override fun startLeScan(callback: BluetoothAdapter.LeScanCallback): Boolean = startResult
        override fun stopLeScan(callback: BluetoothAdapter.LeScanCallback) {}
    }

    @Test fun `lastResultMs is null before any callback`() {
        val scanner = BleScanner(FakeAdapter(enabled = true, startResult = true))
        assertNull(scanner.lastResultMs)
        assertFalse(scanner.isScanning)
    }

    @Test fun `start reports false when adapter disabled`() {
        assertFalse(BleScanner(FakeAdapter(enabled = false, startResult = true)).start())
    }

    @Test fun `start reports adapter startLeScan result`() {
        assertTrue(BleScanner(FakeAdapter(enabled = true, startResult = true)).start())
        assertFalse(BleScanner(FakeAdapter(enabled = true, startResult = false)).start())
    }

    @Test fun `start reports true when already scanning`() {
        val scanner = BleScanner(FakeAdapter(enabled = true, startResult = true))
        assertTrue(scanner.start())
        assertTrue(scanner.start())
        assertTrue(scanner.isScanning)
    }

    @Test fun `callback stamps lastResultMs with packet timestamp`() {
        val scanner = BleScanner(FakeAdapter(enabled = true, startResult = true))
        scanner.onResult("AA:BB:CC:DD:EE:FF", ByteArray(0), -60, 1_234_567L)
        assertEquals(1_234_567L, scanner.lastResultMs)
        scanner.onResult("AA:BB:CC:DD:EE:FF", ByteArray(0), -60, 1_234_568L)
        assertEquals(1_234_568L, scanner.lastResultMs)
    }

    @Test fun `stop clears scanning`() {
        val scanner = BleScanner(FakeAdapter(enabled = true, startResult = true))
        scanner.start()
        scanner.stop()
        assertFalse(scanner.isScanning)
    }
}
