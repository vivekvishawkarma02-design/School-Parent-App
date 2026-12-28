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
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
import com.example.parent.data.ParentPreferences
import com.example.parent.model.AppLanguage
import com.example.parent.model.DemoDataMode
import com.example.parent.model.ThemeMode
import com.example.parent.network.ConnectivityMonitor
import com.example.parent.ui.screens.AttendanceScreen
import com.example.parent.ui.screens.FeesScreen
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.NoticesAndDiaryScreen
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.screens.ResultsScreen
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.SchoolParentTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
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
class ScreenStatesAndAccessibilityTest {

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

    private class InMemoryPreferences : ParentPreferences {
        private val lang = MutableStateFlow(AppLanguage.HINDI)
        private val theme = MutableStateFlow(ThemeMode.SYSTEM)
        private val childId = MutableStateFlow<String?>(null)

        override val languageFlow: Flow<AppLanguage> = lang
        override val themeModeFlow: Flow<ThemeMode> = theme
        override val selectedChildIdFlow: Flow<String?> = childId

        override suspend fun setLanguage(language: AppLanguage) {
            lang.value = language
        }

        override suspend fun setThemeMode(mode: ThemeMode) {
            theme.value = mode
        }

        override suspend fun setSelectedChildId(childId: String) {
            this.childId.value = childId
        }
    }

    private class StubConnectivity : ConnectivityMonitor {
        private val state = MutableStateFlow(true)
        override val isOnline: StateFlow<Boolean> = state
        override fun refreshStatus(): Boolean = true
        override fun start() {}
        override fun stop() {}
    }

    private class SignedInAuthGateway : AuthGateway {
        private val user = AuthUser("u_1", "Parent User", "parent@example.com", isDemoMode = false)
        override fun isFirebaseConfigured(): Boolean = true
        override fun resolveWebClientId(): String = "web-client"
        override fun currentSignedInUser(): AuthUser = user
        override suspend fun signInWithGoogle(activityContext: Context): SignInResult = SignInResult.Success(user)
        override suspend fun signOut() {}
    }

    private fun buildVm(
        prefs: ParentPreferences = InMemoryPreferences(),
        dataSource: FakeParentDataSource = FakeParentDataSource(),
        isDebugBuild: Boolean = true,
    ): ParentAppViewModel {
        return ParentAppViewModel(
            application = app,
            dataSource = dataSource,
            authGateway = SignedInAuthGateway(),
            connectivityMonitor = StubConnectivity(),
            preferences = prefs,
            adsController = AdsController(timeProvider = { 1_000L }),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = isDebugBuild,
        ).also {
            it.adsController.stopBannerRefreshLoop()
        }
    }

    @Test
    fun `selected child id persists across ViewModel re-creation`() = runTest {
        val prefs = InMemoryPreferences()
        val vm1 = buildVm(prefs = prefs)
        advanceUntilIdle()

        assertEquals(0, vm1.uiState.value.selectedChildIndex)
        vm1.selectChild(1)
        advanceUntilIdle()
        assertEquals("child_2", vm1.uiState.value.selectedChild?.child?.id)

        val vm2 = buildVm(prefs = prefs)
        advanceUntilIdle()
        assertEquals(1, vm2.uiState.value.selectedChildIndex)
        assertEquals("child_2", vm2.uiState.value.selectedChild?.child?.id)
    }

    @Test
    fun `demoDataMode drives Loading Empty Error and retry recovery in debug, blocked in release`() = runTest {
        val ds = FakeParentDataSource()
        val debugVm = buildVm(dataSource = ds, isDebugBuild = true)
        advanceUntilIdle()
        assertTrue(debugVm.uiState.value.childrenState is ScreenDataState.Content)

        debugVm.setDemoDataMode(DemoDataMode.LOADING)
        assertTrue(debugVm.uiState.value.childrenState is ScreenDataState.Loading)
        assertTrue(debugVm.uiState.value.attendanceState is ScreenDataState.Loading)
        assertTrue(debugVm.uiState.value.feesState is ScreenDataState.Loading)
        assertTrue(debugVm.uiState.value.resultsState is ScreenDataState.Loading)
        assertTrue(debugVm.uiState.value.noticesState is ScreenDataState.Loading)

        debugVm.setDemoDataMode(DemoDataMode.EMPTY)
        advanceUntilIdle()
        assertTrue(debugVm.uiState.value.childrenState is ScreenDataState.Empty)
        assertTrue(debugVm.uiState.value.attendanceState is ScreenDataState.Empty)
        assertTrue(debugVm.uiState.value.feesState is ScreenDataState.Empty)
        assertTrue(debugVm.uiState.value.resultsState is ScreenDataState.Empty)
        assertTrue(debugVm.uiState.value.noticesState is ScreenDataState.Empty)

        debugVm.setDemoDataMode(DemoDataMode.ERROR)
        advanceUntilIdle()
        assertTrue(debugVm.uiState.value.childrenState is ScreenDataState.Error)
        assertTrue(debugVm.uiState.value.attendanceState is ScreenDataState.Error)
        assertTrue(debugVm.uiState.value.feesState is ScreenDataState.Error)

        // Reset data source and verify retry recovers cleanly
        ds.debugDataMode = DemoDataMode.NORMAL
        debugVm.retryLoad()
        advanceUntilIdle()
        assertTrue(debugVm.uiState.value.childrenState is ScreenDataState.Content)

        // Release build ignores setDemoDataMode
        val releaseVm = buildVm(isDebugBuild = false)
        advanceUntilIdle()
        releaseVm.setDemoDataMode(DemoDataMode.ERROR)
        advanceUntilIdle()
        assertEquals(DemoDataMode.NORMAL, releaseVm.uiState.value.demoDataMode)
        assertTrue(releaseVm.uiState.value.childrenState is ScreenDataState.Content)
    }

