package com.example.parent.ui.feedback

/**
 * Sanitizes user-facing feedback text so internal stack traces, exception class names,
 * and sensitive personal identifiers (phone numbers, emails, 12-digit Aadhaar-like numbers)
 * are never surfaced in UI banners or dialogs.
 */
object FeedbackSanitizer {

    private val stackFrameLineRegex = Regex(
        pattern = "(?m)^\\s*(at\\s+[\\w.\$_<>]+\\([^)]*\\)|Caused by:.*|\\.\\.\\.\\s+\\d+\\s+more\\s*)\$",
    )
    private val exceptionPrefixRegex = Regex(
        pattern = "\\b(?:[a-zA-Z_][\\w\$]*\\.)+[A-Za-z_][\\w\$]*(?:Exception|Error|Throwable)\\b\\s*:?\\s*",
    )
    private val simpleExceptionHeaderRegex = Regex(
        pattern = "^\\s*[A-Za-z_][\\w\$]*(?:Exception|Error|Throwable)\\s*:\\s*",
        option = RegexOption.MULTILINE,
    )
    private val aadhaarLikeRegex = Regex(
        pattern = """(?<!\d)(\d{4})[\s-]?(\d{4})[\s-]?(\d{4})(?!\d)""",
    )
    private val phoneRegex = Regex(
        pattern = """(?<!\d)(?:\+?\d{1,3}[\s-]?)?(?:\d[\s-]?){6,}(\d{4})(?!\d)""",
    )
    private val emailRegex = Regex(
        pattern = """\b([A-Za-z0-9._%+-])([A-Za-z0-9._%+-]*)@([A-Za-z0-9.-]+\.[A-Za-z]{2,})\b""",
    )

    fun sanitize(raw: String?, fallback: String = ""): String {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return fallback

        var cleaned = text
            .replace(stackFrameLineRegex, "")
            .replace(exceptionPrefixRegex, "")
            .replace(simpleExceptionHeaderRegex, "")

        // Mask 12-digit Aadhaar-like identifiers before general phone matching
        cleaned = cleaned.replace(aadhaarLikeRegex) { match ->
            "XXXX-XXXX-${match.groupValues[3]}"
        }

        // Mask email addresses (preserve first char and domain)
        cleaned = cleaned.replace(emailRegex) { match ->
            val first = match.groupValues[1]
            val domain = match.groupValues[3]
            "$first***@$domain"
        }

        // Mask 10+ digit phone numbers (preserve last 4 digits)
        cleaned = cleaned.replace(phoneRegex) { match ->
            val digitsOnly = match.value.filter { it.isDigit() }
            if (digitsOnly.length >= 10) {
                "******${match.groupValues[1]}"
            } else {
                match.value
            }
        }

        cleaned = cleaned
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()

        return cleaned.ifEmpty { fallback }
    }

    fun sanitizeThrowable(throwable: Throwable?, fallback: String): String {
        if (throwable == null) return fallback
        val candidate = throwable.localizedMessage ?: throwable.message
        return sanitize(candidate, fallback)
    }
}
