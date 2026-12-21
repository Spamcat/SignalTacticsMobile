package com.signaltactics.mobile.ui

import com.signaltactics.mobile.data.DeviceUi
import com.signaltactics.mobile.decode.calcDist
import com.signaltactics.mobile.decode.distanceFromRef

/**
 * Distance derived from the Kalman-smoothed RSSI (not the last raw
 * packet), used for list sorting and radar radius. Null when the device
 * has no smoothed RSSI yet.
 */
fun DeviceUi.smoothedDistanceM(): Double? =
    smoothedRssi?.let { rssi ->
        calibratedRefRssi?.let { distanceFromRef(rssi, it) } ?: calcDist(rssi, txPower)
    }
