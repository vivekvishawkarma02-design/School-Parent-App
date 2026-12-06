package com.example.parent.diagnostics

/**
 * Strict whitelist of non-PII diagnostic keys allowed in Crashlytics custom keys.
 * Never add parent email, parent name, phone number, child names, or school names.
 */
enum class CrashCustomKey(val keyName: String) {
    APP_VERSION("appVersion"),
    SCREEN("screen"),
    DATA_SOURCE_TYPE("dataSourceType"),
    LANGUAGE("language"),
    THEME("theme"),
    LOCK_ENABLED("lockEnabled"),
}

/**
 * Scrubs emails, phone numbers, and long numeric identifiers from diagnostic text
 * before any log or non-fatal exception leaves the device.
 */
object CrashLogScrubber {
    private val EMAIL_REGEX = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
    private val PHONE_LIKE_REGEX = Regex("""(?<!\w)(?:\+?\d[\d\s\-()]{6,}\d)(?!\w)""")
    private val LONG_DIGIT_RUN_REGEX = Regex("""\d{6,}""")

    fun scrub(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val noEmail = EMAIL_REGEX.replace(raw, "[EMAIL]")
        val noPhone = PHONE_LIKE_REGEX.replace(noEmail, "[NUMBER]")
        val noDigits = LONG_DIGIT_RUN_REGEX.replace(noPhone, "[NUMBER]")
        return noDigits.trim().take(240)
    }

    fun sanitizeKeyValue(key: CrashCustomKey, rawValue: String): String {
        return when (key) {
            CrashCustomKey.DATA_SOURCE_TYPE -> {
                if (rawValue.equals("FIRESTORE", ignoreCase = true)) "FIRESTORE" else "FAKE"
            }
            CrashCustomKey.LOCK_ENABLED -> {
                if (rawValue.equals("true", ignoreCase = true)) "true" else "false"
            }
            CrashCustomKey.APP_VERSION,
            CrashCustomKey.SCREEN,
            CrashCustomKey.LANGUAGE,
            CrashCustomKey.THEME,
            -> scrub(rawValue).take(64).ifBlank { "unknown" }
        }
    }

    fun sanitizeException(throwable: Throwable, area: String): ScrubbedException {
        val cleanArea = scrub(area).take(48).ifBlank { "general" }
        val cleanMsg = scrub(throwable.message).ifBlank { throwable::class.java.simpleName }
        return ScrubbedException(
            area = cleanArea,
            exceptionName = throwable::class.java.simpleName,
            message = cleanMsg,
            causeStackTrace = throwable.stackTrace,
        )
    }
}

class ScrubbedException(
    val area: String,
    val exceptionName: String,
    message: String,
    causeStackTrace: Array<StackTraceElement>,
) : Exception("[$area] $exceptionName: $message") {
    init {
        stackTrace = causeStackTrace
    }
}
