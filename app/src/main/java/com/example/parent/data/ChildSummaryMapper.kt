package com.example.parent.data

import com.example.parent.model.AttendanceDay
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildProfile
import com.example.parent.model.ChildSummary
import com.example.parent.model.CurriculumSubjectProgress
import com.example.parent.model.DiaryEntry
import com.example.parent.model.DiaryKind
import com.example.parent.model.ExamResult
import com.example.parent.model.FeeDueItem
import com.example.parent.model.FeeInstallment
import com.example.parent.model.FeeReceipt
import com.example.parent.model.FeesSummary
import com.example.parent.model.LibraryLoanItem
import com.example.parent.model.LibrarySummary
import com.example.parent.model.NextEventKind
import com.example.parent.model.NoticeItem
import com.example.parent.model.RecentAttendanceDay
import com.example.parent.model.SubjectMark
import com.example.parent.model.TransportInfo
import com.example.parent.model.UpcomingEvent
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Defensive mapper from Firestore `organisations/{orgId}/childSummaries/{childKey}`
 * document maps to strongly typed ParentModels according to Parent Data Contract v1 (schemaVersion 1).
 *
 * All content fields are treated as optional and safely bounded to prevent crashes or OOM on bad data.
 * Missing or invalid `status` hides the document defensively instead of assuming enrollment.
 */
object ChildSummaryMapper {

    const val SUPPORTED_SCHEMA_VERSION = 1
    const val MAX_RECEIPTS = 12
    const val MAX_LAST_RECEIPTS = 10
    const val MAX_RESULTS = 5
    const val MAX_NOTICES = 10
    const val MAX_DIARY = 60
    const val MAX_CURRICULUM = 12
    const val MAX_LIBRARY_LOANS = 5

    sealed interface MapResult {
        data class Success(val summary: ChildSummary) : MapResult
        data object RequiresAppUpdate : MapResult
        data object HiddenMissingStatus : MapResult
        data object HiddenExpiredLeft : MapResult
    }

    fun mapDocument(
        snapshot: DocumentSnapshot,
        nowMs: Long = System.currentTimeMillis(),
    ): MapResult {
        return map(
            data = snapshot.data.orEmpty(),
            documentId = snapshot.id,
            documentPath = snapshot.reference.path,
            nowMs = nowMs,
        )
    }

