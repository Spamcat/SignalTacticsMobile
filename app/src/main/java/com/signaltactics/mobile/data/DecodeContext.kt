package com.signaltactics.mobile.data

/**
 * Mutable per-advertisement decode context, mirroring upstream's `ctx` dict:
 * decoders mutate it in place via [com.signaltactics.mobile.decode.Decoder].
 */
class DecodeContext(
    var address: String = "",
    var name: String? = null,
    var vendor: String? = null,
    var intel: MutableList<String> = mutableListOf(),
    var detectedType: String? = null,
    var icon: String? = null,
    var txPower: Int? = null,
    var rssi: Int = 0,
    var manufacturerData: Map<Int, ByteArray> = emptyMap(),
    var serviceUuids: List<String> = emptyList(),
    var serviceData: Map<String, ByteArray> = emptyMap(),
    var bleClass: String? = null,
    /** Packet time in ms (epoch), used by stateful decoders such as PhoneState. */
    var timestampMs: Long = 0L,
    // Decoded state (e.g. "STATUS: SCREEN ON / ACTIVE"); decoders set this
    // and also surface it via [intel], as upstream does.
    var state: String? = null,
) {
    fun mfgHex(companyId: Int): String? =
        manufacturerData[companyId]?.joinToString("") { "%02X".format(it) }

    companion object {
        fun from(ad: Advertisement): DecodeContext = DecodeContext(
            address = ad.address,
            name = ad.name,
            txPower = ad.txPower,
            rssi = ad.rssi,
            manufacturerData = ad.manufacturerData,
            serviceUuids = ad.serviceUuids,
            serviceData = ad.serviceData,
            timestampMs = ad.timestampMs,
        )
    }
}
