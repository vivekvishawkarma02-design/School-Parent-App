package com.example.parent

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.parent.ads.AdsController
import com.example.parent.auth.AuthGateway
import com.example.parent.auth.AuthUser
import com.example.parent.auth.SignInResult
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.ParentFirestoreProvider
import com.example.parent.data.PreparedLinkConfirmation
import com.example.parent.model.AppLanguage
import com.example.parent.model.AttendanceDay
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildProfile
import com.example.parent.model.ChildSummary
import com.example.parent.model.DebugDataSourceOverride
import com.example.parent.model.DiaryEntry
import com.example.parent.model.ExamResult
import com.example.parent.model.FeesSummary
import com.example.parent.model.ThemeMode
import com.example.parent.model.TransportInfo
import com.example.parent.model.UpcomingEvent
import com.example.parent.network.ConnectivityMonitor
import com.example.parent.ui.navigation.SchoolParentApp
import com.example.parent.ui.screens.AddChildDialog
import com.example.parent.ui.screens.AttendanceScreen
import com.example.parent.ui.screens.FeesScreen
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.LinkChildConfirmationDialog
import com.example.parent.ui.screens.LinkChildFormCard
import com.example.parent.ui.screens.NoticesAndDiaryScreen
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.screens.ResultsScreen
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.SchoolParentTheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ParentRealUiStatesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var app: Application

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        app = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun partialChild(): ChildSummary {
        val child = ChildProfile(
            id = "ck_live_1",
            orgId = "org_1",
            documentPath = "organisations/org_1/childSummaries/ck_live_1",
            nameHi = "रोहन शर्मा",
            nameEn = "Rohan Sharma",
            className = "8",
            section = "",
            rollNumber = "",
            schoolLabelHi = "",
            schoolLabelEn = "",
            isDemo = false,
            status = ChildEnrollmentStatus.ACTIVE,
            updatedAtMs = 1797244800000L,
            transport = TransportInfo(busName = "Bus 4", stopName = "Station Gate"),
        )
        return ChildSummary(
            child = child,
            attendanceSummary = AttendanceSummary(
                childId = child.id,
                monthKey = "2026-12",
                monthLabelHi = "दिसंबर 2026",
                monthLabelEn = "December 2026",
                todayStatus = AttendanceStatus.PRESENT,
                presentCount = 10,
                absentCount = 0,
                leaveCount = 0,
                holidayCount = 1,
                percentage = 91,
                firstDayOffset = 0,
                days = listOf(AttendanceDay(1, AttendanceStatus.PRESENT)),
            ),
            monthlyAttendance = emptyMap(),
            feesSummary = FeesSummary(
                childId = child.id,
                pendingAmountInr = 0,
                paidTotalInr = 0,
                dueDateLabel = "",
                receipts = emptyList(),
            ),
            results = emptyList(),
            latestNotices = emptyList(),
            diaryEntries = emptyList(),
            upcomingEvent = UpcomingEvent("", "", "", "", ""),
        )
    }

    @Test
    fun `home renders partial child transport timestamp and cached offline banner cleanly at 320dp 1_3x`() {
        val summary = partialChild()
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(
                        modifier = Modifier
                            .width(320.dp)
                            .fillMaxHeight(),
                    ) {
                        HomeScreen(
                            children = listOf(summary),
                            selectedChildIndex = 0,
                            isHindi = false,
                            onSelectChild = {},
                            onOpenAttendance = {},
                            onOpenFees = {},
                            onOpenNotices = {},
                            onOpenResults = {},
                            childrenState = ScreenDataState.Content(listOf(summary)),
                            isDemoSession = false,
                            isUsingFirestore = true,
                            isOnline = false,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("offline_cached_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("single_child_card").assertIsDisplayed()
        composeRule.onNodeWithText("Class 8").assertIsDisplayed()
        composeRule.onNodeWithTag("home_transport_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("home_last_updated_text").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `all detail screens render empty states gracefully without crashes`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                Box(modifier = Modifier.width(320.dp)) {
                    FeesScreen(
                        feesSummary = null,
                        isHindi = false,
                        onReceiptViewCompleted = {},
                        feesState = ScreenDataState.Empty,
                        isDemoSession = false,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fees_empty_state").assertIsDisplayed()
    }

    @Test
    fun `attendance results and notices empty states render cleanly`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, isHindi = true, reduceMotion = true) {
                AttendanceScreen(
                    summary = null,
                    canGoPrev = false,
                    canGoNext = false,
                    isHindi = true,
                    onPrevMonth = {},
                    onNextMonth = {},
                    attendanceState = ScreenDataState.Empty,
                    isDemoSession = false,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("attendance_empty_state").assertIsDisplayed()
    }

    @Test
    fun `results and notices empty states render cleanly`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                ResultsScreen(
                    results = emptyList(),
                    isHindi = false,
                    onResultDetailClosed = {},
                    resultsState = ScreenDataState.Empty,
                    isDemoSession = false,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("results_empty_state").assertIsDisplayed()
    }

    @Test
    fun `notices and diary empty states render cleanly`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                NoticesAndDiaryScreen(
                    notices = emptyList(),
                    diaryEntries = emptyList(),
                    isHindi = false,
                    onOpenNoticeDetail = {},
                    onOpenDiaryDetail = {},
                    noticesState = ScreenDataState.Empty,
                    diaryState = ScreenDataState.Empty,
                    isDemoSession = false,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notices_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_diary_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diary_empty_state").assertIsDisplayed()
    }

    @Test
    fun `profile renders Add child Remove my access and Debug source override chips cleanly`() {
        var addClicks = 0
        var removeClicks = 0
        var lastOverride: DebugDataSourceOverride? = null
        val summary = partialChild()

        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, isHindi = true, reduceMotion = true) {
                Box(modifier = Modifier.width(320.dp).fillMaxHeight()) {
                    ProfileSettingsScreen(
                        user = AuthUser("u1", "Parent", "p@example.com", isDemoMode = false),
                        children = listOf(summary),
                        language = AppLanguage.HINDI,
                        themeMode = ThemeMode.DARK,
                        isHindi = true,
                        onBack = {},
                        onLanguageChange = {},
                        onThemeChange = {},
                        onSignOut = {},
                        onOpenDeleteRequest = {},
                        onOpenPrivacyPolicy = {},
                        onOpenTerms = {},
                        isDebugBuild = true,
                        isDemoSession = false,
                        isUsingFirestore = true,
                        onOpenAddChildDialog = { addClicks += 1 },
                        onRemoveChildAccess = { removeClicks += 1 },
                        debugDataSourceOverride = DebugDataSourceOverride.AUTO,
                        onDebugDataSourceOverrideChange = { lastOverride = it },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("remove_child_access_ck_live_1"))
        composeRule.onNodeWithTag("remove_child_access_ck_live_1").performClick()

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("profile_add_child_button"))
        composeRule.onNodeWithTag("profile_add_child_button").performClick()

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("dev_source_firestore_chip"))
        composeRule.onNodeWithTag("dev_source_firestore_chip").performClick()

        assertEquals(1, removeClicks)
        assertEquals(1, addClicks)
        assertEquals(DebugDataSourceOverride.FIRESTORE, lastOverride)
    }

    @Test
    fun `add child dialog submits normalized code at 320dp 1_3x`() {
        var submitted = 0
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                    AddChildDialog(
                        codeInput = "org_1~ABCD2345",
                        onCodeInputChange = {},
                        onSubmitCode = { submitted += 1 },
                        onDismiss = {},
                        isSubmitting = false,
                        errorMessage = null,
                        cooldownRemainingMinutes = 0,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_child_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("link_child_paste_button").assertIsDisplayed()
        composeRule.onNodeWithTag("link_child_submit_button").performClick()
        assertEquals(1, submitted)
    }

    @Test
    fun `SchoolParentApp allows browsing cached records offline once unlocked`() = runTest {
        val connectivity = object : ConnectivityMonitor {
            val state = MutableStateFlow(false)
            override val isOnline: StateFlow<Boolean> = state
            override fun refreshStatus(): Boolean = false
            override fun start() {}
            override fun stop() {}
        }
        val auth = object : AuthGateway {
            private val u = AuthUser("u1", "Parent", "p@example.com", isDemoMode = false)
            override fun isFirebaseConfigured(): Boolean = true
            override fun resolveWebClientId(): String = "web"
            override fun currentSignedInUser(): AuthUser = u
            override suspend fun signInWithGoogle(activityContext: Context): SignInResult = SignInResult.Success(u)
            override suspend fun signOut() {}
        }
        val vm = ParentAppViewModel(
            application = app,
            dataSource = FakeParentDataSource(),
            authGateway = auth,
            connectivityMonitor = connectivity,
            preferences = null,
            adsController = AdsController(),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()
        assertTrue(vm.uiState.value.children.isNotEmpty())

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                SchoolParentApp(uiState = vm.uiState.value, viewModel = vm)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("offline_blocking_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("offline_cached_banner").assertIsDisplayed()
    }

    @Test
    fun `ParentAppViewModel line count named database id and zero school names invariant`() {
        val root = locateProjectRoot()
        val vmFile = File(root, "app/src/main/java/com/example/parent/ui/state/ParentAppViewModel.kt")
        assertTrue(vmFile.exists())
        val lineCount = vmFile.readLines().size
        assertTrue("ParentAppViewModel has $lineCount lines (limit <= 1500)", lineCount <= 1500)

        assertEquals(
            "ai-studio-android-cpirepor-c096c7ab-e70c-4a6e-a857-45480b7c6954",
            ParentFirestoreProvider.NAMED_DATABASE_ID,
        )

        val stringsHi = File(root, "app/src/main/res/values/strings.xml").readText()
        val stringsEn = File(root, "app/src/main/res/values-en/strings.xml").readText()
        listOf("Sunrise", "Vidyalaya", "Convent", "DPS", "St. ").forEach { forbidden ->
            assertFalse(stringsHi.contains(forbidden, ignoreCase = true))
            assertFalse(stringsEn.contains(forbidden, ignoreCase = true))
        }
    }

    @Test
    fun `30d attendance renders cleanly without calendar grid at 320dp 1_3x`() {
        val attendance30d = AttendanceSummary(
            childId = "c1",
            monthKey = "2026-12",
            monthLabelHi = "दिसंबर 2026",
            monthLabelEn = "December 2026",
            todayStatus = AttendanceStatus.NO_DATA,
            presentCount = 18,
            absentCount = 1,
            leaveCount = 1,
            holidayCount = 0,
            percentage = 90,
            firstDayOffset = 0,
            days = emptyList(),
            totalDays30d = 22,
            lastMarkedDate = "2026-12-12",
        )

        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        AttendanceScreen(
                            summary = attendance30d,
                            canGoPrev = false,
                            canGoNext = false,
                            isHindi = false,
                            onPrevMonth = {},
                            onNextMonth = {},
                            isDemoSession = false,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("attendance_empty_state").assertDoesNotExist()
        composeRule.onNodeWithTag("attendance_prev_month").assertDoesNotExist()
        composeRule.onNodeWithTag("attendance_30d_meta_row").assertIsDisplayed()
        composeRule.onNodeWithText("Last 30 days summary").assertIsDisplayed()
        composeRule.onNodeWithText("Total days: 22").assertIsDisplayed()
    }

    @Test
    fun `fees paise and lastReceiptNo render cleanly at 320dp 1_3x`() {
        val feesWithLastReceipt = FeesSummary(
            childId = "c1",
            pendingAmountInr = 125,
            paidTotalInr = 2850,
            dueDateLabel = "2026-12-20",
            receipts = emptyList(),
            totalDuePaise = 12550L,
            totalPaidPaise = 285000L,
            lastReceiptNo = "REC-99",
        )

        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        FeesScreen(
                            feesSummary = feesWithLastReceipt,
                            isHindi = false,
                            onReceiptViewCompleted = {},
                            isDemoSession = false,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("₹125.50").assertIsDisplayed()
        composeRule.onNodeWithText("₹2,850").assertIsDisplayed()
        composeRule.onNodeWithTag("fees_last_receipt_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fees_no_receipts_card").assertDoesNotExist()
    }

    @Test
    fun `results passed badge and hidden marks card button render cleanly at 320dp 1_3x`() {
        val resultNoSubjects = ExamResult(
            resultId = "res_0",
            examNameHi = "Unit Test 1",
            examNameEn = "Unit Test 1",
            termLabel = "2026-10-15",
            grade = "B",
            percentage = 64.5,
            remarksHi = "",
            remarksEn = "",
            subjects = emptyList(),
            totalObtained = 129.0,
            totalMax = 200,
            passed = false,
        )

        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        ResultsScreen(
                            results = listOf(resultNoSubjects),
                            isHindi = false,
                            onResultDetailClosed = {},
                            isDemoSession = false,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("result_passed_badge_res_0").assertIsDisplayed()
        composeRule.onNodeWithText("Not Passed").assertIsDisplayed()
        composeRule.onNodeWithTag("open_result_button_res_0").assertDoesNotExist()
    }

    @Test
    fun `diary without dueDate hides due date and shows assigned date at 320dp 1_3x`() {
        val diaryNoDue = DiaryEntry(
            id = "d1",
            subjectHi = "Maths",
            subjectEn = "Maths",
            titleHi = "Maths",
            titleEn = "Maths",
            descriptionHi = "Solve ex 4.2",
            descriptionEn = "Solve ex 4.2",
            assignedDate = "2026-12-11",
            dueDate = "",
        )

        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        NoticesAndDiaryScreen(
                            notices = emptyList(),
                            diaryEntries = listOf(diaryNoDue),
                            isHindi = false,
                            onOpenNoticeDetail = {},
                            onOpenDiaryDetail = {},
                            isDemoSession = false,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_diary_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diary_card_d1").assertIsDisplayed()
        composeRule.onNodeWithText("Due date", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Date: 11 Dec 2026").assertIsDisplayed()
    }

    @Test
    fun `link bare legacy prompt displays inline hint at 320dp`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                Box(modifier = Modifier.width(320.dp)) {
                    LinkChildFormCard(
                        codeInput = "ABCD2345",
                        onCodeInputChange = {},
                        onSubmitCode = {},
                        isSubmitting = false,
                        errorMessage = null,
                        cooldownRemainingMinutes = 0,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Ask the school for the full code.").assertIsDisplayed()
    }

    @Test
    fun `link confirmation dialog confirms selected child and school`() {
        var confirmed = 0
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                LinkChildConfirmationDialog(
                    prepared = PreparedLinkConfirmation(
                        orgId = "Org_1",
                        code = "AB23CD45",
                        childKey = "ck_1",
                        childName = "Ananya",
                        schoolDisplayName = "Sample Model School",
                        existingUsesLeft = 1,
                    ),
                    isSubmitting = false,
                    onConfirm = { confirmed += 1 },
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_child_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Link Ananya of Sample Model School?").assertIsDisplayed()
        composeRule.onNodeWithTag("link_child_confirm_button").performClick()
        assertEquals(1, confirmed)
    }

    @Test
    fun `profile hides Remove my access button when selfUnlinkSupported is false`() {
        val summary = partialChild()
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                Box(modifier = Modifier.width(320.dp).fillMaxHeight()) {
                    ProfileSettingsScreen(
                        user = AuthUser("u1", "Parent", "p@example.com", isDemoMode = false),
                        children = listOf(summary),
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
                        isUsingFirestore = true,
                        selfUnlinkSupported = false,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("remove_child_access_ck_live_1").assertDoesNotExist()
    }

    private fun locateProjectRoot(): File {
        val cwd = File(".").absoluteFile.normalize()
        return if (File(cwd, "settings.gradle.kts").exists()) cwd else (cwd.parentFile ?: cwd)
    }
}
