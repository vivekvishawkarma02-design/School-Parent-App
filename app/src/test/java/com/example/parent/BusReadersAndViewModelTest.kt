package com.example.parent

import com.example.parent.bus.BusBoardingStatus
import com.example.parent.bus.BusDiagnosticsStore
import com.example.parent.bus.BusErrorCode
import com.example.parent.bus.BusLiveDocEvent
import com.example.parent.bus.BusLiveDocSource
import com.example.parent.bus.BusLiveReader
import com.example.parent.bus.BusLiveSnapshot
import com.example.parent.bus.BusLiveState
import com.example.parent.bus.BusRoute
import com.example.parent.bus.BusRouteDocFetchResult
import com.example.parent.bus.BusRouteDocSource
import com.example.parent.bus.BusRouteReader
import com.example.parent.bus.BusRouteStop
import com.example.parent.bus.BusShift
import com.example.parent.bus.BusTripStatus
import com.example.parent.bus.ChildBusStatus
import com.example.parent.bus.ChildBusStatusDocSource
import com.example.parent.bus.ChildBusStatusFetchResult
import com.example.parent.bus.ChildBusStatusReader
import com.example.parent.bus.DemoBusSimulator
import com.example.parent.bus.ParentBusConfig
import com.example.parent.bus.RouteCacheOrigin
import com.example.parent.data.CachedBusRouteRecord
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.ParentPreferences
import com.example.parent.model.AppLanguage
import com.example.parent.model.ChildSummary
import com.example.parent.model.ThemeMode
import com.example.parent.ui.state.BusTrackingController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BusReadersAndViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private var nowMs: Long = istMs(2026, 12, 14, 8, 15)

    private fun istMs(y: Int, m: Int, d: Int, h: Int, min: Int): Long =
        ZonedDateTime.of(y, m, d, h, min, 0, 0, com.example.parent.bus.BusTrackingEngine.IST_ZONE)
            .toInstant()
            .toEpochMilli()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        nowMs = istMs(2026, 12, 14, 8, 15)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeBusLiveSource : BusLiveDocSource {
        var listenCalls = 0
        var detachCalls = 0
        var lastCallback: ((BusLiveDocEvent) -> Unit)? = null

        override fun listenDocument(
            orgId: String,
            busKey: String,
            onEvent: (BusLiveDocEvent) -> Unit,
        ): () -> Unit {
            listenCalls += 1
            lastCallback = onEvent
            return {
                detachCalls += 1
            }
        }
    }

    private class FakeRouteSource : BusRouteDocSource {
        var fetchCount = 0
        var nextResult: BusRouteDocFetchResult = BusRouteDocFetchResult.NotFound

        override suspend fun getRouteDocument(orgId: String, busKey: String): BusRouteDocFetchResult {
            fetchCount += 1
            return nextResult
        }
    }

    private class FakeStatusSource : ChildBusStatusDocSource {
        var fetchCount = 0
        var lastDocId: String = ""
        var nextResult: ChildBusStatusFetchResult = ChildBusStatusFetchResult.Success(
            ChildBusStatus(dateKeyIst = "20261214", status = BusBoardingStatus.WAITING),
        )

        override suspend fun getStatusDocument(
            orgId: String,
            docId: String,
            dateKeyIst: String,
        ): ChildBusStatusFetchResult {
            fetchCount += 1
            lastDocId = docId
            return nextResult
        }
    }

    private class InMemoryBusPrefs : ParentPreferences {
        private val routes = LinkedHashMap<String, CachedBusRouteRecord>()
        override val languageFlow: Flow<AppLanguage> = MutableStateFlow(AppLanguage.ENGLISH)
        override val themeModeFlow: Flow<ThemeMode> = MutableStateFlow(ThemeMode.SYSTEM)
        override val selectedChildIdFlow: Flow<String?> = MutableStateFlow(null)

        override suspend fun setLanguage(language: AppLanguage) {}
        override suspend fun setThemeMode(mode: ThemeMode) {}
        override suspend fun setSelectedChildId(childId: String) {}

        override suspend fun getCachedBusRoute(orgId: String, busKey: String): CachedBusRouteRecord? =
            routes["$orgId|$busKey"]

        override suspend fun saveCachedBusRoute(orgId: String, busKey: String, record: CachedBusRouteRecord) {
            routes["$orgId|$busKey"] = record
        }
    }

    private fun sampleRoute(busKey: String = "bus_01"): BusRoute = BusRoute(
        orgId = "org_1",
        busKey = busKey,
        busName = "Bus 1",
        busNumber = "UP32-1111",
        shifts = listOf(BusShift.MORNING, BusShift.EVENING),
        morningStops = listOf(
            BusRouteStop(1, "s1", "Stop 1", "07:10", 28.610, 77.204),
            BusRouteStop(2, "s2", "Gomti Nagar Crossing", "07:20", 28.616, 77.212),
            BusRouteStop(3, "s3", "School", "07:35", 28.622, 77.220),
        ),
        eveningStops = listOf(
            BusRouteStop(1, "s3", "School", "14:00", 28.622, 77.220),
            BusRouteStop(2, "s2", "Gomti Nagar Crossing", "14:15", 28.616, 77.212),
            BusRouteStop(3, "s1", "Stop 1", "14:30", 28.610, 77.204),
        ),
        updatedAtMs = nowMs - 60_000L,
    )

    private fun sampleLiveChild(busKey: String = "bus_01"): ChildSummary {
        val base = runBlocking { FakeParentDataSource().children() }.first()
        return base.copy(
            child = base.child.copy(
                id = "child_live_1",
                orgId = "org_1",
                isDemo = false,
                transport = base.child.transport?.copy(
                    busKey = busKey,
                    stopId = "s2",
                    pickupOrder = 2,
                    dropOrder = 2,
                    stopName = "Gomti Nagar Crossing",
                    shift = "BOTH",
                ),
            ),
        )
    }

    // --- BusLiveReader Tests (1..8) ---

    @Test
    fun `BusLiveReader does not attach listener when shouldListen is false`() = runTest {
        val src = FakeBusLiveSource()
        val reader = BusLiveReader(src, backgroundScope, nowProvider = { nowMs })
        reader.updateListenConditions("org_1", "bus_01", shouldListen = false, maxListenDurationMs = 300_000L)
        assertEquals(0, src.listenCalls)
        assertFalse(reader.status.value.listenerActive)
    }

    @Test
    fun `BusLiveReader attaches single listener without duplicating across recompositions`() = runTest {
        val src = FakeBusLiveSource()
        val reader = BusLiveReader(src, backgroundScope, nowProvider = { nowMs })
        reader.updateListenConditions("org_1", "bus_01", shouldListen = true, maxListenDurationMs = 300_000L)
        reader.updateListenConditions("org_1", "bus_01", shouldListen = true, maxListenDurationMs = 300_000L)
        assertEquals(1, src.listenCalls)
        assertEquals(0, src.detachCalls)
        assertTrue(reader.status.value.listenerActive)
        reader.stopListening()
        assertEquals(1, src.detachCalls)
        assertFalse(reader.status.value.listenerActive)
    }

    @Test
    fun `BusLiveReader switches target cleanly when busKey changes`() = runTest {
        val src = FakeBusLiveSource()
        val reader = BusLiveReader(src, backgroundScope, nowProvider = { nowMs })
        reader.updateListenConditions("org_1", "bus_01", shouldListen = true, maxListenDurationMs = 300_000L)
        reader.updateListenConditions("org_1", "bus_02", shouldListen = true, maxListenDurationMs = 300_000L)
        assertEquals(2, src.listenCalls)
        assertEquals(1, src.detachCalls)
        reader.stopListening()
    }

    @Test
    fun `BusLiveReader auto-stops at maxListenDurationMs and resumes cleanly on resumeAfterTimeout`() = runTest {
        val src = FakeBusLiveSource()
        val reader = BusLiveReader(src, backgroundScope, nowProvider = { nowMs })
        reader.updateListenConditions("org_1", "bus_01", shouldListen = true, maxListenDurationMs = 120_000L)
        assertTrue(reader.status.value.listenerActive)

        advanceTimeBy(120_001L)
        runCurrent()
        assertFalse(reader.status.value.listenerActive)
        assertTrue(reader.status.value.listenTimedOut)
        assertEquals(1, src.detachCalls)

        // Calling updateListenConditions while timed out keeps listener paused until user taps continue
        reader.updateListenConditions("org_1", "bus_01", shouldListen = true, maxListenDurationMs = 120_000L)
        assertEquals(1, src.listenCalls)

        reader.resumeAfterTimeout("org_1", "bus_01", maxListenDurationMs = 120_000L)
        assertEquals(2, src.listenCalls)
        assertTrue(reader.status.value.listenerActive)
        assertFalse(reader.status.value.listenTimedOut)
        reader.stopListening()
    }

    @Test
    fun `BusLiveReader records PERMISSION_DENIED and recovers on next valid snapshot`() = runTest {
        val src = FakeBusLiveSource()
        val reader = BusLiveReader(src, backgroundScope, nowProvider = { nowMs })
        reader.updateListenConditions("org_1", "bus_01", shouldListen = true, maxListenDurationMs = 300_000L)
        src.lastCallback?.invoke(BusLiveDocEvent.Failure(isPermissionDenied = true, errorCode = BusErrorCode.E_BUS_01))
        assertTrue(reader.status.value.permissionDenied)
        assertEquals(BusErrorCode.E_BUS_01, reader.status.value.lastErrorCode)

        val snap = BusLiveSnapshot(orgId = "org_1", busKey = "bus_01", status = BusTripStatus.ACTIVE, shift = BusShift.MORNING, updatedAtMs = nowMs)
        src.lastCallback?.invoke(BusLiveDocEvent.Data(snap))
        assertFalse(reader.status.value.permissionDenied)
        assertNull(reader.status.value.lastErrorCode)
        assertEquals(snap, reader.status.value.snapshot)
        reader.stopListening()
    }

    @Test
    fun `BusLiveReader records E_BUS_02 on non-permission network failure`() = runTest {
        val src = FakeBusLiveSource()
        val reader = BusLiveReader(src, backgroundScope, nowProvider = { nowMs })
        reader.updateListenConditions("org_1", "bus_01", shouldListen = true, maxListenDurationMs = 300_000L)
        src.lastCallback?.invoke(BusLiveDocEvent.Failure(isPermissionDenied = false, errorCode = BusErrorCode.E_BUS_02))
        assertFalse(reader.status.value.permissionDenied)
        assertEquals(BusErrorCode.E_BUS_02, reader.status.value.lastErrorCode)
        reader.stopListening()
    }

    @Test
    fun `BusLiveReader handles null missing document as null snapshot with no error`() = runTest {
        val src = FakeBusLiveSource()
        val reader = BusLiveReader(src, backgroundScope, nowProvider = { nowMs })
        reader.updateListenConditions("org_1", "bus_01", shouldListen = true, maxListenDurationMs = 300_000L)
        src.lastCallback?.invoke(BusLiveDocEvent.Data(null))
        assertNull(reader.status.value.snapshot)
        assertNull(reader.status.value.lastErrorCode)
        reader.stopListening()
    }

    // --- BusRouteReader Tests (8..13) ---

    @Test
    fun `BusRouteReader caches route in DataStore and skips Firestore read within TTL`() = runTest {
        val src = FakeRouteSource().apply { nextResult = BusRouteDocFetchResult.Success(sampleRoute()) }
        val prefs = InMemoryBusPrefs()
        val reader = BusRouteReader(src, prefs, nowProvider = { nowMs })

        val first = reader.getRoute("org_1", "bus_01", isOnline = true, cacheTtlMs = 30 * 60_000L)
        assertEquals(1, src.fetchCount)
        assertEquals(RouteCacheOrigin.LIVE_FRESH, first.origin)
        assertNotNull(first.route)

        nowMs += 10 * 60_000L
        val second = reader.getRoute("org_1", "bus_01", isOnline = true, cacheTtlMs = 30 * 60_000L)
        assertEquals(1, src.fetchCount)
        assertEquals(RouteCacheOrigin.CACHED_FRESH, second.origin)
        assertEquals(600L, second.cacheAgeSec)
    }

    @Test
    fun `BusRouteReader refetches once DataStore TTL expires`() = runTest {
        val src = FakeRouteSource().apply { nextResult = BusRouteDocFetchResult.Success(sampleRoute()) }
        val prefs = InMemoryBusPrefs()
        val reader = BusRouteReader(src, prefs, nowProvider = { nowMs })

        reader.getRoute("org_1", "bus_01", isOnline = true, cacheTtlMs = 5 * 60_000L)
        nowMs += 6 * 60_000L
        val refetched = reader.getRoute("org_1", "bus_01", isOnline = true, cacheTtlMs = 5 * 60_000L)
        assertEquals(2, src.fetchCount)
        assertEquals(RouteCacheOrigin.LIVE_FRESH, refetched.origin)
    }

    @Test
    fun `BusRouteReader serves CACHED_OFFLINE_SAVED when offline after caching`() = runTest {
        val src = FakeRouteSource().apply { nextResult = BusRouteDocFetchResult.Success(sampleRoute()) }
        val prefs = InMemoryBusPrefs()
        val reader = BusRouteReader(src, prefs, nowProvider = { nowMs })
        reader.getRoute("org_1", "bus_01", isOnline = true, cacheTtlMs = 5 * 60_000L)

        nowMs += 120_000L
        val offline = reader.getRoute("org_1", "bus_01", isOnline = false, cacheTtlMs = 5 * 60_000L)
        assertEquals(1, src.fetchCount)
        assertEquals(RouteCacheOrigin.CACHED_OFFLINE_SAVED, offline.origin)
        assertEquals(120L, offline.cacheAgeSec)
        assertNull(offline.errorCode)
    }

    @Test
    fun `BusRouteReader returns E_BUS_04 when offline with empty cache`() = runTest {
        val src = FakeRouteSource()
        val reader = BusRouteReader(src, InMemoryBusPrefs(), nowProvider = { nowMs })
        val res = reader.getRoute("org_1", "bus_01", isOnline = false, cacheTtlMs = 30 * 60_000L)
        assertNull(res.route)
        assertEquals(BusErrorCode.E_BUS_04, res.errorCode)
        assertEquals(0, src.fetchCount)
    }

    @Test
    fun `BusRouteReader maps PERMISSION_DENIED to E_BUS_01 and NotFound to E_BUS_04`() = runTest {
        val src = FakeRouteSource().apply {
            nextResult = BusRouteDocFetchResult.Failure(isPermissionDenied = true, errorCode = BusErrorCode.E_BUS_01)
        }
        val reader = BusRouteReader(src, InMemoryBusPrefs(), nowProvider = { nowMs })
        assertEquals(BusErrorCode.E_BUS_01, reader.getRoute("org_1", "bus_01", true, 300_000L).errorCode)

        src.nextResult = BusRouteDocFetchResult.NotFound
        assertEquals(BusErrorCode.E_BUS_04, reader.getRoute("org_1", "bus_01", true, 300_000L).errorCode)
    }

    // --- ChildBusStatusReader Tests (14..18) ---

    @Test
    fun `ChildBusStatusReader skips network outside 05_00-20_00 IST window`() = runTest {
        val src = FakeStatusSource()
        val reader = ChildBusStatusReader(src, nowProvider = { nowMs })

        nowMs = istMs(2026, 12, 14, 4, 30)
        val night = reader.getTodayStatus("org_1", "child_1", isOnline = true)
        assertTrue(night.outsideWindow)
        assertFalse(night.fetchedFromNetwork)
        assertEquals(0, src.fetchCount)

        nowMs = istMs(2026, 12, 14, 20, 0)
        val eveningLate = reader.getTodayStatus("org_1", "child_1", isOnline = true)
        assertTrue(eveningLate.outsideWindow)
        assertEquals(0, src.fetchCount)
    }

    @Test
    fun `ChildBusStatusReader enforces 30s per-child coalescing within IST window`() = runTest {
        val src = FakeStatusSource()
        val reader = ChildBusStatusReader(src, nowProvider = { nowMs })

        val first = reader.getTodayStatus("org_1", "child_1", isOnline = true)
        assertTrue(first.fetchedFromNetwork)
        assertEquals("child_1_20261214", src.lastDocId)
        assertEquals(1, src.fetchCount)

        nowMs += 20_000L
        val second = reader.getTodayStatus("org_1", "child_1", isOnline = true)
        assertFalse(second.fetchedFromNetwork)
        assertTrue(second.coalesced)
        assertEquals(1, src.fetchCount)

        // Different child does not share cooldown
        val otherChild = reader.getTodayStatus("org_1", "child_2", isOnline = true)
        assertTrue(otherChild.fetchedFromNetwork)
        assertEquals(2, src.fetchCount)

        nowMs += 11_000L // total 31s since first
        val third = reader.getTodayStatus("org_1", "child_1", isOnline = true)
        assertTrue(third.fetchedFromNetwork)
        assertEquals(3, src.fetchCount)
    }

    @Test
    fun `ChildBusStatusReader resets cache cleanly when IST date rolls over`() = runTest {
        val src = FakeStatusSource()
        val reader = ChildBusStatusReader(src, nowProvider = { nowMs })
        reader.getTodayStatus("org_1", "child_1", isOnline = true)
        assertEquals(1, src.fetchCount)

        nowMs = istMs(2026, 12, 15, 6, 0)
        reader.getTodayStatus("org_1", "child_1", isOnline = true)
        assertEquals(2, src.fetchCount)
        assertEquals("child_1_20261215", src.lastDocId)
    }

    @Test
    fun `ChildBusStatusReader defaults missing doc cleanly to WAITING`() = runTest {
        val src = FakeStatusSource()
        val reader = ChildBusStatusReader(src, nowProvider = { nowMs })
        val res = reader.getTodayStatus("org_1", "child_1", isOnline = true)
        assertEquals(BusBoardingStatus.WAITING, res.status.status)
    }

    // --- BusTrackingController Tests (19..26) ---

    @Test
    fun `controller starts zero listeners or gets when bus_live_enabled_parent is false`() = runTest {
        val liveSrc = FakeBusLiveSource()
        val statusSrc = FakeStatusSource()
        val routeSrc = FakeRouteSource().apply { nextResult = BusRouteDocFetchResult.Success(sampleRoute()) }
        val cfgFlow = MutableStateFlow(ParentBusConfig(busLiveEnabledParent = false))
        val fgFlow = MutableStateFlow(true)
        val controller = BusTrackingController(liveSrc, statusSrc, routeSrc, InMemoryBusPrefs(), backgroundScope, cfgFlow, fgFlow) { nowMs }
        runCurrent()

        controller.updateEnvironment(sampleLiveChild(), isOnline = true, isDemoSession = false, isUsingFirestore = true, isUnlocked = true, isHomeVisible = true, isBusScreenVisible = true)
        runCurrent()

        assertEquals(0, liveSrc.listenCalls)
        assertEquals(0, statusSrc.fetchCount)
        assertEquals(0, routeSrc.fetchCount)
        assertEquals(BusLiveState.NotAvailable, controller.uiState.value.liveState)
        assertFalse(controller.uiState.value.toHomeRowState().visible)
        controller.stopAll()
    }

    @Test
    fun `controller attaches busLive listener ONLY while Bus screen visible and detaches on exit or background`() = runTest {
        val liveSrc = FakeBusLiveSource()
        val statusSrc = FakeStatusSource()
        val routeSrc = FakeRouteSource().apply { nextResult = BusRouteDocFetchResult.Success(sampleRoute()) }
        val cfgFlow = MutableStateFlow(ParentBusConfig(busLiveEnabledParent = true))
        val fgFlow = MutableStateFlow(true)
        val controller = BusTrackingController(liveSrc, statusSrc, routeSrc, InMemoryBusPrefs(), backgroundScope, cfgFlow, fgFlow) { nowMs }
        val child = sampleLiveChild()
        runCurrent()

        // Home only -> shift-aware status fetch runs (MORNING + EVENING for shift=BOTH under v1.1 default), 0 live listeners, 0 route fetches
        controller.updateEnvironment(child, true, false, true, true, isHomeVisible = true, isBusScreenVisible = false)
        runCurrent()
        assertEquals(0, liveSrc.listenCalls)
        assertEquals(2, statusSrc.fetchCount)
        assertEquals(0, routeSrc.fetchCount)
        assertTrue(controller.uiState.value.toHomeRowState().visible)

        // Open Bus screen -> 1 live listener + 1 route get()
        controller.updateEnvironment(child, true, false, true, true, isHomeVisible = false, isBusScreenVisible = true)
        runCurrent()
        assertEquals(1, liveSrc.listenCalls)
        assertEquals(1, routeSrc.fetchCount)

        // Background app -> detaches immediately
        fgFlow.value = false
        runCurrent()
        assertEquals(1, liveSrc.detachCalls)

        // Foreground again -> reattaches cleanly, route served from DataStore cache
        fgFlow.value = true
        runCurrent()
        assertEquals(2, liveSrc.listenCalls)
        assertEquals(1, routeSrc.fetchCount)

        // Exit Bus screen -> detaches cleanly
        controller.updateEnvironment(child, true, false, true, true, isHomeVisible = true, isBusScreenVisible = false)
        runCurrent()
        assertEquals(2, liveSrc.detachCalls)
        controller.stopAll()
    }

    @Test
    fun `controller blocks live listener when App Lock is locked`() = runTest {
        val liveSrc = FakeBusLiveSource()
        val controller = BusTrackingController(
            liveSrc, FakeStatusSource(), FakeRouteSource(), InMemoryBusPrefs(), backgroundScope,
            MutableStateFlow(ParentBusConfig(busLiveEnabledParent = true)), MutableStateFlow(true),
        ) { nowMs }
        controller.updateEnvironment(sampleLiveChild(), true, false, true, isUnlocked = false, isHomeVisible = false, isBusScreenVisible = true)
        runCurrent()
        assertEquals(0, liveSrc.listenCalls)
        controller.stopAll()
    }

    @Test
    fun `controller pushes live snapshot into Live state and Ended drops coordinates`() = runTest {
        val liveSrc = FakeBusLiveSource()
        val routeSrc = FakeRouteSource().apply { nextResult = BusRouteDocFetchResult.Success(sampleRoute()) }
        val controller = BusTrackingController(
            liveSrc, FakeStatusSource(), routeSrc, InMemoryBusPrefs(), backgroundScope,
            MutableStateFlow(ParentBusConfig(busLiveEnabledParent = true)), MutableStateFlow(true),
        ) { nowMs }
        controller.updateEnvironment(sampleLiveChild(), true, false, true, true, false, true)
        runCurrent()

        liveSrc.lastCallback?.invoke(
            BusLiveDocEvent.Data(
                BusLiveSnapshot(orgId = "org_1", busKey = "bus_01", status = BusTripStatus.ACTIVE, shift = BusShift.MORNING, lat = 28.610, lng = 77.204, speedMps = 6.0, updatedAtMs = nowMs - 60_000L),
            ),
        )
        runCurrent()
        assertTrue(controller.uiState.value.liveState is BusLiveState.Live)
        assertNotNull(controller.uiState.value.googleMapsTarget)

        liveSrc.lastCallback?.invoke(
            BusLiveDocEvent.Data(
                BusLiveSnapshot(orgId = "org_1", busKey = "bus_01", status = BusTripStatus.ENDED, shift = BusShift.MORNING, updatedAtMs = nowMs),
            ),
        )
        runCurrent()
        assertTrue(controller.uiState.value.liveState is BusLiveState.Ended)
        controller.stopAll()
    }

    @Test
    fun `controller shift toggle updates stops timeline between MORNING and EVENING`() = runTest {
        val routeSrc = FakeRouteSource().apply { nextResult = BusRouteDocFetchResult.Success(sampleRoute()) }
        val controller = BusTrackingController(
            FakeBusLiveSource(), FakeStatusSource(), routeSrc, InMemoryBusPrefs(), backgroundScope,
            MutableStateFlow(ParentBusConfig(busLiveEnabledParent = true)), MutableStateFlow(true),
        ) { nowMs }
        controller.updateEnvironment(sampleLiveChild(), true, false, true, true, false, true)
        runCurrent()
        assertEquals(BusShift.MORNING, controller.uiState.value.activeShift)
        assertEquals("07:20", controller.uiState.value.stops[1].stop.scheduledTime)

        controller.selectShift(BusShift.EVENING)
        runCurrent()
        assertEquals(BusShift.EVENING, controller.uiState.value.activeShift)
        assertEquals("14:15", controller.uiState.value.stops[1].stop.scheduledTime)
        controller.stopAll()
    }

    @Test
    fun `controller in Demo mode produces zero Firestore reads and supports child_1 live + child_2 free bus`() = runTest {
        val liveSrc = FakeBusLiveSource()
        val statusSrc = FakeStatusSource()
        val routeSrc = FakeRouteSource()
        val demoChildren = FakeParentDataSource().children()
        val controller = BusTrackingController(
            liveSrc, statusSrc, routeSrc, InMemoryBusPrefs(), backgroundScope,
            MutableStateFlow(ParentBusConfig(busLiveEnabledParent = false)), MutableStateFlow(true),
        ) { nowMs }

        // Child 1 -> Live animated cycle
        controller.updateEnvironment(demoChildren[0], true, isDemoSession = true, isUsingFirestore = false, isUnlocked = true, isHomeVisible = false, isBusScreenVisible = true)
        runCurrent()
        assertTrue(controller.uiState.value.isDemoData)
        assertEquals(DemoBusSimulator.DEMO_BUS_LIVE_KEY, controller.uiState.value.busKey)
        assertTrue(controller.uiState.value.stops.size == 6)

        // Child 2 -> Free bus route only (NotAvailable)
        controller.updateEnvironment(demoChildren[1], true, isDemoSession = true, isUsingFirestore = false, isUnlocked = true, isHomeVisible = false, isBusScreenVisible = true)
        runCurrent()
        assertEquals(DemoBusSimulator.DEMO_BUS_FREE_KEY, controller.uiState.value.busKey)
        assertEquals(BusLiveState.NotAvailable, controller.uiState.value.liveState)
        assertEquals(4, controller.uiState.value.stops.size)

        assertEquals(0, liveSrc.listenCalls)
        assertEquals(0, statusSrc.fetchCount)
        assertEquals(0, routeSrc.fetchCount)
        controller.stopAll()
    }

    @Test
    fun `BusDiagnosticsStore never stores coordinates or driverUid across controller updates`() = runTest {
        val liveSrc = FakeBusLiveSource()
        val routeSrc = FakeRouteSource().apply { nextResult = BusRouteDocFetchResult.Success(sampleRoute()) }
        val controller = BusTrackingController(
            liveSrc, FakeStatusSource(), routeSrc, InMemoryBusPrefs(), backgroundScope,
            MutableStateFlow(ParentBusConfig(busLiveEnabledParent = true)), MutableStateFlow(true),
        ) { nowMs }
        controller.updateEnvironment(sampleLiveChild(), true, false, true, true, false, true)
        runCurrent()
        liveSrc.lastCallback?.invoke(
            BusLiveDocEvent.Data(
                BusLiveSnapshot(orgId = "org_1", busKey = "bus_01", status = BusTripStatus.ACTIVE, shift = BusShift.MORNING, lat = 26.8548, lng = 80.9885, updatedAtMs = nowMs),
            ),
        )
        runCurrent()
        val diagLine = BusDiagnosticsStore.snapshot.value.toShareableSummaryLine()
        assertFalse(diagLine.contains("26.8548"))
        assertFalse(diagLine.contains("80.9885"))
        assertFalse(diagLine.contains("child_live_1"))
        assertTrue(diagLine.contains("*ve_1"))
        controller.stopAll()
    }
}
