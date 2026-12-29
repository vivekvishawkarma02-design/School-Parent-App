package com.example.parent.data

import android.content.Intent
import android.provider.CalendarContract
import com.example.parent.model.CalendarItem
import com.example.parent.model.CalendarKind
import com.example.parent.model.DiaryEntry
import com.example.parent.model.DiaryKind
import com.example.parent.model.Timetable
import com.example.parent.model.TimetableDay
import com.example.parent.model.TimetablePeriod
import com.example.parent.ui.theme.ParentDisplayFormatters
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import com.example.parent.model.i18n.parentUiFmt
import com.example.parent.model.i18n.parentUiStr

enum class CalendarBucket {
    TODAY,
    THIS_WEEK,
    LATER,
    PAST,
}

data class CalendarGroupedItems(
    val today: List<CalendarDisplayItem>,
    val thisWeek: List<CalendarDisplayItem>,
    val later: List<CalendarDisplayItem>,
    val past: List<CalendarDisplayItem>,
) {
    val isEmpty: Boolean
        get() = today.isEmpty() && thisWeek.isEmpty() && later.isEmpty() && past.isEmpty()
}

data class CalendarDisplayItem(
    val item: CalendarItem,
    val daysUntilStart: Long,
    val isOngoingToday: Boolean,
)

enum class HomeworkDueBucket {
    OVERDUE,
    TODAY,
    TOMORROW,
    THIS_WEEK,
    LATER,
    OLDER,
    COMPLETED,
}

enum class HomeworkSummaryFilter {
    ALL,
    DUE_TODAY,
    DUE_TOMORROW,
    OVERDUE,
    THIS_WEEK,
}

enum class HomeworkKindFilter {
    ALL,
    HOMEWORK,
    NOTES,
}

data class HomeworkSummaryCounts(
    val dueToday: Int = 0,
    val dueTomorrow: Int = 0,
    val overdue: Int = 0,
    val thisWeek: Int = 0,
)

