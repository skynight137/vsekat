package com.vsekat.space.view.setting

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSectionsStateTest {

    private fun state() = SettingsSectionsState(
        mapOf("cat_general" to true, "cat_support" to false)
    )

    @Test
    fun `toggle expands and collapses repeatedly`() {
        val s = state()
        assertFalse(s.isExpanded("cat_support"))
        assertEquals(true, s.toggle("cat_support"))
        assertTrue(s.childVisible("cat_support", matchesSearch = false))
        assertEquals(false, s.toggle("cat_support"))
        assertFalse(s.childVisible("cat_support", matchesSearch = false))
        assertEquals(true, s.toggle("cat_support"))
    }

    @Test
    fun `search forces matches open and clear restores remembered state`() {
        val s = state()
        s.setSearching(true)
        assertTrue(s.childVisible("cat_support", matchesSearch = true))
        assertFalse(s.childVisible("cat_support", matchesSearch = false))
        assertTrue(s.headerVisible(hasSearchMatch = true))
        assertFalse(s.headerVisible(hasSearchMatch = false))
        // Taps during search must not disturb remembered state.
        assertNull(s.toggle("cat_support"))
        s.setSearching(false)
        assertFalse(s.isExpanded("cat_support"))
        assertTrue(s.isExpanded("cat_general"))
        assertEquals("▸", s.chevron("cat_support"))
        assertEquals("▾", s.chevron("cat_general"))
    }
}
