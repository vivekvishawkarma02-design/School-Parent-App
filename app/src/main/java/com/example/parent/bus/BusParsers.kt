package com.example.parent.bus

import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.util.Date
import java.util.Locale

/**
 * Tolerant parsers for Firestore bus documents (`busLive`, `busRoutes`, `childBusStatus`) and
 * cached JSON payloads. Strips `driverUid` and `tripId` immediately before reading fields so
 * driver/trip identifiers never enter memory models, logs, diagnostics, or UI.
 */
object BusParsers {

    const val MAX_ROUTE_STOPS = 40
    const val MAX_ROUTE_SHIFTS = 2
    private val SENSITIVE_STRIPPED_KEYS = setOf(
        "driverUid",
        "driverName",
        "driverPhone",
        "helperUid",
        "helperName",
        "helperPhone",
        "conductorName",
        "conductorPhone",
        "driverLicenceNo",
        "licenceNo",
        "licenseNo",
        "ownerContractorName",
        "ownerContractorPhone",
        "mobile",
        "phone",
        "secondMobile",
        "guardianPhone",
        "guardianMobile",
        "guardianName",
        "fatherName",
        "motherName",
        "address",
        "aadhaar",
        "aadhaarLast4",
        "pan",
        "documentNumber",
        "contactPhone",
        "guardianUids",
        "markedBy",
        "markedByUid",
        "markedByName",
        "tripId",
    )

    fun parseBusLive(
        raw: Map<String, Any?>,
        orgIdFallback: String = "",
        busKeyFallback: String = "",
    ): BusLiveSnapshot? {
        if (raw.isEmpty()) return null
        val sanitized = stripSensitiveKeys(raw)
        val schemaVersion = asIntOrNull(sanitized["schemaVersion"]) ?: 1
        if (schemaVersion <= 0) return null

        val orgId = asCleanString(sanitized["orgId"]).ifBlank { orgIdFallback.trim() }
        val busKey = asCleanString(sanitized["busKey"]).ifBlank { busKeyFallback.trim() }

        val rawStatus = asCleanString(sanitized["status"]).uppercase(Locale.US)
        val status = when (rawStatus) {
            "ACTIVE", "LIVE", "RUNNING", "STARTED", "IN_TRANSIT" -> BusTripStatus.ACTIVE
            "ENDED", "COMPLETED", "FINISHED", "STOPPED" -> BusTripStatus.ENDED
            "WAITING", "NOT_STARTED", "IDLE", "" -> BusTripStatus.WAITING
            else -> BusTripStatus.WAITING
        }

        val shift = parseShift(sanitized["shift"]) ?: BusShift.MORNING
        val updatedAtMs = (asEpochMsOrNull(sanitized["updatedAtMs"])
            ?: asEpochMsOrNull(sanitized["updatedAt"])
            ?: 0L).coerceAtLeast(0L)

        // When trip has ended, never retain or expose coordinates or kinematics.
        val (lat, lng) = if (status == BusTripStatus.ENDED) {
            null to null
        } else {
            parseCoordPair(sanitized["lat"], sanitized["lng"])
        }

        val speedMps = if (status == BusTripStatus.ENDED) {
            null
        } else {
            asFiniteDoubleOrNull(sanitized["speedMps"])?.takeIf { it >= 0.0 && it <= 80.0 }
                ?: asFiniteDoubleOrNull(sanitized["speedKmh"])?.takeIf { it in 0.0..150.0 }?.let { it / 3.6 }
        }
        val headingDeg = if (status == BusTripStatus.ENDED) {
            null
        } else {
            asFiniteDoubleOrNull(sanitized["headingDeg"])?.let { normalizeDegrees(it) }
        }
        val accuracyM = if (status == BusTripStatus.ENDED) {
            null
        } else {
            asFiniteDoubleOrNull(sanitized["accuracyM"])?.takeIf { it >= 0.0 && it <= 5_000.0 }
        }

        val explicitAtStopOrder = asIntOrNull(sanitized["atStopOrder"])?.takeIf { it in 0..200 }
        val atStopFlag = (sanitized["atStop"] as? Boolean) == true
        val atStopOrder = if (status == BusTripStatus.ENDED) {
            null
        } else {
            explicitAtStopOrder
                ?: if (atStopFlag) {
                    asIntOrNull(sanitized["nextStopOrder"])?.takeIf { it in 0..200 }
                } else {
                    null
                }
        }
        val atStopId = asCleanString(sanitized["atStopId"])
        val atStopName = asCleanString(sanitized["atStopName"])
        val statusCode = parseBusLiveStatusCode(sanitized["statusCode"])
        val statusNoteCode = if (status == BusTripStatus.ENDED || statusCode == BusLiveStatusCode.ENDED) {
            null
        } else {
            parseBusLiveStatusNoteCode(sanitized["statusNoteCode"])
        }

        return BusLiveSnapshot(
            schemaVersion = schemaVersion,
            orgId = orgId,
            busKey = busKey,
            status = status,
            shift = shift,
            lat = lat,
            lng = lng,
            speedMps = speedMps,
            headingDeg = headingDeg,
            accuracyM = accuracyM,
            atStopOrder = atStopOrder,
            atStopId = atStopId,
            atStopName = atStopName,
            updatedAtMs = updatedAtMs,
            statusCode = statusCode,
            statusNoteCode = statusNoteCode,
        )
    }

