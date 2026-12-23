package com.example.parent.diagnostics

import android.content.Context
import com.example.parent.BuildConfig
import com.example.parent.data.AppCheckRuntimeStatus
import com.example.parent.data.AppCheckStatusSnapshot
import com.example.parent.data.FeatureFlagsGateway
import com.example.parent.data.LinkCodeValidator
import com.example.parent.data.ParentAppCheckManager
import com.example.parent.data.ParentFirestoreProvider
import com.example.parent.data.ParentReadMeter
import com.example.parent.model.RichFieldsPresence
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

enum class LinkCheckStepId {
    AUTH_UID,
    REMOTE_CONFIG,
    CHILD_SUMMARIES_QUERY,
    SELECTED_CHILD_DOC,
    LINK_CODE_LOOKUP,
    APP_CHECK,
}

enum class LinkCheckStepStatus {
    PASS,
    WARN,
    FAIL,
    SKIPPED,
}

data class LinkCheckFailureDetail(
    val stepName: String,
    val operation: String,
    val maskedPath: String,
    val exceptionCode: String,
    val fixHint: String,
)

data class LinkCheckStepResult(
    val id: LinkCheckStepId,
    val status: LinkCheckStepStatus,
    val summary: String,
    val failure: LinkCheckFailureDetail? = null,
)

data class LinkCheckReport(
    val executedAtMs: Long,
    val appVersion: String,
    val databaseId: String,
    val readsUsed: Int,
    val maxReads: Int,
    val steps: List<LinkCheckStepResult>,
    val richFields: RichFieldsPresence? = null,
    val appCheckStatus: AppCheckStatusSnapshot = AppCheckStatusSnapshot(),
) {
    val firstFailure: LinkCheckFailureDetail?
        get() = steps.firstOrNull { it.status == LinkCheckStepStatus.FAIL }?.failure

    val passedCount: Int
        get() = steps.count { it.status == LinkCheckStepStatus.PASS }

    val failedCount: Int
        get() = steps.count { it.status == LinkCheckStepStatus.FAIL }

    /**
     * Generates a strictly PII-free diagnostic summary safe for support sharing
     * (no emails, no child/parent names, no full UIDs, no raw link codes).
     */
    fun toShareableReport(): String = buildString {
        appendLine("School Parent — Link Diagnostics")
        appendLine("Version: ${CrashLogScrubber.scrub(appVersion)}")
        appendLine("FirestoreDB: ${LinkCheckMasking.maskToken(databaseId)}")
        appendLine("ServerReads: $readsUsed/$maxReads")
        appendLine("AppCheck: ${appCheckStatus.status.name} (${appCheckStatus.providerLabel})")
        appendLine("SchoolLookup: ${CrashLogScrubber.scrub(com.example.parent.data.SchoolLookupDiagnosticsStore.current().toShareableSummary())}")
        appendLine("Ads: ${CrashLogScrubber.scrub(com.example.parent.ads.AdDiagnosticsRegistry.snapshot.value.toShareableSummaryLine())}")
        appendLine("Bus: ${CrashLogScrubber.scrub(com.example.parent.bus.BusDiagnosticsStore.snapshot.value.toShareableSummaryLine())}")
        richFields?.let {
            appendLine("RichFields: ${it.toSummaryLine()}")
        }
        appendLine("TimestampMs: $executedAtMs")
        appendLine("---")
        for (step in steps) {
            appendLine("[${step.status.name}] ${step.id.name}: ${CrashLogScrubber.scrub(step.summary)}")
            step.failure?.let { fail ->
                appendLine("  Op: ${CrashLogScrubber.scrub(fail.operation)}")
                appendLine("  Path: ${CrashLogScrubber.scrub(fail.maskedPath)}")
                appendLine("  Code: ${CrashLogScrubber.scrub(fail.exceptionCode)}")
                appendLine("  Hint: ${CrashLogScrubber.scrub(fail.fixHint)}")
            }
        }
    }.trim()
}

