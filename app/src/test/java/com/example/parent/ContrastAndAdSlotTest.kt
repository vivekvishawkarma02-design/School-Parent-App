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
import com.example.parent.ui.theme.resolveLiquidGlassCardSurfaceColors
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
                val glass = LocalGlassColors.current
                val sem = LocalSemanticColors.current
                val baseSurface = resolveLiquidGlassCardSurfaceColors(elevated = false).fillColor
                val elevatedSurface = resolveLiquidGlassCardSurfaceColors(elevated = true).fillColor

                val worstCaseOrbBg = glass.orbPrimary.compositeOver(cs.background)
                val actualCardSurface = if (supportsGlass) {
                    baseSurface.compositeOver(worstCaseOrbBg)
                } else {
                    baseSurface
                }
                val actualElevatedSurface = if (supportsGlass) {
                    elevatedSurface.compositeOver(cs.background)
                } else {
                    elevatedSurface
                }

                capturedNormalPairs = listOf(
                    Triple("onSurface on card", cs.onSurface, actualCardSurface),
                    Triple("onSurface on elevated card", cs.onSurface, actualElevatedSurface),
                    Triple("onSurfaceVariant on card", cs.onSurfaceVariant, actualCardSurface),
                    Triple("primary on card", cs.primary, actualCardSurface),
                    Triple("secondary on card", cs.secondary, actualCardSurface),
                    Triple("tertiary on card", cs.tertiary, actualCardSurface),
                    Triple("error on card", cs.error, actualCardSurface),
                    Triple("onBackground on background", cs.onBackground, cs.background),
                    Triple("onBackground on orb", cs.onBackground, worstCaseOrbBg),
                    Triple("onPrimary on primary", cs.onPrimary, cs.primary),
                    Triple("onPrimaryContainer on primaryContainer", cs.onPrimaryContainer, cs.primaryContainer),
                    Triple("onSecondaryContainer on secondaryContainer", cs.onSecondaryContainer, cs.secondaryContainer),
                    Triple("onTertiaryContainer on tertiaryContainer", cs.onTertiaryContainer, cs.tertiaryContainer),
                    Triple("onError on error", cs.onError, cs.error),
                    Triple("onErrorContainer on errorContainer", cs.onErrorContainer, cs.errorContainer),
                    Triple("present on stat pill", sem.present, sem.present.copy(alpha = 0.13f).compositeOver(actualCardSurface)),
                    Triple("absent on stat pill", sem.absent, sem.absent.copy(alpha = 0.13f).compositeOver(actualCardSurface)),
                    Triple("leave on stat pill", sem.leave, sem.leave.copy(alpha = 0.13f).compositeOver(actualCardSurface)),
                    Triple("holiday on stat pill", sem.holiday, sem.holiday.copy(alpha = 0.13f).compositeOver(actualCardSurface)),
                )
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
    fun `ad banner has no opaque background fill, collapses when not loaded or failed, clips corners, and sizes adaptively at 320dp and 411dp`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        var loadState by mutableStateOf(BannerAdLoadState.LOADING)
        var slotWidth by mutableStateOf(320.dp)
        var recordedSlotHeight by mutableStateOf(999.dp)

        assertEquals(320, resolveAdaptiveBannerWidthDp(320))
        assertEquals(387, resolveAdaptiveBannerWidthDp(411))
        val size320 = computeAdaptiveBannerAdSize(context, 320)
        val size411 = computeAdaptiveBannerAdSize(context, 411)
        assertEquals(320, size320.width)
        assertEquals(387, size411.width)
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

        // 1. While LOADING -> slot collapses to 0dp height
        composeRule.waitForIdle()
        assertEquals(0.dp, recordedSlotHeight)
        assertEquals(0.dp, composeRule.onNodeWithTag("ad_banner_container", useUnmergedTree = true).getBoundsInRoot().height)

        // 2. When FAILED -> slot remains collapsed at 0dp height
        composeRule.runOnUiThread { loadState = BannerAdLoadState.FAILED }
        composeRule.waitForIdle()
        assertEquals(0.dp, recordedSlotHeight)
        assertEquals(0.dp, composeRule.onNodeWithTag("ad_banner_container", useUnmergedTree = true).getBoundsInRoot().height)

        // 3. When LOADED at 320dp -> expands cleanly to exact 320dp adaptive size above bottom bar clearance
        composeRule.runOnUiThread { loadState = BannerAdLoadState.LOADED }
        composeRule.waitForIdle()
        val container320 = composeRule.onNodeWithTag("ad_banner_container").getBoundsInRoot()
        val frame320 = composeRule.onNodeWithTag("ad_banner_frame").getBoundsInRoot()
        assertTrue("Loaded banner height must be > 0dp", container320.height > 0.dp)
        assertEquals(size320.width.dp, frame320.right - frame320.left)
        assertEquals(size320.height.dp, frame320.bottom - frame320.top)
        assertTrue(
            "Ad banner bottom (${container320.bottom}) must sit above 84dp bottom clearance",
            container320.bottom <= 220.dp - FLOATING_BOTTOM_BAR_CLEARANCE + 0.5.dp,
        )

        // Verify NO background fill modifier wraps ad_banner_container or ad_banner_frame, and rounded clip is present
        val containerMods = composeRule.onNodeWithTag("ad_banner_container").fetchSemanticsNode()
            .layoutInfo.getModifierInfo().map { it.modifier.toString() }
        val frameMods = composeRule.onNodeWithTag("ad_banner_frame").fetchSemanticsNode()
            .layoutInfo.getModifierInfo().map { it.modifier.toString() }
        assertFalse(
            "ad_banner_container must have no background fill",
            containerMods.any { it.contains("Background") },
        )
        assertFalse(
            "ad_banner_frame must have no background fill",
            frameMods.any { it.contains("Background") },
        )
        assertTrue(
            "ad_banner_frame must clip corners to rounded shape",
            frameMods.any { it.contains("GraphicsLayer") },
        )

        // 4. Resize container to 411dp -> banner scales adaptively to 387dp centered
        composeRule.runOnUiThread { slotWidth = 411.dp }
        composeRule.waitForIdle()
        val frame411 = composeRule.onNodeWithTag("ad_banner_frame").getBoundsInRoot()
        assertEquals(size411.width.dp, frame411.right - frame411.left)
        assertEquals(size411.height.dp, frame411.bottom - frame411.top)
        assertTrue("Banner must be horizontally centered inside 411dp", frame411.left >= 11.dp && frame411.right <= 400.dp)
    }
}
