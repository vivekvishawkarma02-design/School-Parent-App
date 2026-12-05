package com.example.parent.data

import com.example.parent.model.AttendanceDay
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildProfile
import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.ExamResult
import com.example.parent.model.FeeDueItem
import com.example.parent.model.FeeReceipt
import com.example.parent.model.FeesSummary
import com.example.parent.model.NextEventKind
import com.example.parent.model.NoticeItem
import com.example.parent.model.SubjectMark
import com.example.parent.model.UpcomingEvent
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Defensive mapper from Firestore `organisations/{orgId}/childSummaries/{childKey}`
 * document maps to strongly typed ParentModels according to Parent Data Contract v1.
 *
 * All fields are treated as optional and safely bounded to prevent crashes or OOM on bad data.
 */
object ChildSummaryMapper {

    const val SUPPORTED_SCHEMA_VERSION = 1
    const val MAX_RECEIPTS = 12
    const val MAX_RESULTS = 6
    const val MAX_NOTICES = 20
    const val MAX_DIARY = 20

    sealed interface MapResult {
        data class Success(val summary: ChildSummary) : MapResult
        data object RequiresAppUpdate : MapResult
        data object HiddenExpiredLeft : MapResult
    }

    fun mapDocument(
        snapshot: DocumentSnapshot,
        nowMs: Long = System.currentTimeMillis(),
    ): MapResult {
        return map(
            data = snapshot.data.orEmpty(),
            documentId = snapshot.id,
            nowMs = nowMs,
        )
    }

    fun map(
        data: Map<String, Any?>,
        documentId: String = "",
        nowMs: Long = System.currentTimeMillis(),
    ): MapResult {
        val schemaVersion = asInt(data["schemaVersion"], default = SUPPORTED_SCHEMA_VERSION)
        if (schemaVersion > SUPPORTED_SCHEMA_VERSION) {
            return MapResult.RequiresAppUpdate
        }

        val statusStr = asString(data["status"], default = "ACTIVE").trim().uppercase(Locale.US)
        val status = if (statusStr == "LEFT") {
            ChildEnrollmentStatus.LEFT
        } else {
            ChildEnrollmentStatus.ACTIVE
        }
        val leftDateMs = asLongOrNull(data["leftDateMs"])
        val readOnlyUntilMs = asLongOrNull(data["readOnlyUntilMs"])

        if (status == ChildEnrollmentStatus.LEFT &&
            readOnlyUntilMs != null &&
            readOnlyUntilMs > 0L &&
            nowMs > readOnlyUntilMs
        ) {
            return MapResult.HiddenExpiredLeft
        }

        val orgId = asString(data["orgId"])
        val childKey = asString(data["childKey"]).ifBlank { documentId.ifBlank { "child_unknown" } }
        val session = asString(data["session"])
        val schoolDisplayName = asString(data["schoolDisplayName"])
        val updatedAtMs = asLongOrNull(data["updatedAtMs"]) ?: 0L

        val childMap = asMap(data["child"])
        val childName = asString(childMap["name"])
        val className = asString(childMap["className"])
        val section = asString(childMap["section"])
        val rollNo = asString(childMap["rollNo"])
        val admissionNo = asString(childMap["admissionNo"])

        val profile = ChildProfile(
            id = childKey,
            nameHi = childName,
            nameEn = childName,
            className = className,
            section = section,
            rollNumber = rollNo,
            schoolLabelHi = schoolDisplayName,
            schoolLabelEn = schoolDisplayName,
            isDemo = false,
            admissionNo = admissionNo,
            orgId = orgId,
            session = session,
            status = status,
            leftDateMs = leftDateMs,
            leftDateLabel = leftDateMs?.let { formatDateMs(it) } ?: "",
            readOnlyUntilMs = readOnlyUntilMs,
            updatedAtMs = updatedAtMs,
            schemaVersion = schemaVersion,
        )

        val attendanceMap = asMap(data["attendance"])
        val monthlyAttendance = mapAttendanceMonths(childKey, attendanceMap)
        val latestAttendance = monthlyAttendance.entries
            .maxByOrNull { it.key }
            ?.value
            ?: emptyAttendanceSummary(childKey, currentMonthKey(), attendanceMap)

        val feesSummary = mapFees(childKey, asMap(data["fees"]))
        val resultsList = mapResults(asMapList(data["results"], MAX_RESULTS))
        val noticesList = mapNotices(asMapList(data["notices"], MAX_NOTICES))
        val diaryList = mapDiary(asMapList(data["diary"], MAX_DIARY))
        val upcomingEvent = mapNextEvent(asMap(data["nextEvent"]))

        return MapResult.Success(
            ChildSummary(
                child = profile,
                attendanceSummary = latestAttendance,
                feesSummary = feesSummary,
                latestNotices = noticesList,
                results = resultsList,
                upcomingEvent = upcomingEvent,
                monthlyAttendance = monthlyAttendance,
                diaryEntries = diaryList,
            ),
        )
    }

