package com.example.parent.data

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import com.example.parent.R
import com.example.parent.diagnostics.LinkCheckMasking
import com.example.parent.model.AppLanguage
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Normalises and validates school codes entered in Step 1 of the two-step Add Child flow.
 *
 * Rules:
 * - Trim and strip zero-width Unicode chars
 * - Fold full-width ASCII (`\uFF01..\uFF5E`, `\u3000`)
 * - Fold Devanagari / Hindi digits (`०`..`९`) to ASCII `0`..`9`
 * - Uppercase (`Locale.US`) for display
 * - Tolerate spaces/separators; dedicated hyphen-preserving lookup path keeps single internal `-`
 *   (folding `—/–/－/−/﹣` to `-`, collapsing `--` -> `-`, trimming edge `-`) and validates against
 *   Main `firestore.rules` `n2(I)` (`^[a-z0-9][a-z0-9\-]{2,28}[a-z0-9]$`, length `4..30`).
 * - Falls back to [normalize] (non-`[A-Z0-9]` stripped) when the hyphenated form does not fit `n2`
 *   or when the hyphen-preserving document does not exist in Firestore.
 * - UI display uses UPPERCASE (`Locale.US`); Firestore `orgCodes` doc id uses lowercase (`Locale.US`).
 */
object SchoolCodeNormalizer {
    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 30
    const val DEMO_SCHOOL_CODE = "DEMO01"
    const val DEMO_SCHOOL_ORG_ID = "demo_org_public"
    const val DEMO_SCHOOL_NAME = "Demo Public School"
    const val DEMO_CHILD_CODE = "DEMOCHILD1"

    private val ZERO_WIDTH_CHARS = setOf('\u200B', '\u200C', '\u200D', '\uFEFF', '\u2060')
    private val HYPHEN_CHARS = setOf('-', '—', '–', '－', '−', '﹣')
    private val MAIN_N2_DISPLAY_REGEX = Regex("""^[A-Z0-9][A-Z0-9-]{2,28}[A-Z0-9]$""")

    sealed interface ValidationResult {
        data class Valid(val normalizedCode: String) : ValidationResult
        data object Empty : ValidationResult
        data object TooShort : ValidationResult
        data object TooLong : ValidationResult
    }

    internal fun foldUnicodeChar(ch: Char): Char = when {
        ch in '\u0966'..'\u096F' -> ('0'.code + (ch.code - 0x0966)).toChar()
        ch in '\uFF01'..'\uFF5E' -> (ch.code - 0xFEE0).toChar()
        ch == '\u3000' -> ' '
        else -> ch
    }