    fun parseBusLiveJson(
        jsonString: String,
        orgIdFallback: String = "",
        busKeyFallback: String = "",
    ): BusLiveSnapshot? {
        val obj = runCatching { JSONObject(jsonString) }.getOrNull() ?: return null
        return parseBusLive(jsonObjectToMap(obj), orgIdFallback, busKeyFallback)
    }

    fun parseBusRoute(
        raw: Map<String, Any?>,
        orgIdFallback: String = "",
        busKeyFallback: String = "",
    ): BusRoute? {
        if (raw.isEmpty()) return null
        val sanitized = stripSensitiveKeys(raw)
        val schemaVersion = asIntOrNull(sanitized["schemaVersion"]) ?: 1
        if (schemaVersion <= 0) return null

        val orgId = asCleanString(sanitized["orgId"]).ifBlank { orgIdFallback.trim() }
        val busKey = asCleanString(sanitized["busKey"]).ifBlank { busKeyFallback.trim() }
        val busName = asCleanString(sanitized["busName"])
            .ifBlank { asCleanString(sanitized["routeName"]) }
        val busNumber = asCleanString(sanitized["busNumber"])
            .ifBlank { asCleanString(sanitized["vehicleNo"]) }
            .ifBlank { asCleanString(sanitized["busNo"]) }
        val updatedAtMs = (asEpochMsOrNull(sanitized["updatedAtMs"])
            ?: asEpochMsOrNull(sanitized["updatedAt"])
            ?: 0L).coerceAtLeast(0L)

        val shifts = parseRouteShifts(sanitized["shifts"] ?: sanitized["shift"])
        val shiftStops = parseShiftStopsFromM17Shifts(sanitized["shifts"])

        val defaultStops = parseRouteStopsList(sanitized["stops"], preferDropTime = false)
        val stopsByShift = asAnyMap(sanitized["stopsByShift"])
        val rawMorningStops = parseRouteStopsList(
            sanitized["morningStops"] ?: stopsByShift["MORNING"],
            preferDropTime = false,
        ).ifEmpty { shiftStops[BusShift.MORNING].orEmpty() }
        val rawEveningStops = parseRouteStopsList(
            sanitized["eveningStops"] ?: stopsByShift["EVENING"],
            preferDropTime = true,
        ).ifEmpty { shiftStops[BusShift.EVENING].orEmpty() }

        val morningStops = if (rawMorningStops.isNotEmpty()) rawMorningStops else defaultStops
        val eveningStops = if (rawEveningStops.isNotEmpty()) {
            rawEveningStops
        } else {
            val defaultDrop = parseRouteStopsList(sanitized["stops"], preferDropTime = true)
            if (defaultDrop.isNotEmpty()) defaultDrop else morningStops
        }

        if (morningStops.isEmpty() && eveningStops.isEmpty() && busName.isBlank() && busNumber.isBlank()) {
            return null
        }

        return BusRoute(
            schemaVersion = schemaVersion,
            orgId = orgId,
            busKey = busKey,
            busName = busName,
            busNumber = busNumber,
            shifts = shifts,
            morningStops = morningStops,
            eveningStops = eveningStops,
            updatedAtMs = updatedAtMs,
        )
    }

