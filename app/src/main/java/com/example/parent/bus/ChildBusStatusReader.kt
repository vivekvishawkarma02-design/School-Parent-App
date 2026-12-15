package com.example.parent.bus

import android.content.Context
import com.example.parent.data.ParentFirestoreProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

sealed interface ChildBusStatusFetchResult {
    data class Success(val status: ChildBusStatus) : ChildBusStatusFetchResult
    data class Failure(
        val isPermissionDenied: Boolean,
        val errorCode: BusErrorCode,
    ) : ChildBusStatusFetchResult
}

interface ChildBusStatusDocSource {
    suspend fun getStatusDocument(orgId: String, docId: String, dateKeyIst: String): ChildBusStatusFetchResult
}

class FirebaseChildBusStatusDocSource(
    private val context: Context?,
) : ChildBusStatusDocSource {

    override suspend fun getStatusDocument(
        orgId: String,
        docId: String,
        dateKeyIst: String,
    ): ChildBusStatusFetchResult {
        val cleanOrg = orgId.trim()
        val cleanDoc = docId.trim()
        if (cleanOrg.isEmpty() || cleanDoc.isEmpty()) {
            return ChildBusStatusFetchResult.Failure(false, BusErrorCode.E_BUS_03)
        }
        val hasApp = context?.let { ctx ->
            runCatching { FirebaseApp.getApps(ctx).isNotEmpty() }.getOrDefault(false)
        } ?: true
        if (!hasApp) {
            return ChildBusStatusFetchResult.Failure(false, BusErrorCode.E_BUS_03)
        }
        return suspendCancellableCoroutine { cont ->
            runCatching {
                val db = ParentFirestoreProvider.getFirestore(context)
                val ref = db.collection("organisations")
                    .document(cleanOrg)
                    .collection("childBusStatus")
                    .document(cleanDoc)
                ref.get().addOnCompleteListener { task ->
                    if (!cont.isActive) return@addOnCompleteListener
                    if (!task.isSuccessful) {
                        val ex = task.exception as? FirebaseFirestoreException
                        val denied = ex?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                        cont.resume(
                            ChildBusStatusFetchResult.Failure(
                                isPermissionDenied = denied,
                                errorCode = if (denied) BusErrorCode.E_BUS_01 else BusErrorCode.E_BUS_03,
                            ),
                        )
                        return@addOnCompleteListener
                    }
                    val snap = task.result
                    val status = if (snap == null || !snap.exists()) {
                        ChildBusStatus(dateKeyIst = dateKeyIst, status = BusBoardingStatus.WAITING)
                    } else {
                        BusParsers.parseChildBusStatus(snap.data, dateKeyFallback = dateKeyIst)
                    }
                    cont.resume(ChildBusStatusFetchResult.Success(status))
                }
            }.onFailure {
                if (cont.isActive) {
                    cont.resume(ChildBusStatusFetchResult.Failure(false, BusErrorCode.E_BUS_03))
                }
            }
        }
    }
}

data class ChildBusStatusReadResult(
    val status: ChildBusStatus,
    val fetchedFromNetwork: Boolean,
    val coalesced: Boolean = false,
    val outsideWindow: Boolean = false,
    val errorCode: BusErrorCode? = null,
)

/**
 * Single `get()` reader for `organisations/{orgId}/childBusStatus/{childKey}_{yyyyMMdd}` in IST.
 * Enforces `05:00-20:00 IST` window and hard 30-second per-child coalescing.
 */
class ChildBusStatusReader(
    private val docSource: ChildBusStatusDocSource,
    private val nowProvider: () -> Long = System::currentTimeMillis,
) {
    private data class CachedEntry(
        val status: ChildBusStatus,
        val fetchedAtMs: Long,
        val dateKeyIst: String,
    )

    private val perChildCache = LinkedHashMap<String, CachedEntry>()

    suspend fun getTodayStatus(
        orgId: String,
        childKey: String,
        isOnline: Boolean,
    ): ChildBusStatusReadResult {
        val nowMs = nowProvider()
        val dateKeyIst = BusTrackingEngine.todayDateKeyIst(nowMs)
        val cleanOrg = orgId.trim()
        val cleanChild = childKey.trim()
        val cacheKey = "$cleanOrg|$cleanChild"
        val existing = perChildCache[cacheKey]?.takeIf { it.dateKeyIst == dateKeyIst }

        if (!BusTrackingEngine.isWithinBoardingRefreshWindowIst(nowMs)) {
            return ChildBusStatusReadResult(
                status = existing?.status ?: ChildBusStatus(dateKeyIst = dateKeyIst, status = BusBoardingStatus.WAITING),
                fetchedFromNetwork = false,
                outsideWindow = true,
            )
        }

        if (existing != null && nowMs >= existing.fetchedAtMs && (nowMs - existing.fetchedAtMs) < MIN_COALESCE_MS) {
            return ChildBusStatusReadResult(
                status = existing.status,
                fetchedFromNetwork = false,
                coalesced = true,
            )
        }

        if (!isOnline || cleanOrg.isEmpty() || cleanChild.isEmpty()) {
            return ChildBusStatusReadResult(
                status = existing?.status ?: ChildBusStatus(dateKeyIst = dateKeyIst, status = BusBoardingStatus.WAITING),
                fetchedFromNetwork = false,
                errorCode = if (!isOnline) BusErrorCode.E_BUS_03 else null,
            )
        }

        val docId = "${cleanChild}_$dateKeyIst"
        return when (val fetched = docSource.getStatusDocument(cleanOrg, docId, dateKeyIst)) {
            is ChildBusStatusFetchResult.Success -> {
                perChildCache[cacheKey] = CachedEntry(
                    status = fetched.status,
                    fetchedAtMs = nowMs,
                    dateKeyIst = dateKeyIst,
                )
                ChildBusStatusReadResult(
                    status = fetched.status,
                    fetchedFromNetwork = true,
                    errorCode = null,
                )
            }
            is ChildBusStatusFetchResult.Failure -> {
                ChildBusStatusReadResult(
                    status = existing?.status ?: ChildBusStatus(dateKeyIst = dateKeyIst, status = BusBoardingStatus.WAITING),
                    fetchedFromNetwork = false,
                    errorCode = fetched.errorCode,
                )
            }
        }
    }

    fun clearCacheForTest() {
        perChildCache.clear()
    }

    companion object {
        const val MIN_COALESCE_MS = 30_000L
    }
}
