/*
 * Copyright (c) 2012 Todoroo Inc
 *
 * See the file "LICENSE" for the full license governing this code.
 */
package com.todoroo.astrid.repeats

import co.touchlab.kermit.Logger
import com.todoroo.astrid.alarms.AlarmService
import jakarta.inject.Inject
import org.tasks.calendars.CalendarHelper
import org.tasks.data.TaskSaver
import org.tasks.data.createDueDate
import org.tasks.data.entity.Alarm
import org.tasks.data.entity.Alarm.Companion.TYPE_SNOOZE
import org.tasks.data.entity.Task
import org.tasks.data.entity.Task.RepeatFrom
import org.tasks.data.setDueDateAdjustingHideUntil
import org.tasks.data.setRecurrence
import org.tasks.date.DateTimeUtils.newDateTime
import org.tasks.repeats.ByDay
import org.tasks.repeats.Frequency
import org.tasks.repeats.Recur
import org.tasks.repeats.Until
import org.tasks.repeats.nextOccurrence
import org.tasks.repeats.toDateTime
import org.tasks.time.CalendarConverter
import org.tasks.time.CalendarDate
import org.tasks.time.CalendarSystem
import org.tasks.time.CalendarSystemProvider
import org.tasks.time.DateTime
import org.tasks.time.ONE_HOUR
import org.tasks.time.ONE_MINUTE
import org.tasks.time.ONE_SECOND
import org.tasks.time.ONE_WEEK
import org.tasks.time.shiftFollowingDueDate

private const val TAG = "RepeatTaskHelper"

private val SUBDAY_FREQUENCIES =
    setOf(Frequency.SECONDLY, Frequency.MINUTELY, Frequency.HOURLY)

