package com.example.parent.diagnostics

import android.content.Context
import android.content.SharedPreferences
import com.example.parent.data.DataErrorKind
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Single scrubbed diagnostic record stored locally for user-initiated support reports.
 * Never holds stack traces, raw exception messages, or personal identifiers.
 */
data class MaskedErrorEntry(
    val timestampMs: Long,
    val errorCode: String,
    val areaTag: String,
    val hint: String,
)

/**
 * Bounded FIFO ring buffer (max [MAX_ENTRIES]) backed by private [SharedPreferences].
 * Writes are asynchronous via [SharedPreferences.Editor.apply] and never throw.
 */
class MaskedErrorLog(
    private val prefs: SharedPreferences? = null,
    private val nowProvider: () -> Long = System::currentTimeMillis,
    loadSynchronously: Boolean = prefs != null,
) {
    private val lock = Any()
    private val buffer = ArrayDeque<MaskedErrorEntry>(MAX_ENTRIES + 1)
    private val _entries = MutableStateFlow<List<MaskedErrorEntry>>(emptyList())
    val entries: StateFlow<List<MaskedErrorEntry>> = _entries.asStateFlow()

    init {
        if (loadSynchronously) {
            prefs?.let { source -> runCatching { mergeFromDisk(source) } }
        }
    }

    fun record(
        errorCode: String?,
        areaTag: String?,
        rawHint: String?,
        timestampMs: Long = nowProvider(),
    ) {
        runCatching {
            val cleanCode = normalizeErrorCode(errorCode)
            val cleanArea = CrashLogScrubber.scrubOneLine(areaTag, MAX_AREA_LENGTH).ifBlank { "general" }
            val cleanHint = CrashLogScrubber.scrubOneLine(rawHint, MAX_HINT_LENGTH).ifBlank { cleanCode }
            val entry = MaskedErrorEntry(
                timestampMs = timestampMs.coerceAtLeast(0L),
                errorCode = cleanCode,
                areaTag = cleanArea,
                hint = cleanHint,
            )
            val updated: List<MaskedErrorEntry>
            synchronized(lock) {
                buffer.addLast(entry)
                while (buffer.size > MAX_ENTRIES) {
                    buffer.removeFirst()
                }
                updated = buffer.toList()
                persistLocked(updated)
            }
            _entries.value = updated
        }
    }

    fun recordException(
        throwable: Throwable?,
        areaTag: String?,
        timestampMs: Long = nowProvider(),
    ) {
        runCatching {
            val code = normalizeErrorCode(throwable?.javaClass?.simpleName)
            val rawMessage = throwable?.message?.takeIf { it.isNotBlank() } ?: code
            val hint = CrashLogScrubber.scrubOneLine(rawMessage, MAX_HINT_LENGTH).ifBlank { code }
            record(
                errorCode = code,
                areaTag = areaTag,
                rawHint = hint,
                timestampMs = timestampMs,
            )
        }
    }

    fun snapshot(): List<MaskedErrorEntry> = synchronized(lock) { buffer.toList() }

    fun clear() {
        runCatching {
            synchronized(lock) {
                buffer.clear()
                runCatching { prefs?.edit()?.remove(KEY_ENTRIES)?.apply() }
            }
            _entries.value = emptyList()
        }
    }

    internal fun mergeFromDisk(sourcePrefs: SharedPreferences) {
        runCatching {
            val rawJson = sourcePrefs.getString(KEY_ENTRIES, null).orEmpty()
            val persisted = decodeEntries(rawJson)
            if (persisted.isEmpty()) return
            val updated: List<MaskedErrorEntry>
            synchronized(lock) {
                val combined = ArrayList<MaskedErrorEntry>(persisted.size + buffer.size)
                combined.addAll(persisted)
                combined.addAll(buffer)
                val deduplicated = combined
                    .distinct()
                    .sortedBy { it.timestampMs }
                    .takeLast(MAX_ENTRIES)
                buffer.clear()
                buffer.addAll(deduplicated)
                updated = buffer.toList()
            }
            _entries.value = updated
        }
    }

    private fun persistLocked(items: List<MaskedErrorEntry>) {
        val target = prefs ?: return
        runCatching {
            val encoded = encodeEntries(items)
            target.edit().putString(KEY_ENTRIES, encoded).apply()
        }
    }

    companion object {
        const val PREFS_NAME: String = "parent_masked_error_log"
        const val KEY_ENTRIES: String = "entries_v1"
        const val MAX_ENTRIES: Int = 20
        const val MAX_HINT_LENGTH: Int = 120
        const val MAX_AREA_LENGTH: Int = 19
        const val MAX_ERROR_CODE_LENGTH: Int = 18

        private val CODE_ALLOWED_REGEX = Regex("""[^A-Za-z0-9._\-]""")

        internal fun normalizeErrorCode(raw: String?): String {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return "UNKNOWN"
            val mapped = when (trimmed.removePrefix("Firebase")) {
                "FirestoreException" -> "FirestoreErr"
                "AuthException" -> "AuthErr"
                "NetworkException" -> "NetworkErr"
                "IllegalStateException" -> "IllegalState"
                "IllegalArgumentException" -> "IllegalArg"
                "NullPointerException" -> "NullPtr"
                "SecurityException" -> "SecurityErr"
                "SocketTimeoutException" -> "SocketTimeout"
                "UnknownHostException" -> "UnknownHost"
                "RuntimeException" -> "RuntimeErr"
                else -> trimmed
                    .removeSuffix("Exception")
                    .ifBlank { trimmed }
            }
            val scrubbed = CrashLogScrubber.scrubOneLine(mapped, MAX_ERROR_CODE_LENGTH + 8)
            val cleaned = CODE_ALLOWED_REGEX.replace(scrubbed, "").take(MAX_ERROR_CODE_LENGTH)
            return cleaned.ifBlank { "UNKNOWN" }
        }

        private fun encodeEntries(items: List<MaskedErrorEntry>): String {
            val array = JSONArray()
            for (item in items) {
                val obj = JSONObject()
                    .put("t", item.timestampMs)
                    .put("c", item.errorCode)
                    .put("a", item.areaTag)
                    .put("h", item.hint)
                array.put(obj)
            }
            return array.toString()
        }

        private fun decodeEntries(rawJson: String): List<MaskedErrorEntry> {
            if (rawJson.isBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(rawJson)
                val out = ArrayList<MaskedErrorEntry>(array.length())
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val ts = obj.optLong("t", 0L).coerceAtLeast(0L)
                    val code = normalizeErrorCode(obj.optString("c", "UNKNOWN"))
                    val area = CrashLogScrubber.scrubOneLine(
                        obj.optString("a", "general"),
                        MAX_AREA_LENGTH,
                    ).ifBlank { "general" }
                    val hint = CrashLogScrubber.scrubOneLine(
                        obj.optString("h", code),
                        MAX_HINT_LENGTH,
                    ).ifBlank { code }
                    out.add(MaskedErrorEntry(timestampMs = ts, errorCode = code, areaTag = area, hint = hint))
                }
                out.takeLast(MAX_ENTRIES)
            }.getOrDefault(emptyList())
        }
    }
}