    fun foldTextForCodes(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            if (ch in ZERO_WIDTH_CHARS) continue
            append(foldUnicodeChar(ch))
        }
    }

    fun normalize(raw: String): String {
        val folded = foldTextForCodes(raw.trim()).uppercase(Locale.US)
        return buildString(folded.length) {
            for (ch in folded) {
                if (ch in 'A'..'Z' || ch in '0'..'9') {
                    append(ch)
                }
            }
        }
    }

    /**
     * Typing-friendly normalizer for Step 1 input fields: folds Unicode/full-width/Devanagari digits
     * and dash variants to ASCII `-`, strips spaces/other punctuation, uppercases, and collapses
     * consecutive `-`, while letting the user type an intermediate trailing `-` naturally.
     */
    fun normalizeInputForTyping(raw: String): String {
        val folded = foldTextForCodes(raw).uppercase(Locale.US)
        return buildString(folded.length) {
            var lastWasHyphen = false
            for (rawCh in folded) {
                val ch = if (rawCh in HYPHEN_CHARS) '-' else rawCh
                when {
                    ch in 'A'..'Z' || ch in '0'..'9' -> {
                        append(ch)
                        lastWasHyphen = false
                    }
                    ch == '-' -> {
                        if (!lastWasHyphen) {
                            append('-')
                            lastWasHyphen = true
                        }
                    }
                }
            }
        }
    }

    /**
     * Dedicated hyphen-preserving normalizer aligned with Main's `n2` rule:
     * folds Unicode & dash variants (`—/–/－/−/﹣` -> `-`), strips spaces/non-alphanumerics,
     * collapses consecutive `-`, trims leading/trailing `-`, and returns UPPERCASE (`Locale.US`).
     */
    fun normalizePreservingHyphens(raw: String): String {
        val folded = foldTextForCodes(raw.trim()).uppercase(Locale.US)
        val collapsed = buildString(folded.length) {
            var lastWasHyphen = false
            for (rawCh in folded) {
                val ch = if (rawCh in HYPHEN_CHARS) '-' else rawCh
                when {
                    ch in 'A'..'Z' || ch in '0'..'9' -> {
                        append(ch)
                        lastWasHyphen = false
                    }
                    ch == '-' -> {
                        if (isNotEmpty() && !lastWasHyphen) {
                            append('-')
                            lastWasHyphen = true
                        }
                    }
                }
            }
        }
        return collapsed.trim('-')
    }

    fun isValidHyphenatedCode(normalizedHyphenated: String): Boolean =
        MAIN_N2_DISPLAY_REGEX.matches(normalizedHyphenated)

    fun resolveDisplayCode(raw: String): String {
        val hyphenated = normalizePreservingHyphens(raw)
        return if (isValidHyphenatedCode(hyphenated)) hyphenated else normalize(raw)
    }

    fun lookupCandidates(raw: String): List<String> {
        val hyphenated = normalizePreservingHyphens(raw)
        val stripped = normalize(raw)
        return buildList(2) {
            if (isValidHyphenatedCode(hyphenated)) {
                add(hyphenated)
            }
            if (stripped.length in MIN_LENGTH..MAX_LENGTH && stripped !in this) {
                add(stripped)
            }
        }
    }

    fun hasHyphen(raw: String): Boolean = raw.any { it in HYPHEN_CHARS }

    fun validate(raw: String): ValidationResult {
        val hyphenated = normalizePreservingHyphens(raw)
        if (isValidHyphenatedCode(hyphenated)) {
            return ValidationResult.Valid(hyphenated)
        }
        val normalized = normalize(raw)
        return when {
            normalized.isEmpty() && hyphenated.isEmpty() -> ValidationResult.Empty
            normalized.length < MIN_LENGTH -> ValidationResult.TooShort
            normalized.length > MAX_LENGTH -> ValidationResult.TooLong
            else -> ValidationResult.Valid(normalized)
        }
    }
}

internal fun Throwable.isFirebaseNotConfigured(): Boolean {
    if (this !is IllegalStateException) return false
    val msg = message.orEmpty()
    return msg.contains("FirebaseApp", ignoreCase = true) ||
        msg.contains("not initialized", ignoreCase = true)
}

/**
 * Converts a normalized (or raw) school code into the exact lowercase Firestore document ID
 * expected by Main's `orgCodes/{I}` rule (`n2`: 4..30 chars, `^[a-z0-9][a-z0-9\-]{2,28}[a-z0-9]$`).
 * Preserves hyphens when valid under `n2` and falls back to the stripped form otherwise.
 * Display strings continue to use UPPERCASE.
 */
fun orgCodeDocId(normalized: String): String =
    SchoolCodeNormalizer.resolveDisplayCode(normalized).lowercase(Locale.US)

data class SchoolOrgRecord(
    val code: String,
    val orgId: String,
    val name: String,
)

sealed interface SchoolLookupResult {
    data class Found(val record: SchoolOrgRecord) : SchoolLookupResult
    data object NotFound : SchoolLookupResult
    data object PermissionDenied : SchoolLookupResult
    data object NotConfigured : SchoolLookupResult
    data object Offline : SchoolLookupResult
    data object Error : SchoolLookupResult
}

/**
 * Tolerant parser for `orgCodes/{CODE}` documents.
 * Missing or wrong-typed `orgId` / `name` fields are treated cleanly as [SchoolLookupResult.NotFound].
 */
