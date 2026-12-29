# Calendar support

## Time source and timezone

Task due dates remain Unix timestamps. The application reads the current instant from the operating system clock and interprets it in the device's current system timezone. Calendar conversion is performed locally; it does not require network access, GPS, or a calendar server.

Date-only values in the Material date picker are represented as UTC midnight, as required by the picker API. They are converted to and from civil calendar dates without shifting the selected day. Timed task values retain their original instant and timezone behavior. Day-based recurrence is constructed in the task's local timezone so daylight-saving transitions do not turn a local wall-clock reminder into a fixed-UTC-time reminder.

## Supported calendars

- Gregorian: proleptic Gregorian arithmetic, years 1 through 9999.
- Persian (Solar Hijri): Borkowski break-year arithmetic, years -60 through 3177. This is a deterministic calculation range, not a claim that official Iranian Nowruz decisions can be predicted centuries ahead without an adopted astronomical reference and official rule.
- Islamic civil: deterministic tabular 30-year arithmetic, years 1 through 9665 within the supported Gregorian timestamp range. It is not Umm al-Qura and does not model local moon-sighting or national announcements.

The Persian and Islamic civil algorithms are implemented in shared Kotlin code. They run offline and do not delegate conversion to Android, iOS, desktop locale settings, or a web API.

## Validation and behavior

- Invalid month/day combinations and dates outside the declared algorithm ranges are rejected.
- Month/year arithmetic clamps the day to the last valid day in the destination month (for example, Persian Esfand 30 to Esfand 29 in a non-leap year).
- The alternate-calendar picker supports month navigation and manual year/month/day entry with Latin, Persian, and Arabic-Indic digits.
- Locale-sensitive week starts are applied to the picker grid.
- Calendar selection is persisted through shared multiplatform preferences and restored at Android, desktop, and iOS startup. Android exposes it in Date and Time settings; desktop and iOS expose it in the shared Look and Feel settings.
- Calendar selection changes display and date entry only; stored task timestamps are not rewritten.

## Regression tests

The shared calendar tests cover known conversion anchors, Nowruz and leap-day boundaries, the 7 Dey 1405 / 28 December 2026 reference date, the tabular Hijri epoch and Ramadan 1445, multi-century round trips, arithmetic clamping, and declared range boundaries.

The repository CI check workflow runs JVM/KMP/desktop tests and iOS compilation/tests. A successful local algorithm check is not a substitute for running those Gradle tasks on the branch.
