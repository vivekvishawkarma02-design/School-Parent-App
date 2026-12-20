package com.example.parent.bus

import android.content.Context
import com.example.parent.data.CachedBusRouteRecord
import com.example.parent.data.ParentFirestoreProvider
import com.example.parent.data.ParentPreferences
import com.example.parent.data.ParentReadMeter
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

sealed interface BusRouteDocFetchResult {
    data class Success(val route: BusRoute) : BusRouteDocFetchResult
    data object NotFound : BusRouteDocFetchResult
    data class Failure(
        val isPermissionDenied: Boolean,
        val errorCode: BusErrorCode,
    ) : BusRouteDocFetchResult
}

interface BusRouteDocSource {
    suspend fun getRouteDocument(orgId: String, busKey: String): BusRouteDocFetchResult
}

class FirebaseBusRouteDocSource(
    private val context: Context?,
    private val readMeter: ParentReadMeter = ParentReadMeter.shared,
) : BusRouteDocSource {

    override suspend fun getRouteDocument(orgId: String, busKey: String): BusRouteDocFetchResult {
        val cleanOrg = orgId.trim()
        val cleanBus = busKey.trim()
        if (cleanOrg.isEmpty() || cleanBus.isEmpty()) {
            return BusRouteDocFetchResult.NotFound
        }
        val hasApp = context?.let { ctx ->
            runCatching { FirebaseApp.getApps(ctx).isNotEmpty() }.getOrDefault(false)
        } ?: true
        if (!hasApp) {
            return BusRouteDocFetchResult.Failure(false, BusErrorCode.E_BUS_04)
        }
        return suspendCancellableCoroutine { cont ->
            runCatching {
                val db = ParentFirestoreProvider.getFirestore(context)
                val ref = db.collection("organisations")
                    .document(cleanOrg)
                    .collection("busRoutes")
                    .document(cleanBus)
                ref.get().addOnCompleteListener { task ->
                    if (!cont.isActive) return@addOnCompleteListener
                    if (!task.isSuccessful) {
                        readMeter.onAuxiliaryServerRead(ParentReadMeter.ReadSourceArea.BUS_ROUTE, docCount = 0)
                        val ex = task.exception as? FirebaseFirestoreException
                        val denied = ex?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                        cont.resume(
                            BusRouteDocFetchResult.Failure(
                                isPermissionDenied = denied,
                                errorCode = if (denied) BusErrorCode.E_BUS_01 else BusErrorCode.E_BUS_04,
                            ),
                        )
                        return@addOnCompleteListener
                    }
                    val snap = task.result
                    val exists = snap != null && snap.exists()
                    readMeter.onAuxiliaryServerRead(ParentReadMeter.ReadSourceArea.BUS_ROUTE, docCount = if (exists) 1 else 0)
                    if (snap == null || !snap.exists()) {
                        cont.resume(BusRouteDocFetchResult.NotFound)
                    } else {
                        val parsed = BusParsers.parseBusRoute(
                            raw = snap.data.orEmpty(),
                            orgIdFallback = cleanOrg,
                            busKeyFallback = cleanBus,
                        )
                        if (parsed == null) {
                            cont.resume(BusRouteDocFetchResult.NotFound)
                        } else {
                            cont.resume(BusRouteDocFetchResult.Success(parsed))
                        }
                    }
                }
            }.onFailure {
                if (cont.isActive) {
                    cont.resume(BusRouteDocFetchResult.Failure(false, BusErrorCode.E_BUS_04))
                }
            }
        }
    }
}

data class BusRouteReadResult(
    val route: BusRoute? = null,
    val origin: RouteCacheOrigin = RouteCacheOrigin.NONE,
    val cacheAgeSec: Long? = null,
    val errorCode: BusErrorCode? = null,
)

/**
 * Single `get()` reader for `organisations/{orgId}/busRoutes/{busKey}` backed by DataStore TTL cache.
 */
