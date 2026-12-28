package org.tasks.time

/**
 * Calendar systems used for displaying and entering task dates.
 *
 * Task timestamps remain Gregorian/Unix instants. These calendars are only
 * alternate representations of a civil date, so changing the display calendar
 * never rewrites a task timestamp.
 */
enum class CalendarSystem {
    /** Proleptic Gregorian calendar. */
    GREGORIAN,

    /** Solar Hijri calendar using the Borkowski break-year algorithm. */
    PERSIAN,

    /**
     * Deterministic tabular Islamic calendar (30-year arithmetic cycle).
     * This is not an Umm al-Qura calendar and does not model local moon sighting.
     */
    ISLAMIC_CIVIL,
}

data class CalendarDate(
    val year: Int,
    val month: Int,
    val day: Int,
) {
    init {
        require(month in 1..12) { "Month must be between 1 and 12" }
        require(day in 1..31) { "Day must be between 1 and 31" }
    }
}

object CalendarConverter {
    fun fromGregorian(date: CalendarDate, system: CalendarSystem): CalendarDate {
        validateGregorian(date)
        val jdn = gregorianToJdn(date.year, date.month, date.day)
        return when (system) {
            CalendarSystem.GREGORIAN -> date
            CalendarSystem.PERSIAN -> persianFromJdn(jdn)
            CalendarSystem.ISLAMIC_CIVIL -> islamicFromJdn(jdn)
        }
    }

    fun toGregorian(date: CalendarDate, system: CalendarSystem): CalendarDate {
        validate(date, system)
        val jdn = when (system) {
            CalendarSystem.GREGORIAN -> gregorianToJdn(date.year, date.month, date.day)
            CalendarSystem.PERSIAN -> persianToJdn(date.year, date.month, date.day)
            CalendarSystem.ISLAMIC_CIVIL -> islamicToJdn(date.year, date.month, date.day)
        }
        return jdnToGregorian(jdn)
    }

    fun daysInMonth(year: Int, month: Int, system: CalendarSystem): Int {
        require(month in 1..12)
        return when (system) {
            CalendarSystem.GREGORIAN -> when (month) {
                2 -> if (isGregorianLeapYear(year)) 29 else 28
                4, 6, 9, 11 -> 30
                else -> 31
            }
            CalendarSystem.PERSIAN -> when {
                month <= 6 -> 31
                month <= 11 -> 30
                isPersianLeapYear(year) -> 30
                else -> 29
            }
            CalendarSystem.ISLAMIC_CIVIL -> {
                val monthStart = islamicToJdn(year, month, 1)
                val nextMonthStart = if (month == 12) {
                    islamicToJdn(year + 1, 1, 1)
                } else {
                    islamicToJdn(year, month + 1, 1)
                }
                (nextMonthStart - monthStart).toInt()
            }
        }
    }

    fun plusMonths(date: CalendarDate, months: Int, system: CalendarSystem): CalendarDate {
        validate(date, system)
        val totalMonths = date.year.toLong() * 12 + date.month - 1 + months
        val targetYear = floorDiv(totalMonths, 12).toInt()
        val targetMonth = (totalMonths - targetYear.toLong() * 12).toInt() + 1
        val targetDay = date.day.coerceAtMost(daysInMonth(targetYear, targetMonth, system))
        return CalendarDate(targetYear, targetMonth, targetDay)
    }

    fun plusYears(date: CalendarDate, years: Int, system: CalendarSystem): CalendarDate {
        validate(date, system)
        val targetYear = date.year + years
        return CalendarDate(
            targetYear,
            date.month,
            date.day.coerceAtMost(daysInMonth(targetYear, date.month, system)),
        )
    }

    fun isLeapYear(year: Int, system: CalendarSystem): Boolean = when (system) {
        CalendarSystem.GREGORIAN -> isGregorianLeapYear(year)
        CalendarSystem.PERSIAN -> isPersianLeapYear(year)
        CalendarSystem.ISLAMIC_CIVIL -> floorDiv(11L * year + 14, 30) != floorDiv(11L * (year - 1) + 14, 30)
    }

    private fun validate(date: CalendarDate, system: CalendarSystem) {
        val max = daysInMonth(date.year, date.month, system)
        require(date.day in 1..max) {
            "Day ${date.day} is invalid for ${system.name} ${date.year}-${date.month}"
        }
    }

    private fun validateGregorian(date: CalendarDate) = validate(date, CalendarSystem.GREGORIAN)

