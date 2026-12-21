package com.signaltactics.mobile.decode

/** Transliteration of `st_utils.KalmanFilter` (q=0.001, r=10.0). */
class KalmanFilter(
    private val q: Double = 0.001,
    private val r: Double = 10.0,
) {
    private var x: Double? = null
    private var p: Double = 1.0

    fun update(measurement: Double): Double {
        if (x == null) {
            x = measurement
            return x!!
        }
        val pPrior = p + q
        val k = pPrior / (pPrior + r)
        x = x!! + k * (measurement - x!!)
        p = (1 - k) * pPrior
        return x!!
    }
}
