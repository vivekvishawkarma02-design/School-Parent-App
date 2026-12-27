package com.example.parent

import com.example.parent.model.ExamResult
import com.example.parent.model.ParentAnalyticsAndFocusEngine
import com.example.parent.model.SubjectMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ParentAnalyticsAndFocusEngineTest {

    @Test
    fun academicInsightIdentifiesStrongestAndFocusSubjects() {
        val results = listOf(
            ExamResult(
                resultId = "r2",
                examNameHi = "यूनिट 2",
                examNameEn = "Unit Test 2",
                termLabel = "Term 1",
                grade = "A",
                percentage = 82.0,
                remarksHi = "",
                remarksEn = "",
                subjects = listOf(
                    SubjectMark("गणित", "Maths", 92, 100, "A+"),
                    SubjectMark("विज्ञान", "Science", 60, 100, "C"),
                ),
            ),
            ExamResult(
                resultId = "r1",
                examNameHi = "यूनिट 1",
                examNameEn = "Unit Test 1",
                termLabel = "Term 1",
                grade = "B",
                percentage = 74.0,
                remarksHi = "",
                remarksEn = "",
                subjects = listOf(
                    SubjectMark("गणित", "Maths", 88, 100, "A"),
                    SubjectMark("विज्ञान", "Science", 56, 100, "C"),
                ),
            ),
        )
        val insight = ParentAnalyticsAndFocusEngine.computeAcademicInsight(results, isHindi = false)
        assertNotNull(insight)
        assertEquals("Maths", insight!!.strongestSubject?.subjectLabel)
        assertEquals("Science", insight.focusSubject?.subjectLabel)
        assertEquals(8.0, insight.improvementDelta!!, 0.01)

        val share = ParentAnalyticsAndFocusEngine.buildShareableInsightText(insight, 2, isHindi = false)
        assertTrue(share.contains("Strongest: Maths"))
        assertTrue(share.contains("Needs Focus: Science"))
    }

    @Test
    fun gatePassCodeMatchesMainFormulaAndCountdownFormatsCleanly() {
        val code1 = ParentAnalyticsAndFocusEngine.buildCampusGatePassCode("adm101", "2026-12-27")
        val code2 = ParentAnalyticsAndFocusEngine.buildCampusGatePassCode("ADM101", "2026-12-27")
        val codeNextDay = ParentAnalyticsAndFocusEngine.buildCampusGatePassCode("ADM101", "2026-12-28")
        assertTrue(code1.startsWith("GP-") && code1.length == 7)
        assertEquals(code1, code2)
        assertNotEquals(code1, codeNextDay)
        assertEquals("05:09", ParentAnalyticsAndFocusEngine.formatCountdownMmSs(309))
    }

    @Test
    fun upiUriBuilderValidatesVpaAndEncodesParameters() {
        assertNull(ParentAnalyticsAndFocusEngine.buildUpiPaymentUriString("invalid", "School", 500, "Fee"))
        val uri = ParentAnalyticsAndFocusEngine.buildUpiPaymentUriString(
            upiVpa = "school@upi",
            payeeName = "Sunrise School",
            amountRupees = 1250,
            transactionNote = "Fee TXN-1",
        )
        assertNotNull(uri)
        assertTrue(uri!!.startsWith("upi://pay?pa=school%40upi"))
        assertTrue(uri.contains("&am=1250.00"))
        assertTrue(uri.contains("&cu=INR"))
    }
}
