package com.signaltactics.mobile.store

import com.signaltactics.mobile.data.Advertisement
import com.signaltactics.mobile.decode.Clock
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class DeviceStoreTest {
    private class FakeClock(var now: Long = 1_000_000L) : Clock {
        override fun nowMs(): Long = now
    }

    private fun hexBytes(hex: String): ByteArray =
        hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun ad(
        clock: FakeClock,
        address: String = "AA:BB:CC:DD:EE:FF",
        name: String? = null,
        rssi: Int = -59,
        txPower: Int? = null,
        manufacturerData: Map<Int, ByteArray> = emptyMap(),
        serviceUuids: List<String> = emptyList(),
        serviceData: Map<String, ByteArray> = emptyMap(),
    ) = Advertisement(
        address = address, name = name, rssi = rssi, txPower = txPower,
        manufacturerData = manufacturerData, serviceUuids = serviceUuids,
        serviceData = serviceData, timestampMs = clock.now,
    )

    private fun samsung(clock: FakeClock, stateByte: String, address: String = "AA:BB:CC:DD:EE:FF") =
        ad(
            clock, address = address, name = "Samsung TV", rssi = -59,
            manufacturerData = mapOf(0x0075 to hexBytes("420400${stateByte}00")),
        )

    private fun cast(clock: FakeClock, address: String = "AA:BB:CC:DD:EE:FF") =
        ad(
            clock, address = address, name = "Living Room TV", rssi = -70,
            manufacturerData = mapOf(0x00E0 to byteArrayOf(0x01)),
        )

    private fun stateless(clock: FakeClock, address: String = "AA:BB:CC:DD:EE:FF") =
        ad(clock, address = address, name = "Samsung TV", rssi = -70)

    @Test fun `transition emits one event and repeat packet emits none`() = runTest {
        val clock = FakeClock()
        val store = DeviceStore(clock)
        val events = mutableListOf<com.signaltactics.mobile.data.Event>()
        backgroundScope.launch { store.events.collect { events.add(it) } }
        runCurrent()

        store.onAdvertisement(samsung(clock, "20"))
        runCurrent()
        assertEquals(1, events.size)
        assertNull(events[0].oldState)
        assertEquals("STATUS: SCREEN ON / ACTIVE", events[0].newState)
        assertEquals("AA:BB:CC:DD:EE:FF", events[0].address)
        assertEquals("Samsung TV", events[0].deviceName)
        assertEquals(1_000_000L, events[0].timestampMs)
        val ui = store.devices.value.getValue("AA:BB:CC:DD:EE:FF")
        assertEquals("STATUS: SCREEN ON / ACTIVE", ui.state)
        assertEquals("Samsung SmartTV", ui.type)
        assertEquals(1, ui.seenCount)
        assertEquals(-59.0, ui.smoothedRssi!!, 0.0)
        assertEquals(1.0, ui.distanceM!!, 0.0)
        assertEquals(1_000_000L, ui.lastSeenMs)

        store.onAdvertisement(samsung(clock, "20"))
        runCurrent()
        assertEquals(1, events.size)
        assertEquals(2, store.devices.value.getValue("AA:BB:CC:DD:EE:FF").seenCount)

        // 01 after the decoder's 120 s window is STANDBY: a real transition.
        clock.now += 121_000L
        store.onAdvertisement(samsung(clock, "01"))
        runCurrent()
        assertEquals(2, events.size)
        assertEquals("STATUS: SCREEN ON / ACTIVE", events[1].oldState)
        assertEquals("STATUS: STANDBY / SCREEN OFF", events[1].newState)
        assertEquals("STATUS: STANDBY / SCREEN OFF",
            store.devices.value.getValue("AA:BB:CC:DD:EE:FF").state)
    }

    @Test fun `state-less packet keeps last state and type`() = runTest {
        val clock = FakeClock()
        val store = DeviceStore(clock)
        val events = mutableListOf<com.signaltactics.mobile.data.Event>()
        backgroundScope.launch { store.events.collect { events.add(it) } }
        runCurrent()

        store.onAdvertisement(samsung(clock, "20"))
        runCurrent()
        store.onAdvertisement(stateless(clock))
        runCurrent()

        assertEquals(1, events.size)
        val ui = store.devices.value.getValue("AA:BB:CC:DD:EE:FF")
        assertEquals("STATUS: SCREEN ON / ACTIVE", ui.state)
        assertEquals(DeviceLifecycle.Active, store.lifecycle("AA:BB:CC:DD:EE:FF"))
        assertEquals("Samsung SmartTV", ui.type)
        assertEquals(2, ui.seenCount)
        assertTrue(ui.smoothedRssi!! > -61.0 && ui.smoothedRssi!! < -59.0)
    }

    @Test fun `first state-less packet has no state and emits no event`() = runTest {
        val clock = FakeClock()
        val store = DeviceStore(clock)
        val events = mutableListOf<com.signaltactics.mobile.data.Event>()
        backgroundScope.launch { store.events.collect { events.add(it) } }
        runCurrent()

        store.onAdvertisement(stateless(clock))
        runCurrent()
        assertTrue(events.isEmpty())
        assertNull(store.devices.value.getValue("AA:BB:CC:DD:EE:FF").state)
    }

    @Test fun `kalman smoothing and distance follow packet rssi`() = runTest {
        val clock = FakeClock()
        val store = DeviceStore(clock)
        store.onAdvertisement(samsung(clock, "20", rssi = -70))
        store.onAdvertisement(samsung(clock, "20", rssi = -70))
        store.onAdvertisement(samsung(clock, "20", rssi = -50))
        val ui = store.devices.value.getValue("AA:BB:CC:DD:EE:FF")
        assertTrue(ui.smoothedRssi!! < -65.0)
        assertEquals(0.44, ui.distanceM!!, 0.0)
        assertEquals(3, ui.seenCount)
    }

    private fun samsung(clock: FakeClock, stateByte: String, rssi: Int) =
        ad(
            clock, address = "AA:BB:CC:DD:EE:FF", name = "Samsung TV", rssi = rssi,
            manufacturerData = mapOf(0x0075 to hexBytes("420400${stateByte}00")),
        )

    @Test fun `cast silence over 60s becomes UNKNOWN with one event`() = runTest {
        val clock = FakeClock()
        val store = DeviceStore(clock)
        val events = mutableListOf<com.signaltactics.mobile.data.Event>()
        backgroundScope.launch { store.events.collect { events.add(it) } }
        runCurrent()

        store.onAdvertisement(cast(clock))
        runCurrent()
        assertEquals("STATUS: AWAKE / CAST READY",
            store.devices.value.getValue("AA:BB:CC:DD:EE:FF").state)
        assertEquals(DeviceLifecycle.Active, store.lifecycle("AA:BB:CC:DD:EE:FF"))
        assertEquals(1, events.size)

        clock.now += 60_000L
        store.tick()
        runCurrent()
        assertEquals("STATUS: AWAKE / CAST READY",
            store.devices.value.getValue("AA:BB:CC:DD:EE:FF").state)
        assertEquals(DeviceLifecycle.Active, store.lifecycle("AA:BB:CC:DD:EE:FF"))

        clock.now += 1L
        store.tick()
        runCurrent()
        assertEquals(2, events.size)
        assertEquals("STATUS: AWAKE / CAST READY", events[1].oldState)
        assertEquals("UNKNOWN", events[1].newState)
        assertEquals("UNKNOWN", store.devices.value.getValue("AA:BB:CC:DD:EE:FF").state)
        assertEquals(DeviceLifecycle.CastSilent, store.lifecycle("AA:BB:CC:DD:EE:FF"))

        store.tick()
        runCurrent()
        assertEquals(2, events.size)
    }

    @Test fun `cast packet after silence returns to AWAKE`() = runTest {
        val clock = FakeClock()
        val store = DeviceStore(clock)
        store.onAdvertisement(cast(clock))
        clock.now += 61_000L
        store.tick()
        assertEquals("UNKNOWN", store.devices.value.getValue("AA:BB:CC:DD:EE:FF").state)
        store.onAdvertisement(cast(clock))
        assertEquals("STATUS: AWAKE / CAST READY",
            store.devices.value.getValue("AA:BB:CC:DD:EE:FF").state)
        assertEquals(DeviceLifecycle.Active, store.lifecycle("AA:BB:CC:DD:EE:FF"))
    }

    @Test fun `device unseen over 120s expires, at 120s it stays`() = runTest {
        val clock = FakeClock()
        val store = DeviceStore(clock)
        store.onAdvertisement(samsung(clock, "20"))
        clock.now += 120_000L
        store.tick()
        assertTrue(store.devices.value.containsKey("AA:BB:CC:DD:EE:FF"))

        clock.now += 1L
        store.tick()
        assertTrue(store.devices.value.isEmpty())
        assertEquals(DeviceLifecycle.Expired, store.lifecycle("AA:BB:CC:DD:EE:FF"))
    }

    @Test fun `reappearing after expiry starts fresh`() = runTest {
        val clock = FakeClock()
        val store = DeviceStore(clock)
        val events = mutableListOf<com.signaltactics.mobile.data.Event>()
        backgroundScope.launch { store.events.collect { events.add(it) } }
        runCurrent()

        store.onAdvertisement(samsung(clock, "20"))
        runCurrent()
        clock.now += 121_000L
        store.tick()
        runCurrent()
        store.onAdvertisement(samsung(clock, "01"))
        runCurrent()

        val ui = store.devices.value.getValue("AA:BB:CC:DD:EE:FF")
        assertEquals(1, ui.seenCount)
        assertEquals("STATUS: STANDBY / SCREEN OFF", ui.state)
        assertEquals(2, events.size)
        assertNull(events[1].oldState)
    }

    @Test fun `LG packet is decoded through the registry`() = runTest {
        val clock = FakeClock()
        val store = DeviceStore(clock)
        store.onAdvertisement(
            ad(clock, name = "LG TV", rssi = -59,
                manufacturerData = mapOf(0x00C4 to hexBytes("1F34151317FD80"))))
        val ui = store.devices.value.getValue("AA:BB:CC:DD:EE:FF")
        assertEquals("LG Smart TV", ui.type)
        assertEquals("POWER: ON", ui.state)
    }

    @Test fun `Apple Find My and Quest packets are decoded through the registry`() = runTest {
        val clock = FakeClock()
        val store = DeviceStore(clock)
        store.onAdvertisement(
            ad(clock, address = "AA:BB:CC:DD:EE:FF",
                manufacturerData = mapOf(0x004C to hexBytes("1219" + "00".repeat(25)))))
        assertEquals("ACTIVE: FINDMY OFFLINE BEACON",
            store.devices.value.getValue("AA:BB:CC:DD:EE:FF").state)

        store.onAdvertisement(
            ad(clock, address = "11:22:33:44:55:66", name = "Quest",
                serviceData = mapOf("0000FEB8-0000-1000-8000-00805F9B34FB" to hexBytes("00230100"))))
        assertEquals("STATUS: OFF FACE / ASLEEP",
            store.devices.value.getValue("11:22:33:44:55:66").state)
    }

    @Test fun `multiple addresses are tracked independently`() = runTest {
        val clock = FakeClock()
        val store = DeviceStore(clock)
        store.onAdvertisement(samsung(clock, "20", address = "AA:BB:CC:DD:EE:FF"))
        store.onAdvertisement(cast(clock, address = "11:22:33:44:55:66"))
        assertEquals(2, store.devices.value.size)
        assertEquals("STATUS: SCREEN ON / ACTIVE",
            store.devices.value.getValue("AA:BB:CC:DD:EE:FF").state)
        assertEquals("STATUS: AWAKE / CAST READY",
            store.devices.value.getValue("11:22:33:44:55:66").state)
    }

    @Test fun `CastSilent then Expired ordering 61s silence then 121s expiry`() = runTest {
        val clock = FakeClock()
        val store = DeviceStore(clock)
        store.onAdvertisement(cast(clock))
        clock.now += 61_000L
        store.tick()
        assertEquals(DeviceLifecycle.CastSilent, store.lifecycle("AA:BB:CC:DD:EE:FF"))
        assertEquals("UNKNOWN", store.devices.value.getValue("AA:BB:CC:DD:EE:FF").state)
        clock.now += 60_000L // age 121s
        store.tick()
        assertTrue(store.devices.value.isEmpty())
        assertEquals(DeviceLifecycle.Expired, store.lifecycle("AA:BB:CC:DD:EE:FF"))
    }

    @Test fun `Cast jump to 121s becomes CastSilent first, not Expired`() = runTest {
        val clock = FakeClock()
        val store = DeviceStore(clock)
        store.onAdvertisement(cast(clock))
        clock.now += 121_000L
        store.tick()
        // Silence check runs before expiry: still tracked as CastSilent.
        assertTrue(store.devices.value.containsKey("AA:BB:CC:DD:EE:FF"))
        assertEquals("UNKNOWN", store.devices.value.getValue("AA:BB:CC:DD:EE:FF").state)
        assertEquals(DeviceLifecycle.CastSilent, store.lifecycle("AA:BB:CC:DD:EE:FF"))
        store.tick()
        assertTrue(store.devices.value.isEmpty())
        assertEquals(DeviceLifecycle.Expired, store.lifecycle("AA:BB:CC:DD:EE:FF"))
    }

    @Test fun `stateless packet keeps CastSilent sticky state and lifecycle`() = runTest {
        val clock = FakeClock()
        val store = DeviceStore(clock)
        store.onAdvertisement(cast(clock))
        clock.now += 61_000L
        store.tick()
        assertEquals(DeviceLifecycle.CastSilent, store.lifecycle("AA:BB:CC:DD:EE:FF"))
        store.onAdvertisement(stateless(clock))
        val ui = store.devices.value.getValue("AA:BB:CC:DD:EE:FF")
        assertEquals("UNKNOWN", ui.state)
        assertEquals(DeviceLifecycle.CastSilent, store.lifecycle("AA:BB:CC:DD:EE:FF"))
        assertEquals(2, ui.seenCount)
    }

    @Test fun `CastSilence keys off typed flag, not state string`() = runTest {
        // A Cast device that received a state-bearing non-Cast packet is no longer Cast.
        val clock = FakeClock()
        val store = DeviceStore(clock)
        store.onAdvertisement(cast(clock))
        store.onAdvertisement(samsung(clock, "20"))
        assertEquals(DeviceLifecycle.Active, store.lifecycle("AA:BB:CC:DD:EE:FF"))
        clock.now += 61_000L
        store.tick()
        assertEquals("STATUS: SCREEN ON / ACTIVE",
            store.devices.value.getValue("AA:BB:CC:DD:EE:FF").state)
        assertEquals(DeviceLifecycle.Active, store.lifecycle("AA:BB:CC:DD:EE:FF"))
    }
}
