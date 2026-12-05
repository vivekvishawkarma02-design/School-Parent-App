package com.example.parent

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
}
