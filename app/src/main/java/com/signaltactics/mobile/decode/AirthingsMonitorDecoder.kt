package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Airthings monitors (company 0x0334); first 4 payload bytes are a little-endian serial. Ported from upstream `decoders/passive.py`. */
class AirthingsMonitorDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        val payload = ctx.manufacturerData[0x0334] ?: return
        var model: String? = null
        if (payload.size >= 4) {
            val serial = (0 until 4).fold(0L) { acc, i -> acc + ((payload[i].toInt() and 0xFF).toLong() shl (8 * i)) }
            val serialStr = serial.toString()
            model = MODELS.firstOrNull { serialStr.startsWith(it.first) }?.second
            if (model != null) ctx.intel.add("SERIAL: $serialStr")
        }
        val label = if (model != null) "Airthings $model Air Quality Sensor" else "Airthings Air Quality Sensor"
        if (ctx.detectedType == null) ctx.detectedType = label
        if (ctx.bleClass == null) ctx.bleClass = "Sensor"
        ctx.intel.add("AIRTHINGS")
    }
    companion object {
        private val MODELS = listOf("2900" to "Wave", "2920" to "Wave Mini", "2930" to "Wave Plus", "2950" to "Wave Radon", "321" to "Wave Enhance", "322" to "Wave Enhance")
    }
}
