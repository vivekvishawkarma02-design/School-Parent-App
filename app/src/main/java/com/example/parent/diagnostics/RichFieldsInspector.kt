package com.example.parent.diagnostics

import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryKind
import com.example.parent.model.RichFieldsPresence

/**
 * Inspects either raw Firestore childSummary maps or mapped [ChildSummary] objects
 * to verify which optional P12 schema fields are populated, without performing any extra reads.
 */
object RichFieldsInspector {

    fun fromRawDocument(data: Map<String, Any?>?): RichFieldsPresence {
        if (data.isNullOrEmpty()) return RichFieldsPresence()
        val blocks = data["blocks"] as? Map<*, *>
        val attendance = (data["attendance"] ?: blocks?.get("attendance")) as? Map<*, *>
        val recentDays = attendance?.get("recentDays") as? List<*>
        val fees = (data["fees"] ?: blocks?.get("fees")) as? Map<*, *>
        val lastReceipts = fees?.get("lastReceipts") as? List<*>
        val installments = fees?.get("installments") as? List<*>
        val results = (data["results"] ?: blocks?.get("results")) as? List<*>
        val notices = (data["notices"] ?: blocks?.get("notices")) as? List<*>
        val diary = (data["diary"] ?: blocks?.get("diary")) as? List<*>

        val hasSubjects = results?.any { item ->
            val subjectsList = (item as? Map<*, *>)?.get("subjects") as? List<*>
            subjectsList != null && subjectsList.isNotEmpty()
        } == true

        val hasHomeworkKind = diary?.any { item ->
            val kind = ((item as? Map<*, *>)?.get("kind") as? String)?.trim().orEmpty()
            kind.equals("HOMEWORK", ignoreCase = true) || kind.equals("NOTE", ignoreCase = true)
        } == true

        val hasPinned = notices?.any { item ->
            (item as? Map<*, *>)?.get("pinned") is Boolean
        } == true

        val hasNoticePublishedAt = notices?.any { item ->
            (item as? Map<*, *>)?.get("publishedAtMs") is Number
        } == true

        val curriculumList = (data["curriculum"] ?: blocks?.get("curriculum")) as? List<*>
        val curriculumCount = curriculumList?.count { item ->
            val subj = ((item as? Map<*, *>)?.get("subject") as? String)?.trim().orEmpty()
            subj.isNotEmpty()
        } ?: 0

        val libraryMap = (data["library"] ?: blocks?.get("library")) as? Map<*, *>
        val libraryOpenCount = if (libraryMap != null) {
            val explicit = (libraryMap["openCount"] as? Number)?.toInt()?.coerceAtLeast(0)
            val loansSize = (libraryMap["openLoans"] as? List<*>)?.count { it is Map<*, *> } ?: 0
            maxOf(explicit ?: loansSize, loansSize)
        } else {
            -1
        }

        val timetableRaw = data["timetable"] ?: blocks?.get("timetable")
        val parsedTimetable = com.example.parent.data.TimetableCalendarMapper.mapTimetable(timetableRaw).first
        val calendarRaw = data["calendar"] ?: blocks?.get("calendar")
        val parsedCalendar = com.example.parent.data.TimetableCalendarMapper.mapCalendar(calendarRaw).first

        val stringData = LinkedHashMap<String, Any?>(data.size)
        data.forEach { (k, v) -> stringData[k] = v }

        return RichFieldsPresence(
            attendance31 = !recentDays.isNullOrEmpty(),
            receipts10 = !lastReceipts.isNullOrEmpty(),
            installments = !installments.isNullOrEmpty(),
            subjects = hasSubjects,
            homeworkKind = hasHomeworkKind,
            pinned = hasPinned,
            publishedAt = data["publishedAtMs"] is Number || hasNoticePublishedAt,
            curriculumCount = curriculumCount,
            libraryOpenCount = libraryOpenCount,
            parseWarningsCount = com.example.parent.data.ChildSummaryMapper.countM9Warnings(stringData),
            timetableDaysCount = parsedTimetable?.days?.size ?: 0,
            calendarCount = parsedCalendar.size,
        )
    }

    fun fromChildSummary(summary: ChildSummary): RichFieldsPresence {
        return RichFieldsPresence(
            attendance31 = summary.attendanceSummary.recentDays.isNotEmpty(),
            receipts10 = summary.feesSummary.receipts.isNotEmpty(),
            installments = summary.feesSummary.installments.isNotEmpty(),
            subjects = summary.results.any { it.subjects.isNotEmpty() },
            homeworkKind = summary.diaryEntries.any { it.kind != DiaryKind.UNSPECIFIED },
            pinned = summary.latestNotices.any { it.pinned },
            publishedAt = summary.child.publishedAtMs != null ||
                summary.latestNotices.any { it.publishedAtMs != null },
            curriculumCount = summary.curriculum.size,
            libraryOpenCount = summary.library?.openCount ?: -1,
            parseWarningsCount = summary.m9ParseWarningsCount,
            timetableDaysCount = summary.timetable?.days?.size ?: 0,
            calendarCount = summary.calendar.size,
        )
    }
}
