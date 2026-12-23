package com.example.parent.data

import android.content.Context
import com.example.parent.diagnostics.CrashReporter
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildSummary
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Parses and validates school-issued guardian link tokens of the form `<orgId>~<CODE>` where
 * `<orgId>` preserves exact organization document ID casing and `<CODE>` uses the printed-slip
 * alphabet `ABCDEFGHJKLMNPQRSTUVWXYZ23456789` (excluding ambiguous `0`, `1`, `I`, `O`).
 *
 * Strips spaces, newlines, and zero-width Unicode characters commonly introduced by messaging apps.
 */
object LinkCodeValidator {
    const val TOKEN_SEPARATOR = '~'
    const val CODE_LENGTH = 8
    const val SLIP_GROUP_SIZE = 4
    const val LEGACY_MIN_LENGTH = 6
    const val LEGACY_MAX_LENGTH = 8

    const val SLIP_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val EXCLUDED_AMBIGUOUS_CHARS = setOf('0', '1', 'I', 'O')
    val VALID_SLIP_CHARS: Set<Char> = SLIP_ALPHABET.toSet()

    private val ZERO_WIDTH_CHARS = setOf('\u200B', '\u200C', '\u200D', '\uFEFF', '\u2060')
    private val TILDE_VARIANTS = setOf('~', '～', '〜', '∼', '˜')
    private val UNICODE_DASH_SEPARATORS = setOf('—', '–', '－', '−', '﹣')

    sealed interface ValidationResult {
        data class Valid(
            val normalizedCode: String,
            val orgId: String,
            val code: String,
        ) : ValidationResult

        data object BareLegacyCode : ValidationResult
        data object InvalidLength : ValidationResult
        data object AmbiguousCharacters : ValidationResult
        data object InvalidCharacters : ValidationResult
    }

    private fun foldFullWidthChar(ch: Char): Char = when (ch) {
        in '\uFF01'..'\uFF5E' -> (ch.code - 0xFEE0).toChar()
        '\u3000' -> ' '
        else -> ch
    }

