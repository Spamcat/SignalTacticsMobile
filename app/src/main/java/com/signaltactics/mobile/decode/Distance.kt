package com.signaltactics.mobile.decode

import kotlin.math.pow
import kotlin.math.round

/**
 * Transliteration of `st_utils.calc_dist` (TX_POWER_1M = -59, PATH_LOSS_EXP = 2.5).
 * `rssi` first, `txPower` second, as in upstream.
 */
const val TX_POWER_1M: Double = -59.0
const val PATH_LOSS_EXP: Double = 2.5

fun calcDist(rssi: Int, txPower: Int?): Double = calcDist(rssi.toDouble(), txPower)

/** Double-RSSI overload, for smoothed (Kalman-filtered) RSSI in the UI. */
fun calcDist(rssi: Double, txPower: Int?): Double {
    var ref = TX_POWER_1M
    if (txPower != null && txPower in -100..20) {
        ref = (txPower - 41).toDouble()
    }
    return distanceFromRef(rssi, ref)
}

/** Distance from a measured 1 m reference RSSI (calibrated device). */
fun distanceFromRef(rssi: Double, refRssi: Double): Double =
    round(10.0.pow((refRssi - rssi) / (10 * PATH_LOSS_EXP)) * 100.0) / 100.0
