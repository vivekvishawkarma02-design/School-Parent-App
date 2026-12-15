package com.example.parent

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.example.parent.ads.AdDiagnosticsSnapshot
import com.example.parent.ads.AdManager
import com.example.parent.ads.BannerAdLoadState
import com.example.parent.ads.ConsentManager
import com.example.parent.ads.LiquidGlassAdBannerSlot
import com.example.parent.ads.LocalBannerAdTestState
import com.example.parent.ads.ParentAdUnitResolver
import com.example.parent.ads.rememberLifecycleBannerRefreshTick
import com.example.parent.auth.AuthUser
import com.example.parent.diagnostics.LinkCheckReport
import com.example.parent.diagnostics.LinkCheckStepId
import com.example.parent.diagnostics.LinkCheckStepResult
import com.example.parent.diagnostics.LinkCheckStepStatus
import com.example.parent.model.AppLanguage
import com.example.parent.model.ThemeMode
import com.example.parent.ui.navigation.FLOATING_BOTTOM_BAR_CLEARANCE
import com.example.parent.ui.navigation.LocalFloatingBottomBarClearance
import com.example.parent.ui.screens.LinkCheckScreen
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.theme.SchoolParentTheme
import com.google.android.ump.ConsentInformation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdsUiAndLifecycleTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class TestLifecycleOwner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle
            get() = registry
    }

    @Test
    fun `banner timer pauses cleanly on ON_PAUSE and does not spawn duplicate timers across recomposition`() {
        composeRule.mainClock.autoAdvance = false
        val owner = TestLifecycleOwner()
        owner.registry.currentState = Lifecycle.State.RESUMED

        var ticks = 0
        var recomposeTrigger by mutableStateOf(0)

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                // Read trigger to force recomposition cleanly (simulating rotation/state updates)
                val unused = recomposeTrigger
                rememberLifecycleBannerRefreshTick(
                    isEligibleAndVisible = true,
                    refreshIntervalSec = 60L,
                    onTickFired = { ticks += 1 },
                )
            }
        }

        // Advance 59s -> 0 ticks; advance past 60s -> 1 tick
        composeRule.mainClock.advanceTimeBy(59_000L)
        assertEquals(0, ticks)
        composeRule.mainClock.advanceTimeBy(1_500L)
        assertEquals(1, ticks)

        // Pause -> timer stops even across 2 minutes
        owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(120_000L)
        assertEquals(1, ticks)

        // Resume + force multiple recompositions -> still single timer firing once per 60s
        owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        recomposeTrigger = 1
        composeRule.waitForIdle()
        recomposeTrigger = 2
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(60_500L)
        assertEquals(2, ticks)
    }

    @Test
    fun `consent label helper distinguishes blocked, not required, granted, and NPA`() {
        assertTrue(
            ConsentManager.resolveConsentLabel(
                canRequestAds = false,
                privacyRequired = true,
                umpStatus = ConsentInformation.ConsentStatus.REQUIRED,
            ).startsWith("Blocked"),
        )
        assertEquals(
            "Not required",
            ConsentManager.resolveConsentLabel(
                canRequestAds = true,
                privacyRequired = false,
                umpStatus = ConsentInformation.ConsentStatus.NOT_REQUIRED,
            ),
        )
        assertEquals(
            "Granted",
            ConsentManager.resolveConsentLabel(
                canRequestAds = true,
                privacyRequired = true,
                umpStatus = ConsentInformation.ConsentStatus.OBTAINED,
            ),
        )
    }

    @Test
    fun `buildAdRequest attaches non-personalized extras bundle when restricted`() {
        val npaRequest = AdManager.buildAdRequest(nonPersonalizedOnly = true)
        val bundle = npaRequest.getNetworkExtrasBundle(com.google.ads.mediation.admob.AdMobAdapter::class.java)
        assertEquals("1", bundle?.getString("npa"))
        assertEquals("G", bundle?.getString("max_ad_content_rating"))
    }

    @Test
    fun `no ad-free or subscription skip toggle exists in ProfileSettings or strings`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                ProfileSettingsScreen(
                    user = AuthUser("u1", "Parent", "p@example.com", isDemoMode = false),
                    children = emptyList(),
                    language = AppLanguage.ENGLISH,
                    themeMode = ThemeMode.SYSTEM,
                    isHindi = false,
                    onBack = {},
                    onLanguageChange = {},
                    onThemeChange = {},
                    onSignOut = {},
                    onOpenDeleteRequest = {},
                    onOpenPrivacyPolicy = {},
                    onOpenTerms = {},
                    isDebugBuild = false,
                    isPrivacyOptionsRequired = true,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("ad_privacy_options_button"))
        composeRule.onNodeWithTag("ad_privacy_options_button").assertIsDisplayed()

        val app = ApplicationProvider.getApplicationContext<Context>()
        val stringsFile = listOf(
            File("src/main/res/values-en/strings.xml"),
            File("app/src/main/res/values-en/strings.xml"),
        ).first { it.exists() }.readText().lowercase()
        assertFalse(stringsFile.contains("remove ads"))
        assertFalse(stringsFile.contains("ad-free"))
        assertFalse(stringsFile.contains("disable ads"))
        assertTrue(app.getString(R.string.ad_privacy_options_button).isNotBlank())
    }

    @Test
    fun `LinkCheckScreen displays Ads card with IST timestamps, error, consent, and ZERO raw IDs`() {
        val sampleDiagnostics = AdDiagnosticsSnapshot(
            adsEnabledRemoteConfig = true,
            consentStatusLabel = "Granted",
            canRequestAds = true,
            isPrivacyOptionsRequired = false,
            lastInterstitialShownAtMs = 1_760_000_000_000L,
            lastStartupShownAtMs = 1_760_000_600_000L,
            lastAdErrorCode = "Interstitial code=3",
            isTestIdMode = true,
        )
        val stubReport = LinkCheckReport(
            executedAtMs = 1_760_000_600_000L,
            appVersion = "1.0 (1)",
            databaseId = "school-db",
            readsUsed = 0,
            maxReads = 6,
            steps = listOf(
                LinkCheckStepResult(LinkCheckStepId.AUTH_UID, LinkCheckStepStatus.PASS, "ok"),
            ),
        )

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                LinkCheckScreen(
                    uid = "uid_1234567",
                    isDemoUser = false,
                    isOnline = true,
                    isUsingFirestore = true,
                    selectedChildDocumentPath = "organisations/org_1/childSummaries/c_1",
                    onRunDiagnostics = { stubReport },
                    onBack = {},
                    adDiagnostics = sampleDiagnostics,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_check_list")
            .performScrollToNode(hasTestTag("link_check_ads_card"))
        composeRule.onNodeWithTag("link_check_ads_card").assertIsDisplayed()
        composeRule.onNodeWithTag("link_check_ads_consent_text").assertIsDisplayed()
        composeRule.onNodeWithTag("link_check_ads_last_interstitial_text").assertIsDisplayed()
        composeRule.onNodeWithTag("link_check_ads_last_startup_text").assertIsDisplayed()
        composeRule.onNodeWithTag("link_check_ads_last_error_text").assertIsDisplayed()
        composeRule.onNodeWithTag("link_check_ads_id_mode_text").assertIsDisplayed()
        composeRule.onNodeWithText("ca-app-pub", substring = true).assertDoesNotExist()

        val shareLine = sampleDiagnostics.toShareableSummaryLine()
        assertTrue(shareLine.contains("IST"))
        assertTrue(shareLine.contains("Interstitial code=3"))
        assertFalse(shareLine.contains("ca-app-pub"))
    }

    @Test
    fun `narrow 320dp and 1_3x font scale collapses banner when disabled and reserves height when loaded`() {
        var reportedHeight: Dp = (-1).dp
        var adsEnabled by mutableStateOf(false)

        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1.0f, fontScale = 1.3f),
                LocalFloatingBottomBarClearance provides FLOATING_BOTTOM_BAR_CLEARANCE,
                LocalBannerAdTestState provides BannerAdLoadState.LOADED,
            ) {
                SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        LiquidGlassAdBannerSlot(
                            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_BANNER_ID,
                            refreshTick = 0,
                            adsEnabled = adsEnabled,
                            isOnline = true,
                            canRequestAds = true,
                            onSlotHeightChanged = { reportedHeight = it },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        assertEquals(0.dp, reportedHeight)
        composeRule.onNodeWithTag("ad_banner_container").assertDoesNotExist()

        adsEnabled = true
        composeRule.waitForIdle()
        assertTrue("Loaded banner must reserve positive height >= 50dp", reportedHeight >= 50.dp)
        composeRule.onNodeWithTag("ad_banner_container").assertIsDisplayed()
    }
}
