package com.signaltactics.mobile.data

data class Advertisement(
    val address: String, // "AA:BB:CC:DD:EE:FF" or "TEST-PHONE" in tests
    val name: String?,
    val rssi: Int,
    val txPower: Int?, // from AD type 0x0A, else null
    val manufacturerData: Map<Int, ByteArray>, // company id -> payload (id excluded)
    val serviceUuids: List<String>,
    val serviceData: Map<String, ByteArray>,
    val timestampMs: Long,
) {
    // Generated equals/hashCode use reference equality for ByteArray values,
    // breaking equality and hash-key use; use content equality instead.
    override fun equals(other: Any?) = this === other || (other is Advertisement &&
        address == other.address && name == other.name && rssi == other.rssi &&
        txPower == other.txPower && serviceUuids == other.serviceUuids &&
        timestampMs == other.timestampMs &&
        manufacturerData.size == other.manufacturerData.size &&
        serviceData.size == other.serviceData.size &&
        manufacturerData.entries.all { (k, v) -> other.manufacturerData[k]?.contentEquals(v) == true } &&
        serviceData.entries.all { (k, v) -> other.serviceData[k]?.contentEquals(v) == true })

    override fun hashCode() = listOf(address, name, rssi, txPower, timestampMs,
        serviceUuids, manufacturerData.entries.map { it.key to it.value.contentHashCode() },
        serviceData.entries.map { it.key to it.value.contentHashCode() }).hashCode()

    fun mfgHex(companyId: Int): String? =
        manufacturerData[companyId]?.joinToString("") { "%02X".format(it) }
}
