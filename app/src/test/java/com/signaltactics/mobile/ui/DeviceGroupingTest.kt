package com.signaltactics.mobile.ui

import com.signaltactics.mobile.data.DeviceUi
import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceGroupingTest {
    private fun device(type: String?, tags: List<String> = emptyList()) =
        DeviceUi(address = "00:00:00:00:00:00", type = type, tags = tags)

    @Test fun `explicit type map groups`() {
        assertEquals("TVs", groupFor(device("LG Smart TV")))
        assertEquals("TVs", groupFor(device("Samsung SmartTV")))
        assertEquals("TVs", groupFor(device("Android TV / Set-Top Box")))
        assertEquals("Wearables", groupFor(device("Apple Watch")))
        assertEquals("Wearables", groupFor(device("Meta / Oculus Quest")))
        assertEquals("Phones", groupFor(device("iPhone / iPad")))
        assertEquals("Phones", groupFor(device("Mac")))
        assertEquals("Trackers", groupFor(device("Apple Find My Device")))
        assertEquals("Trackers", groupFor(device("Apple FindMy Device")))
        assertEquals("Audio", groupFor(device("Apple AirPods / Beats")))
        assertEquals("Audio", groupFor(device("Sony Audio Device")))
    }

    @Test fun `sensor tag beats type map`() {
        assertEquals("Sensors", groupFor(device("LG Smart TV", tags = listOf("SENSOR: TEMP"))))
    }

    @Test fun `unmapped types fall back to Other`() {
        assertEquals("Other", groupFor(device("Flipper Zero")))
        assertEquals("Other", groupFor(device(null)))
        assertEquals("Other", groupFor(device("Unknown BLE Device")))
    }

    @Test fun `groupDevices preserves order and omits empty groups`() {
        val groups = groupDevices(
            listOf(device("Flipper Zero"), device("LG Smart TV"), device("Apple Watch")),
        )
        assertEquals(listOf("TVs", "Wearables", "Other"), groups.map { it.first })
        assertEquals(1, groups[0].second.size)
    }

    @Test fun `favorites sort first within group`() {
        val a = DeviceUi(address = "AA:00:00:00:00:01", type = "LG Smart TV")
        val b = DeviceUi(address = "AA:00:00:00:00:02", type = "Samsung SmartTV")
        val groups = groupDevices(listOf(a, b), favorites = setOf(b.address))
        assertEquals(listOf(b, a), groups.single().second)
    }
}