    private fun mapAttendanceMonths(
        childId: String,
        attendanceMap: Map<String, Any?>,
    ): Map<String, AttendanceSummary> {
        val rawMonths = asMap(attendanceMap["months"])
        if (rawMonths.isEmpty()) return emptyMap()

        val overallPercent = asInt(attendanceMap["percent"], default = -1)
        val sortedKeys = rawMonths.keys.sorted()
        val latestKey = sortedKeys.lastOrNull()

        val result = LinkedHashMap<String, AttendanceSummary>(sortedKeys.size)
        for (monthKey in sortedKeys) {
            val dayString = asString(rawMonths[monthKey])
            val days = dayString.mapIndexed { idx, rawChar ->
                val status = when (rawChar.uppercaseChar()) {
                    'P' -> AttendanceStatus.PRESENT
                    'A' -> AttendanceStatus.ABSENT
                    'L' -> AttendanceStatus.LEAVE
                    'H' -> AttendanceStatus.HOLIDAY
                    else -> AttendanceStatus.NO_DATA
                }
                AttendanceDay(dayOfMonth = idx + 1, status = status)
            }
            val present = days.count { it.status == AttendanceStatus.PRESENT }
            val absent = days.count { it.status == AttendanceStatus.ABSENT }
            val leave = days.count { it.status == AttendanceStatus.LEAVE }
            val holiday = days.count { it.status == AttendanceStatus.HOLIDAY }
            val noData = days.count { it.status == AttendanceStatus.NO_DATA }
            val working = present + absent + leave
            val computedPct = if (working > 0) ((present * 100.0) / working).toInt() else 0
            val finalPct = if (monthKey == latestKey && overallPercent in 0..100) {
                overallPercent
            } else {
                computedPct
            }
            val todayStatus = days.lastOrNull { it.status != AttendanceStatus.NO_DATA }?.status
                ?: AttendanceStatus.NO_DATA
            val (labelHi, labelEn) = formatMonthLabels(monthKey)

            result[monthKey] = AttendanceSummary(
                childId = childId,
                monthKey = monthKey,
                monthLabelHi = labelHi,
                monthLabelEn = labelEn,
                todayStatus = todayStatus,
                presentCount = present,
                absentCount = absent,
                leaveCount = leave,
                holidayCount = holiday,
                percentage = finalPct,
                firstDayOffset = computeFirstDayOffset(monthKey),
                days = days,
                noDataCount = noData,
            )
        }
        return result
    }

    private fun emptyAttendanceSummary(
        childId: String,
        monthKey: String,
        attendanceMap: Map<String, Any?>,
    ): AttendanceSummary {
        val (labelHi, labelEn) = formatMonthLabels(monthKey)
        return AttendanceSummary(
            childId = childId,
            monthKey = monthKey,
            monthLabelHi = labelHi,
            monthLabelEn = labelEn,
            todayStatus = AttendanceStatus.NO_DATA,
            presentCount = asInt(attendanceMap["presentDays"], 0).coerceAtLeast(0),
            absentCount = asInt(attendanceMap["absentDays"], 0).coerceAtLeast(0),
            leaveCount = asInt(attendanceMap["leaveDays"], 0).coerceAtLeast(0),
            holidayCount = 0,
            percentage = asInt(attendanceMap["percent"], 0).coerceIn(0, 100),
            firstDayOffset = computeFirstDayOffset(monthKey),
            days = emptyList(),
            noDataCount = 0,
        )
    }

