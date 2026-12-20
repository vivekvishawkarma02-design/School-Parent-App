package com.example.parent

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.example.parent.auth.AuthDeleteResult
import com.example.parent.auth.AuthGateway
import com.example.parent.auth.AuthManager
import com.example.parent.auth.AuthUser
import com.example.parent.auth.SignInResult
import com.example.parent.bus.BusLatLng
import com.example.parent.bus.BusLiveSnapshot
import com.example.parent.bus.BusRouteStop
import com.example.parent.bus.BusShift
import com.example.parent.bus.BusTripStatus
import com.example.parent.data.AccountDeletionCoordinator
import com.example.parent.data.ActiveFirestoreListenerRegistry
import com.example.parent.data.FirebaseChildSummaryClient
import com.example.parent.data.FirestoreCacheLifecycleController
import com.example.parent.data.FirestoreChildClient
import com.example.parent.data.FirestoreParentDataSource
import com.example.parent.data.ParentPreferences
import com.example.parent.data.ParentReadMeter
import com.example.parent.data.SnapshotDocument
import com.example.parent.data.SnapshotEvent
import com.example.parent.data.UnlinkWriteResult
import com.example.parent.model.AppLanguage
import com.example.parent.model.NoticeItem
import com.example.parent.model.ThemeMode
import com.example.parent.ui.screens.DetailPayload
import com.example.parent.ui.navigation.ParentNavigationStateViewModel
import com.example.parent.ui.navigation.ParentTransientNavCodec
import com.example.parent.ui.navigation.SubScreen
import com.example.parent.ui.screens.InfoPlaceholderType
import com.example.parent.ui.state.KEY_SELECTED_ATTENDANCE_MONTH
import com.example.parent.ui.state.ParentUiState
import com.example.parent.ui.state.executeSignOutSequence
import com.example.parent.ui.state.restoreSavedAttendanceMonth
import com.example.parent.ui.theme.ParentDisplayFormatters
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class P22ReliabilityAndWipeTest {

    private class FakeDb(val id: Int, val dbName: String) {
        var settingsAppliedCount: Int = 0
    }

    @Test
    fun `cache controller enforces strict detach terminate clearPersistence rebuild order`() = runTest {
        val events = mutableListOf<String>()
        var pendingFlag = false
        var nextId = 1

        val controller = FirestoreCacheLifecycleController<FakeDb>(
            detachAllListeners = { events += "detach" },
            isPendingFlagSet = { pendingFlag },
            setPendingFlag = {
                pendingFlag = it
                events += "flag:$it"
            },
            createInstance = { dbId ->
                val inst = FakeDb(nextId++, dbId)
                events += "create:${inst.id}"
                inst
            },
            configureSettings = { inst, _ ->
                inst.settingsAppliedCount += 1
                events += "settings:${inst.id}"
            },
            terminateInstance = { inst ->
                events += "terminate:${inst.id}"
                Result.success(Unit)
            },
            clearPersistenceForInstance = { inst ->
                events += "clear:${inst.id}"
                Result.success(Unit)
            },
        )

        val first = controller.getOrCreate("named-db")
        assertSame(first, controller.getOrCreate("named-db"))
        assertEquals(1, first.settingsAppliedCount)
        assertTrue(controller.hasActiveInstance())

        events.clear()
        val wiped = controller.wipeAndReset("named-db")
        assertTrue(wiped)
        assertFalse(pendingFlag)
        assertFalse(controller.hasActiveInstance())
        assertEquals(
            listOf("flag:true", "detach", "terminate:1", "clear:1", "flag:false"),
            events,
        )

        val second = controller.getOrCreate("named-db")
        assertNotSame(first, second)
        assertEquals(2, second.id)
        assertEquals(1, second.settingsAppliedCount)
    }

    @Test
    fun `cache controller blocks getOrCreate during active wipe and launch retry gate`() = runTest {
        val terminateGate = CompletableDeferred<Result<Unit>>()
        var pendingFlag = false
        var nextId = 1

        val controller = FirestoreCacheLifecycleController<FakeDb>(
            detachAllListeners = {},
            isPendingFlagSet = { pendingFlag },
            setPendingFlag = { pendingFlag = it },
            createInstance = { dbId -> FakeDb(nextId++, dbId) },
            configureSettings = { _, _ -> },
            terminateInstance = { terminateGate.await() },
            clearPersistenceForInstance = { Result.success(Unit) },
        )

        controller.getOrCreate("named-db")
        val wipeJob = async { controller.wipeAndReset("named-db") }
        runCurrent()
        assertTrue(controller.isWipeInProgress())

        try {
            controller.getOrCreate("named-db")
            fail("Expected getOrCreate to throw while wipe is in progress")
        } catch (expected: IllegalStateException) {
            assertEquals("firestore_cache_wipe_in_progress", expected.message)
        }

        terminateGate.complete(Result.success(Unit))
        assertTrue(wipeJob.await())
        assertFalse(controller.isWipeInProgress())

        // Simulate next cold launch with a pending wipe flag set
        pendingFlag = true
        controller.markLaunchRetryGateIfNeeded()
        try {
            controller.getOrCreate("named-db")
            fail("Expected getOrCreate to throw while launch retry gate is active")
        } catch (expected: IllegalStateException) {
            assertEquals("firestore_cache_wipe_pending", expected.message)
        }

        assertTrue(controller.retryPendingWipeIfNeeded("named-db"))
        assertFalse(pendingFlag)
        assertEquals("named-db", controller.getOrCreate("named-db").dbName)
    }

    @Test
    fun `clearPersistence failure keeps retry flag true and retries cleanly on next launch`() = runTest {
        var pendingFlag = false
        var failClear = true
        var clearCalls = 0
        var nextId = 1
        var capturedError: Throwable? = null

        val controller = FirestoreCacheLifecycleController<FakeDb>(
            detachAllListeners = {},
            isPendingFlagSet = { pendingFlag },
            setPendingFlag = { pendingFlag = it },
            createInstance = { dbId -> FakeDb(nextId++, dbId) },
            configureSettings = { _, _ -> },
            terminateInstance = { Result.success(Unit) },
            clearPersistenceForInstance = {
                clearCalls += 1
                if (failClear) Result.failure(IllegalStateException("stray_listener"))
                else Result.success(Unit)
            },
            onWipeError = { capturedError = it },
        )

        controller.getOrCreate("named-db")
        assertFalse(controller.wipeAndReset("named-db"))
        assertTrue(pendingFlag)
        assertFalse(controller.hasActiveInstance())
        assertEquals("stray_listener", capturedError?.message)
        assertEquals(1, clearCalls)

        // Next cold launch retries before creating a usable instance
        failClear = false
        controller.markLaunchRetryGateIfNeeded()
        assertTrue(controller.retryPendingWipeIfNeeded("named-db"))
        assertFalse(pendingFlag)
        assertEquals(2, clearCalls)
        assertEquals("named-db", controller.getOrCreate("named-db").dbName)
    }

    @Test
    fun `terminate failure keeps retry flag true and skips clearPersistence`() = runTest {
        var pendingFlag = false
        var clearCalls = 0
        var nextId = 1

        val controller = FirestoreCacheLifecycleController<FakeDb>(
            detachAllListeners = {},
            isPendingFlagSet = { pendingFlag },
            setPendingFlag = { pendingFlag = it },
            createInstance = { dbId -> FakeDb(nextId++, dbId) },
            configureSettings = { _, _ -> },
            terminateInstance = { Result.failure(IllegalStateException("terminate_failed")) },
            clearPersistenceForInstance = {
                clearCalls += 1
                Result.success(Unit)
            },
        )

        controller.getOrCreate("named-db")
        assertFalse(controller.wipeAndReset("named-db"))
        assertTrue(pendingFlag)
        assertFalse(controller.hasActiveInstance())
        assertEquals(0, clearCalls)
    }

    @Test
    fun `signOut sequence and account deletion both wipe Firestore cache before auth signOut`() = runTest {
        val signOutEvents = mutableListOf<String>()
        val prefs = RecordingPreferences(signOutEvents)
        val auth = RecordingAuthGateway(signOutEvents)

        executeSignOutSequence(
            preferences = prefs,
            authGateway = auth,
            wipeFirestoreCache = { signOutEvents += "wipe_firestore" },
            onFinalize = { signOutEvents += "finalize" },
        )

        assertEquals(
            listOf("clear_selected_child", "clear_all_prefs", "wipe_firestore", "auth_sign_out", "finalize"),
            signOutEvents,
        )

        val deleteEvents = mutableListOf<String>()
        val coordinator = AccountDeletionCoordinator(
            authGateway = RecordingAuthGateway(deleteEvents),
            preferences = RecordingPreferences(deleteEvents),
            clearUnreadStore = { deleteEvents += "clear_unread" },
            clearSelectedChildPath = { deleteEvents += "clear_selected_path" },
            unlinkChild = { _, _ -> UnlinkWriteResult.Success },
            clearDiagnostics = { deleteEvents += "clear_diagnostics" },
            wipeFirestoreCache = { deleteEvents += "wipe_firestore" },
        )

        coordinator.deleteAccount(
            uid = "demo-user",
            isDemoSession = true,
            isOnline = true,
            children = emptyList(),
            activityContext = null,
        )

        val wipeIdx = deleteEvents.indexOf("wipe_firestore")
        val signOutIdx = deleteEvents.indexOf("auth_sign_out")
        assertTrue("Expected wipe_firestore to run", wipeIdx >= 0)
        assertTrue("Expected auth_sign_out to run", signOutIdx >= 0)
        assertTrue("Expected wipe_firestore before auth_sign_out", wipeIdx < signOutIdx)
    }

    @Test
    fun `clearCredentialStateSafely swallows exceptions without crashing`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = AuthManager(context)

        val ok = manager.clearCredentialStateSafely(context) { /* succeeds */ }
        assertTrue(ok)

        val failed = manager.clearCredentialStateSafely(context) {
            throw RuntimeException("credential_manager_unavailable")
        }
        assertFalse(failed)
    }

    @Test
    fun `transient navigation codec and ViewModel restore subScreen without serializing Detail payload`() {
        assertEquals(SubScreen.Homework, ParentTransientNavCodec.decodeSubScreen(ParentTransientNavCodec.encodeSubScreen(SubScreen.Homework)))
        assertEquals(SubScreen.Timetable, ParentTransientNavCodec.decodeSubScreen(ParentTransientNavCodec.encodeSubScreen(SubScreen.Timetable)))
        assertEquals(
            SubScreen.InfoPlaceholder(InfoPlaceholderType.PRIVACY_POLICY),
            ParentTransientNavCodec.decodeSubScreen(
                ParentTransientNavCodec.encodeSubScreen(SubScreen.InfoPlaceholder(InfoPlaceholderType.PRIVACY_POLICY)),
            ),
        )
        assertEquals(0, ParentTransientNavCodec.sanitizeNoticesSegment(-3))
        assertEquals(1, ParentTransientNavCodec.sanitizeNoticesSegment(99))

        val handle = SavedStateHandle()
        val vm = ParentNavigationStateViewModel(handle)
        vm.updateDetailReturn(SubScreen.Homework)
        vm.updateNoticesSegment(1)
        vm.navigateTo(
            SubScreen.Detail(
                DetailPayload.Notice(
                    NoticeItem(
                        id = "n-secret",
                        titleHi = "गोपनीय सूचना",
                        titleEn = "Sensitive Notice Title",
                        bodyHi = "गोपनीय संदेश",
                        bodyEn = "Sensitive body",
                        dateLabel = "2026-12-19",
                        isImportant = false,
                        categoryHi = "सामान्य",
                        categoryEn = "General",
                    ),
                ),
            ),
        )

        val encodedSub = handle.get<String>(ParentTransientNavCodec.KEY_SUB_SCREEN)
        assertEquals("HOMEWORK", encodedSub)

        // Simulate process recreation from the same SavedStateHandle
        val restored = ParentNavigationStateViewModel(handle)
        assertEquals(SubScreen.Homework, restored.subScreen)
        assertEquals(SubScreen.Homework, restored.detailReturnSubScreen)
        assertEquals(1, restored.requestedNoticesSegment)

        restored.reset()
        assertEquals(SubScreen.None, restored.subScreen)
        assertEquals(SubScreen.None, restored.detailReturnSubScreen)
        assertEquals(0, restored.requestedNoticesSegment)
    }

    @Test
    fun `restoreSavedAttendanceMonth restores valid month and falls back safely`() {
        val emptyHandle = SavedStateHandle()
        assertEquals(ParentUiState.AVAILABLE_MONTHS.last(), restoreSavedAttendanceMonth(emptyHandle))

        val validHandle = SavedStateHandle(mapOf(KEY_SELECTED_ATTENDANCE_MONTH to "2026-10"))
        assertEquals("2026-10", restoreSavedAttendanceMonth(validHandle))

        val invalidHandle = SavedStateHandle(mapOf(KEY_SELECTED_ATTENDANCE_MONTH to "bad-value"))
        assertEquals(ParentUiState.AVAILABLE_MONTHS.last(), restoreSavedAttendanceMonth(invalidHandle))
    }

    @Test
    fun `selected child listener detaches at foreground cap and reattaches when reactivated`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        var attachCount = 0
        var detachCount = 0

        val fakeClient = object : FirestoreChildClient {
            override suspend fun fetchChildrenFromCache(guardianUid: String): SnapshotEvent =
                SnapshotEvent.Documents(emptyList(), isFromCache = true)

            override suspend fun fetchChildrenFromServer(guardianUid: String): SnapshotEvent =
                SnapshotEvent.Documents(
                    listOf(
                        SnapshotDocument(
                            id = "child-1",
                            path = "organisations/org1/childSummaries/child-1",
                            data = mapOf(
                                "schemaVersion" to 1,
                                "orgId" to "org1",
                                "childKey" to "child-1",
                                "childName" to "Aarav",
                                "status" to "ACTIVE",
                                "guardianUids" to listOf(guardianUid),
                                "classLabel" to "5",
                                "section" to "A",
                                "updatedAtMs" to 1_765_500_000_000L,
                            ),
                        ),
                    ),
                    isFromCache = false,
                )

            override fun attachChildDocumentListener(
                documentPath: String,
                onEvent: (SnapshotEvent) -> Unit,
            ): () -> Unit {
                attachCount += 1
                return { detachCount += 1 }
            }
        }

        val source = FirestoreParentDataSource(
            childClient = fakeClient,
            detachDelayMs = 0L,
            isDebugBuild = false,
            scope = scope,
            maxForegroundListenMs = 50L,
        )

        source.setDataScreenActive(true)
        source.setSelectedChildPath("organisations/org1/childSummaries/child-1")
        source.observeChildren("guardian-1").first()
        runCurrent()
        assertEquals(1, attachCount)
        assertEquals(0, detachCount)

        advanceTimeBy(60L)
        runCurrent()
        assertEquals(1, detachCount)
        assertEquals(0, source.readMeter.activeListeners)

        // Re-activating the data screen resets the cap and re-attaches cleanly
        source.setDataScreenActive(false)
        source.setDataScreenActive(true)
        runCurrent()
        assertEquals(2, attachCount)

        source.close()
    }

    @Test
    fun `ParentReadMeter tracks auxiliary bus lookup and link check reads and resets`() {
        val meter = ParentReadMeter(isDebugBuild = false)
        meter.onAuxiliaryServerRead(ParentReadMeter.ReadSourceArea.BUS_LIVE, 1)
        meter.onAuxiliaryServerRead(ParentReadMeter.ReadSourceArea.BUS_STATUS, 2)
        meter.onAuxiliaryServerRead(ParentReadMeter.ReadSourceArea.BUS_ROUTE, 1)
        meter.onAuxiliaryServerRead(ParentReadMeter.ReadSourceArea.SCHOOL_LOOKUP, 1)
        meter.onAuxiliaryServerRead(ParentReadMeter.ReadSourceArea.LINK_CHECK, 1)

        assertEquals(3, meter.busReads)
        assertEquals(1, meter.lookupReads)
        assertEquals(1, meter.linkCheckReads)
        assertEquals(5, meter.serverFetchCount)
        assertEquals(6, meter.serverDocsRead)

        meter.reset()
        assertEquals(0, meter.busReads)
        assertEquals(0, meter.lookupReads)
        assertEquals(0, meter.linkCheckReads)
        assertEquals(0, meter.serverFetchCount)
        assertEquals(0, meter.serverDocsRead)
    }

    @Test
    fun `removed bang-bang helpers behave safely for valid and invalid inputs`() {
        assertEquals("December 2026", ParentDisplayFormatters.formatMonthYear("2026-12", isHindi = false))
        assertEquals("2026-13", ParentDisplayFormatters.formatMonthYear("2026-13", isHindi = false))
        assertEquals("", ParentDisplayFormatters.formatMonthYear(null, isHindi = false))

        assertNull(BusRouteStop(stopId = "s1", name = "Gate", order = 1, scheduledTime = "08:00", lat = null, lng = 77.0).toLatLngOrNull())
        assertEquals(
            BusLatLng(28.6, 77.2),
            BusRouteStop(stopId = "s1", name = "Gate", order = 1, scheduledTime = "08:00", lat = 28.6, lng = 77.2).toLatLngOrNull(),
        )
        assertNull(
            BusLiveSnapshot(
                orgId = "org1",
                busKey = "b1",
                status = BusTripStatus.ACTIVE,
                shift = BusShift.MORNING,
                lat = Double.NaN,
                lng = 77.2,
            ).toLatLngOrNull(),
        )
        assertEquals(
            BusLatLng(28.6, 77.2),
            BusLiveSnapshot(
                orgId = "org1",
                busKey = "b1",
                status = BusTripStatus.ACTIVE,
                shift = BusShift.MORNING,
                lat = 28.6,
                lng = 77.2,
            ).toLatLngOrNull(),
        )
    }

    @Test
    fun `source hygiene checks zero bang-bang, limit 50, G rating, and single-language permission strings`() {
        val mainDir = locateFile("app/src/main", "src/main")
        val bangBangHits = mutableListOf<String>()
        mainDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                file.readLines().forEachIndexed { idx, line ->
                    val cleaned = line.replace("!!=", "")
                    if (cleaned.contains("!!")) {
                        bangBangHits += "${file.name}:${idx + 1}: $line"
                    }
                }
            }
        assertTrue("Unexpected !! operators in app/src/main:\n${bangBangHits.joinToString("\n")}", bangBangHits.isEmpty())

        val dataSourceText = locateFile(
            "app/src/main/java/com/example/parent/data/FirestoreParentDataSource.kt",
            "src/main/java/com/example/parent/data/FirestoreParentDataSource.kt",
        ).readText()
        assertTrue(dataSourceText.contains(".limit(MAX_CHILD_SUMMARIES_LIMIT.toLong())"))
        assertEquals(50, FirebaseChildSummaryClient.MAX_CHILD_SUMMARIES_LIMIT)
        assertEquals(30 * 60_000L, FirestoreParentDataSource.DEFAULT_MAX_FOREGROUND_LISTEN_MS)

        val checklist = locateFile("docs/RELEASE_CHECKLIST.md", "../docs/RELEASE_CHECKLIST.md").readText()
        assertTrue(checklist.contains("MAX_AD_CONTENT_RATING_G"))
        assertFalse(checklist.contains("MAX_AD_CONTENT_RATING_PG"))

        val hiStrings = parseStrings(locateFile("app/src/main/res/values/strings.xml", "src/main/res/values/strings.xml"))
        val enStrings = parseStrings(locateFile("app/src/main/res/values-en/strings.xml", "src/main/res/values-en/strings.xml"))
        assertEquals(hiStrings.keys, enStrings.keys)

        assertFalse(hiStrings["permission_denied_title"].orEmpty().contains("Account Not Linked"))
        assertFalse(hiStrings["permission_denied_body"].orEmpty().contains("Your account"))
        assertFalse(enStrings["permission_denied_title"].orEmpty().contains("अकाउंट"))
        assertFalse(enStrings["permission_denied_body"].orEmpty().contains("आपका"))
        assertEquals("Account Not Linked", enStrings["permission_denied_title"])
        assertEquals("अकाउंट जुड़ा नहीं है", hiStrings["permission_denied_title"])

        // Ensure ActiveFirestoreListenerRegistry leaves no stray hooks after detachAll
        var ran = false
        val unregister = ActiveFirestoreListenerRegistry.register { ran = true }
        assertTrue(ActiveFirestoreListenerRegistry.activeCount() >= 1)
        ActiveFirestoreListenerRegistry.detachAll()
        assertTrue(ran)
        unregister()
    }

    private fun parseStrings(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val out = linkedMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val node = nodes.item(i)
            val name = node.attributes?.getNamedItem("name")?.nodeValue ?: continue
            out[name] = node.textContent.orEmpty()
        }
        return out
    }

    private fun locateFile(primary: String, fallback: String): File {
        val p = File(primary)
        if (p.exists()) return p
        val f = File(fallback)
        if (f.exists()) return f
        throw IllegalStateException("File not found: $primary or $fallback")
    }

    private class RecordingAuthGateway(private val log: MutableList<String>) : AuthGateway {
        override fun isFirebaseConfigured(): Boolean = false
        override fun resolveWebClientId(): String = ""
        override fun currentSignedInUser(): AuthUser? = null
        override suspend fun signInWithGoogle(activityContext: Context): SignInResult = SignInResult.NotConfigured
        override suspend fun signOut() {
            log += "auth_sign_out"
        }
        override suspend fun deleteCurrentUser(): AuthDeleteResult = AuthDeleteResult.Success
        override suspend fun reauthenticateWithGoogle(activityContext: Context): SignInResult = SignInResult.NotConfigured
    }

    private class RecordingPreferences(private val log: MutableList<String>) : ParentPreferences {
        override val languageFlow: Flow<AppLanguage> = MutableStateFlow(AppLanguage.ENGLISH)
        override val themeModeFlow: Flow<ThemeMode> = MutableStateFlow(ThemeMode.SYSTEM)
        override val selectedChildIdFlow: Flow<String?> = MutableStateFlow(null)
        override suspend fun setLanguage(language: AppLanguage) {}
        override suspend fun setThemeMode(mode: ThemeMode) {}
        override suspend fun setSelectedChildId(childId: String) {}
        override suspend fun clearSelectedChildId() {
            log += "clear_selected_child"
        }
        override suspend fun clearAllPreferences() {
            log += "clear_all_prefs"
        }
    }
}
