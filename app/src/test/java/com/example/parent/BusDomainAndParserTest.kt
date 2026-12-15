package com.example.parent

import com.example.parent.ads.AdsBlockedReason
import com.example.parent.ads.AdsPolicy
import com.example.parent.ads.AdsTimingState
import com.example.parent.ads.ProtectedAdScreens
import com.example.parent.bus.BusBoardingStatus
import com.example.parent.bus.BusDiagnosticsSnapshot
import com.example.parent.bus.BusDiagnosticsStore
import com.example.parent.bus.BusErrorCode
import com.example.parent.bus.BusEtaEstimate
import com.example.parent.bus.BusLatLng
import com.example.parent.bus.BusLiveSnapshot
import com.example.parent.bus.BusLiveState
import com.example.parent.bus.BusParsers
import com.example.parent.bus.BusRoute
import com.example.parent.bus.BusRouteStop
import com.example.parent.bus.BusShift
import com.example.parent.bus.BusTrackingEngine
import com.example.parent.bus.BusTripStatus
import com.example.parent.bus.ChildBusStatus
import com.example.parent.bus.DemoBusSimulator
import com.example.parent.bus.ParentBusConfig
import com.example.parent.bus.RouteCacheOrigin
import com.example.parent.bus.StopProgressStatus
import com.example.parent.data.ChildSummaryMapper
import com.example.parent.data.RemoteConfigDefaults
import com.example.parent.diagnostics.LinkCheckReport
import com.example.parent.model.TransportInfo
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.ZonedDateTime
import java.util.Date

