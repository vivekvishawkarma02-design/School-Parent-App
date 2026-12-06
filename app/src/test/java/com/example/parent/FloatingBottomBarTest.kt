package com.example.parent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.School
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.parent.ui.navigation.FloatingBarItem
import com.example.parent.ui.navigation.FloatingBottomBarMetrics
import com.example.parent.ui.navigation.FloatingGlassBottomBar
import com.example.parent.ui.theme.GlassCapability
import com.example.parent.ui.theme.SchoolParentTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FloatingBottomBarTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun fiveItems(noticesBadge: Int = 0): List<FloatingBarItem> = listOf(
        FloatingBarItem("HOME", "होम", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
        FloatingBarItem("ATTENDANCE", "हाज़िरी", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_attendance"),
        FloatingBarItem("FEES", "फ़ीस", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_fees"),
        FloatingBarItem("RESULTS", "नतीजे", Icons.Rounded.School, Icons.Outlined.School, "nav_results"),
        FloatingBarItem("NOTICES", "सूचनाएँ", Icons.Rounded.Campaign, Icons.Outlined.Campaign, "nav_notices", badgeCount = noticesBadge),
    )

    private fun fiveEnglishItems(noticesBadge: Int = 0): List<FloatingBarItem> = listOf(
        FloatingBarItem("HOME", "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
        FloatingBarItem("ATTENDANCE", "Attendance", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_attendance"),
        FloatingBarItem("FEES", "Fees", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_fees"),
        FloatingBarItem("RESULTS", "Results", Icons.Rounded.School, Icons.Outlined.School, "nav_results"),
        FloatingBarItem("NOTICES", "Notices", Icons.Rounded.Campaign, Icons.Outlined.Campaign, "nav_notices", badgeCount = noticesBadge),
    )

    @Test
    fun `metrics enforce floating pill margins, height, corner radius, and fallback zero shadow`() {
        val narrowCapable = FloatingBottomBarMetrics.compute(availableWidth = 320.dp, supportsGlass = true)
        assertEquals(12.dp, narrowCapable.horizontalMargin)
        assertEquals(10.dp, narrowCapable.bottomMargin)
        assertEquals(28.dp, narrowCapable.cornerRadius)
        assertTrue(narrowCapable.height in 64.dp..72.dp)
        assertEquals(6.dp, narrowCapable.shadowElevation)

        val wideCapable = FloatingBottomBarMetrics.compute(availableWidth = 400.dp, supportsGlass = true)
        assertEquals(16.dp, wideCapable.horizontalMargin)

        val fallback = FloatingBottomBarMetrics.compute(availableWidth = 400.dp, supportsGlass = false)
        assertEquals(0.dp, fallback.shadowElevation)
        assertEquals("99+", FloatingBottomBarMetrics.formatBadgeText(150))
        assertEquals("99", FloatingBottomBarMetrics.formatBadgeText(99))
        assertEquals(null, FloatingBottomBarMetrics.formatBadgeText(0))
    }

    @Test
    fun `sliding indicator tracks 3-tab selection in LTR`() {
        var selected by mutableIntStateOf(0)
        val threeTabs = fiveEnglishItems().take(3)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                Box(modifier = Modifier.width(380.dp)) {
                    FloatingGlassBottomBar(
                        items = threeTabs,
                        selectedIndex = selected,
                        onSelect = { selected = it },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("parent_bottom_bar_indicator").assertIsDisplayed()
        val ltrPos0 = composeRule.onNodeWithTag("parent_bottom_bar_indicator").getBoundsInRoot().left

        composeRule.onNodeWithTag("nav_fees").performClick()
        composeRule.waitForIdle()
        assertEquals(2, selected)
        val ltrPos2 = composeRule.onNodeWithTag("parent_bottom_bar_indicator").getBoundsInRoot().left
        assertTrue("LTR indicator must move right when index increases", ltrPos2 > ltrPos0)
    }

    @Test
    fun `sliding indicator tracks 5-tab selection and mirrors cleanly in RTL`() {
        var selected by mutableIntStateOf(0)

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                    Box(modifier = Modifier.width(380.dp)) {
                        FloatingGlassBottomBar(
                            items = fiveItems(),
                            selectedIndex = selected,
                            onSelect = { selected = it },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val rtlPos0 = composeRule.onNodeWithTag("parent_bottom_bar_indicator").getBoundsInRoot().left
        composeRule.onNodeWithTag("nav_attendance").performClick()
        composeRule.waitForIdle()
        assertEquals(1, selected)
        val rtlPos1 = composeRule.onNodeWithTag("parent_bottom_bar_indicator").getBoundsInRoot().left
        assertTrue("RTL indicator must move left when index increases from 0 to 1", rtlPos1 < rtlPos0)
    }

    @Test
    fun `narrow 320dp screen at 1_3x font scale shows all 5 tabs and 99+ badge cleanly`() {
        composeRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = base.density, fontScale = 1.3f),
            ) {
                SchoolParentTheme(
                    darkTheme = false,
                    isHindi = false,
                    reduceMotion = true,
                    glassCapability = GlassCapability(supportsLiquidGlass = true),
                ) {
                    Box(modifier = Modifier.width(320.dp)) {
                        FloatingGlassBottomBar(
                            items = fiveEnglishItems(noticesBadge = 145),
                            selectedIndex = 0,
                            onSelect = {},
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        listOf("nav_home", "nav_attendance", "nav_fees", "nav_results", "nav_notices").forEach { tag ->
            composeRule.onNodeWithTag(tag)
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }
        composeRule.onNodeWithText("Attendance", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Notices", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("nav_notices_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("99+", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("nav_notices")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Notices, 99+")))
    }

    @Test
    fun `TalkBack semantics expose Role_Tab selected state and English position stateDescription`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                Box(modifier = Modifier.width(380.dp)) {
                    FloatingGlassBottomBar(
                        items = fiveEnglishItems(),
                        selectedIndex = 1,
                        onSelect = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_attendance")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "2 of 5"))

        composeRule.onNodeWithTag("nav_home")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, false))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "1 of 5"))
    }

    @Test
    @Config(sdk = [36], qualifiers = "hi")
    fun `TalkBack semantics expose Hindi position stateDescription`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                Box(modifier = Modifier.width(380.dp)) {
                    FloatingGlassBottomBar(
                        items = fiveItems(),
                        selectedIndex = 1,
                        onSelect = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_attendance")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "5 में से 2"))

        composeRule.onNodeWithTag("nav_home")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, false))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "5 में से 1"))
    }

    @Test
    fun `IME hide and blocking overlay interaction lock behave accurately`() {
        var clicks = 0
        var isVisible by androidx.compose.runtime.mutableStateOf(true)
        var isBlocked by androidx.compose.runtime.mutableStateOf(true)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                Box(modifier = Modifier.fillMaxSize()) {
                    FloatingGlassBottomBar(
                        items = fiveEnglishItems(),
                        selectedIndex = 0,
                        onSelect = { clicks += 1 },
                        visible = isVisible,
                        interactionBlocked = isBlocked,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Remains visible while dialog/loading blocks interaction, taps ignored
        composeRule.onNodeWithTag("floating_bottom_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_fees").performClick()
        assertEquals(0, clicks)

        // Unblocked -> click succeeds
        composeRule.runOnUiThread { isBlocked = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_fees").performClick()
        assertEquals(1, clicks)

        // Hidden when IME is open
        composeRule.runOnUiThread { isVisible = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_bottom_bar").assertDoesNotExist()
    }
}