object OrgCodeDocumentParser {
    fun parse(
        requestedCode: String,
        exists: Boolean,
        data: Map<String, Any?>?,
    ): SchoolLookupResult {
        val cleanCode = SchoolCodeNormalizer.resolveDisplayCode(requestedCode)
        if (!exists || data == null || cleanCode.length !in SchoolCodeNormalizer.MIN_LENGTH..SchoolCodeNormalizer.MAX_LENGTH) {
            return SchoolLookupResult.NotFound
        }
        val activeFlag = data["active"] as? Boolean
        val enabledFlag = data["enabled"] as? Boolean
        val revokedFlag = data["revoked"] as? Boolean
        if (activeFlag == false || enabledFlag == false || revokedFlag == true) {
            return SchoolLookupResult.NotFound
        }

        val orgId = (data["orgId"] as? String)?.trim().orEmpty()
        val name = (data["name"] as? String)?.trim().orEmpty()
        if (orgId.isEmpty() || orgId.contains('/') || orgId.any { it.isWhitespace() } || name.isEmpty()) {
            return SchoolLookupResult.NotFound
        }
        return SchoolLookupResult.Found(
            SchoolOrgRecord(
                code = cleanCode,
                orgId = orgId,
                name = name,
            ),
        )
    }
}

/**
 * Strictly single-document read-only client for `orgCodes/{docId}` (lowercase doc id).
 * Never queries or lists `orgCodes` and never performs any Firestore writes.
 */
interface SchoolLookupClient {
    suspend fun lookupSchoolByCode(code: String): SchoolLookupResult
}

internal sealed interface OrgCodeDocReadResult {
    data class Success(val exists: Boolean, val data: Map<String, Any?>?) : OrgCodeDocReadResult
    data class Failure(val error: Throwable) : OrgCodeDocReadResult
}

class FirebaseSchoolLookupClient(
    private val context: Context? = null,
    private val operationTimeoutMs: Long = DEFAULT_OPERATION_TIMEOUT_MS,
    private val firestoreProvider: () -> FirebaseFirestore = {
        ParentFirestoreProvider.getFirestore(context)
    },
    private val readMeter: ParentReadMeter = ParentReadMeter.shared,
) : SchoolLookupClient {

    private var docFetcher: (suspend (docId: String) -> OrgCodeDocReadResult)? = null

    internal constructor(
        readMeter: ParentReadMeter,
        docFetcher: suspend (docId: String) -> OrgCodeDocReadResult,
    ) : this(readMeter = readMeter) {
        this.docFetcher = docFetcher
    }

    private suspend fun fetchOrgCodeDoc(docId: String): OrgCodeDocReadResult =
        docFetcher?.let { fetcher ->
            runCatching { fetcher(docId) }.getOrElse { OrgCodeDocReadResult.Failure(it) }
        } ?: runCatching {
            val db = firestoreProvider()
            val doc = db.collection(COLLECTION_ORG_CODES)
                .document(docId)
                .get(Source.SERVER)
                .awaitResultWithTimeout()
            OrgCodeDocReadResult.Success(exists = doc.exists(), data = doc.data)
        }.getOrElse { OrgCodeDocReadResult.Failure(it) }

    override suspend fun lookupSchoolByCode(code: String): SchoolLookupResult {
        val candidates = SchoolCodeNormalizer.lookupCandidates(code)
        if (candidates.isEmpty()) {
            return SchoolLookupResult.NotFound
        }
        val cleanCode = candidates.first()
        val docId = orgCodeDocId(cleanCode)
        var matchedCode = cleanCode
        var readResult = fetchOrgCodeDoc(docId)

        if (readResult is OrgCodeDocReadResult.Success && !readResult.exists && candidates.size > 1) {
            readMeter.onAuxiliaryServerRead(ParentReadMeter.ReadSourceArea.SCHOOL_LOOKUP, docCount = 0)
            val fallbackCode = candidates[1]
            matchedCode = fallbackCode
            readResult = fetchOrgCodeDoc(fallbackCode.lowercase(Locale.US))
        }

        return when (readResult) {
            is OrgCodeDocReadResult.Success -> {
                readMeter.onAuxiliaryServerRead(
                    ParentReadMeter.ReadSourceArea.SCHOOL_LOOKUP,
                    docCount = if (readResult.exists) 1 else 0,
                )
                OrgCodeDocumentParser.parse(
                    requestedCode = matchedCode,
                    exists = readResult.exists,
                    data = readResult.data,
                )
            }
            is OrgCodeDocReadResult.Failure -> {
                val err = readResult.error
                readMeter.onAuxiliaryServerRead(ParentReadMeter.ReadSourceArea.SCHOOL_LOOKUP, docCount = 0)
                if (err is SchoolLookupTimeoutException) {
                    SchoolLookupResult.Offline
                } else if (err.isFirebaseNotConfigured()) {
                    SchoolLookupResult.NotConfigured
                } else {
                    when ((err as? FirebaseFirestoreException)?.code) {
                        FirebaseFirestoreException.Code.NOT_FOUND -> SchoolLookupResult.NotFound
                        FirebaseFirestoreException.Code.PERMISSION_DENIED -> SchoolLookupResult.PermissionDenied
                        FirebaseFirestoreException.Code.UNAVAILABLE,
                        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                        -> SchoolLookupResult.Offline
                        else -> SchoolLookupResult.Error
                    }
                }
            }
        }
    }

    private class SchoolLookupTimeoutException : RuntimeException("school_lookup_timeout")

    private suspend fun <T> Task<T>.awaitResultWithTimeout(): T {
        return withTimeoutOrNull(operationTimeoutMs) { awaitResult() }
            ?: throw SchoolLookupTimeoutException()
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnCompleteListener { task ->
            if (!cont.isActive) return@addOnCompleteListener
            val ex = task.exception
            if (ex != null) {
                cont.resumeWith(Result.failure(ex))
            } else {
                @Suppress("UNCHECKED_CAST")
                cont.resume(task.result as T)
            }
        }
    }

    companion object {
        const val COLLECTION_ORG_CODES = "orgCodes"
        const val DEFAULT_OPERATION_TIMEOUT_MS = 12_000L
    }
}

