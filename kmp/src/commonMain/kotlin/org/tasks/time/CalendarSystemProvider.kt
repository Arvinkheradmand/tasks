package org.tasks.time

import androidx.compose.runtime.mutableStateOf

/**
 * Process-wide calendar display preference. Backed by Compose state so open
 * date pickers and visible task rows react immediately when the setting changes.
 */
object CalendarSystemProvider {
    private val state = mutableStateOf(CalendarSystem.GREGORIAN)

    var current: CalendarSystem
        get() = state.value
        set(value) {
            state.value = value
        }
}