/**
 * Process-wide registry wrapping [MaskedErrorLog].
 * Starts in-memory immediately and attaches private disk storage on [Dispatchers.IO] without
 * blocking the main thread.
 */
object MaskedErrorLogRegistry {
    private val lock = Any()
    private val initialized = AtomicBoolean(false)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var activeLog: MaskedErrorLog = MaskedErrorLog(prefs = null, loadSynchronously = false)

    private val _entries = MutableStateFlow<List<MaskedErrorEntry>>(emptyList())
    val entries: StateFlow<List<MaskedErrorEntry>> = _entries.asStateFlow()

    fun init(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        ioScope.launch {
            runCatching {
                val prefs = appContext.getSharedPreferences(
                    MaskedErrorLog.PREFS_NAME,
                    Context.MODE_PRIVATE,
                )
                val diskLog = MaskedErrorLog(prefs = prefs, loadSynchronously = true)
                val merged: List<MaskedErrorEntry>
                synchronized(lock) {
                    val pending = activeLog.snapshot()
                    for (entry in pending) {
                        if (entry !in diskLog.snapshot()) {
                            diskLog.record(entry.errorCode, entry.areaTag, entry.hint, entry.timestampMs)
                        }
                    }
                    activeLog = diskLog
                    merged = diskLog.snapshot()
                }
                _entries.value = merged
            }
        }
    }

    fun record(
        errorCode: String?,
        areaTag: String?,
        rawHint: String?,
        timestampMs: Long = System.currentTimeMillis(),
    ) {
        runCatching {
            val updated: List<MaskedErrorEntry>
            synchronized(lock) {
                activeLog.record(errorCode, areaTag, rawHint, timestampMs)
                updated = activeLog.snapshot()
            }
            _entries.value = updated
        }
    }

    fun recordException(
        throwable: Throwable?,
        areaTag: String?,
        timestampMs: Long = System.currentTimeMillis(),
    ) {
        runCatching {
            val updated: List<MaskedErrorEntry>
            synchronized(lock) {
                activeLog.recordException(throwable, areaTag, timestampMs)
                updated = activeLog.snapshot()
            }
            _entries.value = updated
        }
    }

    fun snapshot(): List<MaskedErrorEntry> = synchronized(lock) { activeLog.snapshot() }

    fun clear() {
        runCatching {
            synchronized(lock) {
                activeLog.clear()
            }
            _entries.value = emptyList()
        }
    }

    fun dataErrorCode(kind: DataErrorKind): String = when (kind) {
        DataErrorKind.PERMISSION_DENIED -> "E-DATA-01"
        DataErrorKind.MISSING_INDEX -> "IDX-01"
        DataErrorKind.TIMEOUT_OR_OFFLINE -> "E-DATA-02"
        DataErrorKind.NOT_CONFIGURED -> "E-CFG-01"
        DataErrorKind.GENERIC -> "E-DATA-03"
    }

    internal fun resetForTesting(log: MaskedErrorLog = MaskedErrorLog(prefs = null, loadSynchronously = false)) {
        synchronized(lock) {
            activeLog = log
            initialized.compareAndSet(true, false)
            _entries.value = log.snapshot()
        }
    }
}