sealed interface ResolvedChildJoinToken {
    data class Ready(
        val orgId: String,
        val code: String,
        val fullToken: String,
        val skippedSchoolStep: Boolean = false,
        val isDemoToken: Boolean = false,
    ) : ResolvedChildJoinToken

    data object Empty : ResolvedChildJoinToken
    data object MissingSchool : ResolvedChildJoinToken
    data class SchoolMismatch(
        val expectedOrgId: String,
        val tokenOrgId: String,
    ) : ResolvedChildJoinToken

    data object AmbiguousCharacters : ResolvedChildJoinToken
    data object InvalidFormat : ResolvedChildJoinToken
}

/**
 * Resolves either a bare child code (`CODE`, combined with a confirmed [ConfirmedSchool]) or a
 * pasted full link token (`orgId~CODE`), including explicit demo tokens and school mismatch checks.
 */
object ChildJoinTokenResolver {
    private val UNICODE_DASH_SEPARATORS = setOf('—', '–', '－', '−', '﹣')

    fun normalizeChildInput(raw: String): String {
        val folded = SchoolCodeNormalizer.foldTextForCodes(raw)
        val hasTilde = LinkCodeValidator.normalizeInput(folded).contains(LinkCodeValidator.TOKEN_SEPARATOR)
        return if (hasTilde) {
            LinkCodeValidator.normalizeInput(folded)
        } else {
            val cleaned = buildString(folded.length) {
                for (ch in folded.uppercase(Locale.US)) {
                    if (ch.isWhitespace() || ch == '-' || ch == '_' || ch in UNICODE_DASH_SEPARATORS) continue
                    append(ch)
                }
            }
            cleaned
        }
    }

