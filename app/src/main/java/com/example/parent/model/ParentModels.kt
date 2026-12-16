package com.example.parent.model

enum class AppLanguage(val code: String) {
    HINDI("hi"),
    ENGLISH("en"),
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class AppLockGraceDelay(val durationMs: Long, val key: String) {
    IMMEDIATE(0L, "IMMEDIATE"),
    SECONDS_30(30_000L, "SECONDS_30"),
    MINUTES_2(2 * 60_000L, "MINUTES_2"),
    MINUTES_5(5 * 60_000L, "MINUTES_5"),
    ;

    companion object {
        fun fromKey(raw: String?): AppLockGraceDelay {
            return entries.firstOrNull { it.key == raw } ?: SECONDS_30
        }
    }
}

enum class DemoDataMode {
    NORMAL,
    LOADING,
    EMPTY,
    ERROR,
}

enum class DebugDataSourceOverride {
    AUTO,
    FAKE,
    FIRESTORE,
}

enum class AttendanceStatus {
    PRESENT,
    ABSENT,
    LEAVE,
    HOLIDAY,
    NO_DATA,
}

enum class ChildEnrollmentStatus {
    ACTIVE,
    LEFT,
}

enum class NextEventKind {
    EXAM,
    PTM,
    EVENT,
}

data class TransportInfo(
    val busName: String = "",
    val busNumber: String = "",
    val stopName: String = "",
    val pickupTime: String = "",
    val busKey: String = "",
    val stopId: String = "",
    val pickupOrder: Int? = null,
    val dropOrder: Int? = null,
    val shift: String = "",
    val dropTime: String = "",
)

data class ChildProfile(
    val id: String,
    val nameHi: String,
    val nameEn: String,
    val className: String,
    val section: String,
    val rollNumber: String,
    val schoolLabelHi: String,
    val schoolLabelEn: String,
    val isDemo: Boolean = true,
    val admissionNo: String = "",
    val orgId: String = "",
    val schoolId: String = "",
    val photoUrl: String? = null,
    val documentPath: String = "",
    val transport: TransportInfo? = null,
    val truncated: Boolean = false,
    val session: String = "",
    val status: ChildEnrollmentStatus = ChildEnrollmentStatus.ACTIVE,
    val leftDateMs: Long? = null,
    val leftDateLabel: String = "",
    val readOnlyUntilMs: Long? = null,
    val updatedAtMs: Long = 0L,
    val publishedAtMs: Long? = null,
    val schemaVersion: Int = 1,
    val summaryHash: String = "",
    val lastLinkCode: String = "",
) {
    fun displayName(isHindi: Boolean): String = if (isHindi) nameHi else nameEn
    fun displaySchool(isHindi: Boolean): String = if (isHindi) schoolLabelHi else schoolLabelEn
}

data class AttendanceDay(
    val dayOfMonth: Int,
    val status: AttendanceStatus,
)

data class RecentAttendanceDay(
    val date: String,
    val rawStatus: String,
    val status: AttendanceStatus,
)

data class AttendanceSummary(
    val childId: String,
    val monthKey: String,
    val monthLabelHi: String,
    val monthLabelEn: String,
    val todayStatus: AttendanceStatus,
    val presentCount: Int,
    val absentCount: Int,
    val leaveCount: Int,
    val holidayCount: Int,
    val percentage: Int,
    val firstDayOffset: Int,
    val days: List<AttendanceDay>,
    val noDataCount: Int = 0,
    val totalDays30d: Int = 0,
    val lastMarkedDate: String = "",
    val recentDays: List<RecentAttendanceDay> = emptyList(),
) {
    fun displayMonth(isHindi: Boolean): String = if (isHindi) monthLabelHi else monthLabelEn
    val has30DaySummary: Boolean
        get() = totalDays30d > 0 ||
            presentCount > 0 ||
            absentCount > 0 ||
            leaveCount > 0 ||
            recentDays.isNotEmpty() ||
            lastMarkedDate.isNotBlank()

    val hasAnyData: Boolean
        get() = days.isNotEmpty() || has30DaySummary
}

data class FeeDueItem(
    val label: String,
    val amountInr: Int,
    val dueDateLabel: String = "—",
    val amountPaise: Long = safeMultiplyRupeesToPaise(amountInr.toLong()),
)

data class FeeInstallment(
    val dueDate: String,
    val amountPaise: Long,
    val paid: Boolean,
    val label: String = "",
)

data class FeeReceipt(
    val receiptId: String,
    val titleHi: String,
    val titleEn: String,
    val amountInr: Int,
    val dateLabel: String,
    val paymentModeHi: String,
    val paymentModeEn: String,
    val isPaid: Boolean,
    val forMonths: String = "",
    val amountPaise: Long = safeMultiplyRupeesToPaise(amountInr.toLong()),
)

data class FeesSummary(
    val childId: String,
    val pendingAmountInr: Int,
    val paidTotalInr: Int,
    val dueDateLabel: String,
    val receipts: List<FeeReceipt>,
    val dueItems: List<FeeDueItem> = emptyList(),
    val totalDuePaise: Long = safeMultiplyRupeesToPaise(pendingAmountInr.toLong()),
    val totalPaidPaise: Long = safeMultiplyRupeesToPaise(paidTotalInr.toLong()),
    val lastReceiptNo: String = "",
    val pendingMonths: List<String> = emptyList(),
    val lateFinePaise: Long = 0L,
    val nextInstallmentDueDate: String = "",
    val nextInstallmentAmountPaise: Long = 0L,
    val hasPaidTotal: Boolean = (paidTotalInr > 0 || totalPaidPaise > 0L),
    val installments: List<FeeInstallment> = emptyList(),
    val policyNote: String = "",
) {
    val effectiveDuePaise: Long
        get() = if (totalDuePaise > 0L) totalDuePaise else safeMultiplyRupeesToPaise(pendingAmountInr.toLong())

    val effectivePaidPaise: Long
        get() = if (totalPaidPaise > 0L) totalPaidPaise else safeMultiplyRupeesToPaise(paidTotalInr.toLong())

    val hasAnyFeeData: Boolean
        get() = effectiveDuePaise > 0L ||
            (hasPaidTotal && effectivePaidPaise > 0L) ||
            receipts.isNotEmpty() ||
            dueItems.isNotEmpty() ||
            pendingMonths.isNotEmpty() ||
            lateFinePaise > 0L ||
            nextInstallmentAmountPaise > 0L ||
            nextInstallmentDueDate.isNotBlank() ||
            lastReceiptNo.isNotBlank() ||
            installments.isNotEmpty() ||
            policyNote.isNotBlank()
}

data class SubjectMark(
    val subjectHi: String,
    val subjectEn: String,
    val obtained: Double,
    val maxMarks: Int,
    val grade: String = "",
) {
    constructor(
        subjectHi: String,
        subjectEn: String,
        obtained: Int,
        maxMarks: Int,
        grade: String = "",
    ) : this(
        subjectHi = subjectHi,
        subjectEn = subjectEn,
        obtained = obtained.toDouble(),
        maxMarks = maxMarks,
        grade = grade,
    )
}

data class ExamResult(
    val resultId: String,
    val examNameHi: String,
    val examNameEn: String,
    val termLabel: String,
    val grade: String,
    val percentage: Double,
    val remarksHi: String,
    val remarksEn: String,
    val subjects: List<SubjectMark>,
    val totalObtained: Double = 0.0,
    val totalMax: Int = 0,
    val passed: Boolean? = null,
)

data class NoticeItem(
    val id: String,
    val titleHi: String,
    val titleEn: String,
    val bodyHi: String,
    val bodyEn: String,
    val dateLabel: String,
    val isImportant: Boolean,
    val categoryHi: String,
    val categoryEn: String,
    val kind: String = "",
    val pinned: Boolean = false,
    val publishedAtMs: Long? = null,
)

enum class DiaryKind {
    HOMEWORK,
    NOTE,
    UNSPECIFIED,
}

data class DiaryEntry(
    val id: String,
    val subjectHi: String,
    val subjectEn: String,
    val titleHi: String,
    val titleEn: String,
    val descriptionHi: String,
    val descriptionEn: String,
    val assignedDate: String,
    val dueDate: String,
    val kind: DiaryKind = DiaryKind.UNSPECIFIED,
    val hasAttachment: Boolean = false,
)

data class TimetablePeriod(
    val n: Int,
    val subject: String,
    val time: String = "",
    val breakAfter: Boolean = false,
)

data class TimetableDay(
    val day: Int,
    val periods: List<TimetablePeriod>,
)

data class Timetable(
    val updatedAtMs: Long = 0L,
    val days: List<TimetableDay> = emptyList(),
) {
    val hasAnyPeriods: Boolean
        get() = days.any { it.periods.isNotEmpty() }
}

enum class CalendarKind {
    HOLIDAY,
    EVENT,
    EXAM,
    PTM,
    OTHER,
}

data class CalendarItem(
    val dateIso: String,
    val endDateIso: String? = null,
    val title: String,
    val kind: CalendarKind = CalendarKind.OTHER,
)

data class UpcomingEvent(
    val titleHi: String,
    val titleEn: String,
    val dateLabel: String,
    val subtitleHi: String,
    val subtitleEn: String,
    val kind: NextEventKind = NextEventKind.EVENT,
)

data class CurriculumSubjectProgress(
    val subject: String,
    val completedChapters: Int,
    val totalChapters: Int,
    val percentDone: Int,
    val nextChapterTitle: String = "",
    val nextPlannedEnd: String = "",
) {
    val hasPlan: Boolean
        get() = totalChapters > 0
}

data class LibraryLoanItem(
    val title: String,
    val dueDate: String = "",
    val overdue: Boolean = false,
)

data class LibrarySummary(
    val openLoans: List<LibraryLoanItem> = emptyList(),
    val openCount: Int = openLoans.size,
    val overdueCount: Int = openLoans.count { it.overdue },
    val pendingFinePaise: Long = 0L,
) {
    val hasDisplayableSummary: Boolean
        get() = openCount > 0 || overdueCount > 0 || openLoans.isNotEmpty() || pendingFinePaise > 0L
}

data class RichFieldsPresence(
    val attendance31: Boolean = false,
    val receipts10: Boolean = false,
    val installments: Boolean = false,
    val subjects: Boolean = false,
    val homeworkKind: Boolean = false,
    val pinned: Boolean = false,
    val publishedAt: Boolean = false,
    val curriculumCount: Int = 0,
    val libraryOpenCount: Int = -1,
    val parseWarningsCount: Int = 0,
    val timetableDaysCount: Int = 0,
    val calendarCount: Int = 0,
) {
    val hasCurriculum: Boolean
        get() = curriculumCount > 0

    val hasLibrary: Boolean
        get() = libraryOpenCount >= 0

    val hasTimetable: Boolean
        get() = timetableDaysCount > 0

    val hasCalendar: Boolean
        get() = calendarCount > 0

    fun toSummaryLine(): String {
        val tags = buildList {
            if (attendance31) add("attendance31")
            if (receipts10) add("receipts10")
            if (installments) add("installments")
            if (subjects) add("subjects")
            if (homeworkKind) add("homework kind")
            if (pinned) add("pinned")
            if (publishedAt) add("publishedAt")
            if (curriculumCount > 0) add("curriculum block present ($curriculumCount subjects)")
            if (libraryOpenCount >= 0) add("library block present (open $libraryOpenCount)")
            if (timetableDaysCount > 0) add("timetable ($timetableDaysCount days)")
            if (calendarCount > 0) add("calendar ($calendarCount items)")
            if (parseWarningsCount > 0) add("warnings=$parseWarningsCount")
        }
        return if (tags.isEmpty()) "none" else tags.joinToString(" / ")
    }
}

/**
 * Per-child summary model used by Home dashboard, child-switcher, and single-doc Firestore cache.
 */
data class ChildSummary(
    val child: ChildProfile,
    val attendanceSummary: AttendanceSummary,
    val feesSummary: FeesSummary,
    val latestNotices: List<NoticeItem>,
    val results: List<ExamResult>,
    val upcomingEvent: UpcomingEvent,
    val monthlyAttendance: Map<String, AttendanceSummary> = emptyMap(),
    val diaryEntries: List<DiaryEntry> = emptyList(),
    val curriculum: List<CurriculumSubjectProgress> = emptyList(),
    val library: LibrarySummary? = null,
    val m9ParseWarningsCount: Int = 0,
    val timetable: Timetable? = null,
    val calendar: List<CalendarItem> = emptyList(),
)

internal fun safeMultiplyRupeesToPaise(rupees: Long): Long {
    val nonNeg = rupees.coerceAtLeast(0L)
    return if (nonNeg > Long.MAX_VALUE / 100L) Long.MAX_VALUE else nonNeg * 100L
}
