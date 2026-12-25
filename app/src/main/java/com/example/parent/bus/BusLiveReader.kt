package com.example.parent.bus

import android.content.Context
import com.example.parent.data.ActiveFirestoreListenerRegistry
import com.example.parent.data.ParentFirestoreProvider
import com.example.parent.data.ParentReadMeter
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface BusLiveDocEvent {
    data class Data(val snapshot: BusLiveSnapshot?) : BusLiveDocEvent
    data class Failure(
        val isPermissionDenied: Boolean,
        val errorCode: BusErrorCode,
    ) : BusLiveDocEvent
}

interface BusLiveDocSource {
    fun listenDocument(
        orgId: String,
        busKey: String,
        onEvent: (BusLiveDocEvent) -> Unit,
    ): () -> Unit
}

class FirebaseBusLiveDocSource(
    private val context: Context?,
    private val readMeter: ParentReadMeter = ParentReadMeter.shared,
) : BusLiveDocSource {

    override fun listenDocument(
        orgId: String,
        busKey: String,
        onEvent: (BusLiveDocEvent) -> Unit,
    ): () -> Unit {
        val cleanOrg = orgId.trim()
        val cleanBus = busKey.trim()
        if (cleanOrg.isEmpty() || cleanBus.isEmpty()) {
            return {}
        }
        val hasApp = context?.let { ctx ->
            runCatching { FirebaseApp.getApps(ctx).isNotEmpty() }.getOrDefault(false)
        } ?: true
        if (!hasApp) {
            onEvent(BusLiveDocEvent.Failure(isPermissionDenied = false, errorCode = BusErrorCode.E_BUS_02))
            return {}
        }
        return runCatching<() -> Unit> {
            val db = ParentFirestoreProvider.getFirestore(context)
            val docRef = db.collection("organisations")
                .document(cleanOrg)
                .collection("busLive")
                .document(cleanBus)
            readMeter.onListenerAttached()
            val registration = docRef.addSnapshotListener { snap, error ->
                if (error != null) {
                    val denied = error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                    onEvent(
                        BusLiveDocEvent.Failure(
                            isPermissionDenied = denied,
                            errorCode = if (denied) BusErrorCode.E_BUS_01 else BusErrorCode.E_BUS_02,
                        ),
                    )
                    return@addSnapshotListener
                }
                val exists = snap != null && snap.exists()
                readMeter.onSnapshotReceived(if (exists) 1 else 0)
                if (snap == null || !snap.exists()) {
                    onEvent(BusLiveDocEvent.Data(null))
                } else {
                    val parsed = BusParsers.parseBusLive(
                        raw = snap.data.orEmpty(),
                        orgIdFallback = cleanOrg,
                        busKeyFallback = cleanBus,
                    )
                    onEvent(BusLiveDocEvent.Data(parsed))
                }
            }
            var unregisterHook: (() -> Unit)? = null
            var detached = false
            val detach: () -> Unit = {
                if (!detached) {
                    detached = true
                    unregisterHook?.invoke()
                    unregisterHook = null
                    runCatching { registration.remove() }
                    readMeter.onListenerDetached()
                }
            }
            unregisterHook = ActiveFirestoreListenerRegistry.register(detach)
            detach
        }.getOrElse {
            onEvent(BusLiveDocEvent.Failure(isPermissionDenied = false, errorCode = BusErrorCode.E_BUS_02))
            val noop: () -> Unit = {}
            noop
        }
    }
}

data class BusLiveReaderStatus(
    val snapshot: BusLiveSnapshot? = null,
    val listenerActive: Boolean = false,
    val permissionDenied: Boolean = false,
    val listenTimedOut: Boolean = false,
    val listenMinutesUsed: Int = 0,
    val lastErrorCode: BusErrorCode? = null,
)

/**
 * Single-document, read-only listener controller for `organisations/{orgId}/busLive/{busKey}`.
 * Enforces visibility/foreground/unlocked/flag/online gating and hard `bus_live_max_listen_minutes` auto-stop.
 */
