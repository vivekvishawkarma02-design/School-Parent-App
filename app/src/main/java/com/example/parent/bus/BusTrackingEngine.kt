package com.example.parent.bus

import com.example.parent.model.TransportInfo
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.asin
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure domain logic for "Where is my child's bus":
 * - Shift resolution (MORNING < 12:00 IST, EVENING >= 12:00 IST)
 * - Child stop resolution (`stopId` -> `pickupOrder`/`dropOrder` -> case-insensitive `stopName`)
 * - Live state machine (`Waiting`, `Live`, `Stale`, `Ended`, `Denied`, `NotAvailable`)
 * - Polyline projection, Haversine distance, clamped speed ETA + intermediate dwell
 * - Boarding timeline & smooth marker interpolation helpers
 */
object BusTrackingEngine {

    val IST_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
    private val IST_TIME_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.US).withZone(IST_ZONE)
    private val IST_DATE_KEY_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd", Locale.US).withZone(IST_ZONE)

    const val FUTURE_SKEW_TOLERANCE_MS = 5 * 60_000L
    const val HARD_MAX_STALE_AGE_MS = 30 * 60_000L
    const val EARTH_RADIUS_METERS = 6_371_000.0
    const val MIN_SPEED_KMH = 8.0
    const val MAX_SPEED_KMH = 45.0
    const val DEFAULT_SPEED_KMH = 20.0
    const val RELIABLE_SPEED_THRESHOLD_KMH = 5.0
    const val DWELL_MINUTES_PER_STOP = 0.5
    const val MAX_ETA_MINUTES = 120
    const val AT_STOP_DISTANCE_METERS = 35.0
    const val STATUS_WINDOW_START_HOUR_IST = 5
    const val STATUS_WINDOW_END_HOUR_IST = 20

    fun todayDateKeyIst(nowMs: Long): String = IST_DATE_KEY_FORMATTER.format(Instant.ofEpochMilli(nowMs))

    fun formatIstHhMm(epochMs: Long): String = IST_TIME_FORMATTER.format(Instant.ofEpochMilli(epochMs))

    fun isWithinBoardingRefreshWindowIst(nowMs: Long): Boolean {
        val hour = Instant.ofEpochMilli(nowMs).atZone(IST_ZONE).hour
        return hour in STATUS_WINDOW_START_HOUR_IST until STATUS_WINDOW_END_HOUR_IST
    }

    fun pickDefaultShift(
        transport: TransportInfo?,
        nowMs: Long,
        liveSnapshot: BusLiveSnapshot? = null,
    ): BusShift {
        val declared = transport?.shift?.trim()?.uppercase(Locale.US).orEmpty()
        return when (declared) {
            "MORNING" -> BusShift.MORNING
            "EVENING" -> BusShift.EVENING
            "BOTH", "" -> {
                if (liveSnapshot != null &&
                    liveSnapshot.status == BusTripStatus.ACTIVE &&
                    (liveSnapshot.shift == BusShift.MORNING || liveSnapshot.shift == BusShift.EVENING)
                ) {
                    liveSnapshot.shift
                } else {
                    val istHour = Instant.ofEpochMilli(nowMs).atZone(IST_ZONE).hour
                    if (istHour < 12) BusShift.MORNING else BusShift.EVENING
                }
            }
            else -> {
                val istHour = Instant.ofEpochMilli(nowMs).atZone(IST_ZONE).hour
                if (istHour < 12) BusShift.MORNING else BusShift.EVENING
            }
        }
    }

    fun resolveChildStopIndex(
        stops: List<BusRouteStop>,
        transport: TransportInfo?,
        shift: BusShift,
    ): Int? {
        if (stops.isEmpty() || transport == null) return null

        val stopId = transport.stopId.trim()
        if (stopId.isNotEmpty()) {
            val byId = stops.indexOfFirst { it.stopId.equals(stopId, ignoreCase = true) }
            if (byId >= 0) return byId
        }

        val targetOrder = when (shift) {
            BusShift.EVENING -> transport.dropOrder ?: transport.pickupOrder
            BusShift.MORNING, BusShift.BOTH -> transport.pickupOrder ?: transport.dropOrder
        }
        if (targetOrder != null) {
            val byOrder = stops.indexOfFirst { it.order == targetOrder }
            if (byOrder >= 0) return byOrder
        }

        val targetName = transport.stopName.trim()
        if (targetName.isNotEmpty()) {
            val byName = stops.indexOfFirst { it.name.trim().equals(targetName, ignoreCase = true) }
            if (byName >= 0) return byName
        }

        return null
    }

    fun extractPolyline(stops: List<BusRouteStop>): List<BusLatLng> {
        val points = stops.mapNotNull { it.toLatLngOrNull() }
        return if (points.size >= 2) points else emptyList()
    }

    fun haversineMeters(a: BusLatLng, b: BusLatLng): Double {
        if (!a.lat.isFinite() || !a.lng.isFinite() || !b.lat.isFinite() || !b.lng.isFinite()) {
            return 0.0
        }
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLngRaw = b.lng - a.lng
        val wrappedLng = when {
            dLngRaw > 180.0 -> dLngRaw - 360.0
            dLngRaw < -180.0 -> dLngRaw + 360.0
            else -> dLngRaw
        }
        val dLng = Math.toRadians(wrappedLng)
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val h = sin(dLat / 2.0) * sin(dLat / 2.0) +
            cos(lat1) * cos(lat2) * sin(dLng / 2.0) * sin(dLng / 2.0)
        val clamped = h.coerceIn(0.0, 1.0)
        return 2.0 * EARTH_RADIUS_METERS * asin(sqrt(clamped))
    }

    /**
     * Projects a point onto a coordinate polyline and returns cumulative distance from start of
     * polyline to the closest projected point, plus total polyline length and distance from point to polyline.
     */
    internal data class PolylineProjection(
        val alongMeters: Double,
        val totalMeters: Double,
        val perpendicularMeters: Double,
        val closestPoint: BusLatLng,
    )

    internal fun projectOntoPolyline(point: BusLatLng, polyline: List<BusLatLng>): PolylineProjection? {
        if (polyline.size < 2) return null
        val cumulative = DoubleArray(polyline.size)
        for (i in 1 until polyline.size) {
            cumulative[i] = cumulative[i - 1] + haversineMeters(polyline[i - 1], polyline[i])
        }
        val totalMeters = cumulative.last()
        var bestDist = Double.POSITIVE_INFINITY
        var bestAlong = 0.0
        var bestClosest = polyline.first()

        for (i in 0 until polyline.size - 1) {
            val start = polyline[i]
            val end = polyline[i + 1]
            val segLen = cumulative[i + 1] - cumulative[i]
            val proj = projectPointToSegment(point, start, end)
            val distToProj = haversineMeters(point, proj.projectedPoint)
            if (distToProj < bestDist) {
                bestDist = distToProj
                bestAlong = cumulative[i] + segLen * proj.fraction
                bestClosest = proj.projectedPoint
            }
        }
        return PolylineProjection(
            alongMeters = bestAlong.coerceIn(0.0, totalMeters),
            totalMeters = totalMeters,
            perpendicularMeters = bestDist,
            closestPoint = bestClosest,
        )
    }

    private data class SegmentProjection(
        val fraction: Double,
        val projectedPoint: BusLatLng,
    )

    private fun projectPointToSegment(
        p: BusLatLng,
        a: BusLatLng,
        b: BusLatLng,
    ): SegmentProjection {
        val cosMid = cos(Math.toRadians(((a.lat + b.lat) * 0.5).coerceIn(-89.9, 89.9))).coerceAtLeast(0.05)
        val ax = wrapDeltaLng(a.lng, p.lng) * cosMid
        val ay = a.lat - p.lat
        val bx = wrapDeltaLng(b.lng, p.lng) * cosMid
        val by = b.lat - p.lat

        val abx = bx - ax
        val aby = by - ay
        val abLenSq = abx * abx + aby * aby
        if (abLenSq <= 1e-12) {
            return SegmentProjection(0.0, a)
        }
        // p is at origin (0,0), vector ap = (-ax, -ay)
        val dot = (-ax * abx) + (-ay * aby)
        val t = (dot / abLenSq).coerceIn(0.0, 1.0)
        val projLngDelta = wrapDeltaLng(b.lng, a.lng) * t
        val projLat = (a.lat + (b.lat - a.lat) * t).coerceIn(-90.0, 90.0)
        val projLng = normalizeLng(a.lng + projLngDelta)
        return SegmentProjection(t, BusLatLng(projLat, projLng))
    }

    fun computeEta(
        snapshot: BusLiveSnapshot?,
        stops: List<BusRouteStop>,
        childStopIdx: Int?,
        transport: TransportInfo?,
        shift: BusShift,
    ): BusEtaEstimate {
        val scheduledFallback = resolveScheduledStopTime(
            stops = stops,
            childStopIdx = childStopIdx,
            transport = transport,
            shift = shift,
        )
        val currentStopIdx = resolveCurrentStopIndex(snapshot, stops)
        val childIdx = childStopIdx?.takeIf { it in stops.indices }

        if (snapshot == null || snapshot.status == BusTripStatus.WAITING || snapshot.status == BusTripStatus.ENDED) {
            return BusEtaEstimate(
                minutes = null,
                arrivingNow = false,
                remainingDistanceMeters = null,
                scheduledFallbackTime = scheduledFallback,
                approximate = true,
                passedStopCount = (currentStopIdx ?: 0).coerceAtLeast(0),
                intermediateStopCount = 0,
            )
        }

        val atChildStopByTag = childIdx != null && snapshotMatchesStop(snapshot, stops[childIdx])
        if (atChildStopByTag) {
            return BusEtaEstimate(
                minutes = 0,
                arrivingNow = true,
                remainingDistanceMeters = 0.0,
                scheduledFallbackTime = scheduledFallback,
                approximate = true,
                passedStopCount = childIdx,
                intermediateStopCount = 0,
            )
        }

        val busPoint = snapshot.toLatLngOrNull()
        val childPoint = childIdx?.let { stops[it].toLatLngOrNull() }
        val polyline = extractPolyline(stops)

        var remainingMeters: Double? = null
        var intermediateStops = 0

        if (busPoint != null && childPoint != null) {
            if (polyline.size >= 2) {
                val busProj = projectOntoPolyline(busPoint, polyline)
                val childProj = projectOntoPolyline(childPoint, polyline)
                if (busProj != null && childProj != null) {
                    remainingMeters = max(0.0, childProj.alongMeters - busProj.alongMeters)
                }
            }
            if (remainingMeters == null) {
                remainingMeters = haversineMeters(busPoint, childPoint)
            }
        }

        if (childIdx != null && currentStopIdx != null) {
            intermediateStops = (childIdx - currentStopIdx - 1).coerceAtLeast(0)
        } else if (childIdx != null && busPoint != null) {
            val closestStopIdx = findNearestStopIndex(busPoint, stops)
            if (closestStopIdx != null) {
                intermediateStops = (childIdx - closestStopIdx - 1).coerceAtLeast(0)
            }
        }

        if (remainingMeters != null) {
            if (remainingMeters <= AT_STOP_DISTANCE_METERS) {
                return BusEtaEstimate(
                    minutes = 0,
                    arrivingNow = true,
                    remainingDistanceMeters = 0.0,
                    scheduledFallbackTime = scheduledFallback,
                    approximate = true,
                    passedStopCount = currentStopIdx ?: childIdx ?: 0,
                    intermediateStopCount = 0,
                )
            }

            val rawSpeedKmh = snapshot.speedMps?.takeIf { it.isFinite() }?.times(3.6)
            val effectiveSpeedKmh = if (rawSpeedKmh != null && rawSpeedKmh >= RELIABLE_SPEED_THRESHOLD_KMH) {
                rawSpeedKmh.coerceIn(MIN_SPEED_KMH, MAX_SPEED_KMH)
            } else {
                DEFAULT_SPEED_KMH
            }

            val travelMin = (remainingMeters / 1000.0) / effectiveSpeedKmh * 60.0
            val dwellMin = intermediateStops * DWELL_MINUTES_PER_STOP
            val totalMin = ceil(travelMin + dwellMin).toInt().coerceIn(0, MAX_ETA_MINUTES)
            return BusEtaEstimate(
                minutes = totalMin,
                arrivingNow = totalMin <= 1,
                remainingDistanceMeters = remainingMeters,
                scheduledFallbackTime = scheduledFallback,
                approximate = true,
                passedStopCount = currentStopIdx ?: 0,
                intermediateStopCount = intermediateStops,
            )
        }

        return BusEtaEstimate(
            minutes = null,
            arrivingNow = false,
            remainingDistanceMeters = null,
            scheduledFallbackTime = scheduledFallback,
            approximate = true,
            passedStopCount = currentStopIdx ?: 0,
            intermediateStopCount = intermediateStops,
        )
    }

    fun resolveLiveState(
        busLiveEnabledParent: Boolean,
        busKey: String,
        snapshot: BusLiveSnapshot?,
        stops: List<BusRouteStop>,
        childStopIdx: Int?,
        transport: TransportInfo?,
        shift: BusShift,
        config: ParentBusConfig,
        permissionDenied: Boolean,
        nowMs: Long,
        contractV11Enabled: Boolean = false,
    ): BusLiveState {
        if (!busLiveEnabledParent || busKey.isBlank()) {
            return BusLiveState.NotAvailable
        }
        if (permissionDenied) {
            return BusLiveState.Denied(BusErrorCode.E_BUS_01)
        }
        val scheduled = resolveScheduledStopTime(stops, childStopIdx, transport, shift)
        if (snapshot == null) {
            return BusLiveState.WaitingNotStarted(scheduledTime = scheduled, shift = shift)
        }

        val resolvedAgeMs = if (snapshot.updatedAtMs > 0L && nowMs >= snapshot.updatedAtMs) {
            nowMs - snapshot.updatedAtMs
        } else {
            0L
        }
        val ageMinutes = (resolvedAgeMs / 60_000L).toInt().coerceAtLeast(0)
        val futureSkew = snapshot.updatedAtMs > nowMs + FUTURE_SKEW_TOLERANCE_MS

        if (contractV11Enabled && snapshot.statusCode == BusLiveStatusCode.ENDED) {
            val endedMins = if (snapshot.updatedAtMs > 0L && !futureSkew) ageMinutes else null
            val sanitizedEnded = snapshot.copy(
                lat = null,
                lng = null,
                speedMps = null,
                headingDeg = null,
                accuracyM = null,
                statusNoteCode = null,
            )
            return BusLiveState.Ended(snapshot = sanitizedEnded, endedMinutesAgo = endedMins)
        }

        return when (snapshot.status) {
            BusTripStatus.ENDED -> {
                val endedMins = if (snapshot.updatedAtMs > 0L && !futureSkew) ageMinutes else null
                BusLiveState.Ended(snapshot = snapshot, endedMinutesAgo = endedMins)
            }
            BusTripStatus.WAITING -> {
                BusLiveState.WaitingNotStarted(scheduledTime = scheduled, shift = snapshot.shift)
            }
            BusTripStatus.ACTIVE -> {
                val eta = computeEta(
                    snapshot = snapshot,
                    stops = stops,
                    childStopIdx = childStopIdx,
                    transport = transport,
                    shift = shift,
                )
                val isStaleByThreshold = snapshot.updatedAtMs > 0L &&
                    !futureSkew &&
                    (resolvedAgeMs >= config.staleThresholdMs || resolvedAgeMs > HARD_MAX_STALE_AGE_MS)
                if (isStaleByThreshold) {
                    BusLiveState.Stale(
                        snapshot = snapshot,
                        eta = eta,
                        ageMinutes = ageMinutes,
                    )
                } else {
                    BusLiveState.Live(
                        snapshot = snapshot,
                        eta = eta,
                        ageMinutes = ageMinutes,
                        updatedAgoUnknown = futureSkew || snapshot.updatedAtMs <= 0L,
                    )
                }
            }
        }
    }

    fun buildStopTimeline(
        stops: List<BusRouteStop>,
        snapshot: BusLiveSnapshot?,
        childStopIdx: Int?,
    ): List<StopTimelineItem> {
        if (stops.isEmpty()) return emptyList()
        val currentIdx = resolveCurrentStopIndex(snapshot, stops)
        val isEnded = snapshot?.status == BusTripStatus.ENDED
        val isWaiting = snapshot == null || snapshot.status == BusTripStatus.WAITING

        return stops.mapIndexed { idx, stop ->
            val progress = when {
                isEnded -> StopProgressStatus.PASSED
                isWaiting || currentIdx == null -> StopProgressStatus.UPCOMING
                idx < currentIdx -> StopProgressStatus.PASSED
                idx == currentIdx -> StopProgressStatus.CURRENT
                else -> StopProgressStatus.UPCOMING
            }
            StopTimelineItem(
                stop = stop,
                displayNumber = idx + 1,
                status = progress,
                isChildStop = childStopIdx == idx,
            )
        }
    }

    fun buildBoardingTimeline(status: ChildBusStatus): List<BusBoardingMilestone> {
        val waitingDone = true
        val boardedDone = status.status == BusBoardingStatus.BOARDED || status.status == BusBoardingStatus.DROPPED
        val droppedDone = status.status == BusBoardingStatus.DROPPED
        val boardedTime = status.boardedAtMs?.takeIf { it > 0L }?.let { formatIstHhMm(it) } ?: ""
        val droppedTime = status.droppedAtMs?.takeIf { it > 0L }?.let { formatIstHhMm(it) } ?: ""
        return listOf(
            BusBoardingMilestone(
                labelHi = "प्रतीक्षा में",
                labelEn = "Waiting",
                timeIst = "",
                completed = waitingDone,
            ),
            BusBoardingMilestone(
                labelHi = "बस में बैठे",
                labelEn = "Boarded",
                timeIst = boardedTime,
                completed = boardedDone,
            ),
            BusBoardingMilestone(
                labelHi = "उतरे",
                labelEn = "Dropped",
                timeIst = droppedTime,
                completed = droppedDone,
            ),
        )
    }

    fun formatBoardingSummary(status: ChildBusStatus, isHindi: Boolean): String {
        return when (status.status) {
            BusBoardingStatus.WAITING -> if (isHindi) "प्रतीक्षा में" else "Waiting"
            BusBoardingStatus.BOARDED -> {
                val time = status.boardedAtMs?.takeIf { it > 0L }?.let { formatIstHhMm(it) }.orEmpty()
                if (isHindi) {
                    if (time.isNotEmpty()) "बस में बैठे $time" else "बस में बैठे"
                } else {
                    if (time.isNotEmpty()) "Boarded $time" else "Boarded"
                }
            }
            BusBoardingStatus.DROPPED -> {
                val time = status.droppedAtMs?.takeIf { it > 0L }?.let { formatIstHhMm(it) }.orEmpty()
                if (isHindi) {
                    if (time.isNotEmpty()) "उतरे $time" else "उतरे"
                } else {
                    if (time.isNotEmpty()) "Dropped $time" else "Dropped"
                }
            }
            BusBoardingStatus.ABSENT -> if (isHindi) "अनुपस्थित" else "Absent"
        }
    }

    fun formatEtaLabel(eta: BusEtaEstimate, isHindi: Boolean): String {
        return when {
            eta.arrivingNow -> if (isHindi) "अभी पहुँच रही है" else "Arriving now"
            eta.minutes != null -> {
                val approx = if (isHindi) "अनुमानित" else "approximate"
                if (isHindi) {
                    "लगभग ${eta.minutes} मिनट ($approx)"
                } else {
                    "About ${eta.minutes} min ($approx)"
                }
            }
            eta.scheduledFallbackTime.isNotBlank() -> {
                if (isHindi) {
                    "नियत समय ${eta.scheduledFallbackTime}"
                } else {
                    "Scheduled ${eta.scheduledFallbackTime}"
                }
            }
            else -> if (isHindi) "अनुमानित समय उपलब्ध नहीं" else "Approximate ETA unavailable"
        }
    }

    fun formatRemainingDistance(meters: Double?, isHindi: Boolean): String {
        if (meters == null || !meters.isFinite() || meters <= 0.0) return ""
        return if (meters >= 1000.0) {
            val km = meters / 1000.0
            if (isHindi) {
                String.format(Locale.US, "%.1f किमी शेष", km)
            } else {
                String.format(Locale.US, "%.1f km left", km)
            }
        } else {
            val rounded = ((meters / 10.0).toInt() * 10).coerceAtLeast(10)
            if (isHindi) "$rounded मी शेष" else "$rounded m left"
        }
    }

    fun formatUpdatedAgo(ageMinutes: Int, unknown: Boolean, isHindi: Boolean): String {
        if (unknown) {
            return if (isHindi) "अभी अपडेट हुआ" else "Updated just now"
        }
        val clamped = ageMinutes.coerceAtLeast(0)
        return when {
            clamped == 0 -> if (isHindi) "अभी अपडेट हुआ" else "Updated just now"
            clamped == 1 -> if (isHindi) "1 मिनट पहले अपडेट" else "Updated 1 min ago"
            else -> if (isHindi) "$clamped मिनट पहले अपडेट" else "Updated $clamped min ago"
        }
    }

    fun interpolateLatLng(from: BusLatLng, to: BusLatLng, fraction: Float): BusLatLng {
        val f = fraction.coerceIn(0f, 1f).toDouble()
        val lat = (from.lat + (to.lat - from.lat) * f).coerceIn(-90.0, 90.0)
        val dLng = wrapDeltaLng(to.lng, from.lng)
        val lng = normalizeLng(from.lng + dLng * f)
        return BusLatLng(lat, lng)
    }

    fun interpolateHeadingDeg(fromDeg: Float, toDeg: Float, fraction: Float): Float {
        val f = fraction.coerceIn(0f, 1f)
        val start = ((fromDeg % 360f) + 360f) % 360f
        val end = ((toDeg % 360f) + 360f) % 360f
        var delta = end - start
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return ((start + delta * f) % 360f + 360f) % 360f
    }

    internal fun resolveCurrentStopIndex(
        snapshot: BusLiveSnapshot?,
        stops: List<BusRouteStop>,
    ): Int? {
        if (snapshot == null || stops.isEmpty()) return null
        val stopId = snapshot.atStopId.trim()
        if (stopId.isNotEmpty()) {
            val idx = stops.indexOfFirst { it.stopId.equals(stopId, ignoreCase = true) }
            if (idx >= 0) return idx
        }
        val stopOrder = snapshot.atStopOrder
        if (stopOrder != null) {
            val idx = stops.indexOfFirst { it.order == stopOrder }
            if (idx >= 0) return idx
        }
        val stopName = snapshot.atStopName.trim()
        if (stopName.isNotEmpty()) {
            val idx = stops.indexOfFirst { it.name.trim().equals(stopName, ignoreCase = true) }
            if (idx >= 0) return idx
        }
        val busPt = snapshot.toLatLngOrNull()
        if (busPt != null) {
            return findNearestStopIndex(busPt, stops)
        }
        return null
    }

    private fun snapshotMatchesStop(snapshot: BusLiveSnapshot, stop: BusRouteStop): Boolean {
        val snapStopId = snapshot.atStopId.trim()
        if (snapStopId.isNotEmpty() && stop.stopId.isNotEmpty() &&
            snapStopId.equals(stop.stopId, ignoreCase = true)
        ) {
            return true
        }
        val snapOrder = snapshot.atStopOrder
        if (snapOrder != null && snapOrder == stop.order) {
            return true
        }
        val snapName = snapshot.atStopName.trim()
        if (snapName.isNotEmpty() && snapName.equals(stop.name.trim(), ignoreCase = true)) {
            return true
        }
        return false
    }

    private fun findNearestStopIndex(point: BusLatLng, stops: List<BusRouteStop>): Int? {
        var bestIdx: Int? = null
        var bestDist = Double.POSITIVE_INFINITY
        stops.forEachIndexed { idx, stop ->
            val stopPt = stop.toLatLngOrNull() ?: return@forEachIndexed
            val d = haversineMeters(point, stopPt)
            if (d < bestDist) {
                bestDist = d
                bestIdx = idx
            }
        }
        return bestIdx
    }

    fun resolveScheduledStopTime(
        stops: List<BusRouteStop>,
        childStopIdx: Int?,
        transport: TransportInfo?,
        shift: BusShift,
    ): String {
        val fromStop = childStopIdx?.let { stops.getOrNull(it)?.scheduledTime }?.trim().orEmpty()
        if (fromStop.isNotEmpty()) return fromStop
        return when (shift) {
            BusShift.EVENING -> transport?.dropTime?.trim().orEmpty()
                .ifBlank { transport?.pickupTime?.trim().orEmpty() }
            BusShift.MORNING, BusShift.BOTH -> transport?.pickupTime?.trim().orEmpty()
                .ifBlank { transport?.dropTime?.trim().orEmpty() }
        }
    }

    private fun wrapDeltaLng(targetLng: Double, baseLng: Double): Double {
        val delta = targetLng - baseLng
        return when {
            delta > 180.0 -> delta - 360.0
            delta < -180.0 -> delta + 360.0
            else -> delta
        }
    }

    private fun normalizeLng(lng: Double): Double {
        var wrapped = lng % 360.0
        if (wrapped > 180.0) wrapped -= 360.0
        if (wrapped < -180.0) wrapped += 360.0
        return wrapped.coerceIn(-180.0, 180.0)
    }
}
