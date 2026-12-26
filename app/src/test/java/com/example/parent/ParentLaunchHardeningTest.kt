package com.example.parent

import android.app.Application
import android.os.SystemClock
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.parent.bus.BusParsers
import com.example.parent.bus.BusShift
import com.example.parent.data.CachedBusRouteRecord
import com.example.parent.data.NoticeUnreadStore
import com.example.parent.data.PreferencesRepository
import com.example.parent.diagnostics.LocalStateWiper
import com.example.parent.model.AppLockGraceDelay
import com.example.parent.security.AppLockStateMachine
import com.example.parent.security.BiometricAuthResult
import java.io.File
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

/**
 * Focused JVM/Robolectric tests verifying launch-hardening fixes:
 * - Main M17 `busRoutes` structured `shifts` parsing, `order in 0..200`, and `timeLabel`
 * - `parseBusLive` `speedKmh` fallback and gated `nextStopOrder` (only when `atStop == true` and not ENDED)
 * - Expanded PII key stripping across `busLive` and `busRoutes`
 * - `AppLockStateMachine` monotonic `SystemClock.elapsedRealtime()` default clock
 * - `MainActivity` `FLAG_SECURE` bound to `uiState.appLock.isEnabled`
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ParentLaunchHardeningTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `parseBusRoute parses Main M17 shifts objects with order 0 and timeLabel without top-level names`() {
        val raw = mapOf(
            "schemaVersion" to 1,
            "orgId" to "org_m17",
            "busKey" to "bus_m17",
            "shifts" to listOf(
                mapOf(
                    "shift" to "MORNING",
                    "stops" to listOf(
                        mapOf("order" to 0, "stopId" to "s0", "name" to "Depot", "timeLabel" to "06:55 AM"),
                        mapOf("order" to 200, "stopId" to "s200", "name" to "School Gate", "timeLabel" to "07:45 AM", "lat" to 28.61, "lng" to 77.21),
                    ),
                ),
                mapOf(
                    "shift" to "EVENING",
                    "stops" to listOf(
                        mapOf("order" to 0, "stopId" to "e0", "name" to "School Gate", "timeLabel" to "02:00 PM"),
                        mapOf("order" to 1, "stopId" to "e1", "name" to "Sector 10", "timeLabel" to "02:30 PM"),
                    ),
                ),
            ),
        )

        val route = requireNotNull(BusParsers.parseBusRoute(raw))
        assertEquals(listOf(BusShift.MORNING, BusShift.EVENING), route.shifts)
        assertEquals(2, route.morningStops.size)
        assertEquals(0, route.morningStops[0].order)
        assertEquals("06:55 AM", route.morningStops[0].scheduledTime)
        assertEquals(200, route.morningStops[1].order)
        assertEquals("07:45 AM", route.morningStops[1].scheduledTime)
        assertTrue(route.morningStops[1].hasCoordinates)
        assertEquals(2, route.eveningStops.size)
        assertEquals("02:00 PM", route.eveningStops[0].scheduledTime)
        assertEquals("02:30 PM", route.eveningStops[1].scheduledTime)
    }

    @Test
    fun `parseBusLive falls back to speedKmh in 0 to 150 range and rejects out-of-range values`() {
        val ok = BusParsers.parseBusLive(
            mapOf("status" to "ACTIVE", "speedKmh" to 36.0),
        )!!
        assertEquals(10.0, ok.speedMps!!, 0.001)

        val preferMps = BusParsers.parseBusLive(
            mapOf("status" to "ACTIVE", "speedMps" to 8.0, "speedKmh" to 90.0),
        )!!
        assertEquals(8.0, preferMps.speedMps!!, 0.001)

        val tooFast = BusParsers.parseBusLive(
            mapOf("status" to "ACTIVE", "speedKmh" to 151.0),
        )!!
        assertNull(tooFast.speedMps)

        val negative = BusParsers.parseBusLive(
            mapOf("status" to "ACTIVE", "speedKmh" to -5.0),
        )!!
        assertNull(negative.speedMps)
    }

    @Test
    fun `parseBusLive uses nextStopOrder only when atStop is true and status is not ENDED`() {
        val arrived = BusParsers.parseBusLive(
            mapOf("status" to "ACTIVE", "atStop" to true, "nextStopOrder" to 4),
        )!!
        assertEquals(4, arrived.atStopOrder)

        val approaching = BusParsers.parseBusLive(
            mapOf("status" to "ACTIVE", "atStop" to false, "nextStopOrder" to 4),
        )!!
        assertNull(approaching.atStopOrder)

        val missingFlag = BusParsers.parseBusLive(
            mapOf("status" to "ACTIVE", "nextStopOrder" to 4),
        )!!
        assertNull(missingFlag.atStopOrder)

        val ended = BusParsers.parseBusLive(
            mapOf("status" to "ENDED", "atStop" to true, "nextStopOrder" to 4),
        )!!
        assertNull(ended.atStopOrder)
    }

    @Test
    fun `BusParsers strips all extended driver conductor contractor and guardian PII keys`() {
        val sensitiveKeys = listOf(
            "driverPhone",
            "helperPhone",
            "conductorName",
            "conductorPhone",
            "driverLicenceNo",
            "licenceNo",
            "licenseNo",
            "ownerContractorName",
            "ownerContractorPhone",
            "mobile",
            "phone",
            "secondMobile",
            "guardianPhone",
            "guardianUids",
        )
        val raw = mutableMapOf<String, Any?>(
            "status" to "ACTIVE",
            "meta" to mapOf(
                "driverPhone" to "nested_driver_phone",
                "secondMobile" to "nested_second_mobile",
                "guardianPhone" to "nested_guardian_phone",
                "safeKey" to "keep_me",
            ),
            "shifts" to listOf(
                mapOf(
                    "shift" to "MORNING",
                    "conductorPhone" to "nested_list_conductor_phone",
                ),
            ),
        )
        sensitiveKeys.forEachIndexed { idx, key -> raw[key] = "secret_value_${idx}_$key" }

        val cleaned = BusParsers.stripSensitiveKeys(raw)
        sensitiveKeys.forEach { key ->
            assertFalse("Expected $key to be stripped", cleaned.containsKey(key))
        }
        assertEquals("ACTIVE", cleaned["status"])
        val cleanedMeta = cleaned["meta"] as Map<*, *>
        assertFalse(cleanedMeta.containsKey("driverPhone"))
        assertFalse(cleanedMeta.containsKey("secondMobile"))
        assertFalse(cleanedMeta.containsKey("guardianPhone"))
        assertEquals("keep_me", cleanedMeta["safeKey"])
        val cleanedShifts = cleaned["shifts"] as List<*>
        val firstShift = cleanedShifts[0] as Map<*, *>
        assertFalse(firstShift.containsKey("conductorPhone"))
        assertEquals("MORNING", firstShift["shift"])

        val liveJson = """{"status":"ACTIVE","driverPhone":"9999999999","secondMobile":"8888888888","guardianPhone":"7777777777","guardianUids":["u1"],"speedKmh":18.0}"""
        val live = requireNotNull(BusParsers.parseBusLiveJson(liveJson))
        assertFalse(live.toString().contains("9999999999"))
        assertFalse(live.toString().contains("8888888888"))
        assertFalse(live.toString().contains("7777777777"))
        assertEquals(5.0, requireNotNull(live.speedMps), 0.001)
    }

    @Test
    fun `AppLockStateMachine default clock uses monotonic elapsedRealtime`() {
        val machine = AppLockStateMachine()
        machine.syncPreferences(
            enabled = true,
            graceDelay = AppLockGraceDelay.SECONDS_30,
            isAuthenticatedSession = true,
        )
        machine.onSessionReady(isAuthenticatedSession = true, justCompletedInteractiveSignIn = false)
        machine.onAuthenticationResult(BiometricAuthResult.Success, wasEnableFlow = false)
        assertFalse(machine.state.value.isLocked)

        val startElapsed = SystemClock.elapsedRealtime()
        machine.onBackgrounded(isAuthenticatedSession = true)

        // Advance monotonic clock past 30s grace delay
        ShadowSystemClock.advanceBy(Duration.ofSeconds(31))
        assertTrue(SystemClock.elapsedRealtime() >= startElapsed + 31_000L)
        machine.onForegrounded(isAuthenticatedSession = true)
        assertTrue("Monotonic elapsedRealtime must trigger lock after 31s", machine.state.value.isLocked)

        // Unlock again and confirm < 30s stays unlocked
        machine.onAuthenticationResult(BiometricAuthResult.Success, wasEnableFlow = false)
        machine.onBackgrounded(isAuthenticatedSession = true)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(10))
        machine.onForegrounded(isAuthenticatedSession = true)
        assertFalse("10s background should stay unlocked under 30s grace delay", machine.state.value.isLocked)
    }

    @Test
    fun `MainActivity enables FLAG_SECURE whenever App Lock is enabled on MAIN screen`() {
        val candidates = listOf(
            File("src/main/java/com/example/parent/MainActivity.kt"),
            File("app/src/main/java/com/example/parent/MainActivity.kt"),
        )
        val source = candidates.first { it.exists() }.readText()
        assertTrue(
            "MainActivity must bind FLAG_SECURE to uiState.appLock.isEnabled",
            source.contains("uiState.currentScreen == AppScreen.MAIN && uiState.appLock.isEnabled"),
        )
    }

    @Test
    fun `LocalStateWiper clearChildSessionStores wipes notice unread, homework tokens, and bus route cache`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val file = File(tempFolder.newFolder(), "launch_hardening_test.preferences_pb")
            val dataStore = PreferenceDataStoreFactory.create(scope = dsScope, produceFile = { file })
            val prefs = PreferencesRepository(dataStore)
            val unread = NoticeUnreadStore(app)
            unread.markRead("u1", "c_unlink", "n1")
            unread.markDiaryRead("u1", "c_unlink", "d1")
            prefs.setHomeworkDone("c_unlink", "hw1", true)
            prefs.saveCachedBusRoute(
                "org1",
                "bus1",
                CachedBusRouteRecord(
                    routeJson = """{"busKey":"bus1","morningStops":[{"order":1,"name":"Gate"}]}""",
                    updatedAtMs = 1_000L,
                    fetchedAtMs = 2_000L,
                ),
            )

            LocalStateWiper.clearChildSessionStores(
                context = app,
                uid = "u1",
                childId = "c_unlink",
                preferences = prefs,
                orgId = "org1",
                busKey = "bus1",
            )

            assertFalse(unread.readIds("u1", "c_unlink").contains("n1"))
            assertFalse(unread.readDiaryIds("u1", "c_unlink").contains("d1"))
            val tokens = prefs.completedHomeworkTokensFlow.first()
            assertTrue(PreferencesRepository.extractEntryIdsForChild(tokens, "c_unlink").isEmpty())
            assertNull(prefs.getCachedBusRoute("org1", "bus1"))
        } finally {
            dsScope.cancel()
        }
    }
}
