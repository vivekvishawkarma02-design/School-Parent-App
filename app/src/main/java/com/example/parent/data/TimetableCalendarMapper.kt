package com.example.parent.data

import com.example.parent.model.CalendarItem
import com.example.parent.model.CalendarKind
import com.example.parent.model.Timetable
import com.example.parent.model.TimetableDay
import com.example.parent.model.TimetablePeriod
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.google.firebase.Timestamp
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Date
import java.util.Locale

/**
 * Defensive parser for the additive M17 childSummaries fields:
 * - `timetable`: `{ updatedAtMs, days <= 7 }` -> day `{ day 1..7, periods <= 10 }` -> period `{ n 1..12, subject <= 40, time <= 11, breakAfter? }`
 * - `calendar`: list `<= 20` -> item `{ dateIso, endDateIso? (>= dateIso), title 1..60, kind in HOLIDAY|EVENT|EXAM|PTM|OTHER }`
 *
 * Ignores malformed entries, clamps lengths/counts, sorts days & periods, and never crashes.
 */
object TimetableCalendarMapper {

    const val MAX_TIMETABLE_DAYS = 7
    const val MAX_TIMETABLE_PERIODS = 10
    const val MAX_PERIOD_NUMBER = 12
    const val MAX_SUBJECT_LENGTH = 40
    const val MAX_TIME_LENGTH = 11
    const val MAX_CALENDAR_ITEMS = 20
    const val MAX_CALENDAR_TITLE_LENGTH = 60

