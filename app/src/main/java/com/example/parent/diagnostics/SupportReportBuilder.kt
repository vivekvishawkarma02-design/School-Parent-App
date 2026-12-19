package com.example.parent.diagnostics

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Tracks the last successful server-backed sync timestamp in memory so the support report can
 * emit an age bucket without storing personal data or adding preferences.
 */
object LastSyncTracker {
    @Volatile
    private var lastSyncAtMs: Long = 0L

    fun record(nowMs: Long = System.currentTimeMillis()) {
        if (nowMs > 0L) {
            lastSyncAtMs = nowMs
        }
    }

    fun current(): Long = lastSyncAtMs

    fun clear() {
        lastSyncAtMs = 0L
    }
}

/**
 * Strict non-PII snapshot used to build a user-initiated support report.
 * Never includes names, phones, emails, school names, IDs, tokens, UIDs, marks, or fees.
 */
data class SupportReportInput(
    val versionName: String,
    val versionCode: Int,
    val buildType: String,
    val androidSdk: Int,
    val deviceModel: String,
    val language: String,
    val theme: String,
    val appLockEnabled: Boolean,
    val isOnline: Boolean,
    val linkedChildrenCount: Int,
    val dataSourceMode: String,
    val busLiveFlagEnabled: Boolean,
    val busContractV11FlagEnabled: Boolean,
    val lastSyncAtMs: Long,
    val nowMs: Long,
    val optionalNote: String = "",
    val entries: List<MaskedErrorEntry> = emptyList(),
)

/**
 * Pure-Kotlin builder producing a strictly scrubbed plain-text support report.
 * Uses [SimpleDateFormat] with Asia/Kolkata timezone so it runs safely on minSdk 24+ and JVM tests.
 */
object SupportReportBuilder {
    const val MAX_NOTE_LENGTH: Int = CrashLogScrubber.NOTE_MAX_LENGTH
    const val MAX_REPORT_ENTRIES: Int = MaskedErrorLog.MAX_ENTRIES

    private const val FIVE_MINUTES_MS: Long = 5L * 60_000L
    private const val ONE_HOUR_MS: Long = 60L * 60_000L
    private const val IST_ZONE_ID: String = "Asia/Kolkata"
    private const val IST_PATTERN: String = "dd MMM yyyy, hh:mm a"

    fun formatLastSyncBucket(lastSyncAtMs: Long, nowMs: Long): String {
        if (lastSyncAtMs <= 0L) return "never"
        val ageMs = (nowMs - lastSyncAtMs).coerceAtLeast(0L)
        return when {
            ageMs < FIVE_MINUTES_MS -> "< 5 min"
            ageMs < ONE_HOUR_MS -> "< 1 h"
            else -> "older"
        }
    }

    fun formatIstTimestamp(epochMs: Long): String {
        if (epochMs <= 0L) return "unknown"
        val formatter = SimpleDateFormat(IST_PATTERN, Locale.US).apply {
            timeZone = TimeZone.getTimeZone(IST_ZONE_ID)
        }
        return formatter.format(Date(epochMs))
    }

    fun sanitizeNote(raw: String?): String = CrashLogScrubber.scrubNote(raw, MAX_NOTE_LENGTH)

    fun build(input: SupportReportInput): String {
        val safeVersion = CrashLogScrubber.scrubOneLine(input.versionName, 24).ifBlank { "unknown" }
        val safeBuildType = CrashLogScrubber.scrubOneLine(input.buildType, 16).ifBlank { "unknown" }
        val safeModel = CrashLogScrubber.scrubOneLine(input.deviceModel, 48).ifBlank { "unknown" }
        val safeLanguage = CrashLogScrubber.scrubOneLine(input.language, 16).ifBlank { "unknown" }
        val safeTheme = CrashLogScrubber.scrubOneLine(input.theme, 16).ifBlank { "unknown" }
        val safeMode = if (input.dataSourceMode.equals("LIVE", ignoreCase = true)) "LIVE" else "DEMO"
        val safeChildCount = input.linkedChildrenCount.coerceAtLeast(0)
        val syncBucket = formatLastSyncBucket(input.lastSyncAtMs, input.nowMs)
        val safeNote = sanitizeNote(input.optionalNote)
        val recentEntries = input.entries.takeLast(MAX_REPORT_ENTRIES)

        return buildString {
            appendLine("School Parent Support Report")
            appendLine("App: $safeVersion (${input.versionCode}) [$safeBuildType]")
            appendLine("Android SDK: ${input.androidSdk}")
            appendLine("Device: $safeModel")
            appendLine("Language: $safeLanguage")
            appendLine("Theme: $safeTheme")
            appendLine("App lock: ${yesNo(input.appLockEnabled)}")
            appendLine("Network: ${if (input.isOnline) "online" else "offline"}")
            appendLine("Linked children: $safeChildCount")
            appendLine("Data source: $safeMode")
            appendLine(
                "Flags: bus_live=${onOff(input.busLiveFlagEnabled)}, " +
                    "bus_v11=${onOff(input.busContractV11FlagEnabled)}",
            )
            appendLine("Last sync: $syncBucket")
            if (safeNote.isNotEmpty()) {
                appendLine()
                appendLine("Note:")
                appendLine(safeNote)
            }
            appendLine()
            appendLine("Recent errors (${recentEntries.size}):")
            if (recentEntries.isEmpty()) {
                append("None")
            } else {
                recentEntries.forEachIndexed { index, entry ->
                    val ts = formatIstTimestamp(entry.timestampMs)
                    val code = MaskedErrorLog.normalizeErrorCode(entry.errorCode)
                    val area = CrashLogScrubber.scrubOneLine(
                        entry.areaTag,
                        MaskedErrorLog.MAX_AREA_LENGTH,
                    ).ifBlank { "general" }
                    val hint = CrashLogScrubber.scrubOneLine(
                        entry.hint,
                        MaskedErrorLog.MAX_HINT_LENGTH,
                    ).ifBlank { code }
                    append("[$ts IST] $code ($area): $hint")
                    if (index < recentEntries.lastIndex) appendLine()
                }
            }
        }
    }

    private fun yesNo(value: Boolean): String = if (value) "yes" else "no"
    private fun onOff(value: Boolean): String = if (value) "on" else "off"
}
