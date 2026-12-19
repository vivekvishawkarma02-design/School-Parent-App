package com.example.parent.bus

import com.example.parent.diagnostics.MaskedErrorLogRegistry
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Strictly PII-free & coordinate-free diagnostics state for the Link Check screen and shareable logs.
 * NEVER holds driverUid, tripId, lat, lng, child names, or full document IDs.
 */
data class BusDiagnosticsSnapshot(
    val featureEnabled: Boolean = false,
    val childKeyTail: String = "----",
    val busKeyTail: String = "----",
    val liveStateName: String = BusLiveState.NotAvailable.diagnosticLabel,
    val updateAgeSec: Long? = null,
    val routeCacheOrigin: RouteCacheOrigin = RouteCacheOrigin.NONE,
    val routeCacheAgeSec: Long? = null,
    val activeShift: BusShift = BusShift.MORNING,
    val childStopResolved: Boolean = false,
    val listenerActive: Boolean = false,
    val listenMinutesUsed: Int = 0,
    val boardingStatus: BusBoardingStatus = BusBoardingStatus.WAITING,
    val errorCodes: Set<BusErrorCode> = emptySet(),
) {
    fun toShareableSummaryLine(): String {
        val updateAgeLabel = updateAgeSec?.let { "${it}s" } ?: "n/a"
        val cacheAgeLabel = routeCacheAgeSec?.let { "${it}s" } ?: "n/a"
        val errLabel = if (errorCodes.isEmpty()) {
            "None"
        } else {
            errorCodes.map { it.code }.sorted().joinToString(",")
        }
        return "BusFlag=$featureEnabled Child=*$childKeyTail Bus=*$busKeyTail " +
            "State=$liveStateName UpdAge=$updateAgeLabel RouteAge=$cacheAgeLabel " +
            "Shift=${activeShift.wireValue} StopResolved=$childStopResolved " +
            "Listener=$listenerActive(${listenMinutesUsed}m) Err=$errLabel"
    }

    companion object {
        fun tail4(raw: String?): String {
            val clean = raw?.trim().orEmpty()
            return when {
                clean.isEmpty() -> "----"
                clean.length <= 4 -> clean
                else -> clean.takeLast(4)
            }
        }
    }
}

object BusDiagnosticsStore {
    private val _snapshot = MutableStateFlow(BusDiagnosticsSnapshot())
    val snapshot: StateFlow<BusDiagnosticsSnapshot> = _snapshot.asStateFlow()

    fun update(transform: (BusDiagnosticsSnapshot) -> BusDiagnosticsSnapshot) {
        _snapshot.value = transform(_snapshot.value)
    }

    fun replace(newSnapshot: BusDiagnosticsSnapshot) {
        val previous = _snapshot.value
        _snapshot.value = newSnapshot
        val addedCodes = newSnapshot.errorCodes - previous.errorCodes
        if (addedCodes.isNotEmpty()) {
            val stateHint = newSnapshot.liveStateName.lowercase(Locale.US).replace('_', ' ')
            for (code in addedCodes.sortedBy { it.code }) {
                runCatching {
                    MaskedErrorLogRegistry.record(
                        errorCode = code.code,
                        areaTag = "bus",
                        rawHint = stateHint,
                    )
                }
            }
        }
    }

    fun reset() {
        _snapshot.value = BusDiagnosticsSnapshot()
    }
}
