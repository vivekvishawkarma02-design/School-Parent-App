package com.example.parent

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onChild
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.parent.data.AttendanceCalendarBuilder
import com.example.parent.data.ChildSummaryMapper
import com.example.parent.data.DiaryDueBadge
import com.example.parent.data.DiaryDueClassifier
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.NoticeUnreadStore
import com.example.parent.data.ParentChildrenLoadState
import com.example.parent.diagnostics.LinkCheckChildQueryOutcome
import com.example.parent.diagnostics.LinkCheckCodeGetOutcome
import com.example.parent.diagnostics.LinkCheckDocGetOutcome
import com.example.parent.diagnostics.LinkCheckGateway
import com.example.parent.diagnostics.LinkCheckReport
import com.example.parent.diagnostics.LinkCheckRunner
import com.example.parent.diagnostics.LinkCheckStepId
import com.example.parent.diagnostics.LinkCheckStepStatus
import com.example.parent.diagnostics.RichFieldsInspector
import com.example.parent.model.AttendanceDay
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.DiaryKind
import com.example.parent.model.ExamResult
import com.example.parent.model.NoticeItem
import com.example.parent.model.RecentAttendanceDay
import com.example.parent.model.RichFieldsPresence
import com.example.parent.model.SubjectMark
import com.example.parent.ui.screens.AttendanceScreen
import com.example.parent.ui.screens.FeesScreen
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.HomeworkScreen
import com.example.parent.ui.screens.LinkCheckScreen
import com.example.parent.ui.screens.NoticesAndDiaryScreen
import com.example.parent.ui.screens.ResultsScreen
import com.example.parent.util.ParentReportPdfGenerator
import com.example.parent.ui.theme.SchoolParentTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ParentChaptersRichFeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun loadFixtureMap(fileName: String): Map<String, Any?> {
        val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/$fileName")) {
            "Missing test fixture: fixtures/$fileName"
        }
        val text = stream.bufferedReader().use { it.readText() }
        return jsonObjectToMap(JSONObject(text))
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

    private fun demoChildren() = runBlocking {
        val state = FakeParentDataSource().observeChildren("demo_uid").first()
        (state as ParentChildrenLoadState.Success).children
    }

    @Test
    fun `mapper parses childSummary_v1_rich with all optional chapter fields and preserves units`() {
        val raw = loadFixtureMap("childSummary_v1_rich.json")
        val result = ChildSummaryMapper.map(
            data = raw,
            documentId = "stu_v1_rich_06",
            documentPath = "organisations/org_demo_101/childSummaries/stu_v1_rich_06",
        )
        assertTrue(result is ChildSummaryMapper.MapResult.Success)
        val summary = (result as ChildSummaryMapper.MapResult.Success).summary

        // publishedAtMs mapped separately from updatedAtMs
        assertEquals(1797244800000L, summary.child.updatedAtMs)
        assertEquals(1797244900000L, summary.child.publishedAtMs)

        // Attendance recentDays up to 31
        assertEquals(31, summary.attendanceSummary.recentDays.size)
        assertEquals(AttendanceStatus.LEAVE, summary.attendanceSummary.recentDays[8].status)

        // Fees: RUPEES for totalDue and lastReceipts.amount; PAISE for installments and lateFinePaise
        assertEquals(3500, summary.feesSummary.pendingAmountInr)
        assertEquals(350_000L, summary.feesSummary.effectiveDuePaise)
        assertEquals(25_000L, summary.feesSummary.lateFinePaise)
        assertEquals("Counter payments open Mon–Sat, 8:30 AM to 1:30 PM.", summary.feesSummary.policyNote)
        assertEquals(3, summary.feesSummary.installments.size)
        assertEquals(350_000L, summary.feesSummary.installments[0].amountPaise)
        assertTrue(summary.feesSummary.installments[0].paid)
        assertFalse(summary.feesSummary.installments[2].paid)
        assertEquals(10, summary.feesSummary.receipts.size)
        assertEquals(1800, summary.feesSummary.receipts[0].amountInr)
        assertEquals("Nov", summary.feesSummary.receipts[0].forMonths)

        // Results up to 5 with fractional obtained Double preserved
        assertEquals(5, summary.results.size)
        assertEquals(94.5, summary.results[0].subjects[0].obtained, 0.001)
        assertEquals("A+", summary.results[0].subjects[0].grade)
        assertTrue(summary.results[1].subjects.isEmpty())
        assertEquals(44.5, summary.results[3].subjects[0].obtained, 0.001)

        // Notices sorted pinned-first then newest publishedAtMs desc
        assertEquals(3, summary.latestNotices.size)
        assertEquals("n_pinned_old", summary.latestNotices[0].id)
        assertTrue(summary.latestNotices[0].pinned)
        assertEquals("n_newest_unpinned", summary.latestNotices[1].id)
        assertEquals("n_old_unpinned", summary.latestNotices[2].id)

        // Diary kinds & dueDate
        assertEquals(2, summary.diaryEntries.size)
        assertEquals(DiaryKind.HOMEWORK, summary.diaryEntries[0].kind)
        assertEquals("2026-12-15", summary.diaryEntries[0].dueDate)
        assertEquals(DiaryKind.NOTE, summary.diaryEntries[1].kind)
        assertEquals("", summary.diaryEntries[1].dueDate)

        // RichFieldsInspector detects all 7 flags on raw doc and ChildSummary
        val rawPresence = RichFieldsInspector.fromRawDocument(raw)
        assertEquals(
            RichFieldsPresence(
                attendance31 = true,
                receipts10 = true,
                installments = true,
                subjects = true,
                homeworkKind = true,
                pinned = true,
                publishedAt = true,
            ),
            rawPresence,
        )
        assertEquals(rawPresence, RichFieldsInspector.fromChildSummary(summary))
    }

    @Test
    fun `mapper is tolerant when rich optional fields are missing or malformed`() {
        val raw = mapOf(
            "schemaVersion" to 1,
            "status" to "ACTIVE",
            "childName" to "Test Student",
            "className" to "4",
            "publishedAtMs" to "invalid_long",
            "fees" to mapOf(
                "totalDue" to 1200,
                "policyNote" to 42,
                "installments" to listOf(
                    "bad_entry",
                    mapOf("dueDate" to "2026-12-20", "amountPaise" to 50000, "paid" to true),
                ),
                "lastReceipts" to "not_a_list",
            ),
            "results" to listOf(
                mapOf(
                    "examName" to "Unit 1",
                    "subjects" to listOf(mapOf("name" to "EVS", "obtained" to 43.5, "max" to 50)),
                ),
            ),
            "notices" to listOf(
                mapOf("id" to "n1", "title" to "Old Circular", "pinned" to "yes", "publishedAtMs" to -5),
            ),
            "diary" to listOf(
                mapOf("id" to "d1", "date" to "2026-12-10", "kind" to "UNKNOWN_KIND", "shortText" to "Read poem"),
            ),
        )
        val result = ChildSummaryMapper.map(
            data = raw,
            documentId = "stu_legacy",
            documentPath = "organisations/o/childSummaries/stu_legacy",
        )
        assertTrue(result is ChildSummaryMapper.MapResult.Success)
        val summary = (result as ChildSummaryMapper.MapResult.Success).summary
        assertEquals(null, summary.child.publishedAtMs)
        assertEquals("", summary.feesSummary.policyNote)
        assertEquals(1, summary.feesSummary.installments.size)
        assertEquals(50000L, summary.feesSummary.installments[0].amountPaise)
        assertTrue(summary.feesSummary.installments[0].paid)
        assertEquals(1, summary.results.size)
        assertEquals(43.5, summary.results[0].subjects[0].obtained, 0.001)
        assertEquals(1, summary.latestNotices.size)
        assertFalse(summary.latestNotices[0].pinned)
        assertEquals(null, summary.latestNotices[0].publishedAtMs)
        assertEquals(DiaryKind.UNSPECIFIED, summary.diaryEntries[0].kind)
    }

    @Test
    fun `NoticeUnreadStore isolates per uid and childId, caps at 200 ids, and supports markAllRead`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_unread_store_${System.nanoTime()}", Context.MODE_PRIVATE)
        val store = NoticeUnreadStore(prefs)

        assertTrue(store.isUnread("u1", "c1", "n1"))
        store.markRead("u1", "c1", "n1")
        assertFalse(store.isUnread("u1", "c1", "n1"))
        assertTrue(store.isUnread("u1", "c2", "n1"))
        assertTrue(store.isUnread("u2", "c1", "n1"))

        val notices = listOf("n1", "n2", "n3").map { nid ->
            NoticeItem(
                id = nid,
                titleHi = nid,
                titleEn = nid,
                bodyHi = nid,
                bodyEn = nid,
                dateLabel = "2026-12-10",
                isImportant = false,
                categoryHi = "",
                categoryEn = "",
            )
        }
        assertEquals(2, store.unreadCount("u1", "c1", notices))
        store.markAllRead("u1", "c1", notices.map { it.id })
        assertEquals(0, store.unreadCount("u1", "c1", notices))

        val manyIds = (1..250).map { "notice_$it" }
        store.markAllRead("u1", "c1", manyIds)
        val retained = store.readIds("u1", "c1")
        assertEquals(NoticeUnreadStore.MAX_STORED_IDS, retained.size)
        assertFalse("notice_1" in retained)
        assertTrue("notice_250" in retained)
    }

    @Test
    fun `DiaryDueClassifier classifies overdue, today, tomorrow, future, and blank dates with local timezone`() {
        val tz = TimeZone.getTimeZone("Asia/Kolkata")
        val cal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 10, 14, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = cal.timeInMillis

        assertEquals(DiaryDueBadge.OVERDUE, DiaryDueClassifier.classifyDueDate("2026-12-09", nowMs, tz))
        assertEquals(DiaryDueBadge.DUE_TODAY, DiaryDueClassifier.classifyDueDate("2026-12-10", nowMs, tz))
        assertEquals(DiaryDueBadge.DUE_TOMORROW, DiaryDueClassifier.classifyDueDate("2026-12-11", nowMs, tz))
        assertEquals(DiaryDueBadge.NONE, DiaryDueClassifier.classifyDueDate("2026-12-12", nowMs, tz))
        assertEquals(DiaryDueBadge.NONE, DiaryDueClassifier.classifyDueDate("", nowMs, tz))
        assertEquals(DiaryDueBadge.NONE, DiaryDueClassifier.classifyDueDate("not-a-date", nowMs, tz))
    }

    @Test
    fun `AttendanceCalendarBuilder creates calendar grid only for 7 or more recentDays`() {
        val fewDays = (1..5).map { d ->
            RecentAttendanceDay("2026-12-0$d", "P", AttendanceStatus.PRESENT)
        }
        val shortSummary = AttendanceSummary(
            childId = "c1",
            monthKey = "2026-12",
            monthLabelHi = "दिसंबर 2026",
            monthLabelEn = "December 2026",
            todayStatus = AttendanceStatus.PRESENT,
            presentCount = 5,
            absentCount = 0,
            leaveCount = 0,
            holidayCount = 0,
            percentage = 100,
            firstDayOffset = 1,
            days = emptyList(),
            recentDays = fewDays,
        )
        assertFalse(AttendanceCalendarBuilder.shouldShowCalendarFromRecentDays(shortSummary.recentDays))
        assertTrue(AttendanceCalendarBuilder.buildGrids(shortSummary).isEmpty())

        val richDays = (1..31).map { d ->
            val st = if (d % 7 == 0) AttendanceStatus.HOLIDAY else AttendanceStatus.PRESENT
            RecentAttendanceDay(
                date = "2026-12-${d.toString().padStart(2, '0')}",
                rawStatus = if (st == AttendanceStatus.HOLIDAY) "H" else "P",
                status = st,
            )
        }
        val fullSummary = shortSummary.copy(recentDays = richDays)
        assertTrue(AttendanceCalendarBuilder.shouldShowCalendarFromRecentDays(fullSummary.recentDays))
        val grids = AttendanceCalendarBuilder.buildGrids(fullSummary)
        assertEquals(1, grids.size)
        assertEquals("2026-12", grids.first().monthKey)
        assertEquals(31, grids.first().days.size)
        // Dec 1, 2026 was Tuesday -> Monday-first offset is 1
        assertEquals(1, grids.first().firstDayOffset)
    }

    @Test
    fun `LinkCheckRunner surfaces richFields with zero extra reads and includes them in shareable report`() = runTest {
        val richRaw = loadFixtureMap("childSummary_v1_rich.json")
        var docGetCalls = 0
        val gateway = object : LinkCheckGateway {
            override fun resolveDatabaseId(): String = "ai-studio-android-cpirepor-c096c7ab-e70c-4a6e-a857-45480b7c6954"

            override suspend fun fetchRemoteUseFirestoreFlag(): Boolean = true

            override suspend fun queryChildSummariesCount(uid: String, limit: Int) = LinkCheckChildQueryOutcome(
                count = 1,
            )

            override suspend fun getSelectedChildDoc(documentPath: String): LinkCheckDocGetOutcome {
                docGetCalls++
                return LinkCheckDocGetOutcome(
                    exists = true,
                    statusField = "ACTIVE",
                    schemaVersion = 1,
                    updatedAtMs = 1797244800000L,
                    richFields = RichFieldsInspector.fromRawDocument(richRaw),
                )
            }

            override suspend fun getLinkCodeDocNonRedeeming(orgId: String, code: String) =
                LinkCheckCodeGetOutcome(exists = false)
        }
        val runner = LinkCheckRunner(gateway)
        val report = runner.runDiagnostics(
            uid = "uid_parent_01",
            isDemoUser = false,
            isOnline = true,
            effectiveUsingFirestore = true,
            selectedChildDocumentPath = "organisations/org_demo_101/childSummaries/stu_v1_rich_06",
            optionalRawLinkCode = "",
        )
        assertEquals(1, docGetCalls)
        assertTrue(report.readsUsed <= report.maxReads)
        assertNotNull(report.richFields)
        val rf = requireNotNull(report.richFields)
        assertTrue(rf.attendance31)
        assertTrue(rf.installments)
        assertTrue(rf.publishedAt)
        assertEquals(
            LinkCheckStepStatus.PASS,
            report.steps.first { it.id == LinkCheckStepId.SELECTED_CHILD_DOC }.status,
        )
        val reportText = report.toShareableReport()
        assertTrue(reportText.contains("RichFields:"))
        assertTrue(reportText.contains("attendance31"))
        assertTrue(reportText.contains("installments"))
    }

    @Test
    fun `HomeScreen shows stale chip when publishedAtMs is over 48h old and hides when fresh`() {
        val baseSummary = demoChildren().first()
        val fixedNowMs = 1_800_000_000_000L
        val staleSummary = baseSummary.copy(
            child = baseSummary.child.copy(
                updatedAtMs = fixedNowMs - (72L * 3_600_000L),
                publishedAtMs = fixedNowMs - (72L * 3_600_000L),
            ),
        )
        var showStale by mutableStateOf(true)

        composeRule.setContent {
            val active = if (showStale) {
                staleSummary
            } else {
                baseSummary.copy(
                    child = baseSummary.child.copy(
                        updatedAtMs = fixedNowMs - 60_000L,
                        publishedAtMs = fixedNowMs - 60_000L,
                    ),
                )
            }
            SchoolParentTheme(darkTheme = true, isHindi = false) {
                CompositionLocalProvider(
                    LocalDensity provides Density(density = 2f, fontScale = 1.3f),
                ) {
                    Box(modifier = Modifier.width(320.dp).fillMaxHeight()) {
                        HomeScreen(
                            children = listOf(active),
                            selectedChildIndex = 0,
                            isHindi = false,
                            onSelectChild = {},
                            onOpenAttendance = {},
                            onOpenFees = {},
                            onOpenNotices = {},
                            onOpenResults = {},
                            unreadNoticesCount = 2,
                            nowMsProvider = { fixedNowMs },
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_stale_data_chip"))
        composeRule.onNodeWithTag("home_stale_data_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_card_notice"))
        composeRule.onNodeWithTag("home_notices_unread_badge", useUnmergedTree = true).assertIsDisplayed()

        composeRule.runOnUiThread { showStale = false }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodes(hasTestTag("home_stale_data_chip")).fetchSemanticsNodes().size)
    }

    @Test
    fun `HomeworkScreen filters All Homework Notes, shows due badges and date groups`() {
        val tz = TimeZone.getDefault()
        val nowCal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 14, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = nowCal.timeInMillis

        val entries = listOf(
            DiaryEntry(
                id = "hw_1",
                assignedDate = "2026-12-14",
                dueDate = "2026-12-13",
                subjectEn = "Maths",
                subjectHi = "गणित",
                titleEn = "Algebra Worksheet",
                titleHi = "बीजगणित कार्यपत्रक",
                descriptionEn = "HW: Complete Ex 8.2 • CW: Linear equations",
                descriptionHi = "HW: अभ्यास 8.2 पूरा करें • CW: रैखिक समीकरण",
                kind = DiaryKind.HOMEWORK,
            ),
            DiaryEntry(
                id = "note_1",
                assignedDate = "2026-12-14",
                dueDate = "",
                subjectEn = "Assembly",
                subjectHi = "प्रार्थना सभा",
                titleEn = "Art Exhibition Note",
                titleHi = "कला प्रदर्शनी नोट",
                descriptionEn = "Bring sketchbook on Friday.",
                descriptionHi = "शुक्रवार को स्केचबुक लाएँ।",
                kind = DiaryKind.NOTE,
            ),
            DiaryEntry(
                id = "legacy_1",
                assignedDate = "2026-12-12",
                dueDate = "2026-12-15",
                subjectEn = "English",
                subjectHi = "अंग्रेजी",
                titleEn = "Reading Practice",
                titleHi = "पठन अभ्यास",
                descriptionEn = "Read chapter 4.",
                descriptionHi = "अध्याय 4 पढ़ें।",
                kind = DiaryKind.UNSPECIFIED,
            ),
        )

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false) {
                CompositionLocalProvider(
                    LocalDensity provides Density(density = 2f, fontScale = 1.3f),
                ) {
                    Box(modifier = Modifier.width(320.dp).fillMaxHeight()) {
                        HomeworkScreen(
                            diaryEntries = entries,
                            isHindi = false,
                            onBack = {},
                            onOpenDiaryDetail = {},
                            nowMsProvider = { nowMs },
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("homework_header").assertIsDisplayed()
        composeRule.onNodeWithTag("homework_list")
            .performScrollToNode(hasTestTag("homework_group_overdue"))
        composeRule.onNodeWithTag("homework_group_overdue").assertIsDisplayed()
        composeRule.onNodeWithTag("homework_list")
            .performScrollToNode(hasTestTag("homework_card_hw_1"))
        composeRule.onNodeWithTag("homework_card_hw_1").assertIsDisplayed()
        composeRule.onNodeWithTag("homework_due_badge_hw_1", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("homework_list")
            .performScrollToNode(hasTestTag("homework_filter_homework"))
        composeRule.onNodeWithTag("homework_filter_homework").performClick()
        composeRule.onNodeWithTag("homework_list")
            .performScrollToNode(hasTestTag("homework_card_hw_1"))
        composeRule.onNodeWithTag("homework_card_hw_1").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodes(hasTestTag("homework_card_note_1")).fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("homework_list")
            .performScrollToNode(hasTestTag("homework_filter_notes"))
        composeRule.onNodeWithTag("homework_filter_notes").performClick()
        composeRule.onNodeWithTag("homework_list")
            .performScrollToNode(hasTestTag("homework_group_today"))
        composeRule.onNodeWithTag("homework_group_today").assertIsDisplayed()
        composeRule.onNodeWithTag("homework_list")
            .performScrollToNode(hasTestTag("homework_card_note_1"))
        composeRule.onNodeWithTag("homework_card_note_1").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodes(hasTestTag("homework_card_hw_1")).fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("homework_list")
            .performScrollToNode(hasTestTag("homework_filter_all"))
        composeRule.onNodeWithTag("homework_filter_all").performClick()
        composeRule.onNodeWithTag("homework_list")
            .performScrollToNode(hasTestTag("homework_card_legacy_1"))
        composeRule.onNodeWithTag("homework_kind_badge_legacy_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("homework_due_badge_legacy_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("homework_card_legacy_1")
            .assertTextContains("Diary", substring = true)
        composeRule.onNodeWithTag("homework_card_legacy_1")
            .assertTextContains("Due tomorrow", substring = true)
    }

    @Test
    fun `FeesScreen renders installments from paise, policyNote, all-dues-cleared, receipt forMonths, and zero pay buttons`() {
        val children = demoChildren()
        val richSummary = children[0].feesSummary
        val clearedSummary = children[1].feesSummary

        var showCleared by mutableStateOf(false)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, isHindi = false) {
                CompositionLocalProvider(
                    LocalDensity provides Density(density = 2f, fontScale = 1.3f),
                ) {
                    Box(modifier = Modifier.width(320.dp).fillMaxHeight()) {
                        FeesScreen(
                            feesSummary = if (showCleared) clearedSummary else richSummary,
                            isHindi = false,
                            onReceiptViewCompleted = {},
                        )
                    }
                }
            }
        }

        // Read-only invariant: zero Pay Now / Razorpay buttons
        composeRule.onAllNodesWithText("Pay Now", substring = true, ignoreCase = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Razorpay", substring = true, ignoreCase = true).assertCountEquals(0)

        composeRule.onNodeWithTag("fees_list").performScrollToNode(hasTestTag("fees_policy_note_text"))
        composeRule.onNodeWithTag("fees_policy_note_text").assertIsDisplayed()

        composeRule.onNodeWithTag("fees_list").performScrollToNode(hasTestTag("fees_installments_card"))
        composeRule.onNodeWithTag("fees_installments_card").assertIsDisplayed()
        composeRule.onNodeWithTag("fees_installment_status_0", useUnmergedTree = true)
            .onChild()
            .assertTextContains("Paid", substring = true)
        composeRule.onNodeWithTag("fees_installment_status_3", useUnmergedTree = true)
            .onChild()
            .assertTextContains("Pending", substring = true)

        val firstReceipt = richSummary.receipts.first()
        composeRule.onNodeWithTag("fees_list")
            .performScrollToNode(hasTestTag("view_receipt_button_${firstReceipt.receiptId}"))
        composeRule.onNodeWithTag("view_receipt_button_${firstReceipt.receiptId}").performClick()
        composeRule.onNodeWithTag("receipt_detail_dialog").assertIsDisplayed()
        composeRule.onNode(
            hasText(firstReceipt.forMonths, substring = true) and
                hasAnyAncestor(hasTestTag("receipt_detail_dialog")),
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("receipt_detail_close_button").performClick()

        composeRule.runOnUiThread { showCleared = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fees_list")
            .performScrollToNode(hasTestTag("fees_all_dues_cleared_chip"))
        composeRule.onNodeWithTag("fees_all_dues_cleared_chip").assertIsDisplayed()
    }

    @Test
    fun `NoticesAndDiaryScreen sorts pinned first, displays unread dots, and Mark all read clears them`() {
        val notices = listOf(
            NoticeItem(
                id = "n_older",
                titleHi = "पुरानी सूचना",
                titleEn = "Older Notice",
                bodyHi = "पुराना विवरण",
                bodyEn = "Old body",
                dateLabel = "2026-12-01",
                isImportant = false,
                categoryHi = "सामान्य",
                categoryEn = "General",
                pinned = false,
                publishedAtMs = 1796083200000L,
            ),
            NoticeItem(
                id = "n_pinned",
                titleHi = "पिन की गई परीक्षा मार्गदर्शिका",
                titleEn = "Pinned Exam Guidelines",
                bodyHi = "बैठने की योजना का पालन करें।",
                bodyEn = "Follow seating plan.",
                dateLabel = "2026-11-15",
                isImportant = true,
                categoryHi = "महत्वपूर्ण",
                categoryEn = "Important",
                pinned = true,
                publishedAtMs = 1794700800000L,
            ),
        )
        var readIds by mutableStateOf(emptySet<String>())

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false) {
                NoticesAndDiaryScreen(
                    notices = notices,
                    diaryEntries = emptyList(),
                    isHindi = false,
                    onOpenNoticeDetail = {},
                    onOpenDiaryDetail = {},
                    readNoticeIds = readIds,
                    onMarkAllRead = { readIds = notices.map { it.id }.toSet() },
                    onOpenHomework = {},
                )
            }
        }

        composeRule.onNodeWithTag("notice_pinned_badge_n_pinned", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("notice_unread_dot_n_pinned", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("notices_mark_all_read_button").performClick()
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodes(hasTestTag("notice_unread_dot_n_pinned"), useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodes(hasTestTag("notice_unread_dot_n_older"), useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun `AttendanceScreen renders month calendar grid from 31 recentDays`() {
        val days31 = (1..31).map { d ->
            val st = if (d == 3) AttendanceStatus.ABSENT else AttendanceStatus.PRESENT
            RecentAttendanceDay(
                date = "2026-12-${d.toString().padStart(2, '0')}",
                rawStatus = if (st == AttendanceStatus.ABSENT) "A" else "P",
                status = st,
            )
        }
        val summary = AttendanceSummary(
            childId = "c1",
            monthKey = "2026-12",
            monthLabelHi = "दिसंबर 2026",
            monthLabelEn = "December 2026",
            todayStatus = AttendanceStatus.PRESENT,
            presentCount = 25,
            absentCount = 1,
            leaveCount = 0,
            holidayCount = 5,
            percentage = 96,
            firstDayOffset = 1,
            days = emptyList<AttendanceDay>(),
            recentDays = days31,
        )

        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, isHindi = false) {
                AttendanceScreen(
                    summary = summary,
                    canGoPrev = false,
                    canGoNext = false,
                    isHindi = false,
                    onPrevMonth = {},
                    onNextMonth = {},
                )
            }
        }

        composeRule.onNodeWithTag("attendance_list")
            .performScrollToNode(hasTestTag("attendance_recent_calendar_grid"))
        composeRule.onNodeWithTag("attendance_recent_calendar_grid").assertIsDisplayed()
        composeRule.onNodeWithText("A", substring = false).assertIsDisplayed()
    }

    @Test
    fun `ResultsScreen displays fractional scores cleanly and shows Marks not published yet when subjects empty`() {
        val results = listOf(
            ExamResult(
                resultId = "res_frac",
                examNameHi = "यूनिट टेस्ट 2",
                examNameEn = "Unit Test 2",
                termLabel = "2026-12-05",
                grade = "A+",
                percentage = 89.0,
                remarksHi = "निरंतर सटीकता।",
                remarksEn = "Consistent accuracy.",
                subjects = listOf(SubjectMark("गणित", "Maths", 44.5, 50, "A+")),
                totalObtained = 44.5,
                totalMax = 50,
                passed = true,
            ),
            ExamResult(
                resultId = "res_pending",
                examNameHi = "सत्र परीक्षा मसौदा",
                examNameEn = "Term Exam Draft",
                termLabel = "2026-12-10",
                grade = "—",
                percentage = 0.0,
                remarksHi = "",
                remarksEn = "",
                subjects = emptyList(),
                totalObtained = 0.0,
                totalMax = 100,
                passed = true,
            ),
        )

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false) {
                ResultsScreen(
                    results = results,
                    isHindi = false,
                    onResultDetailClosed = {},
                )
            }
        }

        composeRule.onNodeWithTag("results_list")
            .performScrollToNode(hasTestTag("results_share_full_report_button"))
        composeRule.onNodeWithTag("results_share_full_report_button").assertIsDisplayed()
        composeRule.onNodeWithTag("results_list")
            .performScrollToNode(hasTestTag("result_marks_unpublished_res_pending"))
        composeRule.onNodeWithTag("result_marks_unpublished_res_pending").assertIsDisplayed()
        composeRule.onNodeWithTag("results_list")
            .performScrollToNode(hasTestTag("open_result_button_res_frac"))
        composeRule.onNodeWithTag("open_result_button_res_frac").performClick()
        composeRule.onNodeWithTag("result_detail_dialog").assertIsDisplayed()
        composeRule.onAllNodesWithText("44.5 / 50", substring = true)[0].assertIsDisplayed()
    }

    @Test
    fun `LinkCheckScreen displays rich fields inspection card and status chips`() {
        val presence = RichFieldsPresence(
            attendance31 = true,
            receipts10 = true,
            installments = false,
            subjects = true,
            homeworkKind = true,
            pinned = true,
            publishedAt = true,
        )

        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, isHindi = false) {
                LinkCheckScreen(
                    uid = "uid_123",
                    isDemoUser = false,
                    isOnline = true,
                    isUsingFirestore = true,
                    selectedChildDocumentPath = "organisations/org_1/childSummaries/c_1",
                    onRunDiagnostics = {
                        LinkCheckReport(
                            executedAtMs = 1L,
                            appVersion = "1.0",
                            databaseId = "db_1",
                            readsUsed = 2,
                            maxReads = 6,
                            steps = emptyList(),
                            richFields = presence,
                        )
                    },
                    onBack = {},
                    selectedChildRichFields = presence,
                )
            }
        }

        composeRule.onNodeWithTag("link_check_list")
            .performScrollToNode(hasTestTag("link_check_rich_fields_card"))
        composeRule.onNodeWithTag("link_check_rich_fields_card").assertIsDisplayed()
        composeRule.onNodeWithTag("link_check_rich_fields_text").assertTextContains("attendance31", substring = true)
        composeRule.onNodeWithTag("link_check_rich_chip_installments").assertIsDisplayed()
        composeRule.onNodeWithTag("link_check_rich_chip_homework_kind").assertIsDisplayed()
    }

    @Test
    fun parentPdfGeneratorProducesValidPdfHeaderEofAndEligibilityMath() {
        val result = ExamResult(
            resultId = "ex_mid",
            examNameHi = "अर्धवार्षिक परीक्षा",
            examNameEn = "Mid-Term Examination",
            termLabel = "Term 1",
            grade = "A1",
            percentage = 92.5,
            remarksHi = "उत्कृष्ट प्रदर्शन",
            remarksEn = "Consistent excellence across STEM subjects.",
            subjects = listOf(
                SubjectMark(subjectHi = "गणित", subjectEn = "Mathematics", obtained = 95.0, maxMarks = 100, grade = "A1"),
                SubjectMark(subjectHi = "विज्ञान", subjectEn = "Science", obtained = 90.0, maxMarks = 100, grade = "A1"),
            ),
            totalObtained = 185.0,
            totalMax = 200,
            passed = true,
        )
        val resultPdf = ParentReportPdfGenerator.buildExamResultPdfBytes(
            childName = "Aarav Sharma",
            schoolName = "Apex Public School",
            classLabel = "Class 8-A",
            result = result,
        )
        val resultText = resultPdf.toString(Charsets.US_ASCII)
        assertTrue(resultText.startsWith("%PDF-1.4"))
        assertTrue(resultText.trimEnd().endsWith("%%EOF"))
        assertTrue(resultText.contains("Mid-Term Examination"))
        assertTrue(resultText.contains("Mathematics"))

        val feeSummary = com.example.parent.model.FeesSummary(
            childId = "c_1",
            pendingAmountInr = 2500,
            paidTotalInr = 7500,
            dueDateLabel = "2027-01-10",
            receipts = listOf(
                com.example.parent.model.FeeReceipt(
                    receiptId = "REC-104",
                    titleHi = "Q3 ट्यूशन शुल्क",
                    titleEn = "Q3 Tuition Fee",
                    amountInr = 7500,
                    dateLabel = "2026-12-01",
                    paymentModeHi = "यूपीआई",
                    paymentModeEn = "UPI",
                    isPaid = true,
                )
            ),
        )
        val feePdf = ParentReportPdfGenerator.buildFeeStatementPdfBytes(
            childName = "Aarav Sharma",
            schoolName = "Apex Public School",
            summary = feeSummary,
            currencyFormatter = { paise -> "Rs. ${paise / 100L}" },
        ).toString(Charsets.US_ASCII)
        assertTrue(feePdf.startsWith("%PDF-1.4"))
        assertTrue(feePdf.contains("REC-104"))
        assertTrue(feePdf.contains("Rs. 2500"))

        val eligibleSummary = AttendanceSummary(
            childId = "c_1",
            monthKey = "2026-12",
            monthLabelHi = "दिसंबर",
            monthLabelEn = "December",
            todayStatus = AttendanceStatus.PRESENT,
            presentCount = 17,
            absentCount = 3,
            leaveCount = 0,
            holidayCount = 2,
            percentage = 85,
            firstDayOffset = 0,
            days = emptyList(),
        )
        val onTrack = ParentReportPdfGenerator.calculateAttendanceEligibility(eligibleSummary, targetPct = 75)
        assertEquals(1, onTrack.statusKind)
        assertTrue(onTrack.safeAbsencesRemaining >= 2)

        val lowSummary = eligibleSummary.copy(presentCount = 12, absentCount = 8, percentage = 60)
        val recovery = ParentReportPdfGenerator.calculateAttendanceEligibility(lowSummary, targetPct = 75)
        assertEquals(-1, recovery.statusKind)
        assertEquals(12, recovery.neededConsecutivePresent)

        val attPdf = ParentReportPdfGenerator.buildAttendanceReportPdfBytes(
            childName = "Aarav Sharma",
            schoolName = "Apex Public School",
            summary = eligibleSummary,
            targetPct = 75,
        ).toString(Charsets.US_ASCII)
        assertTrue(attPdf.startsWith("%PDF-1.4"))
        assertTrue(attPdf.contains("75% Exam Eligibility Check"))

        val hwPdf = com.example.parent.util.ParentSchedulePdfExports.buildWeeklyHomeworkPdfBytes(
            childName = "Aarav Sharma",
            schoolName = "Apex Public School",
            classLabel = "Class 8-A",
            entries = listOf(
                com.example.parent.model.DiaryEntry(
                    id = "d_1",
                    subjectHi = "गणित",
                    subjectEn = "Mathematics",
                    titleHi = "अभ्यास 4.2",
                    titleEn = "Practice Exercise 4.2",
                    descriptionHi = "प्रश्न 1 से 10 हल करें।",
                    descriptionEn = "Solve questions 1 to 10 in fair notebook.",
                    assignedDate = "2026-12-27",
                    dueDate = "2026-12-29",
                    hasAttachment = false,
                )
            ),
            doneIds = setOf("d_1"),
        ).toString(Charsets.US_ASCII)
        assertTrue(hwPdf.startsWith("%PDF-1.4"))
        assertTrue(hwPdf.trimEnd().endsWith("%%EOF"))
        assertTrue(hwPdf.contains("Practice Exercise 4.2"))

        val noticePdf = com.example.parent.util.ParentSchedulePdfExports.buildNoticeCircularPdfBytes(
            childName = "Aarav Sharma",
            schoolName = "Apex Public School",
            notice = com.example.parent.model.NoticeItem(
                id = "n_101",
                titleHi = "शीतकालीन अवकाश सूचना",
                titleEn = "Winter Vacation Schedule",
                bodyHi = "विद्यालय 1 से 10 जनवरी बंद रहेगा।",
                bodyEn = "School remains closed from Jan 1 to Jan 10.",
                categoryHi = "परिपत्र",
                categoryEn = "Circular",
                dateLabel = "2026-12-27",
                isImportant = true,
            ),
            acknowledged = true,
        ).toString(Charsets.US_ASCII)
        assertTrue(noticePdf.startsWith("%PDF-1.4"))
        assertTrue(noticePdf.contains("ACKNOWLEDGED BY PARENT"))
        assertTrue(noticePdf.contains("Winter Vacation Schedule"))

        val calendarPdf = com.example.parent.util.ParentSchedulePdfExports.buildCalendarPdfBytes(
            childName = "Aarav Sharma",
            schoolName = "Apex Public School",
            items = listOf(
                com.example.parent.model.CalendarItem(
                    title = "Annual Science Fair",
                    kind = com.example.parent.model.CalendarKind.EVENT,
                    dateIso = "2026-12-28",
                )
            ),
        ).toString(Charsets.US_ASCII)
        assertTrue(calendarPdf.startsWith("%PDF-1.4"))
        assertTrue(calendarPdf.contains("Annual Science Fair"))
    }
}
