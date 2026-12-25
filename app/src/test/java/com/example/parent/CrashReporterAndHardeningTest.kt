package com.example.parent

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
import com.example.parent.diagnostics.CrashCustomKey
import com.example.parent.diagnostics.CrashLogScrubber
import com.example.parent.diagnostics.CrashReporter
import com.example.parent.diagnostics.FirebaseCrashReporter
import com.example.parent.model.AppLanguage
import com.example.parent.model.AppLockGraceDelay
import com.example.parent.model.ThemeMode
import com.example.parent.network.ConnectivityMonitor
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.theme.SchoolParentTheme
import java.io.File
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
class CrashReporterAndHardeningTest {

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

    private class FakeCrashReporter(
        initialEnabled: Boolean = true,
    ) : CrashReporter {
        var currentCollectionEnabled = initialEnabled
        val setEnabledCalls = mutableListOf<Boolean>()
        val customKeys = mutableMapOf<CrashCustomKey, String>()
        val nonFatalLogs = mutableListOf<String>()
        var debugTestCrashCalled = false

        override fun setCollectionEnabled(enabled: Boolean) {
            currentCollectionEnabled = enabled
            setEnabledCalls += enabled
        }

        override fun isCollectionEnabled(): Boolean = currentCollectionEnabled

        override fun setCustomKey(key: CrashCustomKey, value: String) {
            customKeys[key] = CrashLogScrubber.sanitizeKeyValue(key, value)
        }

        override fun logBreadcrumb(message: String) {
            if (currentCollectionEnabled) {
                nonFatalLogs += CrashLogScrubber.scrub(message)
            }
        }

        override fun recordNonFatal(throwable: Throwable, area: String) {
            if (currentCollectionEnabled) {
                nonFatalLogs += CrashLogScrubber.sanitizeException(throwable, area).message.orEmpty()
            }
        }

        override fun triggerDebugTestCrash(isDebugBuild: Boolean) {
            if (isDebugBuild) {
                debugTestCrashCalled = true
            }
        }
    }

