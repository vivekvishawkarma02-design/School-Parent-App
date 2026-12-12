package com.example.parent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.parent.data.FakeParentDataSource
import com.example.parent.diagnostics.LinkCheckReport
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.CurriculumSubjectProgress
import com.example.parent.model.LibraryLoanItem
import com.example.parent.model.LibrarySummary
import com.example.parent.model.RichFieldsPresence
import com.example.parent.ui.screens.CurriculumScreen
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.LibraryScreen
import com.example.parent.ui.screens.LinkCheckScreen
import com.example.parent.ui.theme.SchoolParentTheme
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CurriculumAndLibraryUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `HomeScreen displays Curriculum and Library compact cards only when data is present`() {
        val demoChildren = runBlocking { FakeParentDataSource().children() }
        var curriculumOpened = false
        var libraryOpened = false

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                CompositionLocalProvider(LocalDensity provides Density(2f, fontScale = 1.3f)) {
                    Box(modifier = Modifier.width(320.dp).fillMaxHeight()) {
                        HomeScreen(
                            children = demoChildren,
                            selectedChildIndex = 0,
                            isHindi = false,
                            onSelectChild = {},
                            onOpenAttendance = {},
                            onOpenFees = {},
                            onOpenNotices = {},
                            onOpenResults = {},
                            onOpenCurriculum = { curriculumOpened = true },
                            onOpenLibrary = { libraryOpened = true },
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_card_curriculum"))
        composeRule.onNodeWithTag("home_card_curriculum").assertIsDisplayed().performClick()
        assertTrue(curriculumOpened)

        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_card_library"))
        composeRule.onNodeWithTag("home_card_library").assertIsDisplayed().performClick()
        assertTrue(libraryOpened)
        composeRule.onNodeWithTag("home_library_overdue_chip", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `HomeScreen hides Curriculum and Library cards for child without M9 data`() {
        val demoChildren = runBlocking { FakeParentDataSource().children() }

        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, isHindi = false, reduceMotion = true) {
                Box(modifier = Modifier.width(320.dp).fillMaxHeight()) {
                    HomeScreen(
                        children = demoChildren,
                        selectedChildIndex = 1, // child_2 has no curriculum or library
                        isHindi = false,
                        onSelectChild = {},
                        onOpenAttendance = {},
                        onOpenFees = {},
                        onOpenNotices = {},
                        onOpenResults = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodes(hasTestTag("home_card_curriculum")).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodes(hasTestTag("home_card_library")).fetchSemanticsNodes().size)
    }

    @Test
    fun `CurriculumScreen displays sorted subjects no-plan state LEFT banner and empty fallback at 320dp 1_3x`() {
        val subjects = listOf(
            CurriculumSubjectProgress("Science", 7, 10, 70, "Light", "2026-12-26"),
            CurriculumSubjectProgress("Art", 0, 0, 0),
        )
        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, isHindi = false, reduceMotion = true) {
                CompositionLocalProvider(LocalDensity provides Density(2f, fontScale = 1.3f)) {
                    Box(modifier = Modifier.width(320.dp).fillMaxHeight()) {
                        CurriculumScreen(
                            curriculum = subjects,
                            isHindi = false,
                            onBack = {},
                            childStatus = ChildEnrollmentStatus.LEFT,
                            readOnlyUntilMs = 1798761599999L,
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("curriculum_left_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("curriculum_class_disclaimer").assertIsDisplayed()
        // Sorted alphabetically: Art (index 0) before Science (index 1)
        composeRule.onNodeWithTag("curriculum_no_plan_badge_0", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("curriculum_list")
            .performScrollToNode(hasTestTag("curriculum_subject_card_1"))
        composeRule.onNodeWithTag("curriculum_percent_badge_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("7 / 10 chapters").assertIsDisplayed()
        composeRule.onNodeWithText("Next: Light").assertIsDisplayed()
    }

    @Test
    fun `CurriculumScreen displays calm empty state when missing`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                CurriculumScreen(
                    curriculum = emptyList(),
                    isHindi = false,
                    onBack = {},
                )
            }
        }
        composeRule.onNodeWithTag("curriculum_empty_state").assertIsDisplayed()
        composeRule.onNodeWithText("Not available yet").assertIsDisplayed()
    }

    @Test
    fun `LibraryScreen displays overdue days pending fine without pay buttons and empty fallback`() {
        val istNow = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
            set(2026, Calendar.DECEMBER, 12, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val lib = LibrarySummary(
            openLoans = listOf(
                LibraryLoanItem("Overdue Story Book", "2026-12-10", overdue = true),
                LibraryLoanItem("Science Guide", "2026-12-13", overdue = false),
            ),
            openCount = 2,
            overdueCount = 1,
            pendingFinePaise = 2550L,
        )

        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, isHindi = false, reduceMotion = true) {
                CompositionLocalProvider(LocalDensity provides Density(2f, fontScale = 1.3f)) {
                    Box(modifier = Modifier.width(320.dp).fillMaxHeight()) {
                        LibraryScreen(
                            library = lib,
                            isHindi = false,
                            onBack = {},
                            nowMsProvider = { istNow },
                        )
                    }
                }
            }
        }

        // Strict read-only invariant: zero online payment triggers
        composeRule.onAllNodesWithText("Pay Now", substring = true, ignoreCase = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Razorpay", substring = true, ignoreCase = true).assertCountEquals(0)

        composeRule.onNodeWithTag("library_pending_fine_card").assertIsDisplayed()
        composeRule.onNodeWithText("Pending fine: ₹25.50", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Pay at school counter", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("library_loan_badge_0", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Overdue by 2 days").assertIsDisplayed()
        composeRule.onNodeWithTag("library_list")
            .performScrollToNode(hasTestTag("library_loan_card_1"))
        composeRule.onNodeWithText("Due tomorrow").assertIsDisplayed()
    }

    @Test
    fun `LibraryScreen displays calm empty state when null or zero loans and fine`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                LibraryScreen(
                    library = LibrarySummary(openLoans = emptyList(), openCount = 0, overdueCount = 0, pendingFinePaise = 0L),
                    isHindi = false,
                    onBack = {},
                )
            }
        }
        composeRule.onNodeWithTag("library_empty_state").assertIsDisplayed()
        composeRule.onNodeWithText("No books currently issued to your child").assertIsDisplayed()
    }

    @Test
    fun `LinkCheckScreen surfaces M9 curriculum library and parse warnings chips`() {
        val rich = RichFieldsPresence(
            curriculumCount = 5,
            libraryOpenCount = 2,
            parseWarningsCount = 1,
        )
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                LinkCheckScreen(
                    uid = "uid_1",
                    isDemoUser = false,
                    isOnline = true,
                    isUsingFirestore = true,
                    selectedChildDocumentPath = "organisations/o/childSummaries/c",
                    onRunDiagnostics = {
                        LinkCheckReport(
                            executedAtMs = 1L,
                            appVersion = "1.0",
                            databaseId = "db_1",
                            readsUsed = 1,
                            maxReads = 6,
                            steps = emptyList(),
                            richFields = rich,
                        )
                    },
                    onBack = {},
                    selectedChildRichFields = rich,
                )
            }
        }
        composeRule.onNodeWithTag("link_check_list")
            .performScrollToNode(hasTestTag("link_check_rich_fields_card"))
        composeRule.onNodeWithTag("link_check_rich_fields_text")
            .assertTextContains("curriculum block present (5 subjects)", substring = true)
        composeRule.onNodeWithTag("link_check_rich_chip_curriculum").assertIsDisplayed()
        composeRule.onNodeWithTag("link_check_rich_chip_library").assertIsDisplayed()
        composeRule.onNodeWithTag("link_check_rich_chip_warnings").assertIsDisplayed()
    }
}
