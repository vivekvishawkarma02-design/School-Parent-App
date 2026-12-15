package com.example.parent

import android.app.Activity
import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.parent.ads.AdConsentGateway
import com.example.parent.ads.AdConsentState
import com.example.parent.ads.AdsConfig
import com.example.parent.ads.AdsController
import com.example.parent.ads.DebugConsentGeography
import com.example.parent.ads.FirebaseRemoteAdsConfigGateway
import com.example.parent.ads.LiquidGlassAdBannerSlot
import com.example.parent.ads.RemoteAdsConfigGateway
import com.example.parent.auth.AuthGateway
import com.example.parent.auth.AuthUser
import com.example.parent.auth.SignInResult
import com.example.parent.data.FakeParentDataSource
import com.example.parent.model.AppLanguage
import com.example.parent.model.ThemeMode
import com.example.parent.network.ConnectivityMonitor
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.theme.SchoolParentTheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayReleaseReadinessTest {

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

    private class StubConnectivity : ConnectivityMonitor {
        private val state = MutableStateFlow(true)
        override val isOnline: StateFlow<Boolean> = state
        override fun refreshStatus(): Boolean = true
        override fun start() {}
        override fun stop() {}
    }

    private class SignedInAuth : AuthGateway {
        private val user = AuthUser("u_1", "Parent", "parent@example.com", isDemoMode = false)
        override fun isFirebaseConfigured(): Boolean = true
        override fun resolveWebClientId(): String = "web-client"
        override fun currentSignedInUser(): AuthUser = user
        override suspend fun signInWithGoogle(activityContext: Context): SignInResult = SignInResult.Success(user)
        override suspend fun signOut() {}
    }

    private class FakeAdConsentGateway(
        initial: AdConsentState = AdConsentState(canRequestAds = false, isPrivacyOptionsRequired = false),
    ) : AdConsentGateway {
        private val state = MutableStateFlow(initial)
        override val consentState: StateFlow<AdConsentState> = state.asStateFlow()

        var launchRefreshCalls = 0
        var privacyFormCalls = 0
        var nextStateAfterRefresh: AdConsentState = initial

        override fun refreshConsentOnLaunch(activity: Activity, onReady: () -> Unit) {
            launchRefreshCalls += 1
            state.value = nextStateAfterRefresh.copy(hasCompletedInitialCheck = true)
            onReady()
        }

        override fun showPrivacyOptionsForm(activity: Activity) {
            privacyFormCalls += 1
        }

        override fun setDebugGeography(mode: DebugConsentGeography, activity: Activity?) {
            state.value = state.value.copy(debugGeography = mode)
        }
    }

    @Test
    fun `remote config failure falls back cleanly to safe defaults without crashing`() = runTest {
        val throwingGateway = object : RemoteAdsConfigGateway {
            override suspend fun fetchAndActivate(): AdsConfig {
                throw IllegalStateException("Remote config unavailable")
            }
        }
        val vm = ParentAppViewModel(
            application = app,
            dataSource = FakeParentDataSource(),
            authGateway = SignedInAuth(),
            connectivityMonitor = StubConnectivity(),
            preferences = null,
            adsController = AdsController(timeProvider = { 1_000L }),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
            remoteAdsConfigGateway = throwingGateway,
            adConsentGateway = null,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()

        assertTrue(vm.uiState.value.adsEnabled)
        assertTrue(vm.uiState.value.bannerAdsEnabled)
        assertEquals(60_000L, vm.adsController.bannerRefreshIntervalMs())
        assertEquals(300_000L, vm.adsController.interstitialMinGapMs())

        // FirebaseRemoteAdsConfigGateway without initialized FirebaseApp returns safe defaults too
        val realGateway = FirebaseRemoteAdsConfigGateway(app)
        assertEquals(AdsConfig(), realGateway.fetchAndActivate())
    }

    @Test
    fun `remote config ads_enabled false disables banner and interstitial in ViewModel`() = runTest {
        val disabledGateway = object : RemoteAdsConfigGateway {
            override suspend fun fetchAndActivate(): AdsConfig = AdsConfig(adsEnabled = false)
        }
        val vm = ParentAppViewModel(
            application = app,
            dataSource = FakeParentDataSource(),
            authGateway = SignedInAuth(),
            connectivityMonitor = StubConnectivity(),
            preferences = null,
            adsController = AdsController(timeProvider = { 1_000L }),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = false,
            remoteAdsConfigGateway = disabledGateway,
            adConsentGateway = null,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()

        assertFalse(vm.uiState.value.adsEnabled)
        assertFalse(vm.uiState.value.bannerAdsEnabled)
        assertFalse(vm.adsController.shouldRefreshBanner(isBannerVisible = true, isOnline = true))
        assertFalse(vm.adsController.canShowInterstitial(isSignInFlow = false, isOfflineDialogVisible = false, isTaskInProgress = false))
    }

    @Test
    fun `ump consent blocks ads before resolution then distinguishes India vs EEA privacy options`() = runTest {
        val fakeConsent = FakeAdConsentGateway(
            initial = AdConsentState(canRequestAds = false, isPrivacyOptionsRequired = false),
        )
        val vm = ParentAppViewModel(
            application = app,
            dataSource = FakeParentDataSource(),
            authGateway = SignedInAuth(),
            connectivityMonitor = StubConnectivity(),
            preferences = null,
            adsController = AdsController(timeProvider = { 1_000L }, initialConsentGranted = false),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
            remoteAdsConfigGateway = null,
            adConsentGateway = fakeConsent,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()
        // Before UMP completes, no ads allowed
        assertFalse(vm.uiState.value.canRequestAds)
        assertFalse(vm.uiState.value.adsEnabled)
        assertFalse(vm.uiState.value.bannerAdsEnabled)

        val dummyActivity = Robolectric.buildActivity(Activity::class.java).create().get()

        // Simulate non-EEA (e.g. India): canRequestAds = true, privacy options NOT required
        fakeConsent.nextStateAfterRefresh = AdConsentState(
            canRequestAds = true,
            isPrivacyOptionsRequired = false,
        )
        vm.requestAdConsentOnLaunch(dummyActivity)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canRequestAds)
        assertTrue(vm.uiState.value.adsEnabled)
        assertFalse(vm.uiState.value.isPrivacyOptionsRequired)

        // Simulate EEA region: canRequestAds = true, privacy options REQUIRED
        fakeConsent.nextStateAfterRefresh = AdConsentState(
            canRequestAds = true,
            isPrivacyOptionsRequired = true,
        )
        vm.requestAdConsentOnLaunch(dummyActivity)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isPrivacyOptionsRequired)

        vm.showAdPrivacyOptions(dummyActivity)
        assertEquals(1, fakeConsent.privacyFormCalls)
    }

    @Test
    fun `profile displays ad privacy options only when required and hides debug consent in release`() {
        var privacyClicks = 0
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                ProfileSettingsScreen(
                    user = AuthUser("u_1", "Parent", "parent@example.com", isDemoMode = false),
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
                    isPrivacyOptionsRequired = true,
                    onOpenAdPrivacyOptions = { privacyClicks += 1 },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("ad_privacy_options_button"))
        composeRule.onNodeWithTag("ad_privacy_options_button").assertIsDisplayed().performClick()
        assertEquals(1, privacyClicks)
        composeRule.onNodeWithTag("dev_consent_eea_chip").assertDoesNotExist()
    }

    @Test
    fun `profile hides ad privacy options when region does not require it`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                ProfileSettingsScreen(
                    user = AuthUser("u_1", "Parent", "parent@example.com", isDemoMode = false),
                    children = emptyList(),
                    language = AppLanguage.ENGLISH,
                    themeMode = ThemeMode.SYSTEM,
                    isHindi = false,
                    onBack = {},
                    onLanguageChange = {},
                    onThemeChange = {},
                    onSignOut = {},
                    onOpenDeleteRequest = {},
                    onOpenPrivacyPolicy = {},
                    onOpenTerms = {},
                    isDebugBuild = false,
                    isPrivacyOptionsRequired = false,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ad_privacy_options_button").assertDoesNotExist()
    }

    @Test
    fun `banner slot does not render or allocate AdView when consent or ads disabled`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                LiquidGlassAdBannerSlot(
                    adUnitId = "ca-app-pub-3940256099942544/6300978111",
                    refreshTick = 0,
                    adsEnabled = false,
                    isOnline = true,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ad_banner_container").assertDoesNotExist()
    }

    @Test
    fun `release build config has R8 shrink, no hardcoded keystore or password, and firestore flag false`() {
        val root = locateProjectRoot()
        val appGradle = File(root, "app/build.gradle.kts").readText()
        val proguard = File(root, "app/proguard-rules.pro").readText()

        assertTrue(appGradle.contains("isMinifyEnabled = true"))
        assertTrue(appGradle.contains("isShrinkResources = true"))
        assertTrue(appGradle.contains("buildConfigField(\"boolean\", \"USE_FIRESTORE_DATA_SOURCE\", \"false\")"))
        assertFalse("Must not hardcode my-upload-key.jks", appGradle.contains("my-upload-key.jks"))
        assertTrue(appGradle.contains("KEYSTORE_PATH"))
        assertTrue(appGradle.contains("STORE_PASSWORD"))
        assertTrue(appGradle.contains("KEY_PASSWORD"))
        assertTrue(proguard.contains("CredentialProviderPlayServicesImpl"))

        // Forbidden repo files must remain absent
        assertFalse(File(root, "firestore.rules").exists())
        assertFalse(File(root, "firebase.json").exists())
    }

    @Test
    fun `ads code enforces G rating, child-directed false, and zero hardcoded test devices`() {
        val root = locateProjectRoot()
        val adsDir = File(root, "app/src/main/java/com/example/parent/ads")
        val adsFiles = adsDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        val combined = adsFiles.joinToString("\n") { it.readText() }

        assertTrue(combined.contains("MAX_AD_CONTENT_RATING_G"))
        assertTrue(combined.contains("TAG_FOR_CHILD_DIRECTED_TREATMENT_FALSE"))
        assertFalse(combined.contains("TAG_FOR_CHILD_DIRECTED_TREATMENT_TRUE"))
        assertFalse(combined.contains("setTagForUnderAgeOfConsent(true)"))
        assertFalse(combined.contains("addTestDeviceHashedId"))
    }

    @Test
    fun `release and keystore workflows use GitHub secrets cleanly and build-apk remains untouched`() {
        val root = locateProjectRoot()
        val releaseWorkflow = File(root, ".github/workflows/release-aab.yml").readText()
        val keystoreWorkflow = File(root, ".github/workflows/create-upload-keystore.yml").readText()
        val debugWorkflow = File(root, ".github/workflows/build-apk.yml").readText()

        assertTrue(releaseWorkflow.contains("UPLOAD_KEYSTORE_BASE64"))
        assertTrue(releaseWorkflow.contains("ADMOB_APP_ID_PARENT"))
        assertTrue(releaseWorkflow.contains("ADMOB_BANNER_PARENT"))
        assertTrue(releaseWorkflow.contains("ADMOB_INTERSTITIAL_PARENT"))
        assertTrue(releaseWorkflow.contains("ADMOB_APPOPEN_PARENT"))
        assertTrue(releaseWorkflow.contains("com.vivek.schoolparent"))
        assertTrue(releaseWorkflow.contains(":app:bundleRelease"))
        assertTrue(releaseWorkflow.contains("mapping.txt"))
        assertTrue(keystoreWorkflow.contains("secrets.STORE_PASSWORD"))
        assertTrue(keystoreWorkflow.contains("::add-mask::"))
        assertTrue(debugWorkflow.contains("Set up JDK 21"))
        assertTrue(debugWorkflow.contains("Publish APK to GitHub Release"))
    }

    private fun locateProjectRoot(): File {
        val cwd = File(".").absoluteFile.normalize()
        return if (File(cwd, "settings.gradle.kts").exists()) {
            cwd
        } else {
            cwd.parentFile ?: cwd
        }
    }
}
