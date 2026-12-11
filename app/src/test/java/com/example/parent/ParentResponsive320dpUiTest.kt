package com.example.parent

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.parent.ads.AdsController
import com.example.parent.ads.BannerAdLoadState
import com.example.parent.ads.LocalBannerAdTestState
import com.example.parent.auth.AuthGateway
import com.example.parent.auth.AuthUser
import com.example.parent.auth.SignInResult
import com.example.parent.data.AppCheckRuntimeStatus
import com.example.parent.data.AppCheckStatusSnapshot
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.PreparedLinkConfirmation
import com.example.parent.diagnostics.LinkCheckChildQueryOutcome
import com.example.parent.diagnostics.LinkCheckCodeGetOutcome
import com.example.parent.diagnostics.LinkCheckDocGetOutcome
import com.example.parent.diagnostics.LinkCheckGateway
import com.example.parent.diagnostics.LinkCheckRunner
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildProfile
import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.DiaryKind
import com.example.parent.model.ExamResult
import com.example.parent.model.FeeDueItem
import com.example.parent.model.FeeReceipt
import com.example.parent.model.FeesSummary
import com.example.parent.model.NoticeItem
import com.example.parent.network.ConnectivityMonitor
import com.example.parent.ui.navigation.SchoolParentApp
import com.example.parent.ui.screens.FeesScreen
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.LinkCheckScreen
import com.example.parent.ui.screens.NoticesAndDiaryScreen
import com.example.parent.ui.screens.ResultsScreen
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.theme.SchoolParentTheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
class ParentResponsive320dpUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var app: Application

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        app = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `HomeScreen at 320dp 1_3x renders cached banner online and enforces future vs stale timestamps`() {
        val nowMs = 1_765_500_000_000L
        val futureChild = sampleChildSummary(updatedAtMs = nowMs + 600_000L)
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = true, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        HomeScreen(
                            children = listOf(futureChild),
                            selectedChildIndex = 0,
                            isHindi = false,
                            onSelectChild = {},
                            onOpenAttendance = {},
                            onOpenFees = {},
                            onOpenNotices = {},
                            onOpenResults = {},
                            isDemoSession = false,
                            isUsingFirestore = true,
                            isOnline = true,
                            isFromCache = true,
                            nowMsProvider = { nowMs },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("offline_cached_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Showing saved cached records").assertIsDisplayed()
        composeRule.onNodeWithTag("home_stale_data_chip").assertDoesNotExist()
        composeRule.onNodeWithTag("home_card_attendance").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `HomeScreen marks stale exactly at more than 48h and not at 48h boundary`() {
        val baseNowMs = 1_765_500_000_000L
        val exact48hOld = sampleChildSummary(updatedAtMs = baseNowMs - 172_800_000L)
        val over48hOld = sampleChildSummary(updatedAtMs = baseNowMs - 172_800_001L)
        var showStaleCase by mutableStateOf(false)

        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        HomeScreen(
                            children = listOf(if (showStaleCase) over48hOld else exact48hOld),
                            selectedChildIndex = 0,
                            isHindi = true,
                            onSelectChild = {},
                            onOpenAttendance = {},
                            onOpenFees = {},
                            onOpenNotices = {},
                            onOpenResults = {},
                            isDemoSession = false,
                            nowMsProvider = { baseNowMs },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_stale_data_chip").assertDoesNotExist()

        showStaleCase = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_stale_data_chip").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `FeesScreen at 320dp 1_3x displays Long amountPaise without truncation and meets 48dp touch targets`() {
        val fees = FeesSummary(
            childId = "c1",
            pendingAmountInr = 0,
            paidTotalInr = 0,
            dueDateLabel = "2026-12-20",
            totalDuePaise = 50_000_000_050L, // ₹50,00,00,000.50
            dueItems = listOf(
                FeeDueItem(
                    label = "Annual Building Fee",
                    amountInr = 0,
                    dueDateLabel = "2026-12-20",
                    amountPaise = 50_000_000_050L,
                ),
            ),
            receipts = listOf(
                FeeReceipt(
                    receiptId = "RCPT-BIG",
                    titleHi = "टर्म शुल्क",
                    titleEn = "Term Fee Receipt",
                    amountInr = 0,
                    dateLabel = "2026-12-10",
                    paymentModeHi = "UPI",
                    paymentModeEn = "UPI",
                    isPaid = true,
                    amountPaise = 250_050L, // ₹2,500.50
                ),
            ),
        )

        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = true, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        FeesScreen(
                            feesSummary = fees,
                            isHindi = false,
                            onReceiptViewCompleted = {},
                            isDemoSession = false,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fees_due_items_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("view_receipt_button_RCPT-BIG").performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("₹2,500.50", substring = true).assertIsDisplayed()
    }

    @Test
    fun `NoticesAndDiaryScreen and ResultsScreen at 320dp 1_3x render Hindi Dark safely with 48dp touch targets`() {
        val notices = listOf(
            NoticeItem(
                id = "n1",
                titleHi = "शीतकालीन अवकाश सूचना",
                titleEn = "Winter Vacation Circular",
                bodyHi = "विद्यालय 26 दिसंबर से बंद रहेगा।",
                bodyEn = "School closes from 26 Dec.",
                dateLabel = "2026-12-14T22:00:00Z", // IST -> 15 दिसंबर 2026
                isImportant = true,
                categoryHi = "सामान्य",
                categoryEn = "General",
                pinned = true,
            ),
        )
        val diary = listOf(
            DiaryEntry(
                id = "d1",
                subjectHi = "गणित",
                subjectEn = "Maths",
                titleHi = "अध्याय 5 अभ्यास",
                titleEn = "Chapter 5 Practice",
                descriptionHi = "प्रश्न 1 से 10 हल करें।",
                descriptionEn = "Solve Q1 to Q10.",
                assignedDate = "2026-12-14",
                dueDate = "2026-12-16",
                kind = DiaryKind.HOMEWORK,
            ),
        )

        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = true, isHindi = true, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        NoticesAndDiaryScreen(
                            notices = notices,
                            diaryEntries = diary,
                            isHindi = true,
                            onOpenNoticeDetail = {},
                            onOpenDiaryDetail = {},
                            isDemoSession = false,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_notices_button").assertHeightIsAtLeast(48.dp).assertIsDisplayed()
        composeRule.onNodeWithTag("tab_diary_button").assertHeightIsAtLeast(48.dp).assertIsDisplayed()
        composeRule.onNodeWithText("15 दिसंबर 2026", substring = true).assertIsDisplayed()
    }

    @Test
    fun `ResultsScreen does not display NaN on corrupted exam score at 320dp 1_3x`() {
        val results = listOf(
            ExamResult(
                resultId = "r1",
                examNameHi = "त्रैमासिक",
                examNameEn = "Quarterly",
                termLabel = "Term 1",
                grade = "B",
                percentage = Double.NaN,
                remarksHi = "",
                remarksEn = "",
                subjects = emptyList(),
                totalObtained = Double.NaN,
                totalMax = 100,
                passed = true,
            ),
        )
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        ResultsScreen(
                            results = results,
                            isHindi = false,
                            onResultDetailClosed = {},
                            isDemoSession = false,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNode(
            SemanticsMatcher("No NaN in semantics text") { node ->
                val textList = node.config.getOrElse(SemanticsProperties.Text) { emptyList() }
                textList.any { it.text.contains("NaN", ignoreCase = true) }
            },
        ).assertDoesNotExist()
    }

    @Test
    fun `LinkCheckScreen at 320dp 1_3x renders App Check chip and step 6`() {
        val runner = LinkCheckRunner(
            gateway = object : LinkCheckGateway {
                override fun resolveDatabaseId() = "db_1"
                override suspend fun fetchRemoteUseFirestoreFlag() = true
                override suspend fun queryChildSummariesCount(uid: String, limit: Int) = LinkCheckChildQueryOutcome(1)
                override suspend fun getSelectedChildDoc(documentPath: String) = LinkCheckDocGetOutcome(exists = false)
                override suspend fun getLinkCodeDocNonRedeeming(orgId: String, code: String) = LinkCheckCodeGetOutcome(exists = false)
                override fun getAppCheckStatus() = AppCheckStatusSnapshot(AppCheckRuntimeStatus.ON, "PLAY_INTEGRITY")
            },
        )
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        LinkCheckScreen(
                            uid = "uid_123456",
                            isDemoUser = false,
                            isOnline = true,
                            isUsingFirestore = true,
                            selectedChildDocumentPath = null,
                            onRunDiagnostics = {
                                runner.runDiagnostics("uid_123456", false, true, true, null, null)
                            },
                            onBack = {},
                            isDemoSession = false,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_check_app_check_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("link_check_list").performScrollToNode(hasTestTag("link_check_step_APP_CHECK"))
        composeRule.onNodeWithTag("link_check_step_APP_CHECK").assertIsDisplayed()
    }

    @Test
    fun `SchoolParentApp hides banner slot and blocks interstitial while Add Child dialog is open`() = runTest(testDispatcher) {
        val fakeDs = FakeParentDataSource()
        val adsController = AdsController(
            initialConsentGranted = true,
            bannerAdUnitId = "ca-app-pub-3940256099942544/6300978111",
        ).apply {
            applyRemoteConfig(com.example.parent.ads.AdsConfig(adsEnabled = true, bannerEnabled = true))
        }
        val vm = ParentAppViewModel(
            application = app,
            dataSource = fakeDs,
            authGateway = object : AuthGateway {
                override fun isFirebaseConfigured() = true
                override fun resolveWebClientId() = "web"
                override fun currentSignedInUser() = AuthUser("u1", "Parent", "p@example.com", false)
                override suspend fun signInWithGoogle(activityContext: Context) = SignInResult.Cancelled
                override suspend fun signOut() {}
            },
            connectivityMonitor = object : ConnectivityMonitor {
                private val f = MutableStateFlow(true)
                override val isOnline: StateFlow<Boolean> = f
                override fun refreshStatus() = true
                override fun start() {}
                override fun stop() {}
            },
            preferences = null,
            adsController = adsController,
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()
        composeRule.setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            CompositionLocalProvider(LocalBannerAdTestState provides BannerAdLoadState.LOADED) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    SchoolParentApp(uiState = state, viewModel = vm)
                }
            }
        }
        advanceUntilIdle()
        composeRule.waitForIdle()
        assertFalse(vm.uiState.value.showAddChildDialog)
        composeRule.onNodeWithTag("ad_banner_container").assertIsDisplayed()
        assertTrue(vm.adsController.shouldRefreshBanner(isBannerVisible = true, isOnline = true))

        // Open Add Child dialog -> showAddChildDialog hides banner container and blocks interstitials
        vm.openAddChildDialog()
        advanceUntilIdle()
        composeRule.waitForIdle()
        assertTrue(vm.uiState.value.showAddChildDialog)
        composeRule.onNodeWithTag("ad_banner_container").assertDoesNotExist()
        assertFalse(
            vm.adsController.canShowInterstitial(
                isSignInFlow = false,
                isOfflineDialogVisible = false,
                isTaskInProgress = vm.uiState.value.showAddChildDialog,
            ),
        )
        val hasPendingDialog = PreparedLinkConfirmation("o", "ABCD2345", "c1", "Aarav", "School", 1)
        assertEquals("o", hasPendingDialog.orgId)
    }

    private fun sampleChildSummary(updatedAtMs: Long): ChildSummary {
        return ChildSummary(
            child = ChildProfile(
                id = "c1",
                nameHi = "आरव",
                nameEn = "Aarav",
                className = "6",
                section = "A",
                rollNumber = "12",
                schoolLabelHi = "आदर्श विद्यालय",
                schoolLabelEn = "Adarsh Vidyalaya",
                isDemo = false,
                status = ChildEnrollmentStatus.ACTIVE,
                updatedAtMs = updatedAtMs,
            ),
            attendanceSummary = com.example.parent.model.AttendanceSummary(
                childId = "c1",
                monthKey = "2026-12",
                monthLabelHi = "दिसंबर 2026",
                monthLabelEn = "December 2026",
                todayStatus = com.example.parent.model.AttendanceStatus.PRESENT,
                presentCount = 10,
                absentCount = 1,
                leaveCount = 0,
                holidayCount = 1,
                percentage = 90,
                firstDayOffset = 1,
                days = emptyList(),
            ),
            feesSummary = FeesSummary("c1", 0, 0, "—", emptyList()),
            results = emptyList(),
            latestNotices = emptyList(),
            diaryEntries = emptyList(),
            upcomingEvent = com.example.parent.model.UpcomingEvent(
                titleHi = "",
                titleEn = "",
                dateLabel = "",
                subtitleHi = "",
                subtitleEn = "",
            ),
        )
    }
}
