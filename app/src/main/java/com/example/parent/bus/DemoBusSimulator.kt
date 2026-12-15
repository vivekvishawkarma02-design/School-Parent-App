package com.example.parent.bus

import com.example.parent.model.TransportInfo

/**
 * Deterministic, offline-only demo simulator for "Where is my child's bus".
 * Produces zero Firestore reads/writes and simulates:
 * Waiting -> Live moving (stops 1..3) -> Arriving at child's stop (stop 4) -> Stale -> Ended.
 */
object DemoBusSimulator {

    const val DEMO_ORG_ID = "demo_org"
    const val DEMO_BUS_LIVE_KEY = "demo_bus_01"
    const val DEMO_BUS_FREE_KEY = "demo_bus_free"

    val demoChild1Transport = TransportInfo(
        busName = "Route 01",
        busNumber = "UP32-AB-1234",
        stopName = "Gomti Nagar Crossing",
        pickupTime = "07:42",
        busKey = DEMO_BUS_LIVE_KEY,
        stopId = "stop_4",
        pickupOrder = 4,
        dropOrder = 4,
        shift = "BOTH",
        dropTime = "14:25",
    )

    val demoChild2Transport = TransportInfo(
        busName = "Route 02",
        busNumber = "UP32-CD-5678",
        stopName = "Aliganj Sector C",
        pickupTime = "07:50",
        busKey = DEMO_BUS_FREE_KEY,
        stopId = "free_stop_2",
        pickupOrder = 2,
        dropOrder = 2,
        shift = "MORNING",
        dropTime = "14:30",
    )

    fun demoRouteFor(busKey: String): BusRoute? {
        return when (busKey) {
            DEMO_BUS_LIVE_KEY -> buildDemoLiveRoute()
            DEMO_BUS_FREE_KEY -> buildDemoFreeRoute()
            else -> null
        }
    }

    fun buildDemoLiveRoute(): BusRoute {
        val morning = listOf(
            BusRouteStop(1, "stop_1", "Patrakarpuram Chowk", "07:20", 26.8510, 80.9960),
            BusRouteStop(2, "stop_2", "Husariya Gate", "07:28", 26.8548, 80.9885),
            BusRouteStop(3, "stop_3", "Lohia Park Gate", "07:35", 26.8576, 80.9790),
            BusRouteStop(4, "stop_4", "Gomti Nagar Crossing", "07:42", 26.8608, 80.9702),
            BusRouteStop(5, "stop_5", "Polytechnic Tiraha", "07:49", 26.8662, 80.9615),
            BusRouteStop(6, "stop_6", "Demo School Campus", "08:00", 26.8710, 80.9520),
        )
        val evening = listOf(
            BusRouteStop(1, "stop_6", "Demo School Campus", "14:00", 26.8710, 80.9520),
            BusRouteStop(2, "stop_5", "Polytechnic Tiraha", "14:10", 26.8662, 80.9615),
            BusRouteStop(3, "stop_3", "Lohia Park Gate", "14:18", 26.8576, 80.9790),
            BusRouteStop(4, "stop_4", "Gomti Nagar Crossing", "14:25", 26.8608, 80.9702),
            BusRouteStop(5, "stop_2", "Husariya Gate", "14:33", 26.8548, 80.9885),
            BusRouteStop(6, "stop_1", "Patrakarpuram Chowk", "14:42", 26.8510, 80.9960),
        )
        return BusRoute(
            schemaVersion = 1,
            orgId = DEMO_ORG_ID,
            busKey = DEMO_BUS_LIVE_KEY,
            busName = "Route 01",
            busNumber = "UP32-AB-1234",
            shifts = listOf(BusShift.MORNING, BusShift.EVENING),
            morningStops = morning,
            eveningStops = evening,
            updatedAtMs = 1_797_244_800_000L,
        )
    }

    fun buildDemoFreeRoute(): BusRoute {
        val stops = listOf(
            BusRouteStop(1, "free_stop_1", "Kapoorthala Square", "07:40"),
            BusRouteStop(2, "free_stop_2", "Aliganj Sector C", "07:50"),
            BusRouteStop(3, "free_stop_3", "Purania Chauraha", "07:58"),
            BusRouteStop(4, "free_stop_4", "Demo School Campus", "08:10"),
        )
        return BusRoute(
            schemaVersion = 1,
            orgId = DEMO_ORG_ID,
            busKey = DEMO_BUS_FREE_KEY,
            busName = "Route 02",
            busNumber = "UP32-CD-5678",
            shifts = listOf(BusShift.MORNING),
            morningStops = stops,
            eveningStops = emptyList(),
            updatedAtMs = 1_797_244_800_000L,
        )
    }

    data class DemoTickFrame(
        val snapshot: BusLiveSnapshot,
        val boardingStatus: ChildBusStatus,
    )