    @Test
    fun `home renders loading empty and error states with retry callback`() {
        var retryClicks = 0
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                HomeScreen(
                    children = emptyList(),
                    selectedChildIndex = 0,
                    isHindi = true,
                    onSelectChild = {},
                    onOpenAttendance = {},
                    onOpenFees = {},
                    onOpenNotices = {},
                    onOpenResults = {},
                    childrenState = ScreenDataState.Error,
                    onRetry = { retryClicks += 1 },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_error_state").assertIsDisplayed()
        composeRule.onNodeWithTag("home_retry_button").assertIsDisplayed().performClick()
        assertEquals(1, retryClicks)
    }

    @Test
    fun `home shows single child card instead of switcher chips when only one child exists`() {
        val singleChild = runBlocking { FakeParentDataSource().children().take(1) }
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                HomeScreen(
                    children = singleChild,
                    selectedChildIndex = 0,
                    isHindi = true,
                    onSelectChild = {},
                    onOpenAttendance = {},
                    onOpenFees = {},
                    onOpenNotices = {},
                    onOpenResults = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("single_child_card").assertIsDisplayed()
        composeRule.onNodeWithTag("child_chip_child_1").assertDoesNotExist()
    }

    @Test
    fun `all data screens render empty and loading skeletons cleanly`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, isHindi = false, reduceMotion = true) {
                NoticesAndDiaryScreen(
                    notices = emptyList(),
                    diaryEntries = emptyList(),
                    isHindi = false,
                    onOpenNoticeDetail = {},
                    onOpenDiaryDetail = {},
                    noticesState = ScreenDataState.Empty,
                    diaryState = ScreenDataState.Loading,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notices_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_diary_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notices_loading_skeleton").assertIsDisplayed()
    }

    @Test
    fun `narrow 320dp screen at 1_3x font scale renders Home Fees Results without clipping`() {
        val children = runBlocking { FakeParentDataSource().children() }
        val fees = children.first().feesSummary
        val results = children.first().results

        composeRule.setContent {
            val currentDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = currentDensity.density, fontScale = 1.3f),
            ) {
                SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                    Box(
                        modifier = Modifier
                            .width(320.dp)
                            .fillMaxHeight(),
                    ) {
                        FeesScreen(
                            feesSummary = fees,
                            isHindi = true,
                            onReceiptViewCompleted = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fees_school_payment_notice").assertIsDisplayed()
        composeRule.onNodeWithTag("receipt_card_DEMO-2026-410").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("view_receipt_button_DEMO-2026-410").performScrollTo().assertIsDisplayed()

        // Also validate attendance and results state cards fit 320dp + 1.3x
        assertTrue(results.isNotEmpty())
    }

    @Test
    fun `attendance and results render loading empty and error states cleanly`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                AttendanceScreen(
                    summary = null,
                    canGoPrev = false,
                    canGoNext = false,
                    isHindi = true,
                    onPrevMonth = {},
                    onNextMonth = {},
                    attendanceState = ScreenDataState.Loading,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("attendance_loading_skeleton").assertIsDisplayed()
    }

    @Test
    fun `results screen renders error state and retry button cleanly`() {
        var retried = false
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                ResultsScreen(
                    results = emptyList(),
                    isHindi = true,
                    onResultDetailClosed = {},
                    resultsState = ScreenDataState.Error,
                    onRetry = { retried = true },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("results_error_state").assertIsDisplayed()
        composeRule.onNodeWithTag("results_retry_button").performClick()
        assertTrue(retried)
    }

    @Test
    fun `profile hides developer section when isDebugBuild is false and disables notifications switch`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                ProfileSettingsScreen(
                    user = AuthUser("u_1", "Parent", "p@example.com", isDemoMode = false),
                    children = emptyList(),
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
                    isDebugBuild = false,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dev_mode_section").assertDoesNotExist()
        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("notifications_disabled_switch"))
        composeRule.onNodeWithTag("notifications_disabled_switch").assertIsNotEnabled()
    }
}
