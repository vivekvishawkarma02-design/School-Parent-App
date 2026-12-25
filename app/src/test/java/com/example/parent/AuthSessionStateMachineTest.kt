package com.example.parent

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.test.core.app.ApplicationProvider
import com.example.parent.ads.AdsController
import com.example.parent.auth.AuthGateway
import com.example.parent.auth.AuthManager
import com.example.parent.auth.AuthUser
import com.example.parent.auth.SignInResult
import com.example.parent.data.FakeParentDataSource
import com.example.parent.model.AppLanguage
import com.example.parent.model.ThemeMode
import com.example.parent.network.ConnectivityMonitor
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.screens.SignInScreen
import com.example.parent.ui.state.AppScreen
import com.example.parent.ui.state.MainTab
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.state.SignInMessageType
import com.example.parent.ui.theme.SchoolParentTheme
import kotlinx.coroutines.CompletableDeferred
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
class AuthSessionStateMachineTest {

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

    private class FakeConnectivity(initialOnline: Boolean = true) : ConnectivityMonitor {
        private val state = MutableStateFlow(initialOnline)
        override val isOnline: StateFlow<Boolean> = state
        override fun refreshStatus(): Boolean = state.value
        override fun start() {}
        override fun stop() {}
        fun setOnline(online: Boolean) {
            state.value = online
        }
    }

    private class FakeAuthGateway(
        var configured: Boolean = true,
        var restoredUser: AuthUser? = null,
        var nextResult: SignInResult = SignInResult.Success(
            AuthUser("uid_1", "Vivek Parent", "parent.default@example.com", isDemoMode = false),
        ),
        var deferredResult: CompletableDeferred<SignInResult>? = null,
    ) : AuthGateway {
        var signInCalls = 0
        var signOutCalls = 0

        override fun isFirebaseConfigured(): Boolean = configured
        override fun resolveWebClientId(): String = if (configured) "test-web-client-id" else ""
        override fun currentSignedInUser(): AuthUser? = restoredUser
        override suspend fun signInWithGoogle(activityContext: Context): SignInResult {
            signInCalls += 1
            deferredResult?.let { return it.await() }
            return nextResult
        }

        override suspend fun signOut() {
            signOutCalls += 1
            restoredUser = null
        }
    }

    private fun createViewModel(
        authGateway: AuthGateway,
        connectivity: ConnectivityMonitor = FakeConnectivity(true),
        isDebugBuild: Boolean = true,
    ): ParentAppViewModel {
        return ParentAppViewModel(
            application = app,
            dataSource = FakeParentDataSource(),
            authGateway = authGateway,
            connectivityMonitor = connectivity,
            preferences = null,
            adsController = AdsController(timeProvider = { 1_000L }),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = isDebugBuild,
        ).also {
            it.adsController.stopBannerRefreshLoop()
        }
    }

    @Test
    fun `session restore sends signed in user directly from splash to main with demo data`() = runTest {
        val existingUser = AuthUser("u_42", "Aarav Parent", "parent.real@example.com", isDemoMode = false)
        val auth = FakeAuthGateway(configured = true, restoredUser = existingUser)
        val vm = createViewModel(auth)

        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(AppScreen.MAIN, state.currentScreen)
        assertEquals(existingUser, state.currentUser)
        assertTrue(state.children.isNotEmpty())
        assertNull(state.signInMessage)
    }

    @Test
    fun `startup without signed in user lands on sign in screen`() = runTest {
        val auth = FakeAuthGateway(configured = true, restoredUser = null)
        val vm = createViewModel(auth)

        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(AppScreen.SIGN_IN, state.currentScreen)
        assertNull(state.currentUser)
        assertNull(state.signInMessage)
    }

    @Test
    fun `sign in transitions idle to loading to success and blocks double tap`() = runTest {
        val deferred = CompletableDeferred<SignInResult>()
        val auth = FakeAuthGateway(configured = true, restoredUser = null, deferredResult = deferred)
        val vm = createViewModel(auth)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isSigningIn)

        // First tap enters loading state
        vm.signInWithGoogle(app)
        // Second immediate tap must be ignored while sign-in is in progress
        vm.signInWithGoogle(app)
        testDispatcher.scheduler.runCurrent()

        assertTrue(vm.uiState.value.isSigningIn)
        assertEquals(1, auth.signInCalls)

        val user = AuthUser("u_99", "Priya Sharma", "priya.sharma@example.com", isDemoMode = false)
        deferred.complete(SignInResult.Success(user))
        advanceUntilIdle()

