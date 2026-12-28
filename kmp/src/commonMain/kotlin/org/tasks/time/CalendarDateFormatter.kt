package org.tasks.time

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
            CalendarSystem.PERSIAN -> persianMonths[converted.month - 1]
            CalendarSystem.ISLAMIC_CIVIL -> when (language) {
                "fa" -> hijriPersianMonths[converted.month - 1]
                "ar", "ur", "ps" -> hijriArabicMonths[converted.month - 1]
                "en" -> hijriEnglishMonths[converted.month - 1]
                else -> ""
            }
        }
        val year = localizeDigits(converted.year.toString(), language)
        val day = localizeDigits(converted.day.toString().padStart(2, '0'), language)
        val month = localizeDigits(converted.month.toString().padStart(2, '0'), language)
        val date = if (monthName.isNotEmpty()) {
            "$day $monthName $year"
        } else {
            "$year/$month/$day"
        }
        return if (style == DateStyle.FULL) {
            "${weekday(timestamp, TextStyle.FULL)}, $date"
        } else {
            date
        }
    }

    private fun localizeDigits(value: String, language: String): String {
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