data class LinkCheckChildQueryOutcome(
    val count: Int,
    val errorCode: String? = null,
    val errorMessage: String? = null,
)

data class LinkCheckDocGetOutcome(
    val exists: Boolean,
    val statusField: String? = null,
    val schemaVersion: Int? = null,
    val updatedAtMs: Long? = null,
    val richFields: RichFieldsPresence? = null,
    val errorCode: String? = null,
    val errorMessage: String? = null,
)

data class LinkCheckCodeGetOutcome(
    val exists: Boolean,
    val usesLeft: Int? = null,
    val revoked: Boolean = false,
    val expiresAtMs: Long? = null,
    val errorCode: String? = null,
    val errorMessage: String? = null,
)

/**
 * Strictly read-only gateway used by [LinkCheckRunner] to inspect link & Firestore health
 * without ever mutating any document.
 */
interface LinkCheckGateway {
    fun resolveDatabaseId(): String
    suspend fun fetchRemoteUseFirestoreFlag(): Boolean?
    suspend fun queryChildSummariesCount(uid: String, limit: Int): LinkCheckChildQueryOutcome
    suspend fun getSelectedChildDoc(documentPath: String): LinkCheckDocGetOutcome
    suspend fun getLinkCodeDocNonRedeeming(orgId: String, code: String): LinkCheckCodeGetOutcome
    fun getAppCheckStatus(): AppCheckStatusSnapshot = ParentAppCheckManager.currentStatus()
}

