package com.example.parent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.parent.data.ChildSummaryMapper
import com.example.parent.data.DataErrorKind
import com.example.parent.data.FirestoreChildClient
import com.example.parent.data.FirestoreParentDataSource
import com.example.parent.data.LinkChildOutcome
import com.example.parent.data.LinkCodeLookupResult
import com.example.parent.data.LinkCodeRecord
import com.example.parent.data.LinkCodeValidator
import com.example.parent.data.LinkSummaryPreview
import com.example.parent.data.ParentChildrenLoadState
import com.example.parent.data.ParentLinkCodeClient
import com.example.parent.data.ParentLinkCoordinator
import com.example.parent.data.PrepareLinkOutcome
import com.example.parent.data.SelfLinkWriteResult
import com.example.parent.data.SnapshotDocument
import com.example.parent.data.SnapshotEvent
import com.example.parent.data.UnlinkWriteResult
import com.example.parent.diagnostics.CrashLogScrubber
import com.example.parent.diagnostics.LinkCheckChildQueryOutcome
import com.example.parent.diagnostics.LinkCheckCodeGetOutcome
import com.example.parent.diagnostics.LinkCheckDocGetOutcome
import com.example.parent.diagnostics.LinkCheckGateway
import com.example.parent.diagnostics.LinkCheckRunner
import com.example.parent.model.AppLanguage
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ThemeMode
import com.example.parent.ui.screens.AttendanceScreen
import com.example.parent.ui.screens.FeesScreen
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.LinkCheckScreen
import com.example.parent.ui.screens.NoticesAndDiaryScreen
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.screens.ResultsScreen
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.SchoolParentTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ContractFixturesAndDiagnosticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun loadFixtureJson(fileName: String): JSONObject {
        val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/$fileName")) {
            "Missing test fixture: fixtures/$fileName"
        }
        val text = stream.bufferedReader().use { it.readText() }
        return JSONObject(text)
    }

    private fun loadFixtureMap(fileName: String): Map<String, Any?> {
        return jsonObjectToMap(loadFixtureJson(fileName))
    }

    private fun jsonObjectToMap(obj: JSONObject): Map<String, Any?> {
        val map = LinkedHashMap<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            map[key] = convertJsonValue(obj.get(key))
        }
        return map
    }

    private fun jsonArrayToList(arr: JSONArray): List<Any?> {
        val list = ArrayList<Any?>(arr.length())
        for (i in 0 until arr.length()) {
            list += convertJsonValue(arr.get(i))
        }
        return list
    }

    private fun convertJsonValue(value: Any?): Any? = when (value) {
        null, JSONObject.NULL -> null
        is JSONObject -> jsonObjectToMap(value)
        is JSONArray -> jsonArrayToList(value)
        else -> value
    }

    @Test
    fun `parses all 6 real schema v1 JSON fixtures accurately`() {
        val activeData = loadFixtureMap("childSummary_active.json")
        val activeRes = ChildSummaryMapper.map(
            data = activeData,
            documentId = "stu_active_01",
            documentPath = "organisations/org_demo_101/childSummaries/stu_active_01",
            nowMs = 1765500000000L,
        )
        assertTrue(activeRes is ChildSummaryMapper.MapResult.Success)
        val active = (activeRes as ChildSummaryMapper.MapResult.Success).summary

        assertEquals("Aarav Verma", active.child.nameEn)
        assertEquals("Adarsh Model School", active.child.schoolLabelEn)
        assertEquals("7", active.child.className)
        assertEquals("A", active.child.section)
        assertEquals("14", active.child.rollNumber)
        assertEquals(ChildEnrollmentStatus.ACTIVE, active.child.status)
        assertEquals("2026-12", active.attendanceSummary.monthKey)
        assertEquals(90, active.attendanceSummary.percentage)
        assertEquals(3, active.attendanceSummary.recentDays.size)
        assertEquals(AttendanceStatus.PRESENT, active.attendanceSummary.todayStatus)
        assertEquals(0, active.feesSummary.pendingAmountInr)
        assertFalse(active.feesSummary.hasPaidTotal)
        assertEquals(4200, active.feesSummary.receipts.first().amountInr)

        val leftData = loadFixtureMap("childSummary_left.json")
        val leftUntilMs = (leftData["readOnlyUntilMs"] as Number).toLong()
        val leftActiveWindow = ChildSummaryMapper.map(
            data = leftData,
            documentId = "stu_left_02",
            nowMs = leftUntilMs - 1000L,
        )
        assertTrue(leftActiveWindow is ChildSummaryMapper.MapResult.Success)
        val leftExpired = ChildSummaryMapper.map(
            data = leftData,
            documentId = "stu_left_02",
            nowMs = leftUntilMs + 1000L,
        )
        assertTrue(leftExpired is ChildSummaryMapper.MapResult.HiddenExpiredLeft)

        val richData = loadFixtureMap("childSummary_rich.json")
        val rich = (ChildSummaryMapper.map(richData, documentId = "stu_rich_03") as ChildSummaryMapper.MapResult.Success).summary
        assertEquals("https://cdn.example.edu/students/kavya_07.jpg", rich.child.photoUrl)
        assertEquals("UP32-AB-1234", rich.child.transport?.busNumber)
        assertEquals("North Express", rich.child.transport?.busName)
        assertEquals(5, rich.attendanceSummary.recentDays.size)
        assertEquals(AttendanceStatus.NO_DATA, rich.attendanceSummary.recentDays[4].status)
        assertEquals("HD", rich.attendanceSummary.recentDays[4].rawStatus)
        assertEquals(442.5, rich.results.first().totalObtained, 0.001)
        assertEquals("442.5", ParentDisplayFormatters.formatScoreNumber(rich.results.first().totalObtained))
        assertTrue(rich.latestNotices.first().bodyEn.contains("26 दिसंबर"))
        val diarySegments = ParentDisplayFormatters.parseDiaryLines(rich.diaryEntries.first().descriptionEn)
        assertEquals(2, diarySegments.size)
        assertEquals("HW:", diarySegments[0].prefix)
        assertEquals("CW:", diarySegments[1].prefix)

        val feePolicyData = loadFixtureMap("childSummary_fee_policy.json")
        val feePolicy = (ChildSummaryMapper.map(feePolicyData, documentId = "stu_fee_04") as ChildSummaryMapper.MapResult.Success).summary
        assertEquals(5850, feePolicy.feesSummary.pendingAmountInr)
        assertEquals(585000L, feePolicy.feesSummary.effectiveDuePaise)
        assertEquals(listOf("APR", "MAY", "JUN", "JUL"), feePolicy.feesSummary.pendingMonths)
        assertEquals(75000L, feePolicy.feesSummary.lateFinePaise)
        assertEquals(255000L, feePolicy.feesSummary.nextInstallmentAmountPaise)
        assertEquals("2026-07-15", feePolicy.feesSummary.nextInstallmentDueDate)
        assertFalse(feePolicy.feesSummary.hasPaidTotal)
        assertEquals("₹5,850", ParentDisplayFormatters.formatRupeesFromPaise(feePolicy.feesSummary.effectiveDuePaise))
        assertEquals("₹750", ParentDisplayFormatters.formatRupeesFromPaise(feePolicy.feesSummary.lateFinePaise))
        assertEquals("₹2,550", ParentDisplayFormatters.formatRupeesFromPaise(feePolicy.feesSummary.nextInstallmentAmountPaise))

        val truncatedData = loadFixtureMap("childSummary_truncated.json")
        val truncated = (ChildSummaryMapper.map(truncatedData, documentId = "stu_trunc_05") as ChildSummaryMapper.MapResult.Success).summary
        assertTrue(truncated.child.truncated)
        assertEquals(3, truncated.results.size)

        val linkCodeJson = loadFixtureJson("parentLinkCode_active.json")
        assertEquals("org_demo_101", linkCodeJson.getString("orgId"))
        assertEquals("stu_active_01", linkCodeJson.getString("childKey"))
        assertEquals(2, linkCodeJson.getInt("usesLeft"))
        assertFalse(linkCodeJson.getBoolean("revoked"))
    }

    @Test
    fun `indian number and rupee formatters handle lakhs and paise correctly`() {
        assertEquals("₹5,850", ParentDisplayFormatters.formatRupees(5850L))
        assertEquals("₹1,00,000", ParentDisplayFormatters.formatRupees(100000L))
        assertEquals("₹2,550", ParentDisplayFormatters.formatRupeesFromPaise(255000L))
        assertEquals("₹125.50", ParentDisplayFormatters.formatRupeesFromPaise(12550L))
        assertEquals("442.5", ParentDisplayFormatters.formatScoreNumber(442.5))
        assertEquals("430", ParentDisplayFormatters.formatScoreNumber(430.0))
    }

    @Test
    fun `single malformed childSummary doc does not crash multi-doc server load`() = runTest {
        val activeData = loadFixtureMap("childSummary_active.json")
        val richData = loadFixtureMap("childSummary_rich.json")
        val brokenData = mapOf<String, Any?>(
            "schemaVersion" to 1,
            "childName" to "Broken Entry Without Status",
        )
        val fakeClient = object : FirestoreChildClient {
            override suspend fun fetchChildrenFromCache(guardianUid: String): SnapshotEvent =
                SnapshotEvent.Documents(emptyList(), isFromCache = true)

            override suspend fun fetchChildrenFromServer(guardianUid: String): SnapshotEvent =
                SnapshotEvent.Documents(
                    listOf(
                        SnapshotDocument("stu_active_01", "organisations/org_demo_101/childSummaries/stu_active_01", activeData),
                        SnapshotDocument("stu_bad", "organisations/org_demo_101/childSummaries/stu_bad", brokenData),
                        SnapshotDocument("stu_rich_03", "organisations/org_demo_101/childSummaries/stu_rich_03", richData),
                    ),
                    isFromCache = false,
                )

            override fun attachChildDocumentListener(
                documentPath: String,
                onEvent: (SnapshotEvent) -> Unit,
            ): () -> Unit = {}
        }

        val ds = FirestoreParentDataSource(
            childClient = fakeClient,
            detachDelayMs = 0L,
            scope = this,
        )

        val state = ds.observeChildren("uid_good")
            .first { it !is ParentChildrenLoadState.Loading }
        assertTrue(state is ParentChildrenLoadState.Success)
        assertEquals(2, (state as ParentChildrenLoadState.Success).children.size)
        ds.clearSession()
    }

    @Test
    fun `missing Firestore index surfaces DataErrorKind MISSING_INDEX cleanly`() = runTest {
        val fakeClient = object : FirestoreChildClient {
            override suspend fun fetchChildrenFromCache(guardianUid: String): SnapshotEvent =
                SnapshotEvent.Documents(emptyList(), isFromCache = true)

            override suspend fun fetchChildrenFromServer(guardianUid: String): SnapshotEvent =
                SnapshotEvent.Failure(
                    isPermissionDenied = false,
                    isMissingIndex = true,
                    message = "The query requires an index",
                )

            override fun attachChildDocumentListener(
                documentPath: String,
                onEvent: (SnapshotEvent) -> Unit,
            ): () -> Unit = {}
        }
        val ds = FirestoreParentDataSource(
            childClient = fakeClient,
            detachDelayMs = 0L,
            scope = this,
        )

        val state = ds.observeChildren("uid_idx")
            .first { it !is ParentChildrenLoadState.Loading }
        assertEquals(ParentChildrenLoadState.Error(DataErrorKind.MISSING_INDEX), state)
        ds.clearSession()
    }

    @Test
    fun `link code validator accepts 6 to 8 Crockford codes Unicode tildes and preserves orgId casing`() {
        val v6 = LinkCodeValidator.validate("MyOrg_01~a2b3c4")
        assertTrue(v6 is LinkCodeValidator.ValidationResult.Valid)
        val valid6 = v6 as LinkCodeValidator.ValidationResult.Valid
        assertEquals("MyOrg_01", valid6.orgId)
        assertEquals("A2B3C4", valid6.code)

        val vUnicodeTildeAndDash = LinkCodeValidator.validate("  OrgCase99 ～ ab—cd–ef—23  ")
        assertTrue(vUnicodeTildeAndDash is LinkCodeValidator.ValidationResult.Valid)
        val valid8 = vUnicodeTildeAndDash as LinkCodeValidator.ValidationResult.Valid
        assertEquals("OrgCase99", valid8.orgId)
        assertEquals("ABCDEF23", valid8.code)

        val v7 = LinkCodeValidator.validate("org1〜2345678")
        assertTrue(v7 is LinkCodeValidator.ValidationResult.Valid)

        val bare6 = LinkCodeValidator.validate("AB23CD")
        assertEquals(LinkCodeValidator.ValidationResult.BareLegacyCode, bare6)

        val bareDashed = LinkCodeValidator.validate("AB23-CD45")
        assertEquals(LinkCodeValidator.ValidationResult.BareLegacyCode, bareDashed)
    }

    @Test
    fun `permission denied lookup does NOT consume wrong attempt quota and splits outcomes`() = runTest {
        val fakeClient = object : ParentLinkCodeClient {
            var lookupResponse: LinkCodeLookupResult = LinkCodeLookupResult.PermissionDenied
            var selfLinkResponse: SelfLinkWriteResult = SelfLinkWriteResult.PermissionDenied

            override suspend fun lookupLinkCode(orgId: String, code: String): LinkCodeLookupResult =
                lookupResponse

            override suspend fun fetchSummaryForPreview(
                orgId: String,
                childKey: String,
                nowMs: Long,
            ): LinkSummaryPreview = LinkSummaryPreview.AccessGatedByRules

            override suspend fun redeemLinkBatch(
                orgId: String,
                code: String,
                childKey: String,
                uid: String,
                existingUsesLeft: Int,
                updatedAtMs: Long,
            ): SelfLinkWriteResult = selfLinkResponse

            override suspend fun fetchLinkedChildSummary(
                orgId: String,
                childKey: String,
                nowMs: Long,
            ): ChildSummaryMapper.MapResult? = null

            override suspend fun unlinkSelfFromChildSummary(
                documentPath: String,
                uid: String,
                updatedAtMs: Long,
            ): UnlinkWriteResult = UnlinkWriteResult.Success
        }

        val coordinator = ParentLinkCoordinator(client = fakeClient)
        var recordedAttempts = 0
        var recordedCooldownUntil = 0L

        repeat(7) {
            val outcome = coordinator.prepareLinkConfirmation(
                rawToken = "Org01~ABCDEF23",
                guardianUid = "uid_1",
                isOnline = true,
                alreadyLinkedChildKeys = emptySet(),
                currentAttempts = recordedAttempts,
                cooldownUntilMs = recordedCooldownUntil,
                onRateLimitStateChanged = { attempts, cooldown ->
                    recordedAttempts = attempts
                    recordedCooldownUntil = cooldown
                },
            )
            assertEquals(PrepareLinkOutcome.CodePermissionDenied, outcome)
        }
        assertEquals(0, recordedAttempts)
        assertEquals(0L, recordedCooldownUntil)

        fakeClient.lookupResponse = LinkCodeLookupResult.Found(
            LinkCodeRecord(
                code = "ABCDEF23",
                orgId = "Org01",
                childKey = "stu_204",
                usesLeft = 2,
                expiresAtMs = 9999999999999L,
                revoked = false,
            ),
        )
        val preparedOutcome = coordinator.prepareLinkConfirmation(
            rawToken = "Org01~ABCDEF23",
            guardianUid = "uid_1",
            isOnline = true,
            alreadyLinkedChildKeys = emptySet(),
            currentAttempts = 0,
            cooldownUntilMs = 0L,
            onRateLimitStateChanged = { _, _ -> },
        )
        assertTrue(preparedOutcome is PrepareLinkOutcome.ReadyToConfirm)
        val prepared = (preparedOutcome as PrepareLinkOutcome.ReadyToConfirm).prepared
        val batchOutcome = coordinator.confirmAndRedeemLink(
            prepared = prepared,
            guardianUid = "uid_1",
            isOnline = true,
            onResetRateLimit = {},
        )
        assertEquals(LinkChildOutcome.BatchPermissionDenied, batchOutcome)
    }

    @Test
    fun `LinkCheckRunner enforces 6 read cap records index fix hint and strips all PII`() = runTest {
        val fakeGateway = object : LinkCheckGateway {
            override fun resolveDatabaseId(): String = "ai-studio-test-db"
            override suspend fun fetchRemoteUseFirestoreFlag(): Boolean = true
            override suspend fun queryChildSummariesCount(uid: String, limit: Int): LinkCheckChildQueryOutcome =
                LinkCheckChildQueryOutcome(
                    count = 0,
                    errorCode = "FAILED_PRECONDITION",
                    errorMessage = "The query requires an index",
                )

            override suspend fun getSelectedChildDoc(documentPath: String): LinkCheckDocGetOutcome =
                LinkCheckDocGetOutcome(exists = true, statusField = "ACTIVE", schemaVersion = 1)

            override suspend fun getLinkCodeDocNonRedeeming(orgId: String, code: String): LinkCheckCodeGetOutcome =
                LinkCheckCodeGetOutcome(exists = false)
        }

        val runner = LinkCheckRunner(gateway = fakeGateway, buildConfigUseFirestore = true)
        val report = runner.runDiagnostics(
            uid = "secretUserUid987654321",
            isDemoUser = false,
            isOnline = true,
            effectiveUsingFirestore = true,
            selectedChildDocumentPath = "organisations/OrgPrivate01/childSummaries/studentSecret99",
            optionalRawLinkCode = "OrgPrivate01~ABCD2345",
        )

        assertTrue(report.readsUsed <= LinkCheckRunner.MAX_READS)
        assertNotNull(report.firstFailure)
        assertTrue(report.firstFailure!!.fixHint.contains("index", ignoreCase = true))

        val shareText = report.toShareableReport()
        assertFalse(shareText.contains("secretUserUid987654321"))
        assertFalse(shareText.contains("studentSecret99"))
        assertFalse(shareText.contains("ABCD2345"))
        assertFalse(CrashLogScrubber.scrub("parent@example.com for secretUserUid987654321").contains("parent@example.com"))
    }

    @Test
    fun `home renders transport card and routes diary card click to onOpenDiary at 320dp 1_3x`() {
        val rich = (ChildSummaryMapper.map(loadFixtureMap("childSummary_rich.json"), "stu_rich_03") as ChildSummaryMapper.MapResult.Success).summary

        var diaryOpened = false
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        HomeScreen(
                            children = listOf(rich),
                            selectedChildIndex = 0,
                            isHindi = false,
                            onSelectChild = {},
                            onOpenAttendance = {},
                            onOpenFees = {},
                            onOpenNotices = {},
                            onOpenResults = {},
                            onOpenDiary = { diaryOpened = true },
                            isDemoSession = false,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_card_diary").performScrollTo().performClick()
        assertTrue(diaryOpened)
        composeRule.onNodeWithTag("home_transport_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Vehicle No.: UP32-AB-1234").assertIsDisplayed()
    }

    @Test
    fun `attendance recentDays renders neutral unknown HD chip at 320dp 1_3x`() {
        val rich = (ChildSummaryMapper.map(loadFixtureMap("childSummary_rich.json"), "stu_rich_03") as ChildSummaryMapper.MapResult.Success).summary

        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        AttendanceScreen(
                            summary = rich.attendanceSummary,
                            canGoPrev = false,
                            canGoNext = false,
                            isHindi = false,
                            onPrevMonth = {},
                            onNextMonth = {},
                            isDemoSession = false,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("attendance_recent_day_chip_4").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("HD", substring = true).assertIsDisplayed()
    }

    @Test
    fun `fees hides fabricated paid card renders pending months and fee policy`() {
        val feePolicy = (ChildSummaryMapper.map(loadFixtureMap("childSummary_fee_policy.json"), "stu_fee_04") as ChildSummaryMapper.MapResult.Success).summary

        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        FeesScreen(
                            feesSummary = feePolicy.feesSummary,
                            isHindi = false,
                            onReceiptViewCompleted = {},
                            isDemoSession = false,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fees_paid_card").assertDoesNotExist()
        composeRule.onNodeWithText("₹5,850").assertIsDisplayed()
        composeRule.onNodeWithTag("fees_pending_months_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fees_policy_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `results renders fractional totalObtained without truncation`() {
        val rich = (ChildSummaryMapper.map(loadFixtureMap("childSummary_rich.json"), "stu_rich_03") as ChildSummaryMapper.MapResult.Success).summary

        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        ResultsScreen(
                            results = rich.results,
                            isHindi = false,
                            onResultDetailClosed = {},
                            isDemoSession = false,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Total Score: 88.5% • 442.5 / 500").assertIsDisplayed()
    }

    @Test
    fun `diary renders structured HW CW lines cleanly when opened with initialSegment 1`() {
        val rich = (ChildSummaryMapper.map(loadFixtureMap("childSummary_rich.json"), "stu_rich_03") as ChildSummaryMapper.MapResult.Success).summary

        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        NoticesAndDiaryScreen(
                            notices = rich.latestNotices,
                            diaryEntries = rich.diaryEntries,
                            isHindi = false,
                            onOpenNoticeDetail = {},
                            onOpenDiaryDetail = {},
                            isDemoSession = false,
                            initialSegment = 1,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("HW:").assertIsDisplayed()
        composeRule.onNodeWithText("CW:").assertIsDisplayed()
    }

    @Test
    fun `profile displays link check in release builds and active child badge`() {
        val active = (ChildSummaryMapper.map(loadFixtureMap("childSummary_active.json"), "stu_active_01") as ChildSummaryMapper.MapResult.Success).summary
        var linkCheckOpened = false
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        ProfileSettingsScreen(
                            user = null,
                            children = listOf(active),
                            language = AppLanguage.ENGLISH,
                            themeMode = ThemeMode.LIGHT,
                            isHindi = false,
                            onBack = {},
                            onLanguageChange = {},
                            onThemeChange = {},
                            onSignOut = {},
                            onOpenDeleteRequest = {},
                            onOpenPrivacyPolicy = {},
                            onOpenTerms = {},
                            isDebugBuild = false,
                            isDemoSession = false,
                            onOpenLinkCheck = { linkCheckOpened = true },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_child_status_stu_active_01").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("profile_link_check_button"))
        composeRule.onNodeWithTag("profile_link_check_button").performClick()
        assertTrue(linkCheckOpened)
    }

    @Test
    fun `LinkCheckScreen displays failure card and invokes share with PII-free report`() {
        val fakeGateway = object : LinkCheckGateway {
            override fun resolveDatabaseId(): String = "db_1"
            override suspend fun fetchRemoteUseFirestoreFlag(): Boolean = false
            override suspend fun queryChildSummariesCount(uid: String, limit: Int): LinkCheckChildQueryOutcome =
                LinkCheckChildQueryOutcome(count = 0, errorCode = "PERMISSION_DENIED", errorMessage = "Denied")
            override suspend fun getSelectedChildDoc(documentPath: String): LinkCheckDocGetOutcome =
                LinkCheckDocGetOutcome(exists = false)
            override suspend fun getLinkCodeDocNonRedeeming(orgId: String, code: String): LinkCheckCodeGetOutcome =
                LinkCheckCodeGetOutcome(exists = false)
        }
        val runner = LinkCheckRunner(gateway = fakeGateway)
        var sharedText: String? = null

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                Box(modifier = Modifier.width(320.dp)) {
                    LinkCheckScreen(
                        uid = "uid_secret_12345",
                        isDemoUser = false,
                        isOnline = true,
                        isUsingFirestore = false,
                        selectedChildDocumentPath = null,
                        onRunDiagnostics = { code ->
                            runner.runDiagnostics(
                                uid = "uid_secret_12345",
                                isDemoUser = false,
                                isOnline = true,
                                effectiveUsingFirestore = false,
                                selectedChildDocumentPath = null,
                                optionalRawLinkCode = code,
                            )
                        },
                        onBack = {},
                        onShareReport = { sharedText = it },
                        isDemoSession = false,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_check_list")
            .performScrollToNode(hasTestTag("link_check_failure_box"))
        composeRule.onNodeWithTag("link_check_failure_box").assertIsDisplayed()
        composeRule.onNodeWithTag("link_check_list")
            .performScrollToNode(hasTestTag("link_check_share_button"))
        composeRule.onNodeWithTag("link_check_share_button").performClick()
        val captured = checkNotNull(sharedText)
        assertFalse(captured.contains("uid_secret_12345"))
        assertTrue(captured.contains("PERMISSION_DENIED"))
    }
}