class BusLiveReader(
    private val docSource: BusLiveDocSource,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val nowProvider: () -> Long = System::currentTimeMillis,
) {
    private val _status = MutableStateFlow(BusLiveReaderStatus())
    val status: StateFlow<BusLiveReaderStatus> = _status.asStateFlow()

    private var activeOrgId: String = ""
    private var activeBusKey: String = ""
    private var detachHandle: (() -> Unit)? = null
    private var timeoutJob: Job? = null
    private var meterJob: Job? = null
    private var listenStartedAtMs: Long = 0L
    private var accumulatedListenMs: Long = 0L
    private var userTimedOutDismissed: Boolean = false

    fun updateListenConditions(
        orgId: String,
        busKey: String,
        shouldListen: Boolean,
        maxListenDurationMs: Long,
    ) {
        val cleanOrg = orgId.trim()
        val cleanBus = busKey.trim()

        if (cleanOrg != activeOrgId || cleanBus != activeBusKey) {
            stopInternal(resetTimeoutFlag = true)
            activeOrgId = cleanOrg
            activeBusKey = cleanBus
            _status.value = BusLiveReaderStatus()
        }

        if (!shouldListen || cleanOrg.isEmpty() || cleanBus.isEmpty()) {
            stopInternal(resetTimeoutFlag = !shouldListen && !userTimedOutDismissed)
            return
        }

        if (userTimedOutDismissed) {
            return
        }

        if (detachHandle != null) {
            return
        }

        startListener(cleanOrg, cleanBus, maxListenDurationMs.coerceAtLeast(60_000L))
    }

    fun resumeAfterTimeout(
        orgId: String,
        busKey: String,
        maxListenDurationMs: Long,
    ) {
        userTimedOutDismissed = false
        val cleanOrg = orgId.trim()
        val cleanBus = busKey.trim()
        if (cleanOrg.isEmpty() || cleanBus.isEmpty()) return
        if (cleanOrg != activeOrgId || cleanBus != activeBusKey) {
            stopInternal(resetTimeoutFlag = true)
            activeOrgId = cleanOrg
            activeBusKey = cleanBus
        } else {
            stopInternal(resetTimeoutFlag = true)
        }
        startListener(cleanOrg, cleanBus, maxListenDurationMs.coerceAtLeast(60_000L))
    }

    fun stopListening() {
        stopInternal(resetTimeoutFlag = true)
    }

    private fun startListener(
        orgId: String,
        busKey: String,
        maxListenDurationMs: Long,
    ) {
        listenStartedAtMs = nowProvider()
        _status.value = _status.value.copy(
            listenerActive = true,
            listenTimedOut = false,
            lastErrorCode = null,
        )

        val handle = docSource.listenDocument(orgId, busKey) { event ->
            when (event) {
                is BusLiveDocEvent.Data -> {
                    _status.value = _status.value.copy(
                        snapshot = event.snapshot,
                        permissionDenied = false,
                        lastErrorCode = null,
                    )
                }
                is BusLiveDocEvent.Failure -> {
                    _status.value = _status.value.copy(
                        permissionDenied = event.isPermissionDenied,
                        lastErrorCode = event.errorCode,
                    )
                }
            }
        }
        detachHandle = handle

        timeoutJob?.cancel()
        timeoutJob = scope.launch {
            delay(maxListenDurationMs)
            if (isActive && detachHandle != null) {
                userTimedOutDismissed = true
                stopInternal(resetTimeoutFlag = false)
                _status.value = _status.value.copy(listenTimedOut = true)
            }
        }

        meterJob?.cancel()
        meterJob = scope.launch {
            while (isActive && detachHandle != null) {
                delay(30_000L)
                updateMinutesUsed()
            }
        }
    }

    private fun stopInternal(resetTimeoutFlag: Boolean) {
        timeoutJob?.cancel()
        timeoutJob = null
        meterJob?.cancel()
        meterJob = null
        if (detachHandle != null) {
            updateMinutesUsed()
            runCatching { detachHandle?.invoke() }
            detachHandle = null
        }
        if (resetTimeoutFlag) {
            userTimedOutDismissed = false
        }
        _status.value = _status.value.copy(
            listenerActive = false,
            listenTimedOut = if (resetTimeoutFlag) false else _status.value.listenTimedOut,
        )
    }

    private fun updateMinutesUsed() {
        if (listenStartedAtMs <= 0L) return
        val now = nowProvider()
        val delta = (now - listenStartedAtMs).coerceAtLeast(0L)
        accumulatedListenMs += delta
        listenStartedAtMs = now
        val mins = (accumulatedListenMs / 60_000L).toInt().coerceAtLeast(0)
        _status.value = _status.value.copy(listenMinutesUsed = mins)
    }
}