    fun frameForTick(
        tick: Int,
        shift: BusShift,
        nowMs: Long,
    ): DemoTickFrame {
        val step = ((tick % 16) + 16) % 16
        val route = buildDemoLiveRoute()
        val stops = route.stopsForShift(shift)
        val dateKey = BusTrackingEngine.todayDateKeyIst(nowMs)
        val boardedAt = nowMs - 14 * 60_000L
        val droppedAt = nowMs - 2 * 60_000L

        return when (step) {
            0 -> DemoTickFrame(
                snapshot = BusLiveSnapshot(
                    orgId = DEMO_ORG_ID,
                    busKey = DEMO_BUS_LIVE_KEY,
                    status = BusTripStatus.WAITING,
                    shift = shift,
                    updatedAtMs = nowMs - 30_000L,
                ),
                boardingStatus = ChildBusStatus(
                    dateKeyIst = dateKey,
                    status = BusBoardingStatus.WAITING,
                    shift = shift,
                    stopName = "Gomti Nagar Crossing",
                    updatedAtMs = nowMs,
                ),
            )
            in 1..8 -> {
                // Smoothly moves from stop 1 toward stop 4 (child's stop is index 3)
                val progress = step / 8f
                val segmentCount = 3 // indices 0->1->2->3
                val scaled = progress * segmentCount
                val segIdx = scaled.toInt().coerceIn(0, segmentCount - 1)
                val frac = (scaled - segIdx).coerceIn(0f, 1f)
                val fromStop = stops[segIdx]
                val toStop = stops[segIdx + 1]
                val pos = BusTrackingEngine.interpolateLatLng(
                    fromStop.toLatLngOrNull() ?: BusLatLng(26.8510, 80.9960),
                    toStop.toLatLngOrNull() ?: BusLatLng(26.8608, 80.9702),
                    frac,
                )
                DemoTickFrame(
                    snapshot = BusLiveSnapshot(
                        orgId = DEMO_ORG_ID,
                        busKey = DEMO_BUS_LIVE_KEY,
                        status = BusTripStatus.ACTIVE,
                        shift = shift,
                        lat = pos.lat,
                        lng = pos.lng,
                        speedMps = 6.2,
                        headingDeg = 305.0,
                        accuracyM = 18.0,
                        atStopOrder = fromStop.order,
                        atStopId = fromStop.stopId,
                        atStopName = fromStop.name,
                        updatedAtMs = nowMs - 20_000L,
                    ),
                    boardingStatus = if (step >= 5) {
                        ChildBusStatus(
                            dateKeyIst = dateKey,
                            status = BusBoardingStatus.BOARDED,
                            boardedAtMs = boardedAt,
                            shift = shift,
                            stopName = "Gomti Nagar Crossing",
                            updatedAtMs = nowMs,
                        )
                    } else {
                        ChildBusStatus(
                            dateKeyIst = dateKey,
                            status = BusBoardingStatus.WAITING,
                            shift = shift,
                            stopName = "Gomti Nagar Crossing",
                            updatedAtMs = nowMs,
                        )
                    },
                )
            }
            in 9..11 -> {
                val childStop = stops.getOrNull(3) ?: stops.last()
                DemoTickFrame(
                    snapshot = BusLiveSnapshot(
                        orgId = DEMO_ORG_ID,
                        busKey = DEMO_BUS_LIVE_KEY,
                        status = BusTripStatus.ACTIVE,
                        shift = shift,
                        lat = childStop.lat,
                        lng = childStop.lng,
                        speedMps = 2.0,
                        headingDeg = 300.0,
                        accuracyM = 14.0,
                        atStopOrder = childStop.order,
                        atStopId = childStop.stopId,
                        atStopName = childStop.name,
                        updatedAtMs = nowMs - 10_000L,
                    ),
                    boardingStatus = ChildBusStatus(
                        dateKeyIst = dateKey,
                        status = BusBoardingStatus.BOARDED,
                        boardedAtMs = boardedAt,
                        shift = shift,
                        stopName = childStop.name,
                        updatedAtMs = nowMs,
                    ),
                )
            }
            in 12..13 -> {
                val stop5 = stops.getOrNull(4) ?: stops.last()
                DemoTickFrame(
                    snapshot = BusLiveSnapshot(
                        orgId = DEMO_ORG_ID,
                        busKey = DEMO_BUS_LIVE_KEY,
                        status = BusTripStatus.ACTIVE,
                        shift = shift,
                        lat = stop5.lat,
                        lng = stop5.lng,
                        speedMps = 5.5,
                        headingDeg = 310.0,
                        accuracyM = 24.0,
                        atStopOrder = stop5.order,
                        atStopId = stop5.stopId,
                        atStopName = stop5.name,
                        updatedAtMs = nowMs - 14 * 60_000L,
                    ),
                    boardingStatus = ChildBusStatus(
                        dateKeyIst = dateKey,
                        status = BusBoardingStatus.BOARDED,
                        boardedAtMs = boardedAt,
                        shift = shift,
                        stopName = "Gomti Nagar Crossing",
                        updatedAtMs = nowMs,
                    ),
                )
            }
            else -> DemoTickFrame(
                snapshot = BusLiveSnapshot(
                    orgId = DEMO_ORG_ID,
                    busKey = DEMO_BUS_LIVE_KEY,
                    status = BusTripStatus.ENDED,
                    shift = shift,
                    atStopOrder = stops.lastOrNull()?.order,
                    atStopId = stops.lastOrNull()?.stopId.orEmpty(),
                    atStopName = stops.lastOrNull()?.name.orEmpty(),
                    updatedAtMs = nowMs - 2 * 60_000L,
                ),
                boardingStatus = ChildBusStatus(
                    dateKeyIst = dateKey,
                    status = BusBoardingStatus.DROPPED,
                    boardedAtMs = boardedAt,
                    droppedAtMs = droppedAt,
                    shift = shift,
                    stopName = "Demo School Campus",
                    updatedAtMs = nowMs,
                ),
            )
        }
    }
}
