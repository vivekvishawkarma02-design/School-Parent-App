package com.example.parent.bus

import android.content.Context
import com.example.parent.data.ParentFirestoreProvider
import com.example.parent.data.ParentReadMeter
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

import java.time.Instant

sealed interface ChildBusStatusFetchResult {
    data class Success(
        val status: ChildBusStatus,
        val exists: Boolean = true,
    ) : ChildBusStatusFetchResult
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
    private val readMeter: ParentReadMeter = ParentReadMeter.shared,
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
                        readMeter.onAuxiliaryServerRead(ParentReadMeter.ReadSourceArea.BUS_STATUS, docCount = 0)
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
                    val docExists = snap != null && snap.exists()
                    readMeter.onAuxiliaryServerRead(ParentReadMeter.ReadSourceArea.BUS_STATUS, docCount = if (docExists) 1 else 0)
                    val status = if (snap == null || !snap.exists()) {
                        ChildBusStatus(dateKeyIst = dateKeyIst, status = BusBoardingStatus.WAITING)
                    } else {
                        BusParsers.parseChildBusStatus(snap.data, dateKeyFallback = dateKeyIst)
                    }
                    cont.resume(ChildBusStatusFetchResult.Success(status, exists = docExists))
                }
            }.onFailure {
                if (cont.isActive) {
                    cont.resume(ChildBusStatusFetchResult.Failure(false, BusErrorCode.E_BUS_03))
                }
            }
        }
    }
}

/**
 * Canonical builder for `organisations/{orgId}/childBusStatus/{docId}` document IDs.
 * Every reader in the app must build `childBusStatus` document IDs through this helper.
 */
fun childBusStatusDocId(
    childKey: String,
    dateKeyIst: String,
    shift: BusShift? = null,
): String {
    val cleanChild = childKey.trim()
    val cleanDate = dateKeyIst.trim()
    val suffix = when (shift) {
        BusShift.MORNING -> "_M"
        BusShift.EVENING -> "_E"
        BusShift.BOTH, null -> ""
    }
    return "${cleanChild}_${cleanDate}$suffix"
}

/**
 * Result of reading today's boarding status in IST.
 *
 * Caller selection guidance:
 * - When `bus_contract_v11_enabled_parent` is OFF, [morning] and [evening] are `null` and callers
 *   render [status] (the single legacy document read).
 * - When `bus_contract_v11_enabled_parent` is ON, callers displaying shift cards read [morning]
 *   for morning pickup and [evening] for evening drop, treating `null` as [BusBoardingStatus.WAITING].
 *   Callers displaying a single summary value pick [morning] or [evening] matching the active shift
 *   and fall back to [status].
 */
data class ChildBusStatusReadResult(
    val status: ChildBusStatus,
    val fetchedFromNetwork: Boolean,
    val coalesced: Boolean = false,
    val outsideWindow: Boolean = false,
    val errorCode: BusErrorCode? = null,
    val morning: ChildBusStatus? = null,
    val evening: ChildBusStatus? = null,
)

/**
 * Single-document `get()` reader for `organisations/{orgId}/childBusStatus/{docId}` in IST.
 * Never performs collection queries (`list` is denied by Firestore rules).
 * Enforces `05:00-20:00 IST` window, 30-second per-child coalescing, and under Bus Contract v1.1
 * at most [MAX_GETS_PER_REFRESH] gets per child per refresh with a 5-minute legacy fallback cache.
 */