class FirebaseLinkCheckGateway(
    private val context: Context,
    private val featureFlagsGateway: FeatureFlagsGateway? = null,
    private val operationTimeoutMs: Long = DEFAULT_DIAGNOSTIC_TIMEOUT_MS,
    private val firestoreProvider: () -> FirebaseFirestore = {
        ParentFirestoreProvider.getFirestore(context)
    },
    private val readMeter: ParentReadMeter = ParentReadMeter.shared,
) : LinkCheckGateway {

    override fun resolveDatabaseId(): String {
        return ParentFirestoreProvider.resolveDatabaseId(context)
    }

    override suspend fun fetchRemoteUseFirestoreFlag(): Boolean? {
        val hasFirebase = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
        if (!hasFirebase) return null
        return runCatching {
            featureFlagsGateway?.fetchUseFirestoreDataSource()
        }.getOrNull()
    }

    override suspend fun queryChildSummariesCount(
        uid: String,
        limit: Int,
    ): LinkCheckChildQueryOutcome {
        return runCatching {
            val db = firestoreProvider()
            db.collectionGroup("childSummaries")
                .whereArrayContains("guardianUids", uid)
                .limit(limit.toLong())
                .get(Source.SERVER)
                .awaitTaskResult()
        }.fold(
            onSuccess = { snapshot ->
                readMeter.onAuxiliaryServerRead(ParentReadMeter.ReadSourceArea.LINK_CHECK, docCount = snapshot.size())
                LinkCheckChildQueryOutcome(count = snapshot.size())
            },
            onFailure = { err ->
                readMeter.onAuxiliaryServerRead(ParentReadMeter.ReadSourceArea.LINK_CHECK, docCount = 0)
                val ffe = err as? FirebaseFirestoreException
                LinkCheckChildQueryOutcome(
                    count = 0,
                    errorCode = ffe?.code?.name ?: err::class.java.simpleName,
                    errorMessage = err.message,
                )
            },
        )
    }

    override suspend fun getSelectedChildDoc(documentPath: String): LinkCheckDocGetOutcome {
        return runCatching {
            val db = firestoreProvider()
            db.document(documentPath).get(Source.SERVER).awaitTaskResult()
        }.fold(
            onSuccess = { doc ->
                readMeter.onAuxiliaryServerRead(ParentReadMeter.ReadSourceArea.LINK_CHECK, docCount = if (doc.exists()) 1 else 0)
                val rawStatus = doc.getString("status")?.trim().orEmpty()
                val schema = (doc.get("schemaVersion") as? Number)?.toInt()
                val updatedAtMs = (doc.get("updatedAtMs") as? Number)?.toLong()
                LinkCheckDocGetOutcome(
                    exists = doc.exists(),
                    statusField = rawStatus,
                    schemaVersion = schema,
                    updatedAtMs = updatedAtMs,
                    richFields = if (doc.exists()) RichFieldsInspector.fromRawDocument(doc.data) else null,
                )
            },
            onFailure = { err ->
                readMeter.onAuxiliaryServerRead(ParentReadMeter.ReadSourceArea.LINK_CHECK, docCount = 0)
                val ffe = err as? FirebaseFirestoreException
                LinkCheckDocGetOutcome(
                    exists = false,
                    errorCode = ffe?.code?.name ?: err::class.java.simpleName,
                    errorMessage = err.message,
                )
            },
        )
    }

    override suspend fun getLinkCodeDocNonRedeeming(
        orgId: String,
        code: String,
    ): LinkCheckCodeGetOutcome {
        return runCatching {
            val db = firestoreProvider()
            db.collection("organisations")
                .document(orgId)
                .collection("parentLinkCodes")
                .document(code)
                .get(Source.SERVER)
                .awaitTaskResult()
        }.fold(
            onSuccess = { doc ->
                readMeter.onAuxiliaryServerRead(ParentReadMeter.ReadSourceArea.LINK_CHECK, docCount = if (doc.exists()) 1 else 0)
                LinkCheckCodeGetOutcome(
                    exists = doc.exists(),
                    usesLeft = (doc.get("usesLeft") as? Number)?.toInt(),
                    revoked = doc.getBoolean("revoked") ?: false,
                    expiresAtMs = (doc.get("expiresAtMs") as? Number)?.toLong(),
                )
            },
            onFailure = { err ->
                readMeter.onAuxiliaryServerRead(ParentReadMeter.ReadSourceArea.LINK_CHECK, docCount = 0)
                val ffe = err as? FirebaseFirestoreException
                LinkCheckCodeGetOutcome(
                    exists = false,
                    errorCode = ffe?.code?.name ?: err::class.java.simpleName,
                    errorMessage = err.message,
                )
            },
        )
    }

    private class DiagnosticTimeoutException : RuntimeException("DEADLINE_EXCEEDED")

    private suspend fun <T> Task<T>.awaitTaskResult(): T {
        return withTimeoutOrNull(operationTimeoutMs) {
            suspendCancellableCoroutine { cont ->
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
        } ?: throw DiagnosticTimeoutException()
    }

    companion object {
        const val DEFAULT_DIAGNOSTIC_TIMEOUT_MS = 12_000L
    }
}

object LinkCheckMasking {
    fun maskToken(raw: String): String {
        val clean = raw.trim()
        if (clean.isEmpty()) return "none"
        if (clean.length <= 6) return "***"
        return "${clean.take(3)}***${clean.takeLast(3)}"
    }

    fun maskDocumentPath(path: String): String {
        val clean = path.trim()
        if (clean.isEmpty()) return "none"
        return clean.split("/").mapIndexed { index, seg ->
            if (index % 2 == 0) seg else maskToken(seg)
        }.joinToString("/")
    }
}

/**
 * Runs 5 lightweight, strictly read-only diagnostics covering auth, remote flags,
 * childSummaries query, selected child doc, and optional non-redeeming link code lookup.
 * Enforces a hard cap of [MAX_READS] (6) Firestore reads per diagnostic run.
 */
class LinkCheckRunner(
    private val gateway: LinkCheckGateway,
    private val buildConfigUseFirestore: Boolean = BuildConfig.USE_FIRESTORE_DATA_SOURCE,
    private val appVersion: String = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
    private val crashReporter: CrashReporter? = null,
    private val nowProvider: () -> Long = System::currentTimeMillis,
) {
    suspend fun runDiagnostics(
        uid: String?,
        isDemoUser: Boolean,
        isOnline: Boolean,
        effectiveUsingFirestore: Boolean,
        selectedChildDocumentPath: String?,
        optionalRawLinkCode: String?,
    ): LinkCheckReport {
        val nowMs = nowProvider()
        val steps = ArrayList<LinkCheckStepResult>(5)
        var readsUsed = 0

        fun remainingBudget(): Int = (MAX_READS - readsUsed).coerceAtLeast(0)

        // Step 1: Auth UID (0 reads)
        val cleanUid = uid?.trim().orEmpty()
        val authStep = when {
            isDemoUser || cleanUid.isBlank() -> LinkCheckStepResult(
                id = LinkCheckStepId.AUTH_UID,
                status = LinkCheckStepStatus.FAIL,
                summary = "Not signed in with Google (maskedUid=${if (isDemoUser) "demo" else "none"})",
                failure = LinkCheckFailureDetail(
                    stepName = "AUTH_UID",
                    operation = "auth.currentUser",
                    maskedPath = "auth/session",
                    exceptionCode = if (isDemoUser) "DEMO_SESSION" else "UNAUTHENTICATED",
                    fixHint = "Sign in with Google to access live school records.",
                ),
            )
            else -> LinkCheckStepResult(
                id = LinkCheckStepId.AUTH_UID,
                status = LinkCheckStepStatus.PASS,
                summary = "Signed in (${LinkCheckMasking.maskToken(cleanUid)})",
            )
        }
        steps += authStep

        // Step 2: Remote Config + BuildConfig flags (0 Firestore reads)
        val remoteFlag = if (isOnline) gateway.fetchRemoteUseFirestoreFlag() else null
        val remoteLabel = when (remoteFlag) {
            true -> "true"
            false -> "false"
            null -> "unavailable"
        }
        val flagStatus = if (effectiveUsingFirestore || remoteFlag == true) {
            LinkCheckStepStatus.PASS
        } else {
            LinkCheckStepStatus.WARN
        }
        steps += LinkCheckStepResult(
            id = LinkCheckStepId.REMOTE_CONFIG,
            status = flagStatus,
            summary = "BuildConfig=$buildConfigUseFirestore, RC=$remoteLabel, Effective=$effectiveUsingFirestore",
            failure = if (flagStatus == LinkCheckStepStatus.WARN) {
                LinkCheckFailureDetail(
                    stepName = "REMOTE_CONFIG",
                    operation = "remoteConfig.getBoolean(use_firestore_data_source)",
                    maskedPath = "remoteConfig/use_firestore_data_source",
                    exceptionCode = "FLAG_DISABLED",
                    fixHint = "Remote Config flag use_firestore_data_source is false; enable it or use Debug source override to read live Firestore.",
                )
            } else {
                null
            },
        )

        // Step 3: collectionGroup("childSummaries") count (budget-capped <= 4 docs if present)
        val queryLimit = minOf(MAX_QUERY_LIMIT, remainingBudget())
        val queryStep = when {
            !isOnline -> LinkCheckStepResult(
                id = LinkCheckStepId.CHILD_SUMMARIES_QUERY,
                status = LinkCheckStepStatus.FAIL,
                summary = "Offline — cannot query server",
                failure = LinkCheckFailureDetail(
                    stepName = "CHILD_SUMMARIES_QUERY",
                    operation = "collectionGroup(childSummaries).whereArrayContains(guardianUids, uid)",
                    maskedPath = "collectionGroup/childSummaries",
                    exceptionCode = "OFFLINE",
                    fixHint = "Connect to the internet and re-run diagnostics.",
                ),
            )
            cleanUid.isBlank() || isDemoUser || queryLimit <= 0 -> LinkCheckStepResult(
                id = LinkCheckStepId.CHILD_SUMMARIES_QUERY,
                status = LinkCheckStepStatus.SKIPPED,
                summary = "Skipped without live signed-in UID",
            )
            else -> {
                val queryOutcome = gateway.queryChildSummariesCount(cleanUid, limit = queryLimit)
                readsUsed = (readsUsed + queryOutcome.count.coerceAtLeast(1)).coerceAtMost(MAX_READS)
                if (queryOutcome.errorCode == null) {
                    LinkCheckStepResult(
                        id = LinkCheckStepId.CHILD_SUMMARIES_QUERY,
                        status = LinkCheckStepStatus.PASS,
                        summary = "Found ${queryOutcome.count} child summary document(s)",
                    )
                } else {
                    val code = queryOutcome.errorCode
                    val msg = queryOutcome.errorMessage.orEmpty()
                    crashReporter?.recordNonFatal(
                        IllegalStateException("diag_query:$code"),
                        "link_check_query",
                    )
                    LinkCheckStepResult(
                        id = LinkCheckStepId.CHILD_SUMMARIES_QUERY,
                        status = LinkCheckStepStatus.FAIL,
                        summary = "Query failed ($code)",
                        failure = LinkCheckFailureDetail(
                            stepName = "CHILD_SUMMARIES_QUERY",
                            operation = "collectionGroup(childSummaries).whereArrayContains(guardianUids, uid)",
                            maskedPath = "collectionGroup/childSummaries",
                            exceptionCode = code,
                            fixHint = buildFailureHint(
                                operation = "CHILD_SUMMARIES_QUERY",
                                errorCode = code,
                                message = msg,
                            ),
                        ),
                    )
                }
            }
        }
        steps += queryStep

        // Step 4: Selected child doc single get (1 read max)
        val cleanDocPath = selectedChildDocumentPath?.trim().orEmpty()
        var inspectedRichFields: RichFieldsPresence? = null
        val docStep = when {
            cleanDocPath.isBlank() -> LinkCheckStepResult(
                id = LinkCheckStepId.SELECTED_CHILD_DOC,
                status = LinkCheckStepStatus.SKIPPED,
                summary = "No selected child document",
            )
            !isOnline || cleanUid.isBlank() || isDemoUser -> LinkCheckStepResult(
                id = LinkCheckStepId.SELECTED_CHILD_DOC,
                status = LinkCheckStepStatus.SKIPPED,
                summary = "Requires online signed-in session",
            )
            remainingBudget() < 1 -> LinkCheckStepResult(
                id = LinkCheckStepId.SELECTED_CHILD_DOC,
                status = LinkCheckStepStatus.SKIPPED,
                summary = "Skipped to preserve 6-read limit",
            )
            else -> {
                readsUsed += 1
                val docOutcome = gateway.getSelectedChildDoc(cleanDocPath)
                inspectedRichFields = docOutcome.richFields
                when {
                    docOutcome.errorCode != null -> {
                        val code = docOutcome.errorCode
                        LinkCheckStepResult(
                            id = LinkCheckStepId.SELECTED_CHILD_DOC,
                            status = LinkCheckStepStatus.FAIL,
                            summary = "Child document read failed ($code)",
                            failure = LinkCheckFailureDetail(
                                stepName = "SELECTED_CHILD_DOC",
                                operation = "document.get(SERVER)",
                                maskedPath = LinkCheckMasking.maskDocumentPath(cleanDocPath),
                                exceptionCode = code,
                                fixHint = buildFailureHint(
                                    operation = "SELECTED_CHILD_DOC",
                                    errorCode = code,
                                    message = docOutcome.errorMessage.orEmpty(),
                                ),
                            ),
                        )
                    }
                    !docOutcome.exists -> LinkCheckStepResult(
                        id = LinkCheckStepId.SELECTED_CHILD_DOC,
                        status = LinkCheckStepStatus.FAIL,
                        summary = "Child document does not exist",
                        failure = LinkCheckFailureDetail(
                            stepName = "SELECTED_CHILD_DOC",
                            operation = "document.get(SERVER)",
                            maskedPath = LinkCheckMasking.maskDocumentPath(cleanDocPath),
                            exceptionCode = "NOT_FOUND",
                            fixHint = "Document was removed or school changed childKey. Refresh children list or ask school to re-publish.",
                        ),
                    )
                    else -> {
                        val richSuffix = docOutcome.richFields?.let {
                            "; rich=[${it.toSummaryLine()}]"
                        }.orEmpty()
                        LinkCheckStepResult(
                            id = LinkCheckStepId.SELECTED_CHILD_DOC,
                            status = LinkCheckStepStatus.PASS,
                            summary = "Readable (status=${docOutcome.statusField.orEmpty().ifBlank { "UNKNOWN" }}, schema=${docOutcome.schemaVersion ?: 0}$richSuffix)",
                        )
                    }
                }
            }
        }
        steps += docStep

        // Step 5: Optional non-redeeming link-code get (1 read max)
        val rawCode = optionalRawLinkCode?.trim().orEmpty()
        val codeStep = when {
            rawCode.isBlank() -> LinkCheckStepResult(
                id = LinkCheckStepId.LINK_CODE_LOOKUP,
                status = LinkCheckStepStatus.SKIPPED,
                summary = "No test link code entered",
            )
            else -> when (val validation = LinkCodeValidator.validate(rawCode)) {
                LinkCodeValidator.ValidationResult.BareLegacyCode -> LinkCheckStepResult(
                    id = LinkCheckStepId.LINK_CODE_LOOKUP,
                    status = LinkCheckStepStatus.FAIL,
                    summary = "Bare code missing orgId~ prefix",
                    failure = LinkCheckFailureDetail(
                        stepName = "LINK_CODE_LOOKUP",
                        operation = "validate(code)",
                        maskedPath = "organisations/missing/parentLinkCodes/***",
                        exceptionCode = "BARE_LEGACY_CODE",
                        fixHint = "Use full token formatted as orgId~CODE.",
                    ),
                )
                LinkCodeValidator.ValidationResult.AmbiguousCharacters -> LinkCheckStepResult(
                    id = LinkCheckStepId.LINK_CODE_LOOKUP,
                    status = LinkCheckStepStatus.FAIL,
                    summary = "Contains disallowed slip character (0/1/I/O)",
                    failure = LinkCheckFailureDetail(
                        stepName = "LINK_CODE_LOOKUP",
                        operation = "validate(code)",
                        maskedPath = "organisations/*/parentLinkCodes/***",
                        exceptionCode = "AMBIGUOUS_CHARS",
                        fixHint = "Link codes never contain 0, 1, I, or O. Check the printed slip again.",
                    ),
                )
                LinkCodeValidator.ValidationResult.InvalidLength,
                LinkCodeValidator.ValidationResult.InvalidCharacters,
                -> LinkCheckStepResult(
                    id = LinkCheckStepId.LINK_CODE_LOOKUP,
                    status = LinkCheckStepStatus.FAIL,
                    summary = "Invalid link code format",
                    failure = LinkCheckFailureDetail(
                        stepName = "LINK_CODE_LOOKUP",
                        operation = "validate(code)",
                        maskedPath = "organisations/*/parentLinkCodes/***",
                        exceptionCode = "INVALID_FORMAT",
                        fixHint = "Use exact orgId~6-to-8 character code issued by school.",
                    ),
                )
                is LinkCodeValidator.ValidationResult.Valid -> {
                    val maskedCodePath = "organisations/${LinkCheckMasking.maskToken(validation.orgId)}/parentLinkCodes/***"
                    when {
                        !isOnline -> LinkCheckStepResult(
                            id = LinkCheckStepId.LINK_CODE_LOOKUP,
                            status = LinkCheckStepStatus.FAIL,
                            summary = "Offline — cannot check code",
                            failure = LinkCheckFailureDetail(
                                stepName = "LINK_CODE_LOOKUP",
                                operation = "document.get(SERVER)",
                                maskedPath = maskedCodePath,
                                exceptionCode = "OFFLINE",
                                fixHint = "Connect to the internet and retry.",
                            ),
                        )
                        cleanUid.isBlank() || isDemoUser -> LinkCheckStepResult(
                            id = LinkCheckStepId.LINK_CODE_LOOKUP,
                            status = LinkCheckStepStatus.SKIPPED,
                            summary = "Requires Google sign-in to read parentLinkCodes",
                        )
                        remainingBudget() < 1 -> LinkCheckStepResult(
                            id = LinkCheckStepId.LINK_CODE_LOOKUP,
                            status = LinkCheckStepStatus.SKIPPED,
                            summary = "Skipped to stay within 6-read limit",
                        )
                        else -> {
                            readsUsed += 1
                            val codeOutcome = gateway.getLinkCodeDocNonRedeeming(
                                orgId = validation.orgId,
                                code = validation.code,
                            )
                            evaluateCodeLookupOutcome(
                                codeOutcome = codeOutcome,
                                maskedCodePath = maskedCodePath,
                                nowMs = nowMs,
                            )
                        }
                    }
                }
            }
        }
        steps += codeStep

        // Step 6: App Check readiness (0 Firestore reads)
        val appCheck = gateway.getAppCheckStatus()
        val appCheckStep = when (appCheck.status) {
            AppCheckRuntimeStatus.OFF -> LinkCheckStepResult(
                id = LinkCheckStepId.APP_CHECK,
                status = LinkCheckStepStatus.PASS,
                summary = "OFF (app_check_enabled=false; enforcement disabled)",
            )
            AppCheckRuntimeStatus.ON -> LinkCheckStepResult(
                id = LinkCheckStepId.APP_CHECK,
                status = LinkCheckStepStatus.PASS,
                summary = "ON (${appCheck.providerLabel})",
            )
            AppCheckRuntimeStatus.ERROR -> LinkCheckStepResult(
                id = LinkCheckStepId.APP_CHECK,
                status = LinkCheckStepStatus.WARN,
                summary = "ERROR (${appCheck.errorSummary ?: "initialization failed"})",
                failure = LinkCheckFailureDetail(
                    stepName = "APP_CHECK",
                    operation = "FirebaseAppCheck.installAppCheckProviderFactory",
                    maskedPath = "appCheck/${appCheck.providerLabel}",
                    exceptionCode = "APP_CHECK_INIT_ERROR",
                    fixHint = "Check SHA-256 Play Integrity registration in Firebase Console or keep app_check_enabled=false until Play Store rollout completes.",
                ),
            )
        }
        steps += appCheckStep

        return LinkCheckReport(
            executedAtMs = nowMs,
            appVersion = appVersion,
            databaseId = gateway.resolveDatabaseId(),
            readsUsed = readsUsed.coerceAtMost(MAX_READS),
            maxReads = MAX_READS,
            steps = steps,
            richFields = inspectedRichFields,
            appCheckStatus = appCheck,
        )
    }

    private fun evaluateCodeLookupOutcome(
        codeOutcome: LinkCheckCodeGetOutcome,
        maskedCodePath: String,
        nowMs: Long,
    ): LinkCheckStepResult {
        if (codeOutcome.errorCode != null) {
            return LinkCheckStepResult(
                id = LinkCheckStepId.LINK_CODE_LOOKUP,
                status = LinkCheckStepStatus.FAIL,
                summary = "Lookup failed (${codeOutcome.errorCode})",
                failure = LinkCheckFailureDetail(
                    stepName = "LINK_CODE_LOOKUP",
                    operation = "document.get(SERVER)",
                    maskedPath = maskedCodePath,
                    exceptionCode = codeOutcome.errorCode,
                    fixHint = buildFailureHint(
                        operation = "LINK_CODE_LOOKUP",
                        errorCode = codeOutcome.errorCode,
                        message = codeOutcome.errorMessage.orEmpty(),
                    ),
                ),
            )
        }
        if (!codeOutcome.exists) {
            return LinkCheckStepResult(
                id = LinkCheckStepId.LINK_CODE_LOOKUP,
                status = LinkCheckStepStatus.FAIL,
                summary = "Link code not found at orgId",
                failure = LinkCheckFailureDetail(
                    stepName = "LINK_CODE_LOOKUP",
                    operation = "document.get(SERVER)",
                    maskedPath = maskedCodePath,
                    exceptionCode = "NOT_FOUND",
                    fixHint = "No link code exists under this orgId (orgId is case-sensitive). Verify code with school.",
                ),
            )
        }
        val usesLeft = codeOutcome.usesLeft ?: 0
        val expired = codeOutcome.expiresAtMs?.let { it > 0L && nowMs > it } == true
        return when {
            codeOutcome.revoked -> LinkCheckStepResult(
                id = LinkCheckStepId.LINK_CODE_LOOKUP,
                status = LinkCheckStepStatus.WARN,
                summary = "Code exists but is revoked",
                failure = LinkCheckFailureDetail(
                    stepName = "LINK_CODE_LOOKUP",
                    operation = "document.get(SERVER)",
                    maskedPath = maskedCodePath,
                    exceptionCode = "REVOKED",
                    fixHint = "Ask the school office to generate a fresh link code.",
                ),
            )
            expired -> LinkCheckStepResult(
                id = LinkCheckStepId.LINK_CODE_LOOKUP,
                status = LinkCheckStepStatus.WARN,
                summary = "Code exists but is expired",
                failure = LinkCheckFailureDetail(
                    stepName = "LINK_CODE_LOOKUP",
                    operation = "document.get(SERVER)",
                    maskedPath = maskedCodePath,
                    exceptionCode = "EXPIRED",
                    fixHint = "Ask the school office for a new link code.",
                ),
            )
            usesLeft <= 0 -> LinkCheckStepResult(
                id = LinkCheckStepId.LINK_CODE_LOOKUP,
                status = LinkCheckStepStatus.WARN,
                summary = "Code exists with usesLeft=$usesLeft",
                failure = LinkCheckFailureDetail(
                    stepName = "LINK_CODE_LOOKUP",
                    operation = "document.get(SERVER)",
                    maskedPath = maskedCodePath,
                    exceptionCode = "NO_USES_LEFT",
                    fixHint = "Code uses exhausted. Request a new code from school.",
                ),
            )
            else -> LinkCheckStepResult(
                id = LinkCheckStepId.LINK_CODE_LOOKUP,
                status = LinkCheckStepStatus.PASS,
                summary = "Valid unused code (usesLeft=$usesLeft)",
            )
        }
    }

    private fun buildFailureHint(
        operation: String,
        errorCode: String,
        message: String,
    ): String {
        val lowerCode = errorCode.uppercase(Locale.US)
        val lowerMsg = message.lowercase(Locale.US)
        return when {
            lowerCode == "FAILED_PRECONDITION" || lowerMsg.contains("requires an index") ->
                "Missing Firestore collectionGroup index for childSummaries.guardianUids. Deploy firestore.indexes.json."
            lowerCode == "PERMISSION_DENIED" && operation == "LINK_CODE_LOOKUP" ->
                "Firestore rules blocked direct get on parentLinkCodes doc. Check parentLinkCodes read rule and exact orgId casing."
            lowerCode == "PERMISSION_DENIED" ->
                "Firestore rules blocked read. Confirm Google account UID is present in childSummary.guardianUids and rules are deployed."
            lowerCode == "UNAVAILABLE" || lowerCode == "DEADLINE_EXCEEDED" ->
                "Network error or timeout reaching Firestore. Retry on a stable connection."
            else ->
                "Check Firebase configuration and named database ID, then retry."
        }
    }

    companion object {
        const val MAX_READS = 6
        private const val MAX_QUERY_LIMIT = 4
    }
}
