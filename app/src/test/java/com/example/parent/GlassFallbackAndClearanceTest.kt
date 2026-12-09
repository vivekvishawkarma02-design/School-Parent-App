package com.example.parent

import android.app.Application
import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.parent.ads.AdsController
import com.example.parent.ads.BannerAdLoadState
import com.example.parent.ads.LocalBannerAdTestState
import com.example.parent.auth.AuthGateway
import com.example.parent.auth.AuthUser
import com.example.parent.auth.SignInResult
import com.example.parent.data.FakeParentDataSource
import com.example.parent.model.AppLanguage
import com.example.parent.model.ThemeMode
import com.example.parent.network.ConnectivityMonitor
import com.example.parent.ui.navigation.FLOATING_BOTTOM_BAR_CLEARANCE
import com.example.parent.ui.navigation.FloatingGlassBottomBar
import com.example.parent.ui.navigation.LocalFloatingBottomBarClearance
import com.example.parent.ui.navigation.SchoolParentApp
import com.example.parent.ui.screens.AttendanceScreen
import com.example.parent.ui.screens.FeesScreen
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.NoticesAndDiaryScreen
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.screens.ResultsScreen
import com.example.parent.ui.state.MainTab
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.theme.GlassCapability
import com.example.parent.ui.theme.GlassCapabilityResolver
import com.example.parent.ui.theme.LiquidGlassBackground
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.LocalGlassCapability
import com.example.parent.ui.theme.SchoolParentTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class GlassFallbackAndClearanceTest {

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

    @Test
    fun `GlassCapabilityResolver disables glass on low-ram, under-3GB, and pre-Android 12 devices`() {
        val lowRamFlag = GlassCapabilityResolver.resolve(
            isLowRamDevice = true,
            totalRamBytes = 4L * 1024L * 1024L * 1024L,
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
        )
        assertFalse(lowRamFlag.supportsLiquidGlass)
        assertEquals(GlassCapability.REASON_LOW_RAM_FLAG, lowRamFlag.reason)

        val twoGbRam = GlassCapabilityResolver.resolve(
            isLowRamDevice = false,
            totalRamBytes = 2L * 1024L * 1024L * 1024L,
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
        )
        assertFalse(twoGbRam.supportsLiquidGlass)
        assertEquals(GlassCapability.REASON_LOW_TOTAL_RAM, twoGbRam.reason)

        val oldSdk = GlassCapabilityResolver.resolve(
            isLowRamDevice = false,
            totalRamBytes = 6L * 1024L * 1024L * 1024L,
            sdkInt = Build.VERSION_CODES.R,
        )
        assertFalse(oldSdk.supportsLiquidGlass)
        assertEquals(GlassCapability.REASON_OLD_SDK, oldSdk.reason)

        val capable = GlassCapabilityResolver.resolve(
            isLowRamDevice = false,
            totalRamBytes = 6L * 1024L * 1024L * 1024L,
            sdkInt = Build.VERSION_CODES.S,
        )
        assertTrue(capable.supportsLiquidGlass)
        assertEquals(GlassCapability.REASON_CAPABLE, capable.reason)
    }

    @Test
    fun `LiquidGlassCard and background render cleanly when GlassCapability is disabled`() {
        var resolvedInTree: Boolean? = null
        composeRule.setContent {
            SchoolParentTheme(
                darkTheme = false,
                isHindi = false,
                reduceMotion = true,
                glassCapability = GlassCapability(supportsLiquidGlass = false),
            ) {
                resolvedInTree = LocalGlassCapability.current.supportsLiquidGlass
                LiquidGlassBackground {
                    LiquidGlassCard(elevated = true) {
                        androidx.compose.material3.Text("Opaque Surface Content")
                    }
                }
            }
        }
        composeRule.waitForIdle()
        assertEquals(false, resolvedInTree)
    }

    @Test
    fun `Home renders child+class greeting header, Today at a Glance card, and switches child`() {
        val sample = runBlocking { FakeParentDataSource().children() }
        var selectedIdx by androidx.compose.runtime.mutableIntStateOf(0)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                CompositionLocalProvider(LocalFloatingBottomBarClearance provides FLOATING_BOTTOM_BAR_CLEARANCE) {
                    HomeScreen(
                        children = sample,
                        selectedChildIndex = selectedIdx,
                        isHindi = false,
                        onSelectChild = { selectedIdx = it },
                        onOpenAttendance = {},
                        onOpenFees = {},
                        onOpenNotices = {},
                        onOpenResults = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_header_child_class").assertIsDisplayed()
        composeRule.onNodeWithTag("home_today_glance_card").assertIsDisplayed()
        composeRule.onNodeWithTag("child_chip_child_2").assertIsDisplayed().performClick()
        assertEquals(1, selectedIdx)
    }

    @Test
    fun `all 6 lists scroll to last item cleanly with LocalFloatingBottomBarClearance`() {
        val sample = runBlocking { FakeParentDataSource().children() }
        val first = sample.first()
        var screenIndex by androidx.compose.runtime.mutableIntStateOf(0)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                val clearance = if (screenIndex == 5) 0.dp else FLOATING_BOTTOM_BAR_CLEARANCE
                CompositionLocalProvider(LocalFloatingBottomBarClearance provides clearance) {
                    Box(modifier = Modifier.width(380.dp).fillMaxHeight()) {
                        when (screenIndex) {
                            0 -> HomeScreen(
                                children = sample,
                                selectedChildIndex = 0,
                                isHindi = true,
                                onSelectChild = {},
                                onOpenAttendance = {},
                                onOpenFees = {},
                                onOpenNotices = {},
                                onOpenResults = {},
                            )
                            1 -> AttendanceScreen(
                                summary = first.attendanceSummary,
                                canGoPrev = true,
                                canGoNext = false,
                                isHindi = true,
                                onPrevMonth = {},
                                onNextMonth = {},
                            )
                            2 -> FeesScreen(
                                feesSummary = first.feesSummary,
                                isHindi = true,
                                onReceiptViewCompleted = {},
                            )
                            3 -> ResultsScreen(
                                results = first.results,
                                isHindi = true,
                                onResultDetailClosed = {},
                            )
                            4 -> NoticesAndDiaryScreen(
                                notices = first.latestNotices,
                                diaryEntries = first.diaryEntries,
                                isHindi = true,
                                onOpenNoticeDetail = {},
                                onOpenDiaryDetail = {},
                            )
                            else -> ProfileSettingsScreen(
                                user = AuthUser("u_1", "Parent", "p@example.com", isDemoMode = false),
                                children = sample,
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
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_list").performScrollToNode(hasTestTag("home_card_event"))
        composeRule.onNodeWithTag("home_card_event").assertIsDisplayed()

        composeRule.runOnUiThread { screenIndex = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("attendance_list").performScrollToNode(hasTestTag("attendance_month_label"))
        composeRule.onNodeWithTag("attendance_month_label").assertIsDisplayed()

        composeRule.runOnUiThread { screenIndex = 2 }
        composeRule.waitForIdle()
        val lastReceiptId = first.feesSummary.receipts.last().receiptId
        composeRule.onNodeWithTag("fees_list").performScrollToNode(hasTestTag("receipt_card_$lastReceiptId"))
        composeRule.onNodeWithTag("receipt_card_$lastReceiptId").assertIsDisplayed()

        composeRule.runOnUiThread { screenIndex = 3 }
        composeRule.waitForIdle()
        val lastResultId = first.results.last().resultId
        composeRule.onNodeWithTag("results_list").performScrollToNode(hasTestTag("result_card_$lastResultId"))
        composeRule.onNodeWithTag("result_card_$lastResultId").assertIsDisplayed()

        composeRule.runOnUiThread { screenIndex = 4 }
        composeRule.waitForIdle()
        val lastNoticeId = first.latestNotices.last().id
        composeRule.onNodeWithTag("notices_list").performScrollToNode(hasTestTag("notice_card_$lastNoticeId"))
        composeRule.onNodeWithTag("notice_card_$lastNoticeId").assertIsDisplayed()

        composeRule.runOnUiThread { screenIndex = 5 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_settings_list").performScrollToNode(hasTestTag("sign_out_button"))
        composeRule.onNodeWithTag("sign_out_button").assertIsDisplayed()
    }

    @Test
    fun `ad banner sits strictly above floating pill bar and Profile subscreen hides bar`() = runTest(testDispatcher) {
        val connectivity = object : ConnectivityMonitor {
            private val s = MutableStateFlow(true)
            override val isOnline: StateFlow<Boolean> = s
            override fun refreshStatus(): Boolean = true
            override fun start() {}
            override fun stop() {}
        }
        val auth = object : AuthGateway {
            private val u = AuthUser("u_1", "Parent", "p@example.com", isDemoMode = true)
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
            adsController = AdsController(initialConsentGranted = true, timeProvider = { 1_000L }),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()

        composeRule.setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                CompositionLocalProvider(LocalBannerAdTestState provides BannerAdLoadState.LOADED) {
                    Box(modifier = Modifier.width(380.dp).fillMaxHeight()) {
                        SchoolParentApp(uiState = state, viewModel = vm)
                    }
                }
            }
        }
        testScheduler.runCurrent()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("floating_bottom_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("ad_banner_card").assertDoesNotExist()
        composeRule.onNodeWithTag("ad_banner_frame").assertIsDisplayed()

        val barTop = composeRule.onNodeWithTag("floating_bottom_bar").getBoundsInRoot().top
        val frameBottom = composeRule.onNodeWithTag("ad_banner_frame").getBoundsInRoot().bottom
        val gap = barTop - frameBottom
        assertTrue(
            "Frameless ad bottom ($frameBottom) must sit ~4dp above floating bar top ($barTop), gap=$gap",
            gap in 3.5.dp..4.5.dp,
        )

        // Opening Profile hides the floating bottom bar
        composeRule.onNodeWithTag("profile_settings_button").performClick()
        testScheduler.runCurrent()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_bottom_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("profile_settings_list").assertIsDisplayed()

        // Tapping sign-out triggers feedback confirm dialog
        composeRule.onNodeWithTag("profile_settings_list").performScrollToNode(hasTestTag("sign_out_button"))
        composeRule.onNodeWithTag("sign_out_button").performClick()
        testScheduler.runCurrent()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("feedback_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("feedback_confirm_cancel").performClick()
        testScheduler.runCurrent()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("feedback_confirm_dialog").assertDoesNotExist()

        // Trigger pull-to-refresh shows Updated banner (auto-dismisses after 2.5s)
        vm.refreshData()
        testScheduler.runCurrent()
        assertEquals("अपडेट हो गया", vm.feedbackController.currentBanner.value?.message)
        testScheduler.advanceTimeBy(2_600L)
        testScheduler.runCurrent()
        assertEquals(null, vm.feedbackController.currentBanner.value)
        vm.feedbackController.clearAll()
    }
}
