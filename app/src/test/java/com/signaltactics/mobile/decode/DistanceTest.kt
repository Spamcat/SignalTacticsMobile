package com.signaltactics.mobile.decode

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DistanceTest {
    @Test fun `default reference gives 1m at -59`() {
        assertEquals(1.0, calcDist(-59, null), 0.0)
    }

    // Plan's `calcDist(-41, -41) == 1.0` is arithmetically wrong under
    // ref = txPower - 41: ref = -82, so (-41 - (-82)) / 25 gives 0.02.
    // The 1.0 case for ref -82 is rssi = -82.
    @Test fun `tx power -41 gives ref -82`() {
        assertEquals(1.0, calcDist(-82, -41), 0.0)
        assertEquals(0.02, calcDist(-41, -41), 0.0)
    }

    @Test fun `weak signal is far`() {
        assertTrue(calcDist(-100, null) > 10.0)
    }

    @Test fun `tx power -18 gives ref -59`() {
        assertEquals(1.0, calcDist(-59, -18), 0.0)
    }

    @Test fun `out of range tx power falls back to -59`() {
        assertEquals(1.0, calcDist(-59, 21), 0.0)
        assertEquals(1.0, calcDist(-59, -101), 0.0)
    }
}