    private class FakePreferences(
        initialCrashEnabled: Boolean = true,
    ) : ParentPreferences {
        private val lang = MutableStateFlow(AppLanguage.HINDI)
        private val theme = MutableStateFlow(ThemeMode.SYSTEM)
        private val childId = MutableStateFlow<String?>(null)
        private val crashEnabled = MutableStateFlow(initialCrashEnabled)

        override val languageFlow: Flow<AppLanguage> = lang
        override val themeModeFlow: Flow<ThemeMode> = theme
        override val selectedChildIdFlow: Flow<String?> = childId
        override val crashReportsEnabledFlow: Flow<Boolean> = crashEnabled

        override suspend fun setLanguage(language: AppLanguage) {
            lang.value = language
        }

        override suspend fun setThemeMode(mode: ThemeMode) {
            theme.value = mode
        }

        override suspend fun setSelectedChildId(childId: String) {
            this.childId.value = childId
        }

        override suspend fun setCrashReportsEnabled(enabled: Boolean) {
            crashEnabled.value = enabled
        }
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

    @Test
    fun `CrashLogScrubber strips emails phones and numeric IDs and enforces key whitelist`() {
        val raw = "Auth failed for parent.demo@example.com phone +91 98765 43210 id 1234567890"
        val scrubbed = CrashLogScrubber.scrub(raw)

        assertFalse(scrubbed.contains("parent.demo@example.com"))
        assertFalse(scrubbed.contains("98765"))
        assertFalse(scrubbed.contains("1234567890"))
        assertTrue(scrubbed.contains("[EMAIL]"))
        assertTrue(scrubbed.contains("[NUMBER]"))

        val ex = CrashLogScrubber.sanitizeException(
            IllegalStateException("Doc error for test@example.org phone 9988776655"),
            area = "attendance_load",
        )
        assertFalse(ex.message.orEmpty().contains("test@example.org"))
        assertFalse(ex.message.orEmpty().contains("9988776655"))
        assertTrue(ex.message.orEmpty().startsWith("[attendance_load]"))

        // Allowed keys check
        val keyNames = CrashCustomKey.entries.map { it.keyName }.toSet()
        assertEquals(
            setOf("appVersion", "screen", "dataSourceType", "language", "theme", "lockEnabled"),
            keyNames,
        )
        assertEquals("FAKE", CrashLogScrubber.sanitizeKeyValue(CrashCustomKey.DATA_SOURCE_TYPE, "DEMO"))
        assertEquals("FIRESTORE", CrashLogScrubber.sanitizeKeyValue(CrashCustomKey.DATA_SOURCE_TYPE, "firestore"))
    }

    @Test
    fun `FirebaseCrashReporter defaults OFF in debug builds and ViewModel toggle disables immediately`() = runTest {
        val debugReporter = FirebaseCrashReporter(isDebugBuild = true, crashlyticsProvider = { null })
        assertFalse(debugReporter.isCollectionEnabled())
        debugReporter.setCollectionEnabled(true)
        assertFalse("Debug build must keep Crashlytics SDK disabled", debugReporter.isCollectionEnabled())

        val fakeCrash = FakeCrashReporter(initialEnabled = true)
        val prefs = FakePreferences(initialCrashEnabled = true)
        val vm = ParentAppViewModel(
            application = app,
            dataSource = FakeParentDataSource(),
            authGateway = SignedInAuth(),
            connectivityMonitor = StubConnectivity(),
            preferences = prefs,
            adsController = AdsController(),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = false,
            crashReporter = fakeCrash,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()
        assertTrue(vm.uiState.value.crashReportsEnabled)
        assertEquals("FAKE", fakeCrash.customKeys[CrashCustomKey.DATA_SOURCE_TYPE])

        vm.setCrashReportsEnabled(false)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.crashReportsEnabled)
        assertFalse(fakeCrash.currentCollectionEnabled)
        assertTrue(fakeCrash.setEnabledCalls.contains(false))
    }

    @Test
    fun `Profile privacy section renders cleanly at 320dp 1_3x scale and hides debug crash button in release`() {
        var lockToggles = 0
        var crashToggles = 0
        var debugCrashClicks = 0

        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 1.3f),
            ) {
                SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                    Box(
                        modifier = Modifier
                            .width(320.dp)
                            .fillMaxHeight(),
                    ) {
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
                            appLockEnabled = true,
                            appLockGraceDelay = AppLockGraceDelay.MINUTES_2,
                            onAppLockToggle = { lockToggles += 1 },
                            crashReportsEnabled = true,
                            onCrashReportsToggle = { crashToggles += 1 },
                            onDebugTestCrash = { debugCrashClicks += 1 },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("privacy_security_card"))
        composeRule.onNodeWithTag("app_lock_switch")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription))
            .performClick()
        composeRule.onNodeWithTag("app_lock_grace_30s").assertIsDisplayed()
        composeRule.onNodeWithTag("crash_reports_switch")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription))
            .performClick()
        composeRule.onNodeWithTag("debug_test_crash_button").assertDoesNotExist()

        assertEquals(1, lockToggles)
        assertEquals(1, crashToggles)
        assertEquals(0, debugCrashClicks)
    }

    @Test
    fun `architecture invariant read-only zero writes Crashlytics isolated and manifest secure`() {
        val root = locateProjectRoot()
        val mainJavaDir = File(root, "app/src/main/java/com/example/parent")
        val ktFiles = mainJavaDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

        // FirebaseCrashlytics referenced ONLY inside diagnostics/CrashReporter.kt
        val crashlyticsRefs = ktFiles.filter { file ->
            file.readText().contains("FirebaseCrashlytics")
        }.map { it.name }
        assertEquals(listOf("CrashReporter.kt"), crashlyticsRefs)

        // Parent app stays strictly read-only except scoped link redemption WriteBatch & guardianUids self-unlink in ParentLinkCodeRepository.kt
        val forbiddenEverywhere = listOf(".set(", ".delete(", "runTransaction", "SetOptions")
        val firestoreFiles = ktFiles.filter { it.readText().contains("FirebaseFirestore") }
        firestoreFiles.forEach { file ->
            val content = file.readText()
            forbiddenEverywhere.forEach { writeToken ->
                assertFalse("${file.name} must not perform Firestore write $writeToken", content.contains(writeToken))
            }
            if (file.name != "ParentLinkCodeRepository.kt") {
                assertFalse("${file.name} must not call .update(", content.contains(".update("))
                assertFalse("${file.name} must not use WriteBatch", content.contains("WriteBatch"))
                assertFalse("${file.name} must not call .batch(", content.contains(".batch("))
            } else {
                assertTrue(content.contains("FieldValue.arrayUnion(uid)"))
                assertTrue(content.contains("FieldValue.arrayRemove(uid)"))
                assertTrue(content.contains("FIELD_USES_LEFT"))
                assertFalse(content.contains("collectionGroup(\"parentLinkCodes\")"))
            }
        }

        // MainActivity configures FLAG_SECURE strictly while locked
        val mainActivity = File(mainJavaDir, "MainActivity.kt").readText()
        assertTrue(mainActivity.contains("FLAG_SECURE"))
        assertTrue(mainActivity.contains("clearFlags(WindowManager.LayoutParams.FLAG_SECURE)"))

        // Build & Manifest configure Crashlytics OFF in debug, ON in release
        val appGradle = File(root, "app/build.gradle.kts").readText()
        assertTrue(appGradle.contains("CRASHLYTICS_ENABLED_BY_DEFAULT\", \"false\""))
        assertTrue(appGradle.contains("CRASHLYTICS_ENABLED_BY_DEFAULT\", \"true\""))
        val manifest = File(root, "app/src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("firebase_crashlytics_collection_enabled"))

        // Docs updated cleanly
        val dataSafety = File(root, "docs/PLAY_DATA_SAFETY.md").readText()
        val privacy = File(root, "docs/PRIVACY_AND_TERMS_DRAFT.md").readText()
        assertTrue(dataSafety.contains("Crashlytics"))
        assertTrue(privacy.contains("Crashlytics"))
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