    private fun isGregorianLeapYear(year: Int): Boolean =
        year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)

    private val persianBreaks = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210, 1635,
        2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178,
    )

    private data class PersianYearStart(val leap: Int, val march: Int)

    private fun persianYearStart(year: Int): PersianYearStart {
        require(year > persianBreaks.first() && year < persianBreaks.last()) {
            "Persian year is outside the supported conversion range"
        }
        val gy = year + 621
        var leapJ = -14
        var jp = persianBreaks.first()
        var jump = 0
        for (index in 1 until persianBreaks.size) {
            val jm = persianBreaks[index]
            jump = jm - jp
            if (year < jm) break
            leapJ += div(jump, 33) * 8 + div(mod(jump, 33), 4)
            jp = jm
        }
        var n = year - jp
        leapJ += div(n, 33) * 8 + div(mod(n, 33) + 3, 4)
        if (mod(jump, 33) == 4 && jump - n == 4) leapJ++
        val leapG = div(gy, 4) - div((div(gy, 100) + 1) * 3, 4) - 150
        val march = 20 + leapJ - leapG
        if (jump - n < 6) n = n - jump + div(jump + 4, 33) * 33
        var leap = mod(mod(n + 1, 33) - 1, 4)
        if (leap == -1) leap = 4
        return PersianYearStart(leap, march)
    }

    private fun isPersianLeapYear(year: Int): Boolean = persianYearStart(year).leap == 0

    private fun persianToJdn(year: Int, month: Int, day: Int): Long {
        val start = persianYearStart(year)
        val gregorianYear = year + 621
        val startJdn = gregorianToJdn(gregorianYear, 3, start.march)
        val daysBeforeMonth = if (month <= 7) {
            (month - 1) * 31
        } else {
            (month - 1) * 30 + 6
        }
        return startJdn + daysBeforeMonth + day - 1
    }

    private fun persianFromJdn(jdn: Long): CalendarDate {
        val gregorian = jdnToGregorian(jdn)
        var year = gregorian.year - 621
        var start = persianYearStart(year)
        var startJdn = gregorianToJdn(gregorian.year, 3, start.march)
        var dayOfYear = (jdn - startJdn).toInt()
        if (dayOfYear < 0) {
            year--
            start = persianYearStart(year)
            startJdn = gregorianToJdn(gregorian.year - 1, 3, start.march)
            dayOfYear = (jdn - startJdn).toInt()
        }
        val month: Int
        val day: Int
        if (dayOfYear <= 185) {
            month = dayOfYear / 31 + 1
            day = dayOfYear % 31 + 1
        } else {
            val remainder = dayOfYear - 186
            month = remainder / 30 + 7
            day = remainder % 30 + 1
        }
        return CalendarDate(year, month, day)
    }

    private fun islamicToJdn(year: Int, month: Int, day: Int): Long =
        1_948_439L + day + (59L * (month - 1) + 1) / 2 +
            354L * (year - 1) + floorDiv(3L + 11L * year, 30)

    private fun islamicFromJdn(jdn: Long): CalendarDate {
        val year = floorDiv(30L * (jdn - 1_948_440L) + 10_646L, 10_631L).toInt()
        var month = ceilDiv(2L * (jdn - 29L - islamicToJdn(year, 1, 1)), 59L).toInt() + 1
        month = month.coerceIn(1, 12)
        while (month > 1 && islamicToJdn(year, month, 1) > jdn) month--
        while (month < 12 && islamicToJdn(year, month + 1, 1) <= jdn) month++
        val day = (jdn - islamicToJdn(year, month, 1) + 1).toInt()
        return CalendarDate(year, month, day)
    }

    private fun gregorianToJdn(year: Int, month: Int, day: Int): Long {
        val a = (14 - month) / 12
        val y = year + 4800 - a
        val m = month + 12 * a - 3
        return day.toLong() + (153L * m + 2) / 5 + 365L * y + y / 4 -
            y / 100 + y / 400 - 32_045
    }

    private fun jdnToGregorian(jdn: Long): CalendarDate {
        val a = jdn + 32_044
        val b = (4 * a + 3) / 146_097
        val c = a - (146_097 * b) / 4
        val d = (4 * c + 3) / 1_461
        val e = c - (1_461 * d) / 4
        val m = (5 * e + 2) / 153
        val day = e - (153 * m + 2) / 5 + 1
        val month = m + 3 - 12 * (m / 10)
        val year = 100 * b + d - 4_800 + m / 10
        return CalendarDate(year.toInt(), month.toInt(), day.toInt())
    }

    private fun div(a: Int, b: Int): Int = floorDiv(a.toLong(), b.toLong()).toInt()
    private fun mod(a: Int, b: Int): Int = (a - div(a, b) * b)
    private fun floorDiv(a: Long, b: Long): Long {
        val quotient = a / b
        val remainder = a % b
        return if (remainder != 0L && (remainder < 0) != (b < 0)) quotient - 1 else quotient
    }
    private fun ceilDiv(a: Long, b: Long): Long = -floorDiv(-a, b)
}
