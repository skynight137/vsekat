package com.vsekat.space.util

import android.content.Context
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.PreferenceManager

/**
 * Host UI theme: Follow system (default), Light, or Dark.
 *
 * Migration from the legacy `dark_mode` boolean switch:
 * `dark_mode=true` becomes Dark; `false`/absent becomes Follow system
 * (never forced Light, so existing users keep following their phone).
 */
object ThemePreference {
    const val KEY = "theme_mode"
    const val SYSTEM = "system"
    const val LIGHT = "light"
    const val DARK = "dark"

    private const val LEGACY_KEY = "dark_mode"

    fun resolve(context: Context): String =
        resolve(PreferenceManager.getDefaultSharedPreferences(context))

    fun resolve(sp: SharedPreferences): String {
        val stored = sp.getString(KEY, null)
        if (stored == SYSTEM || stored == LIGHT || stored == DARK) {
            return stored
        }
        val migrated = migrate(stored, sp.getBoolean(LEGACY_KEY, false))
        sp.edit().putString(KEY, migrated).remove(LEGACY_KEY).apply()
        return migrated
    }

    /** Pure migration rule, unit-tested. */
    fun migrate(stored: String?, legacyDarkMode: Boolean): String = when {
        stored == SYSTEM || stored == LIGHT || stored == DARK -> stored
        legacyDarkMode -> DARK
        else -> SYSTEM
    }

    fun apply(mode: String) {
        AppCompatDelegate.setDefaultNightMode(
            when (mode) {
                LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                DARK -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }

    fun applyFrom(context: Context) {
        apply(resolve(context))
    }
}
