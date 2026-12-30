package com.example.parent

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.parent.bus.BusBoardingStatus
import com.example.parent.bus.BusDiagnosticsSnapshot
import com.example.parent.bus.BusDiagnosticsStore
import com.example.parent.bus.BusErrorCode
import com.example.parent.bus.BusEtaEstimate
import com.example.parent.bus.BusLatLng
import com.example.parent.bus.BusLiveSnapshot
import com.example.parent.bus.BusLiveState
import com.example.parent.bus.BusRouteStop
import com.example.parent.bus.BusShift
import com.example.parent.bus.BusTrackingEngine
import com.example.parent.bus.BusTripStatus
import com.example.parent.bus.ChildBusStatus
import com.example.parent.bus.DemoBusSimulator
import com.example.parent.bus.RouteCacheOrigin
import com.example.parent.bus.StopProgressStatus
import com.example.parent.bus.StopTimelineItem
import com.example.parent.data.FakeParentDataSource
import com.example.parent.diagnostics.LinkCheckReport
import com.example.parent.ui.screens.BusTrackingScreen
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.LinkCheckScreen
import com.example.parent.ui.state.BusTrackingUiState
import com.example.parent.ui.state.HomeBusRowState
import com.example.parent.ui.theme.SchoolParentTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "hi")
class BusTrackingUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTimeline(): List<StopTimelineItem> = listOf(
        StopTimelineItem(BusRouteStop(1, "s1", "Station Chowk", "07:05", 28.610, 77.204), 1, StopProgressStatus.PASSED, false),
        StopTimelineItem(BusRouteStop(2, "s2", "Civil Lines", "07:12", 28.615, 77.210), 2, StopProgressStatus.CURRENT, false),
        StopTimelineItem(BusRouteStop(3, "s3", "Shastri Nagar", "07:20", 28.620, 77.216), 3, StopProgressStatus.UPCOMING, true),
    )

    private fun baseLiveUiState(): BusTrackingUiState {
        val snap = BusLiveSnapshot(
            orgId = "o1",
            busKey = "bus_01",
            status = BusTripStatus.ACTIVE,
            shift = BusShift.MORNING,
            lat = 28.615,
            lng = 77.210,
            speedMps = 6.0,
            headingDeg = 80.0,
            accuracyM = 20.0,
            atStopOrder = 2,
            updatedAtMs = 1_765_680_000_000L,
        )
        val boarding = ChildBusStatus(
            dateKeyIst = "20261214",
            status = BusBoardingStatus.BOARDED,
            boardedAtMs = 1_765_680_100_000L,
        )
        return BusTrackingUiState(
            childKey = "child_1",
            orgId = "o1",
            busKey = "bus_01",
            busName = "Route 01",
            busNumber = "UP32-AB-1234",
            childStopName = "Shastri Nagar",
            isDemoData = false,
            isFeatureEnabled = true,
            isOnline = true,
            activeShift = BusShift.MORNING,
            availableShifts = listOf(BusShift.MORNING, BusShift.EVENING),
            liveState = BusLiveState.Live(
                snapshot = snap,
                eta = BusEtaEstimate(minutes = 4, remainingDistanceMeters = 1200.0, approximate = true),
                ageMinutes = 1,
            ),
            boardingStatus = boarding,
            boardingTimeline = BusTrackingEngine.buildBoardingTimeline(boarding),
            stops = sampleTimeline(),
            polyline = listOf(BusLatLng(28.610, 77.204), BusLatLng(28.615, 77.210), BusLatLng(28.620, 77.216)),
            childStopIndex = 2,
            routeCacheOrigin = RouteCacheOrigin.LIVE_FRESH,
            googleMapsTarget = BusLatLng(28.615, 77.210),
        )
    }

    @Test
    fun `HomeScreen displays bus row, boarding chip, and Track Bus button when enabled`() {
        val children = runBlocking { FakeParentDataSource().children() }
        var trackClicked = false
        val rowState = HomeBusRowState(
            visible = true,
            busKey = "bus_01",
            busName = "Route 01",
            busNumber = "UP32-AB-1234",
            stopName = "Gomti Nagar Crossing",
            boardingStatus = ChildBusStatus("20261214", BusBoardingStatus.BOARDED, boardedAtMs = 1_765_680_000_000L),
            isLiveTrackable = true,
        )
        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, isHindi = true, reduceMotion = true) {
                Box(modifier = Modifier.width(320.dp).height(640.dp)) {
                    HomeScreen(
                        children = children,
                        selectedChildIndex = 0,
                        isHindi = true,
                        onSelectChild = {},
                        onOpenAttendance = {},
                        onOpenFees = {},
                        onOpenNotices = {},
                        onOpenResults = {},
                        busRowUiState = rowState,
                        onOpenBusTracking = { trackClicked = true },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("home_list").performScrollToNode(hasTestTag("home_bus_row"))
        composeRule.onNodeWithTag("home_bus_row").assertIsDisplayed()
        composeRule.onNodeWithTag("home_bus_boarding_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("home_track_bus_button").performClick()
        assertTrue(trackClicked)
    }

    @Test
    fun `HomeScreen hides bus row when HomeBusRowState visible is false`() {
        val children = runBlocking { FakeParentDataSource().children() }
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                HomeScreen(
                    children = children,
                    selectedChildIndex = 0,
                    isHindi = false,
                    onSelectChild = {},
                    onOpenAttendance = {},
                    onOpenFees = {},
                    onOpenNotices = {},
                    onOpenResults = {},
                    busRowUiState = HomeBusRowState(visible = false),
                )
            }
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodes(hasTestTag("home_bus_row")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `BusTrackingScreen renders Live state at 320dp and 1_3x font scale in dark Hindi theme`() {
        var openedMaps: BusLatLng? = null
        var selectedShift: BusShift? = null
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = true, isHindi = true, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp).height(640.dp)) {
                        BusTrackingScreen(
                            uiState = baseLiveUiState(),
                            isHindi = true,
                            onBack = {},
                            onSelectShift = { selectedShift = it },
                            onTapToContinue = {},
                            onOpenMapsOverride = { coords, _ -> openedMaps = coords },
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("bus_route_map_card").assertIsDisplayed()
        composeRule.onNodeWithTag("bus_open_maps_button").performClick()
        assertNotNull(openedMaps)
        assertEquals(28.615, openedMaps!!.lat, 0.001)
        composeRule.onNodeWithTag("bus_sheet_list").performScrollToNode(hasTestTag("bus_status_headline_card"))
        composeRule.onNodeWithTag("bus_status_headline_card").assertIsDisplayed()

        composeRule.onNodeWithTag("bus_sheet_list").performScrollToNode(hasTestTag("bus_boarding_shift_card"))
        composeRule.onNodeWithTag("bus_shift_evening").performScrollTo().performClick()
        assertEquals(BusShift.EVENING, selectedShift)
    }

    @Test
    fun `BusTrackingScreen shows timeout banner and triggers Tap to continue`() {
        var tapped = false
        val timedOut = baseLiveUiState().copy(listenTimedOut = true)
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                BusTrackingScreen(
                    uiState = timedOut,
                    isHindi = false,
                    onBack = {},
                    onSelectShift = {},
                    onTapToContinue = { tapped = true },
                )
            }
        }
        composeRule.onNodeWithTag("bus_sheet_list").performScrollToNode(hasTestTag("bus_status_headline_card"))
        composeRule.onNodeWithTag("bus_tap_continue_button").performScrollTo().performClick()
        assertTrue(tapped)
    }

    @Test
    fun `BusTrackingScreen shows Stale Saved route Denied Waiting Ended and Free Bus states cleanly`() {
        val stateHolder = androidx.compose.runtime.mutableStateOf(
            baseLiveUiState().copy(
                routeCacheOrigin = RouteCacheOrigin.CACHED_OFFLINE_SAVED,
                routeCacheAgeSec = 180L,
                liveState = BusLiveState.Stale(
                    snapshot = (baseLiveUiState().liveState as BusLiveState.Live).snapshot,
                    eta = BusEtaEstimate(minutes = 8, approximate = true),
                    ageMinutes = 14,
                ),
            ),
        )
        composeRule.setContent {
            val baseCtx = LocalContext.current
            val enConfig = Configuration(baseCtx.resources.configuration).apply { setLocale(Locale.ENGLISH) }
            val enCtx = baseCtx.createConfigurationContext(enConfig)
            CompositionLocalProvider(LocalContext provides enCtx) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    BusTrackingScreen(
                        uiState = stateHolder.value,
                        isHindi = false,
                        onBack = {},
                        onSelectShift = {},
                        onTapToContinue = {},
                    )
                }
            }
        }

        // Stale + Saved route chip
        composeRule.onNodeWithTag("bus_sheet_list").performScrollToNode(hasTestTag("bus_status_headline_card"))
        composeRule.onNodeWithTag("bus_status_headline_card").assertIsDisplayed()
        composeRule.onNodeWithTag("bus_sheet_list").performScrollToNode(hasTestTag("bus_saved_route_chip"))
        composeRule.onNodeWithTag("bus_saved_route_chip").assertIsDisplayed()

        // Waiting
        composeRule.runOnUiThread {
            stateHolder.value = baseLiveUiState().copy(
                liveState = BusLiveState.WaitingNotStarted(scheduledTime = "07:20", shift = BusShift.MORNING),
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bus_sheet_list").performScrollToNode(hasTestTag("bus_status_headline_card"))
        composeRule.onNodeWithTag("bus_status_headline_card").assertIsDisplayed()

        // Ended
        composeRule.runOnUiThread {
            stateHolder.value = baseLiveUiState().copy(
                liveState = BusLiveState.Ended(
                    snapshot = BusLiveSnapshot(orgId = "o1", busKey = "bus_01", status = BusTripStatus.ENDED, shift = BusShift.MORNING),
                    endedMinutesAgo = 3,
                ),
                googleMapsTarget = null,
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bus_status_headline_card").assertIsDisplayed()

        // Denied
        composeRule.runOnUiThread {
            stateHolder.value = baseLiveUiState().copy(
                liveState = BusLiveState.Denied(BusErrorCode.E_BUS_01),
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bus_sheet_list").performScrollToNode(hasTestTag("bus_status_headline_card"))
        composeRule.onNodeWithTag("bus_status_headline_card").assertIsDisplayed()
        composeRule.onNodeWithText("E-BUS-01", substring = true).assertIsDisplayed()

        // Free bus without coordinates
        val freeStops = DemoBusSimulator.buildDemoFreeRoute().morningStops.mapIndexed { idx, s ->
            StopTimelineItem(s, idx + 1, StopProgressStatus.UPCOMING, isChildStop = idx == 1)
        }
        composeRule.runOnUiThread {
            stateHolder.value = BusTrackingUiState(
                busKey = DemoBusSimulator.DEMO_BUS_FREE_KEY,
                busName = "Route 02",
                busNumber = "UP32-CD-5678",
                isDemoData = true,
                isFeatureEnabled = true,
                liveState = BusLiveState.NotAvailable,
                stops = freeStops,
                polyline = emptyList(),
                childStopIndex = 1,
                googleMapsTarget = null,
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bus_sheet_list").performScrollToNode(hasTestTag("bus_route_map_card"))
        composeRule.onNodeWithTag("bus_route_map_card").assertIsDisplayed()
        composeRule.onNodeWithTag("bus_sheet_list").performScrollToNode(hasTestTag("bus_stop_row_2"))
        composeRule.onNodeWithTag("bus_child_stop_badge", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `LinkCheckScreen displays bus diagnostics card without coordinates or driver fields`() {
        BusDiagnosticsStore.replace(
            BusDiagnosticsSnapshot(
                featureEnabled = true,
                childKeyTail = "ch99",
                busKeyTail = "bs01",
                liveStateName = "Live",
                updateAgeSec = 10L,
                routeCacheOrigin = RouteCacheOrigin.LIVE_FRESH,
                routeCacheAgeSec = 0L,
                activeShift = BusShift.MORNING,
                childStopResolved = true,
                listenerActive = true,
                listenMinutesUsed = 1,
                boardingStatus = BusBoardingStatus.BOARDED,
                errorCodes = emptySet(),
            ),
        )
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                LinkCheckScreen(
                    uid = "uid_1234",
                    isDemoUser = false,
                    isOnline = true,
                    isUsingFirestore = true,
                    selectedChildDocumentPath = null,
                    onRunDiagnostics = {
                        LinkCheckReport(
                            executedAtMs = 1_765_680_000_000L,
                            appVersion = "1.0",
                            databaseId = "db",
                            readsUsed = 0,
                            maxReads = 3,
                            steps = emptyList(),
                        )
                    },
                    onBack = {},
                    isDemoSession = false,
                )
            }
        }
        composeRule.onNodeWithTag("link_check_list").performScrollToNode(hasTestTag("link_check_bus_card"))
        composeRule.onNodeWithTag("link_check_bus_card").assertIsDisplayed()
        assertTrue(composeRule.onAllNodes(hasTestTag("link_check_bus_card")).fetchSemanticsNodes().isNotEmpty())
        val line = BusDiagnosticsStore.snapshot.value.toShareableSummaryLine()
        assertFalse(line.contains("28."))
        assertFalse(line.contains("driverUid"))
    }
}
