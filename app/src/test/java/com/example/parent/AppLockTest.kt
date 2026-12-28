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
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.example.parent.ads.AdsController
import com.example.parent.auth.AuthGateway
import com.example.parent.auth.AuthUser
import com.example.parent.auth.SignInResult
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.ParentPreferences
import com.example.parent.model.AppLanguage
import com.example.parent.model.AppLockGraceDelay
import com.example.parent.model.ThemeMode
import com.example.parent.network.ConnectivityMonitor
import com.example.parent.security.AppLockStateMachine
import com.example.parent.security.AppLockStatusKind
import com.example.parent.security.AppLockUiState
import com.example.parent.security.BiometricAuthResult
import com.example.parent.security.BiometricAuthenticator
import com.example.parent.security.BiometricAvailability
import com.example.parent.ui.navigation.SchoolParentApp
import com.example.parent.ui.screens.AppLockScreen
import com.example.parent.ui.state.AppScreen
import com.example.parent.ui.state.MainTab
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.theme.SchoolParentTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppLockTest {

    private val testDispatcher = StandardTestDispatcher()
    private val composeRule = createComposeRule()
    private lateinit var app: Application

    // Reset Dispatchers.Main only after composeRule finishes disposing SchoolParentApp.
    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(
            object : TestWatcher() {
                override fun starting(description: Description) {
                    Dispatchers.setMain(testDispatcher)
                    app = ApplicationProvider.getApplicationContext()
                }

                override fun finished(description: Description) {
                    Dispatchers.resetMain()
                }
            },
        )
        .around(composeRule)

    private class FakePreferences(
        initialLockEnabled: Boolean = false,
        initialGraceDelay: AppLockGraceDelay = AppLockGraceDelay.SECONDS_30,
        initialLastTab: String? = null,
        initialChildId: String? = null,
    ) : ParentPreferences {
        private val lang = MutableStateFlow(AppLanguage.HINDI)
        private val theme = MutableStateFlow(ThemeMode.SYSTEM)
        private val childId = MutableStateFlow(initialChildId)
        private val lockEnabled = MutableStateFlow(initialLockEnabled)
        private val graceDelay = MutableStateFlow(initialGraceDelay)
        private val crashEnabled = MutableStateFlow(false)
        private val lastTab = MutableStateFlow(initialLastTab)

        override val languageFlow: Flow<AppLanguage> = lang
        override val themeModeFlow: Flow<ThemeMode> = theme
        override val selectedChildIdFlow: Flow<String?> = childId
        override val appLockEnabledFlow: Flow<Boolean> = lockEnabled
        override val appLockGraceDelayFlow: Flow<AppLockGraceDelay> = graceDelay
        override val crashReportsEnabledFlow: Flow<Boolean> = crashEnabled
        override val lastTabKeyFlow: Flow<String?> = lastTab

        override suspend fun setLanguage(language: AppLanguage) {
            lang.value = language
        }

        override suspend fun setThemeMode(mode: ThemeMode) {
            theme.value = mode
        }

        override suspend fun setSelectedChildId(childId: String) {
            this.childId.value = childId
        }

        override suspend fun setAppLockEnabled(enabled: Boolean) {
            lockEnabled.value = enabled
        }

        override suspend fun setAppLockGraceDelay(delay: AppLockGraceDelay) {
            graceDelay.value = delay
        }

        override suspend fun setCrashReportsEnabled(enabled: Boolean) {
            crashEnabled.value = enabled
        }

        override suspend fun setLastTabKey(tabKey: String) {
            lastTab.value = tabKey
        }
    }

    private class StubConnectivity(initialOnline: Boolean = true) : ConnectivityMonitor {
        val mutableOnline = MutableStateFlow(initialOnline)
        override val isOnline: StateFlow<Boolean> = mutableOnline
        override fun refreshStatus(): Boolean = mutableOnline.value
        override fun start() {}
        override fun stop() {}
    }

    private class SignedInAuth : AuthGateway {
        private val user = AuthUser("u_1", "Parent", "parent@example.com", isDemoMode = false)
        var signOutCalls = 0
        override fun isFirebaseConfigured(): Boolean = true
        override fun resolveWebClientId(): String = "web-client"
        override fun currentSignedInUser(): AuthUser = user
        override suspend fun signInWithGoogle(activityContext: Context): SignInResult = SignInResult.Success(user)
        override suspend fun signOut() {
            signOutCalls += 1
        }
    }

    private class FakeBiometricAuthenticator(
        var availability: BiometricAvailability = BiometricAvailability.AVAILABLE,
        var nextResult: BiometricAuthResult = BiometricAuthResult.Success,
    ) : BiometricAuthenticator {
        var authCalls = 0
        var lastAllowDeviceCredentialOnly = false

        override fun checkAvailability(): BiometricAvailability = availability

        override fun authenticate(
            activity: FragmentActivity,
            title: String,
            subtitle: String,
            allowDeviceCredentialOnly: Boolean,
            onResult: (BiometricAuthResult) -> Unit,
        ) {
            authCalls += 1
            lastAllowDeviceCredentialOnly = allowDeviceCredentialOnly
            onResult(nextResult)
        }
    }

    @Test
    fun `state machine enforces grace delays and lockout recovery accurately`() {
        var nowMs = 1_000L
        val machine = AppLockStateMachine(timeProvider = { nowMs })
        machine.syncPreferences(
            enabled = true,
            graceDelay = AppLockGraceDelay.SECONDS_30,
            isAuthenticatedSession = true,
        )
        machine.onSessionReady(isAuthenticatedSession = true, justCompletedInteractiveSignIn = false)

        // Cold start must lock immediately
        assertTrue(machine.state.value.isLocked)

        // Cancelled stays locked with status
        machine.onAuthenticationResult(BiometricAuthResult.Cancelled, wasEnableFlow = false)
        assertTrue(machine.state.value.isLocked)
        assertEquals(AppLockStatusKind.CANCELLED, machine.state.value.statusKind)

        // Hardware error exposes device credential fallback
        machine.onAuthenticationResult(
            BiometricAuthResult.HardwareError("Sensor busy", canRetryWithDeviceCredential = true),
            wasEnableFlow = false,
        )
        assertTrue(machine.state.value.isLocked)
        assertTrue(machine.state.value.canRetryWithDeviceCredential)

        // Unlock succeeds
        machine.onAuthenticationResult(BiometricAuthResult.Success, wasEnableFlow = false)
        assertFalse(machine.state.value.isLocked)

        // Background < 30s keeps unlocked
        machine.onBackgrounded(isAuthenticatedSession = true)
        nowMs += 20_000L
        machine.onForegrounded(isAuthenticatedSession = true)
        assertFalse(machine.state.value.isLocked)

        // Background >= 30s locks again
        machine.onBackgrounded(isAuthenticatedSession = true)
        nowMs += 31_000L
        machine.onForegrounded(isAuthenticatedSession = true)
        assertTrue(machine.state.value.isLocked)

        // Immediate grace delay locks right away on background round-trip
        machine.onAuthenticationResult(BiometricAuthResult.Success, wasEnableFlow = false)
        machine.syncPreferences(true, AppLockGraceDelay.IMMEDIATE, isAuthenticatedSession = true)
        machine.onBackgrounded(isAuthenticatedSession = true)
        machine.onForegrounded(isAuthenticatedSession = true)
        assertTrue(machine.state.value.isLocked)

        // Backgrounding while prompting does NOT clobber lock state
        machine.markPromptStarted()
        machine.onBackgrounded(isAuthenticatedSession = true)
        assertTrue(machine.state.value.isPrompting)
    }

    @Test
    fun `enabling App Lock requires auth success and stays OFF if no device credential or cancelled`() = runTest(testDispatcher) {
        val prefs = FakePreferences(initialLockEnabled = false)
        val authenticator = FakeBiometricAuthenticator(
            availability = BiometricAvailability.NO_CREDENTIAL_ENROLLED,
        )
        val activity = Robolectric.buildActivity(FragmentActivity::class.java).create().get()
        val vm = ParentAppViewModel(
            application = app,
            dataSource = FakeParentDataSource(),
            authGateway = SignedInAuth(),
            connectivityMonitor = StubConnectivity(),
            preferences = prefs,
            adsController = AdsController(),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
            biometricAuthenticator = authenticator,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()
        assertFalse(vm.uiState.value.appLock.isEnabled)

        // Device without screen lock -> stays OFF and shows help banner
        vm.requestToggleAppLock(activity, enable = true)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.appLock.isEnabled)
        assertTrue(vm.uiState.value.appLockEnrollmentHelpVisible)
        assertEquals(0, authenticator.authCalls)

        // Device with screen lock, user cancels prompt -> stays OFF
        authenticator.availability = BiometricAvailability.AVAILABLE
        authenticator.nextResult = BiometricAuthResult.Cancelled
        vm.requestToggleAppLock(activity, enable = true)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.appLock.isEnabled)
        assertEquals(1, authenticator.authCalls)

        // User completes auth -> lock turns ON and persists
        authenticator.nextResult = BiometricAuthResult.Success
        vm.requestToggleAppLock(activity, enable = true)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.appLock.isEnabled)
        assertFalse(vm.uiState.value.appLockEnrollmentHelpVisible)

        // Grace delay change persists cleanly
        vm.setAppLockGraceDelay(AppLockGraceDelay.MINUTES_5)
        advanceUntilIdle()
        assertEquals(AppLockGraceDelay.MINUTES_5, vm.uiState.value.appLock.graceDelay)
    }

    @Test
    fun `cold start with App Lock enabled locks before loading child data and unlocks cleanly`() = runTest(testDispatcher) {
        val prefs = FakePreferences(
            initialLockEnabled = true,
            initialGraceDelay = AppLockGraceDelay.SECONDS_30,
        )
        val authenticator = FakeBiometricAuthenticator(nextResult = BiometricAuthResult.Success)
        val activity = Robolectric.buildActivity(FragmentActivity::class.java).create().get()
        val vm = ParentAppViewModel(
            application = app,
            dataSource = FakeParentDataSource(),
            authGateway = SignedInAuth(),
            connectivityMonitor = StubConnectivity(),
            preferences = prefs,
            adsController = AdsController(),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
            biometricAuthenticator = authenticator,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()
        assertEquals(AppScreen.MAIN, vm.uiState.value.currentScreen)
        assertTrue(vm.uiState.value.appLock.isLocked)
        assertTrue("Zero children loaded while locked", vm.uiState.value.children.isEmpty())

        vm.unlockApp(activity, allowDeviceCredentialOnly = false)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.appLock.isLocked)
        assertTrue("Children load once unlocked", vm.uiState.value.children.isNotEmpty())
    }

    @Test
    fun `SchoolParentApp composes zero child data or ads when locked and OfflineBlockingDialog still renders`() = runTest(testDispatcher) {
        val prefs = FakePreferences(initialLockEnabled = true)
        val connectivity = StubConnectivity(initialOnline = false)
        val vm = ParentAppViewModel(
            application = app,
            dataSource = FakeParentDataSource(),
            authGateway = SignedInAuth(),
            connectivityMonitor = connectivity,
            preferences = prefs,
            adsController = AdsController(),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
            biometricAuthenticator = FakeBiometricAuthenticator(nextResult = BiometricAuthResult.Cancelled),
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()

        composeRule.setContent {
            val state = vm.uiState.value
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                SchoolParentApp(uiState = state, viewModel = vm)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("app_lock_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("offline_blocking_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("home_today_glance").assertDoesNotExist()
        composeRule.onNodeWithTag("floating_bottom_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("ad_banner_container").assertDoesNotExist()
        advanceUntilIdle()
    }

    @Test
    fun `AppLockScreen renders hardware fallback device PIN button and 320dp 1_3x scale cleanly`() {
        var unlockClicks = 0
        var pinClicks = 0
        var signOutClicks = 0

        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 1.3f),
            ) {
                SchoolParentTheme(darkTheme = true, isHindi = true, reduceMotion = true) {
                    Box(
                        modifier = Modifier
                            .width(320.dp)
                            .fillMaxHeight(),
                    ) {
                        AppLockScreen(
                            lockState = AppLockUiState(
                                isEnabled = true,
                                isLocked = true,
                                canRetryWithDeviceCredential = true,
                                statusKind = AppLockStatusKind.HARDWARE_ERROR,
                            ),
                            onUnlockClick = { unlockClicks += 1 },
                            onDeviceCredentialClick = { pinClicks += 1 },
                            onSignOutClick = { signOutClicks += 1 },
                            onAutoPrompt = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("app_lock_status_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("app_lock_unlock_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("app_lock_device_credential_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("app_lock_sign_out_button").performScrollTo().assertIsDisplayed().performClick()

        assertEquals(1, unlockClicks)
        assertEquals(1, pinClicks)
        assertEquals(1, signOutClicks)
    }

    @Test
    fun `SavedStateHandle and Preferences restore last selected tab and child after process death`() = runTest(testDispatcher) {
        val handle = SavedStateHandle(
            mapOf(
                "parent_last_tab" to MainTab.FEES.name,
                "parent_selected_child_id" to "child_2",
            ),
        )
        val vm = ParentAppViewModel(
            application = app,
            dataSource = FakeParentDataSource(),
            authGateway = SignedInAuth(),
            connectivityMonitor = StubConnectivity(),
            preferences = FakePreferences(),
            adsController = AdsController(),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
            savedStateHandle = handle,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()
        assertEquals(MainTab.FEES, vm.uiState.value.currentTab)
        assertEquals(1, vm.uiState.value.selectedChildIndex)
        assertEquals("child_2", vm.uiState.value.selectedChild?.child?.id)
    }
}