    private fun mapFees(childId: String, feesMap: Map<String, Any?>): FeesSummary {
        val totalDue = asInt(feesMap["totalDue"], default = 0).coerceAtLeast(0)
        val dueItems = asMapList(feesMap["dueItems"], maxSize = 20).map { item ->
            val dueMs = asLongOrNull(item["dueDateMs"])
            FeeDueItem(
                label = asString(item["label"]),
                amountInr = asInt(item["amount"], 0).coerceAtLeast(0),
                dueDateLabel = dueMs?.let { formatDateMs(it) } ?: "—",
            )
        }
        val receipts = asMapList(feesMap["receipts"], MAX_RECEIPTS).mapIndexed { idx, item ->
            val dateMs = asLongOrNull(item["dateMs"])
            val mode = asString(item["mode"])
            val forMonths = asString(item["forMonths"])
            val receiptNo = asString(item["receiptNo"]).ifBlank { "REC-${idx + 1}" }
            val titleText = forMonths.ifBlank { receiptNo }
            FeeReceipt(
                receiptId = receiptNo,
                titleHi = titleText,
                titleEn = titleText,
                amountInr = asInt(item["amount"], 0).coerceAtLeast(0),
                dateLabel = dateMs?.let { formatDateMs(it) } ?: "—",
                paymentModeHi = mode,
                paymentModeEn = mode,
                isPaid = true,
                forMonths = forMonths,
            )
        }
        val paidTotal = receipts.sumOf { it.amountInr }
        val earliestDue = dueItems.firstOrNull { it.dueDateLabel != "—" }?.dueDateLabel ?: "—"
        return FeesSummary(
            childId = childId,
            pendingAmountInr = totalDue,
            paidTotalInr = paidTotal,
            dueDateLabel = earliestDue,
            receipts = receipts,
            dueItems = dueItems,
        )
    }

    private fun mapResults(rawResults: List<Map<String, Any?>>): List<ExamResult> {
        return rawResults.mapIndexed { idx, item ->
            val examName = asString(item["examName"])
            val dateMs = asLongOrNull(item["dateMs"])
            val totalObtained = asInt(item["totalObtained"], 0).coerceAtLeast(0)
            val totalMax = asInt(item["totalMax"], 0).coerceAtLeast(0)
            val percent = asDouble(item["percent"], 0.0).coerceIn(0.0, 100.0)
            val grade = asString(item["grade"])
            val subjects = asMapList(item["subjects"], maxSize = 25).map { subj ->
                val subjName = asString(subj["name"])
                SubjectMark(
                    subjectHi = subjName,
                    subjectEn = subjName,
                    obtained = asInt(subj["obtained"], 0).coerceAtLeast(0),
                    maxMarks = asInt(subj["max"], 0).coerceAtLeast(0),
                    grade = asString(subj["grade"]),
                )
            }
            ExamResult(
                resultId = "res_$idx",
                examNameHi = examName,
                examNameEn = examName,
                termLabel = dateMs?.let { formatDateMs(it) } ?: "",
                grade = grade,
                percentage = percent,
                remarksHi = "",
                remarksEn = "",
                subjects = subjects,
                totalObtained = totalObtained,
                totalMax = totalMax,
            )
        }
    }

    private fun mapNotices(rawNotices: List<Map<String, Any?>>): List<NoticeItem> {
        return rawNotices.mapIndexed { idx, item ->
            val id = asString(item["id"]).ifBlank { "notice_$idx" }
            val title = asString(item["title"])
            val body = asString(item["body"])
            val dateMs = asLongOrNull(item["dateMs"])
            val kind = asString(item["kind"])
            val kindUpper = kind.uppercase(Locale.US)
            NoticeItem(
                id = id,
                titleHi = title,
                titleEn = title,
                bodyHi = body,
                bodyEn = body,
                dateLabel = dateMs?.let { formatDateMs(it) } ?: "—",
                isImportant = kindUpper == "IMPORTANT" || kindUpper == "URGENT" || kindUpper == "EXAM",
                categoryHi = kind,
                categoryEn = kind,
                kind = kind,
            )
        }
    }

