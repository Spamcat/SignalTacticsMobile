package com.signaltactics.mobile.decode

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KalmanFilterTest {
    @Test fun `first measurement passes through`() {
        val f = KalmanFilter()
        assertEquals(-70.0, f.update(-70.0), 0.0)
    }

    @Test fun `smoothing pulls spike toward prior`() {
        val f = KalmanFilter()
        f.update(-70.0)
        f.update(-70.0)
        assertTrue(f.update(-50.0) < -65.0)
    }
}
