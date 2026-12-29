package org.tasks.time

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CalendarConverterTest {
    @Test
    fun convertsNowruz2024ToPersianNewYear() {
        assertEquals(
            CalendarDate(1403, 1, 1),
            CalendarConverter.fromGregorian(
                CalendarDate(2024, 3, 20),
                CalendarSystem.PERSIAN,
            ),
        )
        assertEquals(
            CalendarDate(2024, 3, 20),
            CalendarConverter.toGregorian(
                CalendarDate(1403, 1, 1),
                CalendarSystem.PERSIAN,
            ),
        )
    }

    @Test
    fun convertsKnownPersianDatesInBothDirections() {
        val dates = listOf(
            CalendarDate(1399, 1, 1) to CalendarDate(2020, 3, 20),
            CalendarDate(1402, 1, 1) to CalendarDate(2023, 3, 21),
            CalendarDate(1404, 1, 1) to CalendarDate(2025, 3, 21),
        )
        dates.forEach { (persian, gregorian) ->
            assertEquals(gregorian, CalendarConverter.toGregorian(persian, CalendarSystem.PERSIAN))
            assertEquals(persian, CalendarConverter.fromGregorian(gregorian, CalendarSystem.PERSIAN))
        }
    }

    @Test
    fun anchorsCurrentDateToSeventhOfDey1405() {
        val gregorian = CalendarDate(2026, 12, 28)
        val persian = CalendarDate(1405, 10, 7)
        assertEquals(persian, CalendarConverter.fromGregorian(gregorian, CalendarSystem.PERSIAN))
        assertEquals(gregorian, CalendarConverter.toGregorian(persian, CalendarSystem.PERSIAN))
    }

    @Test
    fun checksPersianYearBoundaryAndLeapDay() {
        assertEquals(
            CalendarDate(1404, 12, 29),
            CalendarConverter.fromGregorian(CalendarDate(2026, 3, 20), CalendarSystem.PERSIAN),
        )
        assertEquals(
            CalendarDate(1405, 1, 1),
            CalendarConverter.fromGregorian(CalendarDate(2026, 3, 21), CalendarSystem.PERSIAN),
        )
        assertEquals(
            CalendarDate(1403, 12, 30),
            CalendarConverter.fromGregorian(CalendarDate(2025, 3, 20), CalendarSystem.PERSIAN),
        )
        assertEquals(30, CalendarConverter.daysInMonth(1403, 12, CalendarSystem.PERSIAN))
        assertEquals(29, CalendarConverter.daysInMonth(1404, 12, CalendarSystem.PERSIAN))
    }

    @Test
    fun supportsSeveralCenturiesOfPersianDates() {
        var date = CalendarDate(1800, 1, 1)
        val end = CalendarDate(2300, 12, 31)
        while (date != end) {
            val persian = CalendarConverter.fromGregorian(date, CalendarSystem.PERSIAN)
            assertEquals(date, CalendarConverter.toGregorian(persian, CalendarSystem.PERSIAN))
            date = when {
                date.day < CalendarConverter.daysInMonth(date.year, date.month, CalendarSystem.GREGORIAN) ->
                    date.copy(day = date.day + 1)
                date.month < 12 -> CalendarDate(date.year, date.month + 1, 1)
                else -> CalendarDate(date.year + 1, 1, 1)
            }
        }
    }

    @Test
    fun enforcesDocumentedPersianAlgorithmRange() {
        val firstSupported = CalendarDate(CalendarConverter.MIN_PERSIAN_YEAR, 1, 1)
        val lastSupported = CalendarDate(CalendarConverter.MAX_PERSIAN_YEAR, 1, 1)
        assertEquals(
            firstSupported,
            CalendarConverter.fromGregorian(
                CalendarConverter.toGregorian(firstSupported, CalendarSystem.PERSIAN),
                CalendarSystem.PERSIAN,
            ),
        )
        assertEquals(
            lastSupported,
            CalendarConverter.fromGregorian(
                CalendarConverter.toGregorian(lastSupported, CalendarSystem.PERSIAN),
                CalendarSystem.PERSIAN,
            ),
        )
        assertFailsWith<IllegalArgumentException> {
            CalendarConverter.toGregorian(CalendarDate(-61, 1, 1), CalendarSystem.PERSIAN)
        }
        assertFailsWith<IllegalArgumentException> {
            CalendarConverter.toGregorian(CalendarDate(3178, 1, 1), CalendarSystem.PERSIAN)
        }
    }

    @Test
    fun roundTripsEverySupportedPersianYearBoundary() {
        for (year in CalendarConverter.MIN_PERSIAN_YEAR..CalendarConverter.MAX_PERSIAN_YEAR) {
            val first = CalendarDate(year, 1, 1)
            val last = CalendarDate(
                year,
                12,
                CalendarConverter.daysInMonth(year, 12, CalendarSystem.PERSIAN),
            )
            assertEquals(
                first,
                CalendarConverter.fromGregorian(
                    CalendarConverter.toGregorian(first, CalendarSystem.PERSIAN),
                    CalendarSystem.PERSIAN,
                ),
            )
            assertEquals(
                last,
                CalendarConverter.fromGregorian(
                    CalendarConverter.toGregorian(last, CalendarSystem.PERSIAN),
                    CalendarSystem.PERSIAN,
                ),
            )
        }
    }

    @Test
    fun roundTripsEverySupportedTabularHijriYearBoundary() {
        for (year in CalendarConverter.MIN_ISLAMIC_CIVIL_YEAR..CalendarConverter.MAX_ISLAMIC_CIVIL_YEAR) {
            val first = CalendarDate(year, 1, 1)
            val last = CalendarDate(
                year,
                12,
                CalendarConverter.daysInMonth(year, 12, CalendarSystem.ISLAMIC_CIVIL),
            )
            assertEquals(
                first,
                CalendarConverter.fromGregorian(
                    CalendarConverter.toGregorian(first, CalendarSystem.ISLAMIC_CIVIL),
                    CalendarSystem.ISLAMIC_CIVIL,
                ),
            )
            assertEquals(
                last,
                CalendarConverter.fromGregorian(
                    CalendarConverter.toGregorian(last, CalendarSystem.ISLAMIC_CIVIL),
                    CalendarSystem.ISLAMIC_CIVIL,
                ),
            )
        }
    }

    @Test
    fun roundTripsEveryDayAcrossMultiplePersianCycles() {
        var date = CalendarDate(2000, 1, 1)
        val end = CalendarDate(2050, 12, 31)
        while (date != end) {
            val persian = CalendarConverter.fromGregorian(date, CalendarSystem.PERSIAN)
            assertEquals(date, CalendarConverter.toGregorian(persian, CalendarSystem.PERSIAN))
            date = when {
                date.day < CalendarConverter.daysInMonth(date.year, date.month, CalendarSystem.GREGORIAN) ->
                    date.copy(day = date.day + 1)
                date.month < 12 -> CalendarDate(date.year, date.month + 1, 1)
                else -> CalendarDate(date.year + 1, 1, 1)
            }
        }
    }

    @Test
    fun tabularHijriEpochMatchesTheCivilEpoch() {
        val epoch = CalendarDate(1, 1, 1)
        val gregorian = CalendarDate(622, 7, 19)
        assertEquals(gregorian, CalendarConverter.toGregorian(epoch, CalendarSystem.ISLAMIC_CIVIL))
        assertEquals(epoch, CalendarConverter.fromGregorian(gregorian, CalendarSystem.ISLAMIC_CIVIL))
    }

    @Test
    fun anchorsCurrentDateInTabularHijriCalendar() {
        assertEquals(
            CalendarDate(1448, 7, 18),
            CalendarConverter.fromGregorian(
                CalendarDate(2026, 12, 28),
                CalendarSystem.ISLAMIC_CIVIL,
            ),
        )
    }

    @Test
    fun supportsHijriRangeWithoutProducingOutOfRangeGregorianDates() {
        val first = CalendarDate(
            CalendarConverter.MIN_ISLAMIC_CIVIL_YEAR,
            1,
            1,
        )
        val last = CalendarDate(
            CalendarConverter.MAX_ISLAMIC_CIVIL_YEAR,
            12,
            CalendarConverter.daysInMonth(
                CalendarConverter.MAX_ISLAMIC_CIVIL_YEAR,
                12,
                CalendarSystem.ISLAMIC_CIVIL,
            ),
        )
        assertEquals(
            first,
            CalendarConverter.fromGregorian(
                CalendarConverter.toGregorian(first, CalendarSystem.ISLAMIC_CIVIL),
                CalendarSystem.ISLAMIC_CIVIL,
            ),
        )
        assertEquals(
            last,
            CalendarConverter.fromGregorian(
                CalendarConverter.toGregorian(last, CalendarSystem.ISLAMIC_CIVIL),
                CalendarSystem.ISLAMIC_CIVIL,
            ),
        )
        assertFailsWith<IllegalArgumentException> {
            CalendarConverter.toGregorian(
                CalendarDate(CalendarConverter.MAX_ISLAMIC_CIVIL_YEAR + 1, 1, 1),
                CalendarSystem.ISLAMIC_CIVIL,
            )
        }
    }

    @Test
    fun roundTripsEveryDayAcrossMultipleHijriCycles() {
        var date = CalendarDate(2000, 1, 1)
        val end = CalendarDate(2050, 12, 31)
        while (date != end) {
            val hijri = CalendarConverter.fromGregorian(date, CalendarSystem.ISLAMIC_CIVIL)
            assertEquals(date, CalendarConverter.toGregorian(hijri, CalendarSystem.ISLAMIC_CIVIL))
            date = when {
                date.day < CalendarConverter.daysInMonth(date.year, date.month, CalendarSystem.GREGORIAN) ->
                    date.copy(day = date.day + 1)
                date.month < 12 -> CalendarDate(date.year, date.month + 1, 1)
                else -> CalendarDate(date.year + 1, 1, 1)
            }
        }
    }

    @Test
    fun convertsTabularHijriRamadan1445() {
        val gregorian = CalendarDate(2024, 3, 11)
        val hijri = CalendarDate(1445, 9, 1)
        assertEquals(hijri, CalendarConverter.fromGregorian(gregorian, CalendarSystem.ISLAMIC_CIVIL))
        assertEquals(gregorian, CalendarConverter.toGregorian(hijri, CalendarSystem.ISLAMIC_CIVIL))
    }

    @Test
    fun validatesCalendarSpecificMonthLengths() {
        assertEquals(30, CalendarConverter.daysInMonth(1403, 12, CalendarSystem.PERSIAN))
        assertEquals(29, CalendarConverter.daysInMonth(1404, 12, CalendarSystem.PERSIAN))
        assertEquals(30, CalendarConverter.daysInMonth(1445, 12, CalendarSystem.ISLAMIC_CIVIL))
        assertFailsWith<IllegalArgumentException> {
            CalendarConverter.toGregorian(
                CalendarDate(1404, 12, 30),
                CalendarSystem.PERSIAN,
            )
        }
    }

    @Test
    fun monthAndYearArithmeticUsesSelectedCalendarAndClampsInvalidDays() {
        assertEquals(
            CalendarDate(1403, 7, 30),
            CalendarConverter.plusMonths(
                CalendarDate(1403, 6, 31),
                1,
                CalendarSystem.PERSIAN,
            ),
        )
        assertEquals(
            CalendarDate(1404, 12, 29),
            CalendarConverter.plusYears(
                CalendarDate(1403, 12, 30),
                1,
                CalendarSystem.PERSIAN,
            ),
        )
        assertEquals(
            CalendarDate(1446, 12, 29),
            CalendarConverter.plusYears(
                CalendarDate(1445, 12, 30),
                1,
                CalendarSystem.ISLAMIC_CIVIL,
            ),
        )
    }

    @Test
    fun gregorianConversionIsIdentity() {
        val date = CalendarDate(2026, 12, 28)
        assertEquals(date, CalendarConverter.fromGregorian(date, CalendarSystem.GREGORIAN))
        assertEquals(date, CalendarConverter.toGregorian(date, CalendarSystem.GREGORIAN))
    }
}
