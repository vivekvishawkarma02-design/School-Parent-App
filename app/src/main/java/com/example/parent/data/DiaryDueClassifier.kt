package com.example.parent.data

import com.example.parent.model.DiaryEntry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class DiaryDueBadge {
    NONE,
    OVERDUE,
    DUE_TODAY,
    DUE_TOMORROW,
}

enum class LibraryLoanDueKind {
    OVERDUE_DAYS,
    OVERDUE_NO_DATE,
    DUE_TODAY,
    DUE_TOMORROW,
    DUE_IN_DAYS,
    NO_DUE_DATE,
}

data class LibraryLoanDueClassification(
    val kind: LibraryLoanDueKind,
    val dayCount: Int = 0,
)

data class DiaryDateGroup(
    val dateKey: String,
    val entries: List<DiaryEntry>,
)

/**
 * Pure date-based due classification and grouping helper for Homework / Diary and Library loans.
 * All date comparisons normalize to calendar day counts in the provided [timeZone] (default Asia/Kolkata).
 */
object DiaryDueClassifier {

    fun daysUntilDate(
        rawDueDate: String,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getTimeZone("Asia/Kolkata"),
    ): Long? {
        val dueDayNumber = parseDateToEpochDay(rawDueDate) ?: return null
        val todayCal = Calendar.getInstance(timeZone).apply {
            time = Date(nowMs)
        }
        val todayDayNumber = toEpochDay(
            year = todayCal.get(Calendar.YEAR),
            month = todayCal.get(Calendar.MONTH) + 1,
            day = todayCal.get(Calendar.DAY_OF_MONTH),
        )
        return dueDayNumber - todayDayNumber
    }

    fun classifyDueDate(
        rawDueDate: String,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getTimeZone("Asia/Kolkata"),
    ): DiaryDueBadge {
        val diff = daysUntilDate(rawDueDate, nowMs, timeZone) ?: return DiaryDueBadge.NONE
        return when {
            diff < 0L -> DiaryDueBadge.OVERDUE
            diff == 0L -> DiaryDueBadge.DUE_TODAY
            diff == 1L -> DiaryDueBadge.DUE_TOMORROW
            else -> DiaryDueBadge.NONE
        }
    }

    fun classifyLibraryLoanDue(
        rawDueDate: String,
        fallbackOverdueFlag: Boolean,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getTimeZone("Asia/Kolkata"),
    ): LibraryLoanDueClassification {
        val diff = daysUntilDate(rawDueDate, nowMs, timeZone)
        if (diff == null) {
            return if (fallbackOverdueFlag) {
                LibraryLoanDueClassification(LibraryLoanDueKind.OVERDUE_NO_DATE)
            } else {
                LibraryLoanDueClassification(LibraryLoanDueKind.NO_DUE_DATE)
            }
        }
        return when {
            diff < 0L -> LibraryLoanDueClassification(
                kind = LibraryLoanDueKind.OVERDUE_DAYS,
                dayCount = (-diff).coerceIn(1L, Int.MAX_VALUE.toLong()).toInt(),
            )
            diff == 0L -> LibraryLoanDueClassification(LibraryLoanDueKind.DUE_TODAY)
            diff == 1L -> LibraryLoanDueClassification(LibraryLoanDueKind.DUE_TOMORROW)
            else -> LibraryLoanDueClassification(
                kind = LibraryLoanDueKind.DUE_IN_DAYS,
                dayCount = diff.coerceIn(2L, Int.MAX_VALUE.toLong()).toInt(),
            )
        }
    }

    fun groupByAssignedDate(entries: List<DiaryEntry>): List<DiaryDateGroup> {
        if (entries.isEmpty()) return emptyList()
        val grouped = LinkedHashMap<String, MutableList<DiaryEntry>>()
        for (entry in entries) {
            val key = entry.assignedDate.trim().ifBlank { "—" }
            grouped.getOrPut(key) { mutableListOf() }.add(entry)
        }
        return grouped.entries
            .sortedByDescending { (key, _) -> parseDateToEpochDay(key) ?: Long.MIN_VALUE }
            .map { (key, list) -> DiaryDateGroup(dateKey = key, entries = list) }
    }

    private fun parseDateToEpochDay(raw: String): Long? {
        val clean = raw.trim()
        if (clean.isEmpty() || clean == "—") return null
        val isoMatch = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2}).*""").matchEntire(clean)
        if (isoMatch != null) {
            val y = isoMatch.groupValues[1].toIntOrNull() ?: return null
            val m = isoMatch.groupValues[2].toIntOrNull() ?: return null
            val d = isoMatch.groupValues[3].toIntOrNull() ?: return null
            if (com.example.parent.ui.theme.ParentDisplayFormatters.isValidCalendarDate(y, m, d)) {
                return toEpochDay(y, m, d)
            }
            return null
        }
        val patterns = listOf("dd MMM yyyy", "d MMM yyyy", "dd/MM/yyyy")
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                    timeZone = TimeZone.getTimeZone("Asia/Kolkata")
                    isLenient = false
                }.parse(clean)
            }.getOrNull() ?: continue
            val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply { time = parsed }
            return toEpochDay(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH),
            )
        }
        return null
    }

    private fun toEpochDay(year: Int, month: Int, day: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis / MILLIS_PER_DAY
    }

    private const val MILLIS_PER_DAY = 86_400_000L
}
