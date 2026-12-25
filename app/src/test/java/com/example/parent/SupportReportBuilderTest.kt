package com.example.parent

import com.example.parent.diagnostics.MaskedErrorEntry
import com.example.parent.diagnostics.SupportReportBuilder
import com.example.parent.diagnostics.SupportReportInput
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupportReportBuilderTest {

    private val sixDigitRegex = Regex("""\d{6,}""")
    private val longIdRegex = Regex("""[A-Za-z0-9_\-]{20,}""")

    @Test
    fun `formatLastSyncBucket maps boundary ages accurately`() {
        val now = 10_000_000L
        assertEquals("never", SupportReportBuilder.formatLastSyncBucket(0L, now))
        assertEquals("never", SupportReportBuilder.formatLastSyncBucket(-100L, now))
        assertEquals("< 5 min", SupportReportBuilder.formatLastSyncBucket(now - 299_999L, now))
        assertEquals("< 5 min", SupportReportBuilder.formatLastSyncBucket(now + 10_000L, now))
        assertEquals("< 1 h", SupportReportBuilder.formatLastSyncBucket(now - 300_000L, now))
        assertEquals("< 1 h", SupportReportBuilder.formatLastSyncBucket(now - 3_599_999L, now))
        assertEquals("older", SupportReportBuilder.formatLastSyncBucket(now - 3_600_000L, now))
    }

    @Test
    fun `formatIstTimestamp converts UTC epoch to IST 12-hour format`() {
        val morningUtc = Instant.parse("2026-12-18T00:00:00Z").toEpochMilli()
        val eveningUtc = Instant.parse("2026-12-18T12:15:00Z").toEpochMilli()
        assertEquals("18 Dec 2026, 05:30 AM", SupportReportBuilder.formatIstTimestamp(morningUtc))
        assertEquals("18 Dec 2026, 05:45 PM", SupportReportBuilder.formatIstTimestamp(eveningUtc))
        assertEquals("unknown", SupportReportBuilder.formatIstTimestamp(0L))
    }

    @Test
    fun `build emits required fields, caps note and errors, and contains zero PII patterns`() {
        val now = Instant.parse("2026-12-18T06:00:00Z").toEpochMilli()
        val entries = (1..30).map { i ->
            MaskedErrorEntry(
                timestampMs = now - (30 - i) * 60_000L,
                errorCode = "E-DATA-$i",
                areaTag = "data",
                hint = "err $i user@example.com organisations/org9/childSummaries/c9 Org9~ZXCV2345 uidAbCdEfGhIjKlMnOpQr 9876543210",
            )
        }
        val noisyNote = "Cannot open fees for mom@example.net phone 9876543210 token Org9~ZXCV2345 " +
            "path organisations/org9/childSummaries/ch9 uid aBcDeFgHiJkLmNoPqRsTuVwXyZ " +
            "detail ".repeat(60)

        val report = SupportReportBuilder.build(
            SupportReportInput(
                versionName = "1.4.0",
                versionCode = 14,
                buildType = "release",
                androidSdk = 35,
                deviceModel = "Pixel 8",
                language = "hi",
                theme = "dark",
                appLockEnabled = true,
                isOnline = false,
                linkedChildrenCount = 2,
                dataSourceMode = "LIVE",
                busLiveFlagEnabled = false,
                busContractV11FlagEnabled = true,
                lastSyncAtMs = now - 120_000L,
                nowMs = now,
                optionalNote = noisyNote,
                entries = entries,
            ),
        )

        assertTrue(report.contains("App: 1.4.0 (14) [release]"))
        assertTrue(report.contains("Android SDK: 35"))
        assertTrue(report.contains("Device: Pixel 8"))
        assertTrue(report.contains("Language: hi"))
        assertTrue(report.contains("Theme: dark"))
        assertTrue(report.contains("App lock: yes"))
        assertTrue(report.contains("Network: offline"))
        assertTrue(report.contains("Linked children: 2"))
        assertTrue(report.contains("Data source: LIVE"))
        assertTrue(report.contains("Flags: bus_live=off, bus_v11=on"))
        assertTrue(report.contains("Last sync: < 5 min"))
        assertTrue(report.contains("Recent errors (20):"))
        assertTrue(report.contains("IST]"))
        assertFalse(report.contains("E-DATA-10 ("))
        assertTrue(report.contains("E-DATA-11 ("))
        assertTrue(report.contains("E-DATA-30 ("))

        // Zero PII patterns anywhere in the entire report.
        assertFalse("Found @ in report:\n$report", report.contains("@"))
        assertFalse("Found ~ in report:\n$report", report.contains("~"))
        assertFalse("Found organisations/ in report:\n$report", report.contains("organisations/", ignoreCase = true))
        assertFalse("Found 6+ digit run in report:\n$report", sixDigitRegex.containsMatchIn(report))
        assertFalse("Found 20+ char ID in report:\n$report", longIdRegex.containsMatchIn(report))

        // Note itself is capped at 280 chars.
        val noteSection = report.substringAfter("Note:\n").substringBefore("\n\nRecent errors")
        assertTrue("Note length ${noteSection.length} exceeded 280", noteSection.length <= 280)
    }

    @Test
    fun `build handles empty entries and DEMO mode cleanly`() {
        val report = SupportReportBuilder.build(
            SupportReportInput(
                versionName = "1.0.0",
                versionCode = 1,
                buildType = "debug",
                androidSdk = 24,
                deviceModel = "",
                language = "en",
                theme = "system",
                appLockEnabled = false,
                isOnline = true,
                linkedChildrenCount = -3,
                dataSourceMode = "FAKE",
                busLiveFlagEnabled = false,
                busContractV11FlagEnabled = false,
                lastSyncAtMs = 0L,
                nowMs = 1_000_000L,
            ),
        )
        assertTrue(report.contains("Device: unknown"))
        assertTrue(report.contains("App lock: no"))
        assertTrue(report.contains("Network: online"))
        assertTrue(report.contains("Linked children: 0"))
        assertTrue(report.contains("Data source: DEMO"))
        assertTrue(report.contains("Last sync: never"))
        assertTrue(report.contains("Recent errors (0):\nNone"))
        assertFalse(report.contains("Note:"))
    }
}