class RepeatTaskHelper @Inject constructor(
    private val calendarHelper: CalendarHelper,
    private val alarmService: AlarmService,
    private val taskSaver: TaskSaver,
) {
    suspend fun handleRepeat(task: Task): Boolean {
        val recurrence = task.recurrence
        if (recurrence.isNullOrBlank()) {
            return false
        }
        val repeatAfterCompletion = task.repeatFrom == RepeatFrom.COMPLETION_DATE
        val newDueDate: Long
        val rrule: Recur
        val count: Int?
        try {
            rrule = initRRule(recurrence)
            count = rrule.count
            if (count == 1) {
                return true
            }
            newDueDate = computeNextDueDate(task, recurrence, repeatAfterCompletion)
            if (newDueDate == -1L) {
                return true
            }
        } catch (e: IllegalArgumentException) {
            Logger.e(e, tag = TAG) { "" }
            return false
        }
        val original = task.copy()
        if (count != null && count > 1) {
            task.setRecurrence(rrule.copy(count = count - 1))
        }
        task.reminderLast = 0L
        task.reminderDismissed = 0L
        task.completionDate = 0L
        task.status = Task.Status.NEEDS_ACTION
        val oldDueDate = task.dueDate
        task.setDueDateAdjustingHideUntil(
            newDueDate,
            shiftWithinDay = rrule.frequency in SUBDAY_FREQUENCIES,
        )
        calendarHelper.rescheduleRepeatingTask(task)
        taskSaver.save(task, original)
        val previousDueDate = oldDueDate.takeIf { it > 0 } ?: computePreviousDueDate(task)
        rescheduleAlarms(task.id, previousDueDate, newDueDate)
        return true
    }

    suspend fun undoRepeat(task: Task, oldDueDate: Long, oldStatus: Int = Task.Status.NEEDS_ACTION) {
        val original = task.copy()
        if (task.completionDate > 0) {
            task.completionDate = 0
            taskSaver.save(task, original)
            return
        }
        task.status = oldStatus
        val recurrence = task.recurrence?.takeIf { it.isNotBlank() }
        if (recurrence == null) {
            taskSaver.save(task, original)
            return
        }
        try {
            val recur = Recur.parse(recurrence)
            val count = recur.count
            task.setRecurrence(if (count != null && count > 0) recur.copy(count = count + 1) else recur)
            val newDueDate = task.dueDate
            task.setDueDateAdjustingHideUntil(
                if (oldDueDate > 0) {
                    oldDueDate
                } else {
                    newDueDate - (computeNextDueDate(task, task.recurrence!!, false) - newDueDate)
                },
                shiftWithinDay = recur.frequency in SUBDAY_FREQUENCIES,
            )
            rescheduleAlarms(task.id, newDueDate, task.dueDate)
        } catch (e: IllegalArgumentException) {
            Logger.e(e, tag = TAG) { "" }
        }
        taskSaver.save(task, original)
    }

    private suspend fun rescheduleAlarms(taskId: Long, oldDueDate: Long, newDueDate: Long) {
        if (oldDueDate <= 0 || newDueDate <= 0) {
            return
        }
        alarmService.getAlarms(taskId)
            .filter { it.type != TYPE_SNOOZE }
            .map {
                if (it.type == Alarm.TYPE_DATE_TIME) {
                    it.copy(time = it.time.shiftFollowingDueDate(oldDueDate, newDueDate))
                } else {
                    it
                }
            }
            .let { alarmService.synchronizeAlarms(taskId, it.toMutableSet()) }
    }

    companion object {
        fun computePreviousDueDate(task: Task): Long =
            task.dueDate - (computeNextDueDate(task, task.recurrence!!, task.repeatFrom == RepeatFrom.COMPLETION_DATE) - task.dueDate)

        /** Compute next due date  */
        @Throws(IllegalArgumentException::class)
        fun computeNextDueDate(task: Task, recurrence: String, repeatAfterCompletion: Boolean): Long {
            var rrule = initRRule(recurrence)
            val until = rrule.until
            if (until is Until.Date && task.hasDueTime()) {
                // Tasks lets you create tasks with due date-times, but recurrence until with due dates
                // This violates the spec and should be fixed in the picker
                rrule = rrule.copy(until = Until.DateTime(until.toDateTime().endOfDay().millis, utc = false))
            }

            val original = setUpStartDate(task, repeatAfterCompletion, rrule.frequency)
            return when {
                rrule.frequency in SUBDAY_FREQUENCIES ->
                    handleSubdayRepeat(original, rrule)
                rrule.frequency == Frequency.WEEKLY && rrule.byDay.isNotEmpty() && repeatAfterCompletion ->
                    handleWeeklyRepeatAfterComplete(rrule, original, task.hasDueTime())
                rrule.frequency == Frequency.MONTHLY &&
                    CalendarSystemProvider.current != CalendarSystem.GREGORIAN ->
                    handleCalendarMonthlyRepeat(original, task.hasDueTime(), rrule)
                rrule.frequency == Frequency.MONTHLY ->
                    handleMonthlyRepeat(original, task.hasDueTime(), rrule)
                rrule.frequency == Frequency.YEARLY &&
                    CalendarSystemProvider.current != CalendarSystem.GREGORIAN ->
                    handleCalendarYearlyRepeat(original, task.hasDueTime(), rrule)
                else ->
                    invokeRecurrence(rrule, original, task.hasDueTime())
            }
        }

        @Deprecated("probably don't need this?")
        private fun handleWeeklyRepeatAfterComplete(
                recur: Recur, original: DateTime, hasDueTime: Boolean): Long {
            val byDay = recur.byDay.sortedBy { it.day.calendarDay }
            var newDate = original.millis
            newDate += ONE_WEEK * ((recur.interval ?: 1).coerceAtLeast(1) - 1)
            var date = DateTime(newDate)
            val next = findNextWeekday(byDay, date)
            do {
                date = date.plusDays(1)
            } while (date.dayOfWeek != next.day.calendarDay)
            val time = date.millis
            return if (hasDueTime) {
                createDueDate(Task.URGENCY_SPECIFIC_DAY_TIME, time)
            } else {
                createDueDate(Task.URGENCY_SPECIFIC_DAY, time)
            }
        }

        /**
         * RFC 5545 DATE limits include the entire local calendar day. DATE-TIME
         * limits are exact instants and must not be widened to the end of that day.
         */
        private fun recurrenceUntilMillis(until: Until?): Long? = when (until) {
            is Until.Date -> until.toDateTime().endOfDay().millis
            is Until.DateTime -> until.toDateTime().millis
            null -> null
            else -> null
        }

        private fun handleCalendarMonthlyRepeat(
            original: DateTime,
            hasDueTime: Boolean,
            recur: Recur,
        ): Long = nextCalendarOccurrence(original, hasDueTime, recur, yearly = false)

        private fun handleCalendarYearlyRepeat(
            original: DateTime,
            hasDueTime: Boolean,
            recur: Recur,
        ): Long = nextCalendarOccurrence(original, hasDueTime, recur, yearly = true)

        /**
         * Evaluate the month/year period in the selected civil calendar rather than
         * letting the Gregorian RRULE engine reinterpret BYMONTH/BYMONTHDAY.
         * Unsupported RFC expansion parts continue through the established engine.
         */
        private fun nextCalendarOccurrence(
            original: DateTime,
            hasDueTime: Boolean,
            recur: Recur,
            yearly: Boolean,
        ): Long {
            if ((!yearly && recur.byYearDay.isNotEmpty()) || recur.byWeekNo.isNotEmpty() ||
                recur.byHour.isNotEmpty() ||
                recur.byMinute.isNotEmpty() || recur.bySecond.isNotEmpty()
            ) {
                return invokeRecurrence(recur, original, hasDueTime)
            }
            val system = CalendarSystemProvider.current
            val source = CalendarConverter.fromGregorian(
                CalendarDate(original.year, original.monthOfYear, original.dayOfMonth),
                system,
            )
            val interval = (recur.interval ?: 1).coerceAtLeast(1)
            val until = recurrenceUntilMillis(recur.until)

            fun finish(date: CalendarDate): Long? {
                val gregorian = CalendarConverter.toGregorian(date, system)
                val next = DateTime(
                    gregorian.year,
                    gregorian.month,
                    gregorian.day,
                    timeZone = original.timeZone,
                ).withMillisOfDay(original.millisOfDay)
                if (next.millis <= original.millis || (until != null && next.millis > until)) {
                    return null
                }
                return if (hasDueTime) {
                    createDueDate(Task.URGENCY_SPECIFIC_DAY_TIME, next.millis)
                } else {
                    createDueDate(Task.URGENCY_SPECIFIC_DAY, next.millis)
                }
            }

            fun selectedBySetPos(candidates: List<CalendarDate>): List<CalendarDate> {
                if (recur.bySetPos.isEmpty()) return candidates
                return recur.bySetPos.mapNotNull { position ->
                    val index = if (position > 0) position - 1 else candidates.size + position
                    candidates.getOrNull(index)
                }.distinct()
            }

            fun weekday(date: CalendarDate): Int {
                val gregorian = CalendarConverter.toGregorian(date, system)
                return DateTime(
                    gregorian.year,
                    gregorian.month,
                    gregorian.day,
                    timeZone = DateTime.UTC,
                ).dayOfWeek
            }

            fun matchesMonthDay(date: CalendarDate): Boolean {
                if (recur.byMonthDay.isEmpty()) return true
                val length = CalendarConverter.daysInMonth(date.year, date.month, system)
                return recur.byMonthDay.any { value ->
                    val resolved = if (value > 0) value.coerceAtMost(length) else length + value + 1
                    date.day == resolved
                }
            }

            fun matchesMonthWeekday(date: CalendarDate): Boolean {
                if (recur.byDay.isEmpty()) return true
                val dayOfWeek = weekday(date)
                val length = CalendarConverter.daysInMonth(date.year, date.month, system)
                return recur.byDay.any { rule ->
                    if (rule.day.calendarDay != dayOfWeek) {
                        false
                    } else if (rule.offset == 0) {
                        true
                    } else {
                        val ordinal = if (rule.offset > 0) {
                            (date.day - 1) / 7 + 1
                        } else {
                            -((length - date.day) / 7 + 1)
                        }
                        ordinal == rule.offset
                    }
                }
            }

            fun matchesYearWeekday(date: CalendarDate): Boolean {
                if (recur.byDay.isEmpty()) return true
                val dayOfWeek = weekday(date)
                val yearLength = (1..12).sumOf {
                    CalendarConverter.daysInMonth(date.year, it, system)
                }
                val dayOfYear = (1..date.month - 1).sumOf {
                    CalendarConverter.daysInMonth(date.year, it, system)
                } + date.day
                return recur.byDay.any { rule ->
                    if (rule.day.calendarDay != dayOfWeek) {
                        false
                    } else if (rule.offset == 0 || recur.byMonth.isNotEmpty()) {
                        rule.offset == 0 || matchesMonthWeekday(date)
                    } else {
                        val ordinal = if (rule.offset > 0) {
                            (dayOfYear - 1) / 7 + 1
                        } else {
                            -((yearLength - dayOfYear) / 7 + 1)
                        }
                        ordinal == rule.offset
                    }
                }
            }

            val maxPeriods = if (yearly) 10_000 else 40_000
            for (period in 0 until maxPeriods) {
                val periodStart = try {
                    if (yearly) {
                        val targetYear = source.year.toLong() + period.toLong() * interval.toLong()
                        require(targetYear in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong())
                        CalendarDate(targetYear.toInt(), 1, 1)
                    } else {
                        val monthOffset = period.toLong() * interval.toLong()
                        require(monthOffset in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong())
                        CalendarConverter.plusMonths(
                            CalendarDate(source.year, source.month, 1),
                            monthOffset.toInt(),
                            system,
                        )
                    }
                } catch (_: IllegalArgumentException) {
                    return -1L
                }
                val months = when {
                    yearly && recur.byMonth.isNotEmpty() -> recur.byMonth.distinct().sorted()
                    yearly && (recur.byYearDay.isNotEmpty() || recur.byMonthDay.isNotEmpty() || recur.byDay.isNotEmpty()) -> (1..12).toList()
                    yearly -> listOf(source.month)
                    else -> listOf(periodStart.month)
                }
                if (!yearly && recur.byMonth.isNotEmpty() && periodStart.month !in recur.byMonth) {
                    continue
                }

                val candidates = mutableListOf<CalendarDate>()
                if (yearly && recur.byYearDay.isNotEmpty()) {
                    val yearLength = (1..12).sumOf {
                        CalendarConverter.daysInMonth(periodStart.year, it, system)
                    }
                    recur.byYearDay.distinct().forEach { value ->
                        val ordinal = if (value > 0) value else yearLength + value + 1
                        if (ordinal !in 1..yearLength) return@forEach
                        var remaining = ordinal
                        var month = 1
                        while (month <= 12) {
                            val length = CalendarConverter.daysInMonth(periodStart.year, month, system)
                            if (remaining <= length) break
                            remaining -= length
                            month++
                        }
                        if (month !in 1..12) return@forEach
                        if (recur.byMonth.isNotEmpty() && month !in recur.byMonth) return@forEach
                        val candidate = CalendarDate(periodStart.year, month, remaining)
                        if (!matchesMonthDay(candidate)) return@forEach
                        val weekdayMatches = if (recur.byMonth.isEmpty()) {
                            matchesYearWeekday(candidate)
                        } else {
                            matchesMonthWeekday(candidate)
                        }
                        if (weekdayMatches) candidates += candidate
                    }
                } else {
                    for (month in months) {
                        if (month !in 1..12) continue
                        val length = try {
                            CalendarConverter.daysInMonth(periodStart.year, month, system)
                        } catch (_: IllegalArgumentException) {
                            return -1L
                        }
                        val dayValues = when {
                            recur.byMonthDay.isNotEmpty() -> recur.byMonthDay.map { value ->
                                if (value > 0) value.coerceAtMost(length) else length + value + 1
                            }
                            recur.byDay.isNotEmpty() -> (1..length).toList()
                            else -> listOf(source.day.coerceAtMost(length))
                        }
                        for (day in dayValues.distinct()) {
                            if (day !in 1..length) continue
                            val candidate = CalendarDate(periodStart.year, month, day)
                            if (!matchesMonthDay(candidate)) continue
                            val weekdayMatches = if (yearly && recur.byMonth.isEmpty()) {
                                matchesYearWeekday(candidate)
                            } else {
                                matchesMonthWeekday(candidate)
                            }
                            if (weekdayMatches) candidates += candidate
                        }
                    }
                }

                val ordered = selectedBySetPos(candidates.distinct().sortedWith(
                    compareBy<CalendarDate>({ it.month }, { it.day })
                ))
                for (candidate in ordered) {
                    finish(candidate)?.let { return it }
                }
            }
            return -1L
        }

        private fun handleMonthlyRepeat(
                original: DateTime, hasDueTime: Boolean, recur: Recur): Long {
            if (recur.byMonth.isNotEmpty()) {
                return invokeRecurrence(recur, original, hasDueTime)
            }
            val monthDays = recur.byMonthDay
            val anchor = when {
                monthDays.isEmpty() -> original.dayOfMonth
                monthDays.size == 1 && monthDays[0] > 0 -> monthDays[0]
                else -> return invokeRecurrence(recur, original, hasDueTime)
            }
            val interval = (recur.interval ?: 1).coerceAtLeast(1)
            val newDateTime = original.plusMonths(interval)
            if (anchor <= newDateTime.numberOfDaysInMonth) {
                return invokeRecurrence(recur, original, hasDueTime)
            }
            val time = newDateTime.withDayOfMonth(newDateTime.numberOfDaysInMonth).millis
            val until = recur.until?.let { it.toDateTime().endOfDay().millis }
            if (until != null && time > until) {
                return -1
            }
            return if (hasDueTime) {
                createDueDate(Task.URGENCY_SPECIFIC_DAY_TIME, time)
            } else {
                createDueDate(Task.URGENCY_SPECIFIC_DAY, time)
            }
        }

        private fun findNextWeekday(byDay: List<ByDay>, date: DateTime): ByDay {
            val next = byDay[0]
            for (weekday in byDay) {
                if (weekday.day.calendarDay > date.dayOfWeek) {
                    return weekday
                }
            }
            return next
        }

        private fun invokeRecurrence(recur: Recur, original: DateTime, hasDueTime: Boolean): Long {
            val next = recur.nextOccurrence(original, hasDueTime) ?: return -1
            return if (hasDueTime) {
                createDueDate(Task.URGENCY_SPECIFIC_DAY_TIME, next.millis)
            } else {
                createDueDate(Task.URGENCY_SPECIFIC_DAY, next.millis)
            }
        }

        /** Initialize RRule instance  */
        @Throws(IllegalArgumentException::class)
        private fun initRRule(recurrence: String): Recur {
            val rrule = Recur.parse(recurrence)

            // Keep BYDAY for yearly recurrence so alternate-calendar rules can
            // resolve ordinal weekdays within their own calendar-year boundary.
            // Weekly and monthly rules also retain BYDAY as required.
            return if (rrule.frequency != Frequency.WEEKLY &&
                rrule.frequency != Frequency.MONTHLY && rrule.frequency != Frequency.YEARLY
            ) {
                rrule.copy(byDay = emptyList())
            } else {
                rrule
            }
        }

        /** Set up repeat start date  */
        private fun setUpStartDate(
            task: Task, repeatAfterCompletion: Boolean, frequency: Frequency): DateTime {
            return if (repeatAfterCompletion) {
                var startDate = if (task.isCompleted) newDateTime(task.completionDate) else newDateTime()
                if (task.hasDueTime() && frequency !in SUBDAY_FREQUENCIES) {
                    val dueDate = newDateTime(task.dueDate)
                    startDate = startDate.withTimeOfDay(
                        dueDate.hourOfDay,
                        dueDate.minuteOfHour,
                        dueDate.secondOfMinute,
                    )
                }
                startDate
            } else {
                if (task.hasDueDate()) newDateTime(task.dueDate) else newDateTime()
            }
        }

        @Deprecated("probably don't need this?")
        private fun handleSubdayRepeat(startDate: DateTime, recur: Recur): Long {
            val millis: Long = when (recur.frequency) {
                Frequency.HOURLY -> ONE_HOUR
                Frequency.MINUTELY -> ONE_MINUTE
                Frequency.SECONDLY -> ONE_SECOND
                else -> throw IllegalArgumentException(
                        "Error handing subday repeat: " + recur.frequency)
            }
            val interval =
                    (millis * (recur.interval ?: 1).coerceAtLeast(1)).coerceAtLeast(ONE_MINUTE)
            return createDueDate(Task.URGENCY_SPECIFIC_DAY_TIME, startDate.millis + interval)
        }
    }
}
