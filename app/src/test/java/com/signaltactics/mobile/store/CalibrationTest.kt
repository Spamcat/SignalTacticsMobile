package com.signaltactics.mobile.store

import com.signaltactics.mobile.data.Advertisement
import com.signaltactics.mobile.decode.Clock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import java.lang.reflect.Modifier
import org.junit.Test

class CalibrationTest {

    private fun ad(rssi: Int, ts: Long = 1_000L) = Advertisement(
        address = "AA:BB:CC:DD:EE:FF",
        name = "FindMy",
        rssi = rssi,
        txPower = null,
        manufacturerData = mapOf(0x004C to byteArrayOf(0x12, 0x19)),
        serviceUuids = emptyList(),
        serviceData = emptyMap(),
        timestampMs = ts,
    )

    @Test
    fun calibratedReferenceDrivesDistance() = runTest {
        val store = DeviceStore(clock = Clock { 1_000L })
        store.onAdvertisement(ad(-70))
        // Uncalibrated: default -59 ref gives 2.75 m at -70 dBm.
        assertEquals(2.75, store.devices.value.getValue("AA:BB:CC:DD:EE:FF").distanceM!!, 0.01)
        store.calibrate("AA:BB:CC:DD:EE:FF")
        // At the reference RSSI distance is exactly 1.0 m.
        assertEquals(1.0, store.devices.value.getValue("AA:BB:CC:DD:EE:FF").distanceM!!, 0.01)
    }

    @Test
    fun resetCalibrationRestoresDefaultDistance() = runTest {
        val store = DeviceStore(clock = Clock { 1_000L })
        store.onAdvertisement(ad(-70))
        store.calibrate("AA:BB:CC:DD:EE:FF")
        store.resetCalibration("AA:BB:CC:DD:EE:FF")
        val ui = store.devices.value.getValue("AA:BB:CC:DD:EE:FF")
        assertEquals(2.75, ui.distanceM!!, 0.01)
        assertEquals(null, ui.calibratedRefRssi)
    }

    @Test
    fun resetCalibrationWithoutCalibrationIsNoOp() = runTest {
        val store = DeviceStore(clock = Clock { 1_000L })
        store.onAdvertisement(ad(-70))
        store.resetCalibration("AA:BB:CC:DD:EE:FF")
        assertEquals(2.75, store.devices.value.getValue("AA:BB:CC:DD:EE:FF").distanceM!!, 0.01)
    }

    @Test
    fun calibrateUnknownAddressReturnsNullAndResetIsNoOp() = runTest {
        val store = DeviceStore(clock = Clock { 1_000L })
        assertNull(store.calibrate("AA:BB:CC:DD:EE:FF"))
        store.resetCalibration("AA:BB:CC:DD:EE:FF")
        store.onAdvertisement(ad(-70))
        assertEquals(2.75, store.devices.value.getValue("AA:BB:CC:DD:EE:FF").distanceM!!, 0.01)
    }

    @Test
    fun calibrationIsPrivateNoPublicMutableMap() = runTest {
        val fields = DeviceStore::class.java.declaredFields
        assertTrue(fields.none { it.name == "calibration" && Modifier.isPublic(it.modifiers) })
        val ctor = DeviceStore::class.java.constructors.first()
        assertTrue(ctor.parameterTypes.none { it == java.util.Map::class.java })
    }
}
