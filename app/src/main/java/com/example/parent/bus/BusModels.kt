package com.example.parent.bus

enum class BusShift(val wireValue: String) {
    MORNING("MORNING"),
    EVENING("EVENING"),
    BOTH("BOTH"),
}

enum class BusTripStatus(val wireValue: String) {
    WAITING("WAITING"),
    ACTIVE("ACTIVE"),
    ENDED("ENDED"),
}

enum class BusBoardingStatus(val wireValue: String) {
    WAITING("WAITING"),
    BOARDED("BOARDED"),
    DROPPED("DROPPED"),
    ABSENT("ABSENT"),
}

/**
 * Optional operational status code from `busLive/{busKey}.statusCode` (Bus Contract v1.1).
 * Unknown future values parse to `null` and must never crash or be rendered raw.
 */
enum class BusLiveStatusCode(val wireValue: String) {
    RUNNING("RUNNING"),
    DELAYED("DELAYED"),
    BREAKDOWN("BREAKDOWN"),
    ARRIVED("ARRIVED"),
    ENDED("ENDED"),
}

/**
 * Optional reason code paired with `statusCode` while running (Bus Contract v1.1).
 * Unknown future values parse to `null` and must never be rendered raw.
 */
enum class BusLiveStatusNoteCode(val wireValue: String) {
    TRAFFIC("TRAFFIC"),
    TYRE("TYRE"),
    ENGINE("ENGINE"),
    OTHER("OTHER"),
}

enum class StopProgressStatus {
    PASSED,
    CURRENT,
    UPCOMING,
}

enum class BusErrorCode(val code: String) {
    E_BUS_01("E-BUS-01"),
    E_BUS_02("E-BUS-02"),
    E_BUS_03("E-BUS-03"),
    E_BUS_04("E-BUS-04"),
}

enum class RouteCacheOrigin {
    NONE,
    LIVE_FRESH,
    CACHED_FRESH,
    CACHED_OFFLINE_SAVED,
}

data class BusLatLng(
    val lat: Double,
    val lng: Double,
)

data class BusRouteStop(
    val order: Int,
    val stopId: String,
    val name: String,
    val scheduledTime: String,
    val lat: Double? = null,
    val lng: Double? = null,
) {
    val hasCoordinates: Boolean
        get() = lat != null && lng != null &&
            lat.isFinite() && lng.isFinite() &&
            lat in -90.0..90.0 && lng in -180.0..180.0

    fun toLatLngOrNull(): BusLatLng? {
        val latValue = lat ?: return null
        val lngValue = lng ?: return null
        return if (hasCoordinates) BusLatLng(latValue, lngValue) else null
    }
}

data class BusRoute(
    val schemaVersion: Int = 1,
    val orgId: String,
    val busKey: String,
    val busName: String,
    val busNumber: String,
    val shifts: List<BusShift> = listOf(BusShift.MORNING, BusShift.EVENING),
    val morningStops: List<BusRouteStop> = emptyList(),
    val eveningStops: List<BusRouteStop> = emptyList(),
    val updatedAtMs: Long = 0L,
) {
    fun stopsForShift(shift: BusShift): List<BusRouteStop> {
        return when (shift) {
            BusShift.EVENING -> if (eveningStops.isNotEmpty()) eveningStops else morningStops
            BusShift.MORNING, BusShift.BOTH -> if (morningStops.isNotEmpty()) morningStops else eveningStops
        }
    }
}

/**
 * Live telemetry snapshot parsed from `organisations/{orgId}/busLive/{busKey}`.
 * Privacy rule: driver/helper/trip/marker identifiers are stripped on parse and MUST NEVER exist in this model.
 */
data class BusLiveSnapshot(
    val schemaVersion: Int = 1,
    val orgId: String,
    val busKey: String,
    val status: BusTripStatus,
    val shift: BusShift,
    val lat: Double? = null,
    val lng: Double? = null,
    val speedMps: Double? = null,
    val headingDeg: Double? = null,
    val accuracyM: Double? = null,
    val atStopOrder: Int? = null,
    val atStopId: String = "",
    val atStopName: String = "",
    val updatedAtMs: Long = 0L,
    val statusCode: BusLiveStatusCode? = null,
    val statusNoteCode: BusLiveStatusNoteCode? = null,
) {
    val hasCoordinates: Boolean
        get() = lat != null && lng != null &&
            lat.isFinite() && lng.isFinite() &&
            lat in -90.0..90.0 && lng in -180.0..180.0

    fun toLatLngOrNull(): BusLatLng? {
        val latValue = lat ?: return null
        val lngValue = lng ?: return null
        return if (hasCoordinates) BusLatLng(latValue, lngValue) else null
    }
}

data class ChildBusStatus(
    val dateKeyIst: String,
    val status: BusBoardingStatus = BusBoardingStatus.WAITING,
    val boardedAtMs: Long? = null,
    val droppedAtMs: Long? = null,
    val shift: BusShift? = null,
    val stopName: String = "",
    val updatedAtMs: Long = 0L,
    val boardedStopOrder: Int? = null,
    val droppedStopOrder: Int? = null,
)

data class BusEtaEstimate(
    val minutes: Int? = null,
    val arrivingNow: Boolean = false,
    val remainingDistanceMeters: Double? = null,
    val scheduledFallbackTime: String = "",
    val approximate: Boolean = true,
    val passedStopCount: Int = 0,
    val intermediateStopCount: Int = 0,
)

sealed interface BusLiveState {
    data object NotAvailable : BusLiveState

    data class WaitingNotStarted(
        val scheduledTime: String = "",
        val shift: BusShift = BusShift.MORNING,
    ) : BusLiveState

    data class Live(
        val snapshot: BusLiveSnapshot,
        val eta: BusEtaEstimate,
        val ageMinutes: Int,
        val updatedAgoUnknown: Boolean = false,
    ) : BusLiveState

    data class Stale(
        val snapshot: BusLiveSnapshot,
        val eta: BusEtaEstimate,
        val ageMinutes: Int,
    ) : BusLiveState

    data class Ended(
        val snapshot: BusLiveSnapshot,
        val endedMinutesAgo: Int? = null,
    ) : BusLiveState

    data class Denied(
        val errorCode: BusErrorCode = BusErrorCode.E_BUS_01,
    ) : BusLiveState

    val diagnosticLabel: String
        get() = when (this) {
            NotAvailable -> "NotAvailable"
            is WaitingNotStarted -> "Waiting"
            is Live -> "Live"
            is Stale -> "Stale"
            is Ended -> "Ended"
            is Denied -> "Denied"
        }
}

data class StopTimelineItem(
    val stop: BusRouteStop,
    val displayNumber: Int,
    val status: StopProgressStatus,
    val isChildStop: Boolean,
)

data class BusBoardingMilestone(
    val labelHi: String,
    val labelEn: String,
    val timeIst: String,
    val completed: Boolean,
)
