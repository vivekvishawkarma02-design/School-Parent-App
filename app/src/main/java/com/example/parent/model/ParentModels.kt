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
    val session: String = "",
    val status: ChildEnrollmentStatus = ChildEnrollmentStatus.ACTIVE,
    val leftDateMs: Long? = null,
    val leftDateLabel: String = "",
    val readOnlyUntilMs: Long? = null,
    val updatedAtMs: Long = 0L,
    val schemaVersion: Int = 1,
) {
    fun displayName(isHindi: Boolean): String = if (isHindi) nameHi else nameEn
    fun displaySchool(isHindi: Boolean): String = if (isHindi) schoolLabelHi else schoolLabelEn
}

data class AttendanceDay(
    val dayOfMonth: Int,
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
) {
    fun displayMonth(isHindi: Boolean): String = if (isHindi) monthLabelHi else monthLabelEn
}

data class FeeDueItem(
    val label: String,
    val amountInr: Int,
    val dueDateLabel: String = "—",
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
)

data class FeesSummary(
    val childId: String,
    val pendingAmountInr: Int,
    val paidTotalInr: Int,
    val dueDateLabel: String,
    val receipts: List<FeeReceipt>,
    val dueItems: List<FeeDueItem> = emptyList(),
)

data class SubjectMark(
    val subjectHi: String,
    val subjectEn: String,
    val obtained: Int,
    val maxMarks: Int,
    val grade: String = "",
)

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
    val totalObtained: Int = 0,
    val totalMax: Int = 0,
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
)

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
)

data class UpcomingEvent(
    val titleHi: String,
    val titleEn: String,
    val dateLabel: String,
    val subtitleHi: String,
    val subtitleEn: String,
    val kind: NextEventKind = NextEventKind.EVENT,
)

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
)
