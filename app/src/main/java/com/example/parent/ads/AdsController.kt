package com.example.parent.ads

import com.example.parent.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Centralized AdsController isolating all banner and interstitial ad rules.
 * Designed so a future remote switch can disable/enable all ads immediately.
 */
class AdsController(
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    val bannerAdUnitId: String = BuildConfig.ADMOB_BANNER_AD_UNIT_ID,
    val interstitialAdUnitId: String = BuildConfig.ADMOB_INTERSTITIAL_AD_UNIT_ID,
    initialAdsEnabled: Boolean = true,
) {
    private val _adsEnabled = MutableStateFlow(initialAdsEnabled)
    val adsEnabled: StateFlow<Boolean> = _adsEnabled.asStateFlow()

    private val _bannerRefreshTick = MutableStateFlow(0)
    val bannerRefreshTick: StateFlow<Int> = _bannerRefreshTick.asStateFlow()

    private var lastInterstitialShownAtMs: Long? = null
    private var lastBannerRefreshAtMs: Long? = null
    private var bannerTimerJob: Job? = null

    var interstitialShowCount: Int = 0
        private set

    fun setAdsEnabled(enabled: Boolean) {
        _adsEnabled.value = enabled
    }

    fun canShowInterstitial(
        isSignInFlow: Boolean,
        isOfflineDialogVisible: Boolean,
        isTaskInProgress: Boolean,
    ): Boolean {
        if (!_adsEnabled.value) return false
        if (isSignInFlow || isOfflineDialogVisible || isTaskInProgress) return false

        val lastShown = lastInterstitialShownAtMs ?: return true
        val elapsed = timeProvider() - lastShown
        return elapsed >= INTERSTITIAL_MIN_GAP_MS
    }

    fun remainingInterstitialCooldownMs(): Long {
        val lastShown = lastInterstitialShownAtMs ?: return 0L
        val elapsed = timeProvider() - lastShown
        return (INTERSTITIAL_MIN_GAP_MS - elapsed).coerceAtLeast(0L)
    }

    /**
     * Triggers an interstitial only after a user task finishes (e.g. closing receipt or result view).
     */
    fun onTaskCompleted(
        isSignInFlow: Boolean,
        isOfflineDialogVisible: Boolean,
        isTaskInProgress: Boolean = false,
        onShowInterstitial: (adUnitId: String) -> Unit,
    ): Boolean {
        if (!canShowInterstitial(isSignInFlow, isOfflineDialogVisible, isTaskInProgress)) {
            return false
        }
        lastInterstitialShownAtMs = timeProvider()
        interstitialShowCount += 1
        onShowInterstitial(interstitialAdUnitId)
        return true
    }

    fun shouldRefreshBanner(
        isBannerVisible: Boolean,
        isOnline: Boolean,
    ): Boolean {
        if (!_adsEnabled.value || !isBannerVisible || !isOnline) return false
        val lastRefresh = lastBannerRefreshAtMs ?: return true
        return (timeProvider() - lastRefresh) >= BANNER_REFRESH_INTERVAL_MS
    }

    fun markBannerRefreshed() {
        lastBannerRefreshAtMs = timeProvider()
        _bannerRefreshTick.value += 1
    }

    fun startBannerRefreshLoop(
        scope: CoroutineScope,
        isBannerVisible: () -> Boolean,
        isOnline: () -> Boolean,
    ) {
        bannerTimerJob?.cancel()
        bannerTimerJob = scope.launch {
            while (isActive) {
                delay(BANNER_REFRESH_INTERVAL_MS)
                if (shouldRefreshBanner(isBannerVisible(), isOnline())) {
                    markBannerRefreshed()
                }
            }
        }
    }

    fun stopBannerRefreshLoop() {
        bannerTimerJob?.cancel()
        bannerTimerJob = null
    }

    companion object {
        const val BANNER_REFRESH_INTERVAL_MS: Long = 60_000L
        const val INTERSTITIAL_MIN_GAP_MS: Long = 5 * 60_000L
    }
}
