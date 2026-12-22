package com.signaltactics.mobile.ui

import com.signaltactics.mobile.data.DeviceUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MainActivityTest {

    @Test fun `selected cleared when device expired`() {
        assertNull(MainActivity.clearStaleSelection("AA:BB", null))
    }

    @Test fun `selected kept when device present`() {
        assertEquals("AA:BB",
            MainActivity.clearStaleSelection("AA:BB", DeviceUi(address = "AA:BB")))
    }

    @Test fun `null selected stays null`() {
        assertNull(MainActivity.clearStaleSelection(null, null))
        assertNull(MainActivity.clearStaleSelection(null, DeviceUi(address = "AA:BB")))
    }
}
