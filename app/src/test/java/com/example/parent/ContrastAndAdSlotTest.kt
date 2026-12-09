package com.example.parent

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import com.example.parent.ads.BannerAdLoadState
import com.example.parent.ads.LiquidGlassAdBannerSlot
import com.example.parent.ads.LocalBannerAdTestState
import com.example.parent.ads.computeAdaptiveBannerAdSize
import com.example.parent.ads.resolveAdaptiveBannerWidthDp
import com.example.parent.auth.AuthUser
import com.example.parent.data.FakeParentDataSource
import com.example.parent.model.AppLanguage
import com.example.parent.model.ThemeMode
import com.example.parent.ui.navigation.FLOATING_BOTTOM_BAR_CLEARANCE
import com.example.parent.ui.navigation.LocalFloatingBottomBarClearance
import com.example.parent.ui.screens.NoticesAndDiaryScreen
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.theme.GlassCapability
import com.example.parent.ui.theme.LiquidGlassBackground
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.LocalGlassColors
import com.example.parent.ui.theme.LocalSemanticColors
import com.example.parent.ui.theme.SchoolParentTheme
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.resolveLiquidGlassCardSurfaceColors
import com.example.parent.ui.theme.resolveStatusToneColors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "hi-w450dp-h900dp")
class ContrastAndAdSlotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun relativeLuminance(color: Color): Double {
        fun channel(v: Float): Double {
            val d = v.toDouble()
            return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val fgOpaque = if (foreground.alpha < 1f) foreground.compositeOver(background) else foreground
        val l1 = relativeLuminance(fgOpaque)
        val l2 = relativeLuminance(background)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    @Test
    fun `theme colors and card surfaces pass WCAG AA contrast in light and dark on glass and fallback`() {
        val scenarios = listOf(
            false to true,
            false to false,
            true to true,
            true to false,
        )

        var scenarioIdx by mutableStateOf(0)
        var capturedNormalPairs: List<Triple<String, Color, Color>> = emptyList()
        var capturedLargePairs: List<Triple<String, Color, Color>> = emptyList()

        composeRule.setContent {
            val (darkTheme, supportsGlass) = scenarios[scenarioIdx]
            SchoolParentTheme(
                darkTheme = darkTheme,
                isHindi = true,
                reduceMotion = true,
                glassCapability = GlassCapability(supportsLiquidGlass = supportsGlass),
            ) {
                val cs = MaterialTheme.colorScheme
                val sem = LocalSemanticColors.current
                val actualCardSurface = resolveLiquidGlassCardSurfaceColors(elevated = false).fillColor
                val actualElevatedSurface = resolveLiquidGlassCardSurfaceColors(elevated = true).fillColor

                capturedNormalPairs = buildList {
                    add(Triple("onSurface on card", cs.onSurface, actualCardSurface))
                    add(Triple("onSurface on elevated card", cs.onSurface, actualElevatedSurface))
                    add(Triple("onSurfaceVariant on card", cs.onSurfaceVariant, actualCardSurface))
                    add(Triple("primary on card", cs.primary, actualCardSurface))
                    add(Triple("secondary on card", cs.secondary, actualCardSurface))
                    add(Triple("tertiary on card", cs.tertiary, actualCardSurface))
                    add(Triple("error on card", cs.error, actualCardSurface))
                    add(Triple("onBackground on background", cs.onBackground, cs.background))
                    add(Triple("onPrimary on primary", cs.onPrimary, cs.primary))
                    add(Triple("onPrimaryContainer on primaryContainer", cs.onPrimaryContainer, cs.primaryContainer))
                    add(Triple("onSecondaryContainer on secondaryContainer", cs.onSecondaryContainer, cs.secondaryContainer))
                    add(Triple("onTertiaryContainer on tertiaryContainer", cs.onTertiaryContainer, cs.tertiaryContainer))
                    add(Triple("onError on error", cs.onError, cs.error))
                    add(Triple("onErrorContainer on errorContainer", cs.onErrorContainer, cs.errorContainer))
                    StatusTone.entries.forEach { tone ->
                        val paired = resolveStatusToneColors(tone = tone, isDark = darkTheme)
                        add(Triple("StatusTone.$tone onContainer on container", paired.onContainerColor, paired.containerColor))
                    }
                    add(Triple("present contrast on card", sem.present, actualCardSurface))
                    add(Triple("absent contrast on card", sem.absent, actualCardSurface))
                    add(Triple("holiday contrast on card", sem.holiday, actualCardSurface))
                }
                capturedLargePairs = listOf(
                    Triple("outline on card", cs.outline, actualCardSurface),
                )
            }
        }

        scenarios.forEachIndexed { idx, (darkTheme, supportsGlass) ->
            composeRule.runOnUiThread { scenarioIdx = idx }
            composeRule.waitForIdle()

            val tag = "dark=$darkTheme, glass=$supportsGlass"
            capturedNormalPairs.forEach { (label, fg, bg) ->
                val ratio = contrastRatio(fg, bg)
                assertTrue(
                    "[$tag] $label contrast was ${"%.2f".format(ratio)}:1 (expected >= 4.5:1)",
                    ratio >= 4.5,
                )
            }
            capturedLargePairs.forEach { (label, fg, bg) ->
                val ratio = contrastRatio(fg, bg)
                assertTrue(
                    "[$tag] $label contrast was ${"%.2f".format(ratio)}:1 (expected >= 3.0:1)",
                    ratio >= 3.0,
                )
            }
        }
    }

    @Test
    fun `LocalContentColor inside LiquidGlassCard matches onSurface in light and dark themes`() {
        var darkState by mutableStateOf(false)
        var glassState by mutableStateOf(true)
        var cardContentColor: Color? = null
        var expectedOnSurface: Color? = null
        var backgroundContentColor: Color? = null
        var expectedOnBackground: Color? = null

        composeRule.setContent {
            SchoolParentTheme(
                darkTheme = darkState,
                isHindi = true,
                reduceMotion = true,
                glassCapability = GlassCapability(supportsLiquidGlass = glassState),
            ) {
                expectedOnSurface = MaterialTheme.colorScheme.onSurface
                expectedOnBackground = MaterialTheme.colorScheme.onBackground
                LiquidGlassBackground {
                    backgroundContentColor = LocalContentColor.current
                    LiquidGlassCard {
                        cardContentColor = LocalContentColor.current
                        Text("Default Card Title")
                    }
                }
            }
        }

        listOf(
            false to true,
            false to false,
            true to true,
            true to false,
        ).forEach { (dark, glass) ->
            composeRule.runOnUiThread {
                darkState = dark
                glassState = glass
            }
            composeRule.waitForIdle()
            assertEquals(expectedOnSurface, cardContentColor)
            assertEquals(expectedOnBackground, backgroundContentColor)
            assertNotEquals(Color.Black, cardContentColor)
        }
    }

    @Test
    fun `dark theme Notices and Profile headings, titles, chips, and switches render clearly`() {
        val sample = runBlocking { FakeParentDataSource().children() }
        val first = sample.first()
        var showProfile by mutableStateOf(false)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, isHindi = true, reduceMotion = true) {
                Box(modifier = Modifier.width(380.dp).fillMaxHeight()) {
                    if (!showProfile) {
                        NoticesAndDiaryScreen(
                            notices = first.latestNotices,
                            diaryEntries = first.diaryEntries,
                            isHindi = true,
                            onOpenNoticeDetail = {},
                            onOpenDiaryDetail = {},
                        )
                    } else {
                        ProfileSettingsScreen(
                            user = AuthUser("u_1", "Parent User", "parent@example.com", isDemoMode = true),
                            children = sample,
                            language = AppLanguage.HINDI,
                            themeMode = ThemeMode.DARK,
                            isHindi = true,
                            onBack = {},
                            onLanguageChange = {},
                            onThemeChange = {},
                            onSignOut = {},
                            onOpenDeleteRequest = {},
                            onOpenPrivacyPolicy = {},
                            onOpenTerms = {},
                            isDebugBuild = true,
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        first.latestNotices.forEach { notice ->
            composeRule.onNodeWithTag("notices_list")
                .performScrollToNode(hasTestTag("notice_card_${notice.id}"))
            composeRule.onNodeWithText(notice.titleHi, useUnmergedTree = true).assertIsDisplayed()
        }

        composeRule.runOnUiThread { showProfile = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasText("जुड़े हुए बच्चे"))
        composeRule.onNodeWithText("जुड़े हुए बच्चे").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasText(first.child.nameHi))
        composeRule.onNodeWithText(first.child.nameHi, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasText("प्राथमिकताएँ"))
        composeRule.onNodeWithText("प्राथमिकताएँ").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("lang_hindi_chip"))
        composeRule.onNodeWithText("ऐप की भाषा").assertIsDisplayed()
        composeRule.onNodeWithText("ऐप थीम").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("notifications_disabled_switch"))
        composeRule.onNodeWithText("सूचना अलर्ट").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasText("Developer विकल्प (Debug)"))
        composeRule.onNodeWithText("Developer विकल्प (Debug)").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("dev_mode_section"))
        composeRule.onNodeWithText("डेटा स्थिति सिम्युलेटर").assertIsDisplayed()
        composeRule.onNodeWithText("विज्ञापन सहमति क्षेत्र (Debug)").assertIsDisplayed()
    }

    @Test
    fun `first and later notice cards share identical background and border without shadow bleed`() {
        val sample = runBlocking { FakeParentDataSource().children() }
        val notices = sample.first().latestNotices
        assertTrue(notices.size >= 2)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, isHindi = true, reduceMotion = true) {
                Box(modifier = Modifier.width(380.dp).fillMaxHeight()) {
                    NoticesAndDiaryScreen(
                        notices = notices,
                        diaryEntries = emptyList(),
                        isHindi = true,
                        onOpenNoticeDetail = {},
                        onOpenDiaryDetail = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val firstCardNode = composeRule.onNodeWithTag("notice_card_${notices[0].id}").fetchSemanticsNode()
        val secondCardNode = composeRule.onNodeWithTag("notice_card_${notices[1].id}").fetchSemanticsNode()

        val firstModifiers = firstCardNode.layoutInfo.getModifierInfo().map { it.modifier.toString() }
        val secondModifiers = secondCardNode.layoutInfo.getModifierInfo().map { it.modifier.toString() }

        val firstBg = firstModifiers.filter { it.contains("Background") }
        val secondBg = secondModifiers.filter { it.contains("Background") }
        val firstBorder = firstModifiers.filter { it.contains("Border") }
        val secondBorder = secondModifiers.filter { it.contains("Border") }
        val firstShadow = firstModifiers.filter {
            it.contains("Shadow", ignoreCase = true) && !it.contains("shadowElevation=0.0")
        }
        val secondShadow = secondModifiers.filter {
            it.contains("Shadow", ignoreCase = true) && !it.contains("shadowElevation=0.0")
        }

        assertEquals(firstBg, secondBg)
        assertEquals(firstBorder, secondBorder)
        assertTrue("Glass card must not apply Shadow behind translucent fill: $firstShadow", firstShadow.isEmpty())
        assertTrue("Glass card must not apply Shadow behind translucent fill: $secondShadow", secondShadow.isEmpty())
    }

    @Test
    fun `frameless ad banner matches bar edges with zero background or border, collapses to 0dp when loading or failed, and adapts 320dp and 411dp`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        var loadState by mutableStateOf(BannerAdLoadState.LOADING)
        var slotWidth by mutableStateOf(320.dp)
        var recordedSlotHeight by mutableStateOf(999.dp)

        assertEquals(296, resolveAdaptiveBannerWidthDp(320))
        assertEquals(328, resolveAdaptiveBannerWidthDp(360))
        assertEquals(379, resolveAdaptiveBannerWidthDp(411))
        val size320 = computeAdaptiveBannerAdSize(context, 320)
        val size411 = computeAdaptiveBannerAdSize(context, 411)
        assertTrue(size320.width in 296..320)
        assertTrue(size411.width in 360..411)
        assertTrue(size320.height >= 50)
        assertTrue(size411.height >= 50)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, isHindi = true, reduceMotion = true) {
                CompositionLocalProvider(
                    LocalFloatingBottomBarClearance provides FLOATING_BOTTOM_BAR_CLEARANCE,
                    LocalBannerAdTestState provides loadState,
                ) {
                    Box(
                        modifier = Modifier
                            .width(slotWidth)
                            .height(220.dp)
                            .testTag("ad_slot_host"),
                    ) {
                        LiquidGlassAdBannerSlot(
                            adUnitId = "ca-app-pub-3940256099942544/6300978111",
                            refreshTick = 0,
                            adsEnabled = true,
                            isOnline = true,
                            onSlotHeightChanged = { recordedSlotHeight = it },
                        )
                    }
                }
            }
        }

        // 1. While LOADING (not ready) at 320dp -> completely collapsed (0dp, nothing drawn)
        composeRule.waitForIdle()
        assertEquals(0.dp, recordedSlotHeight)
        composeRule.onNodeWithTag("ad_banner_container").assertDoesNotExist()
        composeRule.onNodeWithTag("ad_banner_frame").assertDoesNotExist()

        // 2. When LOADED at 320dp -> frameless creative with 12dp horizontal margins and exact adSize height
        composeRule.runOnUiThread { loadState = BannerAdLoadState.LOADED }
        composeRule.waitForIdle()
        val expectedHeight320 = size320.height.coerceAtLeast(50).dp
        assertEquals(expectedHeight320, recordedSlotHeight)
        val container320 = composeRule.onNodeWithTag("ad_banner_container").getBoundsInRoot()
        val frame320 = composeRule.onNodeWithTag("ad_banner_frame").getBoundsInRoot()
        assertEquals(12.dp, frame320.left)
        assertEquals(308.dp, frame320.right)
        assertEquals(expectedHeight320, frame320.bottom - frame320.top)
        assertTrue("Transparent top margin must be >= 12dp for Test Ad label", frame320.top - container320.top >= 11.5.dp)

        // Verify ZERO Background, ZERO Border on both container and frame, and ZERO ad_banner_card
        composeRule.onNodeWithTag("ad_banner_card").assertDoesNotExist()
        val containerMods = composeRule.onNodeWithTag("ad_banner_container").fetchSemanticsNode()
            .layoutInfo.getModifierInfo().map { it.modifier.toString() }
        val frameMods = composeRule.onNodeWithTag("ad_banner_frame").fetchSemanticsNode()
            .layoutInfo.getModifierInfo().map { it.modifier.toString() }
        assertFalse(
            "ad_banner_container must have zero Background fill: $containerMods",
            containerMods.any { it.contains("Background") || it.contains("Border") },
        )
        assertFalse(
            "ad_banner_frame must have zero Background fill or Border: $frameMods",
            frameMods.any { it.contains("Background") || it.contains("Border") },
        )

        // 3. Resize container to 411dp -> creative aligns to 16dp horizontal edges
        composeRule.runOnUiThread { slotWidth = 411.dp }
        composeRule.waitForIdle()
        val frame411 = composeRule.onNodeWithTag("ad_banner_frame").getBoundsInRoot()
        assertEquals(16.dp, frame411.left)
        assertEquals(395.dp, frame411.right)

        // 4. When FAILED -> slot collapses cleanly to 0dp
        composeRule.runOnUiThread { loadState = BannerAdLoadState.FAILED }
        composeRule.waitForIdle()
        assertEquals(0.dp, recordedSlotHeight)
        composeRule.onNodeWithTag("ad_banner_frame").assertDoesNotExist()
    }
}
