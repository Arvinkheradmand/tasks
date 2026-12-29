package org.tasks.compose.pickers

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.tasks.time.CalendarConverter
import org.tasks.time.CalendarDate
import org.tasks.time.CalendarDateFormatter
import org.tasks.time.CalendarSystem
import org.tasks.time.CalendarSystemProvider
import org.tasks.time.DateTime
import org.tasks.time.DateTime.Companion.UTC
import org.tasks.time.DateTimeUtils2.currentTimeMillis
import org.tasks.kmp.org.tasks.time.currentLocaleTag

/**
 * Calendar-aware replacement for Material's Gregorian-only date grid.
 * Selection is written back as a UTC Gregorian date, preserving the app's
 * canonical timestamp and all existing reminder/sync behavior.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarSystemDatePicker(
    state: DatePickerState,
    modifier: Modifier = Modifier,
) {
    val system = CalendarSystemProvider.current
    val localeTag = currentLocaleTag()
    val normalizedLocaleTag = localeTag.replace('_', '-')
    val language = normalizedLocaleTag.substringBefore('-').lowercase()
    val region = normalizedLocaleTag.substringAfterLast('-', "").uppercase()
    val weekStartIso = when {
        region in setOf("IR", "AF") || language in setOf("fa", "ps") -> 6
        region in setOf("US", "CA", "JP", "KR", "IL", "SA", "AE", "EG", "IN", "BD", "PK", "TW", "HK") ||
            language in setOf("ar", "ur", "hi", "bn", "ja", "ko", "he", "th") -> 7
        else -> 1
    }

    val initialMillis = state.selectedDateMillis ?: state.displayedMonthMillis
    val initialGregorian = DateTime(initialMillis, UTC)
    val initialCalendarDate = runCatching {
        CalendarConverter.fromGregorian(
            CalendarDate(
                initialGregorian.year,
                initialGregorian.monthOfYear,
                initialGregorian.dayOfMonth,
            ),
            system,
        )
    }.getOrElse {
        val today = DateTime(currentTimeMillis(), UTC)
        runCatching {
            CalendarConverter.fromGregorian(
                CalendarDate(today.year, today.monthOfYear, today.dayOfMonth),
                system,
            )
        }.getOrElse {
            val minimumYear = when (system) {
                CalendarSystem.PERSIAN -> CalendarConverter.MIN_PERSIAN_YEAR
                CalendarSystem.ISLAMIC_CIVIL -> CalendarConverter.MIN_ISLAMIC_CIVIL_YEAR
                CalendarSystem.GREGORIAN -> today.year
            }
            val maximumYear = when (system) {
                CalendarSystem.PERSIAN -> CalendarConverter.MAX_PERSIAN_YEAR
                CalendarSystem.ISLAMIC_CIVIL -> CalendarConverter.MAX_ISLAMIC_CIVIL_YEAR
                CalendarSystem.GREGORIAN -> today.year
            }
            val minimumGregorianYear = CalendarConverter.toGregorian(
                CalendarDate(minimumYear, 1, 1),
                system,
            ).year
            val fallbackYear = if (today.year <= minimumGregorianYear) minimumYear else maximumYear
            CalendarDate(fallbackYear, 1, 1)
        }
    }
    val selectedCalendarDate = state.selectedDateMillis?.let { millis ->
        runCatching {
            val selected = DateTime(millis, UTC)
            CalendarConverter.fromGregorian(
                CalendarDate(selected.year, selected.monthOfYear, selected.dayOfMonth),
                system,
            )
        }.getOrNull()
    }

    var displayedYear by remember(system) {
        mutableIntStateOf(initialCalendarDate.year)
    }
    var displayedMonth by remember(system) {
        mutableIntStateOf(initialCalendarDate.month)
    }
    var inputMode by remember(system) { mutableStateOf(false) }
    var yearInput by remember(displayedYear) { mutableStateOf(displayedYear.toString()) }
    var monthInput by remember(displayedMonth) { mutableStateOf(displayedMonth.toString()) }
    var dayInput by remember(selectedCalendarDate) {
        mutableStateOf((selectedCalendarDate?.day ?: 1).toString())
    }
    var inputError by remember { mutableStateOf(false) }

    LaunchedEffect(state.selectedDateMillis, system) {
        state.selectedDateMillis?.let { millis ->
            runCatching {
                val selected = DateTime(millis, UTC)
                CalendarConverter.fromGregorian(
                    CalendarDate(selected.year, selected.monthOfYear, selected.dayOfMonth),
                    system,
                )
            }.getOrNull()?.let { converted ->
                displayedYear = converted.year
                displayedMonth = converted.month
            }
        }
    }

    val firstGregorian = CalendarConverter.toGregorian(
        CalendarDate(displayedYear, displayedMonth, 1),
        system,
    )
    val firstMonthMillis = DateTime(
        firstGregorian.year,
        firstGregorian.month,
        1,
        timeZone = UTC,
    ).millis
    val firstDayOfWeek = DateTime(firstMonthMillis, UTC).dayOfWeek
    // This project's DateTime uses Sunday=1 ... Saturday=7.
    // Convert to ISO numbering (Monday=1 ... Sunday=7) for week alignment.
    val firstIsoDay = if (firstDayOfWeek == 1) 7 else firstDayOfWeek - 1
    val leadingDays = (firstIsoDay - weekStartIso + 7) % 7
    val monthLength = CalendarConverter.daysInMonth(displayedYear, displayedMonth, system)
    val rowCount = (leadingDays + monthLength + 6) / 7

    fun moveMonth(delta: Int) {
        val total = displayedYear * 12 + displayedMonth - 1 + delta
        val targetYear = total.floorDiv(12)
        val targetMonth = total - targetYear * 12 + 1
        val gregorian = try {
            CalendarConverter.toGregorian(
                CalendarDate(targetYear, targetMonth, 1),
                system,
            )
        } catch (_: IllegalArgumentException) {
            return
        }
        displayedYear = targetYear
        displayedMonth = targetMonth
        state.displayedMonthMillis = DateTime(
            gregorian.year,
            gregorian.month,
            1,
            timeZone = UTC,
        ).millis
    }

    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = { moveMonth(-1) }) {
                Text("‹", style = MaterialTheme.typography.headlineSmall)
            }
            val monthName = CalendarDateFormatter.monthLabel(displayedMonth, system, localeTag)
            val yearLabel = CalendarDateFormatter.localizeDigits(displayedYear.toString(), language)
            Text(
                text = if (monthName.length == 2 && monthName.all { it.isDigit() }) {
                    "$yearLabel/$monthName"
                } else {
                    "$monthName $yearLabel"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            TextButton(onClick = { moveMonth(1) }) {
                Text("›", style = MaterialTheme.typography.headlineSmall)
            }
        }

        val inputButtonLabel = when (language) {
            "fa" -> if (inputMode) "نمایش تقویم" else "ورود مستقیم تاریخ"
            "ar" -> if (inputMode) "عرض التقويم" else "إدخال التاريخ"
            else -> if (inputMode) "Show calendar" else "Enter date"
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = {
                inputMode = !inputMode
                inputError = false
                yearInput = displayedYear.toString()
                monthInput = displayedMonth.toString()
                dayInput = (selectedCalendarDate?.day ?: 1).toString()
            }) {
                Text(inputButtonLabel)
            }
        }

        if (inputMode) {
            val yearLabel = when (language) { "fa" -> "سال"; "ar" -> "السنة"; else -> "Year" }
            val monthLabel = when (language) { "fa" -> "ماه"; "ar" -> "الشهر"; else -> "Month" }
            val dayLabel = when (language) { "fa" -> "روز"; "ar" -> "اليوم"; else -> "Day" }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = yearInput,
                    onValueChange = { yearInput = it.filter { char -> char in '0'..'9' || char in "۰۱۲۳۴۵۶۷۸۹٠١٢٣٤٥٦٧٨٩" || char == '-' } },
                    label = { Text(yearLabel) },
                    modifier = Modifier.weight(1.5f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberSigned),
                )
                OutlinedTextField(
                    value = monthInput,
                    onValueChange = { monthInput = it.filter { char -> char in '0'..'9' || char in "۰۱۲۳۴۵۶۷۸۹٠١٢٣٤٥٦٧٨٩" } },
                    label = { Text(monthLabel) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    value = dayInput,
                    onValueChange = { dayInput = it.filter { char -> char.isDigit() || char in "۰۱۲۳۴۵۶۷۸۹٠١٢٣٤٥٦٧٨٩" } },
                    label = { Text(dayLabel) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
            if (inputError) {
                Text(
                    text = when (language) {
                        "fa" -> "این تاریخ در تقویم انتخاب‌شده معتبر نیست."
                        "ar" -> "التاريخ غير صالح في التقويم المحدد."
                        else -> "This date is invalid in the selected calendar."
                    },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = {
                    inputMode = false
                    inputError = false
                }) {
                    Text(when (language) { "fa" -> "انصراف"; "ar" -> "إلغاء"; else -> "Cancel" })
                }
                TextButton(onClick = {
                    fun parseDigits(value: String): Int? {
                        val normalized = value.map { char ->
                            when (char) {
                                in '۰'..'۹' -> ('0'.code + (char.code - '۰'.code)).toChar()
                                in '٠'..'٩' -> ('0'.code + (char.code - '٠'.code)).toChar()
                                else -> char
                            }
                        }.joinToString("")
                        return normalized.toIntOrNull()
                    }
                    val enteredYear = parseDigits(yearInput)
                    val enteredMonth = parseDigits(monthInput)
                    val enteredDay = parseDigits(dayInput)
                    try {
                        require(enteredYear != null && enteredMonth != null && enteredDay != null)
                        val entered = CalendarDate(enteredYear, enteredMonth, enteredDay)
                        val gregorian = CalendarConverter.toGregorian(entered, system)
                        val selectedMillis = DateTime(
                            gregorian.year,
                            gregorian.month,
                            gregorian.day,
                            timeZone = UTC,
                        ).millis
                        state.selectedDateMillis = selectedMillis
                        state.displayedMonthMillis = DateTime(
                            gregorian.year,
                            gregorian.month,
                            1,
                            timeZone = UTC,
                        ).millis
                        displayedYear = entered.year
                        displayedMonth = entered.month
                        inputError = false
                        inputMode = false
                    } catch (_: IllegalArgumentException) {
                        inputError = true
                    }
                }) {
                    Text(when (language) { "fa" -> "اعمال"; "ar" -> "تطبيق"; else -> "Apply" })
                }
            }
        } else {
        val weekdayLabels = when (weekStartIso) {
            6 -> if (language == "fa") {
                listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
            } else {
                listOf("س", "ح", "ن", "ث", "ر", "خ", "ج")
            }
            7 -> when (language) {
                "ar" -> listOf("ح", "ن", "ث", "ر", "خ", "ج", "س")
                "fa" -> listOf("ی", "د", "س", "چ", "پ", "ج", "ش")
                else -> listOf("S", "M", "T", "W", "T", "F", "S")
            }
            else -> listOf("M", "T", "W", "T", "F", "S", "S")
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            weekdayLabels.forEach { label ->
                Box(
                    modifier = Modifier.weight(1f).aspectRatio(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        repeat(rowCount) { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                repeat(7) { column ->
                    val day = row * 7 + column - leadingDays + 1
                    if (day in 1..monthLength) {
                        val isSelected = selectedCalendarDate == CalendarDate(
                            displayedYear,
                            displayedMonth,
                            day,
                        )
                        val dayLabel = CalendarDateFormatter.localizeDigits(day.toString(), language)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surface,
                                )
                                .clickable {
                                    val gregorian = CalendarConverter.toGregorian(
                                        CalendarDate(displayedYear, displayedMonth, day),
                                        system,
                                    )
                                    val selectedMillis = DateTime(
                                        gregorian.year,
                                        gregorian.month,
                                        gregorian.day,
                                        timeZone = UTC,
                                    ).millis
                                    state.selectedDateMillis = selectedMillis
                                    state.displayedMonthMillis = firstMonthMillis
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = dayLabel,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    } else {
                        Box(modifier = Modifier.weight(1f).aspectRatio(1f))
                    }
                }
            }
        }
        }
    }
}

private fun Int.floorDiv(divisor: Int): Int {
    val quotient = this / divisor
    val remainder = this % divisor
    return if (remainder != 0 && this < 0) quotient - 1 else quotient
}