    fun parseBusRouteJson(
        jsonString: String,
        orgIdFallback: String = "",
        busKeyFallback: String = "",
    ): BusRoute? {
        val obj = runCatching { JSONObject(jsonString) }.getOrNull() ?: return null
        return parseBusRoute(jsonObjectToMap(obj), orgIdFallback, busKeyFallback)
    }

    fun encodeBusRouteJson(route: BusRoute): String {
        val obj = JSONObject()
        obj.put("schemaVersion", route.schemaVersion)
        obj.put("orgId", route.orgId)
        obj.put("busKey", route.busKey)
        obj.put("busName", route.busName)
        obj.put("busNumber", route.busNumber)
        obj.put("updatedAtMs", route.updatedAtMs)
        val shiftArr = JSONArray()
        route.shifts.take(MAX_ROUTE_SHIFTS).forEach { shiftArr.put(it.wireValue) }
        obj.put("shifts", shiftArr)
        obj.put("morningStops", encodeStopsArray(route.morningStops))
        obj.put("eveningStops", encodeStopsArray(route.eveningStops))
        return obj.toString()
    }

    fun parseChildBusStatus(
        raw: Map<String, Any?>?,
        dateKeyFallback: String = "",
    ): ChildBusStatus {
        val cleanDateFallback = dateKeyFallback.trim()
        if (raw.isNullOrEmpty()) {
            return ChildBusStatus(
                dateKeyIst = cleanDateFallback,
                status = BusBoardingStatus.WAITING,
            )
        }
        val sanitized = stripSensitiveKeys(raw)
        val rawStatus = asCleanString(sanitized["status"]).uppercase(Locale.US)
        val boardedAtMs = asEpochMsOrNull(sanitized["boardedAtMs"])
            ?: asEpochMsOrNull(sanitized["boardedAt"])
        val droppedAtMs = asEpochMsOrNull(sanitized["droppedAtMs"])
            ?: asEpochMsOrNull(sanitized["droppedAt"])
        val status = when (rawStatus) {
            "DROPPED", "ALIGHTED" -> BusBoardingStatus.DROPPED
            "BOARDED", "PICKED_UP" -> BusBoardingStatus.BOARDED
            "ABSENT", "NOT_COMING", "SKIPPED" -> BusBoardingStatus.ABSENT
            "WAITING", "NOT_BOARDED", "" -> when {
                droppedAtMs != null && droppedAtMs > 0L -> BusBoardingStatus.DROPPED
                boardedAtMs != null && boardedAtMs > 0L -> BusBoardingStatus.BOARDED
                else -> BusBoardingStatus.WAITING
            }
            else -> BusBoardingStatus.WAITING
        }
        val dateKey = asCleanString(sanitized["dateKey"])
            .ifBlank { asCleanString(sanitized["date"]) }
            .ifBlank { cleanDateFallback }
        val boardedStopOrder = asIntOrNull(sanitized["boardedStopOrder"])?.takeIf { it in 0..200 }
        val droppedStopOrder = asIntOrNull(sanitized["droppedStopOrder"])?.takeIf { it in 0..200 }
        return ChildBusStatus(
            dateKeyIst = dateKey,
            status = status,
            boardedAtMs = boardedAtMs?.takeIf { it > 0L },
            droppedAtMs = droppedAtMs?.takeIf { it > 0L },
            shift = parseShift(sanitized["shift"]),
            stopName = asCleanString(sanitized["stopName"]).ifBlank { asCleanString(sanitized["stop"]) },
            updatedAtMs = (asEpochMsOrNull(sanitized["updatedAtMs"]) ?: 0L).coerceAtLeast(0L),
            boardedStopOrder = boardedStopOrder,
            droppedStopOrder = droppedStopOrder,
        )
    }

