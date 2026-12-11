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
 * Controlled by Firebase Remote Config (ads_enabled, banner_enabled, interstitial_enabled,
 * intervals with safe minimum floors) AND Google UMP consent status (canRequestAds).
 */
class AdsController(
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    val bannerAdUnitId: String = defaultBannerAdUnitId(),
    val interstitialAdUnitId: String = defaultInterstitialAdUnitId(),
    initialAdsEnabled: Boolean = true,
    initialConsentGranted: Boolean = true,
    initialConfig: AdsConfig = AdsConfig(adsEnabled = initialAdsEnabled),
) {
    private val _config = MutableStateFlow(initialConfig.sanitized())
    val config: StateFlow<AdsConfig> = _config.asStateFlow()

    private val _consentCanRequestAds = MutableStateFlow(initialConsentGranted)
    val consentCanRequestAds: StateFlow<Boolean> = _consentCanRequestAds.asStateFlow()

    private val _adsEnabled = MutableStateFlow(computeOverallAdsEnabled())
    val adsEnabled: StateFlow<Boolean> = _adsEnabled.asStateFlow()

    private val _bannerEnabled = MutableStateFlow(computeBannerEnabled())
    val bannerEnabled: StateFlow<Boolean> = _bannerEnabled.asStateFlow()

    private val _interstitialEnabled = MutableStateFlow(computeInterstitialEnabled())
    val interstitialEnabled: StateFlow<Boolean> = _interstitialEnabled.asStateFlow()

    private val _bannerRefreshTick = MutableStateFlow(0)
    val bannerRefreshTick: StateFlow<Int> = _bannerRefreshTick.asStateFlow()

    private var lastInterstitialShownAtMs: Long? = null
    private var lastBannerRefreshAtMs: Long? = null
    private var bannerTimerJob: Job? = null

    var interstitialShowCount: Int = 0
        private set

    fun setAdsEnabled(enabled: Boolean) {
        _config.value = _config.value.copy(adsEnabled = enabled)
        syncEffectiveFlags()
    }

    fun applyRemoteConfig(newConfig: AdsConfig) {
        _config.value = newConfig.sanitized()
        syncEffectiveFlags()
    }

    fun setConsentCanRequestAds(canRequestAds: Boolean) {
        _consentCanRequestAds.value = canRequestAds
        syncEffectiveFlags()
    }

    fun bannerRefreshIntervalMs(): Long = _config.value.bannerRefreshSeconds * 1000L

    fun interstitialMinGapMs(): Long = _config.value.interstitialMinGapSeconds * 1000L

    fun canShowInterstitial(
        isSignInFlow: Boolean,
        isOfflineDialogVisible: Boolean,
        isTaskInProgress: Boolean,
    ): Boolean {
        if (!_interstitialEnabled.value) return false
        if (isSignInFlow || isOfflineDialogVisible || isTaskInProgress) return false

        val lastShown = lastInterstitialShownAtMs ?: return true
        val elapsed = timeProvider() - lastShown
        return elapsed >= interstitialMinGapMs()
    }

    fun remainingInterstitialCooldownMs(): Long {
        val lastShown = lastInterstitialShownAtMs ?: return 0L
        val elapsed = timeProvider() - lastShown
        return (interstitialMinGapMs() - elapsed).coerceAtLeast(0L)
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
        if (!_bannerEnabled.value || !isBannerVisible || !isOnline) return false
        val lastRefresh = lastBannerRefreshAtMs ?: return true
        return (timeProvider() - lastRefresh) >= bannerRefreshIntervalMs()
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
                delay(bannerRefreshIntervalMs())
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

    private fun syncEffectiveFlags() {
        _adsEnabled.value = computeOverallAdsEnabled()
        _bannerEnabled.value = computeBannerEnabled()
        _interstitialEnabled.value = computeInterstitialEnabled()
    }

    private fun computeOverallAdsEnabled(): Boolean =
        _config.value.adsEnabled && _consentCanRequestAds.value

    private fun computeBannerEnabled(): Boolean =
        computeOverallAdsEnabled() && _config.value.bannerEnabled

    private fun computeInterstitialEnabled(): Boolean =
        computeOverallAdsEnabled() && _config.value.interstitialEnabled

    companion object {
        const val TEST_AD_UNIT_PREFIX = "ca-app-pub-3940256099942544"
        const val BANNER_REFRESH_INTERVAL_MS: Long = 60_000L
        const val INTERSTITIAL_MIN_GAP_MS: Long = 5 * 60_000L

        fun resolveAdUnitId(
            secretsValue: String,
            releaseOverride: String,
            allowTestAdIds: Boolean,
        ): String {
            val chosen = if (!allowTestAdIds && releaseOverride.isNotBlank()) {
                releaseOverride.trim()
            } else {
                secretsValue.trim()
            }
            if (!allowTestAdIds && chosen.startsWith(TEST_AD_UNIT_PREFIX)) {
                return ""
            }
            return chosen
        }

        fun defaultBannerAdUnitId(): String = resolveAdUnitId(
            secretsValue = BuildConfig.ADMOB_BANNER_AD_UNIT_ID,
            releaseOverride = BuildConfig.RELEASE_ADMOB_BANNER_OVERRIDE,
            allowTestAdIds = BuildConfig.ALLOW_TEST_AD_IDS,
        )

        fun defaultInterstitialAdUnitId(): String = resolveAdUnitId(
            secretsValue = BuildConfig.ADMOB_INTERSTITIAL_AD_UNIT_ID,
            releaseOverride = BuildConfig.RELEASE_ADMOB_INTERSTITIAL_OVERRIDE,
            allowTestAdIds = BuildConfig.ALLOW_TEST_AD_IDS,
        )
    }
}
