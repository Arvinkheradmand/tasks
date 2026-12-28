package org.tasks.time

import kotlin.concurrent.Volatile

/**
 * Process-wide display preference. The persisted value is loaded by the platform
 * application before task screens are created.
 */
object CalendarSystemProvider {
    @Volatile
    var current: CalendarSystem = CalendarSystem.GREGORIAN
}
