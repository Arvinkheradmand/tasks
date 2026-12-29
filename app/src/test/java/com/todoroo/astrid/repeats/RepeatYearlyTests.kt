package com.todoroo.astrid.repeats

import com.natpryce.makeiteasy.MakeItEasy.with
import org.junit.Assert.assertEquals
import org.junit.Test
import org.tasks.makers.TaskMaker.COMPLETION_TIME
import org.tasks.time.CalendarConverter
import org.tasks.time.CalendarDate
import org.tasks.time.CalendarSystem
import org.tasks.time.CalendarSystemProvider

class RepeatYearlyTests : RepeatTests() {
    @Test
    fun yearlyRecurrenceClampsPersianLeapDayInTheTargetCalendar() {
        val previous = CalendarSystemProvider.current
        try {
            CalendarSystemProvider.current = CalendarSystem.PERSIAN
            val start = CalendarConverter.toGregorian(
                CalendarDate(1403, 12, 30),
                CalendarSystem.PERSIAN,
            )
            val expected = CalendarConverter.toGregorian(
                CalendarDate(1404, 12, 29),
                CalendarSystem.PERSIAN,
            )
            val task = newFromDue(
                "FREQ=YEARLY;INTERVAL=1",
                newDayTime(start.year, start.month, start.day, 8, 30),
            )

            assertEquals(
                newDayTime(expected.year, expected.month, expected.day, 8, 30),
                calculateNextDueDate(task),
            )
        } finally {
            CalendarSystemProvider.current = previous
        }
    }

    @Test
    fun yearlyByMonthAndLastDayUsePersianCalendar() {
        val previous = CalendarSystemProvider.current
        try {
            CalendarSystemProvider.current = CalendarSystem.PERSIAN
            val start = CalendarConverter.toGregorian(CalendarDate(1405, 1, 1), CalendarSystem.PERSIAN)
            val expected = CalendarConverter.toGregorian(CalendarDate(1405, 1, 31), CalendarSystem.PERSIAN)
            val task = newFromDue(
                "FREQ=YEARLY;BYMONTH=1;BYMONTHDAY=-1",
                newDayTime(start.year, start.month, start.day, 8, 30),
            )
            assertEquals(
                newDayTime(expected.year, expected.month, expected.day, 8, 30),
                calculateNextDueDate(task),
            )
        } finally {
            CalendarSystemProvider.current = previous
        }
    }

    @Test
    fun yearlyOrdinalWeekdayUsesThePersianYearBoundary() {
        val previous = CalendarSystemProvider.current
        try {
            CalendarSystemProvider.current = CalendarSystem.PERSIAN
            val start = CalendarConverter.toGregorian(CalendarDate(1405, 1, 1), CalendarSystem.PERSIAN)
            val expected = CalendarConverter.toGregorian(CalendarDate(1405, 1, 3), CalendarSystem.PERSIAN)
            val task = newFromDue(
                "FREQ=YEARLY;BYDAY=1MO",
                newDayTime(start.year, start.month, start.day, 8, 30),
            )
            assertEquals(
                newDayTime(expected.year, expected.month, expected.day, 8, 30),
                calculateNextDueDate(task),
            )
        } finally {
            CalendarSystemProvider.current = previous
        }
    }

    @Test
    fun yearlyOrdinalDayUsesPersianCalendarYearLength() {
        val previous = CalendarSystemProvider.current
        try {
            CalendarSystemProvider.current = CalendarSystem.PERSIAN
            val start = CalendarConverter.toGregorian(CalendarDate(1405, 1, 1), CalendarSystem.PERSIAN)
            val expected = CalendarConverter.toGregorian(CalendarDate(1405, 1, 2), CalendarSystem.PERSIAN)
            val task = newFromDue(
                "FREQ=YEARLY;BYYEARDAY=2",
                newDayTime(start.year, start.month, start.day, 8, 30),
            )
            assertEquals(
                newDayTime(expected.year, expected.month, expected.day, 8, 30),
                calculateNextDueDate(task),
            )
        } finally {
            CalendarSystemProvider.current = previous
        }
    }

    @Test
    fun testRepeatYearlyFromDueDate() {
        val task = newFromDue("FREQ=YEARLY;INTERVAL=2", newDayTime(2016, 8, 28, 1, 44))

        val next = calculateNextDueDate(task)

        assertEquals(newDayTime(2018, 8, 28, 1, 44), next)
    }

    @Test
    fun testRepeatYearlyFromDueDateNoInterval() {
        val task = newFromDue("FREQ=YEARLY", newDayTime(2016, 8, 28, 1, 44))

        val next = calculateNextDueDate(task)

        assertEquals(newDayTime(2017, 8, 28, 1, 44), next)
    }

    @Test
    fun testRepeatYearlyFromCompleteDateCompleteBefore() {
        val task = newFromDue(
                "FREQ=YEARLY;INTERVAL=1",
                newDayTime(2016, 8, 30, 0, 25),
                with(COMPLETION_TIME, newDayTime(2016, 8, 29, 0, 14)),
                afterComplete = true
        )

        val next = calculateNextDueDate(task)

        assertEquals(newDayTime(2017, 8, 29, 0, 25), next)
    }

    @Test
    fun testRepeatYearlyFromCompleteDateCompleteAfter() {
        val task = newFromDue(
                "FREQ=YEARLY;INTERVAL=1",
                newDayTime(2016, 8, 28, 0, 4),
                with(COMPLETION_TIME, newDayTime(2016, 8, 29, 0, 14)),
                afterComplete = true
        )

        val next = calculateNextDueDate(task)

        assertEquals(newDayTime(2017, 8, 29, 0, 4), next)
    }
}