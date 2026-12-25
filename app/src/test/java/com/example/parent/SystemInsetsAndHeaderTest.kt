package com.example.parent

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.parent.ads.AdsController
import com.example.parent.auth.AuthGateway
import com.example.parent.auth.AuthUser
import com.example.parent.auth.SignInResult
import com.example.parent.data.FakeParentDataSource
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.network.ConnectivityMonitor
import com.example.parent.ui.feedback.AppFeedbackHost
import com.example.parent.ui.feedback.FeedbackController
import com.example.parent.ui.navigation.SchoolParentApp
import com.example.parent.ui.screens.AttendanceScreen
import com.example.parent.ui.screens.DetailPayload
import com.example.parent.ui.screens.FeesScreen
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.InfoPlaceholderScreen
import com.example.parent.ui.screens.InfoPlaceholderType
import com.example.parent.ui.screens.NoticeDiaryDetailScreen
import com.example.parent.ui.screens.NoticesAndDiaryScreen
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.screens.ResultsScreen
import com.example.parent.ui.screens.SignInScreen
import com.example.parent.ui.screens.SplashScreen
import com.example.parent.ui.state.MainTab
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.theme.ProvideOverrideWindowInsets
import com.example.parent.ui.theme.SchoolParentTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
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
class SystemInsetsAndHeaderTest {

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

    private fun buildSignedInVm(): ParentAppViewModel {
        val connectivity = object : ConnectivityMonitor {
            private val s = MutableStateFlow(true)
            override val isOnline: StateFlow<Boolean> = s
            override fun refreshStatus(): Boolean = true
            override fun start() {}
            override fun stop() {}
        }
        val auth = object : AuthGateway {
            private val u = AuthUser("u_1", "Parent User", "parent@example.com", isDemoMode = true)
            override fun isFirebaseConfigured(): Boolean = true
            override fun resolveWebClientId(): String = "web-client"
            override fun currentSignedInUser(): AuthUser = u
            override suspend fun signInWithGoogle(activityContext: Context): SignInResult = SignInResult.Success(u)
            override suspend fun signOut() {}
        }
        return ParentAppViewModel(
            application = app,
            dataSource = FakeParentDataSource(),
            authGateway = auth,
            connectivityMonitor = connectivity,
            preferences = null,
            adsController = AdsController(initialConsentGranted = true, timeProvider = { 1_000L }),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
            featureFlagsGateway = object : com.example.parent.data.FeatureFlagsGateway {
                override suspend fun fetchUseFirestoreDataSource(): Boolean = false
                override suspend fun fetchFlagsSnapshot() = com.example.parent.data.FeatureFlagsSnapshot(
                    useFirestore = false,
                    appCheckEnabled = false,
                    privacyPolicyUrl = "https://example.org/privacy",
                    termsUrl = "https://example.org/terms",
                )
            },
        ).also { it.adsController.stopBannerRefreshLoop() }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w390dp-h844dp")
    fun `shell top header and settings gear clear 24dp and 40dp status bar plus display cutout across all screens`() = runTest(testDispatcher) {
        val vm = buildSignedInVm()
        advanceUntilIdle()

        var statusTopDp by mutableStateOf(24.dp)
        var cutoutTopDp by mutableStateOf(0.dp)
        var navBottomDp by mutableStateOf(16.dp)

        composeRule.setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                ProvideOverrideWindowInsets(
                    statusBars = WindowInsets(top = statusTopDp),
                    displayCutout = WindowInsets(top = cutoutTopDp),
                    navigationBars = WindowInsets(bottom = navBottomDp),
                ) {
                    Box(modifier = Modifier.width(390.dp).height(820.dp)) {
                        SchoolParentApp(uiState = state, viewModel = vm)
                    }
                }
            }
        }
        testScheduler.runCurrent()
        composeRule.waitForIdle()

        fun assertMainTopBarClears(minInsetTop: Dp) {
            composeRule.onNodeWithTag("main_top_bar").assertIsDisplayed()
            val barBounds = composeRule.onNodeWithTag("main_top_bar").getBoundsInRoot()
            assertTrue(
                "MainTopBar top (${barBounds.top}) must be >= inset ($minInsetTop)",
                barBounds.top >= minInsetTop,
            )

            val gearNode = composeRule.onNodeWithTag("profile_settings_button")
            gearNode.assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
            val gearBounds = gearNode.getBoundsInRoot()
            assertTrue(
                "Settings gear top (${gearBounds.top}) must sit >= 8dp below status bar ($minInsetTop)",
                gearBounds.top >= minInsetTop + 8.dp,
            )
        }

        // 1. Check all 5 tabs with 24dp statusBar
        MainTab.entries.forEach { tab ->
            composeRule.runOnUiThread { vm.selectTab(tab) }
            testScheduler.runCurrent()
            composeRule.waitForIdle()
            assertMainTopBarClears(24.dp)
        }

