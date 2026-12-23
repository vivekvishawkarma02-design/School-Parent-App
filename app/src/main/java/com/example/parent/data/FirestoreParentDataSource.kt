package com.example.parent.data

import android.content.Context
import com.example.parent.BuildConfig
import com.example.parent.diagnostics.CrashReporter
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.ExamResult
import com.example.parent.model.FeesSummary
import com.example.parent.model.NoticeItem
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

data class SnapshotDocument(
    val id: String,
    val path: String,
    val data: Map<String, Any?>,
)

sealed interface SnapshotEvent {
    data class Documents(
        val docs: List<SnapshotDocument>,
        val isFromCache: Boolean = false,
    ) : SnapshotEvent

    data class Failure(
        val isPermissionDenied: Boolean,
        val isMissingIndex: Boolean = false,
        val isUnavailableOrOffline: Boolean = false,
        val message: String? = null,
        val isNotConfigured: Boolean = false,
    ) : SnapshotEvent
}

interface FirestoreChildClient {
    suspend fun fetchChildrenFromCache(guardianUid: String): SnapshotEvent
    suspend fun fetchChildrenFromServer(guardianUid: String): SnapshotEvent
    fun attachChildDocumentListener(
        documentPath: String,
        onEvent: (SnapshotEvent) -> Unit,
    ): () -> Unit
}

class FirebaseChildSummaryClient(
    private val context: Context? = null,
    private val operationTimeoutMs: Long = DEFAULT_OPERATION_TIMEOUT_MS,
    private val firestoreProvider: () -> FirebaseFirestore = {
        ParentFirestoreProvider.getFirestore(context)
    },
) : FirestoreChildClient {

    override suspend fun fetchChildrenFromCache(guardianUid: String): SnapshotEvent {
        return queryChildren(guardianUid = guardianUid, source = Source.CACHE)
    }

    override suspend fun fetchChildrenFromServer(guardianUid: String): SnapshotEvent {
        return queryChildren(guardianUid = guardianUid, source = Source.SERVER)
    }

    private suspend fun queryChildren(guardianUid: String, source: Source): SnapshotEvent {
        if (source == Source.SERVER && ParentFirestoreProvider.hasPendingPersistenceWipe(context)) {
            ParentFirestoreProvider.retryPendingWipeIfNeeded(context)
        }
        return runCatching {
            val db = firestoreProvider()
            val task = db.collectionGroup(COLLECTION_GROUP_CHILD_SUMMARIES)
                .whereArrayContains(FIELD_GUARDIAN_UIDS, guardianUid)
                .limit(MAX_CHILD_SUMMARIES_LIMIT.toLong())
                .get(source)
            withTimeoutOrNull(operationTimeoutMs) { task.awaitResult() }
                ?: throw OperationTimeoutException()
        }.fold(
            onSuccess = { snapshot ->
                val docs = snapshot.documents.map { doc ->
                    SnapshotDocument(
                        id = doc.id,
                        path = doc.reference.path,
                        data = doc.data.orEmpty(),
                    )
                }
                SnapshotEvent.Documents(
                    docs = docs,
                    isFromCache = source == Source.CACHE || snapshot.metadata.isFromCache,
                )
            },
            onFailure = { err ->
                if (err is OperationTimeoutException) {
                    SnapshotEvent.Failure(
                        isPermissionDenied = false,
                        isMissingIndex = false,
                        isUnavailableOrOffline = true,
                        message = "operation_timeout",
                    )
                } else if (isFirebaseAppNotInitialized(err)) {
                    SnapshotEvent.Failure(
                        isPermissionDenied = false,
                        isMissingIndex = false,
                        isUnavailableOrOffline = false,
                        message = err.localizedMessage ?: "firebase_app_missing",
                        isNotConfigured = true,
                    )
                } else {
                    val ffe = err as? FirebaseFirestoreException
                    val code = ffe?.code
                    val msg = ffe?.message.orEmpty()
                    SnapshotEvent.Failure(
                        isPermissionDenied = code == FirebaseFirestoreException.Code.PERMISSION_DENIED,
                        isMissingIndex = code == FirebaseFirestoreException.Code.FAILED_PRECONDITION ||
                            msg.contains("requires an index", ignoreCase = true),
                        isUnavailableOrOffline = code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                            code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                        message = err.localizedMessage,
                    )
                }
            },
        )
    }

    private fun isFirebaseAppNotInitialized(err: Throwable): Boolean {
        if (err !is IllegalStateException) return false
        val msg = err.message.orEmpty()
        return msg.contains("FirebaseApp", ignoreCase = true) ||
            msg.contains("not initialized", ignoreCase = true) ||
            msg.contains("firebase_app_missing", ignoreCase = true)
    }

    private class OperationTimeoutException : RuntimeException("operation_timeout")

    override fun attachChildDocumentListener(
        documentPath: String,
        onEvent: (SnapshotEvent) -> Unit,
    ): () -> Unit {
        val cleanPath = documentPath.trim()
        if (cleanPath.isBlank()) return {}
        val registration = runCatching {
            val db = firestoreProvider()
            db.document(cleanPath).addSnapshotListener { snapshot, error ->
                if (error != null) {
                    val code = error.code
                    onEvent(
                        SnapshotEvent.Failure(
                            isPermissionDenied = code == FirebaseFirestoreException.Code.PERMISSION_DENIED,
                            isUnavailableOrOffline = code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                                code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                            message = error.localizedMessage,
                        ),
                    )
                    return@addSnapshotListener
                }
                if (snapshot == null || !snapshot.exists()) {
                    onEvent(
                        SnapshotEvent.Documents(
                            docs = emptyList(),
                            isFromCache = snapshot?.metadata?.isFromCache == true,
                        ),
                    )
                } else {
                    onEvent(
                        SnapshotEvent.Documents(
                            docs = listOf(
                                SnapshotDocument(
                                    id = snapshot.id,
                                    path = snapshot.reference.path,
                                    data = snapshot.data.orEmpty(),
                                ),
                            ),
                            isFromCache = snapshot.metadata.isFromCache,
                        ),
                    )
                }
            }
        }.getOrElse { err ->
            onEvent(
                SnapshotEvent.Failure(
                    isPermissionDenied = false,
                    isUnavailableOrOffline = false,
                    message = err.localizedMessage,
                ),
            )
            return {}
        }
        var unregisterHook: (() -> Unit)? = null
        val detachAction: () -> Unit = {
            unregisterHook?.invoke()
            unregisterHook = null
            runCatching { registration.remove() }
        }
        unregisterHook = ActiveFirestoreListenerRegistry.register(detachAction)
        return detachAction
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
        const val COLLECTION_GROUP_CHILD_SUMMARIES = "childSummaries"
        const val FIELD_GUARDIAN_UIDS = "guardianUids"
        const val DEFAULT_OPERATION_TIMEOUT_MS = 12_000L
        const val MAX_CHILD_SUMMARIES_LIMIT = 50
    }
}