    private fun preClean(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            if (ch in ZERO_WIDTH_CHARS) continue
            val folded = foldFullWidthChar(ch)
            append(if (folded in TILDE_VARIANTS) TOKEN_SEPARATOR else folded)
        }
    }

    private fun extractCandidateIfProse(cleaned: String): String {
        val tildeIdx = cleaned.indexOf(TOKEN_SEPARATOR)
        if (tildeIdx < 0) return cleaned
        // If there is only a single token possibly with spaces around ~ or grouped code (no prose prefix/suffix)
        // vs a WhatsApp message like "Hello Parent! Use code Org_Alpha ~ ab-cd 2345 valid 7 days":
        val leftPart = cleaned.substring(0, tildeIdx).trimEnd()
        val hasSpaceOnLeft = leftPart.any { it.isWhitespace() }
        val rightPart = cleaned.substring(tildeIdx + 1)
        val rightTokens = rightPart.split(Regex("[\\s\\n\\r]+")).filter { it.isNotEmpty() }

        if (!hasSpaceOnLeft && rightTokens.size <= 1) {
            return cleaned
        }

        val orgToken = leftPart.split(Regex("[\\s\\n\\r:：,;\"'()\\[\\]]+"))
            .lastOrNull { it.isNotBlank() }
            .orEmpty()

        // Collect contiguous code tokens after ~ up to LEGACY_MAX_LENGTH clean characters without
        // swallowing trailing prose words ("valid", "for", "days", etc.).
        val codeBuilder = StringBuilder()
        for (lineOrToken in rightTokens) {
            val trimmed = lineOrToken.trim(',', '.', ';', ':', ')', ']', '"', '\'')
            if (trimmed.isEmpty()) break
            val strippedToken = buildString {
                for (c in trimmed) {
                    if (c == '-' || c == '_' || c in UNICODE_DASH_SEPARATORS) continue
                    append(c)
                }
            }
            if (strippedToken.isEmpty() || !strippedToken.all { it.isLetterOrDigit() }) break
            if (codeBuilder.isNotEmpty() && codeBuilder.length + strippedToken.length > LEGACY_MAX_LENGTH) {
                break
            }
            codeBuilder.append(strippedToken)
            if (codeBuilder.length >= LEGACY_MAX_LENGTH) break
        }

        return if (orgToken.isNotEmpty() && codeBuilder.isNotEmpty()) {
            "$orgToken$TOKEN_SEPARATOR$codeBuilder"
        } else {
            cleaned
        }
    }

    fun stripInvisibleAndWhitespace(raw: String): String {
        val extracted = extractCandidateIfProse(preClean(raw))
        val sb = StringBuilder(extracted.length)
        for (ch in extracted) {
            if (ch in ZERO_WIDTH_CHARS || ch.isWhitespace()) continue
            sb.append(ch)
        }
        return sb.toString()
    }

    private fun canonicalizeSeparator(stripped: String): String {
        val tildeReplaced = buildString(stripped.length) {
            for (ch in stripped) {
                append(if (ch in TILDE_VARIANTS) TOKEN_SEPARATOR else ch)
            }
        }
        if (TOKEN_SEPARATOR in tildeReplaced) return tildeReplaced

        val dashIdx = tildeReplaced.lastIndexOfAny(UNICODE_DASH_SEPARATORS.toCharArray())
        if (dashIdx > 0 && dashIdx < tildeReplaced.lastIndex) {
            val suffixClean = buildString {
                for (ch in tildeReplaced.substring(dashIdx + 1)) {
                    if (ch == '-' || ch == '_' || ch in UNICODE_DASH_SEPARATORS) continue
                    append(ch)
                }
            }
            if (suffixClean.length in LEGACY_MIN_LENGTH..LEGACY_MAX_LENGTH) {
                return buildString(tildeReplaced.length) {
                    append(tildeReplaced, 0, dashIdx)
                    append(TOKEN_SEPARATOR)
                    append(tildeReplaced, dashIdx + 1, tildeReplaced.length)
                }
            }
        }
        return tildeReplaced
    }

    /**
     * Normalizes pasted or typed input while preserving `<orgId>` case before `~` and
     * uppercasing/cleaning `<CODE>` after `~`. Supports full-width/Unicode tilde and dash separators
     * as well as multi-word messaging-app snippets.
     */
    fun normalizeInput(raw: String): String {
        val cleaned = canonicalizeSeparator(stripInvisibleAndWhitespace(raw))
        val tildeIndex = cleaned.indexOf(TOKEN_SEPARATOR)
        if (tildeIndex < 0) {
            return cleaned
        }
        val orgPart = cleaned.substring(0, tildeIndex)
        val rawCodePart = cleaned.substring(tildeIndex + 1)
        val cleanCode = buildString(rawCodePart.length) {
            for (ch in rawCodePart.uppercase(Locale.US)) {
                if (ch == '-' || ch == '_' || ch in UNICODE_DASH_SEPARATORS) continue
                append(ch)
            }
        }
        return "$orgPart$TOKEN_SEPARATOR$cleanCode"
    }

    fun validate(raw: String): ValidationResult {
        val cleaned = canonicalizeSeparator(stripInvisibleAndWhitespace(raw))
        if (cleaned.isEmpty()) return ValidationResult.InvalidLength

        val tildeCount = cleaned.count { it == TOKEN_SEPARATOR }
        if (tildeCount == 0) {
            val bareUpper = buildString(cleaned.length) {
                for (ch in cleaned.uppercase(Locale.US)) {
                    if (ch == '-' || ch == '_' || ch in UNICODE_DASH_SEPARATORS) continue
                    append(ch)
                }
            }
            return if (
                bareUpper.length in LEGACY_MIN_LENGTH..LEGACY_MAX_LENGTH &&
                bareUpper.all { it in 'A'..'Z' || it in '0'..'9' }
            ) {
                ValidationResult.BareLegacyCode
            } else {
                ValidationResult.InvalidLength
            }
        }

        if (tildeCount > 1) return ValidationResult.InvalidCharacters

        val tildeIdx = cleaned.indexOf(TOKEN_SEPARATOR)
        val orgId = cleaned.substring(0, tildeIdx).trim()
        val rawCodePart = cleaned.substring(tildeIdx + 1)
        val codePart = buildString(rawCodePart.length) {
            for (ch in rawCodePart.uppercase(Locale.US)) {
                if (ch == '-' || ch == '_' || ch in UNICODE_DASH_SEPARATORS) continue
                append(ch)
            }
        }

        if (orgId.isEmpty() || orgId.contains('/')) {
            return ValidationResult.InvalidCharacters
        }
        if (codePart.length !in LEGACY_MIN_LENGTH..LEGACY_MAX_LENGTH) {
            return ValidationResult.InvalidLength
        }
        if (codePart.any { it in EXCLUDED_AMBIGUOUS_CHARS }) {
            return ValidationResult.AmbiguousCharacters
        }
        if (codePart.any { it !in VALID_SLIP_CHARS }) {
            return ValidationResult.InvalidCharacters
        }
        return ValidationResult.Valid(
            normalizedCode = "$orgId$TOKEN_SEPARATOR$codePart",
            orgId = orgId,
            code = codePart,
        )
    }

    /**
     * Cleans pasted or typed bare printed-slip codes (removes spaces, hyphens, underscores,
     * zero-width chars, folds full-width & Devanagari digits, uppercases), caps at [CODE_LENGTH]
     * (8 characters), and formats grouped as `"XXXX XXXX"`.
     */
    fun formatSlipCodeInput(raw: String): String {
        val cleaned = buildString(CODE_LENGTH) {
            for (ch in preClean(raw)) {
                if (ch.isWhitespace() || ch == '-' || ch == '_' || ch in UNICODE_DASH_SEPARATORS) continue
                val folded = if (ch in '\u0966'..'\u096F') ('0'.code + (ch.code - 0x0966)).toChar() else ch
                val upper = folded.uppercaseChar()
                if (upper in 'A'..'Z' || upper in '0'..'9') {
                    append(upper)
                    if (length >= CODE_LENGTH) break
                }
            }
        }
        return if (cleaned.length <= SLIP_GROUP_SIZE) {
            cleaned
        } else {
            "${cleaned.substring(0, SLIP_GROUP_SIZE)} ${cleaned.substring(SLIP_GROUP_SIZE)}"
        }
    }

    /**
     * Returns only the first whitespace-delimited name token for confirmation copy so surnames,
     * fees, marks, phone numbers, or other child details are never shown in link confirmations.
     */
    fun extractFirstName(rawName: String): String {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return ""
        val firstToken = trimmed.split(Regex("\\s+")).firstOrNull { it.isNotBlank() }.orEmpty()
        return firstToken.take(32)
    }
}

