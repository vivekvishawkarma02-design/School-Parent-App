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
    const val DEFAULT_MAX_LENGTH: Int = 240
    const val ONE_LINE_MAX_LENGTH: Int = 120
    const val NOTE_MAX_LENGTH: Int = 280

    private val EMAIL_REGEX = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
    private val BARE_AT_REGEX = Regex("""[^\s@]*@[^\s@]*""")
    private val LINK_TOKEN_REGEX = Regex("""[A-Za-z0-9._\-]+~[A-Za-z0-9._\-]+""")
    private val ORG_PATH_REGEX = Regex(
        """(?i)/?\b(?:organisations|childSummaries|parentLinkCodes|busLive|childBusStatus|busRoutes|busViewers|orgCodes)/[^\s,;)\]]+""",
    )
    private val LONG_ID_REGEX = Regex(
        """(?<![A-Za-z0-9_\-\[])(?=[A-Za-z0-9_\-]*[A-Za-z])[A-Za-z0-9_\-]{20,}(?![A-Za-z0-9_\-\]])""",
    )
    private val PHONE_LIKE_REGEX = Regex("""(?<!\w)(?:\+?\d[\d\s\-()]{6,}\d)(?!\w)""")
    private val LONG_DIGIT_RUN_REGEX = Regex("""\d{6,}""")
    private val WHITESPACE_RUN_REGEX = Regex("""[\r\n\t]+|\s{2,}""")

    fun scrub(raw: String?, maxLength: Int = DEFAULT_MAX_LENGTH): String {
        if (raw.isNullOrBlank() || maxLength <= 0) return ""
        val noEmail = EMAIL_REGEX.replace(raw, "[EMAIL]")
        val noBareAt = BARE_AT_REGEX.replace(noEmail, "[EMAIL]")
        val noLinkToken = LINK_TOKEN_REGEX.replace(noBareAt, "[TOKEN]")
        val noOrgPath = ORG_PATH_REGEX.replace(noLinkToken, "[PATH]")
        val noLongId = LONG_ID_REGEX.replace(noOrgPath, "[ID]")
        val noPhone = PHONE_LIKE_REGEX.replace(noLongId, "[NUMBER]")
        val noDigits = LONG_DIGIT_RUN_REGEX.replace(noPhone, "[NUMBER]")
        val noTilde = noDigits.replace("~", "[TOKEN]")
        return noTilde.trim().take(maxLength)
    }

    fun scrubOneLine(raw: String?, maxLength: Int = ONE_LINE_MAX_LENGTH): String {
        if (raw.isNullOrBlank() || maxLength <= 0) return ""
        val flattened = WHITESPACE_RUN_REGEX.replace(raw, " ")
        return scrub(flattened, maxLength)
    }

    fun scrubNote(raw: String?, maxLength: Int = NOTE_MAX_LENGTH): String {
        if (raw.isNullOrBlank() || maxLength <= 0) return ""
        val normalized = raw
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace('\t', ' ')
        return scrub(normalized, maxLength)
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
