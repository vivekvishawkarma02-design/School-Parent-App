package com.example.parent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Home
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.example.parent.ads.BannerAdLoadState
import com.example.parent.ads.BannerAdSlotMetrics
import com.example.parent.ads.LiquidGlassAdBannerSlot
import com.example.parent.ads.LocalBannerAdTestState
import com.example.parent.ads.resolveAdaptiveBannerWidthDp
import com.example.parent.ads.resolveBannerCreativeHeightDp
import com.example.parent.ads.resolveBannerHorizontalMarginDp
import com.example.parent.ads.resolveVisibleBannerSlotHeightDp
import com.example.parent.ui.navigation.FLOATING_BOTTOM_BAR_CLEARANCE
import com.example.parent.ui.navigation.FloatingBarItem
import com.example.parent.ui.navigation.FloatingGlassBottomBar
import com.example.parent.ui.navigation.LocalFloatingBottomBarClearance
import com.example.parent.ui.theme.LocalAdBannerHeightDp
import com.example.parent.ui.theme.LocalAdBottomReservedByHost
import com.example.parent.ui.theme.SchoolParentTheme
import com.example.parent.ui.theme.rememberScrollBottomPadding
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-w450dp-h900dp")
class FramelessBannerAdParityTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `pure retry backoff follows 30s 60s 120s and caps at 5 attempts per visit`() {
        assertEquals(30_000L, BannerAdSlotMetrics.computeRetryDelayMs(1))
        assertEquals(60_000L, BannerAdSlotMetrics.computeRetryDelayMs(2))
        assertEquals(120_000L, BannerAdSlotMetrics.computeRetryDelayMs(3))
        assertEquals(120_000L, BannerAdSlotMetrics.computeRetryDelayMs(4))
        assertNull(BannerAdSlotMetrics.computeRetryDelayMs(5))
        assertNull(BannerAdSlotMetrics.computeRetryDelayMs(6))
    }

    @Test
    fun `pure AdView recreation threshold ignores width jitters up to 8dp and recreates past 8dp or adUnit change`() {
        val unitA = "ca-app-pub-111/222"
        val unitB = "ca-app-pub-111/333"

        assertTrue(BannerAdSlotMetrics.shouldRecreateAdView(null, 328, null, unitA))
        assertFalse(BannerAdSlotMetrics.shouldRecreateAdView(328, 328, unitA, unitA))
        assertFalse(BannerAdSlotMetrics.shouldRecreateAdView(328, 336, unitA, unitA))
        assertFalse(BannerAdSlotMetrics.shouldRecreateAdView(328, 320, unitA, unitA))
        assertTrue(BannerAdSlotMetrics.shouldRecreateAdView(328, 337, unitA, unitA))
        assertTrue(BannerAdSlotMetrics.shouldRecreateAdView(328, 319, unitA, unitA))
        assertTrue(BannerAdSlotMetrics.shouldRecreateAdView(328, 328, unitA, unitB))
    }

    @Test
    fun `pure creative height and collapse resolution handles all 7 non-ready or ineligible states`() {
        assertEquals(50.dp, resolveBannerCreativeHeightDp(null))
        assertEquals(50.dp, resolveBannerCreativeHeightDp(0))
        assertEquals(61.dp, resolveBannerCreativeHeightDp(61))

        assertEquals(12, resolveBannerHorizontalMarginDp(320))
        assertEquals(16, resolveBannerHorizontalMarginDp(360))
        assertEquals(296, resolveAdaptiveBannerWidthDp(320))
        assertEquals(328, resolveAdaptiveBannerWidthDp(360))
        assertEquals(379, resolveAdaptiveBannerWidthDp(411))

        val unitId = "ca-app-pub-3940256099942544/9214589741"
        assertEquals(
            60.dp,
            resolveVisibleBannerSlotHeightDp(
                adsEnabled = true,
                canRequestAds = true,
                isOnline = true,
                isImeVisible = false,
                adUnitId = unitId,
                loadState = BannerAdLoadState.LOADED,
                adSizeHeightDp = 60,
                barClearance = FLOATING_BOTTOM_BAR_CLEARANCE,
            ),
        )

        // All collapse conditions must return 0.dp
        val collapseCases = listOf(
            resolveVisibleBannerSlotHeightDp(true, true, true, false, unitId, BannerAdLoadState.FAILED, 60, FLOATING_BOTTOM_BAR_CLEARANCE),
            resolveVisibleBannerSlotHeightDp(true, true, true, false, unitId, BannerAdLoadState.LOADING, 60, FLOATING_BOTTOM_BAR_CLEARANCE),
            resolveVisibleBannerSlotHeightDp(false, true, true, false, unitId, BannerAdLoadState.LOADED, 60, FLOATING_BOTTOM_BAR_CLEARANCE),
            resolveVisibleBannerSlotHeightDp(true, false, true, false, unitId, BannerAdLoadState.LOADED, 60, FLOATING_BOTTOM_BAR_CLEARANCE),
            resolveVisibleBannerSlotHeightDp(true, true, false, false, unitId, BannerAdLoadState.LOADED, 60, FLOATING_BOTTOM_BAR_CLEARANCE),
            resolveVisibleBannerSlotHeightDp(true, true, true, true, unitId, BannerAdLoadState.LOADED, 60, FLOATING_BOTTOM_BAR_CLEARANCE),
            resolveVisibleBannerSlotHeightDp(true, true, true, false, "", BannerAdLoadState.LOADED, 60, FLOATING_BOTTOM_BAR_CLEARANCE),
        )
        collapseCases.forEach { collapsedHeight ->
            assertEquals(0.dp, collapsedHeight)
        }
    }

    @Test
    @Config(qualifiers = "en-w450dp-h900dp", fontScale = 1.3f)
    fun `frameless ad banner aligns with pill at 320dp 360dp 411dp under fontScale 1_3 with zero fill or border`() {
        var hostWidth by mutableStateOf(320.dp)
        var reportedAdHeight by mutableStateOf(0.dp)
        var loadState by mutableStateOf(BannerAdLoadState.LOADED)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                CompositionLocalProvider(
                    LocalFloatingBottomBarClearance provides FLOATING_BOTTOM_BAR_CLEARANCE,
                    LocalAdBannerHeightDp provides reportedAdHeight,
                    LocalBannerAdTestState provides loadState,
                ) {
                    Box(modifier = Modifier.width(hostWidth).height(260.dp)) {
                        LiquidGlassAdBannerSlot(
                            adUnitId = "ca-app-pub-3940256099942544/9214589741",
                            refreshTick = 0,
                            adsEnabled = true,
                            canRequestAds = true,
                            isOnline = true,
                            onSlotHeightChanged = { reportedAdHeight = it },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                        FloatingGlassBottomBar(
                            items = listOf(
                                FloatingBarItem("h", "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
                                FloatingBarItem("a", "Attendance", Icons.Rounded.Home, Icons.Outlined.Home, "nav_att"),
                            ),
                            selectedIndex = 0,
                            onSelect = {},
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }

        listOf(320.dp to 12.dp, 360.dp to 16.dp, 411.dp to 16.dp).forEach { (width, expectedMargin) ->
            composeRule.runOnUiThread { hostWidth = width }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("ad_banner_card").assertDoesNotExist()
            val frame = composeRule.onNodeWithTag("ad_banner_frame").getBoundsInRoot()
            val bar = composeRule.onNodeWithTag("floating_bottom_bar").getBoundsInRoot()
            assertEquals(bar.left, frame.left)
            assertEquals(bar.right, frame.right)
            assertEquals(expectedMargin, frame.left)
            assertTrue("Expected 4dp gap at $width", (bar.top - frame.bottom) in 3.5.dp..4.5.dp)

            val frameMods = composeRule.onNodeWithTag("ad_banner_frame").fetchSemanticsNode()
                .layoutInfo.getModifierInfo().map { it.modifier.toString() }
            assertFalse(frameMods.any { it.contains("Background") || it.contains("Border") })
        }
    }

    @Test
    fun `scroll bottom padding drops ad height immediately when banner collapses`() {
        var adHeight by mutableStateOf(56.dp)
        var resolvedPadding by mutableStateOf(0.dp)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, isHindi = true, reduceMotion = true) {
                CompositionLocalProvider(
                    LocalFloatingBottomBarClearance provides FLOATING_BOTTOM_BAR_CLEARANCE,
                    LocalAdBannerHeightDp provides adHeight,
                    LocalAdBottomReservedByHost provides false,
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        resolvedPadding = rememberScrollBottomPadding()
                    }
                }
            }
        }

        composeRule.waitForIdle()
        assertEquals(150.dp, resolvedPadding)

        composeRule.runOnUiThread { adHeight = 0.dp }
        composeRule.waitForIdle()
        assertEquals(94.dp, resolvedPadding)
    }

    @Test
    fun `banner slot appears only in MainPortalShell with consent gating and zero other banner hosts`() {
        val mainDir = listOf(File("src/main/java"), File("app/src/main/java")).first { it.exists() }
        val bannerCallers = mutableListOf<String>()
        mainDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val text = file.readText()
                if (file.name !in setOf("AdMobComponents.kt", "BannerAd.kt") && text.contains("LiquidGlassAdBannerSlot(")) {
                    bannerCallers += file.name
                }
                assertFalse("${file.name} must not introduce native ads", text.contains("NativeAd"))
                assertFalse("${file.name} must not introduce rewarded ads", text.contains("RewardedAd"))
                if (file.name != "AdManager.kt") {
                    assertFalse("${file.name} must not introduce app-open ads outside AdManager.kt", text.contains("AppOpenAd"))
                }
            }
        assertEquals(listOf("SchoolParentApp.kt"), bannerCallers)

        val shellText = mainDir.walkTopDown().first { it.name == "SchoolParentApp.kt" }.readText()
        assertTrue(
            "MainPortalShell must pass canRequestAds = uiState.canRequestAds to LiquidGlassAdBannerSlot",
            shellText.contains("canRequestAds = uiState.canRequestAds"),
        )
    }
}