    /**
     * Formats Step 2 child-code input for display:
     * - Full tokens containing `~` keep `<orgId>~<CODE>` normalization.
     * - In demo mode, inputs starting with `DEMO` preserve up to 10 characters so `DEMOCHILD1` works.
     * - Otherwise cleans pasted/typed slip codes, caps at 8 characters, and formats as `"XXXX XXXX"`.
     */
    fun formatChildInputForDisplay(raw: String, isDemoMode: Boolean = false): String {
        val folded = SchoolCodeNormalizer.foldTextForCodes(raw)
        val tokenCandidate = LinkCodeValidator.normalizeInput(folded)
        if (LinkCodeValidator.TOKEN_SEPARATOR in tokenCandidate) {
            return tokenCandidate
        }
        val bareStripped = normalizeChildInput(folded)
        if (isDemoMode && bareStripped.startsWith("DEMO", ignoreCase = true)) {
            return bareStripped.take(SchoolCodeNormalizer.DEMO_CHILD_CODE.length)
        }
        return LinkCodeValidator.formatSlipCodeInput(folded)
    }

    fun resolve(
        rawInput: String,
        confirmedSchool: ConfirmedSchool?,
        isDemoMode: Boolean = false,
    ): ResolvedChildJoinToken {
        val folded = SchoolCodeNormalizer.foldTextForCodes(rawInput).trim()
        if (folded.isEmpty()) return ResolvedChildJoinToken.Empty

        val normalized = normalizeChildInput(folded)
        if (normalized.isEmpty()) return ResolvedChildJoinToken.Empty

        if (isDemoMode) {
            val bareDemoMatch = normalized == SchoolCodeNormalizer.DEMO_CHILD_CODE &&
                (confirmedSchool == null || confirmedSchool.orgId == SchoolCodeNormalizer.DEMO_SCHOOL_ORG_ID)
            val fullDemoMatch = normalized.equals(
                "${SchoolCodeNormalizer.DEMO_SCHOOL_ORG_ID}~${SchoolCodeNormalizer.DEMO_CHILD_CODE}",
                ignoreCase = true,
            )
            if (bareDemoMatch || fullDemoMatch) {
                if (confirmedSchool != null &&
                    fullDemoMatch &&
                    confirmedSchool.orgId != SchoolCodeNormalizer.DEMO_SCHOOL_ORG_ID
                ) {
                    return ResolvedChildJoinToken.SchoolMismatch(
                        expectedOrgId = confirmedSchool.orgId,
                        tokenOrgId = SchoolCodeNormalizer.DEMO_SCHOOL_ORG_ID,
                    )
                }
                return ResolvedChildJoinToken.Ready(
                    orgId = SchoolCodeNormalizer.DEMO_SCHOOL_ORG_ID,
                    code = SchoolCodeNormalizer.DEMO_CHILD_CODE,
                    fullToken = "${SchoolCodeNormalizer.DEMO_SCHOOL_ORG_ID}~${SchoolCodeNormalizer.DEMO_CHILD_CODE}",
                    skippedSchoolStep = confirmedSchool == null,
                    isDemoToken = true,
                )
            }
        }

        if (LinkCodeValidator.TOKEN_SEPARATOR in normalized) {
            return when (val validated = LinkCodeValidator.validate(normalized)) {
                is LinkCodeValidator.ValidationResult.Valid -> {
                    if (confirmedSchool != null && validated.orgId != confirmedSchool.orgId) {
                        ResolvedChildJoinToken.SchoolMismatch(
                            expectedOrgId = confirmedSchool.orgId,
                            tokenOrgId = validated.orgId,
                        )
                    } else {
                        ResolvedChildJoinToken.Ready(
                            orgId = validated.orgId,
                            code = validated.code,
                            fullToken = validated.normalizedCode,
                            skippedSchoolStep = confirmedSchool == null,
                        )
                    }
                }
                LinkCodeValidator.ValidationResult.AmbiguousCharacters ->
                    ResolvedChildJoinToken.AmbiguousCharacters
                LinkCodeValidator.ValidationResult.BareLegacyCode,
                LinkCodeValidator.ValidationResult.InvalidLength,
                LinkCodeValidator.ValidationResult.InvalidCharacters,
                -> ResolvedChildJoinToken.InvalidFormat
            }
        }

        if (confirmedSchool == null || confirmedSchool.orgId.isBlank()) {
            return ResolvedChildJoinToken.MissingSchool
        }

        val cleanCode = buildString(normalized.length) {
            for (ch in normalized.uppercase(Locale.US)) {
                if (ch.isWhitespace() || ch == '-' || ch == '_' || ch in UNICODE_DASH_SEPARATORS) continue
                append(ch)
            }
        }
        val syntheticFullToken = "${confirmedSchool.orgId.trim()}~$cleanCode"
        return when (val validated = LinkCodeValidator.validate(syntheticFullToken)) {
            is LinkCodeValidator.ValidationResult.Valid -> ResolvedChildJoinToken.Ready(
                orgId = validated.orgId,
                code = validated.code,
                fullToken = validated.normalizedCode,
                skippedSchoolStep = false,
            )
            LinkCodeValidator.ValidationResult.AmbiguousCharacters ->
                ResolvedChildJoinToken.AmbiguousCharacters
            LinkCodeValidator.ValidationResult.BareLegacyCode,
            LinkCodeValidator.ValidationResult.InvalidLength,
            LinkCodeValidator.ValidationResult.InvalidCharacters,
            -> ResolvedChildJoinToken.InvalidFormat
        }
    }
}