    fun map(
        data: Map<String, Any?>,
        documentId: String = "",
        documentPath: String = "",
        nowMs: Long = System.currentTimeMillis(),
    ): MapResult {
        val schemaVersion = asInt(data["schemaVersion"], default = SUPPORTED_SCHEMA_VERSION)
        if (schemaVersion > SUPPORTED_SCHEMA_VERSION) {
            return MapResult.RequiresAppUpdate
        }

        val rawStatus = (data["status"] as? String)?.trim()?.uppercase(Locale.US).orEmpty()
        val status = when (rawStatus) {
            "ACTIVE" -> ChildEnrollmentStatus.ACTIVE
            "LEFT" -> ChildEnrollmentStatus.LEFT
            else -> return MapResult.HiddenMissingStatus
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

        val orgId = asString(data["orgId"]).trim()
            .ifBlank { extractOrgIdFromPath(documentPath) }
        val schoolId = asString(data["schoolId"]).trim().ifBlank { orgId }
        val childKey = asString(data["childKey"]).trim().ifBlank {
            documentId.trim().ifBlank { "child_unknown" }
        }
        val resolvedPath = documentPath.trim().ifBlank {
            if (orgId.isNotBlank() && childKey != "child_unknown") {
                "organisations/$orgId/childSummaries/$childKey"
            } else {
                ""
            }
        }
        val session = asString(data["session"]).trim()
        val schoolDisplayName = asString(data["schoolDisplayName"]).trim()
        val updatedAtMs = asLongOrNull(data["updatedAtMs"]) ?: 0L
        val publishedAtMs = asLongOrNull(data["publishedAtMs"])?.takeIf { it > 0L }
        val summaryHash = asString(data["summaryHash"]).trim()
        val lastLinkCode = asString(data["lastLinkCode"]).trim()
        val truncated = (data["truncated"] as? Boolean) ?: false

        // Contract v1 places student identity fields at top level; keep nested `child` map as fallback
        val childMap = asMap(data["child"])
        val childName = asString(data["childName"]).ifBlank { asString(childMap["name"]) }.trim()
        val className = asString(data["className"]).ifBlank { asString(childMap["className"]) }.trim()
        val section = asString(data["section"]).ifBlank { asString(childMap["section"]) }.trim()
        val rollNo = formatRollNo(data["rollNo"] ?: childMap["rollNo"])
        val admissionNo = asString(data["admissionNo"]).ifBlank { asString(childMap["admissionNo"]) }.trim()
        val photoUrl = asString(data["photoUrl"]).ifBlank { asString(childMap["photoUrl"]) }
            .trim()
            .takeIf { url -> url.startsWith("https://") }

        val blocksMap = asMap(data["blocks"])
        val attendanceRaw = data["attendance"] ?: blocksMap["attendance"]
        val feesRaw = data["fees"] ?: blocksMap["fees"]
        val resultsRaw = data["results"] ?: blocksMap["results"]
        val noticesRaw = data["notices"] ?: blocksMap["notices"]
        val diaryRaw = data["diary"] ?: blocksMap["diary"]
        val nextEventRaw = data["nextEvent"] ?: blocksMap["nextEvent"]
        val transportRaw = data["transport"] ?: blocksMap["transport"] ?: childMap["transport"]
        val curriculumRaw = data["curriculum"] ?: blocksMap["curriculum"]
        val libraryRaw = data["library"] ?: blocksMap["library"]
        val timetableRaw = data["timetable"] ?: blocksMap["timetable"]
        val calendarRaw = data["calendar"] ?: blocksMap["calendar"]

        val transport = mapTransport(asMap(transportRaw))
        val effectiveLeftBannerDateMs = readOnlyUntilMs?.takeIf { it > 0L } ?: leftDateMs?.takeIf { it > 0L }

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
            schoolId = schoolId,
            photoUrl = photoUrl,
            documentPath = resolvedPath,
            transport = transport,
            truncated = truncated,
            session = session,
            status = status,
            leftDateMs = leftDateMs,
            leftDateLabel = effectiveLeftBannerDateMs?.let { formatDateMs(it) } ?: "",
            readOnlyUntilMs = readOnlyUntilMs,
            updatedAtMs = updatedAtMs,
            publishedAtMs = publishedAtMs,
            schemaVersion = schemaVersion,
            summaryHash = summaryHash,
            lastLinkCode = lastLinkCode,
        )

        val attendanceMap = asMap(attendanceRaw)
        val parsedRecentDays = mapRecentAttendanceDays(attendanceMap["recentDays"])
        val monthlyAttendance = mapAttendanceMonths(childKey, attendanceMap, parsedRecentDays)
        val latestAttendance = monthlyAttendance.entries
            .maxByOrNull { it.key }
            ?.value
            ?: mapAttendance30dSummary(childKey, attendanceMap, parsedRecentDays, nowMs = nowMs)

        val feesSummary = mapFees(childKey, asMap(feesRaw))
        val resultsList = mapResults(asMapList(resultsRaw, MAX_RESULTS))
        val noticesList = mapNotices(asMapList(noticesRaw, MAX_NOTICES))
        val diaryList = mapDiary(asMapList(diaryRaw, MAX_DIARY))
        val upcomingEvent = mapNextEvent(asMap(nextEventRaw))
        val (curriculumList, curriculumWarnings) = mapCurriculum(curriculumRaw)
        val (librarySummary, libraryWarnings) = mapLibrary(libraryRaw)
        val (timetableData, timetableWarnings) = TimetableCalendarMapper.mapTimetable(timetableRaw)
        val (calendarItems, calendarWarnings) = TimetableCalendarMapper.mapCalendar(calendarRaw)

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
                curriculum = curriculumList,
                library = librarySummary,
                m9ParseWarningsCount = curriculumWarnings + libraryWarnings +
                    timetableWarnings + calendarWarnings,
                timetable = timetableData,
                calendar = calendarItems,
            ),
        )
    }

    private fun extractOrgIdFromPath(documentPath: String): String {
        val parts = documentPath.trim().split("/")
        return if (parts.size >= 4 && parts[0] == "organisations") parts[1].trim() else ""
    }

    private fun formatRollNo(raw: Any?): String {
        return when (raw) {
            is Number -> raw.toInt().let { if (it > 0) it.toString() else "" }
            is String -> {
                val trimmed = raw.trim()
                val num = trimmed.toIntOrNull()
                if (num != null && num <= 0) "" else trimmed
            }
            else -> ""
        }
    }

    private fun mapTransport(transportMap: Map<String, Any?>): TransportInfo? {
        if (transportMap.isEmpty()) return null
        val busName = asString(transportMap["busName"])
            .ifBlank { asString(transportMap["routeName"]) }
            .ifBlank { asString(transportMap["bus"]) }
            .trim()
        val busNumber = asString(transportMap["busNumber"])
            .ifBlank { asString(transportMap["vehicleNo"]) }
            .ifBlank { asString(transportMap["busNo"]) }
            .trim()
        val stopName = asString(transportMap["stopName"])
            .ifBlank { asString(transportMap["stop"]) }
            .ifBlank { asString(transportMap["pickupStop"]) }
            .trim()
        val pickupTime = asString(transportMap["pickupTime"])
            .ifBlank { asString(transportMap["time"]) }
            .trim()
        val busKey = asString(transportMap["busKey"]).trim()
        val stopId = asString(transportMap["stopId"]).trim()
        val pickupOrder = asLongOrNull(transportMap["pickupOrder"])
            ?.takeIf { it in 1L..200L }
            ?.toInt()
        val dropOrder = asLongOrNull(transportMap["dropOrder"])
            ?.takeIf { it in 1L..200L }
            ?.toInt()
        val rawShift = asString(transportMap["shift"]).trim().uppercase(Locale.US)
        val shift = when (rawShift) {
            "MORNING", "EVENING", "BOTH" -> rawShift
            else -> ""
        }
        val dropTime = asString(transportMap["dropTime"]).trim()
        if (busName.isBlank() &&
            busNumber.isBlank() &&
            stopName.isBlank() &&
            pickupTime.isBlank() &&
            busKey.isBlank() &&
            stopId.isBlank() &&
            dropTime.isBlank()
        ) {
            return null
        }
        return TransportInfo(
            busName = busName,
            busNumber = busNumber,
            stopName = stopName,
            pickupTime = pickupTime,
            busKey = busKey,
            stopId = stopId,
            pickupOrder = pickupOrder,
            dropOrder = dropOrder,
            shift = shift,
            dropTime = dropTime,
        )
    }

    private fun mapAttendanceCode(rawCode: String): AttendanceStatus {
        return when (rawCode.trim().uppercase(Locale.US)) {
            "P", "PRESENT" -> AttendanceStatus.PRESENT
            "A", "ABSENT" -> AttendanceStatus.ABSENT
            "L", "LEAVE" -> AttendanceStatus.LEAVE
            "H", "HOLIDAY" -> AttendanceStatus.HOLIDAY
            else -> AttendanceStatus.NO_DATA
        }
    }

    private fun mapRecentAttendanceDays(rawList: Any?): List<RecentAttendanceDay> {
        return asMapList(rawList, maxSize = 31).mapNotNull { item ->
            val date = asString(item["date"]).trim()
                .ifBlank { asLongOrNull(item["dateMs"])?.let { formatDateMs(it) }.orEmpty() }
            val rawStatus = asString(item["status"]).trim().uppercase(Locale.US).take(8)
            if (date.isBlank() && rawStatus.isBlank()) {
                null
            } else {
                RecentAttendanceDay(
                    date = date,
                    rawStatus = rawStatus,
                    status = mapAttendanceCode(rawStatus),
                )
            }
        }
    }

    private fun mapAttendanceMonths(
        childId: String,
        attendanceMap: Map<String, Any?>,
        recentDays: List<RecentAttendanceDay>,
    ): Map<String, AttendanceSummary> {
        val rawMonths = asMap(attendanceMap["months"])
        if (rawMonths.isEmpty()) return emptyMap()

        val overallPercent = asInt(attendanceMap["percent"], default = -1)
        val totalDays30d = asInt(attendanceMap["totalDays30d"], default = 0).coerceAtLeast(0)
        val lastMarkedDate = asString(attendanceMap["lastMarkedDate"]).trim()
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
            val computedPct = if (working > 0) ((present * 100.0) / working).toInt().coerceIn(0, 100) else 0
            val finalPct = if (monthKey == latestKey && overallPercent in 0..100) {
                overallPercent
            } else {
                computedPct
            }
            val todayStatus = days.lastOrNull { it.status != AttendanceStatus.NO_DATA }?.status
                ?: if (monthKey == latestKey) {
                    recentDays.lastOrNull()?.status ?: AttendanceStatus.NO_DATA
                } else {
                    AttendanceStatus.NO_DATA
                }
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
                totalDays30d = if (monthKey == latestKey) totalDays30d else 0,
                lastMarkedDate = if (monthKey == latestKey) lastMarkedDate else "",
                recentDays = if (monthKey == latestKey) recentDays else emptyList(),
            )
        }
        return result
    }

    private fun mapAttendance30dSummary(
        childId: String,
        attendanceMap: Map<String, Any?>,
        recentDays: List<RecentAttendanceDay>,
        nowMs: Long,
    ): AttendanceSummary {
        val present = asInt(
            attendanceMap["present"] ?: attendanceMap["present30d"] ?: attendanceMap["presentDays"],
            default = 0,
        ).coerceAtLeast(0)
        val absent = asInt(
            attendanceMap["absent"] ?: attendanceMap["absent30d"] ?: attendanceMap["absentDays"],
            default = 0,
        ).coerceAtLeast(0)
        val leave = asInt(
            attendanceMap["leave"] ?: attendanceMap["leave30d"] ?: attendanceMap["leaveDays"],
            default = 0,
        ).coerceAtLeast(0)
        val explicitHoliday = asInt(
            attendanceMap["holiday"] ?: attendanceMap["holidayDays"],
            default = 0,
        ).coerceAtLeast(0)
        val totalDays30d = asInt(attendanceMap["totalDays30d"], default = 0).coerceAtLeast(0)
        val lastMarkedDate = asString(attendanceMap["lastMarkedDate"]).trim()
        val monthIso = asString(attendanceMap["monthIso"]).trim()
            .takeIf { Regex("""^\d{4}-\d{2}$""").matches(it) }

        val monthKey = monthIso ?: extractMonthKeyFromDate(lastMarkedDate) ?: currentMonthKey(nowMs)
        val (labelHi, labelEn) = formatMonthLabels(monthKey)

        val working = present + absent + leave
        val denom = if (working > 0) working else totalDays30d
        val explicitPercent = asInt(attendanceMap["percent"], default = -1)
        val computedPct = if (denom > 0) ((present * 100.0) / denom).toInt().coerceIn(0, 100) else 0
        val finalPct = if (explicitPercent in 0..100) explicitPercent else computedPct
        val todayStatus = recentDays.lastOrNull()?.status ?: AttendanceStatus.NO_DATA
        val holidayCount = when {
            explicitHoliday > 0 -> explicitHoliday
            totalDays30d > 0 -> (totalDays30d - working).coerceAtLeast(0)
            else -> 0
        }

        return AttendanceSummary(
            childId = childId,
            monthKey = monthKey,
            monthLabelHi = labelHi,
            monthLabelEn = labelEn,
            todayStatus = todayStatus,
            presentCount = present,
            absentCount = absent,
            leaveCount = leave,
            holidayCount = holidayCount,
            percentage = finalPct,
            firstDayOffset = computeFirstDayOffset(monthKey),
            days = emptyList(),
            noDataCount = 0,
            totalDays30d = totalDays30d,
            lastMarkedDate = lastMarkedDate,
            recentDays = recentDays,
        )
    }

    private fun extractMonthKeyFromDate(dateStr: String): String? {
        val match = Regex("""^(\d{4})-(\d{2})-\d{2}.*""").matchEntire(dateStr.trim()) ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        if (month !in 1..12) return null
        return "${match.groupValues[1]}-${match.groupValues[2]}"
    }

    private fun mapFees(childId: String, feesMap: Map<String, Any?>): FeesSummary {
        // Real contract v1 uses whole rupees in `fees.totalDue` and `lastReceipts[].amount`;
        // every `*Paise` field is already integer paise. Use BigDecimal HALF_UP + saturated Long math.
        val realDuePaise = asRupeesToPaiseOrNull(feesMap["totalDue"])
        val duePaiseExplicit = asLongOrNull(feesMap["totalDuePaise"])?.coerceAtLeast(0L)
        val totalDuePaise = realDuePaise ?: duePaiseExplicit ?: 0L

        val paidPaiseExplicit = asLongOrNull(feesMap["totalPaidPaise"])?.coerceAtLeast(0L)
        val legacyPaidPaise = asRupeesToPaiseOrNull(feesMap["totalPaid"])

        val dueItems = asMapList(feesMap["dueItems"], maxSize = 20).map { item ->
            val dueDateStr = asString(item["dueDate"]).trim()
                .ifBlank { asLongOrNull(item["dueDateMs"])?.let { formatDateMs(it) }.orEmpty() }
                .ifBlank { "—" }
            val itemPaise = asLongOrNull(item["amountPaise"])?.coerceAtLeast(0L)
                ?: asRupeesToPaiseOrNull(item["amount"])
                ?: 0L
            FeeDueItem(
                label = asString(item["label"]),
                amountInr = (itemPaise / 100L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
                dueDateLabel = dueDateStr,
                amountPaise = itemPaise,
            )
        }

        val hasRealReceiptsKey = feesMap.containsKey("lastReceipts")
        val rawReceipts = if (hasRealReceiptsKey) {
            asMapList(feesMap["lastReceipts"], MAX_LAST_RECEIPTS)
        } else {
            asMapList(feesMap["receipts"], MAX_RECEIPTS)
        }
        val receipts = rawReceipts.mapIndexed { idx, item ->
            val dateLabel = asString(item["date"]).trim()
                .ifBlank { asLongOrNull(item["dateMs"])?.let { formatDateMs(it) }.orEmpty() }
                .ifBlank { "—" }
            val mode = asString(item["mode"]).trim()
            val forMonths = asString(item["forMonths"]).trim()
            val receiptNo = asString(item["receiptNo"]).trim().ifBlank { "REC-${idx + 1}" }
            val titleText = forMonths.ifBlank { receiptNo }
            val receiptPaise = asRupeesToPaiseOrNull(item["amount"])
                ?: asLongOrNull(item["amountPaise"])?.coerceAtLeast(0L)
                ?: 0L
            FeeReceipt(
                receiptId = receiptNo,
                titleHi = titleText,
                titleEn = titleText,
                amountInr = (receiptPaise / 100L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
                dateLabel = dateLabel,
                paymentModeHi = mode,
                paymentModeEn = mode,
                isPaid = true,
                forMonths = forMonths,
                amountPaise = receiptPaise,
            )
        }

        val installments = asMapList(feesMap["installments"], maxSize = 24).mapNotNull { item ->
            val instDueDate = asString(item["dueDate"]).trim()
                .ifBlank { asLongOrNull(item["dueDateMs"])?.let { formatDateMs(it) }.orEmpty() }
            val amountPaise = asLongOrNull(item["amountPaise"])?.coerceAtLeast(0L) ?: 0L
            val paid = (item["paid"] as? Boolean) ?: false
            val label = asString(item["label"]).trim()
            if (instDueDate.isBlank() && amountPaise == 0L && label.isBlank()) {
                null
            } else {
                FeeInstallment(
                    dueDate = instDueDate.ifBlank { "—" },
                    amountPaise = amountPaise,
                    paid = paid,
                    label = label,
                )
            }
        }
        val policyNote = (feesMap["policyNote"] as? String)?.trim().orEmpty()

        val hasExplicitPaid = paidPaiseExplicit != null || legacyPaidPaise != null
        val useLegacyReceiptsFallbackTotal = !hasRealReceiptsKey && receipts.isNotEmpty()
        val hasPaidTotal = hasExplicitPaid || useLegacyReceiptsFallbackTotal
        val totalPaidPaise = paidPaiseExplicit
            ?: legacyPaidPaise
            ?: if (useLegacyReceiptsFallbackTotal) {
                receipts.fold(0L) { acc, r -> safeAddNonNeg(acc, r.amountPaise) }
            } else {
                0L
            }

        val pendingMonths = (feesMap["pendingMonths"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
            ?.take(24)
            .orEmpty()
        val lateFinePaise = asLongOrNull(feesMap["lateFinePaise"])?.coerceAtLeast(0L) ?: 0L
        val nextInstallmentDueDate = asString(feesMap["nextInstallmentDueDate"]).trim()
        val nextInstallmentAmountPaise = asLongOrNull(feesMap["nextInstallmentAmountPaise"])
            ?.coerceAtLeast(0L) ?: 0L

        val nextDueDate = asString(feesMap["nextDueDate"]).trim()
            .ifBlank { nextInstallmentDueDate }
            .ifBlank { asLongOrNull(feesMap["dueDateMs"])?.let { formatDateMs(it) }.orEmpty() }
            .ifBlank { dueItems.firstOrNull { it.dueDateLabel != "—" }?.dueDateLabel.orEmpty() }
            .ifBlank { "—" }

        val lastReceiptNo = asString(feesMap["lastReceiptNo"]).trim()

        return FeesSummary(
            childId = childId,
            pendingAmountInr = (totalDuePaise / 100L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
            paidTotalInr = (totalPaidPaise / 100L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
            dueDateLabel = nextDueDate,
            receipts = receipts,
            dueItems = dueItems,
            totalDuePaise = totalDuePaise,
            totalPaidPaise = totalPaidPaise,
            lastReceiptNo = lastReceiptNo,
            pendingMonths = pendingMonths,
            lateFinePaise = lateFinePaise,
            nextInstallmentDueDate = nextInstallmentDueDate,
            nextInstallmentAmountPaise = nextInstallmentAmountPaise,
            hasPaidTotal = hasPaidTotal,
            installments = installments,
            policyNote = policyNote,
        )
    }

    private fun mapResults(rawResults: List<Map<String, Any?>>): List<ExamResult> {
        return rawResults.mapIndexed { idx, item ->
            val examName = asString(item["examName"]).trim()
            val examDateStr = asString(item["date"]).trim()
                .ifBlank { asString(item["examDate"]).trim() }
                .ifBlank { asLongOrNull(item["dateMs"])?.let { formatDateMs(it) }.orEmpty() }
            val totalObtained = asDouble(item["totalObtained"], 0.0).coerceAtLeast(0.0)
            val totalMax = asInt(item["totalMax"], 0).coerceAtLeast(0)
            val rawPercentage = if (item.containsKey("percent")) {
                asDouble(item["percent"], 0.0)
            } else {
                asDouble(item["percentage"], 0.0)
            }
            val percent = ParentDisplayFormatters.safePercentage(rawPercentage)
            val grade = asString(item["grade"]).trim()
            val passed = item["passed"] as? Boolean
            val subjects = asMapList(item["subjects"], maxSize = 25).map { subj ->
                val subjName = asString(subj["name"])
                SubjectMark(
                    subjectHi = subjName,
                    subjectEn = subjName,
                    obtained = asDouble(subj["obtained"], 0.0).coerceAtLeast(0.0),
                    maxMarks = asInt(subj["max"], 0).coerceAtLeast(0),
                    grade = asString(subj["grade"]),
                )
            }
            ExamResult(
                resultId = "res_$idx",
                examNameHi = examName,
                examNameEn = examName,
                termLabel = examDateStr,
                grade = grade,
                percentage = percent,
                remarksHi = "",
                remarksEn = "",
                subjects = subjects,
                totalObtained = totalObtained,
                totalMax = totalMax,
                passed = passed,
            )
        }
    }

    private fun mapNotices(rawNotices: List<Map<String, Any?>>): List<NoticeItem> {
        val mapped = rawNotices.mapIndexed { idx, item ->
            val id = asString(item["id"]).ifBlank { "notice_$idx" }
            val title = asString(item["title"]).trim()
            val body = asString(item["shortBody"]).trim()
                .ifBlank { asString(item["body"]).trim() }
            val explicitDateMs = asLongOrNull(item["dateMs"])?.takeIf { it > 0L }
            val publishedAtMs = asLongOrNull(item["publishedAtMs"])?.takeIf { it > 0L } ?: explicitDateMs
            val dateLabel = asString(item["date"]).trim()
                .ifBlank { explicitDateMs?.let { formatDateMs(it) }.orEmpty() }
                .ifBlank { publishedAtMs?.let { formatDateMs(it) }.orEmpty() }
                .ifBlank { "—" }
            val category = asString(item["category"]).ifBlank { asString(item["kind"]) }.trim()
            val categoryUpper = category.uppercase(Locale.US)
            val pinned = (item["pinned"] as? Boolean) ?: false
            val sortKeyMs = publishedAtMs ?: parseDateLabelToMs(dateLabel) ?: Long.MIN_VALUE
            idx to (sortKeyMs to NoticeItem(
                id = id,
                titleHi = title,
                titleEn = title,
                bodyHi = body,
                bodyEn = body,
                dateLabel = dateLabel,
                isImportant = categoryUpper == "IMPORTANT" || categoryUpper == "URGENT" || categoryUpper == "EXAM",
                categoryHi = category,
                categoryEn = category,
                kind = category,
                pinned = pinned,
                publishedAtMs = publishedAtMs,
            ))
        }
        return mapped
            .sortedWith(
                compareByDescending<Pair<Int, Pair<Long, NoticeItem>>> { it.second.second.pinned }
                    .thenByDescending { it.second.first }
                    .thenBy { it.first },
            )
            .map { it.second.second }
    }

    private fun mapDiary(rawDiary: List<Map<String, Any?>>): List<DiaryEntry> {
        return rawDiary.mapIndexed { idx, item ->
            val id = asString(item["id"]).ifBlank { "diary_$idx" }
            val subject = asString(item["subject"]).trim()
            val homeworkText = asString(item["shortText"]).trim()
                .ifBlank { asString(item["homeworkText"]).trim() }
                .ifBlank { asString(item["text"]).trim() }
            val dateStr = asString(item["date"]).trim()
                .ifBlank { asLongOrNull(item["dateMs"])?.let { formatDateMs(it) }.orEmpty() }
                .ifBlank { "—" }
            val explicitDue = asString(item["dueDate"]).trim()
                .ifBlank { asLongOrNull(item["dueDateMs"])?.let { formatDateMs(it) }.orEmpty() }
            val rawKind = asString(item["kind"]).trim().uppercase(Locale.US)
            val kind = when (rawKind) {
                "HOMEWORK" -> DiaryKind.HOMEWORK
                "NOTE" -> DiaryKind.NOTE
                else -> DiaryKind.UNSPECIFIED
            }
            val hasAttachment = (item["hasAttachment"] as? Boolean) == true ||
                asString(item["attachment"]).isNotBlank() ||
                asString(item["attachmentUrl"]).isNotBlank() ||
                ((item["attachments"] as? List<*>)?.isNotEmpty() == true)
            DiaryEntry(
                id = id,
                subjectHi = subject,
                subjectEn = subject,
                titleHi = subject.ifBlank { homeworkText.take(40) },
                titleEn = subject.ifBlank { homeworkText.take(40) },
                descriptionHi = homeworkText,
                descriptionEn = homeworkText,
                assignedDate = dateStr,
                dueDate = explicitDue,
                kind = kind,
                hasAttachment = hasAttachment,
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
        val title = asString(eventMap["title"]).trim()
        val dateStr = asString(eventMap["date"]).trim()
            .ifBlank { asLongOrNull(eventMap["dateMs"])?.let { formatDateMs(it) }.orEmpty() }
        val categoryStr = asString(eventMap["category"])
            .ifBlank { asString(eventMap["kind"]) }
            .trim()
            .uppercase(Locale.US)
        val kind = when (categoryStr) {
            "EXAM" -> NextEventKind.EXAM
            "PTM" -> NextEventKind.PTM
            else -> NextEventKind.EVENT
        }
        return UpcomingEvent(
            titleHi = title,
            titleEn = title,
            dateLabel = dateStr,
            subtitleHi = categoryStr,
            subtitleEn = categoryStr,
            kind = kind,
        )
    }

    internal fun countM9Warnings(data: Map<String, Any?>): Int {
        val blocksMap = asMap(data["blocks"])
        val curriculumRaw = data["curriculum"] ?: blocksMap["curriculum"]
        val libraryRaw = data["library"] ?: blocksMap["library"]
        val timetableRaw = data["timetable"] ?: blocksMap["timetable"]
        val calendarRaw = data["calendar"] ?: blocksMap["calendar"]
        return mapCurriculum(curriculumRaw).second +
            mapLibrary(libraryRaw).second +
            TimetableCalendarMapper.mapTimetable(timetableRaw).second +
            TimetableCalendarMapper.mapCalendar(calendarRaw).second
    }

    private fun mapCurriculum(raw: Any?): Pair<List<CurriculumSubjectProgress>, Int> {
        if (raw == null) return emptyList<CurriculumSubjectProgress>() to 0
        if (raw !is List<*>) return emptyList<CurriculumSubjectProgress>() to 1
        var warnings = 0
        if (raw.size > MAX_CURRICULUM) {
            warnings += 1
        }
        val items = ArrayList<CurriculumSubjectProgress>(minOf(raw.size, MAX_CURRICULUM))
        for (rawEntry in raw) {
            if (items.size >= MAX_CURRICULUM) break
            if (rawEntry !is Map<*, *>) {
                warnings += 1
                continue
            }
            val item = asMap(rawEntry)
            val subject = asString(item["subject"]).trim()
            if (subject.isBlank()) {
                warnings += 1
                continue
            }
            val rawTotal = asLongOrNull(item["totalChapters"])
            if (item["totalChapters"] != null && (rawTotal == null || rawTotal < 0L)) {
                warnings += 1
            }
            val totalChapters = (rawTotal ?: 0L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

            val rawCompleted = asLongOrNull(item["completedChapters"])
            if (item["completedChapters"] != null &&
                (rawCompleted == null || rawCompleted < 0L || rawCompleted > totalChapters)
            ) {
                warnings += 1
            }
            val completedChapters = (rawCompleted ?: 0L)
                .coerceIn(0L, totalChapters.toLong())
                .toInt()

            val rawPercent = asLongOrNull(item["percentDone"])
            val percentDone = if (totalChapters == 0) {
                if (rawPercent != null && rawPercent > 0L) {
                    warnings += 1
                }
                0
            } else if (rawPercent != null) {
                if (rawPercent !in 0L..100L) {
                    warnings += 1
                }
                rawPercent.coerceIn(0L, 100L).toInt()
            } else {
                if (item["percentDone"] != null) warnings += 1
                ((completedChapters.toLong() * 100L) / totalChapters.toLong())
                    .coerceIn(0L, 100L)
                    .toInt()
            }

            val nextChapterTitle = if (item["nextChapterTitle"] == null) {
                ""
            } else {
                val str = (item["nextChapterTitle"] as? String)?.trim()
                if (str == null) {
                    warnings += 1
                    ""
                } else {
                    str
                }
            }

            val (nextPlannedEnd, dateWarn) = sanitizeIsoDateField(item["nextPlannedEnd"])
            if (dateWarn) warnings += 1

            items += CurriculumSubjectProgress(
                subject = subject,
                completedChapters = completedChapters,
                totalChapters = totalChapters,
                percentDone = percentDone,
                nextChapterTitle = nextChapterTitle,
                nextPlannedEnd = nextPlannedEnd,
            )
        }
        return items to warnings
    }

    private fun mapLibrary(raw: Any?): Pair<LibrarySummary?, Int> {
        if (raw == null) return null to 0
        if (raw !is Map<*, *>) return null to 1
        val libraryMap = asMap(raw)
        var warnings = 0

        val openLoansRaw = libraryMap["openLoans"]
        val loans = ArrayList<LibraryLoanItem>(MAX_LIBRARY_LOANS)
        if (openLoansRaw != null) {
            if (openLoansRaw !is List<*>) {
                warnings += 1
            } else {
                if (openLoansRaw.size > MAX_LIBRARY_LOANS) {
                    warnings += 1
                }
                for (rawLoan in openLoansRaw) {
                    if (loans.size >= MAX_LIBRARY_LOANS) break
                    if (rawLoan !is Map<*, *>) {
                        warnings += 1
                        continue
                    }
                    val loanMap = asMap(rawLoan)
                    val title = asString(loanMap["title"]).trim()
                    if (title.isBlank()) {
                        warnings += 1
                        continue
                    }
                    val (dueDate, dueWarn) = sanitizeIsoDateField(loanMap["dueDate"])
                    if (dueWarn) warnings += 1
                    val rawOverdue = loanMap["overdue"]
                    if (rawOverdue != null && rawOverdue !is Boolean) {
                        warnings += 1
                    }
                    val overdue = (rawOverdue as? Boolean) ?: false
                    loans += LibraryLoanItem(
                        title = title,
                        dueDate = dueDate,
                        overdue = overdue,
                    )
                }
            }
        }

        val rawOpenCount = asLongOrNull(libraryMap["openCount"])
        if (libraryMap["openCount"] != null && (rawOpenCount == null || rawOpenCount < 0L)) {
            warnings += 1
        }
        val openCount = maxOf(
            (rawOpenCount ?: loans.size.toLong()).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
            loans.size,
        )

        val rawOverdueCount = asLongOrNull(libraryMap["overdueCount"])
        if (libraryMap["overdueCount"] != null && (rawOverdueCount == null || rawOverdueCount < 0L)) {
            warnings += 1
        }
        val overdueCount = (rawOverdueCount ?: loans.count { it.overdue }.toLong())
            .coerceIn(0L, Int.MAX_VALUE.toLong())
            .toInt()

        val rawFine = libraryMap["pendingFinePaise"]
        val parsedFine = asLongOrNull(rawFine)
        if (rawFine != null && (parsedFine == null || parsedFine < 0L)) {
            warnings += 1
        }
        val pendingFinePaise = (parsedFine ?: 0L).coerceAtLeast(0L)

        return LibrarySummary(
            openLoans = loans,
            openCount = openCount,
            overdueCount = overdueCount,
            pendingFinePaise = pendingFinePaise,
        ) to warnings
    }

    private fun sanitizeIsoDateField(raw: Any?): Pair<String, Boolean> {
        if (raw == null) return "" to false
        val str = raw as? String ?: return "" to true
        val trimmed = str.trim()
        if (trimmed.isEmpty()) return "" to false
        val isoOnly = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})$""").matchEntire(trimmed)
        if (isoOnly != null) {
            val y = isoOnly.groupValues[1].toIntOrNull()
            val m = isoOnly.groupValues[2].toIntOrNull()
            val d = isoOnly.groupValues[3].toIntOrNull()
            if (y != null && m != null && d != null &&
                ParentDisplayFormatters.isValidCalendarDate(y, m, d)
            ) {
                return String.format(Locale.US, "%04d-%02d-%02d", y, m, d) to false
            }
            return "" to true
        }
        val parsedMs = parseDateLabelToMs(trimmed) ?: return "" to true
        val cal = Calendar.getInstance(IST_TIME_ZONE).apply { timeInMillis = parsedMs }
        val normalized = String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
        return normalized to false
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
        return asLongOrNull(value)?.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong())?.toInt()
            ?: default
    }

    private fun asDouble(value: Any?, default: Double = 0.0): Double {
        val candidate = when (value) {
            is Double -> value
            is Float -> value.toDouble()
            is BigDecimal -> value.toDouble()
            is Number -> value.toDouble()
            is String -> value.trim().takeIf { it.length <= 64 }?.toDoubleOrNull()
            else -> null
        } ?: return default
        return if (candidate.isFinite()) candidate else default
    }

    private fun asLongOrNull(value: Any?): Long? {
        return when (value) {
            is Long -> value
            is Int -> value.toLong()
            is Short -> value.toLong()
            is Byte -> value.toLong()
            is Double -> {
                if (!value.isFinite()) null
                else if (value >= Long.MAX_VALUE.toDouble()) Long.MAX_VALUE
                else if (value <= Long.MIN_VALUE.toDouble()) Long.MIN_VALUE
                else runCatching {
                    BigDecimal.valueOf(value).setScale(0, RoundingMode.HALF_UP).longValueExact()
                }.getOrElse { value.toLong() }
            }
            is Float -> asLongOrNull(value.toDouble())
            is BigDecimal -> {
                if (value >= MAX_LONG_BD) Long.MAX_VALUE
                else if (value <= MIN_LONG_BD) Long.MIN_VALUE
                else runCatching { value.setScale(0, RoundingMode.HALF_UP).toLong() }.getOrNull()
            }
            is Number -> value.toLong()
            is Timestamp -> value.toDate().time
            is Date -> value.time
            is String -> parseFiniteDecimal(value)?.let { bd ->
                if (bd >= MAX_LONG_BD) Long.MAX_VALUE
                else if (bd <= MIN_LONG_BD) Long.MIN_VALUE
                else runCatching { bd.setScale(0, RoundingMode.HALF_UP).toLong() }.getOrNull()
            }
            else -> null
        }
    }

    /**
     * Converts a non-negative rupee field (whole Int/Long or decimal Float/Double/String)
     * into non-negative paise using BigDecimal HALF_UP and saturated Long clamping.
     */
    internal fun asRupeesToPaiseOrNull(value: Any?): Long? {
        val bd: BigDecimal = when (value) {
            is Long -> BigDecimal.valueOf(value)
            is Int -> BigDecimal.valueOf(value.toLong())
            is Short -> BigDecimal.valueOf(value.toLong())
            is Byte -> BigDecimal.valueOf(value.toLong())
            is Double -> {
                if (!value.isFinite()) return null
                BigDecimal.valueOf(value)
            }
            is Float -> {
                val d = value.toDouble()
                if (!d.isFinite()) return null
                BigDecimal.valueOf(d)
            }
            is BigDecimal -> value
            is Number -> BigDecimal.valueOf(value.toLong())
            is String -> parseFiniteDecimal(value) ?: return null
            else -> return null
        }
        if (bd <= BigDecimal.ZERO) return 0L
        val scaled = runCatching {
            bd.multiply(BD_100).setScale(0, RoundingMode.HALF_UP)
        }.getOrNull() ?: return null
        return if (scaled >= MAX_LONG_BD) Long.MAX_VALUE else scaled.toLong()
    }

    private fun parseFiniteDecimal(raw: String): BigDecimal? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 48) return null
        if (!PLAIN_DECIMAL_REGEX.matches(trimmed)) return null
        return runCatching { BigDecimal(trimmed) }.getOrNull()
    }

    private fun safeAddNonNeg(a: Long, b: Long): Long {
        val safeA = a.coerceAtLeast(0L)
        val safeB = b.coerceAtLeast(0L)
        return if (Long.MAX_VALUE - safeA < safeB) Long.MAX_VALUE else safeA + safeB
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
        if (ms <= 0L) return ""
        val formatter = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).apply {
            timeZone = IST_TIME_ZONE
        }
        return formatter.format(Date(ms))
    }

    private fun parseDateLabelToMs(raw: String): Long? {
        val clean = raw.trim()
        if (clean.isEmpty() || clean == "—") return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd",
            "dd MMM yyyy",
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                    timeZone = if (pattern.endsWith("'Z'")) {
                        TimeZone.getTimeZone("UTC")
                    } else {
                        IST_TIME_ZONE
                    }
                    isLenient = false
                }.parse(clean)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    private fun currentMonthKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(IST_TIME_ZONE).apply {
            timeInMillis = nowMs
        }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    private fun computeFirstDayOffset(monthKey: String): Int {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return 0
        val month = parts.getOrNull(1)?.toIntOrNull() ?: return 0
        if (month !in 1..12) return 0
        val cal = Calendar.getInstance(IST_TIME_ZONE).apply {
            isLenient = false
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return when (runCatching { cal.get(Calendar.DAY_OF_WEEK) }.getOrNull()) {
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

    private val IST_TIME_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")
    private val BD_100 = BigDecimal(100L)
    private val MAX_LONG_BD = BigDecimal.valueOf(Long.MAX_VALUE)
    private val MIN_LONG_BD = BigDecimal.valueOf(Long.MIN_VALUE)
    private val PLAIN_DECIMAL_REGEX = Regex("""^[+-]?\d+(?:\.\d+)?$""")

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
