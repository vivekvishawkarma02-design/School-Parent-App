package com.example.parent

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.parent.bus.BusBoardingStatus
import com.example.parent.bus.BusTrackingEngine
import com.example.parent.bus.ChildBusStatus
import com.example.parent.bus.ChildBusStatusDocSource
import com.example.parent.bus.ChildBusStatusFetchResult
import com.example.parent.bus.ChildBusStatusReader
import com.example.parent.data.CachedBusRouteRecord
import com.example.parent.data.NoticeUnreadStore
import com.example.parent.data.PreferencesRepository
import java.io.File
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SessionCacheCleanupTest {

    @Test
    fun `ChildBusStatusReader clearCache drops cached entries so next read fetches from server`() = runBlocking {
        var fetches = 0
        val source = object : ChildBusStatusDocSource {
            override suspend fun getStatusDocument(
                orgId: String,
                docId: String,
                dateKeyIst: String,
            ): ChildBusStatusFetchResult {
                fetches++
                return ChildBusStatusFetchResult.Success(
                    ChildBusStatus(dateKeyIst = dateKeyIst, status = BusBoardingStatus.BOARDED),
                )
            }
        }
        var now = ZonedDateTime.of(2026, 12, 14, 8, 15, 0, 0, BusTrackingEngine.IST_ZONE)
            .toInstant()
            .toEpochMilli()
        val reader = ChildBusStatusReader(docSource = source, nowProvider = { now })

        val first = reader.getTodayStatus("org_1", "child_1", isOnline = true)
        assertTrue(first.fetchedFromNetwork)
        assertEquals(1, fetches)

        now += 5_000L
        val throttled = reader.getTodayStatus("org_1", "child_1", isOnline = true)
        assertFalse(throttled.fetchedFromNetwork)
        assertTrue(throttled.coalesced)
        assertEquals(1, fetches)

        reader.clearCache()
        val afterClear = reader.getTodayStatus("org_1", "child_1", isOnline = true)
        assertTrue(afterClear.fetchedFromNetwork)
        assertEquals(2, fetches)
    }

    @Test
    fun `PreferencesRepository clearHomeworkTokensForChild and clearCachedBusRoute isolate unlinked child`() = runBlocking(Dispatchers.IO) {
        withTimeout(15_000L) {
            val prefsFile = File.createTempFile("session_cleanup_prefs_", ".preferences_pb").apply { delete() }
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val ds = PreferenceDataStoreFactory.create(scope = scope, produceFile = { prefsFile })
                val repo = PreferencesRepository(ds)

                repo.setHomeworkDone("child_1", "hw_1", true)
                repo.setHomeworkDone("child_2", "hw_2", true)
                repo.saveCachedBusRoute("org_1", "bus_1", CachedBusRouteRecord("{\"busKey\":\"bus_1\"}", 10L, 20L))
                repo.saveCachedBusRoute("org_1", "bus_2", CachedBusRouteRecord("{\"busKey\":\"bus_2\"}", 10L, 20L))

                repo.clearHomeworkTokensForChild("child_1")
                val remainingTokens = repo.completedHomeworkTokensFlow.first()
                assertTrue(PreferencesRepository.extractEntryIdsForChild(remainingTokens, "child_1").isEmpty())
                assertEquals(setOf("hw_2"), PreferencesRepository.extractEntryIdsForChild(remainingTokens, "child_2"))

                repo.clearCachedBusRoute("org_1", "bus_1")
                assertNull(repo.getCachedBusRoute("org_1", "bus_1"))
                assertNotNull(repo.getCachedBusRoute("org_1", "bus_2"))
            } finally {
                scope.cancel()
                scope.coroutineContext.job.join()
                prefsFile.delete()
            }
        }
    }

    @Test
    fun `NoticeUnreadStore clearChild wipes only the unlinked child read markers`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = NoticeUnreadStore(context)
        store.clearAll()

        store.markRead("uid_1", "child_1", "n_1")
        store.markDiaryRead("uid_1", "child_1", "d_1")
        store.markRead("uid_1", "child_2", "n_2")
        store.markDiaryRead("uid_1", "child_2", "d_2")

        store.clearChild("uid_1", "child_1")

        assertTrue(store.isUnread("uid_1", "child_1", "n_1"))
        assertTrue(store.isDiaryUnread("uid_1", "child_1", "d_1"))
        assertFalse(store.isUnread("uid_1", "child_2", "n_2"))
        assertFalse(store.isDiaryUnread("uid_1", "child_2", "d_2"))
        store.clearAll()
    }
}
