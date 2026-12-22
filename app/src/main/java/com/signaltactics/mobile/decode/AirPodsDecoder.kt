package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/**
 * Apple AirPods status, ported from sensor-ble `devices/airpods.js`
 * (`decodePodsStatus`, manufacturer "4c00", guard `status.slice(4, 10)
 * == "071901"` — hex indices into the hex string including the company
 * id). The payload here excludes the id, so every hex index is shifted
 * by -4: guard is hex slice(0, 6) == "071901", flip from hex[6],
 * in-ear from hex[7], left/right from hex[8]/hex[9], charge from
 * hex[10], case from hex[11], model id slice(6, 10). The 0x07
 * proximity-pairing battery format (body[0] == 0x01, battery nibbles
 * in body[4]) is taken from AppleContinuity.describe().
 *
 * Type 0x06 (HomeKit) has no verifiable battery/status rule in the
 * sensor-ble source, so it is intentionally left untouched.
 */
class AirPodsDecoder : Decoder {

    override fun decode(ctx: DecodeContext) {
        val payload = ctx.manufacturerData[AppleContinuity.COMPANY_ID] ?: return
        val hex = payload.joinToString("") { "%02X".format(it.toInt() and 0xFF) }
        if (hex.startsWith("071901") && hex.length >= 12) {
            decodeStatus(ctx, hex)
            return
        }
        // Proximity-pairing format: type 0x07, body[0] == 0x01.
        val tlvs = AppleContinuity.tlvs(payload)
        val pp = tlvs.firstOrNull { it.type == 0x07 && it.body.size >= 5 && it.body[0] == 0x01.toByte() }
        if (pp != null) {
            val model = ((pp.body[1].toInt() and 0xFF) shl 8) or (pp.body[2].toInt() and 0xFF)
            ctx.detectedType = ctx.detectedType ?: "Apple AirPods / Beats"
            ctx.intel.add("MODEL: " + (PP_MODELS[model] ?: "PP MODEL ID: 0x${"%04X".format(model)}"))
            val right = (pp.body[4].toInt() and 0xFF) shr 4
            val left = pp.body[4].toInt() and 0x0F
            if (left <= 10 && right <= 10) {
                ctx.intel.add("BATTERY: L ${left * 10}% R ${right * 10}%")
                emit(ctx, "STATUS: AIRPODS BATTERY L ${left * 10}% / R ${right * 10}%")
            }
        }
    }

    private fun decodeStatus(ctx: DecodeContext, hex: String) {
        fun hexInt(index: Int) = hex[index].digitToIntOrNull(16) ?: -1
        val flip = (hexInt(6) and 0x02) == 0
        val leftStatus = hexInt(8)
        val rightStatus = hexInt(9)
        val caseStatus = hexInt(11)
        val singleStatus = hexInt(9)
        val chargeStatus = hexInt(10)
        val chargeLeft = (chargeStatus and (if (flip) 0b10 else 0b01)) != 0
        val chargeRight = (chargeStatus and (if (flip) 0b01 else 0b10)) != 0
        val chargeCase = (chargeStatus and 0b100) != 0
        val chargeSingle = (chargeStatus and 0b01) != 0
        val inEarStatus = hexInt(7)
        val inEarLeft = (inEarStatus and (if (flip) 0b1000 else 0b10)) != 0
        val inEarRight = (inEarStatus and (if (flip) 0b10 else 0b1000)) != 0
        val model = MODELS[hex.substring(6, 10)] ?: "Unknown"
        ctx.detectedType = ctx.detectedType ?: "Apple AirPods / Beats"
        ctx.intel.add("MODEL: $model")
        ctx.intel.add("LEFT_STATUS: $leftStatus")
        ctx.intel.add("RIGHT_STATUS: $rightStatus")
        ctx.intel.add("CASE_STATUS: $caseStatus")
        ctx.intel.add("SINGLE_STATUS: $singleStatus")
        ctx.intel.add("CHARGE_LEFT: $chargeLeft")
        ctx.intel.add("CHARGE_RIGHT: $chargeRight")
        ctx.intel.add("CHARGE_CASE: $chargeCase")
        ctx.intel.add("CHARGE_SINGLE: $chargeSingle")
        ctx.intel.add("IN_EAR_LEFT: $inEarLeft")
        ctx.intel.add("IN_EAR_RIGHT: $inEarRight")
        emit(ctx, "STATUS: AIRPODS (MODEL: $model)")
    }

    private fun emit(ctx: DecodeContext, state: String) {
        ctx.state = state
        ctx.intel.add(state)
    }

    private companion object {
        // sensor-ble airpods.js model switch, verbatim labels.
        val MODELS = mapOf(
            "0220" to "AirPods1", "0F20" to "AirPods2", "1320" to "AirPods3",
            "0E20" to "AirPodsPro1", "1420" to "AirPodsPro2 Lightning",
            "2420" to "AirPodsPro2 USB-C", "0A20" to "AirPodsMax Lightning",
            "0320" to "Powerbeats3", "0520" to "BeatsX", "0620" to "Beats Solo3",
        )
        // AppleContinuity PP_MODELS (0x0E20 -> AirPods Pro).
        val PP_MODELS = mapOf(0x0E20 to "AirPods Pro")
    }
}
