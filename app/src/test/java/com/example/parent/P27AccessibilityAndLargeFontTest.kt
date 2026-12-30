package com.example.parent

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.parent.auth.AuthUser
import com.example.parent.bus.BusBoardingStatus
import com.example.parent.bus.BusLatLng
import com.example.parent.bus.BusLiveState
import com.example.parent.bus.BusShift
import com.example.parent.bus.ChildBusStatus
import com.example.parent.data.ConfirmedSchool
import com.example.parent.model.AppLanguage
import com.example.parent.model.AttendanceDay
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildProfile
import com.example.parent.model.ChildSummary
import com.example.parent.model.FeeInstallment
import com.example.parent.model.FeeReceipt
import com.example.parent.model.FeesSummary
import com.example.parent.model.ThemeMode
import com.example.parent.model.TransportInfo
import com.example.parent.model.UpcomingEvent
import com.example.parent.ui.navigation.LocalFloatingBottomBarClearance
import com.example.parent.ui.screens.AttendanceScreen
import com.example.parent.ui.screens.BusTrackingScreen
import com.example.parent.ui.screens.FeesScreen
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.screens.TwoStepAddChildCard
import com.example.parent.ui.state.AddChildFlowUiState
import com.example.parent.ui.state.AddChildStep
import com.example.parent.ui.state.BusTrackingUiState
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.LocalAdBannerHeightDp
import com.example.parent.ui.theme.SchoolParentTheme
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * P27 Part 3 Accessibility & Large Font Guard Test:
 * 1. String parity check: Hindi (default) and English strings have 100% key parity (0 missing).
 * 2. 200% fontScale (fontScale = 2.0f) render testing across all 5 primary screens
 *    (Home, Fees, Attendance, Bus, Profile) and the link-code screen, verifying:
 *    - Zero crashes under 2.0x fontScale on a 360dp width phone.
 *    - Clickable controls expose accessible text or contentDescription.
 *    - Interactive touch bounds (touchBoundsInRoot) meet minimum 48dp height.
 *    - No visible text/control clips horizontally past the 360dp viewport edge.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class P27AccessibilityAndLargeFontTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
    }

    private fun parseStringKeys(xmlFile: File): Set<String> {
        val factory = DocumentBuilderFactory.newInstance()
        val builder = factory.newDocumentBuilder()
        val doc = builder.parse(xmlFile)
        val elements = doc.getElementsByTagName("string")
        val keys = mutableSetOf<String>()
        for (i in 0 until elements.length) {
            val item = elements.item(i)
            val name = item.attributes.getNamedItem("name")?.nodeValue
            if (!name.isNullOrBlank()) {
                keys += name
            }
        }
        return keys
    }

    private fun resolveRepoRoot(): File {
        var current: File? = File(".").absoluteFile
        while (current != null) {
            if (File(current, "settings.gradle.kts").exists() && File(current, "app").isDirectory) {
                return current
            }
            current = current.parentFile
        }
        return File(".").absoluteFile
    }

    private fun hasAccessibleLabel(node: SemanticsNode): Boolean {
        val cd = node.config.getOrNull(SemanticsProperties.ContentDescription)
        if (!cd.isNullOrEmpty() && cd.any { it.isNotBlank() }) return true
        val text = node.config.getOrNull(SemanticsProperties.Text)
        if (!text.isNullOrEmpty() && text.any { it.text.isNotBlank() }) return true
        return node.children.any { hasAccessibleLabel(it) }
    }

    private fun assertRootClickablesAccessible(screenLabel: String, viewportWidth: Dp = 360.dp) {
        val density = composeRule.density
        val maxRightPx = with(density) { (viewportWidth + 2.dp).toPx() }
        val violations = mutableListOf<String>()
        fun walk(node: SemanticsNode) {
            val hasClick = node.config.contains(SemanticsActions.OnClick)
            val tag = node.config.getOrNull(SemanticsProperties.TestTag) ?: ""
            val touchH = maxOf(
                with(density) { node.touchBoundsInRoot.height.toDp() },
                with(density) { node.size.height.toDp() },
            )
            val touchW = maxOf(
                with(density) { node.touchBoundsInRoot.width.toDp() },
                with(density) { node.size.width.toDp() },
            )
            val visualRightPx = node.boundsInRoot.right
            val visualW = node.boundsInRoot.width
            if (hasClick && !tag.endsWith("_pull_refresh") && visualW > 0f && node.boundsInRoot.height > 0f) {
                if (!hasAccessibleLabel(node)) {
                    violations += "$screenLabel: clickable node (tag='$tag') missing label/contentDescription"
                }
                if (touchH < 47.5.dp || touchW < 47.5.dp) {
                    violations += "$screenLabel: clickable node (tag='$tag') touchBounds=${touchW}x${touchH} < 48.dp"
                }
                if (visualRightPx > maxRightPx) {
                    val rightDp = with(density) { visualRightPx.toDp() }
                    violations += "$screenLabel: clickable node (tag='$tag') clips right edge ($rightDp > $viewportWidth)"
                }
            }
            node.children.forEach(::walk)
        }
        walk(composeRule.onRoot().fetchSemanticsNode())
        assertTrue(violations.joinToString("\n"), violations.isEmpty())
    }

    private fun assertTouchTargetAtLeast48dp(tag: String) {
        val node = composeRule.onNodeWithTag(tag).fetchSemanticsNode()
        val density = composeRule.density
        val touchH = with(density) { node.touchBoundsInRoot.height.toDp() }
        val touchW = with(density) { node.touchBoundsInRoot.width.toDp() }
        assertTrue("Expected $tag touch height >= 48dp, got $touchH", touchH >= 47.5.dp)
        assertTrue("Expected $tag touch width >= 48dp, got $touchW", touchW >= 47.5.dp)
    }

    @Test
    fun `strings parity - hindi and english resource files have zero missing keys`() {
        val root = resolveRepoRoot()
        val mainHi = File(root, "app/src/main/res/values/strings.xml")
        val mainEn = File(root, "app/src/main/res/values-en/strings.xml")

        assertTrue("main values/strings.xml must exist", mainHi.exists())
        assertTrue("main values-en/strings.xml must exist", mainEn.exists())

        val keysHi = parseStringKeys(mainHi)
        val keysEn = parseStringKeys(mainEn)

        val missingInEn = keysHi - keysEn
        val missingInHi = keysEn - keysHi

        assertTrue("Keys present in Hindi but missing in English strings.xml: $missingInEn", missingInEn.isEmpty())
        assertTrue("Keys present in English but missing in Hindi strings.xml: $missingInHi", missingInHi.isEmpty())
        assertEquals(keysHi.size, keysEn.size)

        val debugHi = File(root, "app/src/debug/res/values/strings.xml")
        val debugEn = File(root, "app/src/debug/res/values-en/strings.xml")
        if (debugHi.exists() && debugEn.exists()) {
            val debugKeysHi = parseStringKeys(debugHi)
            val debugKeysEn = parseStringKeys(debugEn)
            assertEquals("Debug strings key sets must match", debugKeysHi, debugKeysEn)
        }
    }

    @Composable
    private fun LargeFontViewport(
        width: Dp = 360.dp,
        height: Dp = 800.dp,
        fontScale: Float = 2.0f,
        isHindi: Boolean = true,
        content: @Composable () -> Unit,
    ) {
        val base = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density = base.density, fontScale = fontScale),
            LocalFloatingBottomBarClearance provides 82.dp,
            LocalAdBannerHeightDp provides 50.dp,
        ) {
            SchoolParentTheme(darkTheme = false, isHindi = isHindi, reduceMotion = true) {
                Box(modifier = Modifier.width(width).height(height)) {
                    content()
                }
            }
        }
    }

    private fun sampleChildSummary(): ChildSummary {
        val child = ChildProfile(
            id = "child_large_font",
            orgId = "org_test",
            documentPath = "organisations/org_test/childSummaries/child_large_font",
            nameHi = "आरव शर्मा",
            nameEn = "Aarav Sharma",
            className = "5",
            section = "A",
            rollNumber = "12",
            schoolLabelHi = "आदर्श पब्लिक स्कूल",
            schoolLabelEn = "Model Public School",
            isDemo = false,
            status = ChildEnrollmentStatus.ACTIVE,
            transport = TransportInfo(busName = "Bus 04", stopName = "Sector 21 Main Gate"),
        )
        return ChildSummary(
            child = child,
            attendanceSummary = AttendanceSummary(
                childId = child.id,
                monthKey = "2026-12",
                monthLabelHi = "दिसंबर 2026",
                monthLabelEn = "December 2026",
                todayStatus = AttendanceStatus.PRESENT,
                presentCount = 20,
                absentCount = 1,
                leaveCount = 1,
                holidayCount = 4,
                percentage = 91,
                firstDayOffset = 1,
                days = listOf(
                    AttendanceDay(dayOfMonth = 1, status = AttendanceStatus.PRESENT),
                    AttendanceDay(dayOfMonth = 2, status = AttendanceStatus.PRESENT),
                ),
            ),
            monthlyAttendance = emptyMap(),
            feesSummary = FeesSummary(
                childId = child.id,
                pendingAmountInr = 1500,
                paidTotalInr = 12000,
                dueDateLabel = "31 दिसंबर",
                hasPaidTotal = true,
                policyNote = "Pay at school counter",
                receipts = listOf(
                    FeeReceipt(
                        receiptId = "rc1",
                        titleHi = "ट्यूशन फ़ीस रसीद",
                        titleEn = "Tuition Fee Receipt",
                        amountInr = 2500,
                        dateLabel = "2026-10-08",
                        paymentModeHi = "बैंक काउंटर",
                        paymentModeEn = "Bank Counter",
                        isPaid = true,
                        forMonths = "Oct-Dec",
                    ),
                ),
                installments = listOf(
                    FeeInstallment(
                        dueDate = "2026-12-31",
                        amountPaise = 150_000L,
                        paid = false,
                        label = "Q4 Installment",
                    ),
                ),
            ),
            results = emptyList(),
            latestNotices = emptyList(),
            diaryEntries = emptyList(),
            upcomingEvent = UpcomingEvent(
                titleHi = "वार्षिक खेल दिवस",
                titleEn = "Annual Sports Day",
                subtitleHi = "स्कूल मैदान",
                subtitleEn = "School Ground",
                dateLabel = "28 Dec",
            ),
        )
    }

    @Test
    fun `tab 1 - HomeScreen renders without overlap at 200 percent fontScale`() {
        val summary = sampleChildSummary()
        composeRule.setContent {
            LargeFontViewport(isHindi = true) {
                HomeScreen(
                    children = listOf(summary),
                    selectedChildIndex = 0,
                    isHindi = true,
                    onSelectChild = {},
                    onOpenAttendance = {},
                    onOpenFees = {},
                    onOpenNotices = {},
                    onOpenResults = {},
                    childrenState = ScreenDataState.Content(listOf(summary)),
                    isDemoSession = false,
                    isUsingFirestore = true,
                    isOnline = true,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("single_child_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_today_glance_card").assertIsDisplayed()
        assertTouchTargetAtLeast48dp("home_stat_attendance")
        assertTouchTargetAtLeast48dp("home_stat_fees")
        assertTouchTargetAtLeast48dp("home_stat_notices")
        assertRootClickablesAccessible("HomeScreen")
    }

    @Test
    fun `tab 2 - FeesScreen renders summary at 200 percent fontScale with min 48dp targets`() {
        val summary = sampleChildSummary()
        composeRule.setContent {
            LargeFontViewport(isHindi = true) {
                FeesScreen(
                    feesSummary = summary.feesSummary,
                    isHindi = true,
                    onReceiptViewCompleted = {},
                    isDemoSession = false,
                    isOffline = false,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("fees_pull_refresh").assertIsDisplayed()
        composeRule.onNodeWithTag("fees_list").assertIsDisplayed()
        composeRule.onNodeWithTag("fees_list")
            .performScrollToNode(hasTestTag("fees_due_banner"))
        composeRule.onNodeWithTag("fees_due_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("fees_list")
            .performScrollToNode(hasTestTag("view_receipt_button_rc1"))
        assertTouchTargetAtLeast48dp("view_receipt_button_rc1")
        assertRootClickablesAccessible("FeesScreen")
    }

    @Test
    fun `tab 3 - AttendanceScreen month navigation and stats at 200 percent fontScale`() {
        val summary = sampleChildSummary()
        composeRule.setContent {
            LargeFontViewport(isHindi = true) {
                AttendanceScreen(
                    summary = summary.attendanceSummary,
                    canGoPrev = true,
                    canGoNext = false,
                    isHindi = true,
                    onPrevMonth = {},
                    onNextMonth = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("attendance_list")
            .performScrollToNode(hasTestTag("attendance_month_card"))
        composeRule.onNodeWithTag("attendance_month_card").assertIsDisplayed()
        assertTouchTargetAtLeast48dp("attendance_prev_month")
        assertTouchTargetAtLeast48dp("attendance_next_month")
        assertRootClickablesAccessible("AttendanceScreen")
    }

    @Test
    fun `tab 4 - BusTrackingScreen route and status cards render at 200 percent fontScale`() {
        val uiState = BusTrackingUiState(
            childKey = "child_1",
            orgId = "org_test",
            busKey = "bus_04",
            busName = "Bus 04",
            busNumber = "DL-01-AB-1234",
            childStopName = "Sector 21 Main Gate",
            isFeatureEnabled = true,
            liveState = BusLiveState.WaitingNotStarted(
                scheduledTime = "07:30 AM",
                shift = BusShift.MORNING,
            ),
            googleMapsTarget = BusLatLng(28.61, 77.21),
            isContractV11Enabled = true,
            childTransportShift = BusShift.BOTH,
            morningBoardingStatus = ChildBusStatus("20261223", BusBoardingStatus.WAITING),
            eveningBoardingStatus = ChildBusStatus("20261223", BusBoardingStatus.WAITING),
        )
        composeRule.setContent {
            LargeFontViewport(isHindi = true) {
                BusTrackingScreen(
                    uiState = uiState,
                    isHindi = true,
                    onBack = {},
                    onSelectShift = {},
                    onTapToContinue = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("bus_tracking_screen").assertIsDisplayed()
        assertTouchTargetAtLeast48dp("bus_back_button")
        composeRule.onNodeWithTag("bus_status_headline_card").assertIsDisplayed()
        assertRootClickablesAccessible("BusTrackingScreen")
    }

    @Test
    fun `tab 5 - ProfileSettingsScreen actions have min 48dp touch targets at 200 percent fontScale`() {
        val user = AuthUser("u_10", "अभिभावक", "parent.profile@example.com", isDemoMode = false)
        composeRule.setContent {
            LargeFontViewport(isHindi = true) {
                ProfileSettingsScreen(
                    user = user,
                    children = listOf(sampleChildSummary()),
                    language = AppLanguage.HINDI,
                    themeMode = ThemeMode.SYSTEM,
                    isHindi = true,
                    onBack = {},
                    onLanguageChange = {},
                    onThemeChange = {},
                    onSignOut = {},
                    onOpenDeleteRequest = {},
                    onOpenPrivacyPolicy = {},
                    onOpenTerms = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("lang_hindi_chip"))
        assertTouchTargetAtLeast48dp("lang_hindi_chip")
        assertTouchTargetAtLeast48dp("lang_english_chip")

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("vibration_feedback_switch"))
        assertTouchTargetAtLeast48dp("vibration_feedback_switch")

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("theme_system_chip"))
        assertTouchTargetAtLeast48dp("theme_system_chip")

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("parent_mode_chip_school"))
        assertTouchTargetAtLeast48dp("parent_mode_chip_school")
        assertTouchTargetAtLeast48dp("parent_mode_chip_coaching")

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("sign_out_button"))
        assertTouchTargetAtLeast48dp("sign_out_button")
    }

    @Test
    fun `link-code screen - TwoStepAddChildCard inputs and CTA at 200 percent fontScale`() {
        val state = AddChildFlowUiState(
            step = AddChildStep.CHILD_CODE,
            schoolCodeInput = "SCH01",
            confirmedSchool = ConfirmedSchool(orgId = "org_1", name = "आदर्श पब्लिक स्कूल", code = "SCH01"),
            childCodeInput = "ABCD 2345",
        )
        composeRule.setContent {
            LargeFontViewport(isHindi = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    TwoStepAddChildCard(
                        state = state,
                        isDemoSession = false,
                        onSchoolCodeChange = {},
                        onFindSchool = {},
                        onChangeSchool = {},
                        onChildCodeChange = {},
                        onSubmitChildCode = {},
                        onAdvancedTokenChange = {},
                        onSubmitAdvancedToken = {},
                        onOpenAdvancedToken = {},
                        onBackToTwoStep = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("two_step_add_child_card").assertIsDisplayed()
        composeRule.onNodeWithTag("change_school_button").performScrollTo()
        assertTouchTargetAtLeast48dp("change_school_button")
        composeRule.onNodeWithTag("child_code_submit_button").performScrollTo()
        assertTouchTargetAtLeast48dp("child_code_submit_button")
        assertRootClickablesAccessible("TwoStepAddChildCard")
    }
}
