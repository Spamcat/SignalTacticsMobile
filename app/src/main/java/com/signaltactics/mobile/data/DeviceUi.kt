package com.signaltactics.mobile.data

data class DeviceUi(
    val address: String,
    val name: String? = null,
    val type: String? = null,
    val state: String? = null,
    val stateKind: String? = null,
    val tags: List<String> = emptyList(),
    val smoothedRssi: Double? = null,
    val distanceM: Double? = null,
    val lastSeenMs: Long = 0L,
    val seenCount: Int = 0,
    val vendor: String? = null,
    /** AD tx power (0x0A) of the latest packet, if present; used for smoothed distance. */
    val txPower: Int? = null,
    /** Measured 1 m reference RSSI (calibration); takes precedence over txPower/default. */
    val calibratedRefRssi: Double? = null,
    /** Company id -> uppercase hex payload (id excluded), for detail sheet / `mfg:` search. */
    val manufacturerHex: Map<Int, String> = emptyMap(),
)