        // 2. Increase cutout to 40dp (notch/punch-hole taller than 24dp status bar)
        composeRule.runOnUiThread { cutoutTopDp = 40.dp }
        testScheduler.runCurrent()
        composeRule.waitForIdle()

        MainTab.entries.forEach { tab ->
            composeRule.runOnUiThread { vm.selectTab(tab) }
            testScheduler.runCurrent()
            composeRule.waitForIdle()
            assertMainTopBarClears(40.dp)
        }

        // 3. Notice/Diary detail subscreen header clears 40dp top inset
        composeRule.runOnUiThread { vm.selectTab(MainTab.NOTICES) }
        testScheduler.runCurrent()
        composeRule.waitForIdle()
        val firstNoticeId = vm.uiState.value.notices.first().id
        composeRule.onNodeWithTag("notice_card_$firstNoticeId").performClick()
        testScheduler.runCurrent()
        composeRule.waitForIdle()
        val detailHeaderBounds = composeRule.onNodeWithTag("detail_header").getBoundsInRoot()
        assertTrue(
            "Detail header top (${detailHeaderBounds.top}) must be >= 40dp cutout",
            detailHeaderBounds.top >= 40.dp,
        )
        composeRule.onNodeWithTag("detail_back_button").performClick()
        testScheduler.runCurrent()
        composeRule.waitForIdle()

        // 4. Profile subscreen header clears 40dp top inset
        composeRule.onNodeWithTag("profile_settings_button").performClick()
        testScheduler.runCurrent()
        composeRule.waitForIdle()
        val profileHeaderBounds = composeRule.onNodeWithTag("profile_header").getBoundsInRoot()
        assertTrue(
            "Profile header top (${profileHeaderBounds.top}) must be >= 40dp cutout",
            profileHeaderBounds.top >= 40.dp,
        )

