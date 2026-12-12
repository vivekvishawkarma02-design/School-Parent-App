package com.example.parent

import com.example.parent.data.ChildSummaryMapper
import com.example.parent.data.DiaryDueClassifier
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.LibraryLoanDueKind
import com.example.parent.diagnostics.RichFieldsInspector
import com.example.parent.ui.screens.computeOverallCurriculumPercent
import com.example.parent.ui.theme.ParentDisplayFormatters
import java.util.Calendar
import java.util.TimeZone
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CurriculumAndLibraryMapperTest {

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

    @Test
    fun `parses v1-rich-m9 fixture accurately keeping paise and rupees separate`() {
        val raw = loadFixtureMap("v1-rich-m9.json")
        val result = ChildSummaryMapper.map(
            data = raw,
            documentId = "stu_v1_m9_07",
            documentPath = "organisations/org_demo_101/childSummaries/stu_v1_m9_07",
        )
        assertTrue(result is ChildSummaryMapper.MapResult.Success)
        val summary = (result as ChildSummaryMapper.MapResult.Success).summary

        assertEquals(0, summary.m9ParseWarningsCount)
        assertEquals(5, summary.curriculum.size)
        val maths = summary.curriculum[0]
        assertEquals("Mathematics", maths.subject)
        assertEquals(9, maths.completedChapters)
        assertEquals(12, maths.totalChapters)
        assertEquals(75, maths.percentDone)
        assertEquals("Symmetry and Transformations", maths.nextChapterTitle)
        assertEquals("2026-12-24", maths.nextPlannedEnd)

        val sanskrit = summary.curriculum[4]
        assertEquals("Sanskrit", sanskrit.subject)
        assertEquals(0, sanskrit.totalChapters)
        assertEquals(0, sanskrit.percentDone)
        assertTrue(!sanskrit.hasPlan)

        // Overall weighted percent across 33 / 44 chapters = 75%
        assertEquals(75, computeOverallCurriculumPercent(summary.curriculum))

        val library = summary.library
        assertTrue(library != null)
        assertEquals(2, library!!.openCount)
        assertEquals(1, library.overdueCount)
        assertEquals(2, library.openLoans.size)
        assertEquals("The Blue Umbrella", library.openLoans[0].title)
        assertEquals("2026-12-08", library.openLoans[0].dueDate)
        assertTrue(library.openLoans[0].overdue)
        assertEquals(2550L, library.pendingFinePaise)
        assertEquals("₹25.50", ParentDisplayFormatters.formatRupeesFromPaise(library.pendingFinePaise))

        // Fees totalDue remains whole rupees (1800 -> 180000 paise) completely separate
        assertEquals(1800, summary.feesSummary.pendingAmountInr)
        assertEquals("₹1,800", ParentDisplayFormatters.formatRupeesFromPaise(summary.feesSummary.effectiveDuePaise))

        val rawPresence = RichFieldsInspector.fromRawDocument(raw)
        val mappedPresence = RichFieldsInspector.fromChildSummary(summary)
        assertEquals(5, rawPresence.curriculumCount)
        assertEquals(2, rawPresence.libraryOpenCount)
        assertEquals(0, rawPresence.parseWarningsCount)
        assertEquals(rawPresence, mappedPresence)
        assertTrue(mappedPresence.toSummaryLine().contains("curriculum block present (5 subjects)"))
        assertTrue(mappedPresence.toSummaryLine().contains("library block present (open 2)"))
    }

    @Test
    fun `missing curriculum and library fields in older docs degrade cleanly`() {
        val activeRaw = loadFixtureMap("childSummary_active.json")
        val result = ChildSummaryMapper.map(activeRaw, documentId = "stu_active_01")
        assertTrue(result is ChildSummaryMapper.MapResult.Success)
        val summary = (result as ChildSummaryMapper.MapResult.Success).summary

        assertTrue(summary.curriculum.isEmpty())
        assertNull(summary.library)
        assertEquals(0, summary.m9ParseWarningsCount)

        val presence = RichFieldsInspector.fromChildSummary(summary)
        assertEquals(0, presence.curriculumCount)
        assertEquals(-1, presence.libraryOpenCount)
    }

    @Test
    fun `clamps limits negative numbers invalid dates and completed exceeding total`() {
        val overCurriculum = (1..15).map { idx ->
            mapOf(
                "subject" to if (idx == 2) "   " else "Subject $idx",
                "completedChapters" to if (idx == 1) 15 else -3,
                "totalChapters" to if (idx == 1) 10 else if (idx == 3) 0 else 8,
                "percentDone" to if (idx == 1) 140 else if (idx == 3) 50 else -10,
                "nextChapterTitle" to if (idx == 1) 12345 else "Next $idx",
                "nextPlannedEnd" to if (idx == 1) "2026-02-31" else "2026-12-20",
            )
        }
        val overLoans = (1..7).map { idx ->
            mapOf(
                "title" to if (idx == 2) "" else "Book $idx",
                "dueDate" to if (idx == 1) "bad-date" else "2026-12-15",
                "overdue" to if (idx == 1) "yes" else true,
            )
        }
        val payload = mapOf<String, Any?>(
            "schemaVersion" to 1,
            "status" to "ACTIVE",
            "childName" to "Clamp Student",
            "curriculum" to overCurriculum,
            "library" to mapOf(
                "openLoans" to overLoans,
                "openCount" to -5,
                "overdueCount" to -2,
                "pendingFinePaise" to -900L,
            ),
        )

        val mapped = (ChildSummaryMapper.map(payload, documentId = "c_clamp") as ChildSummaryMapper.MapResult.Success).summary
        assertEquals(12, mapped.curriculum.size)
        val first = mapped.curriculum[0]
        assertEquals(10, first.completedChapters)
        assertEquals(10, first.totalChapters)
        assertEquals(100, first.percentDone)
        assertEquals("", first.nextPlannedEnd)

        // idx == 3 had totalChapters == 0, percentDone == 50 -> coerced to 0
        val noPlan = mapped.curriculum.first { it.subject == "Subject 3" }
        assertEquals(0, noPlan.completedChapters)
        assertEquals(0, noPlan.totalChapters)
        assertEquals(0, noPlan.percentDone)

        val lib = mapped.library!!
        assertEquals(5, lib.openLoans.size)
        assertEquals(5, lib.openCount)
        assertEquals(0, lib.overdueCount)
        assertEquals(0L, lib.pendingFinePaise)
        assertEquals("", lib.openLoans[0].dueDate)
        assertTrue(mapped.m9ParseWarningsCount > 0)
    }

    @Test
    fun `DiaryDueClassifier classifies library due badges using Asia Kolkata IST midnight boundaries`() {
        val utc = TimeZone.getTimeZone("UTC")
        // 2026-12-12 20:00 UTC == 2026-12-13 01:30 IST!
        val istDec13EarlyMorningMs = Calendar.getInstance(utc).apply {
            clear()
            set(2026, Calendar.DECEMBER, 12, 20, 0, 0)
        }.timeInMillis

        val dueDec11 = DiaryDueClassifier.classifyLibraryLoanDue("2026-12-11", false, istDec13EarlyMorningMs)
        assertEquals(LibraryLoanDueKind.OVERDUE_DAYS, dueDec11.kind)
        assertEquals(2, dueDec11.dayCount)

        val dueDec12 = DiaryDueClassifier.classifyLibraryLoanDue("2026-12-12", false, istDec13EarlyMorningMs)
        assertEquals(LibraryLoanDueKind.OVERDUE_DAYS, dueDec12.kind)
        assertEquals(1, dueDec12.dayCount)

        val dueDec13 = DiaryDueClassifier.classifyLibraryLoanDue("2026-12-13", false, istDec13EarlyMorningMs)
        assertEquals(LibraryLoanDueKind.DUE_TODAY, dueDec13.kind)

        val dueDec14 = DiaryDueClassifier.classifyLibraryLoanDue("2026-12-14", false, istDec13EarlyMorningMs)
        assertEquals(LibraryLoanDueKind.DUE_TOMORROW, dueDec14.kind)

        val dueDec16 = DiaryDueClassifier.classifyLibraryLoanDue("2026-12-16", false, istDec13EarlyMorningMs)
        assertEquals(LibraryLoanDueKind.DUE_IN_DAYS, dueDec16.kind)
        assertEquals(3, dueDec16.dayCount)

        val missingDateOverdue = DiaryDueClassifier.classifyLibraryLoanDue("", true, istDec13EarlyMorningMs)
        assertEquals(LibraryLoanDueKind.OVERDUE_NO_DATE, missingDateOverdue.kind)
    }

    @Test
    fun `demo data source provides M9 data for primary child and omits for second child`() = runBlocking {
        val children = FakeParentDataSource().children()
        assertTrue(children.size >= 2)
        assertTrue(children[0].curriculum.isNotEmpty())
        assertTrue(children[0].library?.hasDisplayableSummary == true)
        assertTrue(children[1].curriculum.isEmpty())
        assertNull(children[1].library)
    }

    @Test
    fun `400 fixed-seed garbage curriculum and library payloads never crash and obey bounds`() {
        val rng = Random(20261212L)
        repeat(400) { i ->
            val scalars = listOf<Any?>(
                null, "", "abc", -50, 0, 5, 10, 150,
                Long.MIN_VALUE, Long.MAX_VALUE, Double.NaN, Double.POSITIVE_INFINITY,
                "2026-02-31", "2026-12-15", true, listOf(1, 2), mapOf("x" to "y"),
            )
            fun pick() = scalars[rng.nextInt(scalars.size)]

            val rawCurriculum: Any? = when (rng.nextInt(6)) {
                0 -> null
                1 -> "not-a-list"
                2 -> 999
                else -> List(rng.nextInt(20)) {
                    if (rng.nextInt(5) == 0) pick() else mapOf(
                        "subject" to if (rng.nextBoolean()) "Subject $it" else pick(),
                        "completedChapters" to pick(),
                        "totalChapters" to pick(),
                        "percentDone" to pick(),
                        "nextChapterTitle" to pick(),
                        "nextPlannedEnd" to pick(),
                    )
                }
            }
            val rawLibrary: Any? = when (rng.nextInt(6)) {
                0 -> null
                1 -> "not-a-map"
                2 -> listOf(1, 2, 3)
                else -> mapOf(
                    "openLoans" to if (rng.nextInt(4) == 0) pick() else List(rng.nextInt(10)) {
                        if (rng.nextInt(5) == 0) pick() else mapOf(
                            "title" to if (rng.nextBoolean()) "Book $it" else pick(),
                            "dueDate" to pick(),
                            "overdue" to pick(),
                        )
                    },
                    "openCount" to pick(),
                    "overdueCount" to pick(),
                    "pendingFinePaise" to pick(),
                )
            }
            val doc = mapOf<String, Any?>(
                "schemaVersion" to 1,
                "status" to "ACTIVE",
                "childName" to "Fuzz $i",
                "curriculum" to rawCurriculum,
                "library" to rawLibrary,
            )

            val res = ChildSummaryMapper.map(doc, documentId = "fuzz_$i")
            assertTrue(res is ChildSummaryMapper.MapResult.Success)
            val summary = (res as ChildSummaryMapper.MapResult.Success).summary
            assertTrue(summary.curriculum.size <= ChildSummaryMapper.MAX_CURRICULUM)
            summary.curriculum.forEach { subj ->
                assertTrue(subj.completedChapters >= 0)
                assertTrue(subj.totalChapters >= 0)
                assertTrue(subj.completedChapters <= subj.totalChapters)
                assertTrue(subj.percentDone in 0..100)
            }
            summary.library?.let { lib ->
                assertTrue(lib.openLoans.size <= ChildSummaryMapper.MAX_LIBRARY_LOANS)
                assertTrue(lib.openCount >= 0)
                assertTrue(lib.overdueCount >= 0)
                assertTrue(lib.pendingFinePaise >= 0L)
            }
        }
    }
}
