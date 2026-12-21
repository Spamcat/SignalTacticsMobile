package com.signaltactics.phone.ui

import com.signaltactics.phone.data.DeviceUi
import com.signaltactics.phone.decode.calcDist

/**
 * Distance derived from the Kalman-smoothed RSSI (not the last raw
 * packet), used for list sorting and radar radius. Null when the device
 * has no smoothed RSSI yet.
 */
fun DeviceUi.smoothedDistanceM(): Double? =
    smoothedRssi?.let { calcDist(it, txPower) }
