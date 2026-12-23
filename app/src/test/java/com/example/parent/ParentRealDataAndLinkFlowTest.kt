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
import com.example.parent.data.ChildSummaryMapper
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.FeatureFlagsGateway
import com.example.parent.data.FirebaseParentLinkCodeClient
import com.example.parent.data.FirestoreChildClient
import com.example.parent.data.FirestoreParentDataSource
import com.example.parent.data.LinkCodeLookupResult
import com.example.parent.data.LinkCodeRateLimiter
import com.example.parent.data.LinkCodeRecord
import com.example.parent.data.LinkCodeValidator
import com.example.parent.data.LinkSummaryPreview
import com.example.parent.data.ParentLinkCodeClient
import com.example.parent.data.ParentPreferences
import com.example.parent.data.RemoteConfigDefaults
import com.example.parent.data.SelfLinkWriteResult
import com.example.parent.data.SnapshotDocument
import com.example.parent.data.SnapshotEvent
import com.example.parent.data.SwitchableParentDataSource
import com.example.parent.data.UnlinkWriteResult
import com.example.parent.model.ChildEnrollmentStatus
import com.google.firebase.firestore.FieldValue
import com.example.parent.model.AppLanguage
import com.example.parent.model.AppLockGraceDelay
import com.example.parent.model.DebugDataSourceOverride
import com.example.parent.model.ThemeMode
import com.example.parent.network.ConnectivityMonitor
import com.example.parent.security.BiometricAuthResult
import com.example.parent.security.BiometricAuthenticator
import com.example.parent.security.BiometricAvailability
import com.example.parent.ui.feedback.FeedbackSeverity
import com.example.parent.ui.state.MainTab
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.state.ScreenDataState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ParentRealDataAndLinkFlowTest {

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

    private fun enString(resId: Int): String {
        val config = Configuration(app.resources.configuration).apply {
            setLocale(Locale.ENGLISH)
        }
        return app.createConfigurationContext(config).getString(resId)
    }

    private class FakePreferences(
        initialChildId: String? = null,
        initialLockEnabled: Boolean = false,
    ) : ParentPreferences {
        private val lang = MutableStateFlow(AppLanguage.ENGLISH)
        private val theme = MutableStateFlow(ThemeMode.SYSTEM)
        val childId = MutableStateFlow(initialChildId)
        private val lockEnabled = MutableStateFlow(initialLockEnabled)
        val wrongAttempts = MutableStateFlow(0)
        val cooldownUntil = MutableStateFlow(0L)
        val sourceOverride = MutableStateFlow(DebugDataSourceOverride.AUTO)

        override val languageFlow: Flow<AppLanguage> = lang
        override val themeModeFlow: Flow<ThemeMode> = theme
        override val selectedChildIdFlow: Flow<String?> = childId
        override val appLockEnabledFlow: Flow<Boolean> = lockEnabled
        override val linkWrongAttemptsFlow: Flow<Int> = wrongAttempts
        override val linkCooldownUntilMsFlow: Flow<Long> = cooldownUntil
        override val debugDataSourceOverrideFlow: Flow<DebugDataSourceOverride> = sourceOverride

        var clearChildCalls = 0

        override suspend fun setLanguage(language: AppLanguage) {
            lang.value = language
        }

        override suspend fun setThemeMode(mode: ThemeMode) {
            theme.value = mode
        }

        override suspend fun setSelectedChildId(childId: String) {
            this.childId.value = childId
        }

        override suspend fun clearSelectedChildId() {
            clearChildCalls += 1
            childId.value = null
        }

        override suspend fun setLinkWrongAttempts(attempts: Int) {
            wrongAttempts.value = attempts
        }

        override suspend fun setLinkCooldownUntilMs(untilMs: Long) {
            cooldownUntil.value = untilMs
        }

        override suspend fun setDebugDataSourceOverride(override: DebugDataSourceOverride) {
            sourceOverride.value = override
        }
    }

    private class MutableAuthGateway(initialUser: AuthUser?) : AuthGateway {
        var currentUser: AuthUser? = initialUser
        var nextSignInUser: AuthUser = initialUser ?: AuthUser("uid_b", "User B", "b@example.com", isDemoMode = false)
        override fun isFirebaseConfigured(): Boolean = true
        override fun resolveWebClientId(): String = "web-client"
        override fun currentSignedInUser(): AuthUser? = currentUser
        override suspend fun signInWithGoogle(activityContext: Context): SignInResult {
            currentUser = nextSignInUser
            return SignInResult.Success(nextSignInUser)
        }
        override suspend fun signOut() {
            currentUser = null
        }
    }

    private class MutableConnectivity(initial: Boolean = true) : ConnectivityMonitor {
        val state = MutableStateFlow(initial)
        override val isOnline: StateFlow<Boolean> = state
        override fun refreshStatus(): Boolean = state.value
        override fun start() {}
        override fun stop() {}
    }

    private class FakeChildClient : FirestoreChildClient {
        val docsByUid = mutableMapOf<String, MutableList<SnapshotDocument>>()
        var attachCount = 0
        var detachCount = 0
        var activePath: String? = null

        override suspend fun fetchChildrenFromCache(guardianUid: String): SnapshotEvent {
            return SnapshotEvent.Documents(emptyList(), isFromCache = true)
        }

        override suspend fun fetchChildrenFromServer(guardianUid: String): SnapshotEvent {
            return SnapshotEvent.Documents(docsByUid[guardianUid]?.toList().orEmpty(), isFromCache = false)
        }

        override fun attachChildDocumentListener(
            documentPath: String,
            onEvent: (SnapshotEvent) -> Unit,
        ): () -> Unit {
            attachCount += 1
            activePath = documentPath
            return {
                detachCount += 1
                if (activePath == documentPath) activePath = null
            }
        }
    }

    private class FakeLinkClient(
        private val childClient: FakeChildClient,
    ) : ParentLinkCodeClient {
        var lookupResult: LinkCodeLookupResult = LinkCodeLookupResult.NotFound
        var previewResult: LinkSummaryPreview = LinkSummaryPreview.AccessGatedByRules
        var selfLinkResult: SelfLinkWriteResult = SelfLinkWriteResult.Success
        var unlinkResult: UnlinkWriteResult = UnlinkWriteResult.Success
        var lastOrgId: String? = null
        var lastCode: String? = null
        var lastLinkedUid: String? = null
        var lookupCalls = 0
        var previewCalls = 0
        var linkWriteCalls = 0
        var unlinkCalls = 0
        var linkedSummaryDoc: SnapshotDocument? = null

        override suspend fun lookupLinkCode(orgId: String, code: String): LinkCodeLookupResult {
            lookupCalls += 1
            lastOrgId = orgId
            lastCode = code
            return lookupResult
        }

        override suspend fun fetchSummaryForPreview(
            orgId: String,
            childKey: String,
            nowMs: Long,
        ): LinkSummaryPreview {
            previewCalls += 1
            return previewResult
        }

        override suspend fun redeemLinkBatch(
            orgId: String,
            code: String,
            childKey: String,
            uid: String,
            existingUsesLeft: Int,
            updatedAtMs: Long,
        ): SelfLinkWriteResult {
            linkWriteCalls += 1
            lastLinkedUid = uid
            if (selfLinkResult == SelfLinkWriteResult.Success) {
                linkedSummaryDoc?.let { doc ->
                    childClient.docsByUid.getOrPut(uid) { mutableListOf() }.apply {
                        removeAll { it.id == doc.id }
                        add(doc)
                    }
                }
            }
            return selfLinkResult
        }

        override suspend fun fetchLinkedChildSummary(
            orgId: String,
            childKey: String,
            nowMs: Long,
        ): ChildSummaryMapper.MapResult? {
            val doc = linkedSummaryDoc ?: return null
            return ChildSummaryMapper.map(doc.data, doc.id, doc.path, nowMs)
        }

        override suspend fun unlinkSelfFromChildSummary(
            documentPath: String,
            uid: String,
            updatedAtMs: Long,
        ): UnlinkWriteResult {
            unlinkCalls += 1
            if (unlinkResult == UnlinkWriteResult.Success) {
                childClient.docsByUid[uid]?.removeAll { it.path == documentPath }
            }
            return unlinkResult
        }
    }

    private fun buildChildDoc(
        id: String,
        orgId: String = "Org_Alpha",
        name: String = "Ananya",
    ): SnapshotDocument {
        return SnapshotDocument(
            id = id,
            path = "organisations/$orgId/childSummaries/$id",
            data = mapOf(
                "schemaVersion" to 1,
                "orgId" to orgId,
                "childKey" to id,
                "schoolDisplayName" to "Sample Academy",
                "status" to "ACTIVE",
                "childName" to name,
                "className" to "4",
                "section" to "B",
                "rollNo" to "09",
                "attendance" to mapOf("percent" to 95, "months" to mapOf("2026-12" to "PPPP")),
            ),
        )
    }

    @Test
    fun `LinkCodeValidator parses orgId~CODE preserves orgId case strips zero-width and flags bare legacy codes`() {
        assertEquals(
            "Org_Alpha~ABCD2345",
            LinkCodeValidator.normalizeInput("\u200B Org_Alpha ~ ab-cd 2345 \uFEFF"),
        )
        val valid = LinkCodeValidator.validate("Org_Alpha~23ab45cd")
        assertTrue(valid is LinkCodeValidator.ValidationResult.Valid)
        valid as LinkCodeValidator.ValidationResult.Valid
        assertEquals("Org_Alpha", valid.orgId)
        assertEquals("23AB45CD", valid.code)
        assertEquals("Org_Alpha~23AB45CD", valid.normalizedCode)

        // Bare 6-8 char legacy codes are flagged explicitly
        assertEquals(LinkCodeValidator.ValidationResult.BareLegacyCode, LinkCodeValidator.validate("AB34CD78"))
        assertEquals(LinkCodeValidator.ValidationResult.BareLegacyCode, LinkCodeValidator.validate("AB34CD"))

        // Bad lengths & ambiguous 0/1/I/O vs valid L/U in Main's slip alphabet
        assertEquals(LinkCodeValidator.ValidationResult.InvalidLength, LinkCodeValidator.validate("org1~AB34"))
        assertEquals(LinkCodeValidator.ValidationResult.AmbiguousCharacters, LinkCodeValidator.validate("org1~AB340678"))
        assertEquals(LinkCodeValidator.ValidationResult.AmbiguousCharacters, LinkCodeValidator.validate("org1~AB341678"))
        assertEquals(LinkCodeValidator.ValidationResult.AmbiguousCharacters, LinkCodeValidator.validate("org1~AB34O678"))
        assertEquals(LinkCodeValidator.ValidationResult.AmbiguousCharacters, LinkCodeValidator.validate("org1~AB34I678"))
        assertTrue(LinkCodeValidator.validate("org1~AB34L678") is LinkCodeValidator.ValidationResult.Valid)
        assertTrue(LinkCodeValidator.validate("org1~AB34U678") is LinkCodeValidator.ValidationResult.Valid)
        assertEquals(LinkCodeValidator.ValidationResult.InvalidCharacters, LinkCodeValidator.validate("org1/sub~AB34CD56"))
        assertEquals(LinkCodeValidator.ValidationResult.InvalidCharacters, LinkCodeValidator.validate("~AB34CD56"))
    }

    @Test
    fun `buildRedeemBatchSpec produces exact two-update WriteBatch spec`() {
        val spec = FirebaseParentLinkCodeClient.buildRedeemBatchSpec(
            orgId = "Org_Alpha",
            code = "AB23CD45",
            childKey = "ck_9",
            uid = "uid_p1",
            existingUsesLeft = 2,
            updatedAtMs = 1_700_000_000_000L,
        )
        assertEquals("organisations/Org_Alpha/parentLinkCodes/AB23CD45", spec.codeDocPath)
        assertEquals(mapOf("usesLeft" to 1), spec.codeUpdates)
        assertEquals("organisations/Org_Alpha/childSummaries/ck_9", spec.summaryDocPath)
        assertEquals(setOf("guardianUids", "lastLinkCode", "updatedAtMs"), spec.summaryUpdates.keys)
        assertEquals("AB23CD45", spec.summaryUpdates["lastLinkCode"])
        assertEquals(1_700_000_000_000L, spec.summaryUpdates["updatedAtMs"])
        assertTrue(spec.summaryUpdates["guardianUids"] is FieldValue)
    }

    @Test
    fun `LinkCodeRateLimiter locks out after 5 wrong guesses for 60 seconds and clears afterwards`() {
        var now = 10_000L
        var attempts = 0
        var cooldownUntil = 0L

        repeat(4) {
            val (nextA, nextC) = LinkCodeRateLimiter.recordFailure(attempts, now)
            attempts = nextA
            cooldownUntil = nextC
            assertFalse(LinkCodeRateLimiter.isLockedOut(now, cooldownUntil))
        }
        assertEquals(4, attempts)

        // 5th failure triggers 60-second tier-1 cooldown
        val (lockedAttempts, lockedUntil) = LinkCodeRateLimiter.recordFailure(attempts, now)
        assertEquals(0, lockedAttempts)
        assertTrue(LinkCodeRateLimiter.isLockedOut(now, lockedUntil))
        assertEquals(1, LinkCodeRateLimiter.remainingMinutesCeil(now, lockedUntil))

        // After 60 seconds passes
        now += 60_000L + 1L
        assertFalse(LinkCodeRateLimiter.isLockedOut(now, lockedUntil))
        assertEquals(0, LinkCodeRateLimiter.remainingMinutesCeil(now, lockedUntil))
    }

    @Test
    fun `full link code flow validates handles every error case then links child and navigates home`() = runTest {
        var now = 1_000_000L
        val childClient = FakeChildClient()
        val linkClient = FakeLinkClient(childClient)
        val firestoreDs = FirestoreParentDataSource(
            childClient = childClient,
            detachDelayMs = 100L,
            isDebugBuild = true,
            scope = TestScope(testDispatcher),
            nowProvider = { now },
        )
        val switchableDs = SwitchableParentDataSource(
            fakeDataSource = FakeParentDataSource(),
            firestoreDataSource = firestoreDs,
            initialUseFirestore = false,
        )
        val prefs = FakePreferences()
        val connectivity = MutableConnectivity(true)
        val auth = MutableAuthGateway(AuthUser("uid_p1", "Parent", "p1@example.com", isDemoMode = false))
        val remoteFlags = object : FeatureFlagsGateway {
            override suspend fun fetchUseFirestoreDataSource(): Boolean = true
        }

        val vm = ParentAppViewModel(
            application = app,
            dataSource = switchableDs,
            authGateway = auth,
            connectivityMonitor = connectivity,
            preferences = prefs,
            adsController = AdsController(),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
            featureFlagsGateway = remoteFlags,
            linkCodeClient = linkClient,
            nowProvider = { now },
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()
        assertTrue(vm.uiState.value.isUsingFirestore)
        assertTrue(vm.uiState.value.childrenState is ScreenDataState.Empty)

        vm.selectTab(MainTab.FEES)

        // 0. Bare legacy code -> specific message, 0 lookup calls
        vm.onLinkCodeInputChange("AB23CD45")
        vm.submitLinkChildCode()
        advanceUntilIdle()
        assertEquals(0, linkClient.lookupCalls)
        assertEquals(enString(R.string.link_child_error_bare_legacy), vm.uiState.value.linkCodeError)

        // 1. Expired code -> inline error, does NOT increment wrong-code cooldown
        linkClient.lookupResult = LinkCodeLookupResult.Found(
            LinkCodeRecord(code = "AB23CD45", orgId = "Org_Alpha", childKey = "ck_9", expiresAtMs = now - 5_000L, usesLeft = 1),
        )
        vm.onLinkCodeInputChange("Org_Alpha~ab-cd 2345")
        vm.submitLinkChildCode()
        advanceUntilIdle()
        assertEquals("Org_Alpha", linkClient.lastOrgId)
        assertEquals("ABCD2345", linkClient.lastCode)
        assertEquals(enString(R.string.link_child_error_expired), vm.uiState.value.linkCodeError)
        assertEquals(0, vm.uiState.value.linkWrongAttempts)

        // 2. Revoked code -> inline error, does NOT increment wrong-code cooldown
        linkClient.lookupResult = LinkCodeLookupResult.Found(
            LinkCodeRecord(code = "ABCD2345", orgId = "Org_Alpha", childKey = "ck_9", expiresAtMs = now + 60_000L, usesLeft = 1, revoked = true),
        )
        vm.submitLinkChildCode()
        advanceUntilIdle()
        assertEquals(enString(R.string.link_child_error_revoked), vm.uiState.value.linkCodeError)
        assertEquals(0, vm.uiState.value.linkWrongAttempts)

        // 3. Already used code -> inline error, does NOT increment wrong-code cooldown
        linkClient.lookupResult = LinkCodeLookupResult.Found(
            LinkCodeRecord(code = "ABCD2345", orgId = "Org_Alpha", childKey = "ck_9", expiresAtMs = now + 60_000L, usesLeft = 0),
        )
        vm.submitLinkChildCode()
        advanceUntilIdle()
        assertEquals(enString(R.string.link_child_error_used), vm.uiState.value.linkCodeError)
        assertEquals(0, vm.uiState.value.linkWrongAttempts)

        // 4. Preview shows child has LEFT -> blocked with ChildLeftOrInactive, zero writes
        linkClient.lookupResult = LinkCodeLookupResult.Found(
            LinkCodeRecord(code = "ABCD2345", orgId = "Org_Alpha", childKey = "ck_9", childName = "Devika", schoolDisplayName = "Sample Academy", expiresAtMs = now + 60_000L, usesLeft = 1),
        )
        linkClient.previewResult = LinkSummaryPreview.Available(
            summary = null,
            childName = "Devika",
            schoolDisplayName = "Sample Academy",
            status = ChildEnrollmentStatus.LEFT,
            guardianUids = emptyList(),
        )
        vm.submitLinkChildCode()
        advanceUntilIdle()
        assertEquals(enString(R.string.link_child_error_child_left), vm.uiState.value.linkCodeError)
        assertEquals(0, linkClient.linkWriteCalls)

        // 5. Rules-gated preview STILL produces confirmation dialog from link code record, 0 writes until confirmed
        linkClient.previewResult = LinkSummaryPreview.AccessGatedByRules
        linkClient.selfLinkResult = SelfLinkWriteResult.TooManyGuardians
        vm.submitLinkChildCode()
        advanceUntilIdle()
        val prepared1 = vm.uiState.value.pendingLinkConfirmation
        assertEquals("Devika", prepared1?.childName)
        assertEquals("Sample Academy", prepared1?.schoolDisplayName)
        assertEquals(0, linkClient.linkWriteCalls)

        // Too many guardians during confirm batch -> error
        vm.confirmPendingLink()
        advanceUntilIdle()
        assertEquals(1, linkClient.linkWriteCalls)
        assertEquals(enString(R.string.link_child_error_too_many_guardians), vm.uiState.value.linkCodeError)

        // 6. Offline blocks submission cleanly
        connectivity.state.value = false
        vm.submitLinkChildCode()
        advanceUntilIdle()
        assertEquals(enString(R.string.link_child_error_offline), vm.uiState.value.linkCodeError)
        connectivity.state.value = true

        val seenSeverities = mutableListOf<FeedbackSeverity>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.feedbackController.currentBanner.collect { msg ->
                if (msg != null) seenSeverities += msg.severity
            }
        }

        // 7. Full 2-step link: submit -> ReadyToConfirm -> confirmPendingLink -> 1 write op, navigates Home, resets attempts
        val newDoc = buildChildDoc(id = "ck_9", orgId = "Org_Alpha", name = "Devika")
        linkClient.linkedSummaryDoc = newDoc
        linkClient.selfLinkResult = SelfLinkWriteResult.Success
        vm.openAddChildDialog()
        vm.onLinkCodeInputChange("Org_Alpha~ABCD2345")
        vm.submitLinkChildCode()
        advanceUntilIdle()
        assertEquals("Devika", vm.uiState.value.pendingLinkConfirmation?.childName)

        vm.confirmPendingLink()
        advanceUntilIdle()

        assertNull(vm.uiState.value.pendingLinkConfirmation)
        assertFalse(vm.uiState.value.showAddChildDialog)
        assertEquals("", vm.uiState.value.linkCodeInput)
        assertNull(vm.uiState.value.linkCodeError)
        assertEquals(0, vm.uiState.value.linkWrongAttempts)
        assertEquals(MainTab.HOME, vm.uiState.value.currentTab)
        assertEquals(1, vm.uiState.value.children.size)
        assertEquals("Devika", vm.uiState.value.selectedChild?.child?.nameEn)
        assertEquals("ck_9", prefs.childId.value)
        assertTrue(firestoreDs.readMeter.writeOpsCount >= 1L)
        assertEquals(FeedbackSeverity.SUCCESS, seenSeverities.lastOrNull())

        // 8. Linking same child again -> AlreadyLinked before batch write
        vm.submitLinkChildCode()
        vm.onLinkCodeInputChange("Org_Alpha~ABCD2345")
        vm.submitLinkChildCode()
        advanceUntilIdle()
        assertEquals(enString(R.string.link_child_error_already_linked), vm.uiState.value.linkCodeError)

        // 9. Self-unlink denied hides feature (selfUnlinkSupported = false); success removes child
        assertTrue(vm.uiState.value.selfUnlinkSupported)
        linkClient.unlinkResult = UnlinkWriteResult.PermissionDenied
        vm.removeChildAccess(vm.uiState.value.selectedChild!!)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.selfUnlinkSupported)
        assertEquals(FeedbackSeverity.ERROR, seenSeverities.lastOrNull())
        assertEquals(1, vm.uiState.value.children.size)

        linkClient.unlinkResult = UnlinkWriteResult.Success
        vm.removeChildAccess(vm.uiState.value.selectedChild!!)
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.children.size)
        assertEquals(FeedbackSeverity.SUCCESS, seenSeverities.lastOrNull())
        assertNull(prefs.childId.value)

        switchableDs.close()
    }

    @Test
    fun `account switch clears cached selection and demo mode always ignores live firestore flag`() = runTest {
        val childClient = FakeChildClient().apply {
            docsByUid["uid_a"] = mutableListOf(buildChildDoc(id = "child_a", name = "Aryan"))
            docsByUid["uid_b"] = mutableListOf(buildChildDoc(id = "child_b", name = "Neha"))
        }
        val firestoreDs = FirestoreParentDataSource(
            childClient = childClient,
            detachDelayMs = 50L,
            isDebugBuild = true,
            scope = TestScope(testDispatcher),
        )
        val switchableDs = SwitchableParentDataSource(
            fakeDataSource = FakeParentDataSource(),
            firestoreDataSource = firestoreDs,
            initialUseFirestore = false,
        )
        val prefs = FakePreferences(initialChildId = "child_a")
        val auth = MutableAuthGateway(AuthUser("uid_a", "Parent A", "a@example.com", isDemoMode = false))
        val flags = object : FeatureFlagsGateway {
            override suspend fun fetchUseFirestoreDataSource(): Boolean = true
        }
        val activity = Robolectric.buildActivity(FragmentActivity::class.java).create().get()

        val vm = ParentAppViewModel(
            application = app,
            dataSource = switchableDs,
            authGateway = auth,
            connectivityMonitor = MutableConnectivity(true),
            preferences = prefs,
            adsController = AdsController(),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
            featureFlagsGateway = flags,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()
        assertEquals("Aryan", vm.uiState.value.selectedChild?.child?.nameEn)
        assertEquals(1, firestoreDs.readMeter.activeListeners)

        // Sign out clears persisted child and detaches listener
        vm.signOut()
        advanceUntilIdle()
        assertTrue(prefs.clearChildCalls >= 1)
        assertEquals(0, firestoreDs.readMeter.activeListeners)
        assertTrue(vm.uiState.value.children.isEmpty())

        // Enter Demo Mode while Remote Config flag = true -> MUST stay on Demo fake data!
        vm.enterDemoMode()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isUsingFirestore)
        assertTrue(vm.uiState.value.isDemoSession)
        assertTrue(vm.uiState.value.children.first().child.isDemo)

        // Sign out and sign in as Account B -> uses live Firestore and User B's child only
        vm.signOut()
        advanceUntilIdle()
        auth.nextSignInUser = AuthUser("uid_b", "Parent B", "b@example.com", isDemoMode = false)
        vm.signInWithGoogle(activity)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isUsingFirestore)
        assertEquals(1, vm.uiState.value.children.size)
        assertEquals("Neha", vm.uiState.value.selectedChild?.child?.nameEn)

        switchableDs.close()
    }

    @Test
    fun `remote config default flag is false and app lock pauses listener immediately`() = runTest {
        assertEquals(false, RemoteConfigDefaults.allDefaults()[RemoteConfigDefaults.KEY_USE_FIRESTORE_DATA_SOURCE])

        val childClient = FakeChildClient().apply {
            docsByUid["uid_1"] = mutableListOf(buildChildDoc(id = "ck_1", name = "Sia"))
        }
        val firestoreDs = FirestoreParentDataSource(
            childClient = childClient,
            detachDelayMs = 0L,
            isDebugBuild = true,
            scope = TestScope(testDispatcher),
        )
        val switchableDs = SwitchableParentDataSource(
            fakeDataSource = FakeParentDataSource(),
            firestoreDataSource = firestoreDs,
            initialUseFirestore = false,
        )
        val authenticator = object : BiometricAuthenticator {
            override fun checkAvailability(): BiometricAvailability = BiometricAvailability.AVAILABLE
            override fun authenticate(
                activity: FragmentActivity,
                title: String,
                subtitle: String,
                allowDeviceCredentialOnly: Boolean,
                onResult: (BiometricAuthResult) -> Unit,
            ) = onResult(BiometricAuthResult.Success)
        }
        val activity = Robolectric.buildActivity(FragmentActivity::class.java).create().get()

        val vm = ParentAppViewModel(
            application = app,
            dataSource = switchableDs,
            authGateway = MutableAuthGateway(AuthUser("uid_1", "P", "p@example.com", isDemoMode = false)),
            connectivityMonitor = MutableConnectivity(true),
            preferences = FakePreferences(initialLockEnabled = true),
            adsController = AdsController(),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
            biometricAuthenticator = authenticator,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()
        // Locked on launch -> 0 listeners attached
        assertTrue(vm.uiState.value.appLock.isLocked)
        assertEquals(0, firestoreDs.readMeter.activeListeners)

        // Unlock + switch debug override to FIRESTORE -> listener attaches
        vm.setDebugDataSourceOverride(DebugDataSourceOverride.FIRESTORE)
        vm.unlockApp(activity)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isUsingFirestore)
        assertEquals(1, firestoreDs.readMeter.activeListeners)

        // Debug override back to FAKE -> tears down Firestore listener
        vm.setDebugDataSourceOverride(DebugDataSourceOverride.FAKE)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isUsingFirestore)
        assertEquals(0, firestoreDs.readMeter.activeListeners)

        switchableDs.close()
    }
}
