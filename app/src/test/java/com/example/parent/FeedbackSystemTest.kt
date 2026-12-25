package com.example.parent

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.parent.ads.AdsController
import com.example.parent.auth.AuthGateway
import com.example.parent.auth.AuthUser
import com.example.parent.auth.SignInResult
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.ParentChildrenLoadState
import com.example.parent.data.ParentDataSource
import com.example.parent.model.ChildSummary
import com.example.parent.network.ConnectivityMonitor
import com.example.parent.ui.feedback.AppFeedbackHost
import com.example.parent.ui.feedback.FeedbackController
import com.example.parent.ui.feedback.FeedbackSanitizer
import com.example.parent.ui.feedback.FeedbackSeverity
import com.example.parent.ui.navigation.SchoolParentApp
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.theme.SchoolParentTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class FeedbackSystemTest {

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
    fun `sanitizer strips stack traces and masks phones emails and aadhaar numbers`() {
        val raw = """
            java.lang.IllegalStateException: Unable to sync record for 9876543210, email parent.user@example.com, ID 1234 5678 9012
                at com.example.parent.data.Repo.load(Repo.kt:42)
                at kotlinx.coroutines.Coroutine.run(Coroutine.kt:19)
            Caused by: java.io.IOException: timeout
            ... 12 more
        """.trimIndent()

        val clean = FeedbackSanitizer.sanitize(raw, fallback = "Generic error")
        assertFalse(clean.contains("at com.example"))
        assertFalse(clean.contains("Caused by:"))
        assertFalse(clean.contains("IllegalStateException"))
        assertFalse(clean.contains("9876543210"))
        assertFalse(clean.contains("parent.user@example.com"))
        assertFalse(clean.contains("1234 5678 9012"))
        assertTrue(clean.contains("******3210"))
        assertTrue(clean.contains("p***@example.com"))
        assertTrue(clean.contains("XXXX-XXXX-9012"))

        val stackOnly = FeedbackSanitizer.sanitizeThrowable(
            RuntimeException("java.lang.NullPointerException:"),
            fallback = "Fallback message",
        )
        assertEquals("Fallback message", stackOnly)
    }

    @Test
    fun `controller queues banners, suppresses duplicates within 2s, and auto-dismisses after 2_5s`() = runTest(testDispatcher) {
        var nowMs = 10_000L
        val controller = FeedbackController(
            scope = this,
            timeProvider = { nowMs },
        )

        assertTrue(controller.showSuccess("Updated"))
        assertFalse("Duplicate within 2s must be suppressed", controller.showSuccess("Updated"))

        nowMs += 1_500L
        assertFalse("Duplicate at 1.5s must still be suppressed", controller.showSuccess("Updated"))

        assertTrue("Different message should enqueue", controller.showInfo("Sync complete"))
        assertEquals("Updated", controller.currentBanner.value?.message)
        assertEquals(FeedbackSeverity.SUCCESS, controller.currentBanner.value?.severity)

        // Auto-dismiss after 2.5s promotes next queued banner
        advanceTimeBy(2_500L)
        runCurrent()
        assertEquals("Sync complete", controller.currentBanner.value?.message)

        // Second banner also auto-dismisses after 2.5s
        advanceTimeBy(2_500L)
        runCurrent()
        assertNull(controller.currentBanner.value)

        // Same message allowed again after >= 2s window
        nowMs += 2_100L
        assertTrue(controller.showSuccess("Updated"))
        controller.clearAll()
    }

    @Test
    fun `withLoading shows centered loading and escalates after 10s`() = runTest(testDispatcher) {
        val controller = FeedbackController(scope = this)
        val gate = CompletableDeferred<String>()

        val job = launch {
            controller.withLoading(
                message = "Loading records…",
                escalatedMessage = "Taking longer than usual…",
            ) {
                gate.await()
            }
        }

        advanceTimeBy(310L)
        runCurrent()
        val initial = controller.loadingState.value
        assertNotNull(initial)
        assertEquals("Loading records…", initial?.message)
        assertFalse(initial?.isEscalated == true)
        assertTrue(controller.isBlockingOverlayActive.value)

        advanceTimeBy(9_900L)
        runCurrent()
        assertFalse(controller.loadingState.value?.isEscalated == true)

        advanceTimeBy(200L)
        runCurrent()
        assertTrue(controller.loadingState.value?.isEscalated == true)

        gate.complete("done")
        advanceUntilIdle()
        job.join()

        assertNull(controller.loadingState.value)
        assertFalse(controller.isBlockingOverlayActive.value)
    }

    @Test
    fun `AppFeedbackHost renders banner, confirm dialog, and loading card with escalation`() = runTest(testDispatcher) {
        val controller = FeedbackController(scope = this)
        var confirmed = false

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                AppFeedbackHost(controller = controller)
            }
        }

        controller.showWarning("Pending fees alert")
        runCurrent()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("feedback_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("feedback_banner_text").assertTextContains("Pending fees alert")

        controller.showConfirm(
            title = "Sign out?",
            message = "Confirm action",
            confirmLabel = "Sign Out",
            cancelLabel = "Cancel",
            onConfirm = { confirmed = true },
        )
        runCurrent()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("feedback_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("feedback_confirm_accept").performClick()
        runCurrent()
        composeRule.waitForIdle()
        assertTrue(confirmed)

        val job = launch {
            controller.withLoading("Fetching…", "Still working…") {
                delay(12_000L)
            }
        }
        advanceTimeBy(310L)
        runCurrent()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("feedback_loading_card").assertIsDisplayed()

        advanceTimeBy(10_500L)
        runCurrent()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("feedback_loading_escalated_text").assertIsDisplayed()

        advanceUntilIdle()
        job.join()
        controller.clearAll()
    }

    @Test
    fun `OfflineBlockingDialog renders above AppFeedbackHost and clears when back online`() = runTest(testDispatcher) {
        val connectivityState = MutableStateFlow(true)
        val connectivity = object : ConnectivityMonitor {
            override val isOnline: StateFlow<Boolean> = connectivityState
            override fun refreshStatus(): Boolean = connectivityState.value
            override fun start() {}
            override fun stop() {}
        }
        val auth = object : AuthGateway {
            private val user = AuthUser("u_1", "Parent", "p@example.com", isDemoMode = true)
            override fun isFirebaseConfigured(): Boolean = true
            override fun resolveWebClientId(): String = "web"
            override fun currentSignedInUser(): AuthUser = user
            override suspend fun signInWithGoogle(activityContext: Context): SignInResult = SignInResult.Success(user)
            override suspend fun signOut() {}
        }
        val delegate = FakeParentDataSource()
        val emptyDataSource = object : ParentDataSource by delegate {
            override fun observeChildren(guardianUid: String): Flow<ParentChildrenLoadState> =
                flowOf(ParentChildrenLoadState.Success(emptyList()))

            override suspend fun children(): List<ChildSummary> = emptyList()
        }
        val vm = ParentAppViewModel(
            application = app,
            dataSource = emptyDataSource,
            authGateway = auth,
            connectivityMonitor = connectivity,
            preferences = null,
            adsController = AdsController(timeProvider = { 1_000L }),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()

        composeRule.setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                SchoolParentApp(uiState = state, viewModel = vm)
            }
        }

        vm.feedbackController.showInfo("Notice synced")
        runCurrent()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("feedback_banner").assertIsDisplayed()

        connectivityState.value = false
        vm.refreshConnectivity()
        advanceUntilIdle()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("offline_blocking_dialog").assertIsDisplayed()

        connectivityState.value = true
        vm.refreshConnectivity()
        advanceUntilIdle()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("offline_blocking_dialog").assertDoesNotExist()

        vm.feedbackController.clearAll()
    }
}
