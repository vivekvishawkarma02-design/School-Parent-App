package com.example.parent

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.parent.bus.BusBoardingStatus
import com.example.parent.bus.BusDiagnosticsStore
import com.example.parent.bus.BusLiveDocEvent
import com.example.parent.bus.BusLiveDocSource
import com.example.parent.bus.BusLiveSnapshot
import com.example.parent.bus.BusRoute
import com.example.parent.bus.BusRouteDocFetchResult
import com.example.parent.bus.BusRouteDocSource
import com.example.parent.bus.BusRouteStop
import com.example.parent.bus.BusShift
import com.example.parent.bus.BusTrackingEngine
import com.example.parent.bus.BusTripStatus
import com.example.parent.bus.ChildBusStatus
import com.example.parent.bus.ChildBusStatusDocSource
import com.example.parent.bus.ChildBusStatusFetchResult
import com.example.parent.bus.ChildBusStatusReader
import com.example.parent.bus.ParentBusConfig
import com.example.parent.data.CachedBusRouteRecord
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.NoticeUnreadStore
import com.example.parent.data.ParentPreferences
import com.example.parent.data.PreferencesRepository
import com.example.parent.model.AppLanguage
import com.example.parent.model.ThemeMode
import com.example.parent.model.TransportInfo
import com.example.parent.ui.state.BusTrackingController
import com.example.parent.ui.state.BusTrackingUiState
import java.io.File
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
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
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ParentSessionCacheCleanupTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var app: Application

    private fun istMs(y: Int, m: Int, d: Int, h: Int, min: Int): Long =
        ZonedDateTime.of(y, m, d, h, min, 0, 0, BusTrackingEngine.IST_ZONE)
            .toInstant()
            .toEpochMilli()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        app = ApplicationProvider.getApplicationContext()
        BusDiagnosticsStore.reset()
    }

    @After
    fun tearDown() {
        BusDiagnosticsStore.reset()
        Dispatchers.resetMain()
    }

    private fun createTempPrefs(scope: CoroutineScope): PreferencesRepository {
        val file = File(tempFolder.newFolder(), "parent_session_cleanup_test.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { file },
        )
        return PreferencesRepository(dataStore)
    }

    private class NoopPreferences : ParentPreferences {
        override val languageFlow: Flow<AppLanguage> = MutableStateFlow(AppLanguage.ENGLISH)
        override val themeModeFlow: Flow<ThemeMode> = MutableStateFlow(ThemeMode.SYSTEM)
        override val selectedChildIdFlow: Flow<String?> = MutableStateFlow(null)
        override suspend fun setLanguage(language: AppLanguage) {}
        override suspend fun setThemeMode(mode: ThemeMode) {}
        override suspend fun setSelectedChildId(childId: String) {}
    }

    @Test
    fun `ChildBusStatusReader clearCache clears coalesce and legacy cooldown entries`() = runTest(testDispatcher) {
        val nowMs = istMs(2026, 12, 14, 8, 15)
        val calls = mutableListOf<String>()
        val source = object : ChildBusStatusDocSource {
            override suspend fun getStatusDocument(
                orgId: String,
                docId: String,
                dateKeyIst: String,
            ): ChildBusStatusFetchResult {
                calls += docId
                return if (docId.endsWith("_M") || docId.endsWith("_E")) {
                    ChildBusStatusFetchResult.Success(
                        status = ChildBusStatus(dateKeyIst = dateKeyIst, status = BusBoardingStatus.WAITING),
                        exists = false,
                    )
                } else {
                    ChildBusStatusFetchResult.Success(
                        status = ChildBusStatus(dateKeyIst = dateKeyIst, status = BusBoardingStatus.BOARDED),
                        exists = true,
                    )
                }
            }
        }
        val reader = ChildBusStatusReader(docSource = source, nowProvider = { nowMs })

        val first = reader.getTodayStatus(
            orgId = "org_1",
            childKey = "child_1",
            isOnline = true,
            transportShift = BusShift.MORNING,
            contractV11Enabled = true,
        )
        assertTrue(first.fetchedFromNetwork)
        val callsAfterFirst = calls.size
        assertTrue(calls.any { it == "child_1_20261214" })

        val coalesced = reader.getTodayStatus(
            orgId = "org_1",
            childKey = "child_1",
            isOnline = true,
            transportShift = BusShift.MORNING,
            contractV11Enabled = true,
        )
        assertTrue(coalesced.coalesced)
        assertEquals(callsAfterFirst, calls.size)

        reader.clearCache()
        calls.clear()

        val afterClear = reader.getTodayStatus(
            orgId = "org_1",
            childKey = "child_1",
            isOnline = true,
            transportShift = BusShift.MORNING,
            contractV11Enabled = true,
        )
        assertTrue(afterClear.fetchedFromNetwork)
        assertFalse(afterClear.coalesced)
        assertTrue("Legacy fallback must run again after clearCache()", calls.any { it == "child_1_20261214" })
    }

    @Test
    fun `PreferencesRepository clearHomeworkTokensForChild removes only target child tokens`() = runBlocking {
        val dsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val repo = createTempPrefs(dsScope)
            repo.setHomeworkDone("child_a", "hw_1", true)
            repo.setHomeworkDone("child_a", "hw_2", true)
            repo.setHomeworkDone("child_b", "hw_1", true)

            repo.clearHomeworkTokensForChild("child_a")
            repo.clearHomeworkTokensForChild("   ")

            val tokens = repo.completedHomeworkTokensFlow.first()
            assertTrue(PreferencesRepository.extractEntryIdsForChild(tokens, "child_a").isEmpty())
            assertEquals(setOf("hw_1"), PreferencesRepository.extractEntryIdsForChild(tokens, "child_b"))
        } finally {
            dsScope.cancel()
        }
    }

    @Test
    fun `PreferencesRepository clearCachedBusRoute removes only target org and bus route`() = runBlocking {
        val dsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val repo = createTempPrefs(dsScope)
            val rec = CachedBusRouteRecord(
                routeJson = """{"busNumber":"UP32-1"}""",
                updatedAtMs = 1_000L,
                fetchedAtMs = 2_000L,
            )
            repo.saveCachedBusRoute("org_1", "bus_a", rec)
            repo.saveCachedBusRoute("org_1", "bus_b", rec)
            repo.saveCachedBusRoute("org_2", "bus_a", rec)

            repo.clearCachedBusRoute("org_1", "bus_a")
            repo.clearCachedBusRoute(" ", "bus_b")

            assertNull(repo.getCachedBusRoute("org_1", "bus_a"))
            assertNotNull(repo.getCachedBusRoute("org_1", "bus_b"))
            assertNotNull(repo.getCachedBusRoute("org_2", "bus_a"))
        } finally {
            dsScope.cancel()
        }
    }

    @Test
    fun `NoticeUnreadStore clearChild clears notice and diary buckets only for target uid and child`() {
        val prefs = app.getSharedPreferences("test_notice_unread_clear_child", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val store = NoticeUnreadStore(prefs)

        store.markRead("uid_1", "child_a", "n_1")
        store.markDiaryRead("uid_1", "child_a", "d_1")
        store.markRead("uid_1", "child_b", "n_2")
        store.markDiaryRead("uid_1", "child_b", "d_2")
        store.markRead("uid_2", "child_a", "n_3")
        store.markDiaryRead("uid_2", "child_a", "d_3")
        val revBefore = store.revision.value

        store.clearChild("uid_1", "   ")
        assertEquals(revBefore, store.revision.value)

        store.clearChild("uid_1", "child_a")
        assertTrue(store.revision.value > revBefore)
        assertTrue(store.readIds("uid_1", "child_a").isEmpty())
        assertTrue(store.readDiaryIds("uid_1", "child_a").isEmpty())
        assertEquals(setOf("n_2"), store.readIds("uid_1", "child_b"))
        assertEquals(setOf("d_2"), store.readDiaryIds("uid_1", "child_b"))
        assertEquals(setOf("n_3"), store.readIds("uid_2", "child_a"))
        assertEquals(setOf("d_3"), store.readDiaryIds("uid_2", "child_a"))
    }

    @Test
    fun `BusTrackingController clearSessionCaches stops listener and resets caches, uiState, and diagnostics`() = runTest(testDispatcher) {
        val nowMs = istMs(2026, 12, 14, 8, 15)
        var detachCalls = 0
        var liveCallback: ((BusLiveDocEvent) -> Unit)? = null
        var statusFetchCount = 0

        val liveSource = object : BusLiveDocSource {
            override fun listenDocument(
                orgId: String,
                busKey: String,
                onEvent: (BusLiveDocEvent) -> Unit,
            ): () -> Unit {
                liveCallback = onEvent
                return { detachCalls += 1 }
            }
        }
        val statusSource = object : ChildBusStatusDocSource {
            override suspend fun getStatusDocument(
                orgId: String,
                docId: String,
                dateKeyIst: String,
            ): ChildBusStatusFetchResult {
                statusFetchCount += 1
                return ChildBusStatusFetchResult.Success(
                    ChildBusStatus(dateKeyIst = dateKeyIst, status = BusBoardingStatus.BOARDED),
                    exists = true,
                )
            }
        }
        val routeSource = object : BusRouteDocSource {
            override suspend fun getRouteDocument(orgId: String, busKey: String): BusRouteDocFetchResult =
                BusRouteDocFetchResult.Success(
                    BusRoute(
                        orgId = orgId,
                        busKey = busKey,
                        busName = "Route 1",
                        busNumber = "UP32-AB-1234",
                        morningStops = listOf(BusRouteStop(1, "s1", "Main Gate", "07:30", 26.8, 80.9)),
                        updatedAtMs = nowMs - 5_000L,
                    ),
                )
        }

        val configFlow = MutableStateFlow(ParentBusConfig(busLiveEnabledParent = true))
        val foregroundFlow = MutableStateFlow(true)
        val controller = BusTrackingController(
            busLiveDocSource = liveSource,
            childBusStatusDocSource = statusSource,
            busRouteDocSource = routeSource,
            preferences = NoopPreferences(),
            scope = backgroundScope,
            configFlow = configFlow,
            foregroundFlow = foregroundFlow,
            nowProvider = { nowMs },
        )

        val baseChild = FakeParentDataSource().children().first()
        val childWithBus = baseChild.copy(
            child = baseChild.child.copy(
                orgId = "org_1",
                transport = TransportInfo(
                    busKey = "bus_1",
                    stopName = "Main Gate",
                    shift = "MORNING",
                ),
            ),
        )

        controller.updateEnvironment(
            selectedChild = childWithBus,
            isOnline = true,
            isDemoSession = false,
            isUsingFirestore = true,
            isUnlocked = true,
            isHomeVisible = true,
            isBusScreenVisible = true,
        )
        runCurrent()
        liveCallback?.invoke(
            BusLiveDocEvent.Data(
                BusLiveSnapshot(
                    orgId = "org_1",
                    busKey = "bus_1",
                    status = BusTripStatus.ACTIVE,
                    shift = BusShift.MORNING,
                    lat = 26.81,
                    lng = 80.91,
                    updatedAtMs = nowMs - 2_000L,
                ),
            ),
        )
        runCurrent()
        assertEquals(1, statusFetchCount)
        assertEquals("bus_1", controller.uiState.value.busKey)
        assertEquals("us_1", BusDiagnosticsStore.snapshot.value.busKeyTail)

        controller.clearSessionCaches()
        runCurrent()

        assertTrue("Active live listener must be detached", detachCalls >= 1)
        assertEquals(BusTrackingUiState(), controller.uiState.value)
        assertEquals("----", BusDiagnosticsStore.snapshot.value.busKeyTail)
        assertEquals("----", BusDiagnosticsStore.snapshot.value.childKeyTail)

        // Subsequent refresh after clearSessionCaches must hit network again (ChildBusStatusReader cache cleared)
        controller.updateEnvironment(
            selectedChild = childWithBus,
            isOnline = true,
            isDemoSession = false,
            isUsingFirestore = true,
            isUnlocked = true,
            isHomeVisible = true,
            isBusScreenVisible = true,
        )
        runCurrent()
        assertTrue("Expected ChildBusStatusReader fetch after clearSessionCaches()", statusFetchCount >= 2)
        controller.stopAll()
    }
}
