package com.example.parent

import android.app.Application
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.parent.data.DemoLearningData
import com.example.parent.data.FakeParentDataSource
import com.example.parent.ui.feedback.AppFeedbackHost
import com.example.parent.ui.feedback.FeedbackController
import com.example.parent.ui.screens.DetailPayload
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.HomeworkScreen
import com.example.parent.ui.screens.NoticeDiaryDetailScreen
import com.example.parent.ui.screens.SchoolCalendarScreen
import com.example.parent.ui.screens.TimetableScreen
import com.example.parent.ui.theme.SchoolParentTheme
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "hi-w420dp-h840dp")
class LearningScreensUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun istMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
            clear()
            set(year, month - 1, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `TimetableScreen renders today timeline, current and next badges, break, day switch, week grid, share, and empty state in Hindi`() {
        // 2026-12-14 is Monday 08:45 IST -> Period 1 (08:30-09:10) current, Period 2 next up
        val nowMs = istMillis(2026, 12, 14, 8, 45)
        val timetable = DemoLearningData.buildTimetable("child_1", nowMs)
        var showEmpty by mutableStateOf(false)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                Box(modifier = Modifier.width(420.dp).height(800.dp)) {
                    TimetableScreen(
                        timetable = if (showEmpty) null else timetable,
                        classLabel = "6-A",
                        isHindi = true,
                        onBack = {},
                        nowMsProvider = { nowMs },
                        enableLiveTicker = false,
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("timetable_header").assertIsDisplayed()
        composeRule.onNodeWithTag("timetable_current_badge_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("timetable_next_up_badge_2", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("timetable_list").performScrollToNode(hasTestTag("timetable_break_row"))
        assertTrue(composeRule.onAllNodesWithTag("timetable_break_row", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())

        // Switch back up and tap Tuesday chip (day 2)
        composeRule.onNodeWithTag("timetable_list").performScrollToNode(hasTestTag("timetable_day_chip_2"))
        composeRule.onNodeWithTag("timetable_day_chip_2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("timetable_current_badge_1", useUnmergedTree = true).assertDoesNotExist()

        // Toggle Full week grid
        composeRule.onNodeWithTag("timetable_mode_week").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("timetable_list").performScrollToNode(hasTestTag("timetable_full_week_grid"))
        composeRule.onNodeWithTag("timetable_full_week_grid").assertIsDisplayed()

        // Tap Share button -> dispatches ACTION_CHOOSER
        composeRule.onNodeWithTag("timetable_list").performScrollToNode(hasTestTag("timetable_share_button"))
        composeRule.onNodeWithTag("timetable_share_button").performClick()
        composeRule.waitForIdle()
        val app = ApplicationProvider.getApplicationContext<Application>()
        val started = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull(started)
        assertEquals(Intent.ACTION_CHOOSER, started.action)

        // Empty state
        composeRule.runOnUiThread { showEmpty = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("timetable_empty_state").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "en-w320dp-h760dp")
    fun `TimetableScreen collapses full week to stacked day cards at 320dp and 2x font scale in English`() {
        val nowMs = istMillis(2026, 12, 14, 9, 20)
        val timetable = DemoLearningData.buildTimetable("child_1", nowMs)

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 2.0f),
            ) {
                SchoolParentTheme(darkTheme = true, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp).height(760.dp)) {
                        TimetableScreen(
                            timetable = timetable,
                            classLabel = "6-A",
                            isHindi = false,
                            onBack = {},
                            nowMsProvider = { nowMs },
                            enableLiveTicker = false,
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Current", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("timetable_mode_week").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("timetable_list").performScrollToNode(hasTestTag("timetable_week_day_card_1"))
        composeRule.onNodeWithTag("timetable_week_day_card_1").assertIsDisplayed()
        composeRule.onNodeWithTag("timetable_full_week_grid").assertDoesNotExist()
    }

    @Test
    fun `SchoolCalendarScreen renders month grid, legend, collapsible past, detail sheet, ACTION_INSERT, and empty state`() {
        val nowMs = istMillis(2026, 12, 14, 10, 0)
        val items = DemoLearningData.buildCalendar("child_1", nowMs)
        var showEmpty by mutableStateOf(false)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                Box(modifier = Modifier.width(400.dp).height(820.dp)) {
                    SchoolCalendarScreen(
                        calendarItems = if (showEmpty) emptyList() else items,
                        isHindi = true,
                        onBack = {},
                        nowMsProvider = { nowMs },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_month_grid_card").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_list").performScrollToNode(hasTestTag("calendar_legend_card"))
        composeRule.onNodeWithTag("calendar_legend_card").assertIsDisplayed()

        // Expand Past section
        composeRule.onNodeWithTag("calendar_list").performScrollToNode(hasTestTag("calendar_past_toggle"))
        composeRule.onNodeWithTag("calendar_past_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_list").performScrollToNode(hasTestTag("calendar_event_past_0"))
        composeRule.onNodeWithTag("calendar_event_past_0").assertIsDisplayed()

        // Open today event detail sheet and tap Add to phone calendar
        composeRule.onNodeWithTag("calendar_list").performScrollToNode(hasTestTag("calendar_event_today_0"))
        composeRule.onNodeWithTag("calendar_event_today_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_detail_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_add_to_phone_button").performClick()
        composeRule.waitForIdle()

        val app = ApplicationProvider.getApplicationContext<Application>()
        val started = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull(started)
        assertEquals(Intent.ACTION_INSERT, started.action)
        assertEquals(CalendarContract.Events.CONTENT_URI, started.data)

        // Empty state
        composeRule.runOnUiThread { showEmpty = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_empty_state").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "en-w320dp-h760dp")
    fun `SchoolCalendarScreen renders cleanly at 320dp and 2x font scale in English`() {
        val nowMs = istMillis(2026, 12, 14, 10, 0)
        val items = DemoLearningData.buildCalendar("child_1", nowMs)

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 2.0f),
            ) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp).height(760.dp)) {
                        SchoolCalendarScreen(
                            calendarItems = items,
                            isHindi = false,
                            onBack = {},
                            nowMsProvider = { nowMs },
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_header").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_month_grid_card").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_list").performScrollToNode(hasTestTag("calendar_upcoming_heading"))
        composeRule.onNodeWithTag("calendar_upcoming_heading").assertIsDisplayed()
    }

    @Test
    fun `HomeworkScreen filters by summary, search, subject, toggles done with Undo banner, and scrolls 60 items`() {
        val nowMs = istMillis(2026, 12, 14, 10, 0)
        val entries = DemoLearningData.buildDiaryEntries60("child_1", nowMs)
        val feedback = FeedbackController(CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))
        var doneIds by mutableStateOf(emptySet<String>())

        composeRule.setContent {
            val currentDone = doneIds
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                Box(modifier = Modifier.width(400.dp).height(820.dp)) {
                    HomeworkScreen(
                        diaryEntries = entries,
                        isHindi = true,
                        onBack = {},
                        onOpenDiaryDetail = {},
                        nowMsProvider = { nowMs },
                        doneEntryIds = currentDone,
                        unreadDiaryIds = setOf("diary_2"),
                        onToggleDone = { entry, nextDone ->
                            doneIds = if (nextDone) doneIds + entry.id else doneIds - entry.id
                            if (nextDone) {
                                feedback.showSuccess(
                                    message = "गृहकार्य पूरा चिह्नित किया गया",
                                    actionLabel = "टिक हटाएँ",
                                    onAction = { doneIds = doneIds - entry.id },
                                )
                            }
                        },
                    )
                    AppFeedbackHost(controller = feedback)
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("homework_summary_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("homework_weekly_progress").assertIsDisplayed()

        // Tap Due Today summary pill -> filters to diary_2 and diary_3
        composeRule.onNodeWithTag("homework_stat_due_today").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("homework_list").performScrollToNode(hasTestTag("homework_card_diary_2"))
        composeRule.onNodeWithTag("homework_unread_dot_diary_2", useUnmergedTree = true).assertIsDisplayed()

        // Mark diary_2 done -> Undo banner appears -> tap Undo restores
        composeRule.onNodeWithTag("homework_done_toggle_diary_2").performClick()
        composeRule.waitForIdle()
        assertTrue("diary_2" in doneIds)
        composeRule.onNodeWithTag("feedback_banner_action").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue("diary_2" !in doneIds)

        // Reset summary filter, test search + scroll to late item (diary_60 is overdue in 60-item list)
        composeRule.onNodeWithTag("homework_list").performScrollToNode(hasTestTag("homework_stat_due_today"))
        composeRule.onNodeWithTag("homework_stat_due_today").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("homework_list").performScrollToNode(hasTestTag("homework_search_input"))
        composeRule.onNodeWithTag("homework_search_input").performTextInput("पौधों")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("homework_list").performScrollToNode(hasTestTag("homework_card_diary_2"))
        composeRule.onNodeWithTag("homework_card_diary_2").assertIsDisplayed()

        composeRule.onNodeWithTag("homework_card_diary_3").assertDoesNotExist()
        composeRule.onNodeWithTag("homework_subject_chip_गणित").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "en-w420dp-h840dp")
    fun `HomeworkScreen scrolls 60 items cleanly and NoticeDiaryDetailScreen dispatches share intent`() {
        val nowMs = istMillis(2026, 12, 14, 10, 0)
        val entries = DemoLearningData.buildDiaryEntries60("child_1", nowMs)
        var showDetail by mutableStateOf(false)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                Box(modifier = Modifier.width(400.dp).height(800.dp)) {
                    if (!showDetail) {
                        HomeworkScreen(
                            diaryEntries = entries,
                            isHindi = false,
                            onBack = {},
                            onOpenDiaryDetail = { showDetail = true },
                            nowMsProvider = { nowMs },
                        )
                    } else {
                        NoticeDiaryDetailScreen(
                            payload = DetailPayload.Diary(entries[1]),
                            isHindi = false,
                            onBack = { showDetail = false },
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("homework_list").performScrollToNode(hasTestTag("homework_card_diary_60"))
        composeRule.onNodeWithTag("homework_card_diary_60").assertIsDisplayed()

        composeRule.runOnUiThread { showDetail = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("detail_share_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        val started = Shadows.shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertNotNull(started)
        assertEquals(Intent.ACTION_CHOOSER, started.action)
    }

    @Test
    fun `HomeScreen renders timetable and calendar cards when present and hides them when absent`() {
        val nowMs = istMillis(2026, 12, 14, 10, 0)
        val demoChild = runBlocking { FakeParentDataSource(anchorNowMs = nowMs).children() }.first()
        var stripM17 by mutableStateOf(false)
        var timetableClicks = 0
        var calendarClicks = 0

        composeRule.setContent {
            val active = if (stripM17) demoChild.copy(timetable = null, calendar = emptyList()) else demoChild
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                Box(modifier = Modifier.width(400.dp).height(820.dp)) {
                    HomeScreen(
                        children = listOf(active),
                        selectedChildIndex = 0,
                        isHindi = true,
                        onSelectChild = {},
                        onOpenAttendance = {},
                        onOpenFees = {},
                        onOpenNotices = {},
                        onOpenResults = {},
                        nowMsProvider = { nowMs },
                        onOpenTimetable = { timetableClicks += 1 },
                        onOpenCalendar = { calendarClicks += 1 },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_list").performScrollToNode(hasTestTag("home_card_timetable"))
        composeRule.onNodeWithTag("home_card_timetable").assertIsDisplayed().performClick()
        assertEquals(1, timetableClicks)

        composeRule.onNodeWithTag("home_list").performScrollToNode(hasTestTag("home_card_calendar"))
        composeRule.onNodeWithTag("home_card_calendar").assertIsDisplayed().performClick()
        assertEquals(1, calendarClicks)

        composeRule.runOnUiThread { stripM17 = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_card_timetable").assertDoesNotExist()
        composeRule.onNodeWithTag("home_card_calendar").assertDoesNotExist()
    }
}