        // 5. Legal/Info placeholder subscreen header clears 40dp top inset
        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("privacy_link_button"))
        composeRule.onNodeWithTag("privacy_link_button").performClick()
        testScheduler.runCurrent()
        composeRule.waitForIdle()
        val placeholderHeaderBounds = composeRule.onNodeWithTag("placeholder_header").getBoundsInRoot()
        assertTrue(
            "Legal/Info placeholder header top (${placeholderHeaderBounds.top}) must be >= 40dp cutout",
            placeholderHeaderBounds.top >= 40.dp,
        )

        // 6. Back to Profile -> Account Deletion screen header clears 40dp top inset
        composeRule.onNodeWithTag("placeholder_back_button").performClick()
        testScheduler.runCurrent()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("delete_account_button"))
        composeRule.onNodeWithTag("delete_account_button").performClick()
        testScheduler.runCurrent()
        composeRule.waitForIdle()
        val deletionHeaderBounds = composeRule.onNodeWithTag("placeholder_header").getBoundsInRoot()
        assertTrue(
            "Account Deletion header top (${deletionHeaderBounds.top}) must be >= 40dp cutout",
            deletionHeaderBounds.top >= 40.dp,
        )

        // 7. Return to Home and verify floating bottom bar respects 16dp navigation bar bottom inset
        composeRule.onNodeWithTag("placeholder_back_button").performClick()
        testScheduler.runCurrent()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_back_button").performClick()
        testScheduler.runCurrent()
        composeRule.waitForIdle()
        val floatingBarBounds = composeRule.onNodeWithTag("floating_bottom_bar").getBoundsInRoot()
        assertTrue(
            "Floating bottom bar (${floatingBarBounds.bottom}) must clear 16dp bottom nav bar",
            floatingBarBounds.bottom <= 820.dp - 16.dp,
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w380dp-h800dp")
    fun `standalone screens including Splash and SignIn clear fake statusBars and displayCutout`() {
        val sample = runBlocking { FakeParentDataSource().children() }
        val first = sample.first()
        var activeIndex by mutableIntStateOf(0)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, isHindi = false, reduceMotion = true) {
                ProvideOverrideWindowInsets(
                    statusBars = WindowInsets(top = 24.dp),
                    displayCutout = WindowInsets(top = 40.dp, left = 20.dp, right = 20.dp),
                    navigationBars = WindowInsets(bottom = 24.dp),
                ) {
                    Box(modifier = Modifier.width(380.dp).height(800.dp)) {
                        when (activeIndex) {
                            0 -> SplashScreen()
                            1 -> SignInScreen(
                                isSigningIn = false,
                                isFirebaseConfigured = true,
                                signInMessage = null,
                                onGoogleSignInClick = {},
                                onEnterDemoClick = {},
                            )
                            2 -> HomeScreen(
                                children = sample,
                                selectedChildIndex = 0,
                                isHindi = false,
                                onSelectChild = {},
                                onOpenAttendance = {},
                                onOpenFees = {},
                                onOpenNotices = {},
                                onOpenResults = {},
                            )
                            3 -> AttendanceScreen(
                                summary = first.attendanceSummary,
                                canGoPrev = true,
                                canGoNext = false,
                                isHindi = false,
                                onPrevMonth = {},
                                onNextMonth = {},
                            )
                            4 -> FeesScreen(
                                feesSummary = first.feesSummary,
                                isHindi = false,
                                onReceiptViewCompleted = {},
                            )
                            5 -> ResultsScreen(
                                results = first.results,
                                isHindi = false,
                                onResultDetailClosed = {},
                            )
                            6 -> NoticesAndDiaryScreen(
                                notices = first.latestNotices,
                                diaryEntries = first.diaryEntries,
                                isHindi = false,
                                onOpenNoticeDetail = {},
                                onOpenDiaryDetail = {},
                            )
                            7 -> ProfileSettingsScreen(
                                user = AuthUser("u_1", "Parent", "p@example.com", isDemoMode = true),
                                children = sample,
                                language = com.example.parent.model.AppLanguage.ENGLISH,
                                themeMode = com.example.parent.model.ThemeMode.DARK,
                                isHindi = false,
                                onBack = {},
                                onLanguageChange = {},
                                onThemeChange = {},
                                onSignOut = {},
                                onOpenDeleteRequest = {},
                                onOpenPrivacyPolicy = {},
                                onOpenTerms = {},
                            )
                            8 -> NoticeDiaryDetailScreen(
                                payload = DetailPayload.Notice(first.latestNotices.first()),
                                isHindi = false,
                                onBack = {},
                            )
                            else -> InfoPlaceholderScreen(
                                type = InfoPlaceholderType.DELETE_ACCOUNT,
                                onBack = {},
                            )
                        }
                    }
                }
            }
        }

        val tagsByIndex = listOf(
            "splash_card",
            "sign_in_hero_card",
            "home_section_header",
            "attendance_section_header",
            "fees_section_header",
            "results_section_header",
            "notices_section_header",
            "profile_header",
            "detail_header",
            "placeholder_header",
        )

        tagsByIndex.forEachIndexed { idx, tag ->
            composeRule.runOnUiThread { activeIndex = idx }
            composeRule.waitForIdle()
            val bounds = composeRule.onNodeWithTag(tag).getBoundsInRoot()
            assertTrue(
                "Screen index $idx ($tag) top (${bounds.top}) must be >= 40dp cutout",
                bounds.top >= 40.dp,
            )
            assertTrue(
                "Screen index $idx ($tag) left (${bounds.left}) must clear 20dp left cutout",
                bounds.left >= 20.dp,
            )
            assertTrue(
                "Screen index $idx ($tag) right (${bounds.right}) must clear 20dp right cutout",
                bounds.right <= 360.dp,
            )
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w800dp-h480dp-land")
    fun `landscape NavigationRail and TopBar respect left right cutouts and bottom nav bar`() = runTest(testDispatcher) {
        val vm = buildSignedInVm()
        advanceUntilIdle()

        composeRule.setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                ProvideOverrideWindowInsets(
                    statusBars = WindowInsets(top = 24.dp),
                    displayCutout = WindowInsets(left = 44.dp, top = 36.dp, right = 24.dp),
                    navigationBars = WindowInsets(bottom = 16.dp),
                ) {
                    Box(modifier = Modifier.width(760.dp).height(420.dp)) {
                        SchoolParentApp(uiState = state, viewModel = vm)
                    }
                }
            }
        }
        testScheduler.runCurrent()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("main_navigation_rail").assertIsDisplayed()
        val navHomeBounds = composeRule.onNodeWithTag("nav_home").getBoundsInRoot()
        assertTrue(
            "NavigationRail item left (${navHomeBounds.left}) must clear 44dp left cutout",
            navHomeBounds.left >= 44.dp,
        )
        assertTrue(
            "NavigationRail item top (${navHomeBounds.top}) must clear 36dp top cutout",
            navHomeBounds.top >= 36.dp,
        )

        val topBarBounds = composeRule.onNodeWithTag("main_top_bar").getBoundsInRoot()
        assertTrue(
            "Landscape TopBar top (${topBarBounds.top}) must clear 36dp cutout",
            topBarBounds.top >= 36.dp,
        )
        val gearBounds = composeRule.onNodeWithTag("profile_settings_button").getBoundsInRoot()
        assertTrue(
            "Landscape settings gear top (${gearBounds.top}) must be >= 44dp (36dp + 8dp)",
            gearBounds.top >= 44.dp,
        )
        assertTrue(
            "Landscape settings gear right (${gearBounds.right}) must clear 24dp right cutout",
            gearBounds.right <= 736.dp,
        )
    }

    @Test
    fun `320dp width at 1_3x fontScale renders header title child name and gear without overlap or clipping`() = runTest(testDispatcher) {
        val vm = buildSignedInVm()
        advanceUntilIdle()

        composeRule.setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            val baseDensity = LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f),
            ) {
                SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                    ProvideOverrideWindowInsets(
                        statusBars = WindowInsets(top = 28.dp),
                        displayCutout = WindowInsets(top = 28.dp),
                        navigationBars = WindowInsets(bottom = 16.dp),
                    ) {
                        Box(modifier = Modifier.width(320.dp).height(640.dp)) {
                            SchoolParentApp(uiState = state, viewModel = vm)
                        }
                    }
                }
            }
        }
        testScheduler.runCurrent()
        composeRule.waitForIdle()

        val titleNode = composeRule.onNodeWithTag("main_top_bar_title").assertIsDisplayed()
        val childNode = composeRule.onNodeWithTag("main_top_bar_child_name").assertIsDisplayed()
        val gearNode = composeRule.onNodeWithTag("profile_settings_button")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        val titleBounds = titleNode.getBoundsInRoot()
        val childBounds = childNode.getBoundsInRoot()
        val gearBounds = gearNode.getBoundsInRoot()

        assertTrue("Title top (${titleBounds.top}) must sit >= 36dp (28+8)", titleBounds.top >= 36.dp)
        assertTrue("Gear top (${gearBounds.top}) must sit >= 36dp (28+8)", gearBounds.top >= 36.dp)
        assertTrue(
            "Title right (${titleBounds.right}) must not overlap gear left (${gearBounds.left})",
            titleBounds.right <= gearBounds.left,
        )
        assertTrue(
            "Child subtitle right (${childBounds.right}) must not overlap gear left (${gearBounds.left})",
            childBounds.right <= gearBounds.left,
        )
        assertTrue(
            "Title bottom (${titleBounds.bottom}) must sit above child subtitle top (${childBounds.top})",
            titleBounds.bottom <= childBounds.top,
        )
        assertTrue(
            "Gear right (${gearBounds.right}) must fit within 320dp",
            gearBounds.right <= 320.dp,
        )
    }

    @Test
    fun `AppFeedbackHost banner, confirm dialog, and loading card stay strictly below status bar and cutout`() = runTest(testDispatcher) {
        val controller = FeedbackController(scope = this)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                ProvideOverrideWindowInsets(
                    statusBars = WindowInsets(top = 24.dp),
                    displayCutout = WindowInsets(top = 40.dp, left = 16.dp, right = 16.dp),
                    navigationBars = WindowInsets(bottom = 24.dp),
                ) {
                    Box(modifier = Modifier.width(380.dp).height(760.dp)) {
                        AppFeedbackHost(controller = controller)
                    }
                }
            }
        }

        controller.showInfo("Notice synced")
        testScheduler.runCurrent()
        composeRule.waitForIdle()
        val bannerBounds = composeRule.onNodeWithTag("feedback_banner").getBoundsInRoot()
        assertTrue(
            "Feedback banner top (${bannerBounds.top}) must clear 40dp cutout",
            bannerBounds.top >= 40.dp,
        )
        assertTrue("Feedback banner left (${bannerBounds.left}) must clear 16dp cutout", bannerBounds.left >= 16.dp)
        assertTrue("Feedback banner right (${bannerBounds.right}) must clear 16dp cutout", bannerBounds.right <= 364.dp)

        controller.showConfirm(
            title = "Confirm",
            message = "Proceed?",
            confirmLabel = "Yes",
            cancelLabel = "No",
            onConfirm = {},
        )
        testScheduler.runCurrent()
        composeRule.waitForIdle()
        val confirmBounds = composeRule.onNodeWithTag("feedback_confirm_dialog").getBoundsInRoot()
        assertTrue(
            "Confirm dialog top (${confirmBounds.top}) must clear 40dp cutout",
            confirmBounds.top >= 40.dp,
        )
        controller.dismissConfirm()
        testScheduler.runCurrent()

        val loadingJob = launch {
            controller.withLoading("Loading…", "Taking longer…") {
                delay(500L)
            }
        }
        testScheduler.advanceTimeBy(310L)
        testScheduler.runCurrent()
        composeRule.waitForIdle()
        val loadingBounds = composeRule.onNodeWithTag("feedback_loading_card").getBoundsInRoot()
        assertTrue(
            "Loading card top (${loadingBounds.top}) must clear 40dp cutout",
            loadingBounds.top >= 40.dp,
        )
        advanceUntilIdle()
        loadingJob.join()
        controller.clearAll()
    }
}
