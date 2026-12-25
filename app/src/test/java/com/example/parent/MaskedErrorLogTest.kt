package com.example.parent

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.parent.bus.BusDiagnosticsSnapshot
import com.example.parent.bus.BusDiagnosticsStore
import com.example.parent.bus.BusErrorCode
import com.example.parent.data.DataErrorKind
import com.example.parent.data.LinkErrorCode
import com.example.parent.data.LinkFlowErrorMapper
import com.example.parent.diagnostics.CrashLogScrubber
import com.example.parent.diagnostics.FirebaseCrashReporter
import com.example.parent.diagnostics.MaskedErrorLog
import com.example.parent.diagnostics.MaskedErrorLogRegistry
import com.example.parent.model.AppLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MaskedErrorLogTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences(MaskedErrorLog.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        MaskedErrorLogRegistry.resetForTesting()
        BusDiagnosticsStore.reset()
    }

    @After
    fun tearDown() {
        MaskedErrorLogRegistry.resetForTesting()
        BusDiagnosticsStore.reset()
    }

    @Test
    fun `CrashLogScrubber strips emails, bare at, link tokens, paths, long IDs, phones, and digits`() {
        val raw = "Failed for parent@example.org, bad@, @host, @, " +
            "OrgPrivate01~ABCD2345, stray~tilde, " +
            "organisations/OrgPrivate01/childSummaries/studentSecret99, " +
            "/busLive/busSecret12, uid secretUserUid987654321, " +
            "firebase-uid-12345678, phone +91-98765-43210, digits 987654"
        val scrubbed = CrashLogScrubber.scrub(raw, maxLength = 500)

        assertFalse("Should not contain @: $scrubbed", scrubbed.contains("@"))
        assertFalse("Should not contain ~: $scrubbed", scrubbed.contains("~"))
        assertFalse("Should not contain organisations/: $scrubbed", scrubbed.contains("organisations/", ignoreCase = true))
        assertFalse("Should not contain busLive/: $scrubbed", scrubbed.contains("busLive/", ignoreCase = true))
        assertFalse("Should not contain email domain: $scrubbed", scrubbed.contains("example.org"))
        assertFalse("Should not contain link token: $scrubbed", scrubbed.contains("OrgPrivate01"))
        assertFalse("Should not contain child key: $scrubbed", scrubbed.contains("studentSecret99"))
        assertFalse("Should not contain long UID: $scrubbed", scrubbed.contains("secretUserUid987654321"))
        assertFalse("Should not contain hyphenated UID: $scrubbed", scrubbed.contains("firebase-uid-12345678"))
        assertFalse("Should not contain phone: $scrubbed", scrubbed.contains("98765"))
        assertFalse("Should not contain 6-digit run: $scrubbed", scrubbed.contains("987654"))
        assertTrue(scrubbed.contains("[EMAIL]"))
        assertTrue(scrubbed.contains("[TOKEN]"))
        assertTrue(scrubbed.contains("[PATH]"))
        assertTrue(scrubbed.contains("[ID]"))
        assertTrue(scrubbed.contains("[NUMBER]"))

        // Short safe diagnostic tokens stay intact.
        assertEquals("AppCheck: ERROR (PLAY_INTEGRITY)", CrashLogScrubber.scrub("AppCheck: ERROR (PLAY_INTEGRITY)"))
        assertEquals("PERMISSION_DENIED", CrashLogScrubber.scrub("PERMISSION_DENIED"))
    }

    @Test
    fun `MaskedErrorLog enforces FIFO 20, scrubs hints to single 120-char line, persists, and clears`() {
        val prefs = app.getSharedPreferences(MaskedErrorLog.PREFS_NAME, Context.MODE_PRIVATE)
        val log = MaskedErrorLog(prefs = prefs, loadSynchronously = true)

        for (i in 1..25) {
            log.record(
                errorCode = "E-$i",
                areaTag = "sync",
                rawHint = "step $i\nline2\tparent@example.com " + "x".repeat(140),
                timestampMs = 1_000L + i,
            )
        }

        val entries = log.snapshot()
        assertEquals(20, entries.size)
        assertEquals("E-6", entries.first().errorCode)
        assertEquals("E-25", entries.last().errorCode)
        assertTrue(entries.all { it.hint.length <= MaskedErrorLog.MAX_HINT_LENGTH })
        assertTrue(entries.none { it.hint.contains('\n') || it.hint.contains('\r') || it.hint.contains('\t') })
        assertTrue(entries.none { it.hint.contains("@") })

        // Reload from SharedPreferences into a fresh instance.
        val reloaded = MaskedErrorLog(prefs = prefs, loadSynchronously = true)
        assertEquals(entries, reloaded.snapshot())

        // Clear wipes memory and SharedPreferences.
        reloaded.clear()
        assertTrue(reloaded.snapshot().isEmpty())
        assertTrue(prefs.getString(MaskedErrorLog.KEY_ENTRIES, null).isNullOrEmpty())
    }

    @Test
    fun `MaskedErrorLog recovers calmly from corrupted json and normalizes exception names`() {
        val prefs = app.getSharedPreferences(MaskedErrorLog.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(MaskedErrorLog.KEY_ENTRIES, "{not-valid-json").commit()

        val log = MaskedErrorLog(prefs = prefs, loadSynchronously = true)
        assertTrue(log.snapshot().isEmpty())

        log.recordException(
            IllegalArgumentException("Denied at organisations/o1/childSummaries/c1 for a@example.net"),
            areaTag = "link",
            timestampMs = 5_000L,
        )
        val entry = log.snapshot().single()
        assertEquals("IllegalArg", entry.errorCode)
        assertTrue(entry.errorCode.length <= MaskedErrorLog.MAX_ERROR_CODE_LENGTH)
        assertEquals("link", entry.areaTag)
        assertFalse(entry.hint.contains("organisations/"))
        assertFalse(entry.hint.contains("@"))
        assertFalse(entry.hint.contains("at com.example"))
    }

    @Test
    fun `FirebaseCrashReporter records locally even when crash report collection is OFF`() {
        val recorded = mutableListOf<Pair<String, String>>()
        val debugReporter = FirebaseCrashReporter(
            isDebugBuild = true,
            crashlyticsProvider = { null },
            localRecorder = { t, area -> recorded.add((t.javaClass.simpleName) to area) },
        )
        assertFalse(debugReporter.isCollectionEnabled())
        debugReporter.recordNonFatal(IllegalStateException("local failure"), "sync")
        assertEquals(listOf("IllegalStateException" to "sync"), recorded)

        val releaseOptOut = FirebaseCrashReporter(
            isDebugBuild = false,
            crashlyticsProvider = { null },
            localRecorder = { t, area -> recorded.add((t.javaClass.simpleName) to area) },
        )
        releaseOptOut.setCollectionEnabled(false)
        assertFalse(releaseOptOut.isCollectionEnabled())
        releaseOptOut.recordNonFatal(RuntimeException("opt out failure"), "bus")
        assertEquals(2, recorded.size)
        assertEquals("bus", recorded.last().second)

        // Throwing localRecorder never crashes caller.
        val resilient = FirebaseCrashReporter(
            isDebugBuild = true,
            crashlyticsProvider = { null },
            localRecorder = { _, _ -> throw IllegalStateException("boom") },
        )
        resilient.recordNonFatal(RuntimeException("x"), "area")
    }

    @Test
    fun `BusDiagnosticsStore and LinkFlowErrorMapper record masked entries without flooding`() {
        val firstCode = BusErrorCode.entries.first()
        val snap = BusDiagnosticsSnapshot(liveStateName = "ERROR_STATE", errorCodes = setOf(firstCode))
        BusDiagnosticsStore.replace(snap)
        BusDiagnosticsStore.replace(snap) // duplicate tick must not append again
        assertEquals(1, MaskedErrorLogRegistry.snapshot().size)
        assertEquals(firstCode.code, MaskedErrorLogRegistry.snapshot().first().errorCode)
        assertEquals("bus", MaskedErrorLogRegistry.snapshot().first().areaTag)

        val linkCode = LinkErrorCode.entries.first()
        LinkFlowErrorMapper.formatWithCode(app, AppLanguage.ENGLISH, linkCode)
        assertEquals(2, MaskedErrorLogRegistry.snapshot().size)
        assertEquals(linkCode.code, MaskedErrorLogRegistry.snapshot().last().errorCode)
        assertEquals("link", MaskedErrorLogRegistry.snapshot().last().areaTag)

        assertEquals("E-DATA-01", MaskedErrorLogRegistry.dataErrorCode(DataErrorKind.PERMISSION_DENIED))
        assertEquals("IDX-01", MaskedErrorLogRegistry.dataErrorCode(DataErrorKind.MISSING_INDEX))
        assertEquals("E-DATA-02", MaskedErrorLogRegistry.dataErrorCode(DataErrorKind.TIMEOUT_OR_OFFLINE))
        assertEquals("E-DATA-03", MaskedErrorLogRegistry.dataErrorCode(DataErrorKind.GENERIC))
    }
}
