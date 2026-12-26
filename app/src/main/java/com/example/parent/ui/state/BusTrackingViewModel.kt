package com.example.parent.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.parent.bus.AppForegroundRegistry
import com.example.parent.bus.BusBoardingMilestone
import com.example.parent.bus.BusBoardingStatus
import com.example.parent.bus.BusConfigRegistry
import com.example.parent.bus.BusDiagnosticsSnapshot
import com.example.parent.bus.BusDiagnosticsStore
import com.example.parent.bus.BusErrorCode
import com.example.parent.bus.BusEtaEstimate
import com.example.parent.bus.BusLatLng
import com.example.parent.bus.BusLiveDocSource
import com.example.parent.bus.BusLiveReader
import com.example.parent.bus.BusLiveReaderStatus
import com.example.parent.bus.BusLiveState
import com.example.parent.bus.BusParsers
import com.example.parent.bus.BusRoute
import com.example.parent.bus.BusRouteDocSource
import com.example.parent.bus.BusRouteReader
import com.example.parent.bus.BusShift
import com.example.parent.bus.BusTrackingEngine
import com.example.parent.bus.BusTripStatus
import com.example.parent.bus.ChildBusStatus
import com.example.parent.bus.ChildBusStatusDocSource
import com.example.parent.bus.ChildBusStatusReader
import com.example.parent.bus.DemoBusSimulator
import com.example.parent.bus.FirebaseBusLiveDocSource
import com.example.parent.bus.FirebaseBusRouteDocSource
import com.example.parent.bus.FirebaseChildBusStatusDocSource
import com.example.parent.bus.ParentBusConfig
import com.example.parent.bus.RouteCacheOrigin
import com.example.parent.bus.StopTimelineItem
import com.example.parent.data.ParentPreferences
import com.example.parent.data.PreferencesRepository
import com.example.parent.model.ChildSummary
import com.example.parent.model.TransportInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class HomeBusRowState(
    val visible: Boolean = false,
    val busKey: String = "",
    val busName: String = "",
    val busNumber: String = "",
    val stopName: String = "",
    val boardingStatus: ChildBusStatus? = null,
    val isLiveTrackable: Boolean = false,
    val liveEta: BusEtaEstimate? = null,
    val isDemo: Boolean = false,
)

data class BusTrackingUiState(
    val childKey: String = "",
    val orgId: String = "",
    val busKey: String = "",
    val busName: String = "",
    val busNumber: String = "",
    val childStopName: String = "",
    val isDemoData: Boolean = false,
    val isFeatureEnabled: Boolean = false,
    val isOnline: Boolean = true,
    val activeShift: BusShift = BusShift.MORNING,
    val availableShifts: List<BusShift> = listOf(BusShift.MORNING, BusShift.EVENING),
    val liveState: BusLiveState = BusLiveState.NotAvailable,
    val boardingStatus: ChildBusStatus = ChildBusStatus(dateKeyIst = ""),
    val boardingTimeline: List<BusBoardingMilestone> = BusTrackingEngine.buildBoardingTimeline(ChildBusStatus("")),
    val route: BusRoute? = null,
    val stops: List<StopTimelineItem> = emptyList(),
    val polyline: List<BusLatLng> = emptyList(),
    val childStopIndex: Int? = null,
    val routeCacheOrigin: RouteCacheOrigin = RouteCacheOrigin.NONE,
    val routeCacheAgeSec: Long? = null,
    val listenTimedOut: Boolean = false,
    val errorCodes: Set<BusErrorCode> = emptySet(),
    val googleMapsTarget: BusLatLng? = null,
    val isContractV11Enabled: Boolean = false,
    val childTransportShift: BusShift? = null,
    val morningBoardingStatus: ChildBusStatus? = null,
    val eveningBoardingStatus: ChildBusStatus? = null,
) {
    fun toHomeRowState(): HomeBusRowState {
        val eta = when (val s = liveState) {
            is BusLiveState.Live -> s.eta
            is BusLiveState.Stale -> s.eta
            else -> null
        }
        return HomeBusRowState(
            visible = isFeatureEnabled && busKey.isNotBlank(),
            busKey = busKey,
            busName = busName,
            busNumber = busNumber,
            stopName = childStopName,
            boardingStatus = boardingStatus,
            isLiveTrackable = liveState !is BusLiveState.NotAvailable && busKey.isNotBlank(),
            liveEta = eta,
            isDemo = isDemoData,
        )
    }
}