    private val ISO_DATE_REGEX = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})$""")

    fun mapTimetable(raw: Any?): Pair<Timetable?, Int> {
        if (raw == null) return null to 0
        if (raw !is Map<*, *>) return null to 1

        var warnings = 0
        val updatedAtMs = (asLongOrNull(raw["updatedAtMs"]) ?: 0L).coerceAtLeast(0L)
        if (raw["updatedAtMs"] != null && asLongOrNull(raw["updatedAtMs"]) == null) {
            warnings += 1
        }

        val rawDays = raw["days"]
        if (rawDays == null) {
            return (if (updatedAtMs > 0L) Timetable(updatedAtMs = updatedAtMs, days = emptyList()) else null) to warnings
        }
        if (rawDays !is List<*>) {
            return null to (warnings + 1)
        }
        if (rawDays.size > MAX_TIMETABLE_DAYS) {
            warnings += 1
        }

        val dayByNumber = LinkedHashMap<Int, TimetableDay>(MAX_TIMETABLE_DAYS)
        for (rawDay in rawDays) {
            if (dayByNumber.size >= MAX_TIMETABLE_DAYS) break
            if (rawDay !is Map<*, *>) {
                warnings += 1
                continue
            }
            val dayNum = asLongOrNull(rawDay["day"])?.toInt()
            if (dayNum == null || dayNum !in 1..7) {
                warnings += 1
                continue
            }
            val rawPeriods = rawDay["periods"]
            if (rawPeriods != null && rawPeriods !is List<*>) {
                warnings += 1
                continue
            }
            val periodsListRaw = (rawPeriods as? List<*>).orEmpty()
            if (periodsListRaw.size > MAX_TIMETABLE_PERIODS) {
                warnings += 1
            }

            val parsedPeriods = ArrayList<TimetablePeriod>(minOf(periodsListRaw.size, MAX_TIMETABLE_PERIODS))
            for (rawPeriod in periodsListRaw) {
                if (parsedPeriods.size >= MAX_TIMETABLE_PERIODS) break
                if (rawPeriod !is Map<*, *>) {
                    warnings += 1
                    continue
                }
                val periodNum = asLongOrNull(rawPeriod["n"])?.toInt()
                if (periodNum == null || periodNum !in 1..MAX_PERIOD_NUMBER) {
                    warnings += 1
                    continue
                }
                val rawSubject = (rawPeriod["subject"] as? String)?.trim().orEmpty()
                if (rawSubject.isEmpty()) {
                    warnings += 1
                    continue
                }
                val subject = rawSubject.take(MAX_SUBJECT_LENGTH).trim()
                if (subject.isEmpty()) {
                    warnings += 1
                    continue
                }
                val rawTime = (rawPeriod["time"] as? String)?.trim().orEmpty()
                if (rawPeriod["time"] != null && rawPeriod["time"] !is String) {
                    warnings += 1
                }
                val time = rawTime.take(MAX_TIME_LENGTH).trim()
                val rawBreak = rawPeriod["breakAfter"]
                if (rawBreak != null && rawBreak !is Boolean) {
                    warnings += 1
                }
                val breakAfter = (rawBreak as? Boolean) ?: false
                parsedPeriods += TimetablePeriod(
                    n = periodNum,
                    subject = subject,
                    time = time,
                    breakAfter = breakAfter,
                )
            }
            val sortedPeriods = parsedPeriods.sortedBy { it.n }
            if (!dayByNumber.containsKey(dayNum)) {
                dayByNumber[dayNum] = TimetableDay(day = dayNum, periods = sortedPeriods)
            } else {
                warnings += 1
            }
        }

        val sortedDays = dayByNumber.values.sortedBy { it.day }
        if (sortedDays.isEmpty() && updatedAtMs <= 0L) {
            return null to warnings
        }
        return Timetable(updatedAtMs = updatedAtMs, days = sortedDays) to warnings
    }

    fun mapCalendar(raw: Any?): Pair<List<CalendarItem>, Int> {
        if (raw == null) return emptyList<CalendarItem>() to 0
        if (raw !is List<*>) return emptyList<CalendarItem>() to 1

        var warnings = 0
        if (raw.size > MAX_CALENDAR_ITEMS) {
            warnings += 1
        }
        val items = ArrayList<CalendarItem>(minOf(raw.size, MAX_CALENDAR_ITEMS))
        for (rawEntry in raw) {
            if (items.size >= MAX_CALENDAR_ITEMS) break
            if (rawEntry !is Map<*, *>) {
                warnings += 1
                continue
            }
            val dateIso = normalizeValidIsoDate(rawEntry["dateIso"])
            if (dateIso == null) {
                warnings += 1
                continue
            }
            val rawTitle = (rawEntry["title"] as? String)?.trim().orEmpty()
            if (rawTitle.isEmpty()) {
                warnings += 1
                continue
            }
            val title = rawTitle.take(MAX_CALENDAR_TITLE_LENGTH).trim()
            if (title.isEmpty()) {
                warnings += 1
                continue
            }
            val rawEndDate = rawEntry["endDateIso"]
            val endDateIso = if (rawEndDate == null) {
                null
            } else {
                val parsedEnd = normalizeValidIsoDate(rawEndDate)
                if (parsedEnd == null || parsedEnd < dateIso) {
                    warnings += 1
                    null
                } else {
                    parsedEnd
                }
            }
            val rawKind = (rawEntry["kind"] as? String)?.trim()?.uppercase(Locale.US).orEmpty()
            val kind = when (rawKind) {
                "HOLIDAY" -> CalendarKind.HOLIDAY
                "EVENT" -> CalendarKind.EVENT
                "EXAM" -> CalendarKind.EXAM
                "PTM" -> CalendarKind.PTM
                else -> CalendarKind.OTHER
            }
            items += CalendarItem(
                dateIso = dateIso,
                endDateIso = endDateIso,
                title = title,
                kind = kind,
            )
        }
        return items.sortedWith(compareBy<CalendarItem> { it.dateIso }.thenBy { it.title }) to warnings
    }

    internal fun normalizeValidIsoDate(raw: Any?): String? {
        val str = (raw as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val match = ISO_DATE_REGEX.matchEntire(str) ?: return null
        val year = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        val day = match.groupValues[3].toIntOrNull() ?: return null
        if (!ParentDisplayFormatters.isValidCalendarDate(year, month, day)) {
            return null
        }
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    }

    private fun asLongOrNull(value: Any?): Long? {
        return when (value) {
            is Long -> value
            is Int -> value.toLong()
            is Short -> value.toLong()
            is Byte -> value.toLong()
            is Double -> {
                if (!value.isFinite()) null
                else runCatching {
                    BigDecimal.valueOf(value).setScale(0, RoundingMode.HALF_UP).longValueExact()
                }.getOrElse { value.toLong() }
            }
            is Float -> asLongOrNull(value.toDouble())
            is BigDecimal -> runCatching {
                value.setScale(0, RoundingMode.HALF_UP).toLong()
            }.getOrNull()
            is Number -> value.toLong()
            is Timestamp -> value.toDate().time
            is Date -> value.time
            is String -> value.trim().toLongOrNull()
            else -> null
        }
    }
}