/**
 * Client-side mistake-prevention cooldown helper.
 *
 * SECURITY NOTE: This cooldown only discourages accidental rapid retries on the parent's phone.
 * Real brute-force protection and link-code validation happen strictly server-side in Firestore
 * Security Rules / Main backend.
 *
 * Escalation schedule after [MAX_WRONG_ATTEMPTS] (5) consecutive wrong codes:
 * `60s -> 5 min -> 30 min` (capped at `30 min`).
 *
 * Uses monotonic `elapsedRealtime()` timestamps so changing the device wall clock cannot bypass
 * an active cooldown.
 */
object LinkCodeRateLimiter {
    const val MAX_WRONG_ATTEMPTS = 5
    const val COOLDOWN_TIER_1_MS = 60_000L
    const val COOLDOWN_TIER_2_MS = 5 * 60_000L
    const val COOLDOWN_TIER_3_MS = 30 * 60_000L
    const val COOLDOWN_DURATION_MS = COOLDOWN_TIER_1_MS
    val COOLDOWN_TIERS_MS: List<Long> = listOf(
        COOLDOWN_TIER_1_MS,
        COOLDOWN_TIER_2_MS,
        COOLDOWN_TIER_3_MS,
    )

    data class CooldownState(
        val wrongAttempts: Int = 0,
        val escalationTier: Int = 0,
        val anchorElapsedMs: Long = 0L,
        val durationMs: Long = 0L,
    )

    fun durationForTier(tier: Int): Long =
        COOLDOWN_TIERS_MS[tier.coerceIn(0, COOLDOWN_TIERS_MS.lastIndex)]

    /**
     * Returns true if the device rebooted while a cooldown was persisted (monotonic
     * `elapsedRealtime()` reset below [CooldownState.anchorElapsedMs]).
     */
    fun needsRebootReanchor(elapsedNowMs: Long, state: CooldownState): Boolean =
        state.durationMs > 0L && elapsedNowMs < state.anchorElapsedMs

    fun reanchorAfterReboot(state: CooldownState, elapsedNowMs: Long): CooldownState =
        if (state.durationMs <= 0L) {
            state
        } else {
            state.copy(anchorElapsedMs = elapsedNowMs.coerceAtLeast(0L))
        }

    fun remainingMs(elapsedNowMs: Long, state: CooldownState): Long {
        if (state.durationMs <= 0L) return 0L
        if (elapsedNowMs < state.anchorElapsedMs) {
            // Device rebooted: keep remaining cooldown bounded by the persisted tier duration.
            return state.durationMs
        }
        val elapsed = (elapsedNowMs - state.anchorElapsedMs).coerceAtLeast(0L)
        return (state.durationMs - elapsed).coerceAtLeast(0L)
    }

    fun isLockedOut(elapsedNowMs: Long, state: CooldownState): Boolean =
        remainingMs(elapsedNowMs, state) > 0L

    fun remainingSecondsCeil(elapsedNowMs: Long, state: CooldownState): Int {
        val remMs = remainingMs(elapsedNowMs, state)
        if (remMs == 0L) return 0
        return ((remMs + 999L) / 1000L).toInt().coerceAtLeast(1)
    }

