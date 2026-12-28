package com.vsekat.space.view.setting

/**
 * Pure expand/collapse + search state for Settings sections.
 *
 * Kept free of Android types so the toggle/search-restore behaviour that
 * broke live (header tap dead after an initial expand-collapse flicker)
 * is unit-testable. The fragment owns the Preference objects and applies
 * what this state decides.
 */
class SettingsSectionsState(defaultExpanded: Map<String, Boolean>) {

    private val expanded = defaultExpanded.toMutableMap()

    var searching: Boolean = false
        private set

    fun isExpanded(sectionKey: String): Boolean = expanded[sectionKey] ?: false

    /**
     * Toggle a section. Returns the new expanded value, or null while
     * searching (search forces matching sections open; taps are ignored
     * so clearing the search restores the remembered state untouched).
     */
    fun toggle(sectionKey: String): Boolean? {
        if (searching) return null
        val now = !isExpanded(sectionKey)
        expanded[sectionKey] = now
        return now
    }

    fun setSearching(value: Boolean) {
        searching = value
    }

    /** Child row visibility: search match while searching, else expanded. */
    fun childVisible(sectionKey: String, matchesSearch: Boolean): Boolean =
        if (searching) matchesSearch else isExpanded(sectionKey)

    /** Section header visibility: hidden while searching with no matches. */
    fun headerVisible(hasSearchMatch: Boolean): Boolean =
        !searching || hasSearchMatch

    /** Chevron shown on the header. */
    fun chevron(sectionKey: String): String =
        if (searching || isExpanded(sectionKey)) "▾" else "▸"
}
