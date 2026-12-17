package com.example.parent

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.parent.data.PreferencesRepository
import com.example.parent.model.AppLanguage
import com.example.parent.model.AttendanceDay
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.DiaryKind
import com.example.parent.model.ExamResult
import com.example.parent.model.FeeInstallment
import com.example.parent.model.FeesSummary
import com.example.parent.model.RecentAttendanceDay
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.wcagContrastRatio
import com.example.parent.ui.screens.DiaryFilterKind
import com.example.parent.ui.screens.ExamTrend
import com.example.parent.ui.screens.FeeInstallmentStatus
import com.example.parent.ui.screens.ScreenViewStateMappers
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.SurfaceContainerHighDark
import com.example.parent.ui.theme.SurfaceContainerHighLight
import com.example.parent.ui.theme.SurfaceContainerLowDark
import com.example.parent.ui.theme.SurfaceContainerLowLight
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.file.Files
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UiBatch2UnitTest {

    @Test
    fun `ScreenViewStateMappers attendance helpers extract absent days and validate dates`() {
        val fromGrid = AttendanceSummary(
            childId = "c1",
            monthKey = "2026-12",
            monthLabelHi = "दिसंबर 2026",
            monthLabelEn = "December 2026",
            todayStatus = AttendanceStatus.PRESENT,
            presentCount = 2,
            absentCount = 2,
            leaveCount = 0,
            holidayCount = 0,
            percentage = 50,
            firstDayOffset = 1,
            days = listOf(
                AttendanceDay(12, AttendanceStatus.ABSENT),
                AttendanceDay(3, AttendanceStatus.PRESENT),
                AttendanceDay(4, AttendanceStatus.ABSENT),
            ),
        )
        val absentGrid = ScreenViewStateMappers.extractAbsentDays(fromGrid)
        assertEquals(listOf(4, 12), absentGrid.map { it.dayOfMonth })
        assertEquals(listOf("2026-12-04", "2026-12-12"), absentGrid.map { it.rawDate })

        val fromRecent = fromGrid.copy(
            days = emptyList(),
            recentDays = listOf(
                RecentAttendanceDay("2026-12-10", "A", AttendanceStatus.ABSENT),
                RecentAttendanceDay("2026-12-09", "P", AttendanceStatus.PRESENT),
                RecentAttendanceDay("2026-12-02", "A", AttendanceStatus.ABSENT),
                RecentAttendanceDay("   ", "A", AttendanceStatus.ABSENT),
            ),
        )
        val absentRecent = ScreenViewStateMappers.extractAbsentDays(fromRecent)
        assertEquals(listOf("2026-12-02", "2026-12-10"), absentRecent.map { it.rawDate })
        assertEquals(listOf(2, 10), absentRecent.map { it.dayOfMonth })

        assertEquals("2026-12-15", ScreenViewStateMappers.buildIsoDateForMonthDay("2026-12", 15))
        assertEquals("", ScreenViewStateMappers.buildIsoDateForMonthDay("2026-02", 30))
        assertEquals("", ScreenViewStateMappers.buildIsoDateForMonthDay("invalid", 10))

        assertEquals(
            "15 Dec 2026",
            ScreenViewStateMappers.formatDaySheetDate(AttendanceDay(15, AttendanceStatus.PRESENT), "2026-12", "Dec", false),
        )
        assertEquals(
            "15 दिसंबर 2026",
            ScreenViewStateMappers.formatDaySheetDate(AttendanceDay(15, AttendanceStatus.PRESENT), "2026-12", "दिसंबर", true),
        )
        assertEquals(
            "9 Term 1",
            ScreenViewStateMappers.formatDaySheetDate(AttendanceDay(9, AttendanceStatus.PRESENT), "", "Term 1", false),
        )

        val utcEvening = Instant.parse("2026-12-15T19:00:00Z").toEpochMilli()
        assertEquals("2026-12-16", ScreenViewStateMappers.todayIsoIst(utcEvening))
    }

    @Test
    fun `ScreenViewStateMappers fee totals and installment classification handle edge cases`() {
        val noPaid = FeesSummary("c1", pendingAmountInr = 1200, paidTotalInr = 0, dueDateLabel = "2026-12-20", receipts = emptyList(), hasPaidTotal = false)
        assertNull(ScreenViewStateMappers.computeTotalFeesPaise(noPaid))

        val normal = noPaid.copy(paidTotalInr = 3800, hasPaidTotal = true)
        assertEquals(500_000L, ScreenViewStateMappers.computeTotalFeesPaise(normal))

        val overflow = noPaid.copy(totalPaidPaise = Long.MAX_VALUE - 50L, totalDuePaise = 200L, hasPaidTotal = true)
        assertEquals(Long.MAX_VALUE, ScreenViewStateMappers.computeTotalFeesPaise(overflow))

        assertEquals(
            FeeInstallmentStatus.PAID,
            ScreenViewStateMappers.classifyInstallmentStatus(FeeInstallment("2026-01-01", 1000L, paid = true), "2026-12-16"),
        )
        assertEquals(
            FeeInstallmentStatus.OVERDUE,
            ScreenViewStateMappers.classifyInstallmentStatus(FeeInstallment("2026-12-10", 1000L, paid = false), "2026-12-16"),
        )
        assertEquals(
            FeeInstallmentStatus.DUE,
            ScreenViewStateMappers.classifyInstallmentStatus(FeeInstallment("2026-12-16", 1000L, paid = false), "2026-12-16"),
        )
        assertEquals(
            FeeInstallmentStatus.DUE,
            ScreenViewStateMappers.classifyInstallmentStatus(FeeInstallment("bad-date", 1000L, paid = false), "2026-12-16"),
        )
    }

    @Test
    fun `ScreenViewStateMappers diary filter caps at 60 and results trend handles thresholds`() {
        val entries = (1..70).map { i ->
            DiaryEntry(
                id = "d$i",
                subjectHi = if (i % 2 == 0) "गणित" else "विज्ञान",
                subjectEn = if (i % 2 == 0) "Math" else "Science",
                titleHi = "अध्याय $i",
                titleEn = "Chapter $i",
                descriptionHi = "प्रश्न $i हल करें",
                descriptionEn = "Solve problem $i",
                assignedDate = "2026-12-15",
                dueDate = "2026-12-18",
                kind = if (i % 3 == 0) DiaryKind.NOTE else DiaryKind.HOMEWORK,
            )
        }
        assertEquals(60, ScreenViewStateMappers.filterDiaryEntries(entries, "", DiaryFilterKind.ALL, false).size)
        val notes = ScreenViewStateMappers.filterDiaryEntries(entries, "", DiaryFilterKind.NOTE, false)
        assertTrue(notes.all { it.kind == DiaryKind.NOTE })
        assertEquals(20, notes.size)
        val mathHw = ScreenViewStateMappers.filterDiaryEntries(entries, "math", DiaryFilterKind.HOMEWORK, false)
        assertTrue(mathHw.isNotEmpty() && mathHw.all { it.kind == DiaryKind.HOMEWORK && it.subjectEn == "Math" })
        val hindiSearch = ScreenViewStateMappers.filterDiaryEntries(entries, "विज्ञान", DiaryFilterKind.ALL, true)
        assertTrue(hindiSearch.isNotEmpty() && hindiSearch.all { it.subjectHi == "विज्ञान" })

        fun exam(id: String, pct: Double, max: Int = 100) =
            ExamResult(id, "परीक्षा", "Exam", "T1", "A", pct, "", "", emptyList(), pct, max)

        assertNull(ScreenViewStateMappers.computeResultsTrend(listOf(exam("r1", 80.0))))
        assertNull(ScreenViewStateMappers.computeResultsTrend(listOf(exam("r1", Double.NaN), exam("r2", 80.0))))
        val up = ScreenViewStateMappers.computeResultsTrend(listOf(exam("r1", 86.0), exam("r2", 85.0)))
        assertNotNull(up)
        assertEquals(ExamTrend.UP, up?.direction)
        assertEquals(1.0, up!!.deltaPercent, 0.001)
        assertEquals(ExamTrend.DOWN, ScreenViewStateMappers.computeResultsTrend(listOf(exam("r1", 79.0), exam("r2", 80.0)))?.direction)
        assertEquals(ExamTrend.FLAT, ScreenViewStateMappers.computeResultsTrend(listOf(exam("r1", 80.2), exam("r2", 80.0)))?.direction)
    }

    @Test
    fun `shouldShowFirstRunTips and ParentDisplayFormatters enforce required rules`() {
        assertTrue(ScreenViewStateMappers.shouldShowFirstRunTips(true, true, dismissed = false, isDemoSession = false))
        assertFalse(ScreenViewStateMappers.shouldShowFirstRunTips(false, true, dismissed = false, isDemoSession = false))
        assertFalse(ScreenViewStateMappers.shouldShowFirstRunTips(true, false, dismissed = false, isDemoSession = false))
        assertFalse(ScreenViewStateMappers.shouldShowFirstRunTips(true, true, dismissed = true, isDemoSession = false))
        assertFalse(ScreenViewStateMappers.shouldShowFirstRunTips(true, true, dismissed = false, isDemoSession = true))

        assertEquals("₹1,23,456", ParentDisplayFormatters.formatRupees(123_456L))
        assertEquals("₹5,850", ParentDisplayFormatters.formatRupeesFromPaise(585_000L))
        assertEquals("₹12,500.50", ParentDisplayFormatters.formatRupeesFromPaise(1_250_050L))
        assertEquals("₹0", ParentDisplayFormatters.formatRupeesFromPaise(0L))

        assertEquals("15 Dec 2026", ParentDisplayFormatters.formatDate("2026-12-15", isHindi = false))
        assertEquals("15 दिसंबर 2026", ParentDisplayFormatters.formatDate("2026-12-15", isHindi = true))
        val ms = Instant.parse("2026-12-15T10:40:00Z").toEpochMilli()
        assertEquals("15 Dec 2026, 4:10 pm", ParentDisplayFormatters.formatDateTimeMs(ms, isHindi = false))
        assertEquals("15 दिसंबर 2026, 4:10 pm", ParentDisplayFormatters.formatDateTimeMs(ms, isHindi = true))
    }

    @Test
    fun `DesignTokens elevated and flat card surfaces keep semantic contrast at or above 4_5`() {
        val lightPairs = listOf(
            "light.success" to DesignTokens.Semantic.light.successOnSurface,
            "light.warning" to DesignTokens.Semantic.light.warningOnSurface,
            "light.error" to DesignTokens.Semantic.light.errorOnSurface,
            "light.info" to DesignTokens.Semantic.light.infoOnSurface,
        )
        lightPairs.forEach { (name, fg) ->
            assertTrue("$name on low", wcagContrastRatio(fg, SurfaceContainerLowLight) >= 4.5)
            assertTrue("$name on high", wcagContrastRatio(fg, SurfaceContainerHighLight) >= 4.5)
        }
        val darkPairs = listOf(
            "dark.success" to DesignTokens.Semantic.dark.successOnSurface,
            "dark.warning" to DesignTokens.Semantic.dark.warningOnSurface,
            "dark.error" to DesignTokens.Semantic.dark.errorOnSurface,
            "dark.info" to DesignTokens.Semantic.dark.infoOnSurface,
        )
        darkPairs.forEach { (name, fg) ->
            assertTrue("$name on low", wcagContrastRatio(fg, SurfaceContainerLowDark) >= 4.5)
            assertTrue("$name on high", wcagContrastRatio(fg, SurfaceContainerHighDark) >= 4.5)
        }
    }

    @Test
    fun `PreferencesRepository persists first-run tips completion and dismissal locally`() = runBlocking {
        val tempFile = Files.createTempFile("prefs_ui_p2_", ".preferences_pb").toFile()
        val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            withTimeout(15_000L) {
                val dataStore = PreferenceDataStoreFactory.create(
                    scope = ioScope,
                    produceFile = { tempFile },
                )
                val repo = PreferencesRepository(
                    dataStore = dataStore,
                    defaultLanguageProvider = { AppLanguage.ENGLISH },
                )
                assertFalse(repo.hasCompletedFirstChildLinkFlow.first())
                assertFalse(repo.firstRunTipsDismissedFlow.first())

                repo.markFirstChildLinkCompleted()
                assertTrue(repo.hasCompletedFirstChildLinkFlow.first())
                assertFalse(repo.firstRunTipsDismissedFlow.first())

                repo.setFirstRunTipsDismissed(true)
                assertTrue(repo.firstRunTipsDismissedFlow.first())

                repo.clearAllPreferences()
                assertFalse(repo.hasCompletedFirstChildLinkFlow.first())
                assertFalse(repo.firstRunTipsDismissedFlow.first())
            }
        } finally {
            ioScope.cancel()
            tempFile.delete()
        }
    }
}
