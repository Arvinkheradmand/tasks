package org.tasks.time

import org.tasks.kmp.org.tasks.time.DateStyle
import kotlin.test.Test
import kotlin.test.assertEquals

class CalendarDateFormatterTest {
    @Test
    fun numericFallbackPlacesYearLastForYearElision() {
        val timestamp = DateTime(2026, 12, 28).millis

        val dateTime = DateTime(timestamp)
        val converted = CalendarConverter.fromGregorian(
            CalendarDate(dateTime.year, dateTime.monthOfYear, dateTime.dayOfMonth),
            CalendarSystem.PERSIAN,
        )
        val expected = "${converted.day.toString().padStart(2, '0')}/" +
            "${converted.month.toString().padStart(2, '0')}/${converted.year}"
        assertEquals(
            expected,
            CalendarDateFormatter.format(
                timestamp = timestamp,
                style = DateStyle.MEDIUM,
                system = CalendarSystem.PERSIAN,
                localeTag = "fr-FR",
                weekday = { _, _ -> "" },
            ),
        )
    }

    @Test
    fun localizedMonthNameFormattingKeepsCalendarYearLast() {
        val timestamp = DateTime(2026, 12, 28).millis

        assertEquals(
            "۰۷ دی ۱۴۰۵",
            CalendarDateFormatter.format(
                timestamp = timestamp,
                style = DateStyle.MEDIUM,
                system = CalendarSystem.PERSIAN,
                localeTag = "fa-IR",
                weekday = { _, _ -> "" },
            ),
        )
    }
    @Test
    fun stripsCurrentYearUsingLocalizedDigits() {
        assertEquals(
            "۰۷ دی",
            "۰۷ دی ۱۴۰۵".replace(CalendarDateFormatter.yearRegex(1405, "fa"), ""),
        )
        assertEquals(
            "٠٧ رجب",
            "٠٧ رجب ١٤٤٨".replace(CalendarDateFormatter.yearRegex(1448, "ar"), ""),
        )
        assertEquals(
            "07/10",
            "07/10/1405".replace(CalendarDateFormatter.yearRegex(1405, "fr"), ""),
        )
    }

}
