package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext

/** Epson devices (company 0x0040); printer prefixes ET-/XP-/WF-/EP-/EW-/EC-/L1/L3/L5/L8. Ported from upstream `decoders/passive.py`. */
class EpsonDeviceDecoder : Decoder {
    override fun decode(ctx: DecodeContext) {
        if (!ctx.manufacturerData.containsKey(0x0040)) return
        val name = (ctx.name ?: "").uppercase()
        val isPrinter = PREFIXES.any { name.startsWith(it) }
        if (isPrinter) {
            if (ctx.detectedType == null) ctx.detectedType = "Epson Printer"
            if (ctx.bleClass == null) ctx.bleClass = "Printer"
        } else {
            if (ctx.detectedType == null) ctx.detectedType = "Epson Device"
        }
        ctx.intel.add("EPSON (0x0040)")
    }
    companion object {
        private val PREFIXES = listOf("ET-", "XP-", "WF-", "EP-", "EW-", "EC-", "L1", "L3", "L5", "L8")
    }
}
