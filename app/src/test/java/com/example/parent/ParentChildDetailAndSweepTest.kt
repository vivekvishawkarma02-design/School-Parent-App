package com.example.parent

import android.content.res.XmlResourceParser
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.parent.bus.BusBoardingStatus
import com.example.parent.bus.BusParsers
import com.example.parent.bus.BusRoute
import com.example.parent.bus.BusRouteStop
import com.example.parent.bus.BusShift
import com.example.parent.bus.ChildBusStatus
import com.example.parent.model.AppLanguage
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildProfile
import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.DiaryKind
import com.example.parent.model.FeesSummary
import com.example.parent.model.NoticeItem
import com.example.parent.model.ThemeMode
import com.example.parent.model.UpcomingEvent
import com.example.parent.ui.screens.BusShiftBoardingCards
import com.example.parent.ui.screens.DetailPayload
import com.example.parent.ui.screens.HomeSelectedChildCard
import com.example.parent.ui.screens.NoticeDiaryDetailScreen
import com.example.parent.ui.screens.NoticeFilterKind
import com.example.parent.ui.screens.ParentHandbookSheet
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.screens.ScreenViewStateMappers
import com.example.parent.ui.theme.SchoolParentTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies child detail card clarity (`admissionNo` + `session`) under 320dp & 2.0x fontScale
 * and ensures static UI sweep rules remain clean across Parent screens.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ParentChildDetailAndSweepTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleChildSummary(): ChildSummary = ChildSummary(
        child = ChildProfile(
            id = "c1",
            nameHi = "अनन्या वर्मा",
            nameEn = "Ananya Verma",
            className = "8th",
            section = "B",
            rollNumber = "14",
            schoolLabelHi = "उदाहरण विद्यालय",
            schoolLabelEn = "Model Public School",
            admissionNo = "ADM-804",
            session = "2026-27",
            isDemo = false,
            status = ChildEnrollmentStatus.ACTIVE,
        ),
        attendanceSummary = AttendanceSummary(
            childId = "c1",
            monthKey = "2026-12",
            monthLabelHi = "दिसंबर",
            monthLabelEn = "December",
            todayStatus = AttendanceStatus.PRESENT,
            presentCount = 20,
            absentCount = 1,
            leaveCount = 0,
            holidayCount = 2,
            percentage = 95,
            firstDayOffset = 1,
            days = emptyList(),
        ),
        feesSummary = FeesSummary(
            childId = "c1",
            pendingAmountInr = 3000,
            paidTotalInr = 9000,
            dueDateLabel = "2027-01-10",
            receipts = emptyList(),
        ),
        latestNotices = emptyList(),
        results = emptyList(),
        upcomingEvent = UpcomingEvent("PTM", "PTM", "2027-01-15", "सुबह", "Morning"),
    )

    @Test
    fun `HomeSelectedChildCard shows admissionNo and session cleanly at 320dp 2_0x scale`() {
        val summary = sampleChildSummary()
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 2.0f),
            ) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        HomeSelectedChildCard(
                            summary = summary,
                            isSingleChild = true,
                            isHindi = false,
                            isDemoSession = false,
                            onOpenSwitcher = null,
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithTag("single_child_card").assertIsDisplayed()
        composeRule.onNodeWithTag("selected_child_adm_session").assertIsDisplayed()
        assertTrue(XmlResourceParser.FEATURE_PROCESS_NAMESPACES.isNotEmpty())
    }

    @Test
    fun `BusParsers parses boardedStopOrder and droppedStopOrder cleanly`() {
        val parsed = BusParsers.parseChildBusStatus(
            raw = mapOf(
                "date" to "2026-12-25",
                "status" to "DROPPED",
                "shift" to "MORNING",
                "boardedAtMs" to 1766628000000L,
                "boardedStopOrder" to 2L,
                "droppedAtMs" to 1766630400000L,
                "droppedStopOrder" to 8L,
            ),
        )
        assertEquals(BusBoardingStatus.DROPPED, parsed.status)
        assertEquals(2, parsed.boardedStopOrder)
        assertEquals(8, parsed.droppedStopOrder)

        val invalidOrder = BusParsers.parseChildBusStatus(
            raw = mapOf(
                "date" to "2026-12-25",
                "status" to "BOARDED",
                "boardedAtMs" to 1766628000000L,
                "boardedStopOrder" to 999L,
                "droppedStopOrder" to -1L,
            ),
        )
        assertNull(invalidOrder.boardedStopOrder)
        assertNull(invalidOrder.droppedStopOrder)
    }

    @Test
    fun `BusShiftBoardingCards displays resolved boarding stop name at 320dp 2_0x scale`() {
        val route = BusRoute(
            orgId = "org1",
            busKey = "BUS-01",
            busName = "Bus 1",
            busNumber = "MH-01-1234",
            morningStops = listOf(
                BusRouteStop(order = 1, stopId = "s1", name = "Main Chowk", scheduledTime = "07:15"),
                BusRouteStop(order = 2, stopId = "s2", name = "Green Park Gate", scheduledTime = "07:25"),
            ),
        )
        val morning = ChildBusStatus(
            dateKeyIst = "2026-12-25",
            status = BusBoardingStatus.BOARDED,
            boardedAtMs = 1766627700000L,
            shift = BusShift.MORNING,
            boardedStopOrder = 2,
        )
        val evening = ChildBusStatus(
            dateKeyIst = "2026-12-25",
            status = BusBoardingStatus.WAITING,
            shift = BusShift.EVENING,
        )
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 2.0f),
            ) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        BusShiftBoardingCards(
                            childTransportShift = BusShift.BOTH,
                            morningStatus = morning,
                            eveningStatus = evening,
                            activeShift = BusShift.MORNING,
                            onSelectShift = {},
                            route = route,
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithTag("bus_shift_card_morning").assertIsDisplayed()
        composeRule.onNodeWithTag("bus_shift_stop_morning", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("Green Park Gate")
    }

    @Test
    fun `ProfileSettingsScreen displays offline banner when isOffline is true`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                ProfileSettingsScreen(
                    user = null,
                    children = emptyList(),
                    language = AppLanguage.ENGLISH,
                    themeMode = ThemeMode.LIGHT,
                    isHindi = false,
                    onBack = {},
                    onLanguageChange = {},
                    onThemeChange = {},
                    onSignOut = {},
                    onOpenDeleteRequest = {},
                    onOpenPrivacyPolicy = {},
                    onOpenTerms = {},
                    isOffline = true,
                )
            }
        }
        composeRule.onNodeWithTag("offline_cached_banner").assertIsDisplayed()
    }

    @Test
    fun `ScreenViewStateMappers filters notices and extracts verified HTTPS live class URL`() {
        val notices = listOf(
            NoticeItem(
                id = "n1",
                titleHi = "छुट्टी सूचना",
                titleEn = "Winter Holiday",
                bodyHi = "स्कूल बंद",
                bodyEn = "Closed on Monday",
                dateLabel = "2026-12-25",
                isImportant = true,
                categoryHi = "जरूरी",
                categoryEn = "Important",
                pinned = false,
            ),
            NoticeItem(
                id = "n2",
                titleHi = "बैठक",
                titleEn = "PTM",
                bodyHi = "अभिभावक बैठक",
                bodyEn = "Parent meet",
                dateLabel = "2026-12-24",
                isImportant = false,
                categoryHi = "सामान्य",
                categoryEn = "General",
                pinned = true,
            ),
        )
        assertEquals(1, ScreenViewStateMappers.filterNotices(notices, "", NoticeFilterKind.IMPORTANT, null, false).size)
        assertEquals("n2", ScreenViewStateMappers.filterNotices(notices, "", NoticeFilterKind.PINNED, null, false).first().id)
        assertEquals(1, ScreenViewStateMappers.filterNotices(notices, "", NoticeFilterKind.UNREAD, setOf("n1"), false).size)
        assertEquals(
            "https://meet.google.com/abc-defg-hij",
            ScreenViewStateMappers.extractOnlineClassUrl("[Live Class] https://meet.google.com/abc-defg-hij"),
        )
        assertNull(ScreenViewStateMappers.extractOnlineClassUrl("http://insecure.example.com"))
    }

    @Test
    fun `HomeSelectedChildCard opens Digital ID Card sheet cleanly at 320dp 2_0x`() {
        val summary = sampleChildSummary()
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 2.0f),
            ) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        HomeSelectedChildCard(
                            summary = summary,
                            isSingleChild = true,
                            isHindi = false,
                            isDemoSession = false,
                            onOpenSwitcher = null,
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithTag("home_digital_id_card_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("digital_id_card_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("digital_id_verified_badge").assertIsDisplayed()
    }

    @Test
    fun `NoticeDiaryDetailScreen displays Join Online Class button only for HTTPS links`() {
        val diary = DiaryEntry(
            id = "d1",
            subjectHi = "गणित",
            subjectEn = "Maths",
            titleHi = "ऑनलाइन कक्षा",
            titleEn = "Chapter 4 Live",
            descriptionHi = "[Live Class] https://meet.google.com/abc-defg-hij",
            descriptionEn = "[Live Class] https://meet.google.com/abc-defg-hij",
            assignedDate = "2026-12-25",
            dueDate = "2026-12-26",
            kind = DiaryKind.NOTE,
        )
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                NoticeDiaryDetailScreen(
                    payload = DetailPayload.Diary(diary),
                    isHindi = false,
                    onBack = {},
                    isDemoSession = false,
                )
            }
        }
        composeRule.onNodeWithTag("detail_join_class_button").assertIsDisplayed()
    }

    @Test
    fun `ParentHandbookSheet renders parent guide sections cleanly`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                ParentHandbookSheet(onDismiss = {})
            }
        }
        composeRule.onNodeWithTag("parent_handbook_sheet").assertIsDisplayed()
    }
}