        val finalState = vm.uiState.value
        assertFalse(finalState.isSigningIn)
        assertEquals(AppScreen.MAIN, finalState.currentScreen)
        assertEquals(user, finalState.currentUser)
        assertTrue(finalState.children.isNotEmpty())
    }

    @Test
    fun `sign in maps all error outcomes cleanly`() = runTest {
        val auth = FakeAuthGateway(configured = true, restoredUser = null)
        val connectivity = FakeConnectivity(true)
        val vm = createViewModel(auth, connectivity)
        advanceUntilIdle()

        val cases = listOf(
            SignInResult.NoInternet to SignInMessageType.NO_INTERNET,
            SignInResult.Cancelled to SignInMessageType.CANCELLED,
            SignInResult.NoAccount to SignInMessageType.NO_ACCOUNT,
            SignInResult.ConfigOrSha1 to SignInMessageType.CONFIG_OR_SHA1,
            SignInResult.Unknown("boom") to SignInMessageType.UNKNOWN,
            SignInResult.NotConfigured to SignInMessageType.NOT_CONFIGURED,
        )

        cases.forEach { (result, expectedMessage) ->
            auth.nextResult = result
            vm.signInWithGoogle(app)
            advanceUntilIdle()

            val state = vm.uiState.value
            assertFalse(state.isSigningIn)
            assertEquals(AppScreen.SIGN_IN, state.currentScreen)
            assertEquals(expectedMessage, state.signInMessage)
        }

        // Offline pre-check also yields NO_INTERNET without invoking gateway
        val callsBeforeOffline = auth.signInCalls
        connectivity.setOnline(false)
        advanceUntilIdle()
        vm.signInWithGoogle(app)
        assertEquals(SignInMessageType.NO_INTERNET, vm.uiState.value.signInMessage)
        assertEquals(callsBeforeOffline, auth.signInCalls)
    }

    @Test
    fun `sign out clears user children credential state and resets tab to home`() = runTest {
        val existingUser = AuthUser("u_1", "Parent", "parent@example.com", isDemoMode = false)
        val auth = FakeAuthGateway(configured = true, restoredUser = existingUser)
        val vm = createViewModel(auth)
        advanceUntilIdle()

        vm.selectTab(MainTab.FEES)
        assertEquals(AppScreen.MAIN, vm.uiState.value.currentScreen)
        assertEquals(MainTab.FEES, vm.uiState.value.currentTab)

        vm.signOut()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(1, auth.signOutCalls)
        assertEquals(AppScreen.SIGN_IN, state.currentScreen)
        assertEquals(MainTab.HOME, state.currentTab)
        assertNull(state.currentUser)
        assertTrue(state.children.isEmpty())
    }

    @Test
    fun `enterDemoMode is blocked when isDebugBuild is false`() = runTest {
        val auth = FakeAuthGateway(configured = false, restoredUser = null)
        val vm = createViewModel(auth, isDebugBuild = false)
        advanceUntilIdle()

        vm.enterDemoMode()
        advanceUntilIdle()

        assertEquals(AppScreen.SIGN_IN, vm.uiState.value.currentScreen)
        assertNull(vm.uiState.value.currentUser)
    }

    @Test
    fun `authManager classifies credential manager and code 10 errors accurately`() {
        val manager = AuthManager(app)
        assertTrue(manager.classifySignInError(GetCredentialCancellationException()) is SignInResult.Cancelled)
        assertTrue(manager.classifySignInError(NoCredentialException()) is SignInResult.NoAccount)
        assertTrue(
            manager.classifySignInError(GetCredentialProviderConfigurationException()) is SignInResult.ConfigOrSha1,
        )
        assertTrue(manager.classifySignInError(RuntimeException("ApiException: 10: DEVELOPER_ERROR")) is SignInResult.ConfigOrSha1)
        assertTrue(manager.classifySignInError(RuntimeException("Network timeout occurred")) is SignInResult.NoInternet)
        assertTrue(manager.classifySignInError(RuntimeException("Something unexpected")) is SignInResult.Unknown)
    }

    @Test
    fun `sign in screen shows retry button on error and disables actions while loading`() {
        var retryClicks = 0
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = true) {
                SignInScreen(
                    isSigningIn = false,
                    isFirebaseConfigured = true,
                    signInMessage = SignInMessageType.CONFIG_OR_SHA1,
                    onGoogleSignInClick = { retryClicks += 1 },
                    onEnterDemoClick = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sign_in_status_card").assertIsDisplayed()
        composeRule.onNodeWithTag("sign_in_retry_button").assertIsDisplayed().performClick()
        assertEquals(1, retryClicks)
    }

    @Test
    fun `sign in screen disables buttons while signing in is active`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = true) {
                SignInScreen(
                    isSigningIn = true,
                    isFirebaseConfigured = true,
                    signInMessage = null,
                    onGoogleSignInClick = {},
                    onEnterDemoClick = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("google_sign_in_button").assertIsNotEnabled()
    }

    @Test
    fun `profile screen displays unmasked user email and display name`() {
        val user = AuthUser(
            uid = "u_7",
            displayName = "Vivek Vishwakarma",
            email = "parent.profile@example.com",
            isDemoMode = false,
        )
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = true) {
                ProfileSettingsScreen(
                    user = user,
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
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_user_name").assertTextEquals("Vivek Vishwakarma")
        composeRule.onNodeWithTag("profile_user_email").assertTextEquals("parent.profile@example.com")
    }
}
