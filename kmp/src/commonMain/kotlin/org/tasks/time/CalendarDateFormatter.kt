package org.tasks.time

import org.tasks.kmp.org.tasks.time.DateStyle
import org.tasks.kmp.org.tasks.time.TextStyle

/**
 * Formats alternate-calendar dates without changing the underlying Unix timestamp.
 * Month names are supplied for Persian and Arabic; other locales receive an
 * unambiguous numeric date until a locale-specific month-name table is available.
 */
internal object CalendarDateFormatter {
    private val persianMonths = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند",
    )
    private val persianMonthsEnglish = listOf(
        "Farvardin", "Ordibehesht", "Khordad", "Tir", "Mordad", "Shahrivar",
        "Mehr", "Aban", "Azar", "Dey", "Bahman", "Esfand",
    )
    private val hijriPersianMonths = listOf(
        "محرم", "صفر", "ربیع‌الاول", "ربیع‌الثانی", "جمادی‌الاول",
        "جمادی‌الثانی", "رجب", "شعبان", "رمضان", "شوال", "ذی‌القعده", "ذی‌الحجه",
    )
    private val hijriArabicMonths = listOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الثاني", "جمادى الأولى",
        "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة",
    )
    private val hijriEnglishMonths = listOf(
        "Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Awwal",
        "Jumada al-Thani", "Rajab", "Sha'ban", "Ramadan", "Shawwal",
        "Dhu al-Qadah", "Dhu al-Hijjah",
    )

    fun monthLabel(month: Int, system: CalendarSystem, localeTag: String): String {
        val language = localeTag.substringBefore('-').substringBefore('_').lowercase()
        val names = when (system) {
            CalendarSystem.GREGORIAN -> emptyList()
            CalendarSystem.PERSIAN -> when (language) {
                "fa" -> persianMonths
                "en" -> persianMonthsEnglish
                else -> emptyList()
            }
            CalendarSystem.ISLAMIC_CIVIL -> when (language) {
                "fa" -> hijriPersianMonths
                "ar", "ur", "ps" -> hijriArabicMonths
                "en" -> hijriEnglishMonths
                else -> emptyList()
            }
        }
        if (names.isEmpty()) return ""
        return names.getOrNull(month - 1) ?: localizeDigits(month.toString().padStart(2, '0'), language)
    }

    fun format(
        timestamp: Long,
        style: DateStyle,
        system: CalendarSystem,
        localeTag: String,
        weekday: (Long, TextStyle) -> String,
    ): String {
        val dateTime = DateTime(timestamp)
        val converted = CalendarConverter.fromGregorian(
            CalendarDate(dateTime.year, dateTime.monthOfYear, dateTime.dayOfMonth),
            system,
        )
        val language = localeTag.substringBefore('-').substringBefore('_').lowercase()
        val monthName = when (system) {
            CalendarSystem.GREGORIAN -> ""
            CalendarSystem.PERSIAN -> monthLabel(converted.month, system, localeTag)
            CalendarSystem.ISLAMIC_CIVIL -> monthLabel(converted.month, system, localeTag)
        }
        val year = localizeDigits(converted.year.toString(), language)
        val day = localizeDigits(converted.day.toString().padStart(2, '0'), language)
        val month = localizeDigits(converted.month.toString().padStart(2, '0'), language)
        val date = if (monthName.isNotEmpty()) {
            "$day $monthName $year"
        } else {
            "$day/$month/$year"
        }
        return if (style == DateStyle.FULL) {
            "${weekday(timestamp, TextStyle.FULL)}, $date"
        } else {
            date
        }
    }

    internal fun yearRegex(year: Int, language: String): Regex {
        val localizedYear = localizeDigits(year.toString(), language)
        return "(?: de |, |/| |\\u00a0)?${Regex.escape(localizedYear)}(?:年|년 |[\\s\\u00a0]г\\.)?".toRegex()
    }

    internal fun localizeDigits(value: String, language: String): String {
        val digits = when (language) {
            "fa" -> "۰۱۲۳۴۵۶۷۸۹"
            "ar", "ur", "ps" -> "٠١٢٣٤٥٦٧٨٩"
            else -> return value
        }
        return value.map { char ->
            if (char in '0'..'9') digits[char - '0'] else char
        }.joinToString("")
    }
}