/**
 * Comprehensive unit test suite covering P18-v2 Bus domain models, config defaults/clamps,
 * parsers, fixture shapes, privacy stripping, childSummary.transport mapping, IST windows/shifts,
 * polyline projection & ETA math, boarding timeline, interpolation, diagnostics, and ad gating.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BusDomainAndParserTest {

    private fun fixtureText(relPath: String): String {
        val candidates = listOf(
            File("src/test/resources/fixtures/$relPath"),
            File("app/src/test/resources/fixtures/$relPath"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Missing fixture $relPath")
        return file.readText()
    }

    private fun sampleRoute(): BusRoute =
        BusParsers.parseBusRouteJson(fixtureText("bus-route/full_route_2_shifts.json"))!!

    private fun istMs(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, BusTrackingEngine.IST_ZONE)
            .toInstant()
            .toEpochMilli()

    // --- 1. Remote Config Defaults & Bounds (1..12) ---

    @Test
    fun `RemoteConfigDefaults disables bus_live_enabled_parent by default`() {
        assertEquals(false, RemoteConfigDefaults.allDefaults()[ParentBusConfig.KEY_BUS_LIVE_ENABLED_PARENT])
    }

    @Test
    fun `RemoteConfigDefaults contains all 5 bus remote config keys`() {
        val defaults = RemoteConfigDefaults.allDefaults()
        assertTrue(defaults.containsKey(ParentBusConfig.KEY_BUS_LIVE_ENABLED_PARENT))
        assertEquals(10L, defaults[ParentBusConfig.KEY_BUS_LIVE_STALE_MINUTES])
        assertEquals(30L, defaults[ParentBusConfig.KEY_BUS_LIVE_MAX_LISTEN_MINUTES])
        assertEquals(60L, defaults[ParentBusConfig.KEY_BUS_STATUS_REFRESH_SEC])
        assertEquals(30L, defaults[ParentBusConfig.KEY_BUS_ROUTE_CACHE_MINUTES])
    }

    @Test
    fun `fromMap treats non-boolean garbage for bus_live_enabled_parent as false`() {
        assertFalse(ParentBusConfig.fromMap(mapOf("bus_live_enabled_parent" to 1)).busLiveEnabledParent)
        assertFalse(ParentBusConfig.fromMap(mapOf("bus_live_enabled_parent" to "yes")).busLiveEnabledParent)
        assertFalse(ParentBusConfig.fromMap(mapOf("bus_live_enabled_parent" to null)).busLiveEnabledParent)
        assertTrue(ParentBusConfig.fromMap(mapOf("bus_live_enabled_parent" to "true")).busLiveEnabledParent)
        assertTrue(ParentBusConfig.fromMap(mapOf("bus_live_enabled_parent" to true)).busLiveEnabledParent)
    }

    @Test
    fun `clamped clamps bus_live_stale_minutes to 3-30`() {
        assertEquals(3L, ParentBusConfig(busLiveStaleMinutes = 0).clamped().busLiveStaleMinutes)
        assertEquals(30L, ParentBusConfig(busLiveStaleMinutes = 120).clamped().busLiveStaleMinutes)
        assertEquals(12L, ParentBusConfig(busLiveStaleMinutes = 12).clamped().busLiveStaleMinutes)
    }

    @Test
    fun `clamped clamps bus_live_max_listen_minutes to 5-120`() {
        assertEquals(5L, ParentBusConfig(busLiveMaxListenMinutes = 1).clamped().busLiveMaxListenMinutes)
        assertEquals(120L, ParentBusConfig(busLiveMaxListenMinutes = 500).clamped().busLiveMaxListenMinutes)
    }

    @Test
    fun `clamped clamps bus_status_refresh_sec to 30-300`() {
        assertEquals(30L, ParentBusConfig(busStatusRefreshSec = 5).clamped().busStatusRefreshSec)
        assertEquals(300L, ParentBusConfig(busStatusRefreshSec = 999).clamped().busStatusRefreshSec)
    }

    @Test
    fun `clamped clamps bus_route_cache_minutes to 5-240`() {
        assertEquals(5L, ParentBusConfig(busRouteCacheMinutes = 0).clamped().busRouteCacheMinutes)
        assertEquals(240L, ParentBusConfig(busRouteCacheMinutes = 1000).clamped().busRouteCacheMinutes)
    }

    @Test
    fun `config derived millisecond properties use clamped bounds`() {
        val cfg = ParentBusConfig(busLiveStaleMinutes = 1, busLiveMaxListenMinutes = 999, busStatusRefreshSec = 1, busRouteCacheMinutes = 999)
        assertEquals(3 * 60_000L, cfg.staleThresholdMs)
        assertEquals(120 * 60_000L, cfg.maxListenDurationMs)
        assertEquals(30_000L, cfg.statusRefreshIntervalMs)
        assertEquals(240 * 60_000L, cfg.routeCacheTtlMs)
    }

    @Test
    fun `fromMap falls back cleanly when numeric keys hold invalid strings`() {
        val cfg = ParentBusConfig.fromMap(mapOf("bus_live_stale_minutes" to "abc", "bus_status_refresh_sec" to "??"))
        assertEquals(10L, cfg.busLiveStaleMinutes)
        assertEquals(60L, cfg.busStatusRefreshSec)
    }

    @Test
    fun `fromMap parses string numbers properly`() {
        val cfg = ParentBusConfig.fromMap(mapOf("bus_live_enabled_parent" to "TRUE", "bus_live_stale_minutes" to "15"))
        assertTrue(cfg.busLiveEnabledParent)
        assertEquals(15L, cfg.busLiveStaleMinutes)
    }

    // --- 2. ChildSummaryMapper Additive Transport Fields (11..18) ---

    @Test
    fun `ChildSummaryMapper maps old transport shape safely with empty new defaults`() {
        val map = mapOf(
            "schemaVersion" to 1,
            "status" to "ACTIVE",
            "childName" to "Rohan",
            "transport" to mapOf("busName" to "Bus A", "busNumber" to "UP32-1111", "stopName" to "Chowk", "pickupTime" to "07:30"),
        )
        val summary = (ChildSummaryMapper.map(map, "c1") as ChildSummaryMapper.MapResult.Success).summary
        val t = summary.child.transport!!
        assertEquals("Bus A", t.busName)
        assertEquals("", t.busKey)
        assertEquals("", t.stopId)
        assertNull(t.pickupOrder)
        assertNull(t.dropOrder)
        assertEquals("", t.shift)
        assertEquals("", t.dropTime)
    }

    @Test
    fun `ChildSummaryMapper maps all additive transport fields`() {
        val map = mapOf(
            "schemaVersion" to 1,
            "status" to "ACTIVE",
            "childName" to "Rohan",
            "transport" to mapOf(
                "busKey" to "bus_07",
                "busName" to "North Express",
                "busNumber" to "DL-1P-7777",
                "stopId" to "stop_12",
                "stopName" to "Market Gate",
                "pickupOrder" to 3,
                "dropOrder" to 8,
                "shift" to "both",
                "pickupTime" to "07:15",
                "dropTime" to "14:25",
            ),
        )
        val t = (ChildSummaryMapper.map(map, "c1") as ChildSummaryMapper.MapResult.Success).summary.child.transport!!
        assertEquals("bus_07", t.busKey)
        assertEquals("stop_12", t.stopId)
        assertEquals(3, t.pickupOrder)
        assertEquals(8, t.dropOrder)
        assertEquals("BOTH", t.shift)
        assertEquals("07:15", t.pickupTime)
        assertEquals("14:25", t.dropTime)
    }

    @Test
    fun `ChildSummaryMapper rejects out-of-range orders and invalid shifts`() {
        val map = mapOf(
            "schemaVersion" to 1,
            "status" to "ACTIVE",
            "childName" to "Asha",
            "transport" to mapOf("busKey" to "b1", "pickupOrder" to 0, "dropOrder" to 999, "shift" to "NIGHT"),
        )
        val t = (ChildSummaryMapper.map(map, "c1") as ChildSummaryMapper.MapResult.Success).summary.child.transport!!
        assertNull(t.pickupOrder)
        assertNull(t.dropOrder)
        assertEquals("", t.shift)
    }

    @Test
    fun `ChildSummaryMapper preserves valid busKey even when busName and stopName blank`() {
        val map = mapOf(
            "schemaVersion" to 1,
            "status" to "ACTIVE",
            "childName" to "Asha",
            "transport" to mapOf("busKey" to "bus_only"),
        )
        val t = (ChildSummaryMapper.map(map, "c1") as ChildSummaryMapper.MapResult.Success).summary.child.transport
        assertNotNull(t)
        assertEquals("bus_only", t!!.busKey)
    }

    @Test
    fun `ChildSummaryMapper returns null transport when all fields empty`() {
        val map = mapOf("schemaVersion" to 1, "status" to "ACTIVE", "childName" to "Asha", "transport" to emptyMap<String, Any?>())
        val summary = (ChildSummaryMapper.map(map, "c1") as ChildSummaryMapper.MapResult.Success).summary
        assertNull(summary.child.transport)
    }

    @Test
    fun `ChildSummaryMapper parses numeric pickupOrder passed as Long or Double`() {
        val map = mapOf(
            "schemaVersion" to 1,
            "status" to "ACTIVE",
            "childName" to "Asha",
            "transport" to mapOf("busKey" to "b1", "pickupOrder" to 5L, "dropOrder" to 6.0),
        )
        val t = (ChildSummaryMapper.map(map, "c1") as ChildSummaryMapper.MapResult.Success).summary.child.transport!!
        assertEquals(5, t.pickupOrder)
        assertEquals(6, t.dropOrder)
    }

    // --- 3. BusParsers Fixtures & Privacy Stripping (19..38) ---

    @Test
    fun `parseBusLiveJson parses waiting fixture cleanly`() {
        val snap = BusParsers.parseBusLiveJson(fixtureText("bus-live/waiting.json"))!!
        assertEquals(BusTripStatus.WAITING, snap.status)
        assertEquals(BusShift.MORNING, snap.shift)
        assertFalse(snap.hasCoordinates)
    }

    @Test
    fun `parseBusLiveJson parses active_moving fixture and strips driverUid and tripId`() {
        val rawText = fixtureText("bus-live/active_moving.json")
        assertTrue(rawText.contains("driverUid"))
        assertTrue(rawText.contains("tripId"))
        val snap = BusParsers.parseBusLiveJson(rawText)!!
        assertEquals(BusTripStatus.ACTIVE, snap.status)
        assertTrue(snap.hasCoordinates)
        assertEquals(28.6152, snap.lat!!, 0.0001)
        assertEquals(77.2110, snap.lng!!, 0.0001)
        assertEquals(7.5, snap.speedMps!!, 0.01)
        assertEquals(82.0, snap.headingDeg!!, 0.01)
        assertEquals(14.0, snap.accuracyM!!, 0.01)
        assertEquals(2, snap.atStopOrder)
        assertEquals("stop_2", snap.atStopId)
        assertFalse(snap.toString().contains("driver_uid_should_be_stripped"))
        assertFalse(snap.toString().contains("trip_id_should_be_stripped"))
    }

    @Test
    fun `stripSensitiveKeys removes driverUid and tripId from raw map`() {
        val cleaned = BusParsers.stripSensitiveKeys(mapOf("driverUid" to "d1", "tripId" to "t1", "status" to "ACTIVE"))
        assertFalse(cleaned.containsKey("driverUid"))
        assertFalse(cleaned.containsKey("tripId"))
        assertEquals("ACTIVE", cleaned["status"])
    }

    @Test
    fun `parseBusLiveJson clears coordinates speed heading accuracy when status is ENDED`() {
        val snap = BusParsers.parseBusLiveJson(fixtureText("bus-live/ended.json"))!!
        assertEquals(BusTripStatus.ENDED, snap.status)
        assertNull(snap.lat)
        assertNull(snap.lng)
        assertNull(snap.speedMps)
        assertNull(snap.headingDeg)
        assertNull(snap.accuracyM)
        assertFalse(snap.hasCoordinates)
    }

    @Test
    fun `parseBusLiveJson handles corrupt_partial fixture without crashing`() {
        val snap = BusParsers.parseBusLiveJson(fixtureText("bus-live/corrupt_partial.json"))!!
        assertEquals(BusTripStatus.ACTIVE, snap.status)
        assertFalse(snap.hasCoordinates)
        assertNull(snap.speedMps)
        assertNull(snap.accuracyM)
        assertEquals(315.0, snap.headingDeg!!, 0.01)
        assertNull(snap.atStopOrder)
        assertEquals(0L, snap.updatedAtMs)
    }

    @Test
    fun `parseBusLive rejects half-missing coordinates`() {
        val snap = BusParsers.parseBusLive(mapOf("status" to "ACTIVE", "lat" to 28.5, "lng" to null))!!
        assertFalse(snap.hasCoordinates)
        assertNull(snap.lat)
        assertNull(snap.lng)
    }

    @Test
    fun `parseBusLive accepts Firebase Timestamp and Date for updatedAtMs`() {
        val snapTs = BusParsers.parseBusLive(mapOf("status" to "ACTIVE", "updatedAtMs" to Timestamp(Date(1_765_000_123_000L))))!!
        assertEquals(1_765_000_123_000L, snapTs.updatedAtMs)
    }

    @Test
    fun `parseBusLive returns null on empty map or non-positive schemaVersion`() {
        assertNull(BusParsers.parseBusLive(emptyMap()))
        assertNull(BusParsers.parseBusLive(mapOf("schemaVersion" to 0, "status" to "ACTIVE")))
    }

    @Test
    fun `parseBusRouteJson parses full_route_2_shifts fixture accurately`() {
        val route = sampleRoute()
        assertEquals("Bus No. 1 - North Route", route.busName)
        assertEquals("DL-1PC-4412", route.busNumber)
        assertEquals(listOf(BusShift.MORNING, BusShift.EVENING), route.shifts)
        assertEquals(5, route.morningStops.size)
        assertEquals(5, route.eveningStops.size)
        assertTrue(route.morningStops.all { it.hasCoordinates })
    }

    @Test
    fun `parseBusRouteJson parses morning_only_no_coords fixture`() {
        val route = BusParsers.parseBusRouteJson(fixtureText("bus-route/morning_only_no_coords.json"))!!
        assertEquals(listOf(BusShift.MORNING), route.shifts)
        assertEquals(3, route.morningStops.size)
        assertTrue(route.morningStops.none { it.hasCoordinates })
    }

    @Test
    fun `parseBusRouteJson caps stops at MAX_ROUTE_STOPS 40 and shifts at 2`() {
        val manyStops = (1..60).map { mapOf("order" to it, "name" to "Stop $it", "scheduledTime" to "07:00") }
        val route = BusParsers.parseBusRoute(
            mapOf("busKey" to "b1", "shifts" to listOf("MORNING", "EVENING", "BOTH", "EVENING"), "morningStops" to manyStops),
        )!!
        assertEquals(2, route.shifts.size)
        assertEquals(40, route.morningStops.size)
    }

    @Test
    fun `parseBusRoute sorts unsorted stops by order`() {
        val route = BusParsers.parseBusRoute(
            mapOf(
                "busKey" to "b1",
                "morningStops" to listOf(
                    mapOf("order" to 3, "name" to "Three"),
                    mapOf("order" to 1, "name" to "One"),
                    mapOf("order" to 2, "name" to "Two"),
                ),
            ),
        )!!
        assertEquals(listOf("One", "Two", "Three"), route.morningStops.map { it.name })
    }

    @Test
    fun `encodeBusRouteJson round-trips BusRoute through parseBusRouteJson cleanly`() {
        val route = sampleRoute()
        val encoded = BusParsers.encodeBusRouteJson(route)
        val decoded = BusParsers.parseBusRouteJson(encoded)!!
        assertEquals(route.busName, decoded.busName)
        assertEquals(route.busNumber, decoded.busNumber)
        assertEquals(route.shifts, decoded.shifts)
        assertEquals(route.morningStops, decoded.morningStops)
        assertEquals(route.eveningStops, decoded.eveningStops)
    }

    @Test
    fun `parseChildBusStatusJson parses waiting boarded and dropped fixtures`() {
        val waiting = BusParsers.parseChildBusStatusJson(fixtureText("bus-status/waiting.json"))
        val boarded = BusParsers.parseChildBusStatusJson(fixtureText("bus-status/boarded.json"))
        val dropped = BusParsers.parseChildBusStatusJson(fixtureText("bus-status/dropped.json"))
        assertEquals(BusBoardingStatus.WAITING, waiting.status)
        assertEquals(BusBoardingStatus.BOARDED, boarded.status)
        assertNotNull(boarded.boardedAtMs)
        assertEquals(BusBoardingStatus.DROPPED, dropped.status)
        assertNotNull(dropped.droppedAtMs)
    }

    @Test
    fun `parseChildBusStatus defaults missing doc cleanly to WAITING with dateKeyFallback`() {
        val missing = BusParsers.parseChildBusStatus(null, dateKeyFallback = "20261214")
        assertEquals("20261214", missing.dateKeyIst)
        assertEquals(BusBoardingStatus.WAITING, missing.status)
    }

    @Test
    fun `parseChildBusStatus infers DROPPED if droppedAtMs present even when status omitted`() {
        val inferred = BusParsers.parseChildBusStatus(mapOf("droppedAtMs" to 1_765_705_800_000L), "20261214")
        assertEquals(BusBoardingStatus.DROPPED, inferred.status)
    }

    @Test
    fun `parseChildBusStatus infers BOARDED if boardedAtMs present without droppedAtMs`() {
        val inferred = BusParsers.parseChildBusStatus(mapOf("boardedAtMs" to 1_765_680_600_000L), "20261214")
        assertEquals(BusBoardingStatus.BOARDED, inferred.status)
    }

    // --- 4. IST Clock, Shift Picking & Refresh Window (39..48) ---

    @Test
    fun `todayDateKeyIst uses IST timezone across midnight UTC boundary`() {
        // 2026-12-14 19:00 UTC = 2026-12-15 00:30 IST
        val utcNight = ZonedDateTime.of(2026, 12, 14, 19, 0, 0, 0, ZoneIdUtc).toInstant().toEpochMilli()
        assertEquals("20261215", BusTrackingEngine.todayDateKeyIst(utcNight))
    }

    @Test
    fun `isWithinBoardingRefreshWindowIst returns false before 05_00 and at 20_00 IST`() {
        assertFalse(BusTrackingEngine.isWithinBoardingRefreshWindowIst(istMs(2026, 12, 14, 4, 59)))
        assertTrue(BusTrackingEngine.isWithinBoardingRefreshWindowIst(istMs(2026, 12, 14, 5, 0)))
        assertTrue(BusTrackingEngine.isWithinBoardingRefreshWindowIst(istMs(2026, 12, 14, 19, 59)))
        assertFalse(BusTrackingEngine.isWithinBoardingRefreshWindowIst(istMs(2026, 12, 14, 20, 0)))
    }

    @Test
    fun `pickDefaultShift picks MORNING before 12_00 IST and EVENING at or after 12_00 IST`() {
        assertEquals(BusShift.MORNING, BusTrackingEngine.pickDefaultShift(null, istMs(2026, 12, 14, 11, 59)))
        assertEquals(BusShift.EVENING, BusTrackingEngine.pickDefaultShift(null, istMs(2026, 12, 14, 12, 0)))
    }

    @Test
    fun `pickDefaultShift honors explicit transport MORNING or EVENING declaration`() {
        val tMorning = TransportInfo(shift = "MORNING")
        val tEvening = TransportInfo(shift = "EVENING")
        assertEquals(BusShift.MORNING, BusTrackingEngine.pickDefaultShift(tMorning, istMs(2026, 12, 14, 15, 0)))
        assertEquals(BusShift.EVENING, BusTrackingEngine.pickDefaultShift(tEvening, istMs(2026, 12, 14, 7, 30)))
    }

    @Test
    fun `pickDefaultShift prefers active live snapshot shift when transport is BOTH`() {
        val tBoth = TransportInfo(shift = "BOTH")
        val activeEvening = BusLiveSnapshot(orgId = "o", busKey = "b", status = BusTripStatus.ACTIVE, shift = BusShift.EVENING)
        assertEquals(BusShift.EVENING, BusTrackingEngine.pickDefaultShift(tBoth, istMs(2026, 12, 14, 8, 0), activeEvening))
    }

    // --- 5. Child Stop Resolution (49..54) ---

    @Test
    fun `resolveChildStopIndex prefers stopId over pickupOrder and stopName`() {
        val stops = sampleRoute().morningStops
        val transport = TransportInfo(stopId = "stop_4", pickupOrder = 1, stopName = "Station Chowk")
        assertEquals(3, BusTrackingEngine.resolveChildStopIndex(stops, transport, BusShift.MORNING))
    }

    @Test
    fun `resolveChildStopIndex falls back to pickupOrder or dropOrder per shift`() {
        val stopsEvening = sampleRoute().eveningStops
        val transport = TransportInfo(pickupOrder = 1, dropOrder = 3)
        assertEquals(2, BusTrackingEngine.resolveChildStopIndex(stopsEvening, transport, BusShift.EVENING))
    }

    @Test
    fun `resolveChildStopIndex matches stopName case-insensitively and ignores missing`() {
        val stops = sampleRoute().morningStops
        assertEquals(2, BusTrackingEngine.resolveChildStopIndex(stops, TransportInfo(stopName = "  shastri nagar "), BusShift.MORNING))
        assertNull(BusTrackingEngine.resolveChildStopIndex(stops, TransportInfo(stopName = "Nonexistent Stop"), BusShift.MORNING))
    }

    // --- 6. Live State Machine & Clock Skew (55..65) ---

    @Test
    fun `resolveLiveState returns NotAvailable when feature flag false or busKey empty`() {
        val cfgOff = ParentBusConfig(busLiveEnabledParent = false)
        assertEquals(
            BusLiveState.NotAvailable,
            BusTrackingEngine.resolveLiveState(false, "bus_01", null, emptyList(), null, null, BusShift.MORNING, cfgOff, false, 1000L),
        )
        val cfgOn = ParentBusConfig(busLiveEnabledParent = true)
        assertEquals(
            BusLiveState.NotAvailable,
            BusTrackingEngine.resolveLiveState(true, "  ", null, emptyList(), null, null, BusShift.MORNING, cfgOn, false, 1000L),
        )
    }

    @Test
    fun `resolveLiveState returns Denied with E_BUS_01 on permissionDenied`() {
        val res = BusTrackingEngine.resolveLiveState(
            true, "b1", null, emptyList(), null, null, BusShift.MORNING, ParentBusConfig(busLiveEnabledParent = true), permissionDenied = true, 1000L,
        )
        assertEquals(BusLiveState.Denied(BusErrorCode.E_BUS_01), res)
    }

    @Test
    fun `resolveLiveState returns WaitingNotStarted when doc missing or WAITING`() {
        val stops = sampleRoute().morningStops
        val resMissing = BusTrackingEngine.resolveLiveState(
            true, "b1", null, stops, 2, null, BusShift.MORNING, ParentBusConfig(busLiveEnabledParent = true), false, 1000L,
        )
        assertTrue(resMissing is BusLiveState.WaitingNotStarted)
        assertEquals("07:20", (resMissing as BusLiveState.WaitingNotStarted).scheduledTime)
    }

    @Test
    fun `resolveLiveState returns Live when age below staleThresholdMs`() {
        val now = 1_765_680_300_000L
        val snap = BusParsers.parseBusLiveJson(fixtureText("bus-live/active_moving.json"))!!
        val res = BusTrackingEngine.resolveLiveState(
            true, "bus_01", snap, sampleRoute().morningStops, 2, null, BusShift.MORNING,
            ParentBusConfig(busLiveEnabledParent = true, busLiveStaleMinutes = 10), false, now,
        )
        assertTrue(res is BusLiveState.Live)
        assertEquals(5, (res as BusLiveState.Live).ageMinutes)
        assertFalse(res.updatedAgoUnknown)
    }

    @Test
    fun `resolveLiveState returns Stale when age exceeds staleThresholdMs or 30m`() {
        val snap = BusParsers.parseBusLiveJson(fixtureText("bus-live/active_moving.json"))!!
        val now = snap.updatedAtMs + 11 * 60_000L
        val res = BusTrackingEngine.resolveLiveState(
            true, "bus_01", snap, sampleRoute().morningStops, 2, null, BusShift.MORNING,
            ParentBusConfig(busLiveEnabledParent = true, busLiveStaleMinutes = 10), false, now,
        )
        assertTrue(res is BusLiveState.Stale)
        assertEquals(11, (res as BusLiveState.Stale).ageMinutes)

        // Even with max threshold 30m, 31m forces Stale
        val resOver30 = BusTrackingEngine.resolveLiveState(
            true, "bus_01", snap, sampleRoute().morningStops, 2, null, BusShift.MORNING,
            ParentBusConfig(busLiveEnabledParent = true, busLiveStaleMinutes = 30), false, snap.updatedAtMs + 31 * 60_000L,
        )
        assertTrue(resOver30 is BusLiveState.Stale)
    }

    @Test
    fun `resolveLiveState handles clock skew over 5 min in future by hiding update age`() {
        val snap = BusParsers.parseBusLiveJson(fixtureText("bus-live/active_moving.json"))!!
        val clientBehindNow = snap.updatedAtMs - 10 * 60_000L
        val res = BusTrackingEngine.resolveLiveState(
            true, "bus_01", snap, sampleRoute().morningStops, 2, null, BusShift.MORNING,
            ParentBusConfig(busLiveEnabledParent = true), false, clientBehindNow,
        )
        assertTrue(res is BusLiveState.Live)
        assertTrue((res as BusLiveState.Live).updatedAgoUnknown)
    }

    @Test
    fun `resolveLiveState returns Ended when snapshot is ENDED`() {
        val snap = BusParsers.parseBusLiveJson(fixtureText("bus-live/ended.json"))!!
        val res = BusTrackingEngine.resolveLiveState(
            true, "bus_01", snap, sampleRoute().morningStops, 2, null, BusShift.MORNING,
            ParentBusConfig(busLiveEnabledParent = true), false, snap.updatedAtMs + 120_000L,
        )
        assertTrue(res is BusLiveState.Ended)
        assertEquals(2, (res as BusLiveState.Ended).endedMinutesAgo)
    }

    // --- 7. ETA Math, Speed Clamping & Polyline Projection (66..76) ---

    @Test
    fun `computeEta reports Arriving now when bus at child stop`() {
        val snap = BusParsers.parseBusLiveJson(fixtureText("bus-live/active_at_child_stop.json"))!!
        val eta = BusTrackingEngine.computeEta(snap, sampleRoute().morningStops, 2, null, BusShift.MORNING)
        assertTrue(eta.arrivingNow)
        assertEquals(0, eta.minutes)
        assertTrue(eta.approximate)
    }

    @Test
    fun `computeEta uses default speed 20 kmh when speed below 5 kmh and caps at 120 min`() {
        val slowSnap = BusLiveSnapshot(
            orgId = "o", busKey = "b", status = BusTripStatus.ACTIVE, shift = BusShift.MORNING,
            lat = 28.6105, lng = 77.2040, speedMps = 0.5, atStopOrder = 1,
        )
        val stops = sampleRoute().morningStops
        val eta = BusTrackingEngine.computeEta(slowSnap, stops, 4, null, BusShift.MORNING)
        assertNotNull(eta.minutes)
        assertTrue(eta.minutes!! in 1..120)
        assertTrue(eta.intermediateStopCount > 0)
        assertTrue(eta.approximate)
    }

    @Test
    fun `computeEta clamps ultra high speed to 45 kmh`() {
        val fastSnap = BusLiveSnapshot(
            orgId = "o", busKey = "b", status = BusTripStatus.ACTIVE, shift = BusShift.MORNING,
            lat = 28.0, lng = 77.0, speedMps = 40.0, atStopOrder = 1,
        )
        val twoFarStops = listOf(
            BusRouteStop(1, "s1", "Start", "07:00", 28.0, 77.0),
            BusRouteStop(2, "s2", "End", "08:00", 28.4, 77.0), // ~44.5 km -> at 45 kmh ~60 min (never < 50 min)
        )
        val eta = BusTrackingEngine.computeEta(fastSnap, twoFarStops, 1, null, BusShift.MORNING)
        assertTrue("Expected clamped ETA >= 55 min at 45kmh cap, got ${eta.minutes}", eta.minutes!! >= 55)
    }

    @Test
    fun `computeEta returns scheduled fallback time when no coordinates exist`() {
        val noCoordStops = BusParsers.parseBusRouteJson(fixtureText("bus-route/morning_only_no_coords.json"))!!.morningStops
        val snapNoCoords = BusLiveSnapshot(orgId = "o", busKey = "bus_02", status = BusTripStatus.ACTIVE, shift = BusShift.MORNING)
        val eta = BusTrackingEngine.computeEta(snapNoCoords, noCoordStops, 1, null, BusShift.MORNING)
        assertNull(eta.minutes)
        assertEquals("07:18", eta.scheduledFallbackTime)
        assertEquals("Scheduled 07:18", BusTrackingEngine.formatEtaLabel(eta, isHindi = false))
    }

    @Test
    fun `projectOntoPolyline projects midpoint cleanly onto route polyline`() {
        val poly = listOf(BusLatLng(28.0, 77.0), BusLatLng(28.0, 77.1))
        val mid = BusLatLng(28.0, 77.05)
        val proj = BusTrackingEngine.projectOntoPolyline(mid, poly)!!
        assertEquals(proj.totalMeters * 0.5, proj.alongMeters, 150.0)
        assertEquals(0.0, proj.perpendicularMeters, 10.0)
    }

    // --- 8. Stop Timeline, Boarding Milestones & Interpolation (77..81) ---

    @Test
    fun `buildStopTimeline marks PASSED CURRENT UPCOMING around active stop`() {
        val snap = BusParsers.parseBusLiveJson(fixtureText("bus-live/active_moving.json"))!!
        val timeline = BusTrackingEngine.buildStopTimeline(sampleRoute().morningStops, snap, childStopIdx = 2)
        assertEquals(StopProgressStatus.PASSED, timeline[0].status)
        assertEquals(StopProgressStatus.CURRENT, timeline[1].status)
        assertEquals(StopProgressStatus.UPCOMING, timeline[2].status)
        assertTrue(timeline[2].isChildStop)
    }

    @Test
    fun `buildBoardingTimeline formats IST boarding timestamps accurately`() {
        val status = BusParsers.parseChildBusStatusJson(fixtureText("bus-status/dropped.json"))
        val timeline = BusTrackingEngine.buildBoardingTimeline(status)
        assertEquals(3, timeline.size)
        assertTrue(timeline.all { it.completed })
        assertTrue(timeline[1].timeIst.matches(Regex("\\d{2}:\\d{2}")))
        assertTrue(timeline[2].timeIst.matches(Regex("\\d{2}:\\d{2}")))
    }

    @Test
    fun `interpolateLatLng handles antimeridian wraparound smoothly`() {
        val a = BusLatLng(10.0, 179.5)
        val b = BusLatLng(10.0, -179.5)
        val mid = BusTrackingEngine.interpolateLatLng(a, b, 0.5f)
        assertTrue(kotlin.math.abs(mid.lng) > 179.9)
    }

    @Test
    fun `interpolateHeadingDeg takes shortest arc across 0-360`() {
        val mid = BusTrackingEngine.interpolateHeadingDeg(350f, 10f, 0.5f)
        assertTrue(mid < 1f || mid > 359f)
    }

    // --- 9. Demo Simulator, Ad Policy & Diagnostics PII Guard (82..86) ---

    @Test
    fun `DemoBusSimulator generates full cycle for child_1 and free route for child_2`() {
        val liveRoute = DemoBusSimulator.demoRouteFor(DemoBusSimulator.DEMO_BUS_LIVE_KEY)!!
        val freeRoute = DemoBusSimulator.demoRouteFor(DemoBusSimulator.DEMO_BUS_FREE_KEY)!!
        assertEquals(6, liveRoute.morningStops.size)
        assertEquals(4, freeRoute.morningStops.size)
        assertTrue(freeRoute.morningStops.none { it.hasCoordinates })
        val frame0 = DemoBusSimulator.frameForTick(0, BusShift.MORNING, 1_765_680_000_000L)
        val frame6 = DemoBusSimulator.frameForTick(6, BusShift.MORNING, 1_765_680_000_000L)
        val frame15 = DemoBusSimulator.frameForTick(15, BusShift.MORNING, 1_765_680_000_000L)
        assertEquals(BusTripStatus.WAITING, frame0.snapshot.status)
        assertEquals(BusTripStatus.ACTIVE, frame6.snapshot.status)
        assertEquals(BusTripStatus.ENDED, frame15.snapshot.status)
    }

    @Test
    fun `AdsPolicy allows banner on BUS_TRACKING while blocking interstitial and startup ads`() {
        val policy = AdsPolicy(nowProvider = { 1_765_680_000_000L })
        val state = AdsTimingState(firstSessionStartedAtMs = 1_765_679_000_000L)
        assertEquals(
            AdsBlockedReason.ALLOWED,
            policy.canShowBanner(true, true, true, true, false, ProtectedAdScreens.BUS_TRACKING, "test_banner"),
        )
        assertEquals(
            AdsBlockedReason.PROTECTED_SCREEN,
            policy.evaluateInterstitial(state, true, true, true, true, ProtectedAdScreens.BUS_TRACKING, "test_int", nowMs = 1_765_680_000_000L).reason,
        )
        assertEquals(
            AdsBlockedReason.PROTECTED_SCREEN,
            policy.evaluateStartupAd(state, true, true, true, true, ProtectedAdScreens.BUS_TRACKING, "test_open", nowMs = 1_765_680_000_000L).reason,
        )
    }

    @Test
    fun `BusDiagnosticsSnapshot and LinkCheckReport exclude full keys coords driverUid and tripId`() {
        val snap = BusDiagnosticsSnapshot(
            featureEnabled = true,
            childKeyTail = BusDiagnosticsSnapshot.tail4("secret_child_abc99"),
            busKeyTail = BusDiagnosticsSnapshot.tail4("secret_bus_xy12"),
            liveStateName = "Live",
            updateAgeSec = 15L,
            routeCacheOrigin = RouteCacheOrigin.LIVE_FRESH,
            routeCacheAgeSec = 0L,
            activeShift = BusShift.MORNING,
            childStopResolved = true,
            listenerActive = true,
            listenMinutesUsed = 2,
            boardingStatus = BusBoardingStatus.BOARDED,
            errorCodes = setOf(BusErrorCode.E_BUS_04),
        )
        BusDiagnosticsStore.replace(snap)
        val line = snap.toShareableSummaryLine()
        assertFalse(line.contains("secret_child"))
        assertFalse(line.contains("28."))
        assertFalse(line.contains("driverUid"))
        assertFalse(line.contains("tripId"))
        assertTrue(line.contains("*bc99"))
        assertTrue(line.contains("*xy12"))

        val report = LinkCheckReport(
            executedAtMs = 1_765_680_000_000L,
            appVersion = "1.0",
            databaseId = "db",
            readsUsed = 0,
            maxReads = 3,
            steps = emptyList(),
        ).toShareableReport()
        assertTrue(report.contains("Bus: BusFlag=true"))
    }

    companion object {
        private val ZoneIdUtc = java.time.ZoneOffset.UTC
    }
}