enum class LinkErrorCode(val code: String, @StringRes val messageRes: Int) {
    SCHOOL_NOT_FOUND("E-LINK-01", R.string.link_error_school_not_found),
    SCHOOL_PERMISSION_DENIED("E-LINK-02", R.string.link_error_school_permission_denied),
    OFFLINE_OR_TIMEOUT("E-LINK-03", R.string.link_child_error_offline),
    SCHOOL_INVALID_FORMAT("E-LINK-04", R.string.link_error_school_invalid_format),
    CHILD_INVALID_FORMAT("E-LINK-05", R.string.link_error_child_invalid_format),
    AMBIGUOUS_CHARACTERS("E-LINK-06", R.string.link_child_error_ambiguous),
    SCHOOL_MISMATCH("E-LINK-07", R.string.link_error_school_mismatch),
    CODE_NOT_FOUND("E-LINK-08", R.string.link_child_error_not_found),
    CODE_EXPIRED("E-LINK-09", R.string.link_child_error_expired),
    CODE_REVOKED("E-LINK-10", R.string.link_child_error_revoked),
    CODE_ALREADY_USED("E-LINK-11", R.string.link_child_error_used),
    ALREADY_LINKED("E-LINK-12", R.string.link_child_error_already_linked),
    TOO_MANY_GUARDIANS("E-LINK-13", R.string.link_child_error_too_many_guardians),
    CHILD_LEFT("E-LINK-14", R.string.link_child_error_child_left),
    RATE_LIMITED("E-LINK-15", R.string.link_child_error_rate_limited),
    CODE_PERMISSION_DENIED("E-LINK-16", R.string.link_child_error_code_permission),
    BATCH_PERMISSION_DENIED("E-LINK-17", R.string.link_child_error_batch_permission),
    UNKNOWN("E-LINK-18", R.string.link_child_error_permission),
    SCHOOL_SETUP_INCOMPLETE("E-CFG-01", R.string.link_error_school_setup_incomplete),
}

data class MappedLinkError(
    val errorCode: LinkErrorCode,
    val formattedMessage: String,
    val isOfflineRetryable: Boolean = false,
    val suggestAdvancedToken: Boolean = false,
)

object LinkFlowErrorMapper {
    private fun localized(
        context: Context,
        language: AppLanguage,
        @StringRes resId: Int,
        vararg formatArgs: Any,
    ): String {
        val config = Configuration(context.resources.configuration).apply {
            setLocale(Locale.forLanguageTag(language.code))
        }
        val localizedContext = context.createConfigurationContext(config)
        return if (formatArgs.isEmpty()) {
            localizedContext.getString(resId)
        } else {
            localizedContext.getString(resId, *formatArgs)
        }
    }

    fun formatWithCode(
        context: Context,
        language: AppLanguage,
        errorCode: LinkErrorCode,
        vararg formatArgs: Any,
    ): MappedLinkError {
        runCatching {
            com.example.parent.diagnostics.MaskedErrorLogRegistry.record(
                errorCode = errorCode.code,
                areaTag = "link",
                rawHint = errorCode.name.lowercase(Locale.US).replace('_', ' '),
            )
        }
        val base = localized(context, language, errorCode.messageRes, *formatArgs)
        return MappedLinkError(
            errorCode = errorCode,
            formattedMessage = "$base (${errorCode.code})",
            isOfflineRetryable = errorCode == LinkErrorCode.OFFLINE_OR_TIMEOUT,
            suggestAdvancedToken = errorCode == LinkErrorCode.SCHOOL_PERMISSION_DENIED,
        )
    }

