package com.example.parent

import android.os.SystemClock
import com.example.parent.bus.BusParsers
import com.example.parent.bus.BusShift
import com.example.parent.bus.BusTripStatus
import com.example.parent.model.AppLockGraceDelay
import com.example.parent.security.AppLockStateMachine
import com.example.parent.security.BiometricAuthResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.io.File
import java.time.Duration

/**
 * Verifies M17 wire compatibility in [BusParsers], extended PII stripping,
 * and App Lock security invariants (`FLAG_SECURE` when enabled + monotonic clock).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BusParsersM17AndSecurityHardeningTest {

    @Test
    fun `parseBusRoute parses Main M17 wire shape without busName or morningStops`() {
        val m17Payload = mapOf(
            "schemaVersion" to 1,
            "orgId" to "org_1",
            "busKey" to "bus_01",
            "vehicleClass" to "BUS",
            "updatedAtMs" to 1_765_000_000_000L,
            "shifts" to listOf(
                mapOf(
                    "shift" to "MORNING",
                    "stops" to listOf(
                        mapOf(
                            "order" to 0,
                            "stopId" to "stop_gate",
                            "name" to "North Gate",
                            "timeLabel" to "07:10",
                            "lat" to 28.6100,
                            "lng" to 77.2100,
                        ),
                        mapOf(
                            "order" to 1,
                            "stopId" to "stop_park",
                            "name" to "Central Park",
                            "timeLabel" to "07:25",
                        ),
                    ),
                ),
                mapOf(
                    "shift" to "EVENING",
                    "stops" to listOf(
                        mapOf(
                            "order" to 1,
                            "stopId" to "stop_park",
                            "name" to "Central Park",
                            "timeLabel" to "14:20",
                        ),
                    ),
                ),
            ),
        )

        val route = BusParsers.parseBusRoute(m17Payload)
        assertNotNull(route)
        assertEquals(listOf(BusShift.MORNING, BusShift.EVENING), route!!.shifts)
        assertEquals(2, route.morningStops.size)
        assertEquals(0, route.morningStops[0].order)
        assertEquals("North Gate", route.morningStops[0].name)
        assertEquals("07:10", route.morningStops[0].scheduledTime)
        assertTrue(route.morningStops[0].hasCoordinates)
        assertEquals(1, route.eveningStops.size)
        assertEquals("14:20", route.eveningStops[0].scheduledTime)
    }

    @Test
    fun `parseBusLive converts speedKmh to speedMps and maps nextStopOrder only when atStop is true`() {
        val arrivingSnap = BusParsers.parseBusLive(
            mapOf(
                "schemaVersion" to 1,
                "status" to "RUNNING",
                "shift" to "MORNING",
                "speedKmh" to 36,
                "nextStopOrder" to 3,
                "atStop" to true,
                "updatedAtMs" to 1_765_000_000_000L,
            ),
        )!!
        assertEquals(BusTripStatus.ACTIVE, arrivingSnap.status)
        assertEquals(10.0, arrivingSnap.speedMps!!, 0.01)
        assertEquals(3, arrivingSnap.atStopOrder)

        val movingSnap = BusParsers.parseBusLive(
            mapOf(
                "schemaVersion" to 1,
                "status" to "RUNNING",
                "speedKmh" to 72,
                "nextStopOrder" to 4,
                "atStop" to false,
            ),
        )!!
        assertEquals(20.0, movingSnap.speedMps!!, 0.01)
        assertNull(movingSnap.atStopOrder)

        val endedSnap = BusParsers.parseBusLive(
            mapOf(
                "schemaVersion" to 1,
                "status" to "ENDED",
                "speedKmh" to 50,
                "nextStopOrder" to 2,
                "atStop" to true,
            ),
        )!!
        assertNull(endedSnap.speedMps)
        assertNull(endedSnap.atStopOrder)
    }

    @Test
    fun `stripSensitiveKeys strips driver phone licence and guardian PII keys`() {
        val cleaned = BusParsers.stripSensitiveKeys(
            mapOf(
                "driverUid" to "uid_1",
                "driverPhone" to "+919876543210",
                "helperPhone" to "+919876543211",
                "conductorPhone" to "+919876543212",
                "driverLicenceNo" to "DL01-1234",
                "ownerContractorPhone" to "+919876543213",
                "guardianUids" to listOf("g1"),
                "status" to "RUNNING",
            ),
        )
        assertEquals(setOf("status"), cleaned.keys)
    }

    @Test
    fun `MainActivity enables FLAG_SECURE based on appLock isEnabled rather than isLocked`() {
        val candidates = listOf(
            File("src/main/java/com/example/parent/MainActivity.kt"),
            File("app/src/main/java/com/example/parent/MainActivity.kt"),
        )
        val mainActivity = candidates.first { it.exists() }.readText()
        assertTrue(mainActivity.contains("uiState.appLock.isEnabled"))
        assertFalse(mainActivity.contains("uiState.appLock.isLocked"))
        assertTrue(mainActivity.contains("FLAG_SECURE"))
        assertTrue(mainActivity.contains("clearFlags(WindowManager.LayoutParams.FLAG_SECURE)"))
    }

    @Test
    fun `AppLockStateMachine uses monotonic elapsedRealtime by default`() {
        ShadowSystemClock.advanceBy(Duration.ofSeconds(10))
        val machine = AppLockStateMachine()
        machine.syncPreferences(
            enabled = true,
            graceDelay = AppLockGraceDelay.SECONDS_30,
            isAuthenticatedSession = true,
        )
        machine.onSessionReady(isAuthenticatedSession = true, justCompletedInteractiveSignIn = false)
        machine.onAuthenticationResult(BiometricAuthResult.Success, wasEnableFlow = false)
        assertFalse(machine.state.value.isLocked)

        machine.onBackgrounded(isAuthenticatedSession = true)
        val start = SystemClock.elapsedRealtime()
        ShadowSystemClock.advanceBy(Duration.ofSeconds(31))
        assertTrue(SystemClock.elapsedRealtime() - start >= 30_000L)
        machine.onForegrounded(isAuthenticatedSession = true)
        assertTrue(machine.state.value.isLocked)
    }
}