data class HomeworkWeeklyProgress(
    val completedCount: Int,
    val totalCount: Int,
) {
    val fraction: Float
        get() = if (totalCount <= 0) 0f else (completedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
}

data class HomeworkGroupedSections(
    val overdue: List<DiaryEntry> = emptyList(),
    val today: List<DiaryEntry> = emptyList(),
    val tomorrow: List<DiaryEntry> = emptyList(),
    val thisWeek: List<DiaryEntry> = emptyList(),
    val later: List<DiaryEntry> = emptyList(),
    val older: List<DiaryEntry> = emptyList(),
    val completed: List<DiaryEntry> = emptyList(),
) {
    val totalVisibleCount: Int
        get() = overdue.size + today.size + tomorrow.size + thisWeek.size + later.size + older.size + completed.size
}

data class PeriodHighlightStatus(
    val currentPeriodN: Int? = null,
    val nextUpPeriodN: Int? = null,
)

object LearningScheduleHelpers {

    private const val MILLIS_PER_DAY = 86_400_000L
    private val IST_TZ: TimeZone = ParentDisplayFormatters.IST_TIME_ZONE
    private val TIME_RANGE_REGEX = Regex("""^\s*(\d{1,2}):(\d{2})\s*[-–]\s*(\d{1,2}):(\d{2})\s*$""")
    private val SINGLE_TIME_REGEX = Regex("""^\s*(\d{1,2}):(\d{2})\s*$""")

    fun istDayOfWeekMon1(nowMs: Long): Int {
        val cal = Calendar.getInstance(IST_TZ).apply { timeInMillis = nowMs }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
    }

    fun istMinutesOfDay(nowMs: Long): Int {
        val cal = Calendar.getInstance(IST_TZ).apply { timeInMillis = nowMs }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun istYearMonth(nowMs: Long): Pair<Int, Int> {
        val cal = Calendar.getInstance(IST_TZ).apply { timeInMillis = nowMs }
        return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }

    fun istTodayIso(nowMs: Long): String {
        val cal = Calendar.getInstance(IST_TZ).apply { timeInMillis = nowMs }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun istEpochDay(nowMs: Long): Long {
        val cal = Calendar.getInstance(IST_TZ).apply { timeInMillis = nowMs }
        return toEpochDay(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun parseIsoToEpochDay(iso: String?): Long? {
        val normalized = TimetableCalendarMapper.normalizeValidIsoDate(iso) ?: return null
        val parts = normalized.split("-")
        val y = parts[0].toInt()
        val m = parts[1].toInt()
        val d = parts[2].toInt()
        return toEpochDay(y, m, d)
    }

    fun parseFlexibleDateToEpochDay(raw: String?): Long? {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty() || clean == "—") return null
        parseIsoToEpochDay(clean)?.let { return it }
        val prefixMatch = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2}).*""").matchEntire(clean)
        if (prefixMatch != null) {
            val y = prefixMatch.groupValues[1].toIntOrNull()
            val m = prefixMatch.groupValues[2].toIntOrNull()
            val d = prefixMatch.groupValues[3].toIntOrNull()
            if (y != null && m != null && d != null &&
                ParentDisplayFormatters.isValidCalendarDate(y, m, d)
            ) {
                return toEpochDay(y, m, d)
            }
        }
        for (pattern in listOf("dd MMM yyyy", "d MMM yyyy", "dd/MM/yyyy")) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                    timeZone = IST_TZ
                    isLenient = false
                }.parse(clean)
            }.getOrNull() ?: continue
            val cal = Calendar.getInstance(IST_TZ).apply { time = parsed }
            return toEpochDay(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH),
            )
        }
        return null
    }

    fun toEpochDay(year: Int, month: Int, day: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis / MILLIS_PER_DAY
    }

    fun parsePeriodTimeRangeMinutes(rawTime: String): Pair<Int, Int>? {
        val clean = rawTime.trim()
        if (clean.isEmpty()) return null
        val match = TIME_RANGE_REGEX.matchEntire(clean) ?: return null
        val sh = match.groupValues[1].toIntOrNull() ?: return null
        val sm = match.groupValues[2].toIntOrNull() ?: return null
        val eh = match.groupValues[3].toIntOrNull() ?: return null
        val em = match.groupValues[4].toIntOrNull() ?: return null
        if (sh !in 0..23 || sm !in 0..59 || eh !in 0..23 || em !in 0..59) return null
        val start = sh * 60 + sm
        val end = eh * 60 + em
        if (end <= start) return null
        return start to end
    }

    fun formatPeriodTimeRange12h(rawTime: String, isHindi: Boolean): String {
        val clean = rawTime.trim()
        if (clean.isEmpty()) return ""
        val range = parsePeriodTimeRangeMinutes(clean)
        if (range != null) {
            return "${formatMinutes12h(range.first, isHindi)} – ${formatMinutes12h(range.second, isHindi)}"
        }
        val single = SINGLE_TIME_REGEX.matchEntire(clean)
        if (single != null) {
            val h = single.groupValues[1].toIntOrNull()
            val m = single.groupValues[2].toIntOrNull()
            if (h != null && m != null && h in 0..23 && m in 0..59) {
                return formatMinutes12h(h * 60 + m, isHindi)
            }
        }
        return clean
    }

    private fun formatMinutes12h(totalMinutes: Int, isHindi: Boolean): String {
        val h24 = (totalMinutes / 60).coerceIn(0, 23)
        val min = (totalMinutes % 60).coerceIn(0, 59)
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        val amPm = if (isHindi) {
            if (h24 < 12) "पूर्वाह्न" else "अपराह्न"
        } else {
            if (h24 < 12) "am" else "pm"
        }
        return String.format(Locale.US, "%d:%02d %s", h12, min, amPm)
    }

    fun findCurrentAndNextPeriod(day: TimetableDay?, nowMinutesIst: Int): PeriodHighlightStatus {
        if (day == null || day.periods.isEmpty()) return PeriodHighlightStatus()
        val sorted = day.periods.sortedBy { it.n }
        val timed = sorted.mapNotNull { period ->
            parsePeriodTimeRangeMinutes(period.time)?.let { range -> period to range }
        }
        if (timed.isEmpty()) return PeriodHighlightStatus()

        val currentIdx = timed.indexOfFirst { (_, range) ->
            nowMinutesIst >= range.first && nowMinutesIst < range.second
        }
        if (currentIdx >= 0) {
            val currentN = timed[currentIdx].first.n
            val nextN = timed.getOrNull(currentIdx + 1)?.first?.n
            return PeriodHighlightStatus(currentPeriodN = currentN, nextUpPeriodN = nextN)
        }
        val nextUpcoming = timed.firstOrNull { (_, range) -> range.first > nowMinutesIst }?.first?.n
        return PeriodHighlightStatus(currentPeriodN = null, nextUpPeriodN = nextUpcoming)
    }

    fun buildShareTimetableText(
        classLabel: String,
        timetable: Timetable,
        isHindi: Boolean,
    ): String {
        val header = if (isHindi) {
            if (classLabel.isNotBlank()) "$classLabel • साप्ताहिक समय-सारणी" else "साप्ताहिक समय-सारणी"
        } else {
            if (classLabel.isNotBlank()) "$classLabel • Weekly Timetable" else "Weekly Timetable"
        }
        val sb = StringBuilder(header).append('\n')
        for (day in timetable.days.sortedBy { it.day }) {
            sb.append('\n').append(dayName(day.day, isHindi)).append('\n')
            for (period in day.periods.sortedBy { it.n }) {
                val timeLabel = formatPeriodTimeRange12h(period.time, isHindi)
                val timePrefix = if (timeLabel.isNotBlank()) " ($timeLabel)" else ""
                sb.append("  ${period.n}. ${period.subject}$timePrefix\n")
            }
        }
        return sb.toString().trim()
    }

    fun dayName(day: Int, isHindi: Boolean): String {
        return if (isHindi) {
            when (day) {
                1 -> "सोमवार"
                2 -> "मंगलवार"
                3 -> "बुधवार"
                4 -> "गुरुवार"
                5 -> "शुक्रवार"
                6 -> "शनिवार"
                else -> "रविवार"
            }
        } else {
            when (day) {
                1 -> "Monday"
                2 -> "Tuesday"
                3 -> "Wednesday"
                4 -> "Thursday"
                5 -> "Friday"
                6 -> "Saturday"
                else -> "Sunday"
            }
        }
    }

    fun shortDayName(day: Int, isHindi: Boolean): String {
        return if (isHindi) {
            when (day) {
                1 -> "सोम"
                2 -> "मंगल"
                3 -> "बुध"
                4 -> "गुरु"
                5 -> "शुक्र"
                6 -> "शनि"
                else -> "रवि"
            }
        } else {
            when (day) {
                1 -> "Mon"
                2 -> "Tue"
                3 -> "Wed"
                4 -> "Thu"
                5 -> "Fri"
                6 -> "Sat"
                else -> "Sun"
            }
        }
    }

    fun groupCalendarItems(items: List<CalendarItem>, nowMs: Long): CalendarGroupedItems {
        if (items.isEmpty()) {
            return CalendarGroupedItems(emptyList(), emptyList(), emptyList(), emptyList())
        }
        val todayDay = istEpochDay(nowMs)
        val todayList = mutableListOf<CalendarDisplayItem>()
        val weekList = mutableListOf<CalendarDisplayItem>()
        val laterList = mutableListOf<CalendarDisplayItem>()
        val pastList = mutableListOf<CalendarDisplayItem>()

        for (item in items) {
            val startDay = parseIsoToEpochDay(item.dateIso) ?: continue
            val endDay = (item.endDateIso?.let { parseIsoToEpochDay(it) } ?: startDay).coerceAtLeast(startDay)
            val diffStart = startDay - todayDay
            val isOngoing = todayDay in startDay..endDay
            val display = CalendarDisplayItem(
                item = item,
                daysUntilStart = diffStart.coerceAtLeast(0L),
                isOngoingToday = isOngoing,
            )
            when {
                isOngoing -> todayList += display
                endDay < todayDay -> pastList += display
                diffStart in 1L..7L -> weekList += display
                else -> laterList += display
            }
        }

        return CalendarGroupedItems(
            today = todayList.sortedBy { it.item.dateIso },
            thisWeek = weekList.sortedBy { it.item.dateIso },
            later = laterList.sortedBy { it.item.dateIso },
            past = pastList.sortedByDescending { it.item.dateIso },
        )
    }

    fun nextUpcomingCalendarItem(items: List<CalendarItem>, nowMs: Long): CalendarDisplayItem? {
        val grouped = groupCalendarItems(items, nowMs)
        return grouped.today.firstOrNull()
            ?: grouped.thisWeek.firstOrNull()
            ?: grouped.later.firstOrNull()
    }

    fun itemsForMonthDay(
        items: List<CalendarItem>,
        year: Int,
        monthOneBased: Int,
        dayOfMonth: Int,
    ): List<CalendarItem> {
        val targetDay = toEpochDay(year, monthOneBased, dayOfMonth)
        return items.filter { item ->
            val start = parseIsoToEpochDay(item.dateIso) ?: return@filter false
            val end = (item.endDateIso?.let { parseIsoToEpochDay(it) } ?: start).coerceAtLeast(start)
            targetDay in start..end
        }
    }

    fun daysInMonth(year: Int, monthOneBased: Int): Int {
        val cal = Calendar.getInstance(IST_TZ).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthOneBased - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun firstDayOffsetMon0(year: Int, monthOneBased: Int): Int {
        val cal = Calendar.getInstance(IST_TZ).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthOneBased - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
    }

    fun buildAddToPhoneCalendarIntent(item: CalendarItem): Intent? {
        val startEpochDay = parseIsoToEpochDay(item.dateIso) ?: return null
        val endEpochDay = (item.endDateIso?.let { parseIsoToEpochDay(it) } ?: startEpochDay)
            .coerceAtLeast(startEpochDay)
        val beginMs = startEpochDay * MILLIS_PER_DAY
        val endInclusiveExclusiveMs = (endEpochDay + 1L) * MILLIS_PER_DAY
        return Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, item.title)
            putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginMs)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endInclusiveExclusiveMs)
        }
    }

    fun formatCalendarDateRange(item: CalendarItem, isHindi: Boolean): String {
        val startStr = ParentDisplayFormatters.formatDate(item.dateIso, isHindi = isHindi)
        val endIso = item.endDateIso?.takeIf { it.isNotBlank() && it != item.dateIso }
        return if (endIso != null) {
            val endStr = ParentDisplayFormatters.formatDate(endIso, isHindi = isHindi)
            "$startStr – $endStr"
        } else {
            startStr
        }
    }

    fun computeHomeworkSummaryCounts(
        entries: List<DiaryEntry>,
        doneEntryIds: Set<String>,
        nowMs: Long,
    ): HomeworkSummaryCounts {
        val todayDay = istEpochDay(nowMs)
        var dueToday = 0
        var dueTomorrow = 0
        var overdue = 0
        var thisWeek = 0
        for (entry in entries) {
            if (entry.id in doneEntryIds) continue
            val dueDay = parseFlexibleDateToEpochDay(entry.dueDate) ?: continue
            val diff = dueDay - todayDay
            when {
                diff < 0L -> overdue += 1
                diff == 0L -> {
                    dueToday += 1
                    thisWeek += 1
                }
                diff == 1L -> {
                    dueTomorrow += 1
                    thisWeek += 1
                }
                diff in 2L..6L -> thisWeek += 1
            }
        }
        return HomeworkSummaryCounts(
            dueToday = dueToday,
            dueTomorrow = dueTomorrow,
            overdue = overdue,
            thisWeek = thisWeek,
        )
    }

    fun computeHomeworkWeeklyProgress(
        entries: List<DiaryEntry>,
        doneEntryIds: Set<String>,
        nowMs: Long,
    ): HomeworkWeeklyProgress {
        val todayDay = istEpochDay(nowMs)
        val weekEntries = entries.filter { entry ->
            val dueDay = parseFlexibleDateToEpochDay(entry.dueDate)
            if (dueDay != null) {
                (dueDay - todayDay) in 0L..6L
            } else {
                val assignedDay = parseFlexibleDateToEpochDay(entry.assignedDate)
                assignedDay != null && (todayDay - assignedDay) in 0L..6L
            }
        }
        if (weekEntries.isEmpty()) {
            return HomeworkWeeklyProgress(completedCount = 0, totalCount = 0)
        }
        val done = weekEntries.count { it.id in doneEntryIds }
        return HomeworkWeeklyProgress(completedCount = done, totalCount = weekEntries.size)
    }

    fun extractDistinctSubjects(entries: List<DiaryEntry>, isHindi: Boolean): List<String> {
        val seen = LinkedHashSet<String>()
        for (entry in entries) {
            val label = (parentUiStr(isHindi, entry.subjectHi, entry.subjectEn))
                .ifBlank { if (isHindi) entry.subjectEn else entry.subjectHi }
                .trim()
            if (label.isNotEmpty()) {
                seen += label
            }
        }
        return seen.toList()
    }

    fun filterAndGroupHomework(
        entries: List<DiaryEntry>,
        doneEntryIds: Set<String>,
        nowMs: Long,
        isHindi: Boolean,
        kindFilter: HomeworkKindFilter = HomeworkKindFilter.ALL,
        summaryFilter: HomeworkSummaryFilter = HomeworkSummaryFilter.ALL,
        selectedSubject: String? = null,
        searchQuery: String = "",
    ): HomeworkGroupedSections {
        val todayDay = istEpochDay(nowMs)
        val cleanQuery = searchQuery.trim().lowercase(Locale.ROOT)
        val cleanSubject = selectedSubject?.trim()?.takeIf { it.isNotEmpty() }

        val overdue = mutableListOf<DiaryEntry>()
        val today = mutableListOf<DiaryEntry>()
        val tomorrow = mutableListOf<DiaryEntry>()
        val thisWeek = mutableListOf<DiaryEntry>()
        val later = mutableListOf<DiaryEntry>()
        val older = mutableListOf<DiaryEntry>()
        val completed = mutableListOf<DiaryEntry>()

        for (entry in entries) {
            when (kindFilter) {
                HomeworkKindFilter.ALL -> Unit
                HomeworkKindFilter.HOMEWORK -> if (entry.kind != DiaryKind.HOMEWORK) continue
                HomeworkKindFilter.NOTES -> if (entry.kind != DiaryKind.NOTE) continue
            }

            val subjectText = (parentUiStr(isHindi, entry.subjectHi, entry.subjectEn))
                .ifBlank { if (isHindi) entry.subjectEn else entry.subjectHi }
                .trim()
            if (cleanSubject != null && !subjectText.equals(cleanSubject, ignoreCase = true)) {
                continue
            }

            if (cleanQuery.isNotEmpty()) {
                val haystack = buildString {
                    append(subjectText).append(' ')
                    append(parentUiStr(isHindi, entry.titleHi, entry.titleEn)).append(' ')
                    append(parentUiStr(isHindi, entry.descriptionHi, entry.descriptionEn))
                }.lowercase(Locale.ROOT)
                if (!haystack.contains(cleanQuery)) continue
            }

            val isDone = entry.id in doneEntryIds
            val dueDay = parseFlexibleDateToEpochDay(entry.dueDate)
            val dueDiff = dueDay?.let { it - todayDay }

            when (summaryFilter) {
                HomeworkSummaryFilter.ALL -> Unit
                HomeworkSummaryFilter.DUE_TODAY -> if (isDone || dueDiff != 0L) continue
                HomeworkSummaryFilter.DUE_TOMORROW -> if (isDone || dueDiff != 1L) continue
                HomeworkSummaryFilter.OVERDUE -> if (isDone || dueDiff == null || dueDiff >= 0L) continue
                HomeworkSummaryFilter.THIS_WEEK -> if (isDone || dueDiff == null || dueDiff !in 0L..6L) continue
            }

            if (isDone) {
                completed += entry
                continue
            }

            when {
                dueDiff != null && dueDiff < 0L -> overdue += entry
                dueDiff == 0L -> today += entry
                dueDiff == 1L -> tomorrow += entry
                dueDiff != null && dueDiff in 2L..6L -> thisWeek += entry
                dueDiff != null && dueDiff >= 7L -> later += entry
                else -> {
                    val assignedDay = parseFlexibleDateToEpochDay(entry.assignedDate)
                    if (assignedDay != null && (todayDay - assignedDay) > 7L) {
                        older += entry
                    } else if (assignedDay == todayDay) {
                        today += entry
                    } else {
                        later += entry
                    }
                }
            }
        }

        val byAssignedDesc = compareByDescending<DiaryEntry> {
            parseFlexibleDateToEpochDay(it.dueDate) ?: parseFlexibleDateToEpochDay(it.assignedDate) ?: Long.MIN_VALUE
        }
        val byDueAsc = compareBy<DiaryEntry> {
            parseFlexibleDateToEpochDay(it.dueDate) ?: Long.MAX_VALUE
        }
        return HomeworkGroupedSections(
            overdue = overdue.sortedWith(byDueAsc),
            today = today.sortedWith(byAssignedDesc),
            tomorrow = tomorrow.sortedWith(byAssignedDesc),
            thisWeek = thisWeek.sortedWith(byDueAsc),
            later = later.sortedWith(byDueAsc),
            older = older.sortedWith(byAssignedDesc),
            completed = completed.sortedWith(byAssignedDesc),
        )
    }

    fun buildShareDiaryText(entry: DiaryEntry, isHindi: Boolean): String {
        val subject = (parentUiStr(isHindi, entry.subjectHi, entry.subjectEn)).trim()
        val title = (parentUiStr(isHindi, entry.titleHi, entry.titleEn)).trim()
        val body = (parentUiStr(isHindi, entry.descriptionHi, entry.descriptionEn)).trim()
        val assigned = ParentDisplayFormatters.formatDate(entry.assignedDate, isHindi = isHindi)
            .takeIf { it.isNotBlank() && it != "—" }
        val due = ParentDisplayFormatters.formatDate(entry.dueDate, isHindi = isHindi)
            .takeIf { it.isNotBlank() && it != "—" }

        return buildString {
            if (subject.isNotBlank()) append("[$subject] ")
            append(title)
            if (assigned != null) {
                append('\n')
                append(parentUiFmt(isHindi, "दिनांक: {0}", "Date: {0}", assigned))
            }
            if (due != null) {
                append('\n')
                append(parentUiFmt(isHindi, "अंतिम तिथि: {0}", "Due: {0}", due))
            }
            if (body.isNotBlank()) {
                append("\n\n")
                append(body)
            }
        }.trim()
    }
}