    fun remainingMinutesCeil(elapsedNowMs: Long, state: CooldownState): Int {
        val remMs = remainingMs(elapsedNowMs, state)
        if (remMs == 0L) return 0
        return ((remMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
    }

    fun recordFailureMonotonic(state: CooldownState, elapsedNowMs: Long): CooldownState {
        if (isLockedOut(elapsedNowMs, state)) {
            return if (needsRebootReanchor(elapsedNowMs, state)) {
                reanchorAfterReboot(state, elapsedNowMs)
            } else {
                state
            }
        }
        val nextAttempts = state.wrongAttempts.coerceAtLeast(0) + 1
        return if (nextAttempts >= MAX_WRONG_ATTEMPTS) {
            val safeTier = state.escalationTier.coerceIn(0, COOLDOWN_TIERS_MS.lastIndex)
            val tierDuration = durationForTier(safeTier)
            val nextTier = (safeTier + 1).coerceAtMost(COOLDOWN_TIERS_MS.lastIndex)
            CooldownState(
                wrongAttempts = 0,
                escalationTier = nextTier,
                anchorElapsedMs = elapsedNowMs.coerceAtLeast(0L),
                durationMs = tierDuration,
            )
        } else {
            state.copy(
                wrongAttempts = nextAttempts,
                anchorElapsedMs = 0L,
                durationMs = 0L,
            )
        }
    }

    fun reset(): CooldownState = CooldownState()

    fun isLockedOut(nowMs: Long, cooldownUntilMs: Long): Boolean {
        return cooldownUntilMs > nowMs
    }

    fun remainingMinutesCeil(nowMs: Long, cooldownUntilMs: Long): Int {
        val remainingMs = (cooldownUntilMs - nowMs).coerceAtLeast(0L)
        if (remainingMs == 0L) return 0
        return ((remainingMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
    }

    fun recordFailure(
        currentAttempts: Int,
        nowMs: Long,
        cooldownDurationMs: Long = COOLDOWN_DURATION_MS,
    ): Pair<Int, Long> {
        val nextAttempts = currentAttempts.coerceAtLeast(0) + 1
        return if (nextAttempts >= MAX_WRONG_ATTEMPTS) {
            0 to (nowMs + cooldownDurationMs)
        } else {
            nextAttempts to 0L
        }
    }
}

data class LinkCodeRecord(
    val code: String,
    val orgId: String,
    val schoolId: String = "",
    val childKey: String,
    val childName: String = "",
    val schoolDisplayName: String = "",
    val expiresAtMs: Long? = null,
    val usesLeft: Int = 0,
    val maxUses: Int = 1,
    val revoked: Boolean = false,
)

sealed interface LinkCodeLookupResult {
    data class Found(val record: LinkCodeRecord) : LinkCodeLookupResult
    data object NotFound : LinkCodeLookupResult
    data object PermissionDenied : LinkCodeLookupResult
    data object NotConfigured : LinkCodeLookupResult
    data object Offline : LinkCodeLookupResult
    data object Error : LinkCodeLookupResult
}

sealed interface LinkSummaryPreview {
    data class Available(
        val summary: ChildSummary?,
        val childName: String,
        val schoolDisplayName: String,
        val status: ChildEnrollmentStatus,
        val guardianUids: List<String>,
    ) : LinkSummaryPreview

    data object AccessGatedByRules : LinkSummaryPreview
    data object NotFound : LinkSummaryPreview
    data object Offline : LinkSummaryPreview
    data object Error : LinkSummaryPreview
}

sealed interface SelfLinkWriteResult {
    data object Success : SelfLinkWriteResult
    data object TooManyGuardians : SelfLinkWriteResult
    data object PermissionDenied : SelfLinkWriteResult
    data object Offline : SelfLinkWriteResult
    data object Error : SelfLinkWriteResult
}

sealed interface UnlinkWriteResult {
    data object Success : UnlinkWriteResult
    data object PermissionDenied : UnlinkWriteResult
    data object Offline : UnlinkWriteResult
    data object Error : UnlinkWriteResult
}

data class PreparedLinkConfirmation(
    val orgId: String,
    val code: String,
    val childKey: String,
    val childName: String,
    val schoolDisplayName: String,
    val existingUsesLeft: Int,
    val previewSummary: ChildSummary? = null,
)

data class RedeemBatchSpec(
    val codeDocPath: String,
    val codeUpdates: Map<String, Any>,
    val summaryDocPath: String,
    val summaryUpdates: Map<String, Any>,
)

interface ParentLinkCodeClient {
    suspend fun lookupLinkCode(orgId: String, code: String): LinkCodeLookupResult
    suspend fun fetchSummaryForPreview(orgId: String, childKey: String, nowMs: Long): LinkSummaryPreview
    suspend fun redeemLinkBatch(
        orgId: String,
        code: String,
        childKey: String,
        uid: String,
        existingUsesLeft: Int,
        updatedAtMs: Long,
    ): SelfLinkWriteResult

    suspend fun fetchLinkedChildSummary(orgId: String, childKey: String, nowMs: Long): ChildSummaryMapper.MapResult?
    suspend fun unlinkSelfFromChildSummary(
        documentPath: String,
        uid: String,
        updatedAtMs: Long,
    ): UnlinkWriteResult
}

/**
 * Sole Firestore write site in the Parent app, strictly restricted to TWO narrowly-scoped writes:
 * 1. Atomic 2-update `WriteBatch` on link-code redemption:
 *    - `organisations/{orgId}/parentLinkCodes/{CODE}`: decrements `usesLeft` by 1
 *    - `organisations/{orgId}/childSummaries/{childKey}`: adds `uid` via `FieldValue.arrayUnion`,
 *      records `lastLinkCode`, and updates `updatedAtMs`
 * 2. Self-unlink `.update` on `organisations/{orgId}/childSummaries/{childKey}`:
 *    - removes caller `uid` via `FieldValue.arrayRemove` and updates `updatedAtMs`
 *
 * Full document creates, overwrites, deletes, collection scans on `parentLinkCodes`, and
 * transactions are never performed.
 */
class FirebaseParentLinkCodeClient(
    private val context: Context? = null,
    private val operationTimeoutMs: Long = DEFAULT_OPERATION_TIMEOUT_MS,
    private val firestoreProvider: () -> FirebaseFirestore = {
        ParentFirestoreProvider.getFirestore(context)
    },
) : ParentLinkCodeClient {

    override suspend fun lookupLinkCode(orgId: String, code: String): LinkCodeLookupResult {
        return runCatching {
            val db = firestoreProvider()
            db.collection(COLLECTION_ORGANISATIONS)
                .document(orgId)
                .collection(COLLECTION_PARENT_LINK_CODES)
                .document(code)
                .get(Source.SERVER)
                .awaitResultWithTimeout()
        }.fold(
            onSuccess = { doc ->
                if (!doc.exists()) {
                    LinkCodeLookupResult.NotFound
                } else {
                    val docOrgId = doc.getString(FIELD_ORG_ID)?.trim().orEmpty().ifBlank { orgId }
                    val schoolId = doc.getString(FIELD_SCHOOL_ID)?.trim().orEmpty()
                    val childKey = doc.getString(FIELD_CHILD_KEY)?.trim().orEmpty()
                    val childName = doc.getString(FIELD_CHILD_NAME)?.trim().orEmpty()
                    val schoolDisplayName = doc.getString(FIELD_SCHOOL_DISPLAY_NAME)?.trim().orEmpty()
                        .ifBlank { doc.getString(FIELD_SCHOOL_NAME)?.trim().orEmpty() }
                    val expiresAtMs = (doc.get(FIELD_EXPIRES_AT_MS) as? Number)?.toLong()
                    val usesLeft = (doc.get(FIELD_USES_LEFT) as? Number)?.toInt() ?: 0
                    val maxUses = (doc.get(FIELD_MAX_USES) as? Number)?.toInt() ?: 1
                    val revoked = (doc.getBoolean(FIELD_REVOKED)) ?: false
                    val storedCode = doc.getString(FIELD_CODE)?.trim().orEmpty().ifBlank { code }
                    if (docOrgId.isBlank() || childKey.isBlank()) {
                        LinkCodeLookupResult.NotFound
                    } else {
                        LinkCodeLookupResult.Found(
                            LinkCodeRecord(
                                code = storedCode,
                                orgId = docOrgId,
                                schoolId = schoolId,
                                childKey = childKey,
                                childName = childName,
                                schoolDisplayName = schoolDisplayName,
                                expiresAtMs = expiresAtMs,
                                usesLeft = usesLeft,
                                maxUses = maxUses,
                                revoked = revoked,
                            ),
                        )
                    }
                }
            },
            onFailure = { err ->
                if (err is LinkTimeoutException) {
                    LinkCodeLookupResult.Offline
                } else if (err.isFirebaseNotConfigured()) {
                    LinkCodeLookupResult.NotConfigured
                } else {
                    val ffeCode = (err as? FirebaseFirestoreException)?.code
                    when (ffeCode) {
                        FirebaseFirestoreException.Code.NOT_FOUND -> LinkCodeLookupResult.NotFound
                        FirebaseFirestoreException.Code.PERMISSION_DENIED -> LinkCodeLookupResult.PermissionDenied
                        FirebaseFirestoreException.Code.UNAVAILABLE,
                        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                        -> LinkCodeLookupResult.Offline
                        else -> LinkCodeLookupResult.Error
                    }
                }
            },
        )
    }

    override suspend fun fetchSummaryForPreview(
        orgId: String,
        childKey: String,
        nowMs: Long,
    ): LinkSummaryPreview {
        return runCatching {
            val db = firestoreProvider()
            db.collection(COLLECTION_ORGANISATIONS)
                .document(orgId)
                .collection(COLLECTION_CHILD_SUMMARIES)
                .document(childKey)
                .get(Source.SERVER)
                .awaitResultWithTimeout()
        }.fold(
            onSuccess = { snapshot ->
                if (!snapshot.exists()) {
                    LinkSummaryPreview.NotFound
                } else {
                    val data = snapshot.data.orEmpty()
                    val guardianUids = (data[FIELD_GUARDIAN_UIDS] as? List<*>)
                        ?.mapNotNull { it as? String }
                        .orEmpty()
                    val rawName = (data[FIELD_CHILD_NAME] as? String)?.trim().orEmpty()
                    val rawSchool = (data[FIELD_SCHOOL_DISPLAY_NAME] as? String)?.trim().orEmpty()
                    val mapped = ChildSummaryMapper.mapDocument(snapshot, nowMs = nowMs)
                    val summary = (mapped as? ChildSummaryMapper.MapResult.Success)?.summary
                    val status = when {
                        summary != null -> summary.child.status
                        mapped == ChildSummaryMapper.MapResult.HiddenExpiredLeft -> ChildEnrollmentStatus.LEFT
                        else -> ChildEnrollmentStatus.ACTIVE
                    }
                    LinkSummaryPreview.Available(
                        summary = summary,
                        childName = summary?.child?.nameEn?.ifBlank { rawName } ?: rawName,
                        schoolDisplayName = summary?.child?.schoolLabelEn?.ifBlank { rawSchool } ?: rawSchool,
                        status = status,
                        guardianUids = guardianUids,
                    )
                }
            },
            onFailure = { err ->
                if (err is LinkTimeoutException) {
                    LinkSummaryPreview.Offline
                } else {
                    val ffeCode = (err as? FirebaseFirestoreException)?.code
                    when (ffeCode) {
                        FirebaseFirestoreException.Code.PERMISSION_DENIED -> LinkSummaryPreview.AccessGatedByRules
                        FirebaseFirestoreException.Code.UNAVAILABLE,
                        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                        -> LinkSummaryPreview.Offline
                        else -> LinkSummaryPreview.Error
                    }
                }
            },
        )
    }

    override suspend fun redeemLinkBatch(
        orgId: String,
        code: String,
        childKey: String,
        uid: String,
        existingUsesLeft: Int,
        updatedAtMs: Long,
    ): SelfLinkWriteResult {
        return runCatching {
            val db = firestoreProvider()
            val spec = buildRedeemBatchSpec(
                orgId = orgId,
                code = code,
                childKey = childKey,
                uid = uid,
                existingUsesLeft = existingUsesLeft,
                updatedAtMs = updatedAtMs,
            )
            val batch = db.batch()
            batch.update(db.document(spec.codeDocPath), spec.codeUpdates)
            batch.update(db.document(spec.summaryDocPath), spec.summaryUpdates)
            batch.commit().awaitResultWithTimeout()
        }.fold(
            onSuccess = { SelfLinkWriteResult.Success },
            onFailure = { err ->
                if (err is LinkTimeoutException) {
                    SelfLinkWriteResult.Offline
                } else {
                    val ffe = err as? FirebaseFirestoreException
                    val msg = ffe?.message.orEmpty().lowercase(Locale.US)
                    when (ffe?.code) {
                        FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                            if (msg.contains("limit") || msg.contains("max") || msg.contains("guardian")) {
                                SelfLinkWriteResult.TooManyGuardians
                            } else {
                                SelfLinkWriteResult.PermissionDenied
                            }
                        }
                        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED -> SelfLinkWriteResult.TooManyGuardians
                        FirebaseFirestoreException.Code.UNAVAILABLE,
                        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                        -> SelfLinkWriteResult.Offline
                        else -> SelfLinkWriteResult.Error
                    }
                }
            },
        )
    }

    override suspend fun fetchLinkedChildSummary(
        orgId: String,
        childKey: String,
        nowMs: Long,
    ): ChildSummaryMapper.MapResult? {
        return runCatching {
            val db = firestoreProvider()
            val snapshot = db.collection(COLLECTION_ORGANISATIONS)
                .document(orgId)
                .collection(COLLECTION_CHILD_SUMMARIES)
                .document(childKey)
                .get(Source.SERVER)
                .awaitResultWithTimeout()
            if (!snapshot.exists()) return null
            ChildSummaryMapper.mapDocument(snapshot, nowMs = nowMs)
        }.getOrNull()
    }

    override suspend fun unlinkSelfFromChildSummary(
        documentPath: String,
        uid: String,
        updatedAtMs: Long,
    ): UnlinkWriteResult {
        val cleanPath = documentPath.trim()
        if (cleanPath.isBlank()) return UnlinkWriteResult.Error
        return runCatching {
            val db = firestoreProvider()
            db.document(cleanPath).update(
                mapOf(
                    FIELD_GUARDIAN_UIDS to FieldValue.arrayRemove(uid),
                    FIELD_UPDATED_AT_MS to updatedAtMs,
                ),
            ).awaitResultWithTimeout()
        }.fold(
            onSuccess = { UnlinkWriteResult.Success },
            onFailure = { err ->
                if (err is LinkTimeoutException) {
                    UnlinkWriteResult.Offline
                } else {
                    when ((err as? FirebaseFirestoreException)?.code) {
                        FirebaseFirestoreException.Code.PERMISSION_DENIED -> UnlinkWriteResult.PermissionDenied
                        FirebaseFirestoreException.Code.UNAVAILABLE,
                        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                        -> UnlinkWriteResult.Offline
                        else -> UnlinkWriteResult.Error
                    }
                }
            },
        )
    }

    private class LinkTimeoutException : RuntimeException("link_operation_timeout")

    private suspend fun <T> Task<T>.awaitResultWithTimeout(): T {
        return withTimeoutOrNull(operationTimeoutMs) { awaitResult() }
            ?: throw LinkTimeoutException()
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
        const val MAX_GUARDIANS = 4
        const val DEFAULT_OPERATION_TIMEOUT_MS = 12_000L
        const val COLLECTION_ORGANISATIONS = "organisations"
        const val COLLECTION_PARENT_LINK_CODES = "parentLinkCodes"
        const val COLLECTION_CHILD_SUMMARIES = "childSummaries"
        const val FIELD_CODE = "code"
        const val FIELD_ORG_ID = "orgId"
        const val FIELD_SCHOOL_ID = "schoolId"
        const val FIELD_CHILD_KEY = "childKey"
        const val FIELD_CHILD_NAME = "childName"
        const val FIELD_SCHOOL_DISPLAY_NAME = "schoolDisplayName"
        const val FIELD_SCHOOL_NAME = "schoolName"
        const val FIELD_EXPIRES_AT_MS = "expiresAtMs"
        const val FIELD_USES_LEFT = "usesLeft"
        const val FIELD_MAX_USES = "maxUses"
        const val FIELD_REVOKED = "revoked"
        const val FIELD_GUARDIAN_UIDS = "guardianUids"
        const val FIELD_LAST_LINK_CODE = "lastLinkCode"
        const val FIELD_UPDATED_AT_MS = "updatedAtMs"

        fun buildRedeemBatchSpec(
            orgId: String,
            code: String,
            childKey: String,
            uid: String,
            existingUsesLeft: Int,
            updatedAtMs: Long,
        ): RedeemBatchSpec {
            val nextUsesLeft = (existingUsesLeft - 1).coerceAtLeast(0)
            return RedeemBatchSpec(
                codeDocPath = "$COLLECTION_ORGANISATIONS/$orgId/$COLLECTION_PARENT_LINK_CODES/$code",
                codeUpdates = mapOf(FIELD_USES_LEFT to nextUsesLeft),
                summaryDocPath = "$COLLECTION_ORGANISATIONS/$orgId/$COLLECTION_CHILD_SUMMARIES/$childKey",
                summaryUpdates = mapOf(
                    FIELD_GUARDIAN_UIDS to FieldValue.arrayUnion(uid),
                    FIELD_LAST_LINK_CODE to code,
                    FIELD_UPDATED_AT_MS to updatedAtMs,
                ),
            )
        }
    }
}

sealed interface PrepareLinkOutcome {
    data class ReadyToConfirm(val prepared: PreparedLinkConfirmation) : PrepareLinkOutcome
    data object BareLegacyCode : PrepareLinkOutcome
    data object InvalidFormat : PrepareLinkOutcome
    data object AmbiguousCharacters : PrepareLinkOutcome
    data class RateLimited(
        val remainingMinutes: Int,
        val remainingSeconds: Int = remainingMinutes * 60,
    ) : PrepareLinkOutcome
    data object NotFound : PrepareLinkOutcome
    data object CodePermissionDenied : PrepareLinkOutcome
    data object NotConfigured : PrepareLinkOutcome
    data object Expired : PrepareLinkOutcome
    data object Revoked : PrepareLinkOutcome
    data object AlreadyUsed : PrepareLinkOutcome
    data object AlreadyLinked : PrepareLinkOutcome
    data object TooManyGuardians : PrepareLinkOutcome
    data object ChildLeftOrInactive : PrepareLinkOutcome
    data object Offline : PrepareLinkOutcome
    data object PermissionDenied : PrepareLinkOutcome
    data object GenericError : PrepareLinkOutcome
}

sealed interface LinkChildOutcome {
    data class Success(val linkedSummary: ChildSummary?) : LinkChildOutcome
    data object TooManyGuardians : LinkChildOutcome
    data object BatchPermissionDenied : LinkChildOutcome
    data object Offline : LinkChildOutcome
    data object PermissionDenied : LinkChildOutcome
    data object GenericError : LinkChildOutcome
}

class ParentLinkCoordinator(
    private val client: ParentLinkCodeClient,
    private val readMeter: ParentReadMeter? = null,
    private val crashReporter: CrashReporter? = null,
    private val nowProvider: () -> Long = System::currentTimeMillis,
) {
    suspend fun prepareLinkConfirmation(
        rawToken: String,
        guardianUid: String,
        isOnline: Boolean,
        alreadyLinkedChildKeys: Set<String>,
        currentAttempts: Int,
        cooldownUntilMs: Long,
        onRateLimitStateChanged: suspend (wrongAttempts: Int, cooldownUntilMs: Long) -> Unit,
    ): PrepareLinkOutcome {
        val nowMs = nowProvider()
        if (LinkCodeRateLimiter.isLockedOut(nowMs, cooldownUntilMs)) {
            return PrepareLinkOutcome.RateLimited(
                LinkCodeRateLimiter.remainingMinutesCeil(nowMs, cooldownUntilMs),
            )
        }

        val validation = LinkCodeValidator.validate(rawToken)
        when (validation) {
            LinkCodeValidator.ValidationResult.BareLegacyCode ->
                return PrepareLinkOutcome.BareLegacyCode
            LinkCodeValidator.ValidationResult.AmbiguousCharacters ->
                return PrepareLinkOutcome.AmbiguousCharacters
            LinkCodeValidator.ValidationResult.InvalidLength,
            LinkCodeValidator.ValidationResult.InvalidCharacters,
            -> return PrepareLinkOutcome.InvalidFormat
            is LinkCodeValidator.ValidationResult.Valid -> Unit
        }

        if (!isOnline) {
            return PrepareLinkOutcome.Offline
        }

        val uid = guardianUid.trim()
        if (uid.isBlank()) {
            return PrepareLinkOutcome.PermissionDenied
        }

        readMeter?.onServerFetch(1)
        return when (val lookup = client.lookupLinkCode(validation.orgId, validation.code)) {
            LinkCodeLookupResult.Offline -> PrepareLinkOutcome.Offline
            LinkCodeLookupResult.NotConfigured -> PrepareLinkOutcome.NotConfigured
            LinkCodeLookupResult.Error -> {
                crashReporter?.recordNonFatal(IllegalStateException("Link token lookup failed"), "link_code_lookup")
                PrepareLinkOutcome.GenericError
            }
            LinkCodeLookupResult.NotFound -> {
                recordFailureAndCheckCooldown(currentAttempts, nowMs, onRateLimitStateChanged)
                    ?: PrepareLinkOutcome.NotFound
            }
            LinkCodeLookupResult.PermissionDenied -> {
                crashReporter?.recordNonFatal(
                    IllegalStateException("Link token lookup permission denied"),
                    "link_code_lookup",
                )
                PrepareLinkOutcome.CodePermissionDenied
            }
            is LinkCodeLookupResult.Found -> {
                val record = lookup.record
                if (record.revoked) {
                    return recordFailureAndCheckCooldown(currentAttempts, nowMs, onRateLimitStateChanged)
                        ?: PrepareLinkOutcome.Revoked
                }
                if (record.usesLeft <= 0) {
                    return recordFailureAndCheckCooldown(currentAttempts, nowMs, onRateLimitStateChanged)
                        ?: PrepareLinkOutcome.AlreadyUsed
                }
                if (record.expiresAtMs != null && record.expiresAtMs > 0L && nowMs > record.expiresAtMs) {
                    return recordFailureAndCheckCooldown(currentAttempts, nowMs, onRateLimitStateChanged)
                        ?: PrepareLinkOutcome.Expired
                }
                if (record.childKey in alreadyLinkedChildKeys) {
                    return PrepareLinkOutcome.AlreadyLinked
                }

                // Optional 1 summary read (total lookup reads <= 2) for confirmation details & guardrails
                readMeter?.onServerFetch(1)
                var resolvedChildName = record.childName
                var resolvedSchoolName = record.schoolDisplayName
                var previewSummary: ChildSummary? = null

                when (val preview = client.fetchSummaryForPreview(record.orgId, record.childKey, nowMs)) {
                    is LinkSummaryPreview.Available -> {
                        if (uid in preview.guardianUids) {
                            return PrepareLinkOutcome.AlreadyLinked
                        }
                        if (preview.guardianUids.size >= FirebaseParentLinkCodeClient.MAX_GUARDIANS) {
                            return PrepareLinkOutcome.TooManyGuardians
                        }
                        if (preview.status == ChildEnrollmentStatus.LEFT) {
                            return PrepareLinkOutcome.ChildLeftOrInactive
                        }
                        resolvedChildName = preview.childName.ifBlank { resolvedChildName }
                        resolvedSchoolName = preview.schoolDisplayName.ifBlank { resolvedSchoolName }
                        previewSummary = preview.summary
                    }
                    LinkSummaryPreview.NotFound -> {
                        return recordFailureAndCheckCooldown(currentAttempts, nowMs, onRateLimitStateChanged)
                            ?: PrepareLinkOutcome.NotFound
                    }
                    LinkSummaryPreview.Offline -> return PrepareLinkOutcome.Offline
                    LinkSummaryPreview.AccessGatedByRules,
                    LinkSummaryPreview.Error,
                    -> {
                        // Rules may restrict reading childSummaries until uid is in guardianUids;
                        // proceed with child/school fields from the validated link code doc.
                    }
                }

                PrepareLinkOutcome.ReadyToConfirm(
                    PreparedLinkConfirmation(
                        orgId = record.orgId,
                        code = validation.code,
                        childKey = record.childKey,
                        childName = resolvedChildName,
                        schoolDisplayName = resolvedSchoolName,
                        existingUsesLeft = record.usesLeft,
                        previewSummary = previewSummary,
                    ),
                )
            }
        }
    }

    suspend fun confirmAndRedeemLink(
        prepared: PreparedLinkConfirmation,
        guardianUid: String,
        isOnline: Boolean,
        onResetRateLimit: suspend () -> Unit,
    ): LinkChildOutcome {
        if (!isOnline) return LinkChildOutcome.Offline
        val uid = guardianUid.trim()
        if (uid.isBlank()) return LinkChildOutcome.PermissionDenied

        val nowMs = nowProvider()
        readMeter?.onWriteOp()
        return when (
            client.redeemLinkBatch(
                orgId = prepared.orgId,
                code = prepared.code,
                childKey = prepared.childKey,
                uid = uid,
                existingUsesLeft = prepared.existingUsesLeft,
                updatedAtMs = nowMs,
            )
        ) {
            SelfLinkWriteResult.Success -> {
                onResetRateLimit()
                val summary = prepared.previewSummary ?: run {
                    readMeter?.onServerFetch(1)
                    when (val mapped = client.fetchLinkedChildSummary(prepared.orgId, prepared.childKey, nowMs)) {
                        is ChildSummaryMapper.MapResult.Success -> mapped.summary
                        else -> null
                    }
                }
                LinkChildOutcome.Success(summary)
            }
            SelfLinkWriteResult.TooManyGuardians -> {
                crashReporter?.recordNonFatal(IllegalStateException("Too many guardians"), "link_self_write")
                LinkChildOutcome.TooManyGuardians
            }
            SelfLinkWriteResult.PermissionDenied -> {
                crashReporter?.recordNonFatal(IllegalStateException("Self-link denied by rule"), "link_self_write")
                LinkChildOutcome.BatchPermissionDenied
            }
            SelfLinkWriteResult.Offline -> LinkChildOutcome.Offline
            SelfLinkWriteResult.Error -> {
                crashReporter?.recordNonFatal(IllegalStateException("Self-link batch write failed"), "link_self_write")
                LinkChildOutcome.GenericError
            }
        }
    }

    suspend fun removeMyAccess(
        documentPath: String,
        guardianUid: String,
        isOnline: Boolean,
    ): UnlinkWriteResult {
        if (!isOnline) return UnlinkWriteResult.Offline
        val uid = guardianUid.trim()
        if (uid.isBlank() || documentPath.isBlank()) return UnlinkWriteResult.Error
        readMeter?.onWriteOp()
        val result = client.unlinkSelfFromChildSummary(
            documentPath = documentPath,
            uid = uid,
            updatedAtMs = nowProvider(),
        )
        if (result == UnlinkWriteResult.Error || result == UnlinkWriteResult.PermissionDenied) {
            crashReporter?.recordNonFatal(IllegalStateException("Self-unlink result=$result"), "self_unlink")
        }
        return result
    }

    private suspend fun recordFailureAndCheckCooldown(
        currentAttempts: Int,
        nowMs: Long,
        onRateLimitStateChanged: suspend (wrongAttempts: Int, cooldownUntilMs: Long) -> Unit,
    ): PrepareLinkOutcome.RateLimited? {
        val (nextAttempts, nextCooldown) = LinkCodeRateLimiter.recordFailure(currentAttempts, nowMs)
        onRateLimitStateChanged(nextAttempts, nextCooldown)
        return if (nextCooldown > nowMs) {
            PrepareLinkOutcome.RateLimited(
                LinkCodeRateLimiter.remainingMinutesCeil(nowMs, nextCooldown),
            )
        } else {
            null
        }
    }
}
