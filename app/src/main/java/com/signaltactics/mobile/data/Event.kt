package com.signaltactics.mobile.data

data class Event(
    val timestampMs: Long,
    val address: String,
    val deviceName: String? = null,
    val oldState: String? = null,
    val newState: String? = null,
)
