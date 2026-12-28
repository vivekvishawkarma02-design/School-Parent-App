package com.example.parent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.parent.ads.BannerAdLoadState
import com.example.parent.ads.LiquidGlassAdBannerSlot
import com.example.parent.ads.LocalBannerAdTestState
import com.example.parent.auth.AuthUser
import com.example.parent.data.DataErrorKind
import com.example.parent.model.AppLanguage
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildProfile
import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.ExamResult
import com.example.parent.model.FeeDueItem
import com.example.parent.model.FeesSummary
import com.example.parent.model.NoticeItem
import com.example.parent.model.ThemeMode
import com.example.parent.model.UpcomingEvent
import com.example.parent.ui.design.AppTextButton
import com.example.parent.ui.design.ConfirmDialog
import com.example.parent.ui.design.DialogBodyScrollContainer
import com.example.parent.ui.design.FormModalSheetChrome
import com.example.parent.ui.feedback.AppFeedbackHost
import com.example.parent.ui.feedback.FeedbackController
import com.example.parent.ui.navigation.FloatingBarItem
import com.example.parent.ui.navigation.FloatingGlassBottomBar
import com.example.parent.ui.navigation.LocalFloatingBottomBarClearance
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.LearningHubScreen
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.SchoolParentTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlinx.coroutines.test.TestScope
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en")
class UiFoundationComposeAndGuardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun fiveTabs(isHindi: Boolean): List<FloatingBarItem> = listOf(
        FloatingBarItem("HOME", if (isHindi) "होम" else "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
        FloatingBarItem("LEARNING", if (isHindi) "पढ़ाई" else "Learning", Icons.Rounded.School, Icons.Outlined.School, "nav_learning"),
        FloatingBarItem("ATTENDANCE", if (isHindi) "हाज़िरी" else "Attendance", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_attendance"),
        FloatingBarItem("FEES", if (isHindi) "फ़ीस" else "Fees", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_fees"),
        FloatingBarItem("NOTICES", if (isHindi) "सूचनाएँ" else "Notices", Icons.Rounded.Campaign, Icons.Outlined.Campaign, "nav_notices", badgeCount = 3),
    )

    private fun sampleChild(id: String = "c1", nameEn: String = "Aarav", pending: Int = 1200): ChildSummary =
        ChildSummary(
            child = ChildProfile(
                id = id,
                nameHi = "आरव",
                nameEn = nameEn,
                className = "6",
                section = "A",
                rollNumber = "4",
                schoolLabelHi = "सूर्योदय विद्यालय",
                schoolLabelEn = "Sunrise Public School",
                orgId = "ORG1",
            ),
            attendanceSummary = AttendanceSummary(
                childId = id,
                monthKey = "2026-12",
                monthLabelHi = "दिसंबर 2026",
                monthLabelEn = "December 2026",
                todayStatus = AttendanceStatus.PRESENT,
                presentCount = 18,
                absentCount = 1,
                leaveCount = 0,
                holidayCount = 1,
                percentage = 95,
                firstDayOffset = 1,
                days = emptyList(),
            ),
            feesSummary = FeesSummary(
                childId = id,
                pendingAmountInr = pending,
                paidTotalInr = 8000,
                dueDateLabel = "2026-12-25",
                receipts = emptyList(),
                dueItems = if (pending > 0) listOf(FeeDueItem("Term 2", pending, "2026-12-25")) else emptyList(),
            ),
            latestNotices = listOf(
                NoticeItem("n1", "सूचना", "Notice", "विवरण", "Details", "2026-12-16", true, "सामान्य", "General"),
            ),
            diaryEntries = listOf(
                DiaryEntry("d1", "गणित", "Math", "अभ्यास 1", "Exercise 1", "हल करें", "Solve", "2026-12-16", "2026-12-16"),
            ),
            results = listOf(
                ExamResult("r1", "परीक्षा", "Mid Term", "Term 1", "A", 90.0, "अच्छा", "Good", emptyList()),
            ),
            upcomingEvent = UpcomingEvent("बैठक", "PTM", "2026-12-28", "सुबह 9 बजे", "9 AM"),
        )

    @Test
    fun `five-tab bar fits 320dp in Hindi and English at 1_3x and 2_0x font scale`() {
        var fontScale by mutableStateOf(1.3f)
        var isHindi by mutableStateOf(false)

        composeRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                SchoolParentTheme(darkTheme = false, isHindi = isHindi, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        FloatingGlassBottomBar(
                            items = fiveTabs(isHindi),
                            selectedIndex = 1,
                            onSelect = {},
                        )
                    }
                }
            }
        }

        val tags = listOf("nav_home", "nav_learning", "nav_attendance", "nav_fees", "nav_notices")
        val combos = listOf(false to 1.3f, false to 2.0f, true to 1.3f, true to 2.0f)
        combos.forEach { (hi, scale) ->
            composeRule.runOnUiThread {
                isHindi = hi
                fontScale = scale
            }
            composeRule.waitForIdle()
            tags.forEach { tag ->
                composeRule.onNodeWithTag(tag)
                    .assertIsDisplayed()
                    .assertWidthIsAtLeast(48.dp)
                    .assertHeightIsAtLeast(48.dp)
            }
        }
    }

    @Test
    fun `bottom cluster and ad banner remain transparent with zero scrim band`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                CompositionLocalProvider(
                    LocalFloatingBottomBarClearance provides 82.dp,
                    LocalBannerAdTestState provides BannerAdLoadState.LOADED,
                ) {
                    Box(modifier = Modifier.width(360.dp).height(200.dp)) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .testTag("test_bottom_cluster"),
                        ) {
                            LiquidGlassAdBannerSlot(
                                adUnitId = "ca-app-pub-3940256099942544/9214589741",
                                refreshTick = 0,
                                adsEnabled = true,
                                isOnline = true,
                                onSlotHeightChanged = {},
                            )
                            FloatingGlassBottomBar(
                                items = fiveTabs(isHindi = false),
                                selectedIndex = 0,
                                onSelect = {},
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_bottom_bar_scrim").assertDoesNotExist()
        composeRule.onNodeWithTag("floating_bottom_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("ad_banner_frame").assertIsDisplayed()

        val clusterNode = composeRule.onNodeWithTag("test_bottom_cluster", useUnmergedTree = true)
            .fetchSemanticsNode()
        val offenders = mutableListOf<String>()
        fun walk(node: SemanticsNode, insideFloatingBar: Boolean) {
            val tag = node.config.getOrNull(SemanticsProperties.TestTag)
            val nowInsideBar = insideFloatingBar || tag == "floating_bottom_bar"
            if (!nowInsideBar) {
                val mods = node.layoutInfo.getModifierInfo().map { it.modifier.toString() }
                val hasBgOrBorder = mods.any {
                    it.contains("Background", ignoreCase = true) || it.contains("Border", ignoreCase = true)
                }
                if (hasBgOrBorder) {
                    offenders += "tag=${tag ?: "<untagged>"} mods=${mods.filter { it.contains("Background", true) || it.contains("Border", true) }}"
                }
            }
            node.children.forEach { walk(it, nowInsideBar) }
        }
        walk(clusterNode, insideFloatingBar = false)
        assertTrue("Bottom cluster surround and ad_banner_frame must have no Background/Border: $offenders", offenders.isEmpty())
    }

    @Test
    fun `ConfirmDialog uses transparent action row and executes action before dismiss`() {
        val events = mutableListOf<String>()
        var open by mutableStateOf(true)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                if (open) {
                    ConfirmDialog(
                        title = "Confirm action",
                        message = "Proceed now?",
                        confirmLabel = "Confirm",
                        onConfirm = { events += "confirm" },
                        onDismiss = {
                            events += "dismiss"
                            open = false
                        },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val actionRow = composeRule.onNodeWithTag("short_dialog_action_row", useUnmergedTree = true)
            .fetchSemanticsNode()
        val actionMods = actionRow.layoutInfo.getModifierInfo().map { it.modifier.toString() }
        assertFalse(
            "short_dialog_action_row must have no Background/Border: $actionMods",
            actionMods.any { it.contains("Background", true) || it.contains("Border", true) },
        )

        composeRule.onNodeWithTag("confirm_dialog_accept").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("confirm", "dismiss"), events)
        composeRule.onNodeWithTag("confirm_dialog").assertDoesNotExist()
    }

    @Test
    fun `FormModalSheetChrome action row has no Background or Border modifier`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                FormModalSheetChrome(
                    title = "Sample Sheet",
                    subtitle = "Subtitle",
                    onDismissRequest = {},
                    testTag = "sample_sheet",
                    actions = { AppTextButton(text = "Done", onClick = {}) },
                ) {
                    Text("Body")
                }
            }
        }

        composeRule.waitForIdle()
        val actionRow = composeRule.onNodeWithTag("sample_sheet_action_row", useUnmergedTree = true)
            .fetchSemanticsNode()
        val mods = actionRow.layoutInfo.getModifierInfo().map { it.modifier.toString() }
        assertFalse(
            "sample_sheet_action_row must have no Background/Border: $mods",
            mods.any { it.contains("Background", true) || it.contains("Border", true) },
        )
    }

    @Test
    fun `nested DialogBodyScrollContainer throws IllegalStateException in debug`() {
        var caught: Throwable? = null
        try {
            composeRule.setContent {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    DialogBodyScrollContainer {
                        DialogBodyScrollContainer {
                            Text("Nested")
                        }
                    }
                }
            }
            composeRule.waitForIdle()
        } catch (t: Throwable) {
            caught = t
        }
        assertNotNull("Expected IllegalStateException on nested DialogBodyScrollContainer", caught)
        assertTrue(caught is IllegalStateException)
    }

    @Test
    fun `LearningHubScreen renders content, empty, loading, and error states`() {
        val child = sampleChild()
        var state by mutableStateOf<ScreenDataState<List<ChildSummary>>>(ScreenDataState.Content(listOf(child)))

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                LearningHubScreen(
                    selectedChild = if (state is ScreenDataState.Content) child else null,
                    childrenState = state,
                    diaryEntries = child.diaryEntries,
                    results = child.results,
                    doneHomeworkIds = emptySet(),
                    isHindi = false,
                    isOnline = true,
                    isFromCache = false,
                    isRefreshing = false,
                    isDemoSession = false,
                    requiresAppUpdate = false,
                    dataErrorKind = DataErrorKind.GENERIC,
                    nowMsProvider = { 1_797_400_000_000L },
                    onRefresh = {},
                    onRetry = {},
                    onOpenHomework = {},
                    onOpenCurriculum = {},
                    onOpenTimetable = {},
                    onOpenCalendar = {},
                    onOpenResults = {},
                    onOpenLibrary = {},
                    onOpenAddChild = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("learning_card_homework").assertIsDisplayed()
        composeRule.onNodeWithTag("learning_hub_list").performScrollToNode(hasTestTag("learning_card_library"))
        composeRule.onNodeWithTag("learning_card_library").assertIsDisplayed()

        composeRule.runOnUiThread { state = ScreenDataState.Loading }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("learning_hub_loading").assertIsDisplayed()

        composeRule.runOnUiThread { state = ScreenDataState.Empty }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("learning_hub_empty").assertIsDisplayed()

        composeRule.runOnUiThread { state = ScreenDataState.Error }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("learning_hub_error").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "en-w412dp-h915dp")
    fun `HomeScreen renders today 2x2 stats, fee due banner, no duplicate school strip, and switcher`() {
        val c1 = sampleChild("c1", "Aarav", pending = 1500)
        val c2 = sampleChild("c2", "Meera", pending = 0)
        var selected by mutableStateOf(0)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                HomeScreen(
                    children = listOf(c1, c2),
                    selectedChildIndex = selected,
                    isHindi = false,
                    onSelectChild = { selected = it },
                    onOpenAttendance = {},
                    onOpenFees = {},
                    onOpenNotices = {},
                    onOpenResults = {},
                    isDemoSession = false,
                    onOpenAddChild = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_today_glance_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_stat_attendance").assertIsDisplayed()
        composeRule.onNodeWithTag("home_stat_homework").assertIsDisplayed()
        composeRule.onNodeWithTag("home_stat_fees").assertIsDisplayed()
        composeRule.onNodeWithTag("home_stat_notices").assertIsDisplayed()
        composeRule.onNodeWithTag("school_meta_banner_card").assertDoesNotExist()
        composeRule.onNodeWithTag("home_list").performScrollToNode(hasTestTag("home_fee_due_banner"))
        composeRule.onNodeWithTag("home_fee_due_banner").assertIsDisplayed()

        composeRule.onNodeWithTag("home_list").performScrollToNode(
            hasTestTag("selected_child_card") or hasTestTag("single_child_card"),
        )
        composeRule.onNode(hasTestTag("selected_child_card") or hasTestTag("single_child_card")).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("child_switcher_item_c2").performClick()
        composeRule.waitForIdle()
        assertEquals(1, selected)
        assertTrue(composeRule.onAllNodesWithTag("home_fee_due_banner").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `ProfileSettingsScreen shows grouped sections and toggles vibration feedback`() {
        val child = sampleChild()
        var vibration by mutableStateOf(true)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                ProfileSettingsScreen(
                    user = AuthUser("u1", "Parent", "p@example.com", isDemoMode = false),
                    children = listOf(child),
                    language = AppLanguage.ENGLISH,
                    themeMode = ThemeMode.SYSTEM,
                    isHindi = false,
                    onBack = {},
                    onLanguageChange = {},
                    onThemeChange = {},
                    onSignOut = {},
                    onOpenDeleteRequest = {},
                    onOpenPrivacyPolicy = {},
                    onOpenTerms = {},
                    isDemoSession = false,
                    vibrationEnabled = vibration,
                    onVibrationToggle = { vibration = it },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("vibration_feedback_switch"))
        composeRule.onNodeWithTag("vibration_feedback_switch").performClick()
        composeRule.waitForIdle()
        assertFalse(vibration)

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("profile_checks_heading"))
        composeRule.onNodeWithTag("profile_checks_heading").assertIsDisplayed()

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("profile_data_heading"))
        composeRule.onNodeWithTag("profile_data_heading").assertIsDisplayed()
    }

    @Test
    fun `static guards enforce dialogs, language toggle placement, strings, bang-bang, names, and line caps`() {
        val appDir = locateAppDir()
        val mainJava = File(appDir, "src/main/java")
        val srcDir = File(appDir, "src")
        val mainKt = mainJava.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue(mainKt.isNotEmpty())

        // 1. Zero raw AlertDialog( in app/src/main/java
        val alertHits = mainKt.filter { it.readText().contains("AlertDialog(") }.map { it.name }
        assertTrue("Raw AlertDialog( forbidden in main source: $alertHits", alertHits.isEmpty())

        // 2. Language toggle chips only in ProfileSettingsScreen.kt
        val langChipHits = mainKt.filter { f ->
            val t = f.readText()
            t.contains("lang_hindi_chip") || t.contains("lang_english_chip")
        }.map { it.name }
        assertEquals(listOf("ProfileSettingsScreen.kt"), langChipHits)

        // 3. Zero Devanagari + bracketed ASCII double-language strings in values/ and values-en/
        val doubleLangRegex = Regex("""[\u0900-\u097F]+\s*\([A-Za-z][^)]*\)""")
        listOf("src/main/res/values/strings.xml", "src/main/res/values-en/strings.xml").forEach { rel ->
            val file = File(appDir, rel)
            val bad = file.readLines().mapIndexedNotNull { idx, line ->
                if (doubleLangRegex.containsMatchIn(line)) "$rel:${idx + 1}: ${line.trim()}" else null
            }
            assertTrue("Double-language strings found: $bad", bad.isEmpty())
        }

        // 4. Zero !! on Target/State/dialog/confirm refs inside onConfirm/onClick/onDismiss in ui/
        val uiDir = File(mainJava, "com/example/parent/ui")
        val bangBangRegex = Regex(
            """\b(?:onConfirm|onClick|onDismiss|onDismissRequest)\s*=\s*\{[^}]*\b[A-Za-z0-9_]*(?:Target|State|Dialog|Confirm|Pending)[A-Za-z0-9_]*!!""",
            setOf(RegexOption.DOT_MATCHES_ALL),
        )
        val bangHits = uiDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.filter {
            bangBangRegex.containsMatchIn(it.readText())
        }.map { it.name }.toList()
        assertTrue("Unsafe !! inside dialog/action lambdas: $bangHits", bangHits.isEmpty())

        // 5. Zero *Phase* filenames in app/src
        val phaseFiles = srcDir.walkTopDown()
            .filter { it.isFile && it.name.contains("phase", ignoreCase = true) }
            .map { it.name }
            .toList()
        assertTrue("Filenames containing 'Phase' are forbidden: $phaseFiles", phaseFiles.isEmpty())

        // 6. File-size caps
        val designDir = File(mainJava, "com/example/parent/ui/design").canonicalPath
        mainKt.forEach { file ->
            val count = file.readLines().size
            when {
                file.name == "ParentAppViewModel.kt" -> assertTrue(
                    "ParentAppViewModel.kt=$count must be <= 1500",
                    count <= 1500,
                )
                file.name == "SchoolParentApp.kt" -> assertTrue(
                    "SchoolParentApp.kt=$count must be < 900",
                    count < 900,
                )
                file.canonicalPath.startsWith(designDir) -> assertTrue(
                    "ui/design/${file.name}=$count must be < 400",
                    count < 400,
                )
                else -> assertTrue(
                    "${file.name}=$count must be <= 1200",
                    count <= 1200,
                )
            }
        }
    }

    @Test
    fun `narrow 320dp at 2_0x fontScale keeps feedback banner message and action inside bounds`() {
        val controller = FeedbackController(scope = TestScope())
        controller.showSuccess(
            message = "यह एक अत्यंत लंबा अभिभावक संदेश है ताकि 320dp स्क्रीन और दोगुने फ़ॉन्ट स्केल पर भी कोई बटन बाहर न कटे।",
            actionLabel = "विवरण देखें",
            onAction = {},
        )

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = baseDensity.density,
                    fontScale = 2.0f,
                ),
            ) {
                SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp).height(240.dp)) {
                        AppFeedbackHost(controller = controller)
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("feedback_banner_text").assertIsDisplayed()
        composeRule.onNodeWithTag("feedback_banner_action").assertIsDisplayed()

        val textBounds = composeRule.onNodeWithTag("feedback_banner_text").getUnclippedBoundsInRoot()
        val actionBounds = composeRule.onNodeWithTag("feedback_banner_action").getUnclippedBoundsInRoot()
        assertTrue(
            "Feedback text must fit inside 320dp width: ${textBounds.left}..${textBounds.right}",
            textBounds.left >= 0.dp && textBounds.right <= 320.dp,
        )
        assertTrue(
            "Feedback action button must fit inside 320dp width: ${actionBounds.left}..${actionBounds.right}",
            actionBounds.left >= 0.dp && actionBounds.right <= 320.dp,
        )
        assertTrue(
            "Action button must stack below feedback text on narrow screens: actionTop=${actionBounds.top}, textBottom=${textBounds.bottom}",
            actionBounds.top >= textBounds.bottom - 2.dp,
        )
    }

    @Test
    fun `fees multi template card renders live slip preview inside 320dp at 1_5x fontScale`() {
        val sampleFees = FeesSummary(
            childId = "c1",
            pendingAmountInr = 1500,
            paidTotalInr = 3500,
            dueDateLabel = "15 Jan",
            receipts = emptyList(),
        )
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = baseDensity.density,
                    fontScale = 1.5f,
                ),
            ) {
                SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        com.example.parent.ui.screens.FeesMultiTemplateAndGatewayCard(
                            feesSummary = sampleFees,
                            isHindi = true,
                            gatewayEnabled = true,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("parent_fees_template_card").assertIsDisplayed()
        composeRule.onNodeWithTag("parent_fees_template_preview").assertIsDisplayed()
        val previewBounds = composeRule.onNodeWithTag("parent_fees_template_preview").getUnclippedBoundsInRoot()
        assertTrue(
            "Fee slip preview must stay within 320dp width: ${previewBounds.left}..${previewBounds.right}",
            previewBounds.left >= 0.dp && previewBounds.right <= 320.dp,
        )
    }

    private fun locateAppDir(): File {
        val candidates = listOf(File("."), File("app"))
        return candidates.first { File(it, "src/main/java").exists() }
    }
}
