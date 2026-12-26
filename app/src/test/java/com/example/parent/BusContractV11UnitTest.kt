package com.example.parent

import com.example.parent.bus.BusBoardingStatus
import com.example.parent.bus.BusErrorCode
import com.example.parent.bus.BusEtaEstimate
import com.example.parent.bus.BusLiveSnapshot
import com.example.parent.bus.BusLiveState
import com.example.parent.bus.BusLiveStatusCode
import com.example.parent.bus.BusLiveStatusNoteCode
import com.example.parent.bus.BusParsers
import com.example.parent.bus.BusShift
import com.example.parent.bus.BusTrackingEngine
import com.example.parent.bus.BusTripStatus
import com.example.parent.bus.ChildBusStatus
import com.example.parent.bus.ChildBusStatusDocSource
import com.example.parent.bus.ChildBusStatusFetchResult
import com.example.parent.bus.ChildBusStatusReader
import com.example.parent.bus.ParentBusConfig
import com.example.parent.bus.childBusStatusDocId
import com.example.parent.ui.screens.isLiveStateEndedByContract
import com.example.parent.ui.screens.resolveBusLiveBannerSpec
import com.example.parent.ui.screens.resolveVisibleBoardingShifts
import com.example.parent.ui.theme.StatusTone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.ZonedDateTime

class BusContractV11UnitTest {

    private class RecordingStatusSource(
        private val responder: (orgId: String, docId: String, dateKeyIst: String) -> ChildBusStatusFetchResult,
    ) : ChildBusStatusDocSource {
        val requestedDocIds = mutableListOf<String>()
        override suspend fun getStatusDocument(
            orgId: String,
            docId: String,
            dateKeyIst: String,
        ): ChildBusStatusFetchResult {
            requestedDocIds.add(docId)
            return responder(orgId, docId, dateKeyIst)
        }
    }

    private fun istMs(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int = 0): Long {
        return ZonedDateTime.of(year, month, day, hour, minute, second, 0, BusTrackingEngine.IST_ZONE)
            .toInstant()
            .toEpochMilli()
    }

