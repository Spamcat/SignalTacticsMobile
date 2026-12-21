package com.signaltactics.phone.data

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
)