    fun fromSchoolLookupResult(
        context: Context,
        language: AppLanguage,
        result: SchoolLookupResult,
    ): MappedLinkError? = when (result) {
        is SchoolLookupResult.Found -> null
        SchoolLookupResult.NotFound -> formatWithCode(context, language, LinkErrorCode.SCHOOL_NOT_FOUND)
        SchoolLookupResult.PermissionDenied ->
            formatWithCode(context, language, LinkErrorCode.SCHOOL_PERMISSION_DENIED)
        SchoolLookupResult.NotConfigured ->
            formatWithCode(context, language, LinkErrorCode.SCHOOL_SETUP_INCOMPLETE)
        SchoolLookupResult.Offline -> formatWithCode(context, language, LinkErrorCode.OFFLINE_OR_TIMEOUT)
        SchoolLookupResult.Error -> formatWithCode(context, language, LinkErrorCode.UNKNOWN)
    }

    fun fromPrepareOutcome(
        context: Context,
        language: AppLanguage,
        outcome: PrepareLinkOutcome,
    ): MappedLinkError? = when (outcome) {
        is PrepareLinkOutcome.ReadyToConfirm -> null
        PrepareLinkOutcome.BareLegacyCode,
        PrepareLinkOutcome.InvalidFormat,
        -> formatWithCode(context, language, LinkErrorCode.CHILD_INVALID_FORMAT)
        PrepareLinkOutcome.AmbiguousCharacters ->
            formatWithCode(context, language, LinkErrorCode.AMBIGUOUS_CHARACTERS)
        is PrepareLinkOutcome.RateLimited ->
            if (outcome.remainingSeconds < 60) {
                val errCode = LinkErrorCode.RATE_LIMITED
                runCatching {
                    com.example.parent.diagnostics.MaskedErrorLogRegistry.record(
                        errorCode = errCode.code,
                        areaTag = "link",
                        rawHint = "rate_limited",
                    )
                }
                val base = localized(
                    context,
                    language,
                    R.string.link_child_error_rate_limited_seconds,
                    outcome.remainingSeconds.coerceAtLeast(1),
                )
                MappedLinkError(
                    errorCode = errCode,
                    formattedMessage = "$base (${errCode.code})",
                )
            } else {
                formatWithCode(context, language, LinkErrorCode.RATE_LIMITED, outcome.remainingMinutes)
            }
        PrepareLinkOutcome.NotFound ->
            formatWithCode(context, language, LinkErrorCode.CODE_NOT_FOUND)
        PrepareLinkOutcome.CodePermissionDenied ->
            formatWithCode(context, language, LinkErrorCode.CODE_PERMISSION_DENIED)
        PrepareLinkOutcome.NotConfigured ->
            formatWithCode(context, language, LinkErrorCode.SCHOOL_SETUP_INCOMPLETE)
        PrepareLinkOutcome.Expired ->
            formatWithCode(context, language, LinkErrorCode.CODE_EXPIRED)
        PrepareLinkOutcome.Revoked ->
            formatWithCode(context, language, LinkErrorCode.CODE_REVOKED)
        PrepareLinkOutcome.AlreadyUsed ->
            formatWithCode(context, language, LinkErrorCode.CODE_ALREADY_USED)
        PrepareLinkOutcome.AlreadyLinked ->
            formatWithCode(context, language, LinkErrorCode.ALREADY_LINKED)
        PrepareLinkOutcome.TooManyGuardians ->
            formatWithCode(context, language, LinkErrorCode.TOO_MANY_GUARDIANS)
        PrepareLinkOutcome.ChildLeftOrInactive ->
            formatWithCode(context, language, LinkErrorCode.CHILD_LEFT)
        PrepareLinkOutcome.Offline ->
            formatWithCode(context, language, LinkErrorCode.OFFLINE_OR_TIMEOUT)
        PrepareLinkOutcome.PermissionDenied,
        PrepareLinkOutcome.GenericError,
        -> formatWithCode(context, language, LinkErrorCode.UNKNOWN)
    }

