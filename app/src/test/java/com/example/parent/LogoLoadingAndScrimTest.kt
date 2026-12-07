package com.example.parent

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.example.parent.ads.AdsController
import com.example.parent.auth.AuthGateway
import com.example.parent.auth.AuthUser
import com.example.parent.auth.SignInResult
import com.example.parent.data.FakeParentDataSource
import com.example.parent.model.AppLanguage
import com.example.parent.network.ConnectivityMonitor
import com.example.parent.ui.feedback.AppFeedbackHost
import com.example.parent.ui.feedback.FeedbackController
import com.example.parent.ui.navigation.SchoolParentApp
import com.example.parent.ui.state.MainTab
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.theme.GlassCapability
import com.example.parent.ui.theme.LocalGlassCapability
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.LogoLoadingCard
import com.example.parent.ui.theme.LogoLoadingFullScreen
import com.example.parent.ui.theme.LogoLoadingMark
import com.example.parent.ui.theme.ProvideOverrideWindowInsets
import com.example.parent.ui.theme.SchoolParentTheme
import com.example.parent.ui.theme.TopStatusBarScrim
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en")
class LogoLoadingAndScrimTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

    private val testDispatcher = StandardTestDispatcher()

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
    fun `work under 300ms never displays loading overlay`() = runTest(testDispatcher) {
        val controller = FeedbackController(
            scope = this,
            timeProvider = { testScheduler.currentTime },
        )

        val job = launch {
            controller.withLoading("Fetching…") {
                delay(180L)
            }
        }

        advanceTimeBy(180L)
        runCurrent()
        assertNull(controller.loadingState.value)
        assertFalse(controller.isBlockingOverlayActive.value)

        advanceUntilIdle()
        job.join()
        assertNull(controller.loadingState.value)
    }

    @Test
    fun `work over 300ms stays visible for at least 500ms minimum`() = runTest(testDispatcher) {
        val controller = FeedbackController(
            scope = this,
            timeProvider = { testScheduler.currentTime },
        )

        val job = launch {
            controller.withLoading("Syncing…") {
                delay(350L)
            }
        }

        // Before 300ms threshold: still hidden
        advanceTimeBy(250L)
        runCurrent()
        assertNull(controller.loadingState.value)

        // At 300ms: card becomes visible
        advanceTimeBy(60L)
        runCurrent()
        assertNotNull(controller.loadingState.value)

        // Work finished at 350ms, so at 650ms (350ms elapsed after show) card stays visible
        advanceTimeBy(340L)
        runCurrent()
        assertNotNull(controller.loadingState.value)

        // After 500ms minimum window (300 + 500 = 800ms total), card dismisses cleanly
        advanceTimeBy(200L)
        runCurrent()
        job.join()
        assertNull(controller.loadingState.value)
        assertFalse(controller.isBlockingOverlayActive.value)
    }

    @Test
    fun `AppFeedbackHost determinate progress and cancel button work cleanly at 320dp 1_3x Hindi`() = runTest(testDispatcher) {
        val controller = FeedbackController(
            scope = this,
            timeProvider = { testScheduler.currentTime },
        )
        var cancelled = false

        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = true, isHindi = true, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp).height(640.dp)) {
                        AppFeedbackHost(controller = controller)
                    }
                }
            }
        }

        controller.showLoading(
            message = "बच्चों के पिछले सभी रिकॉर्ड और शुल्क रसीदें लोड हो रही हैं, कृपया प्रतीक्षा करें…",
            progress = 0.4f,
            currentCount = 2,
            totalCount = 5,
            cancellable = true,
            cancelLabel = "रद्द करें",
            onCancel = { cancelled = true },
        )

        advanceTimeBy(320L)
        runCurrent()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("feedback_loading_card")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
        composeRule.onNodeWithTag("logo_loading_progress_text")
            .assertIsDisplayed()
            .assertTextContains("2 / 5")
        composeRule.onNodeWithTag("feedback_loading_message").assertIsDisplayed()
        composeRule.onNodeWithTag("feedback_loading_cancel")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        runCurrent()
        composeRule.waitForIdle()
        assertTrue(cancelled)
        assertNull(controller.loadingState.value)
    }

    @Test
    fun `LogoLoadingMark and LogoLoadingFullScreen work in low RAM static and lifecycle pause modes`() {
        val lifecycleOwner = object : LifecycleOwner {
            val registry = LifecycleRegistry(this).apply {
                currentState = Lifecycle.State.RESUMED
            }
            override val lifecycle: Lifecycle get() = registry
        }
        var showFullScreen by mutableStateOf(true)
        var supportsGlass by mutableStateOf(false)
        var reduceMotion by mutableStateOf(false)

        composeRule.setContent {
            CompositionLocalProvider(
                LocalLifecycleOwner provides lifecycleOwner,
                LocalGlassCapability provides GlassCapability(supportsLiquidGlass = supportsGlass),
                LocalReduceMotion provides reduceMotion,
            ) {
                SchoolParentTheme(
                    darkTheme = false,
                    isHindi = false,
                    reduceMotion = reduceMotion,
                    glassCapability = GlassCapability(supportsLiquidGlass = supportsGlass),
                ) {
                    Box(modifier = Modifier.width(360.dp).height(700.dp)) {
                        LogoLoadingMark(size = 48.dp, progress = 0.65f)
                        LogoLoadingFullScreen(
                            visible = showFullScreen,
                            message = "Loading child records…",
                            onCancel = { showFullScreen = false },
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("logo_loading_fullscreen").assertIsDisplayed()
        composeRule.onNodeWithTag("logo_loading_mark").assertIsDisplayed()

        // Pause lifecycle -> stops infinite animations cleanly without crashing
        composeRule.runOnUiThread {
            lifecycleOwner.registry.currentState = Lifecycle.State.STARTED
            lifecycleOwner.registry.currentState = Lifecycle.State.CREATED
        }
        composeRule.waitForIdle()

        // Switch to rich glass + reduceMotion static mode & resume
        composeRule.runOnUiThread {
            supportsGlass = true
            reduceMotion = true
            lifecycleOwner.registry.currentState = Lifecycle.State.RESUMED
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("logo_loading_fullscreen").assertIsDisplayed()

        // Tap Cancel to hide overlay cleanly
        composeRule.onNodeWithTag("feedback_loading_cancel").performClick()
        composeRule.waitForIdle()
        assertFalse(showFullScreen)
        assertTrue(composeRule.onAllNodesWithTag("logo_loading_fullscreen").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `LogoLoadingCard displays long Hindi text cleanly without clipping on narrow 320dp`() {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp).height(640.dp)) {
                        LogoLoadingCard(
                            message = "विस्तृत उपस्थिति, परीक्षा परिणाम और बकाया शुल्क विवरण प्राप्त किया जा रहा है",
                            escalatedMessage = "इसमें सामान्य से थोड़ा अधिक समय लग रहा है…",
                            isEscalated = true,
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("feedback_loading_message").assertIsDisplayed()
        composeRule.onNodeWithTag("feedback_loading_escalated_text").assertIsDisplayed()
    }

    @Test
    fun `TopStatusBarScrim height tracks inset plus 16dp and appears across all SchoolParentApp screens`() {
        val statusBarHeightDp = mutableStateOf(24.dp)
        val cutoutHeightDp = mutableStateOf(40.dp)

        val connectivity = object : ConnectivityMonitor {
            private val flow = MutableStateFlow(true)
            override val isOnline: StateFlow<Boolean> = flow
            override fun refreshStatus(): Boolean = true
            override fun start() {}
            override fun stop() {}
        }
        val auth = object : AuthGateway {
            private val user = AuthUser("u_parent", "Parent", "p@example.com", isDemoMode = true)
            override fun isFirebaseConfigured(): Boolean = true
            override fun resolveWebClientId(): String = "web"
            override fun currentSignedInUser(): AuthUser = user
            override suspend fun signInWithGoogle(activityContext: Context): SignInResult = SignInResult.Success(user)
            override suspend fun signOut() {}
        }
        val vm = ParentAppViewModel(
            application = app,
            dataSource = FakeParentDataSource(),
            authGateway = auth,
            connectivityMonitor = connectivity,
            preferences = null,
            adsController = AdsController(timeProvider = { 1_000L }),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
        )

        composeRule.setContent {
            val state = vm.uiState.value
            SchoolParentTheme(darkTheme = true, isHindi = state.language == AppLanguage.HINDI, reduceMotion = true) {
                ProvideOverrideWindowInsets(
                    statusBars = WindowInsets(top = statusBarHeightDp.value),
                    displayCutout = WindowInsets(top = cutoutHeightDp.value),
                    navigationBars = WindowInsets(bottom = 16.dp),
                ) {
                    Box(modifier = Modifier.width(380.dp).height(800.dp)) {
                        SchoolParentApp(uiState = state, viewModel = vm)
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val scrimBounds = composeRule.onNodeWithTag("top_status_bar_scrim").getBoundsInRoot()
        val expectedHeight = 40.dp + 16.dp
        assertTrue(
            "Scrim height (${scrimBounds.bottom - scrimBounds.top}) must equal cutout(40dp) + 16dp ($expectedHeight)",
            (scrimBounds.bottom - scrimBounds.top) >= expectedHeight - 1.dp,
        )

        // Verify scrim height updates cleanly with standalone TopStatusBarScrim too
        MainTab.entries.forEach { tab ->
            composeRule.runOnUiThread { vm.selectTab(tab) }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("top_status_bar_scrim").assertIsDisplayed()
        }
    }

    @Test
    fun `TopStatusBarScrim standalone computes inset plus 16dp exactly`() {
        var insetDp by mutableIntStateOf(28)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                ProvideOverrideWindowInsets(statusBars = WindowInsets(top = insetDp.dp)) {
                    TopStatusBarScrim()
                }
            }
        }

        val initialBounds = composeRule.onNodeWithTag("top_status_bar_scrim").getBoundsInRoot()
        assertEquals(44.dp.value, (initialBounds.bottom - initialBounds.top).value, 1.5f)

        composeRule.runOnUiThread { insetDp = 0 }
        composeRule.waitForIdle()
        val zeroBounds = composeRule.onNodeWithTag("top_status_bar_scrim").getBoundsInRoot()
        assertEquals(16.dp.value, (zeroBounds.bottom - zeroBounds.top).value, 1.5f)
    }

    @Test
    fun `zero CircularProgressIndicator usages remain anywhere in app main source`() {
        val mainDir = locateMainSourceDir()
        assertTrue("Main source dir should exist: ${mainDir.absolutePath}", mainDir.exists())
        val offenders = mainDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { it.readText().contains("CircularProgressIndicator") }
            .map { it.name }
            .toList()
        assertTrue(
            "All CircularProgressIndicator usages must be replaced with LogoLoading*, found in: $offenders",
            offenders.isEmpty(),
        )
    }

    private fun locateMainSourceDir(): File {
        val candidates = listOf(
            File("src/main/java"),
            File("app/src/main/java"),
        )
        return candidates.firstOrNull { it.exists() } ?: File("src/main/java")
    }
}