/**
 * Pure coroutine controller for bus tracking so unit tests can drive deterministic clocks/sources
 * while [BusTrackingViewModel] owns lifecycle scope in production.
 */
class BusTrackingController(
    private val busLiveDocSource: BusLiveDocSource,
    private val childBusStatusDocSource: ChildBusStatusDocSource,
    private val busRouteDocSource: BusRouteDocSource,
    private val preferences: ParentPreferences,
    private val scope: CoroutineScope,
    private val configFlow: StateFlow<ParentBusConfig> = BusConfigRegistry.config,
    private val foregroundFlow: StateFlow<Boolean> = AppForegroundRegistry.isForeground,
    private val nowProvider: () -> Long = System::currentTimeMillis,
) {
    private val busLiveReader = BusLiveReader(
        docSource = busLiveDocSource,
        scope = scope,
        nowProvider = nowProvider,
    )
    private val childStatusReader = ChildBusStatusReader(
        docSource = childBusStatusDocSource,
        nowProvider = nowProvider,
    )
    private val busRouteReader = BusRouteReader(
        docSource = busRouteDocSource,
        preferences = preferences,
        nowProvider = nowProvider,
    )

    private val _uiState = MutableStateFlow(BusTrackingUiState())
    val uiState: StateFlow<BusTrackingUiState> = _uiState.asStateFlow()

    private var currentChildSummary: ChildSummary? = null
    private var currentOnline: Boolean = true
    private var currentDemoSession: Boolean = false
    private var currentUsingFirestore: Boolean = false
    private var currentUnlocked: Boolean = true
    private var currentHomeVisible: Boolean = false
    private var currentBusScreenVisible: Boolean = false
    private var userSelectedShift: BusShift? = null

    private var cachedRoute: BusRoute? = null
    private var cachedRouteOrigin: RouteCacheOrigin = RouteCacheOrigin.NONE
    private var cachedRouteAgeSec: Long? = null
    private var routeErrorCode: BusErrorCode? = null
    private var loadedRouteKey: String = ""

    private var cachedBoardingStatus: ChildBusStatus? = null
    private var cachedBoardingMorning: ChildBusStatus? = null
    private var cachedBoardingEvening: ChildBusStatus? = null
    private var boardingErrorCode: BusErrorCode? = null
    private var lastContractV11Enabled: Boolean = configFlow.value.busContractV11EnabledParent

    private var statusRefreshJob: Job? = null
    private var demoLoopJob: Job? = null
    private var ageTickerJob: Job? = null
    private var demoTick: Int = 0
    private var demoLatestFrame: DemoBusSimulator.DemoTickFrame? = null
    private var sessionCleared: Boolean = false

    init {
        scope.launch {
            configFlow.collect { newCfg ->
                val v11Changed = newCfg.busContractV11EnabledParent != lastContractV11Enabled
                lastContractV11Enabled = newCfg.busContractV11EnabledParent
                if (v11Changed) {
                    cachedBoardingMorning = null
                    cachedBoardingEvening = null
                }
                val shouldFetchOnV11Enable = v11Changed &&
                    newCfg.busContractV11EnabledParent &&
                    (currentHomeVisible || currentBusScreenVisible)
                reconcileAll(triggerRouteFetch = false, triggerStatusFetch = shouldFetchOnV11Enable)
            }
        }
        scope.launch {
            foregroundFlow.collect {
                reconcileAll(triggerRouteFetch = false, triggerStatusFetch = false)
            }
        }
        scope.launch {
            busLiveReader.status.collect { readerStatus ->
                publishUiState(readerStatus)
            }
        }
    }

    fun updateEnvironment(
        selectedChild: ChildSummary?,
        isOnline: Boolean,
        isDemoSession: Boolean,
        isUsingFirestore: Boolean,
        isUnlocked: Boolean,
        isHomeVisible: Boolean,
        isBusScreenVisible: Boolean,
    ) {
        sessionCleared = false
        val prevChildKey = currentChildSummary?.child?.id.orEmpty()
        val prevBusKey = currentChildSummary?.child?.transport?.busKey.orEmpty()
        val prevBusScreen = currentBusScreenVisible
        val prevHome = currentHomeVisible
        val wasOnline = currentOnline

        val newChildKey = selectedChild?.child?.id.orEmpty()
        val newBusKey = selectedChild?.child?.transport?.busKey.orEmpty()
        val childOrBusChanged = prevChildKey != newChildKey || prevBusKey != newBusKey

        currentChildSummary = selectedChild
        currentOnline = isOnline
        currentDemoSession = isDemoSession
        currentUsingFirestore = isUsingFirestore
        currentUnlocked = isUnlocked
        currentHomeVisible = isHomeVisible
        currentBusScreenVisible = isBusScreenVisible

        if (childOrBusChanged) {
            userSelectedShift = null
            cachedRoute = null
            cachedRouteOrigin = RouteCacheOrigin.NONE
            cachedRouteAgeSec = null
            routeErrorCode = null
            loadedRouteKey = ""
            cachedBoardingStatus = null
            cachedBoardingMorning = null
            cachedBoardingEvening = null
            boardingErrorCode = null
            demoTick = 0
            demoLatestFrame = null
            if (prevChildKey.isNotEmpty() && newChildKey.isEmpty()) {
                childStatusReader.clearCache()
            }
        }

        val routeNeededNow = newBusKey.isNotBlank() &&
            ((isBusScreenVisible && (!prevBusScreen || childOrBusChanged)) ||
                (isOnline && !wasOnline && isBusScreenVisible))

        val v11BusOpenNeedsStatus = configFlow.value.busContractV11EnabledParent &&
            isBusScreenVisible &&
            (!prevBusScreen || childOrBusChanged) &&
            cachedBoardingMorning == null &&
            cachedBoardingEvening == null
        val statusNeededNow = newChildKey.isNotBlank() &&
            newBusKey.isNotBlank() &&
            ((isHomeVisible && (!prevHome || childOrBusChanged || (!wasOnline && isOnline))) ||
                v11BusOpenNeedsStatus)

        reconcileAll(
            triggerRouteFetch = routeNeededNow,
            triggerStatusFetch = statusNeededNow,
        )
    }

    fun selectShift(shift: BusShift) {
        if (shift != BusShift.MORNING && shift != BusShift.EVENING) return
        userSelectedShift = shift
        if (currentDemoSession) {
            demoLatestFrame = DemoBusSimulator.frameForTick(demoTick, shift, nowProvider())
        }
        publishUiState(busLiveReader.status.value)
    }

    fun refreshBoardingStatus() {
        val child = currentChildSummary ?: return
        val orgId = child.child.orgId.trim()
        val busKey = child.child.transport?.busKey?.trim().orEmpty()
        if (busKey.isBlank() || currentDemoSession || !currentUsingFirestore || !currentUnlocked) return
        val cfg = configFlow.value
        if (!cfg.busLiveEnabledParent) return
        val targetChildId = child.child.id
        val declaredShift = BusParsers.parseShift(child.child.transport?.shift)
        val contractV11Enabled = cfg.busContractV11EnabledParent
        scope.launch {
            val res = childStatusReader.getTodayStatus(
                orgId = orgId,
                childKey = targetChildId,
                isOnline = currentOnline,
                transportShift = declaredShift,
                contractV11Enabled = contractV11Enabled,
            )
            if (currentChildSummary?.child?.id != targetChildId) return@launch
            cachedBoardingStatus = res.status
            cachedBoardingMorning = if (contractV11Enabled) res.morning else null
            cachedBoardingEvening = if (contractV11Enabled) res.evening else null
            boardingErrorCode = res.errorCode
            publishUiState(busLiveReader.status.value)
        }
    }

    fun retryRouteAndResume() {
        val child = currentChildSummary ?: return
        val orgId = child.child.orgId.trim()
        val busKey = child.child.transport?.busKey?.trim().orEmpty()
        if (busKey.isBlank()) return
        val cfg = configFlow.value
        if (currentDemoSession) {
            demoLatestFrame = DemoBusSimulator.frameForTick(demoTick, currentActiveShift(), nowProvider())
            publishUiState(busLiveReader.status.value)
            return
        }
        if (currentUsingFirestore && cfg.busLiveEnabledParent && currentUnlocked && currentOnline) {
            busLiveReader.resumeAfterTimeout(
                orgId = orgId,
                busKey = busKey,
                maxListenDurationMs = cfg.maxListenDurationMs,
            )
            scope.launch {
                val routeRes = busRouteReader.getRoute(
                    orgId = orgId,
                    busKey = busKey,
                    isOnline = currentOnline,
                    cacheTtlMs = cfg.routeCacheTtlMs,
                    forceRefresh = true,
                )
                cachedRoute = routeRes.route
                cachedRouteOrigin = routeRes.origin
                cachedRouteAgeSec = routeRes.cacheAgeSec
                routeErrorCode = routeRes.errorCode
                publishUiState(busLiveReader.status.value)
            }
        }
    }

    fun resumeLiveAfterTimeout() {
        val child = currentChildSummary ?: return
        val orgId = child.child.orgId.trim()
        val busKey = child.child.transport?.busKey?.trim().orEmpty()
        val cfg = configFlow.value
        if (currentDemoSession || !currentUsingFirestore || !cfg.busLiveEnabledParent) return
        if (!currentUnlocked || !currentOnline || !currentBusScreenVisible || !foregroundFlow.value) return
        busLiveReader.resumeAfterTimeout(
            orgId = orgId,
            busKey = busKey,
            maxListenDurationMs = cfg.maxListenDurationMs,
        )
    }

    private fun reconcileAll(
        triggerRouteFetch: Boolean,
        triggerStatusFetch: Boolean,
    ) {
        val child = currentChildSummary
        val orgId = child?.child?.orgId?.trim().orEmpty()
        val busKey = child?.child?.transport?.busKey?.trim().orEmpty()
        val cfg = configFlow.value
        val foreground = foregroundFlow.value

        if (currentDemoSession) {
            busLiveReader.stopListening()
            stopStatusRefreshTimer()
            stopAgeTicker()
            ensureDemoLoopIfNeeded(busKey, foreground)
            publishUiState(busLiveReader.status.value)
            return
        } else {
            stopDemoLoop()
        }

        val shouldListenLive = currentUsingFirestore &&
            cfg.busLiveEnabledParent &&
            busKey.isNotBlank() &&
            orgId.isNotBlank() &&
            currentBusScreenVisible &&
            foreground &&
            currentUnlocked &&
            currentOnline

        busLiveReader.updateListenConditions(
            orgId = orgId,
            busKey = busKey,
            shouldListen = shouldListenLive,
            maxListenDurationMs = cfg.maxListenDurationMs,
        )

        if (shouldListenLive || (currentBusScreenVisible && busKey.isNotBlank() && cfg.busLiveEnabledParent)) {
            ensureAgeTicker()
        } else {
            stopAgeTicker()
        }

        val canFetchStatus = currentUsingFirestore &&
            cfg.busLiveEnabledParent &&
            busKey.isNotBlank() &&
            orgId.isNotBlank() &&
            foreground &&
            currentUnlocked
        if (canFetchStatus && currentHomeVisible) {
            ensureStatusRefreshTimer(cfg.statusRefreshIntervalMs)
            if (triggerStatusFetch) {
                refreshBoardingStatus()
            }
        } else {
            stopStatusRefreshTimer()
            if (canFetchStatus && cfg.busContractV11EnabledParent && currentBusScreenVisible && triggerStatusFetch) {
                refreshBoardingStatus()
            }
        }

        val cacheCompound = "$orgId|$busKey"
        if (currentUsingFirestore &&
            cfg.busLiveEnabledParent &&
            busKey.isNotBlank() &&
            orgId.isNotBlank() &&
            (triggerRouteFetch || (currentBusScreenVisible && loadedRouteKey != cacheCompound))
        ) {
            loadedRouteKey = cacheCompound
            scope.launch {
                val res = busRouteReader.getRoute(
                    orgId = orgId,
                    busKey = busKey,
                    isOnline = currentOnline,
                    cacheTtlMs = cfg.routeCacheTtlMs,
                    forceRefresh = false,
                )
                cachedRoute = res.route
                cachedRouteOrigin = res.origin
                cachedRouteAgeSec = res.cacheAgeSec
                routeErrorCode = res.errorCode
                publishUiState(busLiveReader.status.value)
            }
        }

        publishUiState(busLiveReader.status.value)
    }

    private fun ensureStatusRefreshTimer(intervalMs: Long) {
        if (statusRefreshJob?.isActive == true) return
        statusRefreshJob = scope.launch {
            while (isActive) {
                delay(intervalMs.coerceAtLeast(ChildBusStatusReader.MIN_COALESCE_MS))
                refreshBoardingStatus()
            }
        }
    }

    private fun stopStatusRefreshTimer() {
        statusRefreshJob?.cancel()
        statusRefreshJob = null
    }

    private fun ensureAgeTicker() {
        if (ageTickerJob?.isActive == true) return
        ageTickerJob = scope.launch {
            while (isActive) {
                delay(30_000L)
                publishUiState(busLiveReader.status.value)
            }
        }
    }

    private fun stopAgeTicker() {
        ageTickerJob?.cancel()
        ageTickerJob = null
    }

    private fun ensureDemoLoopIfNeeded(busKey: String, foreground: Boolean) {
        if (busKey != DemoBusSimulator.DEMO_BUS_LIVE_KEY) {
            stopDemoLoop()
            cachedRoute = DemoBusSimulator.demoRouteFor(busKey)
            cachedRouteOrigin = if (cachedRoute != null) RouteCacheOrigin.LIVE_FRESH else RouteCacheOrigin.NONE
            return
        }
        if (demoLatestFrame == null) {
            demoTick = 1
            demoLatestFrame = DemoBusSimulator.frameForTick(demoTick, currentActiveShift(), nowProvider())
        }
        val shouldAnimateDemo = currentBusScreenVisible && foreground && currentUnlocked
        if (!shouldAnimateDemo) {
            stopDemoLoop()
            return
        }
        if (demoLoopJob?.isActive == true) return
        demoLoopJob = scope.launch {
            while (isActive) {
                delay(2_200L)
                if (currentBusScreenVisible && foregroundFlow.value && currentUnlocked) {
                    demoTick = (demoTick + 1) % 16
                    demoLatestFrame = DemoBusSimulator.frameForTick(demoTick, currentActiveShift(), nowProvider())
                    publishUiState(busLiveReader.status.value)
                }
            }
        }
    }

    private fun stopDemoLoop() {
        demoLoopJob?.cancel()
        demoLoopJob = null
    }

    private fun currentActiveShift(): BusShift {
        val explicit = userSelectedShift
        if (explicit != null) return explicit
        val transport = currentChildSummary?.child?.transport
        val liveSnap = if (currentDemoSession) null else busLiveReader.status.value.snapshot
        return BusTrackingEngine.pickDefaultShift(transport, nowProvider(), liveSnap)
    }

    private fun publishUiState(readerStatus: BusLiveReaderStatus) {
        if (sessionCleared) {
            _uiState.value = BusTrackingUiState()
            BusDiagnosticsStore.reset()
            return
        }
        val nowMs = nowProvider()
        val cfg = configFlow.value
        val child = currentChildSummary
        val transport = child?.child?.transport
        val busKey = transport?.busKey?.trim().orEmpty()
        val orgId = child?.child?.orgId?.trim().orEmpty()
        val featureEnabled = if (currentDemoSession) {
            busKey.isNotBlank()
        } else {
            cfg.busLiveEnabledParent && currentUsingFirestore
        }

        val activeShift = currentActiveShift()
        val route: BusRoute? = if (currentDemoSession) {
            DemoBusSimulator.demoRouteFor(busKey)
        } else {
            cachedRoute
        }
        val availableShifts = route?.shifts?.filter { it == BusShift.MORNING || it == BusShift.EVENING }
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(BusShift.MORNING, BusShift.EVENING)

        val effectiveStops = when {
            route != null -> route.stopsForShift(activeShift)
            transport != null && transport.stopName.isNotBlank() -> {
                listOf(
                    com.example.parent.bus.BusRouteStop(
                        order = transport.pickupOrder ?: 1,
                        stopId = transport.stopId,
                        name = transport.stopName,
                        scheduledTime = if (activeShift == BusShift.EVENING) {
                            transport.dropTime.ifBlank { transport.pickupTime }
                        } else {
                            transport.pickupTime.ifBlank { transport.dropTime }
                        },
                    ),
                )
            }
            else -> emptyList()
        }

        val childStopIdx = BusTrackingEngine.resolveChildStopIndex(effectiveStops, transport, activeShift)

        val liveSnapshot = if (currentDemoSession) {
            if (busKey == DemoBusSimulator.DEMO_BUS_LIVE_KEY) {
                demoLatestFrame?.snapshot
            } else {
                null
            }
        } else {
            readerStatus.snapshot
        }

        val isFreeDemoBus = currentDemoSession && busKey == DemoBusSimulator.DEMO_BUS_FREE_KEY
        val effectiveFlagForState = if (isFreeDemoBus) false else featureEnabled
        val contractV11Enabled = !currentDemoSession && cfg.busContractV11EnabledParent
        val childTransportShift = BusParsers.parseShift(transport?.shift)

        val liveState = BusTrackingEngine.resolveLiveState(
            busLiveEnabledParent = effectiveFlagForState,
            busKey = busKey,
            snapshot = liveSnapshot,
            stops = effectiveStops,
            childStopIdx = childStopIdx,
            transport = transport,
            shift = activeShift,
            config = cfg,
            permissionDenied = !currentDemoSession && readerStatus.permissionDenied,
            nowMs = nowMs,
            contractV11Enabled = contractV11Enabled,
        )

        val waitingStatus = ChildBusStatus(
            dateKeyIst = BusTrackingEngine.todayDateKeyIst(nowMs),
            status = BusBoardingStatus.WAITING,
        )
        val boardingStatus = when {
            currentDemoSession && busKey == DemoBusSimulator.DEMO_BUS_LIVE_KEY ->
                demoLatestFrame?.boardingStatus ?: waitingStatus
            currentDemoSession -> waitingStatus
            contractV11Enabled -> when (activeShift) {
                BusShift.EVENING -> cachedBoardingEvening
                    ?: cachedBoardingMorning
                    ?: cachedBoardingStatus
                    ?: waitingStatus
                BusShift.MORNING, BusShift.BOTH -> cachedBoardingMorning
                    ?: cachedBoardingEvening
                    ?: cachedBoardingStatus
                    ?: waitingStatus
            }
            else -> cachedBoardingStatus ?: waitingStatus
        }

        val timelineSnapshot = if (contractV11Enabled && liveState is BusLiveState.Ended) {
            liveState.snapshot.copy(status = BusTripStatus.ENDED)
        } else {
            liveSnapshot
        }
        val timeline = BusTrackingEngine.buildStopTimeline(effectiveStops, timelineSnapshot, childStopIdx)
        val polyline = BusTrackingEngine.extractPolyline(effectiveStops)
        val mapsTarget = when (liveState) {
            is BusLiveState.Live -> liveState.snapshot.toLatLngOrNull()
            is BusLiveState.Stale -> liveState.snapshot.toLatLngOrNull()
            else -> null
        } ?: childStopIdx?.let { effectiveStops.getOrNull(it)?.toLatLngOrNull() }
            ?: polyline.firstOrNull()

        val errors = buildSet {
            if (!currentDemoSession) {
                readerStatus.lastErrorCode?.let { add(it) }
                boardingErrorCode?.let { add(it) }
                routeErrorCode?.let { add(it) }
            }
        }

        val busName = route?.busName?.ifBlank { null } ?: transport?.busName.orEmpty()
        val busNumber = route?.busNumber?.ifBlank { null } ?: transport?.busNumber.orEmpty()
        val resolvedStopName = childStopIdx?.let { effectiveStops.getOrNull(it)?.name }
            ?: transport?.stopName.orEmpty()

        _uiState.value = BusTrackingUiState(
            childKey = child?.child?.id.orEmpty(),
            orgId = orgId,
            busKey = busKey,
            busName = busName,
            busNumber = busNumber,
            childStopName = resolvedStopName,
            isDemoData = currentDemoSession,
            isFeatureEnabled = featureEnabled,
            isOnline = currentOnline,
            activeShift = activeShift,
            availableShifts = availableShifts,
            liveState = liveState,
            boardingStatus = boardingStatus,
            boardingTimeline = BusTrackingEngine.buildBoardingTimeline(boardingStatus),
            route = route,
            stops = timeline,
            polyline = polyline,
            childStopIndex = childStopIdx,
            routeCacheOrigin = if (currentDemoSession) RouteCacheOrigin.LIVE_FRESH else cachedRouteOrigin,
            routeCacheAgeSec = cachedRouteAgeSec,
            listenTimedOut = !currentDemoSession && readerStatus.listenTimedOut,
            errorCodes = errors,
            googleMapsTarget = mapsTarget,
            isContractV11Enabled = contractV11Enabled,
            childTransportShift = childTransportShift,
            morningBoardingStatus = if (contractV11Enabled) cachedBoardingMorning else null,
            eveningBoardingStatus = if (contractV11Enabled) cachedBoardingEvening else null,
        )

        val updateAgeSec = liveSnapshot?.updatedAtMs
            ?.takeIf { it > 0L && nowMs >= it }
            ?.let { ((nowMs - it) / 1000L).coerceAtLeast(0L) }

        BusDiagnosticsStore.replace(
            BusDiagnosticsSnapshot(
                featureEnabled = cfg.busLiveEnabledParent,
                childKeyTail = BusDiagnosticsSnapshot.tail4(child?.child?.id),
                busKeyTail = BusDiagnosticsSnapshot.tail4(busKey),
                liveStateName = liveState.diagnosticLabel,
                updateAgeSec = updateAgeSec,
                routeCacheOrigin = if (currentDemoSession) RouteCacheOrigin.LIVE_FRESH else cachedRouteOrigin,
                routeCacheAgeSec = cachedRouteAgeSec,
                activeShift = activeShift,
                childStopResolved = childStopIdx != null,
                listenerActive = readerStatus.listenerActive,
                listenMinutesUsed = readerStatus.listenMinutesUsed,
                boardingStatus = boardingStatus.status,
                errorCodes = errors,
            ),
        )
    }

    fun clearSessionCaches() {
        sessionCleared = true
        stopAll()
        childStatusReader.clearCache()
        currentChildSummary = null
        userSelectedShift = null
        cachedRoute = null
        cachedRouteOrigin = RouteCacheOrigin.NONE
        cachedRouteAgeSec = null
        routeErrorCode = null
        loadedRouteKey = ""
        cachedBoardingStatus = null
        cachedBoardingMorning = null
        cachedBoardingEvening = null
        boardingErrorCode = null
        demoTick = 0
        demoLatestFrame = null
        _uiState.value = BusTrackingUiState()
        BusDiagnosticsStore.reset()
    }

    fun stopAll() {
        busLiveReader.stopListening()
        stopStatusRefreshTimer()
        stopDemoLoop()
        stopAgeTicker()
    }

    fun clearChildStatusCache() {
        childStatusReader.clearCache()
    }

    fun clearSessionCaches() {
        stopAll()
        childStatusReader.clearCache()
        currentChildSummary = null
        userSelectedShift = null
        cachedRoute = null
        cachedRouteOrigin = RouteCacheOrigin.NONE
        cachedRouteAgeSec = null
        routeErrorCode = null
        loadedRouteKey = ""
        cachedBoardingStatus = null
        cachedBoardingMorning = null
        cachedBoardingEvening = null
        boardingErrorCode = null
        demoTick = 0
        demoLatestFrame = null
        BusDiagnosticsStore.replace(BusDiagnosticsSnapshot())
        _uiState.value = BusTrackingUiState()
    }
}

class BusTrackingViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val controller = BusTrackingController(
        busLiveDocSource = FirebaseBusLiveDocSource(application.applicationContext),
        childBusStatusDocSource = FirebaseChildBusStatusDocSource(application.applicationContext),
        busRouteDocSource = FirebaseBusRouteDocSource(application.applicationContext),
        preferences = PreferencesRepository(application.applicationContext),
        scope = viewModelScope,
    )

    val uiState: StateFlow<BusTrackingUiState> = controller.uiState

    fun updateEnvironment(
        selectedChild: ChildSummary?,
        isOnline: Boolean,
        isDemoSession: Boolean,
        isUsingFirestore: Boolean,
        isUnlocked: Boolean,
        isHomeVisible: Boolean,
        isBusScreenVisible: Boolean,
    ) {
        controller.updateEnvironment(
            selectedChild = selectedChild,
            isOnline = isOnline,
            isDemoSession = isDemoSession,
            isUsingFirestore = isUsingFirestore,
            isUnlocked = isUnlocked,
            isHomeVisible = isHomeVisible,
            isBusScreenVisible = isBusScreenVisible,
        )
    }

    fun selectShift(shift: BusShift) = controller.selectShift(shift)
    fun refreshBoardingStatus() = controller.refreshBoardingStatus()
    fun retryRouteAndResume() = controller.retryRouteAndResume()
    fun resumeLiveAfterTimeout() = controller.resumeLiveAfterTimeout()
    fun clearChildStatusCache() = controller.clearChildStatusCache()
    fun clearSessionCaches() = controller.clearSessionCaches()

    override fun onCleared() {
        controller.stopAll()
        super.onCleared()
    }
}