class BusRouteReader(
    private val docSource: BusRouteDocSource,
    private val preferences: ParentPreferences,
    private val nowProvider: () -> Long = System::currentTimeMillis,
) {
    suspend fun getRoute(
        orgId: String,
        busKey: String,
        isOnline: Boolean,
        cacheTtlMs: Long,
        forceRefresh: Boolean = false,
    ): BusRouteReadResult {
        val cleanOrg = orgId.trim()
        val cleanBus = busKey.trim()
        if (cleanOrg.isEmpty() || cleanBus.isEmpty()) {
            return BusRouteReadResult()
        }

        val nowMs = nowProvider()
        val cachedRecord = preferences.getCachedBusRoute(cleanOrg, cleanBus)
        val cachedRoute = cachedRecord?.let { rec ->
            BusParsers.parseBusRouteJson(rec.routeJson, cleanOrg, cleanBus)
        }
        val cachedAgeSec = cachedRecord?.let { rec ->
            if (nowMs >= rec.fetchedAtMs) ((nowMs - rec.fetchedAtMs) / 1000L).coerceAtLeast(0L) else null
        }

        val cacheFresh = cachedRecord != null &&
            cachedRoute != null &&
            nowMs >= cachedRecord.fetchedAtMs &&
            (nowMs - cachedRecord.fetchedAtMs) < cacheTtlMs.coerceAtLeast(60_000L)

        if (!isOnline) {
            return if (cachedRoute != null) {
                BusRouteReadResult(
                    route = cachedRoute,
                    origin = RouteCacheOrigin.CACHED_OFFLINE_SAVED,
                    cacheAgeSec = cachedAgeSec,
                    errorCode = null,
                )
            } else {
                BusRouteReadResult(
                    route = null,
                    origin = RouteCacheOrigin.NONE,
                    cacheAgeSec = null,
                    errorCode = BusErrorCode.E_BUS_04,
                )
            }
        }

        if (!forceRefresh && cacheFresh && cachedRoute != null) {
            return BusRouteReadResult(
                route = cachedRoute,
                origin = RouteCacheOrigin.CACHED_FRESH,
                cacheAgeSec = cachedAgeSec,
                errorCode = null,
            )
        }

        return when (val fetched = docSource.getRouteDocument(cleanOrg, cleanBus)) {
            is BusRouteDocFetchResult.Success -> {
                val encoded = BusParsers.encodeBusRouteJson(fetched.route)
                preferences.saveCachedBusRoute(
                    orgId = cleanOrg,
                    busKey = cleanBus,
                    record = CachedBusRouteRecord(
                        routeJson = encoded,
                        updatedAtMs = fetched.route.updatedAtMs,
                        fetchedAtMs = nowMs,
                    ),
                )
                BusRouteReadResult(
                    route = fetched.route,
                    origin = RouteCacheOrigin.LIVE_FRESH,
                    cacheAgeSec = 0L,
                    errorCode = null,
                )
            }
            BusRouteDocFetchResult.NotFound -> {
                if (cachedRoute != null) {
                    BusRouteReadResult(
                        route = cachedRoute,
                        origin = RouteCacheOrigin.CACHED_OFFLINE_SAVED,
                        cacheAgeSec = cachedAgeSec,
                        errorCode = BusErrorCode.E_BUS_04,
                    )
                } else {
                    BusRouteReadResult(
                        route = null,
                        origin = RouteCacheOrigin.NONE,
                        errorCode = BusErrorCode.E_BUS_04,
                    )
                }
            }
            is BusRouteDocFetchResult.Failure -> {
                if (cachedRoute != null && !fetched.isPermissionDenied) {
                    BusRouteReadResult(
                        route = cachedRoute,
                        origin = RouteCacheOrigin.CACHED_OFFLINE_SAVED,
                        cacheAgeSec = cachedAgeSec,
                        errorCode = fetched.errorCode,
                    )
                } else {
                    BusRouteReadResult(
                        route = null,
                        origin = RouteCacheOrigin.NONE,
                        errorCode = fetched.errorCode,
                    )
                }
            }
        }
    }
}
