package com.example.parent.ads

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

enum class BannerAdLoadState {
    LOADING,
    LOADED,
    FAILED,
}

object BannerAdSlotMetrics {
    val CREATIVE_CORNER_RADIUS = 14.dp
    val TOP_BADGE_CLEARANCE = 12.dp
    val RAIL_MODE_BOTTOM_PADDING = 8.dp
    const val DEFAULT_AD_HEIGHT_DP = 50
    const val WIDTH_RECREATION_THRESHOLD_DP = 8
    const val MAX_RETRY_ATTEMPTS_PER_VISIT = 5
    private val RETRY_BACKOFF_MS = longArrayOf(30_000L, 60_000L, 120_000L)

    /**
     * Pure retry backoff schedule after failed ad loads:
     * 1st failure -> 30s, 2nd failure -> 60s, 3rd+ failure -> 120s, stopping after [MAX_RETRY_ATTEMPTS_PER_VISIT] tries.
     *
     * @param totalAttemptsCompleted total load attempts already executed during this screen visit (>= 1 after 1st failure).
     */
    fun computeRetryDelayMs(totalAttemptsCompleted: Int): Long? {
        if (totalAttemptsCompleted <= 0) return RETRY_BACKOFF_MS.first()
        if (totalAttemptsCompleted >= MAX_RETRY_ATTEMPTS_PER_VISIT) return null
        val index = (totalAttemptsCompleted - 1).coerceIn(0, RETRY_BACKOFF_MS.lastIndex)
        return RETRY_BACKOFF_MS[index]
    }

    /**
     * Only recreate the underlying AdView when [currentAdUnitId] changes or slot width changes by > 8dp.
     */
    fun shouldRecreateAdView(
        previousWidthDp: Int?,
        currentWidthDp: Int,
        previousAdUnitId: String?,
        currentAdUnitId: String,
    ): Boolean {
        if (previousWidthDp == null) return true
        if (previousAdUnitId != currentAdUnitId) return true
        return abs(currentWidthDp - previousWidthDp) > WIDTH_RECREATION_THRESHOLD_DP
    }
}

fun resolveBannerHorizontalMarginDp(availableWidthDp: Int): Int =
    if (availableWidthDp < 360) 12 else 16

/**
 * Computes the adaptive banner width in dp matching the floating pill's horizontal margins
 * (`16dp` on `>=360dp`, `12dp` on `<360dp`), with zero card chrome or inner horizontal padding.
 */
fun resolveAdaptiveBannerWidthDp(availableWidthDp: Int): Int {
    val horizontalMargin = resolveBannerHorizontalMarginDp(availableWidthDp)
    return (availableWidthDp - (horizontalMargin * 2)).coerceAtLeast(280)
}

/**
 * Resolves the frameless ad creative height in dp from the adaptive AdSize height (`>= 50dp` default).
 */
fun resolveBannerCreativeHeightDp(adSizeHeightDp: Int?): Dp {
    val safeHeight = if (adSizeHeightDp != null && adSizeHeightDp > 0) {
        adSizeHeightDp
    } else {
        BannerAdSlotMetrics.DEFAULT_AD_HEIGHT_DP
    }
    return safeHeight.dp
}

/**
 * Resolves the bottom height reserved above the floating bar when an ad creative is ready.
 * Collapses completely to `0.dp` whenever the ad is failed, not ready, loading without an ad,
 * ineligible, ad-free, offline, IME-obscured, or missing consent.
 */
fun resolveVisibleBannerSlotHeightDp(
    adsEnabled: Boolean,
    canRequestAds: Boolean,
    isOnline: Boolean,
    isImeVisible: Boolean,
    adUnitId: String,
    loadState: BannerAdLoadState,
    adSizeHeightDp: Int?,
    barClearance: Dp,
): Dp {
    val isEligible = adsEnabled &&
        canRequestAds &&
        isOnline &&
        !isImeVisible &&
        adUnitId.isNotBlank()
    if (!isEligible || loadState != BannerAdLoadState.LOADED) {
        return 0.dp
    }
    val creativeHeight = resolveBannerCreativeHeightDp(adSizeHeightDp)
    val railBottomExtra = if (barClearance > 0.dp) 0.dp else BannerAdSlotMetrics.RAIL_MODE_BOTTOM_PADDING
    return creativeHeight + railBottomExtra
}