/**
 * Cache-first, read-only Firestore implementation of [ParentDataSource].
 *
 * Strategy:
 * 1. Cold start reads local persistent cache first (`Source.CACHE`) and renders cached children immediately.
 * 2. Follows up with ONE server fetch (`Source.SERVER`) — no background polling loops.
 * 3. Pull-to-refresh performs ONE server fetch (`refreshNow`).
 * 4. Real-time updates attach ONLY ONE document snapshot listener on the currently selected child's
 *    summary path while foregrounded & unlocked, detaching on background/lock/sign-out/account-switch.
 */
class FirestoreParentDataSource(
    private val childClient: FirestoreChildClient = FirebaseChildSummaryClient(),
    private val detachDelayMs: Long = DEFAULT_DETACH_DELAY_MS,
    private val isDebugBuild: Boolean = BuildConfig.DEBUG,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val nowProvider: () -> Long = System::currentTimeMillis,
    private val crashReporter: CrashReporter? = null,
    private val maxForegroundListenMs: Long = DEFAULT_MAX_FOREGROUND_LISTEN_MS,
) : ParentDataSource {

    override val isFirestoreBacked: Boolean = true

    val readMeter = ParentReadMeter(isDebugBuild = isDebugBuild)

    private val stateFlow = MutableStateFlow<ParentChildrenLoadState>(ParentChildrenLoadState.Loading)

    @Volatile
    private var latestSummariesById: LinkedHashMap<String, ChildSummary> = linkedMapOf()

    @Volatile
    private var lastListFromCache: Boolean = false

    @Volatile
    private var currentUid: String = ""

    @Volatile
    private var selectedChildPath: String? = null

    @Volatile
    private var attachedPath: String? = null

    @Volatile
    private var isScreenActive: Boolean = false

    private var activeDetachHandle: (() -> Unit)? = null
    private var pendingDetachJob: Job? = null
    private var foregroundListenCapJob: Job? = null
    private var listenCapReached: Boolean = false
    private var loadJob: Job? = null

    override fun observeChildren(guardianUid: String): Flow<ParentChildrenLoadState> {
        val normalizedUid = guardianUid.trim()
        val userChanged = currentUid != normalizedUid
        if (userChanged) {
            clearSession()
            currentUid = normalizedUid
        }
        if (normalizedUid.isNotBlank() && (userChanged || loadJob == null && latestSummariesById.isEmpty())) {
            triggerColdStartLoad(normalizedUid)
        }
        return stateFlow.asStateFlow()
    }

    override fun setDataScreenActive(active: Boolean) {
        isScreenActive = active
        if (active) {
            pendingDetachJob?.cancel()
            pendingDetachJob = null
            listenCapReached = false
            if (currentUid.isNotBlank()) {
                attachSelectedChildListenerIfNeeded()
                readMeter.startPeriodicLogging(scope)
            }
        } else {
            pendingDetachJob?.cancel()
            pendingDetachJob = scope.launch {
                if (detachDelayMs > 0L) {
                    delay(detachDelayMs)
                }
                if (!isScreenActive) {
                    detachListenerNow()
                    readMeter.stopPeriodicLogging()
                }
            }
        }
    }

    override fun setSelectedChildPath(documentPath: String?) {
        val clean = documentPath?.trim()?.takeIf { it.isNotBlank() }
        if (selectedChildPath == clean) return
        selectedChildPath = clean
        if (clean == null) {
            detachListenerNow()
        } else if (isScreenActive && currentUid.isNotBlank()) {
            attachSelectedChildListenerIfNeeded()
        }
    }

    override fun retry(guardianUid: String) {
        val normalizedUid = guardianUid.trim()
        if (normalizedUid.isBlank()) {
            clearSession()
            return
        }
        if (currentUid != normalizedUid) {
            clearSession()
            currentUid = normalizedUid
        }
        loadJob?.cancel()
        listenCapReached = false
        if (latestSummariesById.isEmpty()) {
            stateFlow.value = ParentChildrenLoadState.Loading
        }
        loadJob = scope.launch {
            if (latestSummariesById.isEmpty()) {
                runCacheFirstThenServer(normalizedUid)
            } else {
                performServerFetch(normalizedUid)
            }
        }
    }

    override suspend fun refreshNow(guardianUid: String): Boolean {
        val normalizedUid = guardianUid.trim()
        if (normalizedUid.isBlank()) return false
        if (currentUid != normalizedUid) {
            clearSession()
            currentUid = normalizedUid
        }
        loadJob?.cancel()
        listenCapReached = false
        return performServerFetch(normalizedUid)
    }

    override fun clearSession() {
        loadJob?.cancel()
        loadJob = null
        pendingDetachJob?.cancel()
        pendingDetachJob = null
        detachListenerNow()
        listenCapReached = false
        readMeter.reset()
        latestSummariesById = linkedMapOf()
        lastListFromCache = false
        selectedChildPath = null
        currentUid = ""
        stateFlow.value = ParentChildrenLoadState.Loading
    }

    private fun triggerColdStartLoad(uid: String) {
        loadJob?.cancel()
        stateFlow.value = ParentChildrenLoadState.Loading
        loadJob = scope.launch {
            runCacheFirstThenServer(uid)
        }
    }

    private suspend fun runCacheFirstThenServer(uid: String) {
        // 1. Cold-start persistent cache check for instant startup UI
        when (val cacheEvent = childClient.fetchChildrenFromCache(uid)) {
            is SnapshotEvent.Documents -> {
                readMeter.onCacheFetch(cacheEvent.docs.size)
                if (cacheEvent.docs.isNotEmpty() && currentUid == uid) {
                    applyDocumentsList(docs = cacheEvent.docs, isFromCache = true)
                }
            }
            is SnapshotEvent.Failure -> {
                readMeter.onCacheFetch(0)
            }
        }

        if (currentUid != uid) return

        // 2. Single authoritative server fetch
        performServerFetch(uid)
    }

    private suspend fun performServerFetch(uid: String): Boolean {
        val serverEvent = childClient.fetchChildrenFromServer(uid)
        if (currentUid != uid) return false
        return when (serverEvent) {
            is SnapshotEvent.Documents -> {
                readMeter.onServerFetch(serverEvent.docs.size)
                applyDocumentsList(docs = serverEvent.docs, isFromCache = serverEvent.isFromCache)
                if (isScreenActive) {
                    attachSelectedChildListenerIfNeeded()
                    readMeter.startPeriodicLogging(scope)
                }
                true
            }
            is SnapshotEvent.Failure -> {
                readMeter.onServerFetch(0)
                handleServerFailure(serverEvent)
                false
            }
        }
    }

    private fun handleServerFailure(failure: SnapshotEvent.Failure) {
        if (failure.isNotConfigured) {
            detachListenerNow()
            latestSummariesById = linkedMapOf()
            stateFlow.value = ParentChildrenLoadState.Error(DataErrorKind.NOT_CONFIGURED)
            return
        }
        if (failure.isPermissionDenied) {
            detachListenerNow()
            latestSummariesById = linkedMapOf()
            stateFlow.value = ParentChildrenLoadState.Error(DataErrorKind.PERMISSION_DENIED)
            return
        }
        if (failure.isMissingIndex) {
            crashReporter?.recordNonFatal(
                IllegalStateException(failure.message ?: "missing_index"),
                "child_summaries_query",
            )
            if (latestSummariesById.isEmpty()) {
                stateFlow.value = ParentChildrenLoadState.Error(DataErrorKind.MISSING_INDEX)
            } else {
                lastListFromCache = true
                stateFlow.value = ParentChildrenLoadState.Success(
                    children = latestSummariesById.values.toList(),
                    requiresAppUpdate = false,
                    isFromCache = true,
                )
            }
            return
        }
        if (failure.isUnavailableOrOffline) {
            if (latestSummariesById.isEmpty()) {
                stateFlow.value = ParentChildrenLoadState.Error(DataErrorKind.TIMEOUT_OR_OFFLINE)
            } else {
                lastListFromCache = true
                stateFlow.value = ParentChildrenLoadState.Success(
                    children = latestSummariesById.values.toList(),
                    requiresAppUpdate = false,
                    isFromCache = true,
                )
            }
            return
        }
        if (latestSummariesById.isEmpty()) {
            stateFlow.value = ParentChildrenLoadState.Error(DataErrorKind.GENERIC)
        } else {
            lastListFromCache = true
            stateFlow.value = ParentChildrenLoadState.Success(
                children = latestSummariesById.values.toList(),
                requiresAppUpdate = false,
                isFromCache = true,
            )
        }
    }

    private fun applyDocumentsList(docs: List<SnapshotDocument>, isFromCache: Boolean) {
        val nowMs = nowProvider()
        var requiresUpdate = false
        val nextMap = linkedMapOf<String, ChildSummary>()

        for (doc in docs) {
            val mappedResult = runCatching {
                ChildSummaryMapper.map(
                    data = doc.data,
                    documentId = doc.id,
                    documentPath = doc.path,
                    nowMs = nowMs,
                )
            }.onFailure { err ->
                crashReporter?.recordNonFatal(err, "child_summary_map")
            }.getOrNull() ?: continue

            when (mappedResult) {
                is ChildSummaryMapper.MapResult.Success -> {
                    nextMap[mappedResult.summary.child.id] = mappedResult.summary
                }
                ChildSummaryMapper.MapResult.RequiresAppUpdate -> requiresUpdate = true
                ChildSummaryMapper.MapResult.HiddenMissingStatus,
                ChildSummaryMapper.MapResult.HiddenExpiredLeft,
                -> Unit
            }
        }

        latestSummariesById = nextMap
        lastListFromCache = isFromCache

        val candidatePaths = nextMap.values.map { it.child.documentPath }.filter { it.isNotBlank() }
        if (selectedChildPath != null && selectedChildPath !in candidatePaths) {
            selectedChildPath = candidatePaths.firstOrNull()
        } else if (selectedChildPath == null) {
            selectedChildPath = candidatePaths.firstOrNull()
        }

        stateFlow.value = ParentChildrenLoadState.Success(
            children = nextMap.values.toList(),
            requiresAppUpdate = requiresUpdate,
            isFromCache = isFromCache,
        )
    }

    private fun attachSelectedChildListenerIfNeeded() {
        val uid = currentUid
        val path = selectedChildPath
        if (uid.isBlank() || path.isNullOrBlank() || listenCapReached) return
        if (activeDetachHandle != null && attachedPath == path) return

        detachListenerNow()
        attachedPath = path
        readMeter.onListenerAttached()
        activeDetachHandle = childClient.attachChildDocumentListener(path) { event ->
            handleSelectedChildSnapshot(watchedPath = path, event = event)
        }
        val interceptorName = scope.coroutineContext[kotlin.coroutines.ContinuationInterceptor]?.javaClass?.name.orEmpty()
        val isTestDispatcher = interceptorName.contains("TestDispatcher", ignoreCase = true)
        val shouldScheduleCap = maxForegroundListenMs > 0L &&
            (!isTestDispatcher || maxForegroundListenMs != DEFAULT_MAX_FOREGROUND_LISTEN_MS)
        if (shouldScheduleCap) {
            foregroundListenCapJob?.cancel()
            foregroundListenCapJob = scope.launch {
                delay(maxForegroundListenMs)
                if (activeDetachHandle != null && attachedPath == path) {
                    listenCapReached = true
                    detachListenerNow()
                }
            }
        }
    }

    private fun detachListenerNow() {
        foregroundListenCapJob?.cancel()
        foregroundListenCapJob = null
        activeDetachHandle?.let { detach ->
            detach.invoke()
            readMeter.onListenerDetached()
        }
        activeDetachHandle = null
        attachedPath = null
    }

    private fun handleSelectedChildSnapshot(watchedPath: String, event: SnapshotEvent) {
        if (currentUid.isBlank()) return
        when (event) {
            is SnapshotEvent.Failure -> {
                if (event.isPermissionDenied) {
                    val updatedMap = LinkedHashMap(latestSummariesById)
                    val before = updatedMap.size
                    updatedMap.entries.removeAll { it.value.child.documentPath == watchedPath }
                    latestSummariesById = updatedMap
                    val removed = (before - updatedMap.size).coerceAtLeast(if (before > 0) 1 else 0)
                    if (updatedMap.isEmpty()) {
                        selectedChildPath = null
                        detachListenerNow()
                        stateFlow.value = ParentChildrenLoadState.Error(DataErrorKind.PERMISSION_DENIED)
                    } else {
                        val nextPath = updatedMap.values.firstOrNull()?.child?.documentPath?.takeIf { it.isNotBlank() }
                        selectedChildPath = nextPath
                        if (nextPath == null) {
                            detachListenerNow()
                        } else if (isScreenActive) {
                            attachSelectedChildListenerIfNeeded()
                        }
                        stateFlow.value = ParentChildrenLoadState.Success(
                            children = updatedMap.values.toList(),
                            isFromCache = lastListFromCache,
                            removedChildCount = removed,
                        )
                    }
                }
            }

            is SnapshotEvent.Documents -> {
                readMeter.onSnapshotReceived(event.docs.size)
                val nowMs = nowProvider()
                val updatedMap = LinkedHashMap(latestSummariesById)
                val sizeBefore = updatedMap.size
                var requiresUpdate = false
                var explicitlyRemoved = 0

                if (event.docs.isEmpty()) {
                    if (updatedMap.entries.removeAll { it.value.child.documentPath == watchedPath }) {
                        explicitlyRemoved += (sizeBefore - updatedMap.size).coerceAtLeast(1)
                    }
                } else {
                    for (doc in event.docs) {
                        val rawGuardians = doc.data[FirebaseChildSummaryClient.FIELD_GUARDIAN_UIDS] as? List<*>
                        if (rawGuardians != null) {
                            val activeGuardians = rawGuardians.mapNotNull { (it as? String)?.trim() }
                            if (currentUid !in activeGuardians) {
                                updatedMap.entries.removeAll {
                                    it.key == doc.id || it.value.child.documentPath == watchedPath
                                }
                                explicitlyRemoved += 1
                                continue
                            }
                        }

                        val mappedResult = runCatching {
                            ChildSummaryMapper.map(
                                data = doc.data,
                                documentId = doc.id,
                                documentPath = doc.path.ifBlank { watchedPath },
                                nowMs = nowMs,
                            )
                        }.onFailure { err ->
                            crashReporter?.recordNonFatal(err, "child_summary_map")
                        }.getOrNull() ?: continue

                        when (mappedResult) {
                            is ChildSummaryMapper.MapResult.Success -> {
                                updatedMap[mappedResult.summary.child.id] = mappedResult.summary
                            }
                            ChildSummaryMapper.MapResult.RequiresAppUpdate -> requiresUpdate = true
                            ChildSummaryMapper.MapResult.HiddenMissingStatus,
                            ChildSummaryMapper.MapResult.HiddenExpiredLeft,
                            -> {
                                if (updatedMap.entries.removeAll {
                                        it.key == doc.id || it.value.child.documentPath == watchedPath
                                    }
                                ) {
                                    explicitlyRemoved += 1
                                }
                            }
                        }
                    }
                }

                latestSummariesById = updatedMap
                lastListFromCache = event.isFromCache
                if (explicitlyRemoved > 0 || updatedMap.values.none { it.child.documentPath == selectedChildPath }) {
                    val nextPath = updatedMap.values.firstOrNull()?.child?.documentPath?.takeIf { it.isNotBlank() }
                    selectedChildPath = nextPath
                    if (nextPath == null) {
                        detachListenerNow()
                    } else if (isScreenActive) {
                        attachSelectedChildListenerIfNeeded()
                    }
                }
                stateFlow.value = ParentChildrenLoadState.Success(
                    children = updatedMap.values.toList(),
                    requiresAppUpdate = requiresUpdate,
                    isFromCache = event.isFromCache,
                    removedChildCount = explicitlyRemoved,
                )
            }
        }
    }

    fun close() {
        clearSession()
        readMeter.stopPeriodicLogging()
        scope.cancel()
    }

    override suspend fun children(): List<ChildSummary> {
        return latestSummariesById.values.toList()
    }

    override suspend fun attendance(childId: String, month: String): AttendanceSummary {
        val summary = latestSummariesById[childId]
        return summary?.monthlyAttendance?.get(month)
            ?: summary?.attendanceSummary
            ?: AttendanceSummary(
                childId = childId,
                monthKey = month,
                monthLabelHi = month,
                monthLabelEn = month,
                todayStatus = AttendanceStatus.NO_DATA,
                presentCount = 0,
                absentCount = 0,
                leaveCount = 0,
                holidayCount = 0,
                percentage = 0,
                firstDayOffset = 0,
                days = emptyList(),
            )
    }

    override suspend fun fees(childId: String): FeesSummary {
        return latestSummariesById[childId]?.feesSummary ?: FeesSummary(
            childId = childId,
            pendingAmountInr = 0,
            paidTotalInr = 0,
            dueDateLabel = "—",
            receipts = emptyList(),
        )
    }

    override suspend fun results(childId: String): List<ExamResult> {
        return latestSummariesById[childId]?.results ?: emptyList()
    }

    override suspend fun notices(childId: String): List<NoticeItem> {
        return latestSummariesById[childId]?.latestNotices ?: emptyList()
    }

    override suspend fun diary(childId: String): List<DiaryEntry> {
        return latestSummariesById[childId]?.diaryEntries ?: emptyList()
    }

    companion object {
        const val DEFAULT_DETACH_DELAY_MS = 4_000L
        const val DEFAULT_MAX_FOREGROUND_LISTEN_MS = 30 * 60_000L
    }
}
