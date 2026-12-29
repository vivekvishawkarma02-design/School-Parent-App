package com.example.parent.ui.screens

import com.example.parent.model.AttendanceDay
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.DiaryKind
import com.example.parent.model.ExamResult
import com.example.parent.model.FeeInstallment
import com.example.parent.model.FeesSummary
import com.example.parent.model.NoticeItem
import com.example.parent.ui.theme.ParentDisplayFormatters
import java.util.Calendar
import java.util.Locale
import com.example.parent.model.i18n.parentUiStr

data class AttendanceAbsentEntry(
    val dayOfMonth: Int,
    val monthKey: String,
    val rawDate: String,
)

enum class FeeInstallmentStatus {
    PAID,
    PARTIAL,
    DUE,
    OVERDUE,
}

enum class DiaryFilterKind {
    ALL,
    HOMEWORK,
    NOTE,
}

enum class NoticeFilterKind {
    ALL,
    IMPORTANT,
    PINNED,
    UNREAD,
}

enum class ExamTrend {
    UP,
    DOWN,
    FLAT,
}

data class ExamTrendSummary(
    val direction: ExamTrend,
    val deltaPercent: Double,
)

/**
 * Pure, testable view-state helpers shared by Batch 2 Parent app screens.
 */
object ScreenViewStateMappers {

    const val MAX_DIARY_ENTRIES = 60