class ChildBusStatusReader(
    private val docSource: ChildBusStatusDocSource,
    private val nowProvider: () -> Long = System::currentTimeMillis,
) {
    private data class CachedEntry(
        val status: ChildBusStatus,
        val morning: ChildBusStatus?,
        val evening: ChildBusStatus?,
        val fetchedAtMs: Long,
        val dateKeyIst: String,
        val contractV11Enabled: Boolean,
        val requestedShift: BusShift,
    )

    private val perChildCache = LinkedHashMap<String, CachedEntry>()
    private val legacyCheckedAtByChild = LinkedHashMap<String, Pair<String, Long>>()

    suspend fun getTodayStatus(
        orgId: String,
        childKey: String,
        isOnline: Boolean,
        transportShift: BusShift? = null,
        contractV11Enabled: Boolean = false,
    ): ChildBusStatusReadResult {
        val nowMs = nowProvider()
        val dateKeyIst = BusTrackingEngine.todayDateKeyIst(nowMs)
        val cleanOrg = orgId.trim()
        val cleanChild = childKey.trim()
        val cacheKey = "$cleanOrg|$cleanChild"
        val normalizedShift = when (transportShift) {
            BusShift.MORNING -> BusShift.MORNING
            BusShift.EVENING -> BusShift.EVENING
            BusShift.BOTH, null -> BusShift.BOTH
        }
        val waiting = ChildBusStatus(dateKeyIst = dateKeyIst, status = BusBoardingStatus.WAITING)
        val existing = perChildCache[cacheKey]?.takeIf { it.dateKeyIst == dateKeyIst }

        if (!BusTrackingEngine.isWithinBoardingRefreshWindowIst(nowMs)) {
            return ChildBusStatusReadResult(
                status = existing?.status ?: waiting,
                fetchedFromNetwork = false,
                outsideWindow = true,
                morning = if (contractV11Enabled) existing?.morning else null,
                evening = if (contractV11Enabled) existing?.evening else null,
            )
        }

        if (existing != null &&
            existing.contractV11Enabled == contractV11Enabled &&
            existing.requestedShift == normalizedShift &&
            nowMs >= existing.fetchedAtMs &&
            (nowMs - existing.fetchedAtMs) < MIN_COALESCE_MS
        ) {
            return ChildBusStatusReadResult(
                status = existing.status,
                fetchedFromNetwork = false,
                coalesced = true,
                morning = existing.morning,
                evening = existing.evening,
            )
        }

        if (!isOnline || cleanOrg.isEmpty() || cleanChild.isEmpty()) {
            return ChildBusStatusReadResult(
                status = existing?.status ?: waiting,
                fetchedFromNetwork = false,
                errorCode = if (!isOnline) BusErrorCode.E_BUS_03 else null,
                morning = if (contractV11Enabled) existing?.morning else null,
                evening = if (contractV11Enabled) existing?.evening else null,
            )
        }

        if (!contractV11Enabled) {
            return readLegacyOnly(cleanOrg, cleanChild, dateKeyIst, nowMs, cacheKey, normalizedShift, waiting, existing)
        }
        return readShiftAware(cleanOrg, cleanChild, dateKeyIst, nowMs, cacheKey, normalizedShift, waiting, existing)
    }

    private suspend fun readLegacyOnly(
        cleanOrg: String,
        cleanChild: String,
        dateKeyIst: String,
        nowMs: Long,
        cacheKey: String,
        normalizedShift: BusShift,
        waiting: ChildBusStatus,
        existing: CachedEntry?,
    ): ChildBusStatusReadResult {
        val docId = childBusStatusDocId(cleanChild, dateKeyIst, shift = null)
        return when (val fetched = docSource.getStatusDocument(cleanOrg, docId, dateKeyIst)) {
            is ChildBusStatusFetchResult.Success -> {
                perChildCache[cacheKey] = CachedEntry(
                    status = fetched.status,
                    morning = null,
                    evening = null,
                    fetchedAtMs = nowMs,
                    dateKeyIst = dateKeyIst,
                    contractV11Enabled = false,
                    requestedShift = normalizedShift,
                )
                ChildBusStatusReadResult(
                    status = fetched.status,
                    fetchedFromNetwork = true,
                    errorCode = null,
                )
            }
            is ChildBusStatusFetchResult.Failure -> {
                ChildBusStatusReadResult(
                    status = existing?.status ?: waiting,
                    fetchedFromNetwork = false,
                    errorCode = fetched.errorCode,
                )
            }
        }
    }

    private suspend fun readShiftAware(
        cleanOrg: String,
        cleanChild: String,
        dateKeyIst: String,
        nowMs: Long,
        cacheKey: String,
        normalizedShift: BusShift,
        waiting: ChildBusStatus,
        existing: CachedEntry?,
    ): ChildBusStatusReadResult {
        val neededShifts = when (normalizedShift) {
            BusShift.MORNING -> listOf(BusShift.MORNING)
            BusShift.EVENING -> listOf(BusShift.EVENING)
            BusShift.BOTH -> listOf(BusShift.MORNING, BusShift.EVENING)
        }

        var getsUsed = 0
        var anySuccess = false
        var permissionDenied = false
        var firstError: BusErrorCode? = null
        var morningFetched = false
        var eveningFetched = false
        var morningExists = false
        var eveningExists = false
        var morningResult: ChildBusStatus? = null
        var eveningResult: ChildBusStatus? = null

        for (shift in neededShifts) {
            if (getsUsed >= MAX_GETS_PER_REFRESH) break
            getsUsed += 1
            val docId = childBusStatusDocId(cleanChild, dateKeyIst, shift = shift)
            when (val fetched = docSource.getStatusDocument(cleanOrg, docId, dateKeyIst)) {
                is ChildBusStatusFetchResult.Success -> {
                    anySuccess = true
                    if (shift == BusShift.MORNING) {
                        morningFetched = true
                        morningExists = fetched.exists
                        morningResult = if (fetched.exists) fetched.status else null
                    } else {
                        eveningFetched = true
                        eveningExists = fetched.exists
                        eveningResult = if (fetched.exists) fetched.status else null
                    }
                }
                is ChildBusStatusFetchResult.Failure -> {
                    if (fetched.isPermissionDenied) {
                        permissionDenied = true
                    } else if (firstError == null) {
                        firstError = fetched.errorCode
                    }
                }
            }
        }

        if (permissionDenied) {
            return ChildBusStatusReadResult(
                status = existing?.status ?: waiting,
                fetchedFromNetwork = false,
                errorCode = BusErrorCode.E_BUS_01,
                morning = existing?.morning,
                evening = existing?.evening,
            )
        }
        if (!anySuccess) {
            return ChildBusStatusReadResult(
                status = existing?.status ?: waiting,
                fetchedFromNetwork = false,
                errorCode = firstError ?: BusErrorCode.E_BUS_03,
                morning = existing?.morning,
                evening = existing?.evening,
            )
        }

        var legacyUnassigned: ChildBusStatus? = null
        val allNeededMissing = when (normalizedShift) {
            BusShift.MORNING -> morningFetched && !morningExists
            BusShift.EVENING -> eveningFetched && !eveningExists
            BusShift.BOTH -> morningFetched && !morningExists && eveningFetched && !eveningExists
        }
        val lastLegacy = legacyCheckedAtByChild[cacheKey]
        val legacyRecentlyChecked = lastLegacy != null &&
            lastLegacy.first == dateKeyIst &&
            nowMs >= lastLegacy.second &&
            (nowMs - lastLegacy.second) < LEGACY_FALLBACK_COOLDOWN_MS

        if (allNeededMissing && !legacyRecentlyChecked && getsUsed < MAX_GETS_PER_REFRESH) {
            legacyCheckedAtByChild[cacheKey] = dateKeyIst to nowMs
            getsUsed += 1
            val legacyId = childBusStatusDocId(cleanChild, dateKeyIst, shift = null)
            when (val legacyFetch = docSource.getStatusDocument(cleanOrg, legacyId, dateKeyIst)) {
                is ChildBusStatusFetchResult.Success -> {
                    if (legacyFetch.exists) {
                        when (legacyFetch.status.shift) {
                            BusShift.MORNING -> morningResult = legacyFetch.status
                            BusShift.EVENING -> eveningResult = legacyFetch.status
                            BusShift.BOTH, null -> legacyUnassigned = legacyFetch.status
                        }
                    }
                }
                is ChildBusStatusFetchResult.Failure -> {
                    if (legacyFetch.isPermissionDenied) {
                        return ChildBusStatusReadResult(
                            status = existing?.status ?: waiting,
                            fetchedFromNetwork = false,
                            errorCode = BusErrorCode.E_BUS_01,
                            morning = existing?.morning,
                            evening = existing?.evening,
                        )
                    }
                    if (firstError == null) {
                        firstError = legacyFetch.errorCode
                    }
                }
            }
        }

        val resolvedMorning = when (normalizedShift) {
            BusShift.MORNING, BusShift.BOTH -> morningResult ?: waiting
            BusShift.EVENING -> morningResult
        }
        val resolvedEvening = when (normalizedShift) {
            BusShift.EVENING, BusShift.BOTH -> eveningResult ?: waiting
            BusShift.MORNING -> eveningResult
        }
        val summaryStatus = when (normalizedShift) {
            BusShift.MORNING -> morningResult ?: legacyUnassigned ?: waiting
            BusShift.EVENING -> eveningResult ?: legacyUnassigned ?: waiting
            BusShift.BOTH -> {
                val istHour = Instant.ofEpochMilli(nowMs).atZone(BusTrackingEngine.IST_ZONE).hour
                if (istHour < 12) {
                    morningResult ?: eveningResult ?: legacyUnassigned ?: waiting
                } else {
                    eveningResult ?: morningResult ?: legacyUnassigned ?: waiting
                }
            }
        }

        perChildCache[cacheKey] = CachedEntry(
            status = summaryStatus,
            morning = resolvedMorning,
            evening = resolvedEvening,
            fetchedAtMs = nowMs,
            dateKeyIst = dateKeyIst,
            contractV11Enabled = true,
            requestedShift = normalizedShift,
        )
        return ChildBusStatusReadResult(
            status = summaryStatus,
            fetchedFromNetwork = true,
            errorCode = firstError,
            morning = resolvedMorning,
            evening = resolvedEvening,
        )
    }

    fun clearCache() {
        perChildCache.clear()
        legacyCheckedAtByChild.clear()
    }

    fun clearCacheForTest() {
        clearCache()
    }

    companion object {
        const val MIN_COALESCE_MS = 30_000L
        const val LEGACY_FALLBACK_COOLDOWN_MS = 5 * 60_000L
        const val MAX_GETS_PER_REFRESH = 3
    }
}
