package com.example.parent

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.parent.data.ChildSummaryMapper
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.HomeworkKindFilter
import com.example.parent.data.HomeworkSummaryFilter
import com.example.parent.data.LearningScheduleHelpers
import com.example.parent.data.NoticeUnreadStore
import com.example.parent.data.PreferencesRepository
import com.example.parent.data.TimetableCalendarMapper
import com.example.parent.diagnostics.RichFieldsInspector
import com.example.parent.model.CalendarItem
import com.example.parent.model.CalendarKind
import com.example.parent.model.DiaryEntry
import com.example.parent.model.DiaryKind
import com.example.parent.model.TimetableDay
import com.example.parent.model.TimetablePeriod
import com.example.parent.ui.theme.SubjectPalette
import java.io.File
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LearningMapperAndScheduleTest {

    private fun loadFixtureMap(fileName: String): Map<String, Any?> {
        val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/$fileName")) {
            "Missing test fixture: fixtures/$fileName"
        }
        return jsonObjectToMap(JSONObject(stream.bufferedReader().use { it.readText() }))
    }

    private fun jsonObjectToMap(obj: JSONObject): Map<String, Any?> {
        val map = LinkedHashMap<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[k] = convertJsonValue(obj.get(k))
        }
        return map
    }

    private fun convertJsonValue(value: Any?): Any? = when (value) {
        null, JSONObject.NULL -> null
        is JSONObject -> jsonObjectToMap(value)
        is JSONArray -> List(value.length()) { idx -> convertJsonValue(value.get(idx)) }
        else -> value
    }

    private fun istMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
            clear()
            set(year, month - 1, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun contrastRatio(fg: Color, bg: Color): Double {
        fun lum(c: Color): Double {
            fun ch(v: Float): Double {
                val d = v.toDouble()
                return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
            }
            return 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
        }
        val l1 = lum(fg)
        val l2 = lum(bg)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    @Test
    fun `parses v1-rich-m17 fixture with Mon-Sat timetable, 5 calendar kinds, and 60 diary entries`() {
        val raw = loadFixtureMap("v1-rich-m17.json")
        val result = ChildSummaryMapper.map(raw, documentId = "stu_v1_m17_01")
        assertTrue(result is ChildSummaryMapper.MapResult.Success)
        val summary = (result as ChildSummaryMapper.MapResult.Success).summary

        assertEquals(0, summary.m9ParseWarningsCount)
        val tt = checkNotNull(summary.timetable)
        assertEquals(6, tt.days.size)
        assertEquals(listOf(1, 2, 3, 4, 5, 6), tt.days.map { it.day })
        assertTrue(tt.days.first().periods[2].breakAfter)
        assertEquals("Mathematics", tt.days.first().periods.first().subject)

        assertEquals(5, summary.calendar.size)
        assertEquals(
            setOf(CalendarKind.EVENT, CalendarKind.OTHER, CalendarKind.PTM, CalendarKind.EXAM, CalendarKind.HOLIDAY),
            summary.calendar.map { it.kind }.toSet(),
        )
        val holiday = summary.calendar.last()
        assertEquals("2026-12-25", holiday.dateIso)
        assertEquals("2026-12-31", holiday.endDateIso)

        assertEquals(60, summary.diaryEntries.size)
        assertTrue(summary.diaryEntries[0].hasAttachment)
        assertFalse(summary.diaryEntries[1].hasAttachment)
        assertTrue(summary.diaryEntries[4].hasAttachment)
        assertEquals(DiaryKind.NOTE, summary.diaryEntries[6].kind)

        val presence = RichFieldsInspector.fromChildSummary(summary)
        assertEquals(6, presence.timetableDaysCount)
        assertEquals(5, presence.calendarCount)
    }

    @Test
    fun `handles malformed childSummary_m17_edge fixture with clamping, sorting, dedup, and date rejection`() {
        val raw = loadFixtureMap("childSummary_m17_edge.json")
        val result = ChildSummaryMapper.map(raw, documentId = "stu_m17_edge")
        assertTrue(result is ChildSummaryMapper.MapResult.Success)
        val summary = (result as ChildSummaryMapper.MapResult.Success).summary

        assertTrue(summary.m9ParseWarningsCount > 0)
        val tt = checkNotNull(summary.timetable)
        assertEquals(listOf(2, 5), tt.days.map { it.day })
        assertEquals(10, tt.days[0].periods.size)
        assertEquals(listOf(1, 2, 3), tt.days[1].periods.map { it.n })
        assertEquals(40, tt.days[1].periods[0].subject.length)
        assertEquals(11, tt.days[1].periods[0].time.length)
        assertFalse(tt.days[1].periods[0].breakAfter)
        assertTrue(tt.days[1].periods[1].breakAfter)

        assertEquals(3, summary.calendar.size)
        assertEquals(60, summary.calendar[0].title.length)
        assertEquals(CalendarKind.OTHER, summary.calendar[0].kind)
        assertEquals("Reversed Range", summary.calendar[1].title)
        assertNull(summary.calendar[1].endDateIso)
        assertEquals(CalendarKind.EXAM, summary.calendar[1].kind)
        assertEquals("Bad End Date", summary.calendar[2].title)
        assertNull(summary.calendar[2].endDateIso)
        assertEquals(CalendarKind.PTM, summary.calendar[2].kind)
    }

    @Test
    fun `caps diary entries at 60, calendar at 20, and handles legacy doc without M17 fields`() {
        val diary65 = List(65) { idx ->
            mapOf("id" to "d_$idx", "date" to "2026-12-01", "subject" to "Math", "shortText" to "Item $idx")
        }
        val cal25 = List(25) { idx ->
            val day = (idx % 28) + 1
            mapOf("dateIso" to "2026-12-${"%02d".format(day)}", "title" to "Event $idx", "kind" to "EVENT")
        }
        val doc = mapOf<String, Any?>(
            "schemaVersion" to 1,
            "status" to "ACTIVE",
            "diary" to diary65,
            "calendar" to cal25,
        )
        val summary = (ChildSummaryMapper.map(doc) as ChildSummaryMapper.MapResult.Success).summary
        assertEquals(60, summary.diaryEntries.size)
        assertEquals(20, summary.calendar.size)
        assertNull(summary.timetable)

        val legacyRaw = loadFixtureMap("childSummary_active.json")
        val legacy = (ChildSummaryMapper.map(legacyRaw) as ChildSummaryMapper.MapResult.Success).summary
        assertNull(legacy.timetable)
        assertTrue(legacy.calendar.isEmpty())
    }

    @Test
    fun `IST weekday crosses UTC midnight accurately and formats 12h ranges in HI and EN`() {
        // 2026-12-14 is Monday; 2026-12-14 01:00 IST == 2026-12-13 19:30 UTC (Sunday UTC)
        val monEarlyIst = istMillis(2026, 12, 14, 1, 0)
        assertEquals(1, LearningScheduleHelpers.istDayOfWeekMon1(monEarlyIst))
        assertEquals(60, LearningScheduleHelpers.istMinutesOfDay(monEarlyIst))
        assertEquals("2026-12-14", LearningScheduleHelpers.istTodayIso(monEarlyIst))

        assertEquals("8:30 am – 9:10 am", LearningScheduleHelpers.formatPeriodTimeRange12h("08:30-09:10", isHindi = false))
        assertEquals("12:35 pm – 1:15 pm", LearningScheduleHelpers.formatPeriodTimeRange12h("12:35-13:15", isHindi = false))
        assertEquals("8:30 पूर्वाह्न – 9:10 पूर्वाह्न", LearningScheduleHelpers.formatPeriodTimeRange12h("08:30-09:10", isHindi = true))
        assertEquals("12:35 अपराह्न – 1:15 अपराह्न", LearningScheduleHelpers.formatPeriodTimeRange12h("12:35-13:15", isHindi = true))
    }

    @Test
    fun `findCurrentAndNextPeriod covers before, during, break, and after school`() {
        val day = TimetableDay(
            day = 1,
            periods = listOf(
                TimetablePeriod(1, "Math", "08:30-09:10"),
                TimetablePeriod(2, "Science", "09:10-09:50", breakAfter = true),
                TimetablePeriod(3, "English", "10:10-10:50"),
            ),
        )
        val before = LearningScheduleHelpers.findCurrentAndNextPeriod(day, 8 * 60)
        assertNull(before.currentPeriodN)
        assertEquals(1, before.nextUpPeriodN)

        val during = LearningScheduleHelpers.findCurrentAndNextPeriod(day, 8 * 60 + 45)
        assertEquals(1, during.currentPeriodN)
        assertEquals(2, during.nextUpPeriodN)

        val duringBreak = LearningScheduleHelpers.findCurrentAndNextPeriod(day, 10 * 60)
        assertNull(duringBreak.currentPeriodN)
        assertEquals(3, duringBreak.nextUpPeriodN)

        val after = LearningScheduleHelpers.findCurrentAndNextPeriod(day, 15 * 60)
        assertNull(after.currentPeriodN)
        assertNull(after.nextUpPeriodN)
    }

    @Test
    fun `calendar grouping handles multi-day spans and builds all-day UTC ACTION_INSERT intent`() {
        val nowMs = istMillis(2026, 12, 14, 10, 0)
        val items = listOf(
            CalendarItem("2026-12-10", null, "Past Day", CalendarKind.OTHER),
            CalendarItem("2026-12-13", "2026-12-15", "Ongoing Fest", CalendarKind.EVENT),
            CalendarItem("2026-12-18", null, "This Week PTM", CalendarKind.PTM),
            CalendarItem("2026-12-28", "2026-12-30", "Winter Break", CalendarKind.HOLIDAY),
        )
        val grouped = LearningScheduleHelpers.groupCalendarItems(items, nowMs)
        assertEquals(1, grouped.today.size)
        assertTrue(grouped.today.first().isOngoingToday)
        assertEquals(1, grouped.thisWeek.size)
        assertEquals(4L, grouped.thisWeek.first().daysUntilStart)
        assertEquals(1, grouped.later.size)
        assertEquals(1, grouped.past.size)

        val next = LearningScheduleHelpers.nextUpcomingCalendarItem(items, nowMs)
        assertEquals("Ongoing Fest", next?.item?.title)

        assertEquals(1, LearningScheduleHelpers.itemsForMonthDay(items, 2026, 12, 14).size)
        assertEquals(1, LearningScheduleHelpers.itemsForMonthDay(items, 2026, 12, 29).size)

        val intent = checkNotNull(LearningScheduleHelpers.buildAddToPhoneCalendarIntent(items[3]))
        assertEquals(Intent.ACTION_INSERT, intent.action)
        assertEquals(CalendarContract.Events.CONTENT_URI, intent.data)
        assertEquals("Winter Break", intent.getStringExtra(CalendarContract.Events.TITLE))
        assertTrue(intent.getBooleanExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, false))
        val begin = intent.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, 0L)
        val end = intent.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, 0L)
        assertEquals(3L * 86_400_000L, end - begin)
    }

    @Test
    fun `homework counts, weekly progress, filters, and share text work cleanly`() {
        val nowMs = istMillis(2026, 12, 14, 10, 0)
        val entries = listOf(
            DiaryEntry("h1", "गणित", "Mathematics", "अभ्यास 1", "Ex 1", "हल करें", "Solve Q1", "2026-12-11", "2026-12-13", DiaryKind.HOMEWORK),
            DiaryEntry("h2", "विज्ञान", "Science", "चित्र", "Diagram", "पौधा", "Plant cell", "2026-12-13", "2026-12-14", DiaryKind.HOMEWORK),
            DiaryEntry("h3", "अंग्रेज़ी", "English", "निबंध", "Essay", "सर्दी", "Winter", "2026-12-13", "2026-12-15", DiaryKind.HOMEWORK),
            DiaryEntry("h4", "हिंदी", "Hindi", "सुलेख", "Writing", "एक पृष्ठ", "One page", "2026-12-14", "2026-12-18", DiaryKind.HOMEWORK),
            DiaryEntry("n1", "सामान्य", "General", "सूचना", "Note", "फाइल लाएँ", "Bring file", "2026-12-01", "", DiaryKind.NOTE),
        )
        val counts = LearningScheduleHelpers.computeHomeworkSummaryCounts(entries, doneEntryIds = setOf("h4"), nowMs = nowMs)
        assertEquals(1, counts.overdue)
        assertEquals(1, counts.dueToday)
        assertEquals(1, counts.dueTomorrow)
        assertEquals(2, counts.thisWeek)

        val progress = LearningScheduleHelpers.computeHomeworkWeeklyProgress(entries, doneEntryIds = setOf("h4"), nowMs = nowMs)
        assertEquals(1, progress.completedCount)
        assertEquals(3, progress.totalCount)

        val filtered = LearningScheduleHelpers.filterAndGroupHomework(
            entries = entries,
            doneEntryIds = setOf("h4"),
            nowMs = nowMs,
            isHindi = false,
            kindFilter = HomeworkKindFilter.HOMEWORK,
            summaryFilter = HomeworkSummaryFilter.DUE_TODAY,
            selectedSubject = "Science",
            searchQuery = "plant",
        )
        assertEquals(1, filtered.today.size)
        assertEquals("h2", filtered.today.first().id)

        val allGrouped = LearningScheduleHelpers.filterAndGroupHomework(entries, setOf("h4"), nowMs, isHindi = false)
        assertEquals(1, allGrouped.older.size)
        assertEquals(1, allGrouped.completed.size)

        val shareEn = LearningScheduleHelpers.buildShareDiaryText(entries[1], isHindi = false)
        assertTrue(shareEn.contains("[Science] Diagram"))
        assertTrue(shareEn.contains("Plant cell"))
        val shareHi = LearningScheduleHelpers.buildShareDiaryText(entries[1], isHindi = true)
        assertTrue(shareHi.contains("[विज्ञान] चित्र"))
    }

    @Test
    fun `SubjectPalette meets WCAG AA contrast in light and dark themes and uses unique calendar shapes`() {
        val sampleSubjects = listOf("Mathematics", "Science", "Hindi", "English", "Social Studies", "Computer")
        for (isDark in listOf(false, true)) {
            for (subject in sampleSubjects) {
                val pair = SubjectPalette.colorsForSubject(subject, isDark = isDark)
                val ratio = contrastRatio(pair.contentColor, pair.containerColor)
                assertTrue(
                    "Subject '$subject' (dark=$isDark) contrast $ratio < 4.5",
                    ratio >= 4.5,
                )
            }
        }
        val shapes = CalendarKind.entries.map { SubjectPalette.visualForCalendarKind(it).shape }.toSet()
        assertEquals(CalendarKind.entries.size, shapes.size)
    }

    @Test
    fun `PreferencesRepository persists homework done tokens locally and NoticeUnreadStore tracks diary reads`() = runBlocking(Dispatchers.IO) {
        withTimeout(15_000L) {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val prefsFile = File.createTempFile("hw_done_test_", ".preferences_pb").apply { delete() }
            try {
                val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                val ds1 = PreferenceDataStoreFactory.create(scope = scope1, produceFile = { prefsFile })
                val repo = PreferencesRepository(ds1)
                repo.setHomeworkDone("child_1", "diary_2", true)
                repo.setHomeworkDone("child_2", "diary_9", true)
                scope1.cancel()
                scope1.coroutineContext.job.join()

                val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                try {
                    val ds2 = PreferenceDataStoreFactory.create(scope = scope2, produceFile = { prefsFile })
                    val reloaded = PreferencesRepository(ds2)
                    val tokens = reloaded.completedHomeworkTokensFlow.first()
                    assertEquals(setOf("diary_2"), PreferencesRepository.extractEntryIdsForChild(tokens, "child_1"))
                    assertEquals(setOf("diary_9"), PreferencesRepository.extractEntryIdsForChild(tokens, "child_2"))

                    reloaded.setHomeworkDone("child_1", "diary_2", false)
                    assertTrue(PreferencesRepository.extractEntryIdsForChild(reloaded.completedHomeworkTokensFlow.first(), "child_1").isEmpty())
                } finally {
                    scope2.cancel()
                    scope2.coroutineContext.job.join()
                }
            } finally {
                prefsFile.delete()
            }

            val store = NoticeUnreadStore(context)
            store.clearAll()
            assertTrue(store.isDiaryUnread("u1", "child_1", "diary_1"))
            store.markDiaryRead("u1", "child_1", "diary_1")
            assertFalse(store.isDiaryUnread("u1", "child_1", "diary_1"))
            assertEquals(setOf("diary_1"), store.readDiaryIds("u1", "child_1"))
        }
    }

    @Test
    fun `FakeParentDataSource populates demo timetable, calendar, and 60 diary entries for child_1`() = runBlocking {
        val anchor = istMillis(2026, 12, 14, 10, 0)
        val children = FakeParentDataSource(anchorNowMs = anchor).children()
        val child1 = children.first { it.child.id == "child_1" }
        val child1Tt = checkNotNull(child1.timetable)
        assertEquals(6, child1Tt.days.size)
        assertEquals(7, child1.calendar.size)
        assertEquals(60, child1.diaryEntries.size)

        val child2 = children.first { it.child.id == "child_2" }
        val child2Tt = checkNotNull(child2.timetable)
        assertEquals(5, child2Tt.days.size)
        assertEquals(2, child2.calendar.size)
    }

    @Test
    fun `Timetable, calendar, and homework string keys match 1-to-1 across hi and en with pure single language`() {
        val cwd = File(".").absoluteFile.normalize()
        val root = if (File(cwd, "settings.gradle.kts").exists()) cwd else cwd.parentFile!!
        val hiText = File(root, "app/src/main/res/values/strings.xml").readText()
        val enText = File(root, "app/src/main/res/values-en/strings.xml").readText()

        val entryRegex = Regex("""<string\s+name="([^"]+)">([^<]*)</string>""")
        val hiMap = entryRegex.findAll(hiText).associate { it.groupValues[1] to it.groupValues[2] }
        val enMap = entryRegex.findAll(enText).associate { it.groupValues[1] to it.groupValues[2] }

        val targetKeys = (hiMap.keys + enMap.keys).filter {
            it.startsWith("timetable_") || it.startsWith("calendar_") ||
                it.startsWith("home_card_timetable") || it.startsWith("home_card_next_calendar") ||
                it.startsWith("homework_summary_") || it.startsWith("homework_weekly_") ||
                it.startsWith("homework_group_") || it.startsWith("homework_marked_") ||
                it.startsWith("detail_share_")
        }
        assertTrue(targetKeys.size >= 50)
        val devanagari = Regex("""[\u0900-\u097F]""")
        val latinWord = Regex("""[A-Za-z]{2,}""")
        for (key in targetKeys) {
            val hiVal = hiMap[key]
            val enVal = enMap[key]
            assertNotNull("Missing HI key $key", hiVal)
            assertNotNull("Missing EN key $key", enVal)
            assertFalse("EN key $key must not contain Devanagari: $enVal", devanagari.containsMatchIn(enVal!!))
            assertFalse("HI key $key must not mix Latin words: $hiVal", latinWord.containsMatchIn(hiVal!!))
        }
    }
}
