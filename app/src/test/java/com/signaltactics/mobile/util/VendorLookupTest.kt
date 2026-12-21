package com.signaltactics.mobile.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VendorLookupTest {
    private val lookup = VendorLookup(
        VendorLookup.parse(
            listOf(
                "Registry,Assignment,Organization Name,Organization Address",
                "MA-L,F0EE7A,\"Apple, Inc.\",1 Infinite Loop Cupertino CA US 95014 ",
                "MA-L,001A11,Example Corp,1 Way",
                "MA-L,02FFFF,Local Admin,Nowhere",
                "bad row",
            ),
        ),
    )

    @Test fun `globally unique prefix resolves`() {
        assertEquals("Apple, Inc.", lookup.lookup("F0:EE:7A:11:22:33"))
        assertEquals("Example Corp", lookup.lookup("00:1a:11:aa:bb:cc"))
    }

    @Test fun `locally administered and multicast are refused`() {
        assertNull(lookup.lookup("02:FF:FF:11:22:33"))
        assertNull(lookup.lookup("03:00:00:11:22:33"))
        assertNull(lookup.lookup("01:00:5E:00:00:01"))
    }

    @Test fun `unknown prefix and malformed address resolve to null`() {
        assertNull(lookup.lookup("04:11:22:33:44:55"))
        assertNull(lookup.lookup("not-an-address"))
        assertNull(lookup.lookup("F0:EE"))
    }

    @Test fun `csv parsing handles quoted commas`() {
        assertEquals(
            listOf("MA-L", "F0EE7A", "Apple, Inc.", "1 Infinite Loop"),
            VendorLookup.parseCsvLine("MA-L,F0EE7A,\"Apple, Inc.\",1 Infinite Loop"),
        )
    }
}
