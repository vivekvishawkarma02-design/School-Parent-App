package com.example.parent.data

import com.example.parent.model.AttendanceDay
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.RecentAttendanceDay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class AttendanceMonthGrid(
    val monthKey: String,
    val monthLabelHi: String,
    val monthLabelEn: String,
    val firstDayOffset: Int,
    val days: List<AttendanceDay>,
)

/**
 * Pure helper that converts `attendance.recentDays` (up to 31 daily records)
 * into weekday-aligned month calendar grids with explicit status codes (`P`/`A`/`L`/`H`/`-`).
 *
 * When fewer than [MIN_DAYS_FOR_CALENDAR] (7) days are present and no `months` grid exists,
 * AttendanceScreen keeps the compact recent-days chip strip fallback cleanly.
 */
object AttendanceCalendarBuilder {

    const val MIN_DAYS_FOR_CALENDAR = 7

    fun shouldShowCalendarFromRecentDays(recentDays: List<RecentAttendanceDay>): Boolean {
        return recentDays.size >= MIN_DAYS_FOR_CALENDAR
    }

    fun buildGrids(summary: AttendanceSummary): List<AttendanceMonthGrid> {
        if (summary.days.isNotEmpty()) {
            return listOf(
                AttendanceMonthGrid(
                    monthKey = summary.monthKey,
                    monthLabelHi = summary.monthLabelHi,
                    monthLabelEn = summary.monthLabelEn,
                    firstDayOffset = summary.firstDayOffset,
                    days = summary.days,
                ),
            )
        }
        if (!shouldShowCalendarFromRecentDays(summary.recentDays)) {
            return emptyList()
        }

        val byMonth = LinkedHashMap<String, MutableMap<Int, AttendanceStatus>>()
        for (entry in summary.recentDays) {
            val parsed = parseYearMonthDay(entry.date) ?: continue
            val monthKey = String.format(Locale.US, "%04d-%02d", parsed.year, parsed.month)
            val map = byMonth.getOrPut(monthKey) { LinkedHashMap() }
            map[parsed.dayOfMonth] = entry.status
        }

        if (byMonth.isEmpty()) {
            return emptyList()
        }

        // Show newest month first so the most recent 31-day window appears at the top cleanly.
        return byMonth.entries
            .sortedByDescending { it.key }
            .map { (monthKey, statusByDay) ->
                val parts = monthKey.split("-")
                val year = parts[0].toInt()
                val month = parts[1].toInt()
                val daysInMonth = daysInMonth(year, month)
                val firstOffset = firstDayOffsetMondayFirst(year, month)
                val (labelHi, labelEn) = formatMonthLabels(year, month)
                val days = (1..daysInMonth).map { day ->
                    AttendanceDay(
                        dayOfMonth = day,
                        status = statusByDay[day] ?: AttendanceStatus.NO_DATA,
                    )
                }
                AttendanceMonthGrid(
                    monthKey = monthKey,
                    monthLabelHi = labelHi,
                    monthLabelEn = labelEn,
                    firstDayOffset = firstOffset,
                    days = days,
                )
            }
    }

    private data class ParsedYmd(val year: Int, val month: Int, val dayOfMonth: Int)

    private fun parseYearMonthDay(raw: String): ParsedYmd? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        val isoMatch = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2}).*""").matchEntire(clean)
        if (isoMatch != null) {
            val y = isoMatch.groupValues[1].toIntOrNull() ?: return null
            val m = isoMatch.groupValues[2].toIntOrNull() ?: return null
            val d = isoMatch.groupValues[3].toIntOrNull() ?: return null
            if (com.example.parent.ui.theme.ParentDisplayFormatters.isValidCalendarDate(y, m, d)) {
                return ParsedYmd(y, m, d)
            }
            return null
        }
        val patterns = listOf("dd MMM yyyy", "d MMM yyyy", "dd/MM/yyyy")
        for (pattern in patterns) {
            val date = runCatching {
                SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                    timeZone = TimeZone.getTimeZone("Asia/Kolkata")
                    isLenient = false
                }.parse(clean)
            }.getOrNull() ?: continue
            val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply { time = date }
            return ParsedYmd(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
            )
        }
        return null
    }

    private fun daysInMonth(year: Int, month: Int): Int {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    private fun firstDayOffsetMondayFirst(year: Int, month: Int): Int {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6
            else -> 0
        }
    }

    private fun formatMonthLabels(year: Int, month: Int): Pair<String, String> {
        val hiMonths = listOf(
            "जनवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून",
            "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर",
        )
        val enMonths = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December",
        )
        if (month !in 1..12) return "$year-$month" to "$year-$month"
        return "${hiMonths[month - 1]} $year" to "${enMonths[month - 1]} $year"
    }
}
