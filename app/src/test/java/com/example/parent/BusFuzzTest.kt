package com.example.parent

import com.example.parent.bus.BusLatLng
import com.example.parent.bus.BusLiveSnapshot
import com.example.parent.bus.BusParsers
import com.example.parent.bus.BusRouteStop
import com.example.parent.bus.BusShift
import com.example.parent.bus.BusTrackingEngine
import com.example.parent.bus.BusTripStatus
import com.example.parent.model.TransportInfo
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

/**
 * Deterministic seeded fuzz suites verifying zero crashes, strict bounds, coordinate invariants,
 * and sensitive-key stripping under hostile inputs:
 * - 350+ parser fuzz iterations
 * - 450+ ETA/distance/polyline fuzz iterations
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BusFuzzTest {

    @Test
    fun `fuzz parsers with 350+ malformed maps and JSON inputs without exceptions or invalid outputs`() {
        val rng = Random(20261214L)
        val weirdValues: List<Any?> = listOf(
            null, "", "   ", "NaN", "Infinity", "-Infinity", "null", "undefined",
            Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY,
            -999.0, 999.0, -181.0, 181.0, 90.0001, -90.0001,
            0, -1, 1_000_000_000L, Long.MAX_VALUE, Long.MIN_VALUE,
            true, false, listOf(1, 2, 3), mapOf("nested" to "x"),
            "MORNING", "EVENING", "BOTH", "UNKNOWN", "ACTIVE", "ENDED", "WAITING",
        )

        repeat(360) { iteration ->
            val rawMap = linkedMapOf<String, Any?>(
                "schemaVersion" to weirdValues[rng.nextInt(weirdValues.size)],
                "orgId" to weirdValues[rng.nextInt(weirdValues.size)],
                "busKey" to weirdValues[rng.nextInt(weirdValues.size)],
                "driverUid" to "sensitive_driver_$iteration",
                "tripId" to "sensitive_trip_$iteration",
                "status" to weirdValues[rng.nextInt(weirdValues.size)],
                "shift" to weirdValues[rng.nextInt(weirdValues.size)],
                "lat" to weirdValues[rng.nextInt(weirdValues.size)],
                "lng" to weirdValues[rng.nextInt(weirdValues.size)],
                "speedMps" to weirdValues[rng.nextInt(weirdValues.size)],
                "headingDeg" to weirdValues[rng.nextInt(weirdValues.size)],
                "accuracyM" to weirdValues[rng.nextInt(weirdValues.size)],
                "atStopOrder" to weirdValues[rng.nextInt(weirdValues.size)],
                "updatedAtMs" to weirdValues[rng.nextInt(weirdValues.size)],
            )

            val live = BusParsers.parseBusLive(rawMap, orgIdFallback = "org1", busKeyFallback = "bus1")
            if (live != null) {
                assertTrue(live.schemaVersion > 0)
                if (live.hasCoordinates) {
                    val lat = live.lat!!
                    val lng = live.lng!!
                    assertTrue(lat in -90.0..90.0 && lat.isFinite())
                    assertTrue(lng in -180.0..180.0 && lng.isFinite())
                }
                if (live.status == BusTripStatus.ENDED) {
                    assertTrue(!live.hasCoordinates)
                }
                live.speedMps?.let { assertTrue(it in 0.0..80.0 && it.isFinite()) }
                live.headingDeg?.let { assertTrue(it in 0.0..360.0 && it.isFinite()) }
                assertTrue(!live.toString().contains("sensitive_driver_"))
                assertTrue(!live.toString().contains("sensitive_trip_"))
            }

            val stopCount = rng.nextInt(0, 55)
            val stops = (0 until stopCount).map { idx ->
                mapOf(
                    "order" to weirdValues[rng.nextInt(weirdValues.size)],
                    "stopId" to weirdValues[rng.nextInt(weirdValues.size)],
                    "name" to weirdValues[rng.nextInt(weirdValues.size)],
                    "scheduledTime" to weirdValues[rng.nextInt(weirdValues.size)],
                    "lat" to weirdValues[rng.nextInt(weirdValues.size)],
                    "lng" to weirdValues[rng.nextInt(weirdValues.size)],
                )
            }
            val route = BusParsers.parseBusRoute(
                mapOf(
                    "schemaVersion" to weirdValues[rng.nextInt(weirdValues.size)],
                    "busName" to weirdValues[rng.nextInt(weirdValues.size)],
                    "shifts" to List(rng.nextInt(0, 6)) { weirdValues[rng.nextInt(weirdValues.size)] },
                    "morningStops" to stops,
                    "eveningStops" to stops,
                ),
            )
            if (route != null) {
                assertTrue(route.shifts.size <= BusParsers.MAX_ROUTE_SHIFTS)
                assertTrue(route.morningStops.size <= BusParsers.MAX_ROUTE_STOPS)
                assertTrue(route.eveningStops.size <= BusParsers.MAX_ROUTE_STOPS)
            }

            val status = BusParsers.parseChildBusStatus(
                mapOf(
                    "status" to weirdValues[rng.nextInt(weirdValues.size)],
                    "boardedAtMs" to weirdValues[rng.nextInt(weirdValues.size)],
                    "droppedAtMs" to weirdValues[rng.nextInt(weirdValues.size)],
                    "shift" to weirdValues[rng.nextInt(weirdValues.size)],
                ),
                dateKeyFallback = "20261214",
            )
            assertTrue(status.dateKeyIst == "20261214" || status.dateKeyIst.isNotBlank())

            // Corrupt raw JSON string
            BusParsers.parseBusLiveJson("{bad:$iteration")
            BusParsers.parseBusRouteJson("[1,2,$iteration]")
        }
    }

    @Test
    fun `fuzz ETA and polyline projection with 450+ random geometries speeds and edge cases`() {
        val rng = Random(987654321L)
        val statuses = listOf(BusTripStatus.WAITING, BusTripStatus.ACTIVE, BusTripStatus.ENDED)
        val shifts = listOf(BusShift.MORNING, BusShift.EVENING)

        repeat(450) { iteration ->
            val baseLat = rng.nextDouble(-75.0, 75.0)
            val baseLng = rng.nextDouble(-179.0, 179.0)
            val stopCount = rng.nextInt(1, 15)
            val stops = (0 until stopCount).map { idx ->
                val withCoords = rng.nextFloat() > 0.15f
                BusRouteStop(
                    order = idx + 1,
                    stopId = "s_$idx",
                    name = "Stop $idx",
                    scheduledTime = "07:${10 + idx}",
                    lat = if (withCoords) (baseLat + idx * rng.nextDouble(-0.02, 0.02)).coerceIn(-89.9, 89.9) else null,
                    lng = if (withCoords) normalizeTestLng(baseLng + idx * rng.nextDouble(-0.02, 0.02)) else null,
                )
            }
            val childIdx = if (rng.nextFloat() > 0.1f) rng.nextInt(0, stopCount) else null
            val busHasCoords = rng.nextFloat() > 0.15f
            val speed = when (rng.nextInt(5)) {
                0 -> null
                1 -> 0.0
                2 -> 1.2
                3 -> rng.nextDouble(2.0, 25.0)
                else -> 60.0
            }
            val snap = BusLiveSnapshot(
                orgId = "org_fuzz",
                busKey = "bus_fuzz_$iteration",
                status = statuses[rng.nextInt(statuses.size)],
                shift = shifts[rng.nextInt(shifts.size)],
                lat = if (busHasCoords) (baseLat + rng.nextDouble(-0.05, 0.05)).coerceIn(-89.9, 89.9) else null,
                lng = if (busHasCoords) normalizeTestLng(baseLng + rng.nextDouble(-0.05, 0.05)) else null,
                speedMps = speed,
                atStopOrder = if (rng.nextBoolean()) rng.nextInt(1, stopCount + 1) else null,
                updatedAtMs = 1_765_680_000_000L - rng.nextLong(0L, 40 * 60_000L),
            )

            val eta = BusTrackingEngine.computeEta(
                snapshot = snap,
                stops = stops,
                childStopIdx = childIdx,
                transport = TransportInfo(pickupTime = "07:30", dropTime = "14:30"),
                shift = snap.shift,
            )
            assertTrue(eta.approximate)
            eta.minutes?.let { mins ->
                assertTrue("ETA minutes out of 0..120: $mins", mins in 0..BusTrackingEngine.MAX_ETA_MINUTES)
            }
            eta.remainingDistanceMeters?.let { dist ->
                assertTrue("Remaining distance invalid: $dist", dist.isFinite() && dist >= 0.0)
            }

            // Also verify interpolation boundedness
            val a = BusLatLng(baseLat, baseLng)
            val b = BusLatLng((baseLat + 0.05).coerceIn(-89.9, 89.9), normalizeTestLng(baseLng + 0.05))
            val interp = BusTrackingEngine.interpolateLatLng(a, b, rng.nextFloat())
            assertTrue(interp.lat in -90.0..90.0 && interp.lat.isFinite())
            assertTrue(interp.lng in -180.0..180.0 && interp.lng.isFinite())
            val heading = BusTrackingEngine.interpolateHeadingDeg(rng.nextFloat() * 720f - 180f, rng.nextFloat() * 720f - 180f, rng.nextFloat())
            assertTrue(heading in 0f..360f && heading.isFinite())
        }
    }

    private fun normalizeTestLng(raw: Double): Double {
        var x = raw % 360.0
        if (x > 180.0) x -= 360.0
        if (x < -180.0) x += 360.0
        return x.coerceIn(-180.0, 180.0)
    }
}
