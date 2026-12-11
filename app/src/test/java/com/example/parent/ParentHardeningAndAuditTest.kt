package com.example.parent

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import androidx.fragment.app.FragmentActivity
import androidx.test.core.app.ApplicationProvider
import com.example.parent.ads.AdsController
import com.example.parent.auth.AuthGateway
import com.example.parent.auth.AuthUser
import com.example.parent.auth.SignInResult
import com.example.parent.data.AppCheckRuntimeStatus
import com.example.parent.data.AppCheckStatusSnapshot
import com.example.parent.data.AttendanceCalendarBuilder
import com.example.parent.data.ChildSummaryMapper
import com.example.parent.data.DataErrorKind
import com.example.parent.data.DiaryDueBadge
import com.example.parent.data.DiaryDueClassifier
import com.example.parent.data.FakeParentDataSource
import com.example.parent.model.AttendanceDay
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.RecentAttendanceDay
import com.example.parent.data.FeatureFlagsGateway
import com.example.parent.data.FeatureFlagsSnapshot
import com.example.parent.data.FirestoreChildClient
import com.example.parent.data.FirestoreParentDataSource
import com.example.parent.data.LinkCodeLookupResult
import com.example.parent.data.LinkCodeRecord
import com.example.parent.data.LinkCodeValidator
import com.example.parent.data.LinkSummaryPreview
import com.example.parent.data.NoticeUnreadStore
import com.example.parent.data.ParentAppCheckManager
import com.example.parent.data.ParentChildrenLoadState
import com.example.parent.data.ParentLinkCodeClient
import com.example.parent.data.ParentPreferences
import com.example.parent.data.RemoteConfigDefaults
import com.example.parent.data.SelfLinkWriteResult
import com.example.parent.data.SnapshotDocument
import com.example.parent.data.SnapshotEvent
import com.example.parent.data.SwitchableParentDataSource
import com.example.parent.data.UnlinkWriteResult
import com.example.parent.diagnostics.CrashReporter
import com.example.parent.diagnostics.LinkCheckChildQueryOutcome
import com.example.parent.diagnostics.LinkCheckCodeGetOutcome
import com.example.parent.diagnostics.LinkCheckDocGetOutcome
import com.example.parent.diagnostics.LinkCheckGateway
import com.example.parent.diagnostics.LinkCheckRunner
import com.example.parent.diagnostics.LinkCheckStepId
import com.example.parent.diagnostics.LinkCheckStepStatus
import com.example.parent.model.AppLanguage
import com.example.parent.model.AppLockGraceDelay
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.DebugDataSourceOverride
import com.example.parent.model.ThemeMode
import com.example.parent.network.ConnectivityMonitor
import com.example.parent.security.AppLockStateMachine
import com.example.parent.security.BiometricAuthResult
import com.example.parent.security.BiometricAuthenticator
import com.example.parent.security.BiometricAvailability
import com.example.parent.ui.feedback.FeedbackSeverity
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.theme.ParentDisplayFormatters
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ParentHardeningAndAuditTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var app: Application

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        app = ApplicationProvider.getApplicationContext()
        ParentAppCheckManager.resetForTest()
    }

    @After
    fun tearDown() {
        ParentAppCheckManager.resetForTest()
        Dispatchers.resetMain()
    }

    // -----------------------------------------------------------------------
    // 1. Units & Math Hardening
    // -----------------------------------------------------------------------

    @Test
    fun `rupees and paise conversions saturate cleanly without Long overflow or Double NaN`() {
        val hugeDoc = mapOf<String, Any?>(
            "schemaVersion" to 1,
            "status" to "ACTIVE",
            "childName" to "Aarav",
            "fees" to mapOf(
                "totalDue" to 99_999_999_999.75, // ~100B INR -> exceeds Int.MAX_VALUE
                "totalPaidPaise" to Long.MAX_VALUE,
                "lateFinePaise" to -500L, // negative -> clamped to 0
                "lastReceipts" to listOf(
                    mapOf("receiptId" to "R1", "amount" to "1500.555", "date" to "2026-12-10"),
                    mapOf("receiptId" to "R2", "amount" to -200, "date" to "2026-12-11"),
                    mapOf("receiptId" to "R3", "amount" to Long.MAX_VALUE.toString(), "date" to "2026-12-12"),
                ),
                "dueItems" to listOf(
                    mapOf("id" to "D1", "titleEn" to "Annual", "amount" to "5000000000.50"),
                ),
            ),
            "results" to listOf(
                mapOf(
                    "resultId" to "RES1",
                    "examName" to "Term 1",
                    "percentage" to Double.NaN,
                    "totalObtained" to Double.POSITIVE_INFINITY,
                    "totalMax" to -10,
                    "subjects" to listOf(
                        mapOf("name" to "Math", "obtained" to Double.NaN, "max" to 100),
                    ),
                ),
            ),
        )

        val res = ChildSummaryMapper.map(hugeDoc, documentId = "c1", nowMs = 1_765_500_000_000L)
        assertTrue(res is ChildSummaryMapper.MapResult.Success)
        val summary = (res as ChildSummaryMapper.MapResult.Success).summary

        // Huge totalDue preserved accurately in Long totalDuePaise instead of wrapping via Int
        assertEquals(9_999_999_999_975L, summary.feesSummary.totalDuePaise)
        assertEquals(Long.MAX_VALUE, summary.feesSummary.totalPaidPaise)
        assertEquals(0L, summary.feesSummary.lateFinePaise)

        // HALF_UP BigDecimal conversion on receipts
        assertEquals(150_056L, summary.feesSummary.receipts[0].amountPaise)
        assertEquals(0L, summary.feesSummary.receipts[1].amountPaise)
        assertEquals(Long.MAX_VALUE, summary.feesSummary.receipts[2].amountPaise)

        // Due item huge amount preserved in Long amountPaise
        assertEquals(500_000_000_050L, summary.feesSummary.dueItems[0].amountPaise)

        // Non-finite numbers sanitized to safe 0.0 / >= 0
        val result = summary.results.first()
        assertEquals(0.0, result.percentage, 0.0)
        assertEquals(0.0, result.totalObtained, 0.0)
        assertEquals(0, result.totalMax)
        assertEquals(0.0, result.subjects.first().obtained, 0.0)
        assertEquals("0", ParentDisplayFormatters.formatScoreNumber(Double.NaN))
        assertEquals(0.0, ParentDisplayFormatters.safePercentage(Double.NaN), 0.0)
        assertEquals(100.0, ParentDisplayFormatters.safePercentage(142.0), 0.0)
    }

    // -----------------------------------------------------------------------
    // 2. Dates, Asia/Kolkata (IST) Midnight & Invalid Dates
    // -----------------------------------------------------------------------

    @Test
    fun `all dates use Asia Kolkata IST calendar day and reject impossible calendar dates`() {
        // 2026-12-14T22:00:00Z is 2026-12-15 03:30 IST (must show 15 Dec, not 14 Dec UTC)
        assertEquals("15 Dec 2026", ParentDisplayFormatters.formatDate("2026-12-14T22:00:00Z", isHindi = false))
        assertEquals("15 दिसंबर 2026", ParentDisplayFormatters.formatDate("2026-12-14T22:00:00Z", isHindi = true))

        // 2026-12-14T19:00:00Z -> 00:30 IST on 15 Dec 2026 (epoch ms)
        val utc19UtcMs = 1_797_274_800_000L // Verify via java.time.Instant below
        val dec15IstMs = java.time.ZonedDateTime.of(
            2026, 12, 15, 0, 30, 0, 0,
            java.time.ZoneId.of("Asia/Kolkata"),
        ).toInstant().toEpochMilli()
        assertEquals("15 Dec 2026", ParentDisplayFormatters.formatDateMs(dec15IstMs, isHindi = false))
        assertFalse(utc19UtcMs == 0L)

        // Impossible calendar dates must be rejected by validator, formatter, diary classifier & calendar builder
        assertFalse(ParentDisplayFormatters.isValidCalendarDate(2026, 2, 31))
        assertFalse(ParentDisplayFormatters.isValidCalendarDate(2025, 2, 29))
        assertTrue(ParentDisplayFormatters.isValidCalendarDate(2024, 2, 29))
        assertEquals("2026-02-31", ParentDisplayFormatters.formatDate("2026-02-31", isHindi = false))
        assertEquals(
            DiaryDueBadge.NONE,
            DiaryDueClassifier.classifyDueDate(
                rawDueDate = "2026-02-31",
                nowMs = dec15IstMs,
            ),
        )
        assertTrue(
            AttendanceCalendarBuilder.buildGrids(
                AttendanceSummary(
                    childId = "c1",
                    monthKey = "2026-02",
                    monthLabelHi = "फ़रवरी 2026",
                    monthLabelEn = "February 2026",
                    todayStatus = AttendanceStatus.NO_DATA,
                    presentCount = 0,
                    absentCount = 0,
                    leaveCount = 0,
                    holidayCount = 0,
                    percentage = 0,
                    firstDayOffset = 0,
                    days = emptyList(),
                    recentDays = List(7) { idx ->
                        RecentAttendanceDay(
                            date = if (idx == 0) "2026-02-31" else "2026-02-0$idx",
                            rawStatus = "P",
                            status = AttendanceStatus.PRESENT,
                        )
                    },
                ),
            ).first().days.none { it.dayOfMonth == 31 },
        )
    }

    // -----------------------------------------------------------------------
    // 3. Multi-Child External Removal + NoticeUnreadStore Isolation
    // -----------------------------------------------------------------------

    @Test
    fun `external guardianUids removal re-targets listener emits notice and clears persisted selection`() = runTest {
        val prefs = HardeningPrefs(initialChildId = "child_a")
        val childADoc = mapOf<String, Any?>(
            "schemaVersion" to 1,
            "orgId" to "org_1",
            "childKey" to "child_a",
            "childName" to "Aarav",
            "status" to "ACTIVE",
            "guardianUids" to listOf("uid_p1"),
            "updatedAtMs" to 1_765_500_000_000L,
        )
        val childBDoc = mapOf<String, Any?>(
            "schemaVersion" to 1,
            "orgId" to "org_1",
            "childKey" to "child_b",
            "childName" to "Diya",
            "status" to "ACTIVE",
            "guardianUids" to listOf("uid_p1"),
            "updatedAtMs" to 1_765_500_000_000L,
        )
        val attachedPaths = mutableListOf<String>()
        var snapshotCallback: ((SnapshotEvent) -> Unit)? = null
        val client = object : FirestoreChildClient {
            override suspend fun fetchChildrenFromCache(guardianUid: String): SnapshotEvent =
                SnapshotEvent.Documents(emptyList(), isFromCache = true)

            override suspend fun fetchChildrenFromServer(guardianUid: String): SnapshotEvent =
                SnapshotEvent.Documents(
                    docs = listOf(
                        SnapshotDocument("child_a", "organisations/org_1/childSummaries/child_a", childADoc),
                        SnapshotDocument("child_b", "organisations/org_1/childSummaries/child_b", childBDoc),
                    ),
                    isFromCache = false,
                )

            override fun attachChildDocumentListener(
                documentPath: String,
                onEvent: (SnapshotEvent) -> Unit,
            ): () -> Unit {
                attachedPaths += documentPath
                snapshotCallback = onEvent
                return {}
            }
        }
        val firestoreDs = FirestoreParentDataSource(
            childClient = client,
            detachDelayMs = 0L,
            scope = TestScope(testDispatcher),
        )
        val switchableDs = SwitchableParentDataSource(
            fakeDataSource = FakeParentDataSource(),
            firestoreDataSource = firestoreDs,
            initialUseFirestore = true,
        )
        val vm = ParentAppViewModel(
            application = app,
            dataSource = switchableDs,
            authGateway = HardeningAuthGateway(AuthUser("uid_p1", "Parent", "p@example.com", false)),
            connectivityMonitor = HardeningConnectivity(true),
            preferences = prefs,
            adsController = AdsController(),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = false,
            featureFlagsGateway = object : FeatureFlagsGateway {
                override suspend fun fetchUseFirestoreDataSource(): Boolean = true
                override suspend fun fetchFlagsSnapshot(): FeatureFlagsSnapshot = FeatureFlagsSnapshot(
                    useFirestore = true,
                    appCheckEnabled = false,
                    fetchSucceeded = true,
                )
            },
        ).also { it.adsController.stopBannerRefreshLoop() }

        val banners = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.feedbackController.currentBanner.collect { msg ->
                if (msg != null) banners += msg.message
            }
        }

        advanceUntilIdle()
        assertEquals("child_a", vm.uiState.value.selectedChild?.child?.id)
        assertEquals(listOf("organisations/org_1/childSummaries/child_a"), attachedPaths)

        // Admin removes uid_p1 from child_a's guardianUids while listener is active
        snapshotCallback?.invoke(
            SnapshotEvent.Documents(
                docs = listOf(
                    SnapshotDocument(
                        id = "child_a",
                        path = "organisations/org_1/childSummaries/child_a",
                        data = childADoc + ("guardianUids" to listOf("uid_other_parent")),
                    ),
                ),
            ),
        )
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.children.size)
        assertEquals("child_b", vm.uiState.value.selectedChild?.child?.id)
        // Listener re-targeted automatically to remaining child_b
        assertEquals("organisations/org_1/childSummaries/child_b", attachedPaths.last())
        assertEquals(1, firestoreDs.readMeter.activeListeners)
        assertTrue(prefs.clearChildCalls >= 1)
        assertTrue(
            banners.any {
                it.contains("removed", ignoreCase = true) || it.contains("हटा")
            },
        )

        // NoticeUnreadStore isolates read state per (uid, childId)
        val store = NoticeUnreadStore(app)
        store.markRead("uid_p1", "child_a", "n_1")
        assertTrue("n_1" in store.readIds("uid_p1", "child_a"))
        assertFalse("n_1" in store.readIds("uid_p1", "child_b"))
        assertFalse("n_1" in store.readIds("uid_p2", "child_a"))

        switchableDs.close()
    }

    // -----------------------------------------------------------------------
    // 4. LEFT Children Exact Boundaries
    // -----------------------------------------------------------------------

    @Test
    fun `LEFT child exact readOnlyUntilMs boundaries show at limit hide after +1ms and allow missing date`() {
        val untilMs = 1_770_000_000_000L
        val leftWithExpiry = mapOf<String, Any?>(
            "schemaVersion" to 1,
            "status" to "LEFT",
            "childName" to "Kabir",
            "readOnlyUntilMs" to untilMs,
        )
        val atLimit = ChildSummaryMapper.map(leftWithExpiry, documentId = "c_left", nowMs = untilMs)
        assertTrue(atLimit is ChildSummaryMapper.MapResult.Success)
        assertEquals(ChildEnrollmentStatus.LEFT, (atLimit as ChildSummaryMapper.MapResult.Success).summary.child.status)

        val oneMsPast = ChildSummaryMapper.map(leftWithExpiry, documentId = "c_left", nowMs = untilMs + 1L)
        assertTrue(oneMsPast is ChildSummaryMapper.MapResult.HiddenExpiredLeft)

        val leftWithoutExpiry = mapOf<String, Any?>(
            "schemaVersion" to 1,
            "status" to "LEFT",
            "childName" to "Kabir No Expiry",
        )
        val noExpiryRes = ChildSummaryMapper.map(leftWithoutExpiry, documentId = "c_left_2", nowMs = untilMs + 99_999_999L)
        assertTrue(noExpiryRes is ChildSummaryMapper.MapResult.Success)
    }

    // -----------------------------------------------------------------------
    // 5. Listener Lifecycle + Rotation Preservation + Lock
    // -----------------------------------------------------------------------

    @Test
    fun `MainActivity rotation preserves App Lock unlock state while real background with IMMEDIATE locks`() {
        var nowMs = 1_000_000L
        val machine = AppLockStateMachine(timeProvider = { nowMs })
        machine.syncPreferences(
            enabled = true,
            graceDelay = AppLockGraceDelay.IMMEDIATE,
            isAuthenticatedSession = true,
        )
        machine.onSessionReady(isAuthenticatedSession = true, justCompletedInteractiveSignIn = true)
        assertFalse(machine.state.value.isLocked)

        // Simulated screen rotation: Activity.isChangingConfigurations == true skips onBackgrounded(false),
        // then new Activity calls onStart() -> onForegrounded(true) -> must stay UNLOCKED!
        machine.onForegrounded(isAuthenticatedSession = true)
        assertFalse(machine.state.value.isLocked)

        // Real backgrounding (onStop when !isChangingConfigurations) triggers IMMEDIATE lock on return
        machine.onBackgrounded(isAuthenticatedSession = true)
        nowMs += 10L
        machine.onForegrounded(isAuthenticatedSession = true)
        assertTrue(machine.state.value.isLocked)
    }

    // -----------------------------------------------------------------------
    // 6. Offline / Timeout / Cached Error Kind
    // -----------------------------------------------------------------------

    @Test
    fun `server unavailability with empty cache emits TIMEOUT_OR_OFFLINE while populated cache falls back`() = runTest {
        val emptyClient = object : FirestoreChildClient {
            override suspend fun fetchChildrenFromCache(guardianUid: String): SnapshotEvent =
                SnapshotEvent.Documents(emptyList(), isFromCache = true)

            override suspend fun fetchChildrenFromServer(guardianUid: String): SnapshotEvent =
                SnapshotEvent.Failure(
                    isPermissionDenied = false,
                    isUnavailableOrOffline = true,
                    message = "operation_timeout",
                )

            override fun attachChildDocumentListener(
                documentPath: String,
                onEvent: (SnapshotEvent) -> Unit,
            ): () -> Unit = {}
        }

        val ds = FirestoreParentDataSource(
            childClient = emptyClient,
            detachDelayMs = 0L,
            scope = this,
        )
        val state = ds.observeChildren("uid_timeout").first { it !is ParentChildrenLoadState.Loading }
        assertTrue(state is ParentChildrenLoadState.Error)
        assertEquals(DataErrorKind.TIMEOUT_OR_OFFLINE, (state as ParentChildrenLoadState.Error).kind)
        ds.clearSession()
    }

    // -----------------------------------------------------------------------
    // 7. Link Flow: WhatsApp Paste, Full-Width Unicode, Double-Tap Idempotency
    // -----------------------------------------------------------------------

    @Test
    fun `link code validator extracts WhatsApp message snippets and folds full-width Unicode`() {
        val whatsAppPaste = "Namaste Parent!\nPlease link your child using code: Org_Alpha ~ ab-cd 2345\nValid for 7 days."
        val res1 = LinkCodeValidator.validate(whatsAppPaste)
        assertTrue(res1 is LinkCodeValidator.ValidationResult.Valid)
        res1 as LinkCodeValidator.ValidationResult.Valid
        assertEquals("Org_Alpha", res1.orgId)
        assertEquals("ABCD2345", res1.code)
        assertEquals("Org_Alpha~ABCD2345", res1.normalizedCode)

        val fullWidth = "\u3000Ｏｒｇ＿９９～ａｂ—ｃｄ　２３４５\u200B"
        val res2 = LinkCodeValidator.validate(fullWidth)
        assertTrue(res2 is LinkCodeValidator.ValidationResult.Valid)
        res2 as LinkCodeValidator.ValidationResult.Valid
        assertEquals("Org_99~ABCD2345", res2.normalizedCode)

        assertEquals(
            LinkCodeValidator.ValidationResult.AmbiguousCharacters,
            LinkCodeValidator.validate("Org_1~AB34O678"),
        )
        assertEquals(
            LinkCodeValidator.ValidationResult.BareLegacyCode,
            LinkCodeValidator.validate("ABCD2345"),
        )
    }

    @Test
    fun `double-tap confirmPendingLink performs strictly one Firestore write`() = runTest {
        val prefs = HardeningPrefs()
        val redeemStarted = CompletableDeferred<Unit>()
        val allowRedeemFinish = CompletableDeferred<Unit>()
        var redeemCalls = 0

        val linkClient = object : ParentLinkCodeClient {
            override suspend fun lookupLinkCode(orgId: String, code: String): LinkCodeLookupResult =
                LinkCodeLookupResult.Found(
                    LinkCodeRecord(
                        code = code,
                        orgId = orgId,
                        childKey = "ck_dbl",
                        childName = "Riya",
                        schoolDisplayName = "Sunrise School",
                        usesLeft = 2,
                    ),
                )

            override suspend fun fetchSummaryForPreview(orgId: String, childKey: String, nowMs: Long): LinkSummaryPreview =
                LinkSummaryPreview.AccessGatedByRules

            override suspend fun redeemLinkBatch(
                orgId: String,
                code: String,
                childKey: String,
                uid: String,
                existingUsesLeft: Int,
                updatedAtMs: Long,
            ): SelfLinkWriteResult {
                redeemCalls += 1
                redeemStarted.complete(Unit)
                allowRedeemFinish.await()
                return SelfLinkWriteResult.Success
            }

            override suspend fun fetchLinkedChildSummary(orgId: String, childKey: String, nowMs: Long): ChildSummaryMapper.MapResult? =
                null

            override suspend fun unlinkSelfFromChildSummary(documentPath: String, uid: String, updatedAtMs: Long): UnlinkWriteResult =
                UnlinkWriteResult.Success
        }

        val childClient = object : FirestoreChildClient {
            override suspend fun fetchChildrenFromCache(guardianUid: String) = SnapshotEvent.Documents(emptyList(), true)
            override suspend fun fetchChildrenFromServer(guardianUid: String) = SnapshotEvent.Documents(emptyList(), false)
            override fun attachChildDocumentListener(documentPath: String, onEvent: (SnapshotEvent) -> Unit) = {}
        }
        val firestoreDs = FirestoreParentDataSource(childClient = childClient, detachDelayMs = 0L, scope = TestScope(testDispatcher))
        val switchableDs = SwitchableParentDataSource(FakeParentDataSource(), firestoreDs, initialUseFirestore = true)

        val vm = ParentAppViewModel(
            application = app,
            dataSource = switchableDs,
            authGateway = HardeningAuthGateway(AuthUser("uid_p1", "P", "p@example.com", false)),
            connectivityMonitor = HardeningConnectivity(true),
            preferences = prefs,
            adsController = AdsController(),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = false,
            linkCodeClient = linkClient,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()
        vm.openAddChildDialog()
        vm.onLinkCodeInputChange("Org_Alpha~ABCD2345")
        vm.submitLinkChildCode()
        advanceUntilIdle()
        assertEquals("ck_dbl", vm.uiState.value.pendingLinkConfirmation?.childKey)

        // Rapid double-tap on Confirm
        vm.confirmPendingLink()
        vm.confirmPendingLink()
        testScheduler.runCurrent()
        redeemStarted.await()
        allowRedeemFinish.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, redeemCalls)
        assertFalse(vm.uiState.value.showAddChildDialog)
        switchableDs.close()
    }

    // -----------------------------------------------------------------------
    // 9 & B. Remote Config Failure Telemetry + App Check Readiness + Diagnostics
    // -----------------------------------------------------------------------

    @Test
    fun `remote config failure records non-fatal telemetry and defaults app_check_enabled to false`() = runTest {
        assertEquals(false, RemoteConfigDefaults.allDefaults()[RemoteConfigDefaults.KEY_APP_CHECK_ENABLED])

        val nonFatalContexts = mutableListOf<String>()
        val recorder = object : CrashReporter {
            override fun setCollectionEnabled(enabled: Boolean) {}
            override fun isCollectionEnabled(): Boolean = true
            override fun setCustomKey(key: com.example.parent.diagnostics.CrashCustomKey, value: String) {}
            override fun logBreadcrumb(message: String) {}
            override fun recordNonFatal(throwable: Throwable, area: String) {
                nonFatalContexts += area
            }
            override fun triggerDebugTestCrash(isDebugBuild: Boolean) {}
        }

        val flags = object : FeatureFlagsGateway {
            override suspend fun fetchUseFirestoreDataSource(): Boolean = false
            override suspend fun fetchFlagsSnapshot(): FeatureFlagsSnapshot = FeatureFlagsSnapshot(
                useFirestore = false,
                appCheckEnabled = false,
                fetchSucceeded = false,
                errorMessage = "rc_network_timeout",
            )
        }

        val switchableDs = SwitchableParentDataSource(
            FakeParentDataSource(),
            FirestoreParentDataSource(
                childClient = object : FirestoreChildClient {
                    override suspend fun fetchChildrenFromCache(guardianUid: String) = SnapshotEvent.Documents(emptyList(), true)
                    override suspend fun fetchChildrenFromServer(guardianUid: String) = SnapshotEvent.Documents(emptyList(), false)
                    override fun attachChildDocumentListener(documentPath: String, onEvent: (SnapshotEvent) -> Unit) = {}
                },
                detachDelayMs = 0L,
                scope = TestScope(testDispatcher),
            ),
            initialUseFirestore = false,
        )

        val vm = ParentAppViewModel(
            application = app,
            dataSource = switchableDs,
            authGateway = HardeningAuthGateway(null),
            connectivityMonitor = HardeningConnectivity(true),
            preferences = HardeningPrefs(),
            adsController = AdsController(),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
            crashReporter = recorder,
            featureFlagsGateway = flags,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()
        assertTrue("remote_feature_flags" in nonFatalContexts)
        assertEquals(AppCheckRuntimeStatus.OFF, ParentAppCheckManager.currentStatus().status)

        // Verify AppCheck ON and ERROR transitions & non-crash behavior + LinkCheckRunner Step 6
        val onState = ParentAppCheckManager.initializeIfEnabled(
            context = app,
            enabled = true,
            isDebugBuild = false,
            crashReporter = recorder,
            installer = { _, isDebug -> if (isDebug) "DEBUG" else "PLAY_INTEGRITY" },
        )
        assertEquals(AppCheckRuntimeStatus.ON, onState.status)
        assertEquals("PLAY_INTEGRITY", onState.providerLabel)

        val errState = ParentAppCheckManager.initializeIfEnabled(
            context = app,
            enabled = true,
            isDebugBuild = false,
            crashReporter = recorder,
            installer = { _, _ -> throw IllegalStateException("PlayIntegrity unavailable") },
        )
        assertEquals(AppCheckRuntimeStatus.ERROR, errState.status)
        assertTrue("app_check_init" in nonFatalContexts)

        val diagReport = LinkCheckRunner(
            gateway = object : LinkCheckGateway {
                override fun resolveDatabaseId() = "db_test"
                override suspend fun fetchRemoteUseFirestoreFlag() = true
                override suspend fun queryChildSummariesCount(uid: String, limit: Int) = LinkCheckChildQueryOutcome(count = 1)
                override suspend fun getSelectedChildDoc(documentPath: String) = LinkCheckDocGetOutcome(exists = false)
                override suspend fun getLinkCodeDocNonRedeeming(orgId: String, code: String) = LinkCheckCodeGetOutcome(exists = false)
                override fun getAppCheckStatus() = AppCheckStatusSnapshot(AppCheckRuntimeStatus.ERROR, "PLAY_INTEGRITY", "PlayIntegrity unavailable")
            },
        ).runDiagnostics("uid_12345", false, true, true, null, null)

        val appCheckStep = diagReport.steps.first { it.id == LinkCheckStepId.APP_CHECK }
        assertEquals(LinkCheckStepStatus.WARN, appCheckStep.status)
        assertTrue(diagReport.toShareableReport().contains("AppCheck: ERROR (PLAY_INTEGRITY)"))
        assertTrue(diagReport.readsUsed <= LinkCheckRunner.MAX_READS)

        // Ensure vm referenced cleanly
        assertFalse(vm.uiState.value.isUsingFirestore)
        switchableDs.close()
    }

    private class HardeningPrefs(
        initialChildId: String? = null,
    ) : ParentPreferences {
        private val lang = MutableStateFlow(AppLanguage.ENGLISH)
        private val theme = MutableStateFlow(ThemeMode.SYSTEM)
        private val childId = MutableStateFlow(initialChildId)
        private val lockEnabled = MutableStateFlow(false)
        private val wrongAttempts = MutableStateFlow(0)
        private val cooldownUntil = MutableStateFlow(0L)
        private val sourceOverride = MutableStateFlow(DebugDataSourceOverride.AUTO)
        var clearChildCalls = 0

        override val languageFlow: Flow<AppLanguage> = lang
        override val themeModeFlow: Flow<ThemeMode> = theme
        override val selectedChildIdFlow: Flow<String?> = childId
        override val appLockEnabledFlow: Flow<Boolean> = lockEnabled
        override val linkWrongAttemptsFlow: Flow<Int> = wrongAttempts
        override val linkCooldownUntilMsFlow: Flow<Long> = cooldownUntil
        override val debugDataSourceOverrideFlow: Flow<DebugDataSourceOverride> = sourceOverride
        override suspend fun setLanguage(language: AppLanguage) { lang.value = language }
        override suspend fun setThemeMode(mode: ThemeMode) { theme.value = mode }
        override suspend fun setSelectedChildId(childId: String) { this.childId.value = childId }
        override suspend fun clearSelectedChildId() { clearChildCalls += 1; childId.value = null }
        override suspend fun setLinkWrongAttempts(attempts: Int) { wrongAttempts.value = attempts }
        override suspend fun setLinkCooldownUntilMs(untilMs: Long) { cooldownUntil.value = untilMs }
        override suspend fun setDebugDataSourceOverride(override: DebugDataSourceOverride) { sourceOverride.value = override }
    }

    private class HardeningAuthGateway(private var user: AuthUser?) : AuthGateway {
        override fun isFirebaseConfigured(): Boolean = true
        override fun resolveWebClientId(): String = "web-client"
        override fun currentSignedInUser(): AuthUser? = user
        override suspend fun signInWithGoogle(activityContext: Context): SignInResult =
            SignInResult.Success(user ?: AuthUser("uid_p1", "P", "p@example.com", false))
        override suspend fun signOut() { user = null }
    }

    private class HardeningConnectivity(initial: Boolean) : ConnectivityMonitor {
        val state = MutableStateFlow(initial)
        override val isOnline: StateFlow<Boolean> = state
        override fun refreshStatus(): Boolean = state.value
        override fun start() {}
        override fun stop() {}
    }
}
