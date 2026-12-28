package com.vsekat.space.util

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemePreferenceTest {
    @Test
    fun legacyDarkOnMigratesToDark() {
        assertEquals(ThemePreference.DARK, ThemePreference.migrate(null, true))
    }

    @Test
    fun legacyDarkOffOrAbsentMigratesToFollowSystem() {
        assertEquals(ThemePreference.SYSTEM, ThemePreference.migrate(null, false))
    }

    @Test
    fun storedValueWinsOverLegacy() {
        assertEquals(ThemePreference.LIGHT, ThemePreference.migrate("light", true))
        assertEquals(ThemePreference.SYSTEM, ThemePreference.migrate("system", true))
        assertEquals(ThemePreference.DARK, ThemePreference.migrate("dark", false))
    }

    @Test
    fun invalidStoredValueFallsBackToMigration() {
        assertEquals(ThemePreference.DARK, ThemePreference.migrate("bogus", true))
        assertEquals(ThemePreference.SYSTEM, ThemePreference.migrate("bogus", false))
    }
}
