package com.signaltactics.mobile.ui

import com.signaltactics.mobile.data.DeviceUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchFilterTest {
    private fun device(
        name: String? = "Samsung TV",
        type: String? = "Samsung SmartTV",
        state: String? = "STATUS: SCREEN ON / ACTIVE",
        stateKind: String? = "ON",
        vendor: String? = "Samsung Electronics",
        manufacturerHex: Map<Int, String> = mapOf(0x0075 to "4204002000"),
    ) = DeviceUi(
        address = "00:00:00:00:00:00", name = name, type = type,
        state = state, stateKind = stateKind, vendor = vendor,
        manufacturerHex = manufacturerHex,
    )

    private val onTv = device()
    private val standby = device(
        name = "LG TV", type = "LG Smart TV",
        state = "POWER: STANDBY (Ready)", stateKind = "STANDBY",
        vendor = "LG Electronics", manufacturerHex = mapOf(0x00C4 to "1F34151317FD80"),
    )
    private val offWatch = device(
        name = null, type = "Apple Watch",
        state = "STATUS: OFF WRIST / LOCKED", stateKind = "OFF",
        vendor = "Apple, Inc.", manufacturerHex = mapOf(0x004C to "1005A080"),
    )
    private val stateless = device(
        name = "Mystery", type = "Unknown BLE Device", state = null, stateKind = null,
        vendor = null, manufacturerHex = emptyMap(),
    )

    @Test fun `empty query matches everything`() {
        assertTrue(SearchFilter.filter(listOf(onTv, stateless), "").size == 2)
        assertTrue(SearchFilter.filter(listOf(onTv, stateless), "  ").size == 2)
    }

    @Test fun `is tokens map to stateKind`() {
        assertTrue(SearchFilter.matches(onTv, "is:on"))
        assertFalse(SearchFilter.matches(standby, "is:on"))
        assertTrue(SearchFilter.matches(standby, "is:standby"))
        assertTrue(SearchFilter.matches(offWatch, "is:off"))
        assertFalse(SearchFilter.matches(stateless, "is:off"))
    }

    @Test fun `is stateful means a non-null state`() {
        assertTrue(SearchFilter.matches(onTv, "is:stateful"))
        assertFalse(SearchFilter.matches(stateless, "is:stateful"))
    }

    @Test fun `is unknown value matches nothing`() {
        assertFalse(SearchFilter.matches(onTv, "is:banana"))
        assertFalse(SearchFilter.matches(onTv, "is:"))
        assertFalse(SearchFilter.matches(onTv, "is"))
    }

    @Test fun `type name vendor are case-insensitive substrings`() {
        assertTrue(SearchFilter.matches(onTv, "type:samsung"))
        assertTrue(SearchFilter.matches(onTv, "type:SMART"))
        assertTrue(SearchFilter.matches(onTv, "name:tv"))
        assertTrue(SearchFilter.matches(onTv, "vendor:ELECTRONICS"))
        assertFalse(SearchFilter.matches(stateless, "type:tv"))
        assertFalse(SearchFilter.matches(stateless, "vendor:apple"))
        assertFalse(SearchFilter.matches(offWatch, "name:tv"))
    }

    @Test fun `mfg matches any payload hex case-insensitively`() {
        assertTrue(SearchFilter.matches(onTv, "mfg:4204"))
        assertTrue(SearchFilter.matches(onTv, "mfg:002000"))
        assertTrue(SearchFilter.matches(standby, "mfg:151317"))
        assertFalse(SearchFilter.matches(onTv, "mfg:151317"))
        assertFalse(SearchFilter.matches(stateless, "mfg:4204"))
        assertFalse(SearchFilter.matches(onTv, "mfg:"))
    }

    @Test fun `unknown tokens match nothing`() {
        assertFalse(SearchFilter.matches(onTv, "hello"))
        assertFalse(SearchFilter.matches(onTv, "foo:bar"))
        assertFalse(SearchFilter.matches(onTv, "type:samsung hello"))
    }

    @Test fun `multiple tokens are ANDed`() {
        assertTrue(SearchFilter.matches(onTv, "is:on type:samsung"))
        assertFalse(SearchFilter.matches(onTv, "is:on type:lg"))
        assertFalse(SearchFilter.matches(standby, "is:on type:lg"))
        assertTrue(SearchFilter.matches(standby, "is:standby type:lg vendor:lg"))
    }

    @Test fun `filter preserves input order`() {
        val result = SearchFilter.filter(listOf(standby, onTv, offWatch), "is:standby")
        assertEquals(listOf(standby), result)
        assertEquals(
            listOf(onTv, standby, offWatch),
            SearchFilter.filter(listOf(onTv, standby, offWatch), "is:stateful"),
        )
    }
}