    fun parseChildBusStatusJson(
        jsonString: String,
        dateKeyFallback: String = "",
    ): ChildBusStatus {
        val obj = runCatching { JSONObject(jsonString) }.getOrNull() ?: return parseChildBusStatus(
            raw = null,
            dateKeyFallback = dateKeyFallback,
        )
        return parseChildBusStatus(jsonObjectToMap(obj), dateKeyFallback)
    }

    fun parseBusLiveStatusCode(raw: Any?): BusLiveStatusCode? {
        val text = (raw as? String)?.trim()?.uppercase(Locale.US) ?: return null
        return when (text) {
            "RUNNING" -> BusLiveStatusCode.RUNNING
            "DELAYED" -> BusLiveStatusCode.DELAYED
            "BREAKDOWN" -> BusLiveStatusCode.BREAKDOWN
            "ARRIVED" -> BusLiveStatusCode.ARRIVED
            "ENDED" -> BusLiveStatusCode.ENDED
            else -> null
        }
    }

    fun parseBusLiveStatusNoteCode(raw: Any?): BusLiveStatusNoteCode? {
        val text = (raw as? String)?.trim()?.uppercase(Locale.US) ?: return null
        return when (text) {
            "TRAFFIC" -> BusLiveStatusNoteCode.TRAFFIC
            "TYRE" -> BusLiveStatusNoteCode.TYRE
            "ENGINE" -> BusLiveStatusNoteCode.ENGINE
            "OTHER" -> BusLiveStatusNoteCode.OTHER
            else -> null
        }
    }

    internal fun parseShift(raw: Any?): BusShift? {
        return when (asCleanString(raw).uppercase(Locale.US)) {
            "MORNING", "AM", "PICKUP" -> BusShift.MORNING
            "EVENING", "PM", "DROP", "AFTERNOON" -> BusShift.EVENING
            "BOTH" -> BusShift.BOTH
            else -> null
        }
    }

    internal fun parseRouteShifts(raw: Any?): List<BusShift> {
        val out = LinkedHashSet<BusShift>(MAX_ROUTE_SHIFTS)
        when (raw) {
            is List<*> -> {
                for (entry in raw) {
                    val shiftCandidate = if (entry is Map<*, *>) entry["shift"] else entry
                    val shift = parseShift(shiftCandidate) ?: continue
                    if (shift == BusShift.BOTH) {
                        out += BusShift.MORNING
                        if (out.size < MAX_ROUTE_SHIFTS) out += BusShift.EVENING
                    } else {
                        out += shift
                    }
                    if (out.size >= MAX_ROUTE_SHIFTS) break
                }
            }
            else -> {
                val single = parseShift(raw)
                if (single == BusShift.BOTH) {
                    out += BusShift.MORNING
                    out += BusShift.EVENING
                } else if (single != null) {
                    out += single
                }
            }
        }
        return if (out.isEmpty()) listOf(BusShift.MORNING, BusShift.EVENING) else out.toList()
    }

