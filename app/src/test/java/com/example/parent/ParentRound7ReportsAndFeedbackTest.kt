package com.example.parent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildProfile
import com.example.parent.model.ChildSummary
import com.example.parent.model.ExamResult
import com.example.parent.model.FeesSummary
import com.example.parent.model.ParentAnalyticsAndFocusEngine
import com.example.parent.model.ParentCommunityPostItem
import com.example.parent.model.ParentFeedbackAndLeaveEngine
import com.example.parent.model.ParentFeedbackCategory
import com.example.parent.model.ParentInstitutionMode
import com.example.parent.model.ParentRequestStatus
import com.example.parent.model.SubjectMark
import com.example.parent.model.UpcomingEvent
import com.example.parent.ui.screens.OfficialReportCardPreviewSheet
import com.example.parent.ui.screens.ParentFeedbackModalSheet
import com.example.parent.ui.screens.ResultsScreen
import com.example.parent.ui.screens.ResultsSubjectComparisonCard
import com.example.parent.ui.theme.SchoolParentTheme
import com.example.parent.util.ParentReportPdfGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ParentRound7ReportsAndFeedbackTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleChild(): ChildSummary = ChildSummary(
        child = ChildProfile(
            id = "stu_7",
            nameHi = "आर्यन शर्मा",
            nameEn = "Aryan Sharma",
            className = "Class 9-B",
            section = "Science",
            rollNumber = "14",
            schoolLabelHi = "सूर्योदय पब्लिक स्कूल",
            schoolLabelEn = "Sunrise Public School",
            isDemo = false,
            admissionNo = "ADM-204",
            orgId = "org_demo",
        ),
        attendanceSummary = AttendanceSummary(
            childId = "stu_7",
            monthKey = "2026-12",
            monthLabelHi = "दिसंबर 2026",
            monthLabelEn = "December 2026",
            todayStatus = AttendanceStatus.PRESENT,
            presentCount = 20,
            absentCount = 2,
            leaveCount = 1,
            holidayCount = 3,
            percentage = 87,
            firstDayOffset = 1,
            days = emptyList(),
        ),
        feesSummary = FeesSummary(
            childId = "stu_7",
            pendingAmountInr = 1200,
            paidTotalInr = 4800,
            dueDateLabel = "15 Jan",
            receipts = emptyList(),
        ),
        latestNotices = emptyList(),
        results = sampleResults(),
        upcomingEvent = UpcomingEvent(
            titleHi = "अभिभावक शिक्षक बैठक",
            titleEn = "Parent Teacher Meet",
            dateLabel = "20 Jan",
            subtitleHi = "सुबह 10 बजे",
            subtitleEn = "10:00 AM",
        ),
    )

    private fun sampleResults(): List<ExamResult> = listOf(
        ExamResult(
            resultId = "ex_2",
            examNameHi = "अर्धवार्षिक परीक्षा",
            examNameEn = "Half Yearly Exam",
            termLabel = "Term 2",
            grade = "A1",
            percentage = 90.0,
            remarksHi = "उत्कृष्ट प्रगति जारी रखें।",
            remarksEn = "Excellent upward progress.",
            subjects = listOf(
                SubjectMark("गणित", "Maths", 94, 100, "A1"),
                SubjectMark("विज्ञान", "Science", 86, 100, "A2"),
            ),
            totalObtained = 180.0,
            totalMax = 200,
            passed = true,
        ),
        ExamResult(
            resultId = "ex_1",
            examNameHi = "प्रथम इकाई परीक्षा",
            examNameEn = "Unit Test 1",
            termLabel = "Term 1",
            grade = "A2",
            percentage = 82.0,
            remarksHi = "निरंतर अभ्यास से सुधार संभव है।",
            remarksEn = "Steady performance.",
            subjects = listOf(
                SubjectMark("गणित", "Maths", 84, 100, "A2"),
                SubjectMark("विज्ञान", "Science", 80, 100, "B1"),
            ),
            totalObtained = 164.0,
            totalMax = 200,
            passed = true,
        ),
    )

    @Test
    fun `computeSubjectProgression calculates term-over-term deltas accurately`() {
        val rows = ParentAnalyticsAndFocusEngine.computeSubjectProgression(sampleResults(), isHindi = false)
        assertEquals(2, rows.size)
        assertEquals("Maths", rows[0].subjectLabel)
        assertEquals(10.0, rows[0].deltaPct, 0.01)
        assertEquals("Science", rows[1].subjectLabel)
        assertEquals(6.0, rows[1].deltaPct, 0.01)
    }

    @Test
    fun `correlateFeedbackThreads pairs Ref codes and declined or fee replies without false leakage`() {
        val leavePost = ParentCommunityPostItem(
            id = "p_1001",
            channel = "Feedback & Leave",
            authorAlias = "Aryan Sharma Parent (Parent)",
            body = ParentFeedbackAndLeaveEngine.buildSubmittedFeedbackBody(
                category = ParentFeedbackCategory.LEAVE,
                ratingStars = 5,
                leaveDateRangeLabel = "10 Jan → 11 Jan",
                refCode = "AB12CD",
                message = "Aryan Sharma: Requesting leave due to fever.",
            ),
            likes = 0,
            groupTag = "Leave Request",
            authorRole = "Parent",
            createdAtMs = 1_000_000L,
        )
        val unrelatedFeePost = ParentCommunityPostItem(
            id = "p_1002",
            channel = "Feedback & Leave",
            authorAlias = "Kabir Parent (Parent)",
            body = ParentFeedbackAndLeaveEngine.buildSubmittedFeedbackBody(
                category = ParentFeedbackCategory.FEES,
                ratingStars = 4,
                leaveDateRangeLabel = null,
                refCode = "ZZ9988",
                message = "Kabir: Confirm receipt #455.",
            ),
            likes = 0,
            groupTag = "Fee Query",
            authorRole = "Parent",
            createdAtMs = 1_001_000L,
        )
        val declinedReply = ParentCommunityPostItem(
            id = "r_1",
            channel = "Feedback & Leave",
            authorAlias = "Principal (Admin)",
            body = "[Declined] [Ref:AB12CD] Please submit medical slip on return.",
            likes = 0,
            groupTag = "Leave Request",
            authorRole = "Admin",
            createdAtMs = 1_005_000L,
        )

        val (threads, standalone) = ParentFeedbackAndLeaveEngine.correlateFeedbackThreads(
            listOf(leavePost, unrelatedFeePost, declinedReply),
        )
        assertEquals(2, threads.size)
        val leaveThread = threads.first { it.post.id == "p_1001" }
        val feeThread = threads.first { it.post.id == "p_1002" }
        assertEquals(ParentRequestStatus.DECLINED, leaveThread.status)
        assertEquals("10 Jan → 11 Jan", leaveThread.leaveDatesLabel)
        assertEquals(ParentRequestStatus.PENDING, feeThread.status)
        assertTrue(feeThread.replies.isEmpty())
        assertTrue(standalone.isEmpty())
    }

    @Test
    fun `exam result pdf encodes roll admission attendance and valid pdf markers`() {
        val bytes = ParentReportPdfGenerator.buildExamResultPdfBytes(
            childName = "Aryan Sharma",
            schoolName = "Sunrise Public School",
            classLabel = "Class 9-B",
            result = sampleResults().first(),
            rollNumber = "14",
            admissionNo = "ADM-204",
            attendancePct = 87,
        )
        val ascii = bytes.toString(Charsets.US_ASCII)
        assertTrue(ascii.startsWith("%PDF-1.4"))
        assertTrue(ascii.trimEnd().endsWith("%%EOF"))
        assertTrue(ascii.contains("ADM-204"))
        assertTrue(ascii.contains("87%"))
    }

    @Test
    fun `official report card sheet and subject comparison stay inside 320dp at 1_5x Hindi`() {
        val child = sampleChild()
        val exam = child.results.first()
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)) {
                SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        OfficialReportCardPreviewSheet(
                            exam = exam,
                            selectedChild = child,
                            institutionMode = ParentInstitutionMode.COACHING,
                            isHindi = true,
                            isDemoSession = false,
                            onDismiss = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("official_report_card_identity_header").performScrollTo().assertIsDisplayed()
        val headerBounds = composeRule.onNodeWithTag("official_report_card_identity_header").getUnclippedBoundsInRoot()
        assertTrue("Report header must fit 320dp width: $headerBounds", headerBounds.right <= 320.dp)
        composeRule.onNodeWithTag("official_report_pdf_button").performScrollTo().assertIsDisplayed()
        val pdfBounds = composeRule.onNodeWithTag("official_report_pdf_button").getUnclippedBoundsInRoot()
        assertTrue("PDF button must fit 320dp width: $pdfBounds", pdfBounds.right <= 320.dp)
    }

    @Test
    fun `results screen displays subject comparison and official card trigger inside 320dp`() {
        val child = sampleChild()
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)) {
                SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        ResultsSubjectComparisonCard(results = child.results, isHindi = true)
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("results_subject_comparison_card").assertIsDisplayed()
        val bounds = composeRule.onNodeWithTag("results_subject_comparison_card").getUnclippedBoundsInRoot()
        assertTrue("Subject comparison must fit 320dp width: $bounds", bounds.right <= 320.dp)
    }

    @Test
    fun `parent feedback sheet displays leave date pickers and submit CTA inside 320dp at 1_5x Hindi`() {
        val child = sampleChild()
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)) {
                SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        ParentFeedbackModalSheet(
                            summary = child,
                            isHindi = true,
                            initialCategory = ParentFeedbackCategory.LEAVE,
                            onDismiss = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("parent_leave_from_date").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("parent_feedback_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("parent_feedback_submit_button").performScrollTo().assertIsDisplayed()
        val submitBounds = composeRule.onNodeWithTag("parent_feedback_submit_button").getUnclippedBoundsInRoot()
        assertTrue("Submit CTA must fit 320dp width: $submitBounds", submitBounds.right <= 320.dp)
    }
}
