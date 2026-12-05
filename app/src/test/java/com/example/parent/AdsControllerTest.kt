package com.example.parent

import com.example.parent.ads.AdsConfig
import com.example.parent.ads.AdsController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdsControllerTest {

    @Test
    fun `interstitial allowed on first completed task when online and outside sign in`() {
        var now = 1_000_000L
        val controller = AdsController(timeProvider = { now })

        var shownCount = 0
        val triggered = controller.onTaskCompleted(
            isSignInFlow = false,
            isOfflineDialogVisible = false,
            isTaskInProgress = false,
        ) {
            shownCount += 1
        }

        assertTrue(triggered)
        assertEquals(1, shownCount)
        assertEquals(1, controller.interstitialShowCount)
    }

    @Test
    fun `interstitial enforces minimum 5 minute gap between impressions`() {
        var now = 1_000_000L
        val controller = AdsController(timeProvider = { now })

        // First impression succeeds
        assertTrue(
            controller.onTaskCompleted(
                isSignInFlow = false,
                isOfflineDialogVisible = false,
                isTaskInProgress = false,
            ) {},
        )

        // 4 minutes 59 seconds later -> blocked
        now += AdsController.INTERSTITIAL_MIN_GAP_MS - 1_000L
        assertFalse(
            controller.onTaskCompleted(
                isSignInFlow = false,
                isOfflineDialogVisible = false,
                isTaskInProgress = false,
            ) {},
        )
        assertEquals(1_000L, controller.remainingInterstitialCooldownMs())

        // Exact 5 minute mark -> allowed
        now += 1_000L
        assertTrue(
            controller.onTaskCompleted(
                isSignInFlow = false,
                isOfflineDialogVisible = false,
                isTaskInProgress = false,
            ) {},
        )
        assertEquals(2, controller.interstitialShowCount)
    }

    @Test
    fun `interstitial blocked during sign in offline dialog or ongoing task`() {
        val controller = AdsController(timeProvider = { 5_000_000L })

        assertFalse(
            controller.canShowInterstitial(
                isSignInFlow = true,
                isOfflineDialogVisible = false,
                isTaskInProgress = false,
            ),
        )
        assertFalse(
            controller.canShowInterstitial(
                isSignInFlow = false,
                isOfflineDialogVisible = true,
                isTaskInProgress = false,
            ),
        )
        assertFalse(
            controller.canShowInterstitial(
                isSignInFlow = false,
                isOfflineDialogVisible = false,
                isTaskInProgress = true,
            ),
        )
    }

    @Test
    fun `banner refresh enforces 60 second interval and requires visible online state`() {
        var now = 10_000L
        val controller = AdsController(timeProvider = { now })

        assertFalse(controller.shouldRefreshBanner(isBannerVisible = false, isOnline = true))
        assertFalse(controller.shouldRefreshBanner(isBannerVisible = true, isOnline = false))
        assertTrue(controller.shouldRefreshBanner(isBannerVisible = true, isOnline = true))

        controller.markBannerRefreshed()
        assertEquals(1, controller.bannerRefreshTick.value)

        // 59s later -> should not refresh yet
        now += 59_000L
        assertFalse(controller.shouldRefreshBanner(isBannerVisible = true, isOnline = true))

        // 60s mark -> allowed
        now += 1_000L
        assertTrue(controller.shouldRefreshBanner(isBannerVisible = true, isOnline = true))
    }

    @Test
    fun `remote switch disables both banner and interstitial ads immediately`() {
        val controller = AdsController(timeProvider = { 10_000L })
        controller.setAdsEnabled(false)

        assertFalse(controller.adsEnabled.value)
        assertFalse(controller.shouldRefreshBanner(isBannerVisible = true, isOnline = true))
        assertFalse(
            controller.onTaskCompleted(
                isSignInFlow = false,
                isOfflineDialogVisible = false,
                isTaskInProgress = false,
            ) {},
        )

        controller.setAdsEnabled(true)
        assertTrue(controller.shouldRefreshBanner(isBannerVisible = true, isOnline = true))
    }

    @Test
    fun `remote config defaults preserve 60s banner, 300s interstitial gap, and 12h fetch interval`() {
        val defaults = AdsConfig()
        assertTrue(defaults.adsEnabled)
        assertTrue(defaults.bannerEnabled)
        assertTrue(defaults.interstitialEnabled)
        assertEquals(60L, defaults.bannerRefreshSeconds)
        assertEquals(300L, defaults.interstitialMinGapSeconds)
        assertEquals(43_200L, AdsConfig.MIN_FETCH_INTERVAL_SECONDS)

        val controller = AdsController(timeProvider = { 10_000L })
        assertEquals(60_000L, controller.bannerRefreshIntervalMs())
        assertEquals(300_000L, controller.interstitialMinGapMs())
    }

    @Test
    fun `remote config enforces safe minimum floors of 30s banner and 120s interstitial gap`() {
        val controller = AdsController(timeProvider = { 10_000L })
        controller.applyRemoteConfig(
            AdsConfig(
                adsEnabled = true,
                bannerEnabled = true,
                interstitialEnabled = true,
                bannerRefreshSeconds = 5L,
                interstitialMinGapSeconds = 10L,
            ),
        )

        assertEquals(30_000L, controller.bannerRefreshIntervalMs())
        assertEquals(120_000L, controller.interstitialMinGapMs())
    }

    @Test
    fun `remote config disables only banner or only interstitial independently`() {
        val controller = AdsController(timeProvider = { 10_000L })

        controller.applyRemoteConfig(AdsConfig(adsEnabled = true, bannerEnabled = false, interstitialEnabled = true))
        assertTrue(controller.adsEnabled.value)
        assertFalse(controller.bannerEnabled.value)
        assertTrue(controller.interstitialEnabled.value)
        assertFalse(controller.shouldRefreshBanner(isBannerVisible = true, isOnline = true))
        assertTrue(controller.canShowInterstitial(isSignInFlow = false, isOfflineDialogVisible = false, isTaskInProgress = false))

        controller.applyRemoteConfig(AdsConfig(adsEnabled = true, bannerEnabled = true, interstitialEnabled = false))
        assertTrue(controller.bannerEnabled.value)
        assertFalse(controller.interstitialEnabled.value)
        assertTrue(controller.shouldRefreshBanner(isBannerVisible = true, isOnline = true))
        assertFalse(controller.canShowInterstitial(isSignInFlow = false, isOfflineDialogVisible = false, isTaskInProgress = false))
    }

    @Test
    fun `ump consent false blocks all ad requests until canRequestAds becomes true`() {
        val controller = AdsController(
            timeProvider = { 10_000L },
            initialConsentGranted = false,
        )

        assertFalse(controller.adsEnabled.value)
        assertFalse(controller.bannerEnabled.value)
        assertFalse(controller.interstitialEnabled.value)
        assertFalse(controller.shouldRefreshBanner(isBannerVisible = true, isOnline = true))
        assertFalse(
            controller.onTaskCompleted(
                isSignInFlow = false,
                isOfflineDialogVisible = false,
                isTaskInProgress = false,
            ) {},
        )

        controller.setConsentCanRequestAds(true)
        assertTrue(controller.adsEnabled.value)
        assertTrue(controller.bannerEnabled.value)
        assertTrue(controller.interstitialEnabled.value)
        assertTrue(controller.shouldRefreshBanner(isBannerVisible = true, isOnline = true))
        assertTrue(
            controller.onTaskCompleted(
                isSignInFlow = false,
                isOfflineDialogVisible = false,
                isTaskInProgress = false,
            ) {},
        )
    }
}
