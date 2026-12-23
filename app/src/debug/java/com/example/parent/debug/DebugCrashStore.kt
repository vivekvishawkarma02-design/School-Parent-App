package com.example.parent.debug

import android.content.Context
import android.os.Build
import com.example.parent.BuildConfig
import com.example.parent.diagnostics.CrashLogScrubber
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal object DebugCrashStore {
    const val CRASH_FILE_NAME = "debug_last_crash.txt"
    private const val MAX_MESSAGE_CHARS = 500
    private const val MAX_STACK_LINE_CHARS = 400
    private const val MAX_STACK_TOTAL_CHARS = 12_000

    fun resolveCrashFile(context: Context): File {
        val dir = runCatching { context.noBackupFilesDir }.getOrNull() ?: context.filesDir
        return File(dir, CRASH_FILE_NAME)
    }

    fun hasCrashReport(context: Context): Boolean {
        return runCatching {
            val file = resolveCrashFile(context)
            file.exists() && file.length() > 0L
        }.getOrDefault(false)
    }

    fun readCrashReport(context: Context): String? {
        return runCatching {
            val file = resolveCrashFile(context)
            if (!file.exists()) return@runCatching null
            file.readText(Charsets.UTF_8).takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun clearCrashReport(context: Context): Boolean {
        return runCatching {
            val file = resolveCrashFile(context)
            if (!file.exists()) true else file.delete()
        }.getOrDefault(false)
    }

    fun writeCrashReport(
        context: Context,
        throwable: Throwable,
        timestampMs: Long = System.currentTimeMillis(),
        androidRelease: String = Build.VERSION.RELEASE ?: "unknown",
        sdkInt: Int = Build.VERSION.SDK_INT,
        versionName: String = BuildConfig.VERSION_NAME,
        versionCode: Int = BuildConfig.VERSION_CODE,
    ): Boolean {
        return runCatching {
            val formatted = formatReport(
                throwable = throwable,
                timestampMs = timestampMs,
                androidRelease = androidRelease,
                sdkInt = sdkInt,
                versionName = versionName,
                versionCode = versionCode,
            )
            val file = resolveCrashFile(context)
            file.parentFile?.mkdirs()
            file.writeText(formatted, Charsets.UTF_8)
            true
        }.getOrDefault(false)
    }

    fun formatReport(
        throwable: Throwable,
        timestampMs: Long = System.currentTimeMillis(),
        androidRelease: String = Build.VERSION.RELEASE ?: "unknown",
        sdkInt: Int = Build.VERSION.SDK_INT,
        versionName: String = BuildConfig.VERSION_NAME,
        versionCode: Int = BuildConfig.VERSION_CODE,
    ): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val formattedTime = formatter.format(Date(timestampMs))
        val exceptionName = throwable::class.java.name
        val cleanMessage = CrashLogScrubber.scrubNote(
            raw = throwable.message,
            maxLength = MAX_MESSAGE_CHARS,
        ).ifBlank { "(none)" }
        val cleanStack = throwable.stackTraceToString()
            .lineSequence()
            .map { line -> CrashLogScrubber.scrubNote(line, MAX_STACK_LINE_CHARS) }
            .filter { it.isNotBlank() }
            .joinToString(separator = "\n")
            .take(MAX_STACK_TOTAL_CHARS)

        return buildString {
            appendLine("Time: $formattedTime ($timestampMs)")
            appendLine("Exception: $exceptionName")
            appendLine("Message: $cleanMessage")
            appendLine("Android: $androidRelease (API $sdkInt)")
            appendLine("AppVersion: $versionName ($versionCode)")
            appendLine("StackTrace:")
            append(cleanStack)
        }
    }

    fun buildSummary(reportText: String): String {
        return runCatching {
            val headerLines = reportText.lineSequence()
                .takeWhile { !it.startsWith("StackTrace:") }
                .take(8)
                .toList()
            val firstStackLines = reportText.lineSequence()
                .dropWhile { !it.startsWith("StackTrace:") }
                .drop(1)
                .take(6)
                .toList()
            (headerLines + listOf("---") + firstStackLines)
                .joinToString(separator = "\n")
                .ifBlank { reportText.take(600) }
        }.getOrElse { reportText.take(600) }
    }
}
