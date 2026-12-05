package com.example.parent

import com.example.parent.data.ChildSummaryMapper
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.NextEventKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChildSummaryMapperTest {

    @Test
    fun `maps full valid Contract v1 document cleanly`() {
        val doc = mapOf<String, Any?>(
            "schemaVersion" to 1,
            "orgId" to "org_101",
            "childKey" to "stu_501",
            "session" to "2026-27",
            "schoolDisplayName" to "Sunrise Public School",
            "guardianUids" to listOf("uid_parent_1"),
            "status" to "ACTIVE",
            "leftDateMs" to null,
            "readOnlyUntilMs" to null,
            "child" to mapOf(
                "name" to "Aarav Verma",
                "className" to "7",
                "section" to "B",
                "rollNo" to "19",
                "admissionNo" to "ADM-2022-019",
            ),
            "attendance" to mapOf(
                "percent" to 88,
                "presentDays" to 20,
                "absentDays" to 2,
                "leaveDays" to 1,
                "months" to mapOf(
                    "2026-11" to "PPPPPAPP",
                    "2026-12" to "PALH-",
                ),
            ),
            "fees" to mapOf(
                "totalDue" to 3200,
                "dueItems" to listOf(
                    mapOf("label" to "Q4 Tuition", "amount" to 3200, "dueDateMs" to 1797292800000L),
                ),
                "receipts" to listOf(
                    mapOf(
                        "receiptNo" to "REC-77",
                        "dateMs" to 1791158400000L,
                        "amount" to 4500,
                        "mode" to "Cash",
                        "forMonths" to "Oct-Dec",
                    ),
                ),
            ),
            "results" to listOf(
                mapOf(
                    "examName" to "Mid Term",
                    "dateMs" to 1792454400000L,
                    "totalObtained" to 430,
                    "totalMax" to 500,
                    "percent" to 86.0,
                    "grade" to "A",
                    "subjects" to listOf(
                        mapOf("name" to "Maths", "obtained" to 92, "max" to 100, "grade" to "A+"),
                    ),
                ),
            ),
            "notices" to listOf(
                mapOf(
                    "id" to "n_10",
                    "title" to "Winter Break",
                    "body" to "School closed for winter break.",
                    "dateMs" to 1796342400000L,
                    "kind" to "IMPORTANT",
                ),
            ),
            "diary" to listOf(
                mapOf(
                    "id" to "d_20",
                    "dateMs" to 1796428800000L,
                    "subject" to "Science",
                    "text" to "Read chapter 5.",
                ),
            ),
            "nextEvent" to mapOf(
                "title" to "PTM Saturday",
                "dateMs" to 1797206400000L,
                "kind" to "PTM",
            ),
            "updatedAtMs" to 1796472000000L,
        )

        val result = ChildSummaryMapper.map(doc, documentId = "fallback_id")
        assertTrue(result is ChildSummaryMapper.MapResult.Success)
        val summary = (result as ChildSummaryMapper.MapResult.Success).summary

        assertEquals("stu_501", summary.child.id)
        assertEquals("org_101", summary.child.orgId)
        assertEquals("2026-27", summary.child.session)
        assertEquals("Sunrise Public School", summary.child.schoolLabelEn)
        assertEquals("Aarav Verma", summary.child.nameEn)
        assertEquals("7", summary.child.className)
        assertEquals("B", summary.child.section)
        assertEquals("19", summary.child.rollNumber)
        assertEquals("ADM-2022-019", summary.child.admissionNo)
        assertFalse(summary.child.isDemo)
        assertEquals(ChildEnrollmentStatus.ACTIVE, summary.child.status)

        assertEquals(2, summary.monthlyAttendance.size)
        val dec = summary.monthlyAttendance["2026-12"]!!
        assertEquals(88, dec.percentage)
        assertEquals(5, dec.days.size)
        assertEquals(AttendanceStatus.PRESENT, dec.days[0].status)
        assertEquals(AttendanceStatus.ABSENT, dec.days[1].status)
        assertEquals(AttendanceStatus.LEAVE, dec.days[2].status)
        assertEquals(AttendanceStatus.HOLIDAY, dec.days[3].status)
        assertEquals(AttendanceStatus.NO_DATA, dec.days[4].status)
        assertEquals(AttendanceStatus.HOLIDAY, dec.todayStatus)

        assertEquals(3200, summary.feesSummary.pendingAmountInr)
        assertEquals(1, summary.feesSummary.dueItems.size)
        assertEquals(1, summary.feesSummary.receipts.size)
        assertEquals("REC-77", summary.feesSummary.receipts.first().receiptId)
        assertEquals(4500, summary.feesSummary.paidTotalInr)

        assertEquals(1, summary.results.size)
        assertEquals("Mid Term", summary.results.first().examNameEn)
        assertEquals(430, summary.results.first().totalObtained)
        assertEquals(500, summary.results.first().totalMax)

        assertEquals(1, summary.latestNotices.size)
        assertTrue(summary.latestNotices.first().isImportant)
        assertEquals(1, summary.diaryEntries.size)
        assertEquals("Science", summary.diaryEntries.first().subjectEn)
        assertEquals("PTM Saturday", summary.upcomingEvent.titleEn)
        assertEquals(NextEventKind.PTM, summary.upcomingEvent.kind)
    }

    @Test
    fun `missing and null fields fall back to safe defaults without crashing`() {
        val result = ChildSummaryMapper.map(emptyMap(), documentId = "doc_empty")
        assertTrue(result is ChildSummaryMapper.MapResult.Success)
        val summary = (result as ChildSummaryMapper.MapResult.Success).summary

        assertEquals("doc_empty", summary.child.id)
        assertEquals("", summary.child.nameEn)
        assertEquals(0, summary.attendanceSummary.days.size)
        assertEquals(0, summary.feesSummary.pendingAmountInr)
        assertTrue(summary.feesSummary.receipts.isEmpty())
        assertTrue(summary.results.isEmpty())
        assertTrue(summary.latestNotices.isEmpty())
        assertTrue(summary.diaryEntries.isEmpty())
        assertEquals("", summary.upcomingEvent.titleEn)
    }

    @Test
    fun `wrong field types do not crash mapper`() {
        val corrupted = mapOf<String, Any?>(
            "schemaVersion" to "not-a-number",
            "status" to 999,
            "child" to "should-be-a-map",
            "attendance" to mapOf(
                "percent" to "abc",
                "months" to listOf("invalid"),
            ),
            "fees" to mapOf(
                "totalDue" to -500,
                "dueItems" to "bad-list",
                "receipts" to listOf("not-a-map", mapOf("amount" to -10)),
            ),
            "results" to 42,
            "notices" to "bad",
            "diary" to true,
            "nextEvent" to listOf(1, 2, 3),
        )

        val result = ChildSummaryMapper.map(corrupted, documentId = "bad_doc")
        assertTrue(result is ChildSummaryMapper.MapResult.Success)
        val summary = (result as ChildSummaryMapper.MapResult.Success).summary
        assertEquals("bad_doc", summary.child.id)
        assertEquals(0, summary.feesSummary.pendingAmountInr)
        assertEquals(1, summary.feesSummary.receipts.size)
        assertEquals(0, summary.feesSummary.receipts.first().amountInr)
    }

    @Test
    fun `list limits are strictly enforced`() {
        val receipts = (1..30).map { mapOf("receiptNo" to "R-$it", "amount" to 100) }
        val results = (1..15).map { mapOf("examName" to "Exam $it") }
        val notices = (1..40).map { mapOf("id" to "N-$it", "title" to "Notice $it") }
        val diary = (1..35).map { mapOf("id" to "D-$it", "subject" to "Sub $it") }

        val doc = mapOf<String, Any?>(
            "fees" to mapOf("receipts" to receipts),
            "results" to results,
            "notices" to notices,
            "diary" to diary,
        )

        val summary = (ChildSummaryMapper.map(doc) as ChildSummaryMapper.MapResult.Success).summary
        assertEquals(ChildSummaryMapper.MAX_RECEIPTS, summary.feesSummary.receipts.size)
        assertEquals(ChildSummaryMapper.MAX_RESULTS, summary.results.size)
        assertEquals(ChildSummaryMapper.MAX_NOTICES, summary.latestNotices.size)
        assertEquals(ChildSummaryMapper.MAX_DIARY, summary.diaryEntries.size)
    }

    @Test
    fun `schemaVersion greater than 1 returns RequiresAppUpdate`() {
        val futureDoc = mapOf<String, Any?>(
            "schemaVersion" to 2,
            "child" to mapOf("name" to "Future Kid"),
        )
        val result = ChildSummaryMapper.map(futureDoc)
        assertEquals(ChildSummaryMapper.MapResult.RequiresAppUpdate, result)
    }

    @Test
    fun `status LEFT maps banner before expiry and hides after readOnlyUntilMs`() {
        val docActiveReadOnly = mapOf<String, Any?>(
            "schemaVersion" to 1,
            "status" to "LEFT",
            "leftDateMs" to 1791158400000L,
            "readOnlyUntilMs" to 2_000_000L,
            "child" to mapOf("name" to "Meera"),
        )

        val beforeExpiry = ChildSummaryMapper.map(docActiveReadOnly, nowMs = 1_500_000L)
        assertTrue(beforeExpiry is ChildSummaryMapper.MapResult.Success)
        val summary = (beforeExpiry as ChildSummaryMapper.MapResult.Success).summary
        assertEquals(ChildEnrollmentStatus.LEFT, summary.child.status)
        assertTrue(summary.child.leftDateLabel.isNotBlank())

        val afterExpiry = ChildSummaryMapper.map(docActiveReadOnly, nowMs = 2_500_000L)
        assertEquals(ChildSummaryMapper.MapResult.HiddenExpiredLeft, afterExpiry)
    }

    @Test
    fun `long unicode and Hindi names map cleanly without truncation errors`() {
        val longHindiName = "अभिमन्यु कुमार विश्वकर्मा ".repeat(6).trim()
        val longSchool = "सर्वोदय मॉडल उच्चतर माध्यमिक विद्यालय ".repeat(4).trim()
        val doc = mapOf<String, Any?>(
            "schoolDisplayName" to longSchool,
            "child" to mapOf("name" to longHindiName),
        )
        val summary = (ChildSummaryMapper.map(doc) as ChildSummaryMapper.MapResult.Success).summary
        assertEquals(longHindiName, summary.child.nameHi)
        assertEquals(longSchool, summary.child.schoolLabelHi)
        assertTrue(summary.child.nameHi.length > 120)
    }
}