    private fun parseShiftStopsFromM17Shifts(raw: Any?): Map<BusShift, List<BusRouteStop>> {
        val list = raw as? List<*> ?: return emptyMap()
        val out = LinkedHashMap<BusShift, List<BusRouteStop>>(MAX_ROUTE_SHIFTS)
        for (entry in list) {
            val map = asAnyMap(entry)
            if (map.isEmpty()) continue
            val shift = parseShift(map["shift"]) ?: continue
            val rawStops = map["stops"] ?: continue
            when (shift) {
                BusShift.MORNING -> if (!out.containsKey(BusShift.MORNING)) {
                    val stops = parseRouteStopsList(rawStops, preferDropTime = false)
                    if (stops.isNotEmpty()) out[BusShift.MORNING] = stops
                }
                BusShift.EVENING -> if (!out.containsKey(BusShift.EVENING)) {
                    val stops = parseRouteStopsList(rawStops, preferDropTime = true)
                    if (stops.isNotEmpty()) out[BusShift.EVENING] = stops
                }
                BusShift.BOTH -> {
                    if (!out.containsKey(BusShift.MORNING)) {
                        val mStops = parseRouteStopsList(rawStops, preferDropTime = false)
                        if (mStops.isNotEmpty()) out[BusShift.MORNING] = mStops
                    }
                    if (!out.containsKey(BusShift.EVENING)) {
                        val eStops = parseRouteStopsList(rawStops, preferDropTime = true)
                        if (eStops.isNotEmpty()) out[BusShift.EVENING] = eStops
                    }
                }
            }
        }
        return out
    }

    internal fun parseRouteStopsList(raw: Any?, preferDropTime: Boolean): List<BusRouteStop> {
        val list = raw as? List<*> ?: return emptyList()
        val parsed = ArrayList<BusRouteStop>(minOf(list.size, MAX_ROUTE_STOPS))
        for ((idx, entry) in list.withIndex()) {
            if (parsed.size >= MAX_ROUTE_STOPS) break
            val stopMap = asAnyMap(entry)
            if (stopMap.isEmpty()) continue
            val name = asCleanString(stopMap["name"])
                .ifBlank { asCleanString(stopMap["stopName"]) }
                .ifBlank { asCleanString(stopMap["title"]) }
            val stopId = asCleanString(stopMap["stopId"])
                .ifBlank { asCleanString(stopMap["id"]) }
            if (name.isBlank() && stopId.isBlank()) continue

            val order = asIntOrNull(stopMap["order"])
                ?.takeIf { it in 0..200 }
                ?: asIntOrNull(stopMap["stopOrder"])?.takeIf { it in 0..200 }
                ?: (idx + 1)

            val scheduledTime = if (preferDropTime) {
                asCleanString(stopMap["dropTime"])
                    .ifBlank { asCleanString(stopMap["eveningTime"]) }
                    .ifBlank { asCleanString(stopMap["timeLabel"]) }
                    .ifBlank { asCleanString(stopMap["scheduledTime"]) }
                    .ifBlank { asCleanString(stopMap["time"]) }
            } else {
                asCleanString(stopMap["pickupTime"])
                    .ifBlank { asCleanString(stopMap["morningTime"]) }
                    .ifBlank { asCleanString(stopMap["timeLabel"]) }
                    .ifBlank { asCleanString(stopMap["scheduledTime"]) }
                    .ifBlank { asCleanString(stopMap["time"]) }
            }

            val (lat, lng) = parseCoordPair(stopMap["lat"], stopMap["lng"])
            parsed += BusRouteStop(
                order = order,
                stopId = stopId,
                name = name.ifBlank { "Stop $order" },
                scheduledTime = scheduledTime,
                lat = lat,
                lng = lng,
            )
        }
        return parsed.sortedBy { it.order }
    }

    private fun encodeStopsArray(stops: List<BusRouteStop>): JSONArray {
        val arr = JSONArray()
        for (stop in stops.take(MAX_ROUTE_STOPS)) {
            val item = JSONObject()
            item.put("order", stop.order)
            item.put("stopId", stop.stopId)
            item.put("name", stop.name)
            item.put("scheduledTime", stop.scheduledTime)
            if (stop.hasCoordinates) {
                item.put("lat", stop.lat)
                item.put("lng", stop.lng)
            }
            arr.put(item)
        }
        return arr
    }

