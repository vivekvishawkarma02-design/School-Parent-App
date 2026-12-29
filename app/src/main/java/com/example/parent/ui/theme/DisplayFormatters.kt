package com.example.parent.ui.theme

import com.example.parent.model.ChildProfile
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import com.example.parent.model.i18n.parentUiStr
import com.example.parent.model.i18n.parentUiFmt

/**
 * Shared, dependency-free display formatters for dates, months, terms, and full school names.
 * Structured as a standalone helper so it can move into a future shared UI module unchanged.
 */
object ParentDisplayFormatters {

    private val EN_MONTHS_SHORT = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )

    private val EN_MONTHS_FULL = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    private val HI_MONTHS_FULL = listOf(
        "जनवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून",
        "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर",
    )

    private val HI_MONTHS_COMPACT = listOf(
        "जन", "फ़र", "मार्च", "अप्रै", "मई", "जून",
        "जुल", "अग", "सित", "अक्टू", "नवं", "दिसं",
    )

    val IST_TIME_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    private val ISO_DATE_ONLY_REGEX = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})$""")
    private val ISO_INSTANT_REGEX = Regex("""^\d{4}-\d{1,2}-\d{1,2}[T\s]\d{1,2}:\d{2}(?::\d{2}(?:\.\d{1,9})?)?(?:Z|[+-]\d{2}:?\d{2})?$""")
    private val ISO_PREFIX_REGEX = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})(?:[T\s].*)?$""")
    private val MONTH_KEY_REGEX = Regex("""^(\d{4})-(\d{1,2})$""")
    private val EN_TEXT_DATE_REGEX = Regex("""^0?(\d{1,2})\s+([A-Za-z]+)\s+(\d{4})$""")
    private val MONTH_YEAR_NAME_REGEX = Regex("""^([A-Za-z]+)\s+(\d{4})$""")
    private val EPOCH_MS_REGEX = Regex("""^\d{10,14}$""")

    /**
     * Formats an epoch timestamp (ms) into `"14 Dec 2026"` (EN) or `"14 दिसंबर 2026"` (HI)
     * in Asia/Kolkata (IST) calendar day.
     */
    fun formatDateMs(
        ms: Long,
        isHindi: Boolean,
        compact: Boolean = false,
        timeZone: TimeZone = IST_TIME_ZONE,
    ): String {
        if (ms <= 0L) return ""
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = ms
        }
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val monthZeroBased = cal.get(Calendar.MONTH)
        val year = cal.get(Calendar.YEAR)
        return formatParts(
            day = day,
            monthOneBased = monthZeroBased + 1,
            year = year,
            isHindi = isHindi,
            compact = compact,
        )
    }

    /**
     * Formats any incoming date string (`YYYY-MM-DD`, ISO timestamp, epoch ms string,
     * or `"05 Dec 2026"` / `"14 Dec 2026"`) into the unified bilingual display format.
     * Blank strings or `"—"` pass through; impossible calendar dates (e.g. `2026-02-31`) are rejected.
     */
    fun formatDate(
        raw: String?,
        isHindi: Boolean,
        compact: Boolean = false,
        emptyPlaceholder: String = "",
    ): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return emptyPlaceholder
        if (trimmed == "—" || trimmed == "-") return "—"

        ISO_DATE_ONLY_REGEX.matchEntire(trimmed)?.let { match ->
            val year = match.groupValues[1].toIntOrNull()
            val month = match.groupValues[2].toIntOrNull()
            val day = match.groupValues[3].toIntOrNull()
            if (year != null && month != null && day != null && isValidCalendarDate(year, month, day)) {
                return formatParts(
                    day = day,
                    monthOneBased = month,
                    year = year,
                    isHindi = isHindi,
                    compact = compact,
                )
            }
            return trimmed
        }

        if (ISO_INSTANT_REGEX.matches(trimmed)) {
            parseIsoTimestampMs(trimmed)?.let { ms ->
                return formatDateMs(ms, isHindi = isHindi, compact = compact, timeZone = IST_TIME_ZONE)
            }
        }

        ISO_PREFIX_REGEX.matchEntire(trimmed)?.let { match ->
            val year = match.groupValues[1].toIntOrNull()
            val month = match.groupValues[2].toIntOrNull()
            val day = match.groupValues[3].toIntOrNull()
            if (year != null && month != null && day != null && isValidCalendarDate(year, month, day)) {
                return formatParts(
                    day = day,
                    monthOneBased = month,
                    year = year,
                    isHindi = isHindi,
                    compact = compact,
                )
            }
            return trimmed
        }

        if (EPOCH_MS_REGEX.matches(trimmed)) {
            val ms = trimmed.toLongOrNull()
            if (ms != null && ms > 0L) {
                val epochMs = if (trimmed.length <= 10) ms * 1000L else ms
                return formatDateMs(epochMs, isHindi = isHindi, compact = compact, timeZone = IST_TIME_ZONE)
            }
        }

        EN_TEXT_DATE_REGEX.matchEntire(trimmed)?.let { match ->
            val day = match.groupValues[1].toIntOrNull()
            val monthIdx = resolveMonthIndex(match.groupValues[2])
            val year = match.groupValues[3].toIntOrNull()
            if (day != null && monthIdx != null && year != null && isValidCalendarDate(year, monthIdx + 1, day)) {
                return formatParts(
                    day = day,
                    monthOneBased = monthIdx + 1,
                    year = year,
                    isHindi = isHindi,
                    compact = compact,
                )
            }
        }

        // Handle explicit localized Hindi dates already formatted earlier
        for (idx in HI_MONTHS_FULL.indices) {
            val hiFull = HI_MONTHS_FULL[idx]
            val hiCompact = HI_MONTHS_COMPACT[idx]
            if (trimmed.contains(" $hiFull ") || trimmed.contains(" $hiCompact ")) {
                val day = trimmed.substringBefore(" ").toIntOrNull()
                val year = trimmed.substringAfterLast(" ").toIntOrNull()
                if (day != null && year != null && isValidCalendarDate(year, idx + 1, day)) {
                    return formatParts(
                        day = day,
                        monthOneBased = idx + 1,
                        year = year,
                        isHindi = isHindi,
                        compact = compact,
                    )
                }
            }
        }

        // Generic parser fallback for unusual slash/RFC formats without throwing
        for (pattern in listOf("yyyy/MM/dd", "dd/MM/yyyy", "dd-MM-yyyy")) {
            val parsed: Date? = runCatching {
                SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                    timeZone = IST_TIME_ZONE
                    isLenient = false
                }.parse(trimmed)
            }.getOrNull()
            if (parsed != null) {
                return formatDateMs(parsed.time, isHindi = isHindi, compact = compact, timeZone = IST_TIME_ZONE)
            }
        }

        return trimmed
    }

    /**
     * Formats a month key (`"2026-12"`) or month-year string (`"December 2026"`) into
     * localized `"दिसंबर 2026"` or `"December 2026"`.
     */
    fun formatMonthYear(
        monthKeyOrLabel: String?,
        isHindi: Boolean,
        fallback: String = "",
    ): String {
        val trimmed = monthKeyOrLabel?.trim().orEmpty()
        if (trimmed.isEmpty()) return fallback

        MONTH_KEY_REGEX.matchEntire(trimmed)?.let { match ->
            val year = match.groupValues[1]
            val month = match.groupValues[2].toIntOrNull()
            if (month != null && month in 1..12) {
                val idx = month - 1
                val name = if (isHindi) HI_MONTHS_FULL[idx] else EN_MONTHS_FULL[idx]
                return "$name $year"
            }
        }

        MONTH_YEAR_NAME_REGEX.matchEntire(trimmed)?.let { match ->
            val monthIdx = resolveMonthIndex(match.groupValues[1])
            val year = match.groupValues[2]
            if (monthIdx != null) {
                val name = if (isHindi) HI_MONTHS_FULL[monthIdx] else EN_MONTHS_FULL[monthIdx]
                return "$name $year"
            }
        }

        return fallback.ifBlank { trimmed }
    }

    /**
     * Formats either a date (`2026-10-14` / `14 Oct 2026`), a month-year (`August 2026`),
     * or an exam term label (`Term 1 • 2026–27`).
     */
    fun formatTermOrDate(raw: String?, isHindi: Boolean): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        if (ISO_PREFIX_REGEX.matches(trimmed) ||
            EN_TEXT_DATE_REGEX.matches(trimmed) ||
            EPOCH_MS_REGEX.matches(trimmed)
        ) {
            return formatDate(trimmed, isHindi = isHindi)
        }
        if (MONTH_KEY_REGEX.matches(trimmed) || MONTH_YEAR_NAME_REGEX.matches(trimmed)) {
            return formatMonthYear(trimmed, isHindi = isHindi)
        }
        return if (isHindi && trimmed.startsWith("Term ", ignoreCase = true)) {
            "टर्म " + trimmed.drop(5)
        } else {
            trimmed
        }
    }

    /**
     * Formats an epoch timestamp (ms) into `"14 Dec 2026, 4:10 pm"` (EN) or
     * `"14 दिसंबर 2026, 4:10 pm"` (HI) using Asia/Kolkata (IST) by default.
     */
    fun formatDateTimeMs(
        ms: Long,
        isHindi: Boolean,
        timeZone: TimeZone = IST_TIME_ZONE,
    ): String {
        if (ms <= 0L) return ""
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = ms
        }
        val datePart = formatParts(
            day = cal.get(Calendar.DAY_OF_MONTH),
            monthOneBased = cal.get(Calendar.MONTH) + 1,
            year = cal.get(Calendar.YEAR),
            isHindi = isHindi,
            compact = false,
        )
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val amPm = if (hour24 < 12) "am" else "pm"
        val timePart = String.format(Locale.ENGLISH, "%d:%02d %s", hour12, minute, amPm)
        return "$datePart, $timePart"
    }

    /**
     * Builds a clean `"Class 6-A • Roll No. 14"` or `"कक्षा 6-A • रोल नं. 14"` string without
     * dangling hyphens or empty bullets when class, section, or roll number are partially omitted.
     */
    fun formatClassAndRoll(
        className: String,
        section: String,
        rollNumber: String,
        isHindi: Boolean,
    ): String {
        val cls = className.trim()
        val sec = section.trim()
        val roll = rollNumber.trim()
        val classPart = when {
            cls.isNotEmpty() && sec.isNotEmpty() -> "$cls-$sec"
            cls.isNotEmpty() -> cls
            sec.isNotEmpty() -> sec
            else -> ""
        }
        val parts = mutableListOf<String>()
        if (classPart.isNotEmpty()) {
            parts += parentUiFmt(isHindi, "कक्षा {0}", "Class {0}", classPart)
        }
        if (roll.isNotEmpty()) {
            parts += parentUiFmt(isHindi, "रोल नं. {0}", "Roll No. {0}", roll)
        }
        return parts.joinToString(" • ")
    }

    /**
     * Resolves the child's full school display name cleanly, never falling back to abbreviated orgId.
     * Uses localized fallback (`"स्कूल"` / `"School"`) if missing or matching org code only.
     */
    fun formatSchoolName(
        child: ChildProfile,
        isHindi: Boolean,
        emptyFallback: String = parentUiStr(isHindi, "स्कूल", "School"),
    ): String {
        val preferred = child.displaySchool(isHindi).trim()
        val alternate = child.displaySchool(!isHindi).trim()
        val candidate = preferred.ifBlank { alternate }
        val orgIdTrimmed = child.orgId.trim()
        if (candidate.isBlank()) return emptyFallback
        if (orgIdTrimmed.isNotEmpty() && candidate.equals(orgIdTrimmed, ignoreCase = true)) {
            return emptyFallback
        }
        return candidate
    }

    /**
     * Formats non-negative integers using standard Indian numbering grouping (`##,##,###`),
     * e.g. `5850` -> `"5,850"`, `125000` -> `"1,25,000"`.
     */
    fun formatIndianNumber(value: Long): String {
        val isNegative = value < 0L
        val absVal = if (value == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(value)
        val digits = absVal.toString()
        if (digits.length <= 3) {
            return if (isNegative) "-$digits" else digits
        }
        val lastThree = digits.takeLast(3)
        val prefix = digits.dropLast(3)
        val sb = StringBuilder()
        var count = 0
        for (i in prefix.length - 1 downTo 0) {
            sb.append(prefix[i])
            count += 1
            if (count % 2 == 0 && i > 0) {
                sb.append(',')
            }
        }
        val groupedPrefix = sb.reverse().toString()
        val combined = "$groupedPrefix,$lastThree"
        return if (isNegative) "-$combined" else combined
    }

    /**
     * Formats whole-rupee INR amounts (such as `fees.totalDue` and `lastReceipts[].amount` in
     * childSummaries schema v1) with Indian grouping, e.g. `5850` -> `"₹5,850"`.
     */
    fun formatRupees(amountInr: Long): String {
        return "₹${formatIndianNumber(amountInr.coerceAtLeast(0L))}"
    }

    /**
     * Converts integer paise amounts (such as `lateFinePaise` or `nextInstallmentAmountPaise`)
     * into readable INR strings with Indian grouping
     * (e.g. `285000` -> `"₹2,850"`, `75000` -> `"₹750"`, `12550` -> `"₹125.50"`, `0` -> `"₹0"`).
     */
    fun formatRupeesFromPaise(
        paise: Long,
        alwaysShowPaise: Boolean = false,
    ): String {
        val safePaise = paise.coerceAtLeast(0L)
        val wholeRupees = safePaise / 100L
        val remPaise = safePaise % 100L
        val grouped = formatIndianNumber(wholeRupees)
        return if (remPaise == 0L && !alwaysShowPaise) {
            "₹$grouped"
        } else {
            String.format(Locale.ENGLISH, "₹%s.%02d", grouped, remPaise)
        }
    }

    /**
     * Formats decimal exam scores cleanly: `442.5 -> "442.5"`, `430.0 -> "430"`.
     * Rejects NaN / Infinity safely.
     */
    fun formatScoreNumber(score: Double): String {
        if (!score.isFinite()) return "0"
        val safe = score.coerceAtLeast(0.0)
        if (safe >= Long.MAX_VALUE.toDouble()) return Long.MAX_VALUE.toString()
        val rounded = safe.toLong()
        if (kotlin.math.abs(safe - rounded.toDouble()) < 1e-6) {
            return rounded.toString()
        }
        val fixed = String.format(Locale.ENGLISH, "%.2f", safe)
        return fixed.trimEnd('0').trimEnd('.')
    }

    fun safePercentage(percent: Double): Double {
        return if (percent.isFinite()) percent.coerceIn(0.0, 100.0) else 0.0
    }

    data class DiarySegment(
        val prefix: String?,
        val text: String,
    )

    /**
     * Splits combined diary strings like `"HW: Read Ch 4 • CW: Ex 2.1"` into distinct lines
     * with normalized `HW:` / `CW:` labels.
     */
    fun parseDiaryLines(raw: String): List<DiarySegment> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        return trimmed.split("•")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { segment ->
                when {
                    segment.startsWith("HW:", ignoreCase = true) -> DiarySegment(
                        prefix = "HW:",
                        text = segment.drop(3).trim(),
                    )
                    segment.startsWith("CW:", ignoreCase = true) -> DiarySegment(
                        prefix = "CW:",
                        text = segment.drop(3).trim(),
                    )
                    else -> DiarySegment(prefix = null, text = segment)
                }
            }
    }

    private fun formatParts(
        day: Int,
        monthOneBased: Int,
        year: Int,
        isHindi: Boolean,
        compact: Boolean,
    ): String {
        val idx = (monthOneBased - 1).coerceIn(0, 11)
        val monthStr = when {
            isHindi && compact -> HI_MONTHS_COMPACT[idx]
            isHindi -> HI_MONTHS_FULL[idx]
            else -> EN_MONTHS_SHORT[idx]
        }
        return "$day $monthStr $year"
    }

    private fun resolveMonthIndex(token: String): Int? {
        val lower = token.trim().lowercase(Locale.ENGLISH)
        EN_MONTHS_SHORT.forEachIndexed { idx, short ->
            if (lower == short.lowercase(Locale.ENGLISH)) return idx
        }
        EN_MONTHS_FULL.forEachIndexed { idx, full ->
            if (lower == full.lowercase(Locale.ENGLISH)) return idx
        }
        if (lower == "sept") return 8
        return null
    }

    fun isValidCalendarDate(year: Int, monthOneBased: Int, day: Int): Boolean {
        if (year !in 1900..2100 || monthOneBased !in 1..12 || day !in 1..31) return false
        return runCatching {
            Calendar.getInstance(IST_TIME_ZONE).apply {
                isLenient = false
                clear()
                set(year, monthOneBased - 1, day)
                get(Calendar.DAY_OF_MONTH)
            }
            true
        }.getOrDefault(false)
    }

    private fun parseIsoTimestampMs(raw: String): Long? {
        val normalized = raw.trim().replace(' ', 'T')
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSX",
            "yyyy-MM-dd'T'HH:mm:ssX",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm",
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                    isLenient = false
                    timeZone = if (pattern.endsWith("'Z'")) {
                        TimeZone.getTimeZone("UTC")
                    } else {
                        IST_TIME_ZONE
                    }
                }.parse(normalized)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }
}