    private fun projectRoot(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".").canonicalFile
        return if (File(cwd, "app/src/main/java").isDirectory) cwd else cwd.parentFile
    }

    private fun activeSnapshot(
        statusCode: BusLiveStatusCode? = null,
        statusNoteCode: BusLiveStatusNoteCode? = null,
        updatedAtMs: Long = 1_765_940_000_000L,
    ): BusLiveSnapshot = BusLiveSnapshot(
        orgId = "org1",
        busKey = "bus1",
        status = BusTripStatus.ACTIVE,
        shift = BusShift.MORNING,
        lat = 28.615,
        lng = 77.210,
        speedMps = 7.0,
        headingDeg = 90.0,
        accuracyM = 15.0,
        updatedAtMs = updatedAtMs,
        statusCode = statusCode,
        statusNoteCode = statusNoteCode,
    )

    @Test
    fun featureFlag_defaultsTrue_andParsesStrictly() {
        val defaults = ParentBusConfig.defaultMap()
        assertEquals(true, defaults[ParentBusConfig.KEY_BUS_CONTRACT_V11_ENABLED_PARENT])
        assertEquals(false, defaults[ParentBusConfig.KEY_BUS_LIVE_ENABLED_PARENT])
        assertTrue(ParentBusConfig().busContractV11EnabledParent)

        assertTrue(
            ParentBusConfig.fromMap(mapOf(ParentBusConfig.KEY_BUS_CONTRACT_V11_ENABLED_PARENT to true))
                .busContractV11EnabledParent,
        )
        assertTrue(
            ParentBusConfig.fromMap(mapOf(ParentBusConfig.KEY_BUS_CONTRACT_V11_ENABLED_PARENT to "true"))
                .busContractV11EnabledParent,
        )
        assertFalse(
            ParentBusConfig.fromMap(mapOf(ParentBusConfig.KEY_BUS_CONTRACT_V11_ENABLED_PARENT to false))
                .busContractV11EnabledParent,
        )
        assertFalse(
            ParentBusConfig.fromMap(mapOf(ParentBusConfig.KEY_BUS_CONTRACT_V11_ENABLED_PARENT to "yes"))
                .busContractV11EnabledParent,
        )
        assertFalse(
            ParentBusConfig.fromMap(mapOf(ParentBusConfig.KEY_BUS_CONTRACT_V11_ENABLED_PARENT to 1))
                .busContractV11EnabledParent,
        )
        assertTrue(ParentBusConfig.fromMap(emptyMap()).busContractV11EnabledParent)
    }

    @Test
    fun e1_childBusStatusDocId_buildsCanonicalShiftAndLegacyIds() {
        assertEquals("c1_20261217_M", childBusStatusDocId("c1", "20261217", BusShift.MORNING))
        assertEquals("c1_20261217_E", childBusStatusDocId("c1", "20261217", BusShift.EVENING))
        assertEquals("c1_20261217", childBusStatusDocId("c1", "20261217", null))
        assertEquals("c1_20261217", childBusStatusDocId("c1", "20261217", BusShift.BOTH))
        assertEquals("child_9_20260101_M", childBusStatusDocId(" child_9 ", " 20260101 ", BusShift.MORNING))
    }

    @Test
    fun e1_sourceScan_onlyChildBusStatusDocIdBuildsStatusIds() {
        val mainJava = File(projectRoot(), "app/src/main/java")
        val inlinePattern = Regex("""\$\{?[a-zA-Z0-9_.]*child[a-zA-Z0-9_.]*\}?_\$\{?[a-zA-Z0-9_.]*date[a-zA-Z0-9_.]*\}?""", RegexOption.IGNORE_CASE)
        val offenders = mutableListOf<String>()
        mainJava.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val text = file.readText()
                if (file.name != "ChildBusStatusReader.kt") {
                    if (inlinePattern.containsMatchIn(text)) {
                        offenders.add(file.relativeTo(projectRoot()).path)
                    }
                    if (text.contains("childBusStatus") && (text.contains("_M\"") || text.contains("_E\""))) {
                        offenders.add("${file.relativeTo(projectRoot()).path} (suffix literal)")
                    }
                }
            }
        assertTrue("Only childBusStatusDocId may build childBusStatus IDs: $offenders", offenders.isEmpty())
    }

    @Test
    fun e2_flagOff_issuesSingleLegacyGetAndNoShiftFields() = runBlocking {
        val now = istMs(2026, 12, 17, 8, 15)
        val source = RecordingStatusSource { _, _, dateKey ->
            ChildBusStatusFetchResult.Success(
                ChildBusStatus(dateKeyIst = dateKey, status = BusBoardingStatus.BOARDED, boardedAtMs = now - 60_000L),
                exists = true,
            )
        }
        val reader = ChildBusStatusReader(source, nowProvider = { now })

        val res = reader.getTodayStatus(
            orgId = "org1",
            childKey = "c1",
            isOnline = true,
            transportShift = BusShift.BOTH,
            contractV11Enabled = false,
        )

        assertEquals(listOf("c1_20261217"), source.requestedDocIds)
        assertTrue(res.fetchedFromNetwork)
        assertEquals(BusBoardingStatus.BOARDED, res.status.status)
        assertNull(res.morning)
        assertNull(res.evening)
    }

    @Test
    fun e2_flagOn_bothShifts_presentOrPartial_skipsLegacyFallback() = runBlocking {
        val now = istMs(2026, 12, 17, 8, 30)
        val source = RecordingStatusSource { _, docId, dateKey ->
            if (docId.endsWith("_M")) {
                ChildBusStatusFetchResult.Success(
                    ChildBusStatus(dateKey, BusBoardingStatus.BOARDED, boardedAtMs = now - 120_000L, shift = BusShift.MORNING),
                    exists = true,
                )
            } else {
                ChildBusStatusFetchResult.Success(ChildBusStatus(dateKey, BusBoardingStatus.WAITING), exists = false)
            }
        }
        val reader = ChildBusStatusReader(source, nowProvider = { now })

        val res = reader.getTodayStatus("org1", "c1", isOnline = true, transportShift = BusShift.BOTH, contractV11Enabled = true)

        assertEquals(listOf("c1_20261217_M", "c1_20261217_E"), source.requestedDocIds)
        assertNull(res.errorCode)
        assertEquals(BusBoardingStatus.BOARDED, res.morning?.status)
        assertEquals(BusBoardingStatus.WAITING, res.evening?.status)
    }

    @Test
    fun e2_flagOn_bothMissing_fallsBackOncePer5MinAndAssignsDocShift() = runBlocking {
        var clock = istMs(2026, 12, 17, 14, 0)
        var legacyDoc: ChildBusStatus? = null
        val source = RecordingStatusSource { _, docId, dateKey ->
            if (docId == "c1_$dateKey" && legacyDoc != null) {
                ChildBusStatusFetchResult.Success(legacyDoc!!, exists = true)
            } else {
                ChildBusStatusFetchResult.Success(ChildBusStatus(dateKey, BusBoardingStatus.WAITING), exists = false)
            }
        }
        val reader = ChildBusStatusReader(source, nowProvider = { clock })

        // First call: _M, _E, legacy (3 gets max)
        val first = reader.getTodayStatus("org1", "c1", isOnline = true, transportShift = BusShift.BOTH, contractV11Enabled = true)
        assertEquals(listOf("c1_20261217_M", "c1_20261217_E", "c1_20261217"), source.requestedDocIds)
        assertNull(first.errorCode)
        assertEquals(BusBoardingStatus.WAITING, first.morning?.status)
        assertEquals(BusBoardingStatus.WAITING, first.evening?.status)

        // +15s: coalesced (0 new gets)
        source.requestedDocIds.clear()
        clock += 15_000L
        val coalesced = reader.getTodayStatus("org1", "c1", isOnline = true, transportShift = BusShift.BOTH, contractV11Enabled = true)
        assertTrue(coalesced.coalesced)
        assertTrue(source.requestedDocIds.isEmpty())

        // +35s from first call: past 30s coalesce, inside 5-min legacy cache -> only 2 gets
        clock += 20_000L
        reader.getTodayStatus("org1", "c1", isOnline = true, transportShift = BusShift.BOTH, contractV11Enabled = true)
        assertEquals(listOf("c1_20261217_M", "c1_20261217_E"), source.requestedDocIds)

        // +5m01s from first call: legacy cache expired -> 3 gets again, assigns legacy doc to doc.shift (EVENING)
        source.requestedDocIds.clear()
        clock = istMs(2026, 12, 17, 14, 5, 1)
        legacyDoc = ChildBusStatus("20261217", BusBoardingStatus.DROPPED, droppedAtMs = clock - 30_000L, shift = BusShift.EVENING)
        val afterCooldown = reader.getTodayStatus("org1", "c1", isOnline = true, transportShift = BusShift.BOTH, contractV11Enabled = true)
        assertEquals(listOf("c1_20261217_M", "c1_20261217_E", "c1_20261217"), source.requestedDocIds)
        assertEquals(BusBoardingStatus.WAITING, afterCooldown.morning?.status)
        assertEquals(BusBoardingStatus.DROPPED, afterCooldown.evening?.status)
        assertTrue(source.requestedDocIds.size <= ChildBusStatusReader.MAX_GETS_PER_REFRESH)
    }

    @Test
    fun e2_flagOn_singleShiftMorningAndEvening_readsOnlyOwnShiftAndNullDefaultsBoth() = runBlocking {
        val now = istMs(2026, 12, 17, 9, 0)
        val morningSource = RecordingStatusSource { _, docId, dateKey ->
            ChildBusStatusFetchResult.Success(ChildBusStatus(dateKey, BusBoardingStatus.BOARDED, shift = BusShift.MORNING), exists = docId.endsWith("_M"))
        }
        val mReader = ChildBusStatusReader(morningSource, nowProvider = { now })
        val mRes = mReader.getTodayStatus("org1", "c1", isOnline = true, transportShift = BusShift.MORNING, contractV11Enabled = true)
        assertEquals(listOf("c1_20261217_M"), morningSource.requestedDocIds)
        assertEquals(BusBoardingStatus.BOARDED, mRes.morning?.status)
        assertNull(mRes.evening)

        val eveningSource = RecordingStatusSource { _, docId, dateKey ->
            ChildBusStatusFetchResult.Success(ChildBusStatus(dateKey, BusBoardingStatus.ABSENT, shift = BusShift.EVENING), exists = docId.endsWith("_E"))
        }
        val eReader = ChildBusStatusReader(eveningSource, nowProvider = { now })
        val eRes = eReader.getTodayStatus("org1", "c2", isOnline = true, transportShift = BusShift.EVENING, contractV11Enabled = true)
        assertEquals(listOf("c2_20261217_E"), eveningSource.requestedDocIds)
        assertNull(eRes.morning)
        assertEquals(BusBoardingStatus.ABSENT, eRes.evening?.status)

        val unknownSource = RecordingStatusSource { _, _, dateKey ->
            ChildBusStatusFetchResult.Success(ChildBusStatus(dateKey, BusBoardingStatus.WAITING), exists = true)
        }
        val uReader = ChildBusStatusReader(unknownSource, nowProvider = { now })
        uReader.getTodayStatus("org1", "c3", isOnline = true, transportShift = null, contractV11Enabled = true)
        assertEquals(listOf("c3_20261217_M", "c3_20261217_E"), unknownSource.requestedDocIds)
    }

    @Test
    fun e2_outsideWindowAndOffline_makeZeroGets() = runBlocking {
        val lateNight = istMs(2026, 12, 17, 21, 0)
        val source = RecordingStatusSource { _, _, dateKey ->
            ChildBusStatusFetchResult.Success(ChildBusStatus(dateKey, BusBoardingStatus.WAITING), exists = false)
        }
        val nightReader = ChildBusStatusReader(source, nowProvider = { lateNight })
        val nightRes = nightReader.getTodayStatus("org1", "c1", isOnline = true, transportShift = BusShift.BOTH, contractV11Enabled = true)
        assertTrue(nightRes.outsideWindow)
        assertTrue(source.requestedDocIds.isEmpty())

        val dayReader = ChildBusStatusReader(source, nowProvider = { istMs(2026, 12, 17, 10, 0) })
        val offlineRes = dayReader.getTodayStatus("org1", "c1", isOnline = false, transportShift = BusShift.BOTH, contractV11Enabled = true)
        assertEquals(BusErrorCode.E_BUS_03, offlineRes.errorCode)
        assertTrue(source.requestedDocIds.isEmpty())
    }

    @Test
    fun e3_missingDocIsWaitingAndPermissionDeniedReturnsEBus01() = runBlocking {
        val now = istMs(2026, 12, 17, 8, 0)
        val missingSource = RecordingStatusSource { _, _, dateKey ->
            ChildBusStatusFetchResult.Success(ChildBusStatus(dateKey, BusBoardingStatus.WAITING), exists = false)
        }
        val missingRes = ChildBusStatusReader(missingSource, nowProvider = { now })
            .getTodayStatus("org1", "c1", isOnline = true, transportShift = BusShift.MORNING, contractV11Enabled = true)
        assertEquals(BusBoardingStatus.WAITING, missingRes.morning?.status)
        assertNull(missingRes.errorCode)
        assertEquals(listOf("c1_20261217_M", "c1_20261217"), missingSource.requestedDocIds)

        val deniedSource = RecordingStatusSource { _, _, _ ->
            ChildBusStatusFetchResult.Failure(isPermissionDenied = true, errorCode = BusErrorCode.E_BUS_01)
        }
        val deniedRes = ChildBusStatusReader(deniedSource, nowProvider = { now })
            .getTodayStatus("org1", "c1", isOnline = true, transportShift = BusShift.MORNING, contractV11Enabled = true)
        assertEquals(BusErrorCode.E_BUS_01, deniedRes.errorCode)
        assertEquals(listOf("c1_20261217_M"), deniedSource.requestedDocIds)
    }

    @Test
    fun e4_parser_handlesAllStatusCodesUnknownMissingWrongTypesAndStripsIdentity() {
        for (code in BusLiveStatusCode.entries) {
            assertEquals(code, BusParsers.parseBusLiveStatusCode(code.wireValue))
            assertEquals(code, BusParsers.parseBusLiveStatusCode(" ${code.wireValue.lowercase()} "))
        }
        for (note in BusLiveStatusNoteCode.entries) {
            assertEquals(note, BusParsers.parseBusLiveStatusNoteCode(note.wireValue))
            assertEquals(note, BusParsers.parseBusLiveStatusNoteCode(" ${note.wireValue.lowercase()} "))
        }
        val badValues: List<Any?> = listOf(null, "", "FUTURE_STATUS", "123", 42, 3.14, true, listOf("DELAYED"), mapOf("k" to "v"))
        for (bad in badValues) {
            assertNull(BusParsers.parseBusLiveStatusCode(bad))
            assertNull(BusParsers.parseBusLiveStatusNoteCode(bad))
        }

        // Legacy doc without statusCode/statusNoteCode
        val legacy = BusParsers.parseBusLive(mapOf("status" to "ACTIVE", "shift" to "MORNING", "lat" to 28.6, "lng" to 77.2))
        assertNotNull(legacy)
        assertNull(legacy?.statusCode)
        assertNull(legacy?.statusNoteCode)

        // Running doc with statusCode & note
        val delayed = BusParsers.parseBusLive(
            mapOf("status" to "ACTIVE", "statusCode" to "DELAYED", "statusNoteCode" to "TRAFFIC", "lat" to 28.6, "lng" to 77.2),
        )
        assertEquals(BusLiveStatusCode.DELAYED, delayed?.statusCode)
        assertEquals(BusLiveStatusNoteCode.TRAFFIC, delayed?.statusNoteCode)

        // ENDED statusCode clears statusNoteCode
        val ended = BusParsers.parseBusLive(
            mapOf("status" to "ACTIVE", "statusCode" to "ENDED", "statusNoteCode" to "TRAFFIC", "lat" to 28.6, "lng" to 77.2),
        )
        assertEquals(BusLiveStatusCode.ENDED, ended?.statusCode)
        assertNull(ended?.statusNoteCode)

        // Wrong types never throw
        val malformed = BusParsers.parseBusLive(
            mapOf("status" to "ACTIVE", "statusCode" to 99, "statusNoteCode" to mapOf("x" to 1)),
        )
        assertNotNull(malformed)
        assertNull(malformed?.statusCode)
        assertNull(malformed?.statusNoteCode)

        // Absent boarding status & sensitive key stripping
        assertEquals(BusBoardingStatus.ABSENT, BusParsers.parseChildBusStatus(mapOf("status" to "ABSENT"), "20261217").status)
        assertEquals(BusBoardingStatus.ABSENT, BusParsers.parseChildBusStatus(mapOf("status" to "NOT_COMING"), "20261217").status)
        assertEquals(BusBoardingStatus.ABSENT, BusParsers.parseChildBusStatus(mapOf("status" to "SKIPPED"), "20261217").status)
        val stripped = BusParsers.stripSensitiveKeys(
            mapOf(
                "status" to "BOARDED",
                "driverUid" to "d1",
                "driverName" to "Ramesh",
                "helperUid" to "h1",
                "helperName" to "Suresh",
                "markedBy" to "u1",
                "markedByUid" to "u1",
                "markedByName" to "Admin",
                "tripId" to "t1",
            ),
        )
        assertEquals(setOf("status"), stripped.keys)
    }

    @Test
    fun resolveLiveState_endedStatusCodeDropsCoordsOnlyWhenFlagOn() {
        val now = istMs(2026, 12, 17, 9, 0)
        val snap = activeSnapshot(statusCode = BusLiveStatusCode.ENDED, updatedAtMs = now - 60_000L)
        val cfg = ParentBusConfig(busLiveEnabledParent = true)

        val flagOff = BusTrackingEngine.resolveLiveState(
            busLiveEnabledParent = true,
            busKey = "bus1",
            snapshot = snap,
            stops = emptyList(),
            childStopIdx = null,
            transport = null,
            shift = BusShift.MORNING,
            config = cfg,
            permissionDenied = false,
            nowMs = now,
            contractV11Enabled = false,
        )
        assertTrue(flagOff is BusLiveState.Live)
        assertTrue((flagOff as BusLiveState.Live).snapshot.hasCoordinates)

        val flagOn = BusTrackingEngine.resolveLiveState(
            busLiveEnabledParent = true,
            busKey = "bus1",
            snapshot = snap,
            stops = emptyList(),
            childStopIdx = null,
            transport = null,
            shift = BusShift.MORNING,
            config = cfg,
            permissionDenied = false,
            nowMs = now,
            contractV11Enabled = true,
        )
        assertTrue(flagOn is BusLiveState.Ended)
        val endedSnap = (flagOn as BusLiveState.Ended).snapshot
        assertNull(endedSnap.lat)
        assertNull(endedSnap.lng)
        assertNull(endedSnap.speedMps)
        assertNull(endedSnap.headingDeg)
        assertNull(endedSnap.accuracyM)
        assertNull(endedSnap.statusNoteCode)
    }

    @Test
    fun bannerSpecAndShiftVisibilityAndAbsentSummary() {
        val eta = BusEtaEstimate(minutes = 5)
        fun live(code: BusLiveStatusCode?, note: BusLiveStatusNoteCode? = null) =
            BusLiveState.Live(activeSnapshot(code, note), eta, ageMinutes = 1)

        val delayedTraffic = resolveBusLiveBannerSpec(live(BusLiveStatusCode.DELAYED, BusLiveStatusNoteCode.TRAFFIC))
        assertEquals(StatusTone.WARNING, delayedTraffic?.tone)
        assertEquals(R.string.bus_live_note_traffic, delayedTraffic?.messageRes)

        val delayedOther = resolveBusLiveBannerSpec(live(BusLiveStatusCode.DELAYED, BusLiveStatusNoteCode.OTHER))
        assertEquals(R.string.bus_live_note_other, delayedOther?.messageRes)

        val delayedDefault = resolveBusLiveBannerSpec(live(BusLiveStatusCode.DELAYED, null))
        assertEquals(R.string.bus_live_banner_delayed_default, delayedDefault?.messageRes)

        val breakdownTyre = resolveBusLiveBannerSpec(live(BusLiveStatusCode.BREAKDOWN, BusLiveStatusNoteCode.TYRE))
        assertEquals(StatusTone.DANGER, breakdownTyre?.tone)
        assertEquals(R.string.bus_live_note_tyre, breakdownTyre?.messageRes)

        val breakdownEngine = resolveBusLiveBannerSpec(live(BusLiveStatusCode.BREAKDOWN, BusLiveStatusNoteCode.ENGINE))
        assertEquals(R.string.bus_live_note_engine, breakdownEngine?.messageRes)

        val breakdownOther = resolveBusLiveBannerSpec(live(BusLiveStatusCode.BREAKDOWN, BusLiveStatusNoteCode.OTHER))
        assertEquals(R.string.bus_live_note_other, breakdownOther?.messageRes)

        val breakdownDefault = resolveBusLiveBannerSpec(live(BusLiveStatusCode.BREAKDOWN, null))
        assertEquals(R.string.bus_live_banner_breakdown_default, breakdownDefault?.messageRes)

        val arrived = resolveBusLiveBannerSpec(live(BusLiveStatusCode.ARRIVED))
        assertEquals(StatusTone.SUCCESS, arrived?.tone)
        assertEquals(R.string.bus_live_banner_arrived_title, arrived?.titleRes)

        assertNull(resolveBusLiveBannerSpec(live(BusLiveStatusCode.RUNNING)))
        assertNull(resolveBusLiveBannerSpec(live(null)))
        assertNull(resolveBusLiveBannerSpec(live(BusLiveStatusCode.ENDED)))
        assertNull(resolveBusLiveBannerSpec(BusLiveState.Stale(activeSnapshot(BusLiveStatusCode.BREAKDOWN), eta, ageMinutes = 15)))
        assertNull(resolveBusLiveBannerSpec(BusLiveState.Ended(activeSnapshot(BusLiveStatusCode.ENDED))))
        assertTrue(isLiveStateEndedByContract(live(BusLiveStatusCode.ENDED), contractV11Enabled = true))
        assertFalse(isLiveStateEndedByContract(live(BusLiveStatusCode.ENDED), contractV11Enabled = false))

        assertEquals(listOf(BusShift.MORNING), resolveVisibleBoardingShifts(BusShift.MORNING))
        assertEquals(listOf(BusShift.EVENING), resolveVisibleBoardingShifts(BusShift.EVENING))
        assertEquals(listOf(BusShift.MORNING, BusShift.EVENING), resolveVisibleBoardingShifts(BusShift.BOTH))
        assertEquals(listOf(BusShift.MORNING, BusShift.EVENING), resolveVisibleBoardingShifts(null))

        val absent = ChildBusStatus("20261217", BusBoardingStatus.ABSENT)
        assertEquals("अनुपस्थित", BusTrackingEngine.formatBoardingSummary(absent, isHindi = true))
        assertEquals("Absent", BusTrackingEngine.formatBoardingSummary(absent, isHindi = false))
    }

    @Test
    fun e6_andCleanupGuards_noRawEnumLiteralsNoBrushAndStringParity() {
        val root = projectRoot()
        val rawEnums = listOf("RUNNING", "DELAYED", "BREAKDOWN", "ARRIVED", "ENDED", "TRAFFIC", "TYRE", "ENGINE")
        val stringLiteralRegex = Regex("\"([^\"]*)\"")
        val screensDir = File(root, "app/src/main/java/com/example/parent/ui/screens")
        val enumOffenders = mutableListOf<String>()
        screensDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                file.readLines().forEachIndexed { idx, line ->
                    stringLiteralRegex.findAll(line).forEach { match ->
                        val literal = match.groupValues[1]
                        if (rawEnums.any { Regex("\\b$it\\b").containsMatchIn(literal) }) {
                            enumOffenders.add("${file.name}:${idx + 1}: $literal")
                        }
                    }
                }
            }
        assertTrue("Screens must not contain raw enum name literals: $enumOffenders", enumOffenders.isEmpty())

        val brushOffenders = mutableListOf<String>()
        File(root, "app/src/main").walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }
            .forEach { file ->
                if (file.readText().contains("Brush.")) {
                    brushOffenders.add(file.relativeTo(root).path)
                }
            }
        assertTrue("Expected zero Brush. usages in app/src/main: $brushOffenders", brushOffenders.isEmpty())

        val hiXml = File(root, "app/src/main/res/values/strings.xml").readText()
        val enXml = File(root, "app/src/main/res/values-en/strings.xml").readText()
        val keyRegex = Regex("""<string\s+name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
        val hiMap = keyRegex.findAll(hiXml).associate { it.groupValues[1] to it.groupValues[2] }
        val enMap = keyRegex.findAll(enXml).associate { it.groupValues[1] to it.groupValues[2] }
        assertEquals("Hindi and English strings.xml keys must match", hiMap.keys, enMap.keys)

        assertFalse(hiMap["link_check_ads_id_mode_test"].orEmpty().contains("("))
        assertFalse(hiMap["link_check_ads_id_mode_real"].orEmpty().contains("("))
        assertFalse(enMap["link_check_ads_id_mode_test"].orEmpty().contains("("))
        assertFalse(enMap["link_check_ads_id_mode_real"].orEmpty().contains("("))
        assertFalse(hiMap["link_check_ads_id_mode_test"].orEmpty().contains("Debug"))
        assertFalse(hiMap["link_check_ads_id_mode_real"].orEmpty().contains("Production"))
    }
}