    internal fun parseCoordPair(rawLat: Any?, rawLng: Any?): Pair<Double?, Double?> {
        val lat = asFiniteDoubleOrNull(rawLat) ?: return null to null
        val lng = asFiniteDoubleOrNull(rawLng) ?: return null to null
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) {
            return null to null
        }
        return lat to lng
    }

    internal fun stripSensitiveKeys(raw: Map<String, Any?>): Map<String, Any?> {
        val cleaned = LinkedHashMap<String, Any?>(raw.size)
        for ((k, v) in raw) {
            if (k !in SENSITIVE_STRIPPED_KEYS) {
                cleaned[k] = sanitizeNestedValue(v)
            }
        }
        return cleaned
    }

    private fun sanitizeNestedValue(value: Any?, depth: Int = 0): Any? {
        if (depth >= 8) return value
        return when (value) {
            is Map<*, *> -> {
                val out = LinkedHashMap<Any?, Any?>(value.size)
                for ((k, v) in value) {
                    if (k is String && k in SENSITIVE_STRIPPED_KEYS) continue
                    out[k] = sanitizeNestedValue(v, depth + 1)
                }
                out
            }
            is List<*> -> value.map { sanitizeNestedValue(it, depth + 1) }
            else -> value
        }
    }

    private fun jsonObjectToMap(obj: JSONObject): Map<String, Any?> {
        val map = LinkedHashMap<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key in SENSITIVE_STRIPPED_KEYS) continue
            val value: Any? = obj.opt(key)
            map[key] = when {
                value == null || value === JSONObject.NULL -> null
                value is JSONObject -> jsonObjectToMap(value)
                value is JSONArray -> jsonArrayToList(value)
                else -> value
            }
        }
        return map
    }

    private fun jsonArrayToList(arr: JSONArray): List<Any?> {
        val list = ArrayList<Any?>(arr.length())
        for (i in 0 until arr.length()) {
            val value = arr.opt(i)
            list += when (value) {
                null, JSONObject.NULL -> null
                is JSONObject -> jsonObjectToMap(value)
                is JSONArray -> jsonArrayToList(value)
                else -> value
            }
        }
        return list
    }

    private fun asAnyMap(raw: Any?): Map<String, Any?> {
        if (raw !is Map<*, *>) return emptyMap()
        val out = LinkedHashMap<String, Any?>(raw.size)
        for ((k, v) in raw) {
            if (k is String && k !in SENSITIVE_STRIPPED_KEYS) {
                out[k] = v
            }
        }
        return out
    }

    private fun asCleanString(value: Any?): String {
        return when (value) {
            is String -> value.trim()
            is Number -> value.toString().trim()
            else -> ""
        }
    }

    private fun asIntOrNull(value: Any?): Int? {
        return asEpochMsOrNull(value)
            ?.takeIf { it in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong() }
            ?.toInt()
    }

    private fun asFiniteDoubleOrNull(value: Any?): Double? {
        val parsed = when (value) {
            is Double -> value
            is Float -> value.toDouble()
            is BigDecimal -> value.toDouble()
            is Number -> value.toDouble()
            is String -> value.trim().takeIf { it.length <= 48 }?.toDoubleOrNull()
            else -> null
        } ?: return null
        return if (parsed.isFinite()) parsed else null
    }

    private fun asEpochMsOrNull(value: Any?): Long? {
        return when (value) {
            is Long -> value
            is Int -> value.toLong()
            is Double -> if (value.isFinite()) value.toLong() else null
            is Float -> if (value.isFinite()) value.toDouble().toLong() else null
            is BigDecimal -> value.toLong()
            is Number -> value.toLong()
            is Timestamp -> value.toDate().time
            is Date -> value.time
            is String -> value.trim().toLongOrNull()
            else -> null
        }
    }

    private fun normalizeDegrees(deg: Double): Double {
        if (!deg.isFinite()) return 0.0
        val mod = deg % 360.0
        return if (mod < 0.0) mod + 360.0 else mod
    }
}