    private fun mapDiary(rawDiary: List<Map<String, Any?>>): List<DiaryEntry> {
        return rawDiary.mapIndexed { idx, item ->
            val id = asString(item["id"]).ifBlank { "diary_$idx" }
            val subject = asString(item["subject"])
            val text = asString(item["text"])
            val dateMs = asLongOrNull(item["dateMs"])
            val dateStr = dateMs?.let { formatDateMs(it) } ?: "—"
            DiaryEntry(
                id = id,
                subjectHi = subject,
                subjectEn = subject,
                titleHi = subject.ifBlank { text.take(40) },
                titleEn = subject.ifBlank { text.take(40) },
                descriptionHi = text,
                descriptionEn = text,
                assignedDate = dateStr,
                dueDate = dateStr,
            )
        }
    }

    private fun mapNextEvent(eventMap: Map<String, Any?>): UpcomingEvent {
        if (eventMap.isEmpty()) {
            return UpcomingEvent(
                titleHi = "",
                titleEn = "",
                dateLabel = "",
                subtitleHi = "",
                subtitleEn = "",
                kind = NextEventKind.EVENT,
            )
        }
        val title = asString(eventMap["title"])
        val dateMs = asLongOrNull(eventMap["dateMs"])
        val kindStr = asString(eventMap["kind"]).trim().uppercase(Locale.US)
        val kind = when (kindStr) {
            "EXAM" -> NextEventKind.EXAM
            "PTM" -> NextEventKind.PTM
            else -> NextEventKind.EVENT
        }
        return UpcomingEvent(
            titleHi = title,
            titleEn = title,
            dateLabel = dateMs?.let { formatDateMs(it) } ?: "",
            subtitleHi = kindStr,
            subtitleEn = kindStr,
            kind = kind,
        )
    }

    private fun asString(value: Any?, default: String = ""): String {
        return when (value) {
            is String -> value
            is Number -> value.toString()
            is Boolean -> value.toString()
            else -> default
        }
    }

    private fun asInt(value: Any?, default: Int = 0): Int {
        return when (value) {
            is Int -> value
            is Long -> value.toInt()
            is Double -> value.toInt()
            is Float -> value.toInt()
            is Number -> value.toInt()
            is String -> value.trim().toIntOrNull() ?: default
            else -> default
        }
    }

    private fun asDouble(value: Any?, default: Double = 0.0): Double {
        return when (value) {
            is Double -> value
            is Float -> value.toDouble()
            is Number -> value.toDouble()
            is String -> value.trim().toDoubleOrNull() ?: default
            else -> default
        }
    }

    private fun asLongOrNull(value: Any?): Long? {
        return when (value) {
            is Long -> value
            is Int -> value.toLong()
            is Number -> value.toLong()
            is Timestamp -> value.toDate().time
            is Date -> value.time
            is String -> value.trim().toLongOrNull()
            else -> null
        }
    }

    private fun asMap(value: Any?): Map<String, Any?> {
        if (value !is Map<*, *>) return emptyMap()
        val result = LinkedHashMap<String, Any?>(value.size)
        for ((k, v) in value) {
            if (k is String) {
                result[k] = v
            }
        }
        return result
    }

    private fun asMapList(value: Any?, maxSize: Int): List<Map<String, Any?>> {
        if (value !is List<*> || maxSize <= 0) return emptyList()
        val result = ArrayList<Map<String, Any?>>(minOf(value.size, maxSize))
        for (item in value) {
            if (result.size >= maxSize) break
            if (item is Map<*, *>) {
                result.add(asMap(item))
            }
        }
        return result
    }

    private fun formatDateMs(ms: Long): String {
        val formatter = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return formatter.format(Date(ms))
    }

    private fun currentMonthKey(): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    private fun computeFirstDayOffset(monthKey: String): Int {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return 0
        val month = parts.getOrNull(1)?.toIntOrNull() ?: return 0
        if (month !in 1..12) return 0
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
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

    private fun formatMonthLabels(monthKey: String): Pair<String, String> {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0) ?: return monthKey to monthKey
        val month = parts.getOrNull(1)?.toIntOrNull() ?: return monthKey to monthKey
        val hiMonths = listOf(
            "जनवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून",
            "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर",
        )
        val enMonths = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December",
        )
        if (month !in 1..12) return monthKey to monthKey
        return "${hiMonths[month - 1]} $year" to "${enMonths[month - 1]} $year"
    }
}
