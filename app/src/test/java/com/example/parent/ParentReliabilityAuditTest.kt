package com.example.parent

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.parent.ads.AdDiagnosticsRegistry
import com.example.parent.ads.AdDiagnosticsSnapshot
import com.example.parent.ads.AdsController
import com.example.parent.auth.AuthGateway
import com.example.parent.auth.AuthUser
import com.example.parent.auth.SignInResult
import com.example.parent.bus.BusDiagnosticsSnapshot
import com.example.parent.bus.BusDiagnosticsStore
import com.example.parent.data.AccountDeletionCoordinator
import com.example.parent.data.AccountDeletionPhase
import com.example.parent.data.DataErrorKind
import com.example.parent.data.DemoJoinedChildrenRegistry
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.NoticeUnreadStore
import com.example.parent.data.ParentChildrenLoadState
import com.example.parent.data.ParentDataSource
import com.example.parent.data.ParentPreferences
import com.example.parent.data.SchoolLookupDiagnosticsStore
import com.example.parent.data.UnlinkWriteResult
import com.example.parent.diagnostics.LastSyncTracker
import com.example.parent.diagnostics.LocalStateWiper
import com.example.parent.diagnostics.MaskedErrorLog
import com.example.parent.diagnostics.MaskedErrorLogRegistry
import com.example.parent.model.AppLanguage
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildSummary
import com.example.parent.model.DebugDataSourceOverride
import com.example.parent.model.DiaryEntry
import com.example.parent.model.ExamResult
import com.example.parent.model.FeesSummary
import com.example.parent.model.NoticeItem
import com.example.parent.model.ThemeMode
import com.example.parent.network.ConnectivityMonitor
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.state.ScreenDataState
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ParentReliabilityAuditTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var app: Application

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        app = ApplicationProvider.getApplicationContext()
        MaskedErrorLogRegistry.resetForTesting(
            MaskedErrorLog(
                prefs = app.getSharedPreferences(MaskedErrorLog.PREFS_NAME, Context.MODE_PRIVATE),
                loadSynchronously = false,
            ),
        )
        LocalStateWiper.clearAllSessionStores(app)
    }

    @After
    fun tearDown() {
        LocalStateWiper.clearAllSessionStores(app)
        MaskedErrorLogRegistry.resetForTesting()
        Dispatchers.resetMain()
    }

    private class FakeControlledDataSource(
        private val seed: FakeParentDataSource = FakeParentDataSource(),
    ) : ParentDataSource {
        override val isFirestoreBacked: Boolean = true
        val flow = MutableStateFlow<ParentChildrenLoadState>(ParentChildrenLoadState.Loading)
        var clearSessionCalls = 0
        var lastSelectedPath: String? = null

        override fun observeChildren(guardianUid: String): Flow<ParentChildrenLoadState> = flow.asStateFlow()
        override fun setDataScreenActive(active: Boolean) {}
        override fun retry(guardianUid: String) {}
        override fun setSelectedChildPath(documentPath: String?) { lastSelectedPath = documentPath }
        override fun clearSession() { clearSessionCalls += 1 }
        override suspend fun children(): List<ChildSummary> = seed.children()
        override suspend fun attendance(childId: String, month: String): AttendanceSummary = seed.attendance(childId, month)
        override suspend fun fees(childId: String): FeesSummary = seed.fees(childId)
        override suspend fun results(childId: String): List<ExamResult> = seed.results(childId)
        override suspend fun notices(childId: String): List<NoticeItem> = seed.notices(childId)
        override suspend fun diary(childId: String): List<DiaryEntry> = seed.diary(childId)
    }

    private class TrackingPreferences(initialLockEnabled: Boolean = false) : ParentPreferences {
        private val lang = MutableStateFlow(AppLanguage.HINDI)
        private val theme = MutableStateFlow(ThemeMode.SYSTEM)
        private val childId = MutableStateFlow<String?>(null)
        private val lock = MutableStateFlow(initialLockEnabled)
        private val wrong = MutableStateFlow(2)
        private val cooldown = MutableStateFlow(99_000L)
        private val overrideFlow = MutableStateFlow(DebugDataSourceOverride.AUTO)

        override val languageFlow: Flow<AppLanguage> = lang
        override val themeModeFlow: Flow<ThemeMode> = theme
        override val selectedChildIdFlow: Flow<String?> = childId
        override val appLockEnabledFlow: Flow<Boolean> = lock
        override val linkWrongAttemptsFlow: Flow<Int> = wrong
        override val linkCooldownUntilMsFlow: Flow<Long> = cooldown
        override val debugDataSourceOverrideFlow: Flow<DebugDataSourceOverride> = overrideFlow

        var clearChildCalls = 0
        var clearAllCalls = 0

        override suspend fun setLanguage(language: AppLanguage) { lang.value = language }
        override suspend fun setThemeMode(mode: ThemeMode) { theme.value = mode }
        override suspend fun setSelectedChildId(childId: String) { this.childId.value = childId }
        override suspend fun clearSelectedChildId() { clearChildCalls += 1; childId.value = null }
        override suspend fun setLinkWrongAttempts(attempts: Int) { wrong.value = attempts }
        override suspend fun setLinkCooldownUntilMs(untilMs: Long) { cooldown.value = untilMs }
        override suspend fun setDebugDataSourceOverride(override: DebugDataSourceOverride) { overrideFlow.value = override }
        override suspend fun clearAllPreferences() {
            clearAllCalls += 1
            childId.value = null
            lock.value = false
            wrong.value = 0
            cooldown.value = 0L
        }
    }

    private class StaticAuth(var user: AuthUser?) : AuthGateway {
        override fun isFirebaseConfigured(): Boolean = true
        override fun resolveWebClientId(): String = "web-client"
        override fun currentSignedInUser(): AuthUser? = user
        override suspend fun signInWithGoogle(activityContext: Context): SignInResult =
            SignInResult.Success(user ?: AuthUser("u1", "P", "p@example.com", false))
        override suspend fun signOut() { user = null }
    }

    private class OnlineMonitor : ConnectivityMonitor {
        private val _online = MutableStateFlow(true)
        override val isOnline: StateFlow<Boolean> = _online.asStateFlow()
        override fun refreshStatus(): Boolean = true
        override fun start() {}
        override fun stop() {}
    }

    @Test
    fun `unlinked child or revoked token enters calm unlinked state instead of looping loading`() = runTest(testDispatcher) {
        val dataSource = FakeControlledDataSource()
        val sampleChild = dataSource.children().first()
        val prefs = TrackingPreferences(initialLockEnabled = false)
        val auth = StaticAuth(AuthUser("uid_1", "Parent", "p@example.com", isDemoMode = false))
        var clock = 1_766_000_000_000L

        val vm = ParentAppViewModel(
            application = app,
            dataSource = dataSource,
            authGateway = auth,
            connectivityMonitor = OnlineMonitor(),
            preferences = prefs,
            adsController = AdsController(),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
            nowProvider = { clock },
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()
        dataSource.flow.value = ParentChildrenLoadState.Success(listOf(sampleChild), isFromCache = false)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.children.size)
        assertFalse(vm.uiState.value.hasUnlinkedChildNotice)
        assertEquals(clock, LastSyncTracker.current())

        // 1. Revoked access (PERMISSION_DENIED) after being linked.
        dataSource.flow.value = ParentChildrenLoadState.Error(DataErrorKind.PERMISSION_DENIED)
        advanceUntilIdle()
        assertEquals(ScreenDataState.Error, vm.uiState.value.childrenState)
        assertEquals(DataErrorKind.PERMISSION_DENIED, vm.uiState.value.dataErrorKind)
        assertTrue(vm.uiState.value.hasUnlinkedChildNotice)
        assertFalse(vm.uiState.value.isFirstLoadPending)
        assertTrue(vm.uiState.value.children.isEmpty())
        assertTrue(MaskedErrorLogRegistry.snapshot().any { it.errorCode == "E-DATA-01" && it.areaTag == "data" })

        // 2. Re-linked cleanly resets notice.
        clock += 60_000L
        dataSource.flow.value = ParentChildrenLoadState.Success(listOf(sampleChild), isFromCache = false)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.hasUnlinkedChildNotice)
        assertEquals(clock, LastSyncTracker.current())

        // 3. Last child summary removed server-side.
        dataSource.flow.value = ParentChildrenLoadState.Success(emptyList(), isFromCache = false, removedChildCount = 1)
        advanceUntilIdle()
        assertEquals(ScreenDataState.Empty, vm.uiState.value.childrenState)
        assertTrue(vm.uiState.value.hasUnlinkedChildNotice)
        assertFalse(vm.uiState.value.isFirstLoadPending)
    }

    @Test
    fun `signOut and account deletion wipe diagnostics, unread store, caches, and all preferences`() = runTest(testDispatcher) {
        val dataSource = FakeControlledDataSource()
        val prefs = TrackingPreferences(initialLockEnabled = true)
        val auth = StaticAuth(AuthUser("uid_1", "Parent", "p@example.com", isDemoMode = false))
        val unreadStore = NoticeUnreadStore(app)

        // Seed every local store before sign-out.
        MaskedErrorLogRegistry.record("E-TEST-01", "data", "sample hint")
        LastSyncTracker.record(1_766_000_000_000L)
        BusDiagnosticsStore.replace(BusDiagnosticsSnapshot(childKeyTail = "9999", busKeyTail = "8888"))
        SchoolLookupDiagnosticsStore.recordLookup("SCH1", "org_secret_99", "School", "FOUND")
        AdDiagnosticsRegistry.replace(AdDiagnosticsSnapshot(adsDisabledReason = "test-reason"))
        DemoJoinedChildrenRegistry.addDemoChildFromJoinCode()
        unreadStore.markRead("uid_1", "child_1", "notice_1")

        val vm = ParentAppViewModel(
            application = app,
            dataSource = dataSource,
            authGateway = auth,
            connectivityMonitor = OnlineMonitor(),
            preferences = prefs,
            adsController = AdsController(),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()
        vm.signOut()
        advanceUntilIdle()

        assertTrue(prefs.clearChildCalls >= 1)
        assertTrue(prefs.clearAllCalls >= 1)
        assertTrue(dataSource.clearSessionCalls >= 1)
        assertTrue(MaskedErrorLogRegistry.snapshot().isEmpty())
        assertEquals(0L, LastSyncTracker.current())
        assertEquals("----", BusDiagnosticsStore.snapshot.value.childKeyTail)
        assertEquals("NOT_RUN", SchoolLookupDiagnosticsStore.current().lookupResultLabel)
        assertEquals(AdDiagnosticsSnapshot(), AdDiagnosticsRegistry.snapshot.value)
        assertTrue(DemoJoinedChildrenRegistry.extraChildren.value.isEmpty())
        assertTrue(NoticeUnreadStore(app).readIds("uid_1", "child_1").isEmpty())

        // Also verify AccountDeletionCoordinator invokes clearDiagnostics callback.
        MaskedErrorLogRegistry.record("E-DEL-01", "data", "before delete")
        var diagCleared = false
        val coordinator = AccountDeletionCoordinator(
            authGateway = StaticAuth(AuthUser("demo", "Demo", "d@example.com", isDemoMode = true)),
            preferences = prefs,
            clearUnreadStore = {},
            clearSelectedChildPath = {},
            unlinkChild = { _, _ -> UnlinkWriteResult.Success },
            clearDiagnostics = {
                diagCleared = true
                LocalStateWiper.clearDiagnosticsAndCaches()
            },
        )
        val result = coordinator.deleteAccount("demo", isDemoSession = true, isOnline = true, children = emptyList(), activityContext = null)
        assertEquals(AccountDeletionPhase.SUCCESS, result.phase)
        assertTrue(diagCleared)
        assertTrue(MaskedErrorLogRegistry.snapshot().isEmpty())
    }

    @Test
    fun `source scan verifies new P21 files have zero banned APIs, no network calls, manifest untouched, and doc parity`() {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val appDir = if (File(cwd, "src/main").exists()) cwd else File(cwd, "app")
        val repoRoot = appDir.parentFile ?: cwd

        val newFiles = listOf(
            "src/main/java/com/example/parent/diagnostics/MaskedErrorLog.kt",
            "src/main/java/com/example/parent/diagnostics/SupportReportBuilder.kt",
            "src/main/java/com/example/parent/diagnostics/LocalStateWiper.kt",
            "src/main/java/com/example/parent/ui/screens/ReportProblemSheet.kt",
        )
        val bannedPatterns = listOf(
            Regex("""\bLog\.[vdiwe]\(|\bLog\.wtf\("""),
            Regex("""printStackTrace"""),
            Regex("""AlertDialog\("""),
            Regex("""CircularProgressIndicator"""),
            Regex("""Brush\."""),
            Regex("""!!"""),
            Regex("""HttpURLConnection|OkHttp|Retrofit|\.openConnection\("""),
            Regex("""http://"""),
        )
        val uiOnlyBanned = listOf(
            Regex("""Color\(0x"""),
            Regex("""RoundedCornerShape\(\s*\d"""),
            Regex("""OutlinedTextField\("""),
            Regex("""fontSize\s*=\s*\d"""),
        )

        for (rel in newFiles) {
            val file = File(appDir, rel)
            assertTrue("Missing new file: $rel", file.exists())
            val text = file.readText()
            for (pattern in bannedPatterns) {
                assertFalse("Banned pattern $pattern matched in $rel", pattern.containsMatchIn(text))
            }
            if (rel.contains("/ui/")) {
                for (pattern in uiOnlyBanned) {
                    assertFalse("UI banned pattern $pattern matched in $rel", pattern.containsMatchIn(text))
                }
            }
        }

        // Pure-Kotlin check for SupportReportBuilder.kt.
        val builderText = File(appDir, "src/main/java/com/example/parent/diagnostics/SupportReportBuilder.kt").readText()
        assertFalse("SupportReportBuilder must not import android.*", builderText.contains("import android."))

        // Three base permissions and opt-in microphone capture.
        val manifestText = File(appDir, "src/main/AndroidManifest.xml").readText()
        val perms = Regex("""<uses-permission\s+android:name="([^"]+)"""").findAll(manifestText).map { it.groupValues[1] }.toSet()
        assertEquals(
            setOf(
                "android.permission.INTERNET",
                "android.permission.RECORD_AUDIO",
                "android.permission.ACCESS_NETWORK_STATE",
                "com.google.android.gms.permission.AD_ID",
            ),
            perms,
        )

        // String key parity between values/strings.xml and values-en/strings.xml.
        val keyRegex = Regex("""<string\s+name="([^"]+)"""")
        val hiKeys = keyRegex.findAll(File(appDir, "src/main/res/values/strings.xml").readText()).map { it.groupValues[1] }.toSet()
        val enKeys = keyRegex.findAll(File(appDir, "src/main/res/values-en/strings.xml").readText()).map { it.groupValues[1] }.toSet()
        assertEquals("String key mismatch hi-en", hiKeys, enKeys)

        // Docs required disclosures & lawyer/CA markers.
        val dataSafety = File(repoRoot, "docs/PLAY_DATA_SAFETY.md").readText()
        val privacy = File(repoRoot, "docs/PRIVACY_AND_TERMS_DRAFT.md").readText()
        val audit = File(repoRoot, "docs/PARENT_RELIABILITY_AUDIT.md").readText()
        assertTrue(dataSafety.contains("Crashlytics"))
        assertTrue(dataSafety.contains("Crash logs"))
        assertTrue(dataSafety.contains("Diagnostics"))
        assertTrue(dataSafety.contains("Device or other IDs"))
        assertTrue(dataSafety.contains("वकील/CA से पुष्टि"))
        assertTrue(privacy.contains("Crashlytics"))
        assertTrue(privacy.contains("वकील/CA से पुष्टि"))
        assertTrue(audit.contains("C1.") && audit.contains("C6."))
    }
}