    fun todayIsoIst(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(ParentDisplayFormatters.IST_TIME_ZONE).apply {
            timeInMillis = nowMs
        }
        return String.format(
            Locale.ENGLISH,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    /**
     * Extracts absent days in chronological order from the monthly grid when present,
     * otherwise from [AttendanceSummary.recentDays].
     */
    fun extractAbsentDays(summary: AttendanceSummary): List<AttendanceAbsentEntry> {
        if (summary.days.isNotEmpty()) {
            val cleanMonth = summary.monthKey.trim()
            return summary.days
                .filter { it.status == AttendanceStatus.ABSENT }
                .sortedBy { it.dayOfMonth }
                .map { day ->
                    val iso = buildIsoDateForMonthDay(cleanMonth, day.dayOfMonth)
                    AttendanceAbsentEntry(
                        dayOfMonth = day.dayOfMonth,
                        monthKey = cleanMonth,
                        rawDate = iso,
                    )
                }
        }
        return summary.recentDays
            .filter { it.status == AttendanceStatus.ABSENT }
            .mapNotNull { recent ->
                val raw = recent.date.trim()
                if (raw.isEmpty()) return@mapNotNull null
                val dayNum = Regex("""^\d{4}-\d{1,2}-(\d{1,2})""").find(raw)
                    ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                val monthKey = Regex("""^(\d{4}-\d{1,2})""").find(raw)
                    ?.groupValues?.getOrNull(1).orEmpty()
                AttendanceAbsentEntry(dayOfMonth = dayNum, monthKey = monthKey, rawDate = raw)
            }
            .sortedBy { it.rawDate }
    }

    fun buildIsoDateForMonthDay(monthKey: String, dayOfMonth: Int): String {
        val match = Regex("""^(\d{4})-(\d{1,2})$""").matchEntire(monthKey.trim()) ?: return ""
        val year = match.groupValues[1].toIntOrNull() ?: return ""
        val month = match.groupValues[2].toIntOrNull() ?: return ""
        if (!ParentDisplayFormatters.isValidCalendarDate(year, month, dayOfMonth)) return ""
        return String.format(Locale.ENGLISH, "%04d-%02d-%02d", year, month, dayOfMonth)
    }

    fun formatDaySheetDate(
        day: AttendanceDay,
        monthKey: String,
        monthFallback: String,
        isHindi: Boolean,
    ): String {
        val iso = buildIsoDateForMonthDay(monthKey, day.dayOfMonth)
        if (iso.isNotBlank()) {
            return ParentDisplayFormatters.formatDate(iso, isHindi = isHindi)
        }
        val monthLabel = ParentDisplayFormatters.formatMonthYear(
            monthKeyOrLabel = monthKey.ifBlank { monthFallback },
            isHindi = isHindi,
            fallback = monthFallback,
        )
        return if (monthLabel.isNotBlank()) "${day.dayOfMonth} $monthLabel" else day.dayOfMonth.toString()
    }

    /**
     * Computes combined total fees (paid + due) safely without overflow, only when [FeesSummary.hasPaidTotal] is true.
     */
    fun computeTotalFeesPaise(summary: FeesSummary): Long? {
        if (!summary.hasPaidTotal) return null
        val paid = summary.effectivePaidPaise.coerceAtLeast(0L)
        val due = summary.effectiveDuePaise.coerceAtLeast(0L)
        return if (paid > Long.MAX_VALUE - due) Long.MAX_VALUE else paid + due
    }

    fun classifyInstallmentStatus(
        installment: FeeInstallment,
        todayIso: String?,
    ): FeeInstallmentStatus {
        if (installment.paid) return FeeInstallmentStatus.PAID
        val dueIso = normalizeIsoDatePrefix(installment.dueDate)
        val today = todayIso?.let { normalizeIsoDatePrefix(it) }
        if (dueIso != null && today != null && dueIso < today) {
            return FeeInstallmentStatus.OVERDUE
        }
        return FeeInstallmentStatus.DUE
    }

    private fun normalizeIsoDatePrefix(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        val match = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})""").find(trimmed) ?: return null
        val y = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        val d = match.groupValues[3].toIntOrNull() ?: return null
        if (!ParentDisplayFormatters.isValidCalendarDate(y, m, d)) return null
        return String.format(Locale.ENGLISH, "%04d-%02d-%02d", y, m, d)
    }

    fun filterDiaryEntries(
        entries: List<DiaryEntry>,
        query: String,
        filter: DiaryFilterKind,
        isHindi: Boolean,
        maxCount: Int = MAX_DIARY_ENTRIES,
    ): List<DiaryEntry> {
        val capped = entries.take(maxCount.coerceAtLeast(0))
        val byKind = when (filter) {
            DiaryFilterKind.ALL -> capped
            DiaryFilterKind.HOMEWORK -> capped.filter { it.kind == DiaryKind.HOMEWORK }
            DiaryFilterKind.NOTE -> capped.filter { it.kind == DiaryKind.NOTE }
        }
        val needle = query.trim().lowercase(Locale.ROOT)
        if (needle.isEmpty()) return byKind
        return byKind.filter { entry ->
            val fields = listOf(
                parentUiStr(isHindi, entry.subjectHi, entry.subjectEn),
                entry.subjectEn,
                entry.subjectHi,
                parentUiStr(isHindi, entry.titleHi, entry.titleEn),
                entry.titleEn,
                entry.titleHi,
                parentUiStr(isHindi, entry.descriptionHi, entry.descriptionEn),
            )
            fields.any { it.lowercase(Locale.ROOT).contains(needle) }
        }
    }

    /**
     * Compares the two most recent exams (index 0 = latest, index 1 = previous) when both have valid percentages.
     */
    fun computeResultsTrend(results: List<ExamResult>): ExamTrendSummary? {
        val valid = results.filter { it.percentage.isFinite() && (it.percentage > 0.0 || it.totalMax > 0) }
        if (valid.size < 2) return null
        val latest = valid[0].percentage
        val previous = valid[1].percentage
        val delta = latest - previous
        val direction = when {
            delta >= 0.5 -> ExamTrend.UP
            delta <= -0.5 -> ExamTrend.DOWN
            else -> ExamTrend.FLAT
        }
        return ExamTrendSummary(direction = direction, deltaPercent = delta)
    }

    fun shouldShowFirstRunTips(
        hasLinkedChild: Boolean,
        hasCompletedFirstLink: Boolean,
        dismissed: Boolean,
        isDemoSession: Boolean,
    ): Boolean = hasLinkedChild && hasCompletedFirstLink && !dismissed && !isDemoSession

    fun filterNotices(
        notices: List<NoticeItem>,
        query: String,
        filter: NoticeFilterKind,
        readNoticeIds: Set<String>?,
        isHindi: Boolean,
    ): List<NoticeItem> {
        val sorted = notices.sortedWith(
            compareByDescending<NoticeItem> { it.pinned }
                .thenByDescending { it.publishedAtMs ?: Long.MIN_VALUE },
        )
        val byFilter = when (filter) {
            NoticeFilterKind.ALL -> sorted
            NoticeFilterKind.IMPORTANT -> sorted.filter { it.isImportant }
            NoticeFilterKind.PINNED -> sorted.filter { it.pinned }
            NoticeFilterKind.UNREAD -> if (readNoticeIds == null) {
                sorted
            } else {
                sorted.filter { it.id.isNotBlank() && it.id !in readNoticeIds }
            }
        }
        val needle = query.trim().lowercase(Locale.ROOT)
        if (needle.isEmpty()) return byFilter
        return byFilter.filter { notice ->
            listOf(
                parentUiStr(isHindi, notice.titleHi, notice.titleEn),
                notice.titleEn,
                notice.titleHi,
                parentUiStr(isHindi, notice.bodyHi, notice.bodyEn),
                notice.categoryEn,
                notice.categoryHi,
            ).any { it.lowercase(Locale.ROOT).contains(needle) }
        }
    }

    private val HTTPS_URL_REGEX = Regex("""https://[A-Za-z0-9.-]+\.[A-Za-z]{2,}(?:/[^\s<>"']*)?""")

    fun extractOnlineClassUrl(text: String): String? =
        HTTPS_URL_REGEX.find(text)?.value
}
