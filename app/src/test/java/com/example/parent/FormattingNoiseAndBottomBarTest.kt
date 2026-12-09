package com.example.parent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Home
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.example.parent.ads.BannerAdLoadState
import com.example.parent.ads.LiquidGlassAdBannerSlot
import com.example.parent.ads.LocalBannerAdTestState
import com.example.parent.auth.AuthUser
import com.example.parent.model.AppLanguage
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildProfile
import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.ExamResult
import com.example.parent.model.FeeDueItem
import com.example.parent.model.FeeReceipt
import com.example.parent.model.FeesSummary
import com.example.parent.model.NoticeItem
import com.example.parent.model.SubjectMark
import com.example.parent.model.ThemeMode
import com.example.parent.model.UpcomingEvent
import com.example.parent.ui.navigation.FloatingBarItem
import com.example.parent.ui.navigation.FloatingGlassBottomBar
import com.example.parent.ui.navigation.LocalFloatingBottomBarClearance
import com.example.parent.ui.screens.DetailPayload
import com.example.parent.ui.screens.FeesScreen
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.InfoPlaceholderScreen
import com.example.parent.ui.screens.InfoPlaceholderType
import com.example.parent.ui.screens.NoticeDiaryDetailScreen
import com.example.parent.ui.screens.NoticesAndDiaryScreen
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.screens.ResultsScreen
import com.example.parent.ui.theme.LocalGlassColors
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.SchoolParentTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en")
class FormattingNoiseAndBottomBarTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `architecture guard - zero RenderEffect, blur, RuntimeShader, dither, shadow, radial orbs, or grain noise in main source`() {
        val mainDir = locateMainSourceDir()
        assertTrue(mainDir.exists())
        val forbiddenPatterns = listOf(
            Regex("""\bRenderEffect\b"""),
            Regex("""\.blur\("""),
            Regex("""\bRuntimeShader\b"""),
            Regex("""\bisDither\b"""),
            Regex("""\.shadow\("""),
            Regex("""Brush\.radialGradient"""),
            Regex("""createBitmap\([^)]*noise"""),
        )
        val violations = mutableListOf<String>()
        mainDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val text = file.readText()
                forbiddenPatterns.forEach { pattern ->
                    if (pattern.containsMatchIn(text)) {
                        violations += "${file.name}: ${pattern.pattern}"
                    }
                }
            }
        assertTrue("Grain/blur/shadow shaders forbidden on cards/chips/bars: $violations", violations.isEmpty())
    }

    @Test
    fun `ParentDisplayFormatters formats ISO dates, timestamps, months, and Hindi cleanly`() {
        assertEquals("14 Dec 2026", ParentDisplayFormatters.formatDate("2026-12-14", isHindi = false))
        assertEquals("14 दिसंबर 2026", ParentDisplayFormatters.formatDate("2026-12-14", isHindi = true))
        assertEquals("14 दिसं 2026", ParentDisplayFormatters.formatDate("2026-12-14", isHindi = true, compact = true))

        assertEquals("5 Dec 2026", ParentDisplayFormatters.formatDate("05 Dec 2026", isHindi = false))
        assertEquals("5 दिसंबर 2026", ParentDisplayFormatters.formatDate("05 Dec 2026", isHindi = true))

        assertEquals("14 Dec 2026", ParentDisplayFormatters.formatDate("2026-12-14T08:30:00Z", isHindi = false))

        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.OCTOBER, 9, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals("9 Oct 2026", ParentDisplayFormatters.formatDateMs(cal.timeInMillis, isHindi = false))
        assertEquals("9 अक्टूबर 2026", ParentDisplayFormatters.formatDateMs(cal.timeInMillis, isHindi = true))

        assertEquals("December 2026", ParentDisplayFormatters.formatMonthYear("2026-12", isHindi = false))
        assertEquals("दिसंबर 2026", ParentDisplayFormatters.formatMonthYear("2026-12", isHindi = true))

        assertEquals("टर्म 1 • 2026–27", ParentDisplayFormatters.formatTermOrDate("Term 1 • 2026–27", isHindi = true))
        assertEquals("14 Oct 2026", ParentDisplayFormatters.formatTermOrDate("2026-10-14", isHindi = false))
    }

    @Test
    fun `ParentDisplayFormatters formatSchoolName shows full name, never orgId, and provides fallback`() {
        val childWithName = ChildProfile(
            id = "c1",
            nameHi = "आरव",
            nameEn = "Aarav",
            className = "6",
            section = "A",
            rollNumber = "1",
            schoolLabelHi = "सनराइज पब्लिक सीनियर सेकेंडरी स्कूल, जिला परिसर",
            schoolLabelEn = "Sunrise Public Senior Secondary School, District Campus",
            orgId = "ORG_01",
        )
        assertEquals(
            "Sunrise Public Senior Secondary School, District Campus",
            ParentDisplayFormatters.formatSchoolName(childWithName, isHindi = false),
        )
        assertEquals(
            "सनराइज पब्लिक सीनियर सेकेंडरी स्कूल, जिला परिसर",
            ParentDisplayFormatters.formatSchoolName(childWithName, isHindi = true),
        )

        val childWithOrgIdOnly = childWithName.copy(
            schoolLabelEn = "ORG_01",
            schoolLabelHi = "ORG_01",
        )
        assertEquals("School", ParentDisplayFormatters.formatSchoolName(childWithOrgIdOnly, isHindi = false))
        assertEquals("स्कूल", ParentDisplayFormatters.formatSchoolName(childWithOrgIdOnly, isHindi = true))
    }

    @Test
    fun `floating bottom bar pill opacity is in 0_80 to 0_88 and single bottom scrim renders cleanly`() {
        var darkNavAlpha = 0f
        var lightNavAlpha = 0f

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                lightNavAlpha = LocalGlassColors.current.navBarFill.alpha
            }
            SchoolParentTheme(darkTheme = true, isHindi = false, reduceMotion = true) {
                darkNavAlpha = LocalGlassColors.current.navBarFill.alpha
                Box(modifier = Modifier.width(360.dp).height(160.dp)) {
                    FloatingGlassBottomBar(
                        items = listOf(
                            FloatingBarItem("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
                            FloatingBarItem("fees", "Fees", Icons.Rounded.Home, Icons.Outlined.Home, "nav_fees"),
                        ),
                        selectedIndex = 0,
                        onSelect = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        assertTrue("Light navBarFill alpha ($lightNavAlpha) must be in 0.80f..0.88f", lightNavAlpha in 0.80f..0.88f)
        assertTrue("Dark navBarFill alpha ($darkNavAlpha) must be in 0.80f..0.88f", darkNavAlpha in 0.80f..0.88f)

        composeRule.onNodeWithTag("floating_bottom_bar_scrim").assertIsDisplayed()
        val scrimBounds = composeRule.onNodeWithTag("floating_bottom_bar_scrim").getBoundsInRoot()
        assertTrue(
            "Bottom scrim height (${scrimBounds.bottom - scrimBounds.top}) should be >= 96dp",
            (scrimBounds.bottom - scrimBounds.top) >= 96.dp,
        )
        composeRule.onNodeWithTag("floating_bottom_bar").assertIsDisplayed()
    }

    @Test
    fun `frameless ad banner reserves transparent 12dp top clearance above creative with exact adSize height`() {
        var reportedSlotHeight = 0.dp

        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, isHindi = false, reduceMotion = true) {
                CompositionLocalProvider(
                    LocalFloatingBottomBarClearance provides 82.dp,
                    LocalBannerAdTestState provides BannerAdLoadState.LOADED,
                ) {
                    Box(modifier = Modifier.width(360.dp)) {
                        LiquidGlassAdBannerSlot(
                            adUnitId = "ca-app-pub-3940256099942544/9214589741",
                            refreshTick = 0,
                            adsEnabled = true,
                            isOnline = true,
                            onSlotHeightChanged = { reportedSlotHeight = it },
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ad_banner_card").assertDoesNotExist()
        val containerBounds = composeRule.onNodeWithTag("ad_banner_container").getBoundsInRoot()
        val frameBounds = composeRule.onNodeWithTag("ad_banner_frame").getBoundsInRoot()
        val topMargin = frameBounds.top - containerBounds.top
        assertTrue(
            "Ad frame top clearance ($topMargin) must be >= 12dp for Test Ad label",
            topMargin >= 11.5.dp,
        )
        assertEquals(frameBounds.bottom - frameBounds.top, reportedSlotHeight)
        assertTrue("Reported slot height ($reportedSlotHeight) should be >= 50dp", reportedSlotHeight >= 50.dp)
    }

    @Test
    fun `HomeScreen and ProfileSettingsScreen format raw ISO dates cleanly and hide DemoBadge in production`() {
        val rawSummary = ChildSummary(
            child = ChildProfile(
                id = "c_raw",
                nameHi = "मीरा",
                nameEn = "Meera",
                className = "7",
                section = "B",
                rollNumber = "12",
                schoolLabelHi = "विद्या भवन उच्च माध्यमिक विद्यालय",
                schoolLabelEn = "Vidya Bhawan Senior Secondary School",
                orgId = "SCH_42",
                isDemo = true, // Even when child flag is true, production session isDemoSession=false hides DemoBadge
            ),
            attendanceSummary = AttendanceSummary(
                childId = "c_raw",
                monthKey = "2026-12",
                monthLabelHi = "2026-12",
                monthLabelEn = "2026-12",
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
                childId = "c_raw",
                pendingAmountInr = 2500,
                paidTotalInr = 10000,
                dueDateLabel = "2026-12-20",
                receipts = listOf(
                    FeeReceipt(
                        receiptId = "RCPT-1",
                        titleHi = "शिक्षण शुल्क",
                        titleEn = "Tuition",
                        amountInr = 10000,
                        dateLabel = "2026-12-05",
                        paymentModeHi = "नकद",
                        paymentModeEn = "Cash",
                        isPaid = true,
                    ),
                ),
                dueItems = listOf(FeeDueItem(label = "Term 2", amountInr = 2500, dueDateLabel = "2026-12-20")),
            ),
            latestNotices = listOf(
                NoticeItem(
                    id = "n_1",
                    titleHi = "शीतकालीन समय",
                    titleEn = "Winter Schedule",
                    bodyHi = "विवरण",
                    bodyEn = "Body",
                    dateLabel = "2026-12-14",
                    isImportant = true,
                    categoryHi = "शैक्षणिक",
                    categoryEn = "Academic",
                ),
            ),
            diaryEntries = listOf(
                DiaryEntry(
                    id = "d_1",
                    subjectHi = "विज्ञान",
                    subjectEn = "Science",
                    titleHi = "अध्याय 5",
                    titleEn = "Chapter 5",
                    descriptionHi = "नोट्स पढ़ें",
                    descriptionEn = "Read notes",
                    assignedDate = "2026-12-11",
                    dueDate = "2026-12-18",
                ),
            ),
            results = listOf(
                ExamResult(
                    resultId = "r_1",
                    examNameHi = "अर्धवार्षिक",
                    examNameEn = "Mid Term",
                    termLabel = "2026-10-14",
                    grade = "A",
                    percentage = 88.0,
                    remarksHi = "अच्छा",
                    remarksEn = "Good",
                    subjects = listOf(SubjectMark("गणित", "Math", 88, 100)),
                ),
            ),
            upcomingEvent = UpcomingEvent(
                titleHi = "वार्षिकोत्सव",
                titleEn = "Annual Day",
                dateLabel = "2026-12-28",
                subtitleHi = "मैदान",
                subtitleEn = "Ground",
            ),
        )

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HomeScreen(
                        children = listOf(rawSummary),
                        selectedChildIndex = 0,
                        isHindi = false,
                        onSelectChild = {},
                        onOpenAttendance = {},
                        onOpenFees = {},
                        onOpenNotices = {},
                        onOpenResults = {},
                        isDemoSession = false,
                        modifier = Modifier.height(540.dp),
                    )
                    ProfileSettingsScreen(
                        user = AuthUser("u1", "Parent", "p@example.com", isDemoMode = true),
                        children = listOf(rawSummary),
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
                        isDemoSession = false,
                        modifier = Modifier.height(220.dp),
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Vidya Bhawan Senior Secondary School", substring = true).assertIsDisplayed()
        assertFalse(
            "Raw orgId must never appear as school name",
            composeRule.onAllNodesWithText("SCH_42", substring = true).fetchSemanticsNodes().isNotEmpty(),
        )
        assertTrue(
            "Formatted due date '20 Dec 2026' should appear",
            composeRule.onAllNodesWithText("20 Dec 2026", substring = true).fetchSemanticsNodes().isNotEmpty(),
        )
        assertFalse(
            "Raw ISO due date '2026-12-20' must not appear on Home",
            composeRule.onAllNodesWithText("2026-12-20", substring = true).fetchSemanticsNodes().isNotEmpty(),
        )
        assertFalse(
            "DemoBadge must be hidden when isDemoSession=false",
            composeRule.onAllNodesWithText("DEMO", ignoreCase = true).fetchSemanticsNodes().isNotEmpty(),
        )
    }

    @Test
    fun `production session hides DemoBadge on InfoPlaceholderScreen`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                InfoPlaceholderScreen(
                    type = InfoPlaceholderType.PRIVACY_POLICY,
                    onBack = {},
                    isDemoSession = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        composeRule.waitForIdle()
        assertFalse(
            "InfoPlaceholderScreen must hide DemoBadge when isDemoSession=false",
            composeRule.onAllNodesWithText("DEMO", ignoreCase = true).fetchSemanticsNodes().isNotEmpty(),
        )
    }

    @Test
    fun `FeesScreen receipt dialog, ResultsScreen, NoticesAndDiary, and Detail format ISO dates cleanly`() {
        val fees = FeesSummary(
            childId = "c77",
            pendingAmountInr = 1500,
            paidTotalInr = 6000,
            dueDateLabel = "2026-12-20",
            receipts = listOf(
                FeeReceipt(
                    receiptId = "RCPT-77",
                    titleHi = "शिक्षण शुल्क",
                    titleEn = "Tuition Fee",
                    amountInr = 6000,
                    dateLabel = "2026-12-05",
                    paymentModeHi = "नकद",
                    paymentModeEn = "Cash",
                    isPaid = true,
                ),
            ),
            dueItems = listOf(FeeDueItem(label = "Bus Fee", amountInr = 1500, dueDateLabel = "2026-12-20")),
        )
        val notice = NoticeItem(
            id = "n77",
            titleHi = "बैठक",
            titleEn = "PTM",
            bodyHi = "9 बजे आएँ",
            bodyEn = "Join at 9 AM",
            dateLabel = "2026-12-14",
            isImportant = false,
            categoryHi = "सामान्य",
            categoryEn = "General",
        )
        val diary = DiaryEntry(
            id = "d77",
            subjectHi = "गणित",
            subjectEn = "Math",
            titleHi = "भिन्न",
            titleEn = "Fractions",
            descriptionHi = "अभ्यास 3 करें",
            descriptionEn = "Solve Ex 3",
            assignedDate = "2026-12-11",
            dueDate = "2026-12-18",
        )
        val results = listOf(
            ExamResult(
                resultId = "res77",
                examNameHi = "अर्धवार्षिक",
                examNameEn = "Half Yearly",
                termLabel = "2026-10-14",
                grade = "A",
                percentage = 89.0,
                remarksHi = "अच्छा",
                remarksEn = "Nice",
                subjects = emptyList(),
            ),
        )

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                Column {
                    FeesScreen(
                        feesSummary = fees,
                        isHindi = false,
                        onReceiptViewCompleted = {},
                        isDemoSession = false,
                        modifier = Modifier.height(340.dp),
                    )
                    ResultsScreen(
                        results = results,
                        isHindi = false,
                        onResultDetailClosed = {},
                        isDemoSession = false,
                        modifier = Modifier.height(160.dp),
                    )
                    NoticesAndDiaryScreen(
                        notices = listOf(notice),
                        diaryEntries = listOf(diary),
                        isHindi = false,
                        onOpenNoticeDetail = {},
                        onOpenDiaryDetail = {},
                        isDemoSession = false,
                        modifier = Modifier.height(220.dp),
                    )
                    NoticeDiaryDetailScreen(
                        payload = DetailPayload.Diary(diary),
                        isHindi = false,
                        onBack = {},
                        isDemoSession = false,
                        modifier = Modifier.height(160.dp),
                    )
                }
            }
        }

        composeRule.waitForIdle()
        assertFalse(
            "ISO dates must be formatted across Fees/Results/Notices/Detail",
            composeRule.onAllNodesWithText("2026-12-", substring = true).fetchSemanticsNodes().isNotEmpty(),
        )
        composeRule.onNodeWithTag("fees_list")
            .performScrollToNode(hasTestTag("view_receipt_button_RCPT-77"))
        composeRule.onNodeWithTag("view_receipt_button_RCPT-77").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("receipt_detail_dialog").assertIsDisplayed()
        composeRule.onNode(
            hasText("5 Dec 2026", substring = true) and hasAnyAncestor(hasTestTag("receipt_detail_dialog")),
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("receipt_detail_close_button").performClick()
    }

    private fun locateMainSourceDir(): File {
        val candidates = listOf(
            File("src/main/java"),
            File("app/src/main/java"),
        )
        return candidates.firstOrNull { it.exists() } ?: File("src/main/java")
    }
}
