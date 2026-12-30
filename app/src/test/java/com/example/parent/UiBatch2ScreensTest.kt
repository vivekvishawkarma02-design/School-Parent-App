package com.example.parent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.parent.bus.BusErrorCode
import com.example.parent.bus.BusEtaEstimate
import com.example.parent.bus.BusLatLng
import com.example.parent.bus.BusLiveSnapshot
import com.example.parent.bus.BusLiveState
import com.example.parent.bus.BusRouteStop
import com.example.parent.bus.BusShift
import com.example.parent.bus.BusTripStatus
import com.example.parent.bus.StopProgressStatus
import com.example.parent.bus.StopTimelineItem
import com.example.parent.model.AttendanceDay
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.CalendarItem
import com.example.parent.model.CalendarKind
import com.example.parent.model.CurriculumSubjectProgress
import com.example.parent.model.DiaryEntry
import com.example.parent.model.DiaryKind
import com.example.parent.model.ExamResult
import com.example.parent.model.FeeInstallment
import com.example.parent.model.FeeReceipt
import com.example.parent.model.FeesSummary
import com.example.parent.model.LibraryLoanItem
import com.example.parent.model.LibrarySummary
import com.example.parent.model.NoticeItem
import com.example.parent.model.SubjectMark
import com.example.parent.model.Timetable
import com.example.parent.model.TimetableDay
import com.example.parent.model.TimetablePeriod
import com.example.parent.ui.navigation.LocalFloatingBottomBarClearance
import com.example.parent.ui.screens.AttendanceScreen
import com.example.parent.ui.screens.BusTrackingScreen
import com.example.parent.ui.screens.CurriculumScreen
import com.example.parent.ui.screens.DetailPayload
import com.example.parent.ui.screens.FeesScreen
import com.example.parent.ui.screens.HomeworkScreen
import com.example.parent.ui.screens.LibraryScreen
import com.example.parent.ui.screens.NoticeDiaryDetailScreen
import com.example.parent.ui.screens.NoticesAndDiaryScreen
import com.example.parent.ui.screens.ResultsScreen
import com.example.parent.ui.screens.SchoolCalendarScreen
import com.example.parent.ui.screens.TimetableScreen
import com.example.parent.ui.state.BusTrackingUiState
import com.example.parent.ui.theme.LocalAdBannerHeightDp
import com.example.parent.ui.theme.SchoolParentTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en")
class UiBatch2ScreensTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val fixedNowMs: Long = Instant.parse("2026-12-16T05:00:00Z").toEpochMilli() // Wed 10:30 IST

    @Composable
    private fun ThemedViewport(
        width: Dp = 360.dp,
        height: Dp = 800.dp,
        fontScale: Float = 1.0f,
        isHindi: Boolean = false,
        darkTheme: Boolean = false,
        bottomBarClearance: Dp = 82.dp,
        adHeight: Dp = 50.dp,
        content: @Composable () -> Unit,
    ) {
        val base = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(base.density, fontScale),
            LocalFloatingBottomBarClearance provides bottomBarClearance,
            LocalAdBannerHeightDp provides adHeight,
        ) {
            SchoolParentTheme(darkTheme = darkTheme, isHindi = isHindi, reduceMotion = true) {
                Box(modifier = Modifier.width(width).height(height)) {
                    content()
                }
            }
        }
    }

    private fun countVerticalScrollers(node: SemanticsNode): Int {
        val self = if (node.config.contains(SemanticsProperties.VerticalScrollAxisRange)) 1 else 0
        return self + node.children.sumOf { countVerticalScrollers(it) }
    }

    private fun assertSingleScrollerInOverlay(tag: String) {
        val node = composeRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
        val scrollers = countVerticalScrollers(node)
        assertTrue("Expected <= 1 vertical scroller inside $tag, found $scrollers", scrollers <= 1)
    }

    private fun sampleAttendance() = AttendanceSummary(
        childId = "c1",
        monthKey = "2026-12",
        monthLabelHi = "दिसंबर 2026",
        monthLabelEn = "December 2026",
        todayStatus = AttendanceStatus.PRESENT,
        presentCount = 10,
        absentCount = 1,
        leaveCount = 1,
        holidayCount = 1,
        percentage = 83,
        firstDayOffset = 1,
        days = (1..16).map { d ->
            val st = when (d) {
                5 -> AttendanceStatus.ABSENT
                8 -> AttendanceStatus.LEAVE
                13 -> AttendanceStatus.HOLIDAY
                else -> AttendanceStatus.PRESENT
            }
            AttendanceDay(d, st)
        },
    )

    private fun sampleFees() = FeesSummary(
        childId = "c1",
        pendingAmountInr = 2500,
        paidTotalInr = 7500,
        dueDateLabel = "2026-12-25",
        hasPaidTotal = true,
        policyNote = "Pay at school office",
        installments = listOf(
            FeeInstallment("2026-10-10", 500_000L, paid = true, label = "Term 1"),
            FeeInstallment("2026-12-10", 125_000L, paid = false, label = "Term 2"),
            FeeInstallment("2027-01-15", 125_000L, paid = false, label = "Term 3"),
        ),
        receipts = listOf(
            FeeReceipt("rc1", "रसीद 1", "Receipt 1", 5000, "2026-10-08", "नकद", "Cash", true, "Oct-Nov"),
            FeeReceipt("rc2", "रसीद 2", "Receipt 2", 2500, "2026-11-05", "यूपीआई", "UPI", true, "Dec"),
        ),
    )

    private fun sampleDiary() = listOf(
        DiaryEntry("d1", "गणित", "Math", "अभ्यास 1", "Exercise 1", "पृष्ठ 12", "Page 12", "2026-12-16", "2026-12-17", DiaryKind.HOMEWORK, hasAttachment = true),
        DiaryEntry("d2", "विज्ञान", "Science", "नोट", "Lab Note", "कॉपी लाएँ", "Bring notebook", "2026-12-15", "2026-12-18", DiaryKind.NOTE, hasAttachment = false),
    )

    private fun sampleNotices() = listOf(
        NoticeItem("n1", "अवकाश", "Holiday Notice", "कल अवकाश है", "Closed tomorrow", "2026-12-16", true, "सामान्य", "General", pinned = true),
    )

    @Test
    fun `AttendanceScreen renders ring, absent list, and single-scroller day detail sheet`() {
        var dark by mutableStateOf(false)
        var hindi by mutableStateOf(false)
        var scale by mutableStateOf(1.0f)
        composeRule.setContent {
            ThemedViewport(width = 360.dp, fontScale = scale, isHindi = hindi, darkTheme = dark) {
                AttendanceScreen(
                    summary = sampleAttendance(),
                    canGoPrev = true,
                    canGoNext = false,
                    isHindi = hindi,
                    onPrevMonth = {},
                    onNextMonth = {},
                    isDemoSession = false,
                    isOffline = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("attendance_progress_ring").assertIsDisplayed()
        composeRule.onNodeWithTag("attendance_month_card").assertIsDisplayed()
        composeRule.onNodeWithTag("attendance_list").performScrollToNode(hasTestTag("attendance_day_cell_5"))
        composeRule.onNodeWithTag("attendance_day_cell_5").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("attendance_day_detail_sheet").assertIsDisplayed()
        assertSingleScrollerInOverlay("attendance_day_detail_sheet")
        composeRule.onNodeWithTag("attendance_day_detail_close_button").performClick()
        composeRule.waitForIdle()

        composeRule.runOnUiThread { dark = true; hindi = true; scale = 2.0f }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("attendance_list").assertIsDisplayed()
    }

    @Test
    fun `FeesScreen renders stats, timeline, receipt sheet, and clears bottom bar plus ad`() {
        var bottomBarPx = 0f
        var containerBottomPx = 0f
        composeRule.setContent {
            val density = LocalDensity.current
            bottomBarPx = with(density) { (82.dp + 50.dp).toPx() }
            ThemedViewport(width = 360.dp, height = 640.dp, bottomBarClearance = 82.dp, adHeight = 50.dp) {
                FeesScreen(
                    feesSummary = sampleFees(),
                    isHindi = false,
                    onReceiptViewCompleted = {},
                    isDemoSession = false,
                    isOffline = false,
                    nowMsProvider = { fixedNowMs },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fees_due_stat_card").assertIsDisplayed()
        composeRule.onNodeWithTag("fees_list").performScrollToNode(hasTestTag("fees_installments_timeline"))
        composeRule.onNodeWithTag("fees_installments_timeline").assertIsDisplayed()

        composeRule.onNodeWithTag("fees_list").performScrollToNode(hasTestTag("view_receipt_button_rc1"))
        composeRule.onNodeWithTag("view_receipt_button_rc1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("receipt_detail_dialog").assertIsDisplayed()
        assertSingleScrollerInOverlay("receipt_detail_dialog")
        composeRule.onNodeWithTag("receipt_detail_close_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("receipt_card_rc2").performScrollTo()
        repeat(4) {
            composeRule.onNodeWithTag("fees_list").performTouchInput { swipeUp() }
            composeRule.waitForIdle()
        }
        containerBottomPx = composeRule.onNodeWithTag("fees_list").fetchSemanticsNode().boundsInRoot.bottom
        val lastCardBottom = composeRule.onNodeWithTag("receipt_card_rc2").fetchSemanticsNode().boundsInRoot.bottom
        assertTrue(
            "Last fee item bottom ($lastCardBottom) should clear bottom bar + ad (${containerBottomPx - bottomBarPx})",
            lastCardBottom <= containerBottomPx - bottomBarPx + 2f,
        )
    }

    @Test
    fun `NoticesAndDiaryScreen supports search, filters, attachment chip, and detail screen`() {
        var showDetail by mutableStateOf(false)
        composeRule.setContent {
            ThemedViewport(width = 320.dp, fontScale = 1.0f) {
                if (!showDetail) {
                    NoticesAndDiaryScreen(
                        notices = sampleNotices(),
                        diaryEntries = sampleDiary(),
                        isHindi = false,
                        onOpenNoticeDetail = {},
                        onOpenDiaryDetail = { showDetail = true },
                        isDemoSession = false,
                        readNoticeIds = emptySet(),
                        onMarkAllRead = {},
                        onOpenHomework = {},
                        isOffline = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    NoticeDiaryDetailScreen(
                        payload = DetailPayload.Diary(sampleDiary().first()),
                        isHindi = false,
                        onBack = { showDetail = false },
                        isDemoSession = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notice_card_n1").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_diary_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notices_list").performScrollToNode(hasTestTag("diary_card_d1"))
        composeRule.onNodeWithTag("diary_attachment_badge_d1", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("notices_list").performScrollToNode(hasTestTag("diary_search_input"))
        composeRule.onNodeWithTag("diary_search_input").performTextInput("Math")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notices_list").performScrollToNode(hasTestTag("diary_filter_homework_chip"))
        composeRule.onNodeWithTag("diary_filter_homework_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notices_list").performScrollToNode(hasTestTag("diary_card_d1"))
        composeRule.onNodeWithTag("diary_card_d1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("detail_content_card").assertIsDisplayed()
        composeRule.onNodeWithTag("detail_attachment_badge").assertIsDisplayed()
    }

    @Test
    fun `Homework, Timetable, Calendar with detail sheet, Curriculum, and Library render cleanly`() {
        var active by mutableStateOf(0)
        val timetable = Timetable(
            updatedAtMs = fixedNowMs,
            days = listOf(
                TimetableDay(
                    day = 3,
                    periods = listOf(
                        TimetablePeriod(1, "Math", "09:00-09:40", breakAfter = true),
                        TimetablePeriod(2, "Science", "10:15-11:00", breakAfter = false),
                    ),
                ),
            ),
        )
        val calendar = listOf(
            CalendarItem("2026-12-16", null, "PTM Day", CalendarKind.PTM),
            CalendarItem("2026-12-25", "2026-12-26", "Winter Break", CalendarKind.HOLIDAY),
        )
        val curriculum = listOf(
            CurriculumSubjectProgress("Math", 6, 10, 60, "Fractions", "2026-12-22"),
            CurriculumSubjectProgress("Art", 0, 0, 0),
        )
        val library = LibrarySummary(
            openLoans = listOf(LibraryLoanItem("Science Reader", "2026-12-12", overdue = true)),
            pendingFinePaise = 2000L,
        )

        composeRule.setContent {
            ThemedViewport(width = 320.dp, fontScale = if (active == 3) 2.0f else 1.0f, darkTheme = active % 2 == 1, isHindi = active == 1) {
                when (active) {
                    0 -> HomeworkScreen(
                        diaryEntries = sampleDiary(),
                        isHindi = false,
                        onBack = {},
                        onOpenDiaryDetail = {},
                        isDemoSession = false,
                        nowMsProvider = { fixedNowMs },
                        modifier = Modifier.fillMaxSize(),
                    )
                    1 -> TimetableScreen(
                        timetable = timetable,
                        classLabel = "6-A",
                        isHindi = true,
                        onBack = {},
                        isDemoSession = false,
                        nowMsProvider = { fixedNowMs },
                        enableLiveTicker = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                    2 -> SchoolCalendarScreen(
                        calendarItems = calendar,
                        isHindi = false,
                        onBack = {},
                        isDemoSession = false,
                        nowMsProvider = { fixedNowMs },
                        modifier = Modifier.fillMaxSize(),
                    )
                    3 -> CurriculumScreen(
                        curriculum = curriculum,
                        isHindi = false,
                        onBack = {},
                        isDemoSession = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                    else -> LibraryScreen(
                        library = library,
                        isHindi = false,
                        onBack = {},
                        isDemoSession = false,
                        nowMsProvider = { fixedNowMs },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("homework_search_input").assertIsDisplayed()

        composeRule.runOnUiThread { active = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("timetable_list").performScrollToNode(hasTestTag("timetable_period_card_1"))
        composeRule.onNodeWithTag("timetable_period_card_1").assertIsDisplayed()

        composeRule.runOnUiThread { active = 2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_list").performScrollToNode(hasTestTag("calendar_event_today_0"))
        composeRule.onNodeWithTag("calendar_event_today_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_detail_sheet").assertIsDisplayed()
        assertSingleScrollerInOverlay("calendar_detail_sheet")

        composeRule.runOnUiThread { active = 3 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("curriculum_subject_card_0").assertIsDisplayed()

        composeRule.runOnUiThread { active = 4 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_open_count_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("library_list").performScrollToNode(hasTestTag("library_loan_card_0"))
        composeRule.onNodeWithTag("library_loan_card_0").assertIsDisplayed()
    }

    @Test
    fun `ResultsScreen displays trend chip and single-scroller marks sheet`() {
        val results = listOf(
            ExamResult(
                "r2", "वार्षिक", "Final Term", "Term 2", "A", 88.0, "बहुत अच्छा", "Great work",
                listOf(SubjectMark("गणित", "Math", 90.0, 100, "A+"), SubjectMark("विज्ञान", "Science", 86.0, 100, "A")),
                176.0, 200, passed = true,
            ),
            ExamResult(
                "r1", "अर्धवार्षिक", "Mid Term", "Term 1", "B+", 80.0, "अच्छा", "Good",
                listOf(SubjectMark("गणित", "Math", 80.0, 100, "A")),
                80.0, 100, passed = true,
            ),
        )
        composeRule.setContent {
            ThemedViewport(width = 360.dp, darkTheme = true) {
                ResultsScreen(
                    results = results,
                    isHindi = false,
                    onResultDetailClosed = {},
                    isDemoSession = false,
                    onBack = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("results_trend_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("results_list").performScrollToNode(hasTestTag("open_result_button_r2"))
        composeRule.onNodeWithTag("open_result_button_r2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("result_detail_dialog").assertIsDisplayed()
        assertSingleScrollerInOverlay("result_detail_dialog")
        composeRule.onNodeWithTag("result_detail_close_button").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `BusTrackingScreen renders all six BusLiveState variants cleanly`() {
        val snap = BusLiveSnapshot(
            orgId = "o1",
            busKey = "b1",
            status = BusTripStatus.ACTIVE,
            shift = BusShift.MORNING,
            lat = 28.61,
            lng = 77.21,
            speedMps = 5.0,
            headingDeg = 90.0,
            accuracyM = 15.0,
            atStopOrder = 1,
            updatedAtMs = fixedNowMs,
        )
        val eta = BusEtaEstimate(minutes = 6, remainingDistanceMeters = 1500.0, approximate = true)
        val states = listOf(
            BusLiveState.NotAvailable,
            BusLiveState.WaitingNotStarted("07:15", BusShift.MORNING),
            BusLiveState.Live(snap, eta, ageMinutes = 1),
            BusLiveState.Stale(snap, eta, ageMinutes = 8),
            BusLiveState.Ended(snap.copy(status = BusTripStatus.ENDED), endedMinutesAgo = 5),
            BusLiveState.Denied(BusErrorCode.E_BUS_01),
        )
        val stops = listOf(
            StopTimelineItem(BusRouteStop(1, "s1", "Gate 1", "07:10", 28.61, 77.20), 1, StopProgressStatus.CURRENT, false),
            StopTimelineItem(BusRouteStop(2, "s2", "Main Park", "07:20", 28.62, 77.22), 2, StopProgressStatus.UPCOMING, true),
        )
        var currentLive by mutableStateOf<BusLiveState>(states.first())
        composeRule.setContent {
            ThemedViewport(width = 360.dp, isHindi = currentLive is BusLiveState.Stale) {
                BusTrackingScreen(
                    uiState = BusTrackingUiState(
                        busKey = "b1",
                        busName = "Bus 1",
                        busNumber = "DL01-AB-1234",
                        childStopName = "Main Park",
                        isFeatureEnabled = true,
                        liveState = currentLive,
                        stops = stops,
                        polyline = listOf(BusLatLng(28.61, 77.20), BusLatLng(28.62, 77.22)),
                        childStopIndex = 1,
                        googleMapsTarget = BusLatLng(28.61, 77.21),
                    ),
                    isHindi = currentLive is BusLiveState.Stale,
                    onBack = {},
                    onSelectShift = {},
                    onTapToContinue = {},
                    isOffline = currentLive is BusLiveState.NotAvailable,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        states.forEach { state ->
            composeRule.runOnUiThread { currentLive = state }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("bus_sheet_list").performScrollToNode(hasTestTag("bus_status_headline_card"))
            composeRule.onNodeWithTag("bus_status_headline_card").assertIsDisplayed()
        }
    }
}
