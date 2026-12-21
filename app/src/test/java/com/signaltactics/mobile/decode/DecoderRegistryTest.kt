package com.signaltactics.mobile.decode

import com.signaltactics.mobile.data.DecodeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DecoderRegistryTest {
    private fun ctx() = DecodeContext(address = "AA:BB:CC:DD:EE:FF", rssi = -70)

    @Test fun `empty registry leaves ctx untouched`() {
        val c = ctx()
        DecoderRegistry().runAll(c)
        assertNull(c.detectedType)
        assertNull(c.state)
        assertEquals(emptyList<String>(), c.intel)
    }

    @Test fun `two decoders both run in registration order`() {
        val c = ctx()
        DecoderRegistry(
            listOf(
                Decoder { it.intel.add("first") },
                Decoder { it.intel.add("second") },
            )
        ).runAll(c)
        assertEquals(listOf("first", "second"), c.intel)
    }

    @Test fun `throwing decoder does not stop next`() {
        val c = ctx()
        DecoderRegistry(
            listOf(
                Decoder { throw RuntimeException("broken decoder") },
                Decoder { it.detectedType = "Second" },
            )
        ).runAll(c)
        assertEquals("Second", c.detectedType)
    }

    @Test fun `registered decoders run via register`() {
        val c = ctx()
        val registry = DecoderRegistry()
        registry.register(Decoder { it.intel.add("registered") })
        registry.runAll(c)
        assertEquals(listOf("registered"), c.intel)
    }
}