    fun fromRedeemOutcome(
        context: Context,
        language: AppLanguage,
        outcome: LinkChildOutcome,
    ): MappedLinkError? = when (outcome) {
        is LinkChildOutcome.Success -> null
        LinkChildOutcome.TooManyGuardians ->
            formatWithCode(context, language, LinkErrorCode.TOO_MANY_GUARDIANS)
        LinkChildOutcome.BatchPermissionDenied ->
            formatWithCode(context, language, LinkErrorCode.BATCH_PERMISSION_DENIED)
        LinkChildOutcome.Offline ->
            formatWithCode(context, language, LinkErrorCode.OFFLINE_OR_TIMEOUT)
        LinkChildOutcome.PermissionDenied,
        LinkChildOutcome.GenericError,
        -> formatWithCode(context, language, LinkErrorCode.UNKNOWN)
    }
}

data class SchoolLookupDiagnosticSnapshot(
    val schoolCodeEntered: String = "",
    val orgIdTail: String = "",
    val schoolName: String = "",
    val lookupResultLabel: String = "NOT_RUN",
    val lastErrorCode: String = "",
    val updatedAtMs: Long = 0L,
) {
    fun toShareableSummary(): String {
        val codePart = schoolCodeEntered.ifBlank { "none" }
        val tailPart = orgIdTail.ifBlank { "none" }
        val errPart = lastErrorCode.ifBlank { "none" }
        val hintPart = if (
            lookupResultLabel == "PERMISSION_DENIED" ||
            lastErrorCode == LinkErrorCode.SCHOOL_PERMISSION_DENIED.code
        ) {
            ", hint=code_format_rule_mismatch"
        } else {
            ""
        }
        return "code=$codePart, orgIdTail=$tailPart, result=$lookupResultLabel, err=$errPart$hintPart"
    }
}

/**
 * In-memory PII-safe tracker for the latest school lookup and link error code surfaced on [LinkCheckScreen].
 */
object SchoolLookupDiagnosticsStore {
    private val mutableSnapshot = MutableStateFlow(SchoolLookupDiagnosticSnapshot())
    val snapshot: StateFlow<SchoolLookupDiagnosticSnapshot> = mutableSnapshot.asStateFlow()

    fun current(): SchoolLookupDiagnosticSnapshot = mutableSnapshot.value

    fun formatOrgIdTail(orgId: String): String {
        val clean = orgId.trim()
        if (clean.isEmpty()) return ""
        return if (clean.length <= 4) {
            LinkCheckMasking.maskToken(clean)
        } else {
            "...${clean.takeLast(4)}"
        }
    }

    fun recordLookup(
        schoolCodeEntered: String,
        orgId: String = "",
        schoolName: String = "",
        resultLabel: String,
        errorCode: String = "",
        nowMs: Long = System.currentTimeMillis(),
    ) {
        mutableSnapshot.value = SchoolLookupDiagnosticSnapshot(
            schoolCodeEntered = SchoolCodeNormalizer.resolveDisplayCode(schoolCodeEntered),
            orgIdTail = formatOrgIdTail(orgId),
            schoolName = schoolName.trim(),
            lookupResultLabel = resultLabel,
            lastErrorCode = errorCode.trim(),
            updatedAtMs = nowMs,
        )
    }

    fun recordErrorCodeOnly(
        errorCode: String,
        orgId: String = "",
        nowMs: Long = System.currentTimeMillis(),
    ) {
        val existing = mutableSnapshot.value
        mutableSnapshot.value = existing.copy(
            orgIdTail = formatOrgIdTail(orgId).ifBlank { existing.orgIdTail },
            lastErrorCode = errorCode.trim(),
            updatedAtMs = nowMs,
        )
    }

    fun reset() {
        mutableSnapshot.value = SchoolLookupDiagnosticSnapshot()
    }
}
