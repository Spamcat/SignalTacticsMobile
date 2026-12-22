package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Cars by advertised make name, ported from upstream `car_by_name`. */
class CarByNameDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val name = ctx.name ?: return
        for ((rx, make) in PATTERNS) {
            if (rx.containsMatchIn(name)) {
                ctx.detectedType = ctx.detectedType ?: "Car ($make)"
                ctx.bleClass = ctx.bleClass ?: "Vehicle"
                ctx.intel.add("CAR: ${make.uppercase()}")
                return
            }
        }
    }

    private companion object {
        val PATTERNS = listOf(
            Regex("^BYD BLE", RegexOption.IGNORE_CASE) to "BYD",
            Regex("^ZEEKR\\d", RegexOption.IGNORE_CASE) to "Zeekr",
            Regex("^NIO BLE KEY", RegexOption.IGNORE_CASE) to "NIO",
            Regex("^VOLVO\\d", RegexOption.IGNORE_CASE) to "Volvo",
            Regex("^EX(30|90)$", RegexOption.IGNORE_CASE) to "Volvo",
            Regex("^POLESTAR ?\\d", RegexOption.IGNORE_CASE) to "Polestar",
        )
    }
}
