package com.example.parent.data

import com.example.parent.BuildConfig
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.ExamResult
import com.example.parent.model.FeesSummary
import com.example.parent.model.NoticeItem
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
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

sealed interface SnapshotEvent {
    data class Documents(val docs: List<Pair<String, Map<String, Any?>>>) : SnapshotEvent
    data class Failure(val isPermissionDenied: Boolean, val message: String? = null) : SnapshotEvent
}

interface ChildSummaryListenerClient {
    fun attachListener(
        guardianUid: String,
        onEvent: (SnapshotEvent) -> Unit,
    ): () -> Unit
}

class FirebaseChildSummaryListenerClient : ChildSummaryListenerClient {

    @Volatile
    private var cacheConfigured = false

    private fun getConfiguredFirestore(): FirebaseFirestore {
        val db = FirebaseFirestore.getInstance()
        if (!cacheConfigured) {
            synchronized(this) {
                if (!cacheConfigured) {
                    runCatching {
                        val settings = FirebaseFirestoreSettings.Builder()
                            .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                            .build()
                        db.firestoreSettings = settings
                    }
                    cacheConfigured = true
                }
            }
        }
        return db
    }

    override fun attachListener(
        guardianUid: String,
        onEvent: (SnapshotEvent) -> Unit,
    ): () -> Unit {
        val registration = runCatching {
            val db = getConfiguredFirestore()
            db.collectionGroup(COLLECTION_GROUP_CHILD_SUMMARIES)
                .whereArrayContains(FIELD_GUARDIAN_UIDS, guardianUid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        val isPermDenied =
                            error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                        onEvent(SnapshotEvent.Failure(isPermDenied, error.localizedMessage))
                        return@addSnapshotListener
                    }
                    val docs = snapshot?.documents.orEmpty().map { doc ->
                        doc.id to doc.data.orEmpty()
                    }
                    onEvent(SnapshotEvent.Documents(docs))
                }
        }.getOrElse { err ->
            onEvent(SnapshotEvent.Failure(isPermissionDenied = false, message = err.localizedMessage))
            return {}
        }
        return { registration.remove() }
    }

    companion object {
        const val COLLECTION_GROUP_CHILD_SUMMARIES = "childSummaries"
        const val FIELD_GUARDIAN_UIDS = "guardianUids"
    }
}

/**
 * Read-only Firestore implementation of [ParentDataSource].
 * Uses ONE shared collectionGroup("childSummaries") snapshot listener active only
 * while the app is in foreground on a data screen (detaching after [detachDelayMs] in background).
 * All child screens read from the single mapped summary document — never extra collections.
 */
class FirestoreParentDataSource(
    private val listenerClient: ChildSummaryListenerClient = FirebaseChildSummaryListenerClient(),
    private val detachDelayMs: Long = DEFAULT_DETACH_DELAY_MS,
    private val isDebugBuild: Boolean = BuildConfig.DEBUG,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val nowProvider: () -> Long = System::currentTimeMillis,
) : ParentDataSource {

    override val isFirestoreBacked: Boolean = true

    val readMeter = ParentReadMeter(isDebugBuild = isDebugBuild)

    private val stateFlow = MutableStateFlow<ParentChildrenLoadState>(ParentChildrenLoadState.Loading)

    @Volatile
    private var latestSummariesById: Map<String, ChildSummary> = emptyMap()

    @Volatile
    private var currentUid: String = ""

    @Volatile
    private var attachedUid: String? = null

    @Volatile
    private var isScreenActive: Boolean = false

    private var activeDetachHandle: (() -> Unit)? = null
    private var pendingDetachJob: Job? = null

    override fun observeChildren(guardianUid: String): Flow<ParentChildrenLoadState> {
        val normalizedUid = guardianUid.trim()
        if (currentUid != normalizedUid) {
            detachListenerNow()
            currentUid = normalizedUid
            latestSummariesById = emptyMap()
            stateFlow.value = ParentChildrenLoadState.Loading
        }
        if (normalizedUid.isBlank()) {
            detachListenerNow()
        } else if (isScreenActive) {
            attachListenerIfNeeded()
        }
        return stateFlow.asStateFlow()
    }

    override fun setDataScreenActive(active: Boolean) {
        isScreenActive = active
        if (active) {
            pendingDetachJob?.cancel()
            pendingDetachJob = null
            if (currentUid.isNotBlank()) {
                attachListenerIfNeeded()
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

    override fun retry(guardianUid: String) {
        val normalizedUid = guardianUid.trim()
        currentUid = normalizedUid
        detachListenerNow()
        stateFlow.value = ParentChildrenLoadState.Loading
        if (isScreenActive && normalizedUid.isNotBlank()) {
            attachListenerIfNeeded()
        }
    }

    private fun attachListenerIfNeeded() {
        val uid = currentUid
        if (uid.isBlank()) return
        if (activeDetachHandle != null && attachedUid == uid) return

        detachListenerNow()
        attachedUid = uid
        readMeter.onListenerAttached()
        activeDetachHandle = listenerClient.attachListener(uid) { event ->
            handleSnapshotEvent(event)
        }
    }

    private fun detachListenerNow() {
        activeDetachHandle?.let { detach ->
            detach.invoke()
            readMeter.onListenerDetached()
        }
        activeDetachHandle = null
        attachedUid = null
    }

    private fun handleSnapshotEvent(event: SnapshotEvent) {
        when (event) {
            is SnapshotEvent.Failure -> {
                val kind = if (event.isPermissionDenied) {
                    DataErrorKind.PERMISSION_DENIED
                } else {
                    DataErrorKind.GENERIC
                }
                stateFlow.value = ParentChildrenLoadState.Error(kind)
            }

            is SnapshotEvent.Documents -> {
                readMeter.onSnapshotReceived(event.docs.size)
                val nowMs = nowProvider()
                var requiresUpdate = false
                val mapped = ArrayList<ChildSummary>(event.docs.size)

                for ((docId, rawData) in event.docs) {
                    when (val result = ChildSummaryMapper.map(rawData, documentId = docId, nowMs = nowMs)) {
                        is ChildSummaryMapper.MapResult.Success -> mapped.add(result.summary)
                        ChildSummaryMapper.MapResult.RequiresAppUpdate -> requiresUpdate = true
                        ChildSummaryMapper.MapResult.HiddenExpiredLeft -> Unit
                    }
                }

                latestSummariesById = mapped.associateBy { it.child.id }
                stateFlow.value = ParentChildrenLoadState.Success(
                    children = mapped,
                    requiresAppUpdate = requiresUpdate,
                )
            }
        }
    }

    fun close() {
        pendingDetachJob?.cancel()
        pendingDetachJob = null
        detachListenerNow()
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
    }
}
