package com.example.parent.ads

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

/**
 * Optional test override for [LiquidGlassAdBannerSlot] load state.
 * Always `null` in production so real [AdView] callbacks control slot visibility and sizing.
 */
val LocalBannerAdTestState = staticCompositionLocalOf<BannerAdLoadState?> { null }

/**
 * Resolves an anchored adaptive [AdSize] sized cleanly to match the floating bottom pill width.
 */
fun computeAdaptiveBannerAdSize(context: Context, availableWidthDp: Int): AdSize {
    val targetWidth = resolveAdaptiveBannerWidthDp(availableWidthDp)
    return computeAdaptiveBannerAdSizeForWidth(context, targetWidth)
}

internal fun computeAdaptiveBannerAdSizeForWidth(context: Context, targetWidthDp: Int): AdSize {
    val adaptive = runCatching {
        AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, targetWidthDp)
    }.getOrNull()
    return if (adaptive != null && adaptive.width > 0 && adaptive.height > 0) {
        adaptive
    } else {
        AdSize.BANNER
    }
}

/**
 * Configures global AdMob RequestConfiguration for a parent-facing (non-child-directed) app.
 * Caps content rating at G, marks tagForChildDirectedTreatment=false, and tags not under age of consent.
 */
fun configureGlobalAdRequestConfiguration() {
    AdManager.configureGlobalRequestConfiguration()
}

class AdMobInterstitialHost(
    private val context: Context,
    private val adUnitId: String,
) {
    private var loadedInterstitial: InterstitialAd? = null
    private var initialized = false

    fun ensureInitialized(canRequestAds: Boolean = true) {
        if (!canRequestAds) return
        if (!initialized) {
            configureGlobalAdRequestConfiguration()
            runCatching {
                MobileAds.initialize(context) {}
                initialized = true
            }
        }
        if (loadedInterstitial == null) {
            preload(canRequestAds = true)
        }
    }

    fun preload(canRequestAds: Boolean = true) {
        if (!canRequestAds || adUnitId.isBlank()) return
        configureGlobalAdRequestConfiguration()
        runCatching {
            InterstitialAd.load(
                context,
                adUnitId,
                AdManager.buildAdRequest(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        loadedInterstitial = ad
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        loadedInterstitial = null
                    }
                },
            )
        }
    }

    fun showIfReady(activity: Activity?, canRequestAds: Boolean = true): Boolean {
        if (!canRequestAds) return false
        val ad = loadedInterstitial ?: run {
            preload(canRequestAds = true)
            return false
        }
        if (activity == null) return false
        return runCatching {
            loadedInterstitial = null
            ad.show(activity)
            preload(canRequestAds = true)
            true
        }.getOrDefault(false)
    }
}

/**
 * Frameless banner ad slot anchored 4dp above the floating bottom bar pill with matching left/right edges.
 * Draws zero background fill, zero border, and zero inner card padding around the ad creative (only a 14dp
 * creative corner clip when loaded). Collapses completely to 0dp whenever an ad is failed, not ready,
 * ineligible, offline, IME-obscured, protected screen, or lacks UMP consent.
 */
@Composable
fun LiquidGlassAdBannerSlot(
    adUnitId: String,
    refreshTick: Int,
    adsEnabled: Boolean,
    isOnline: Boolean,
    modifier: Modifier = Modifier,
    canRequestAds: Boolean = true,
    refreshIntervalSec: Long = AdsPolicy.DEFAULT_BANNER_REFRESH_SEC,
    nonPersonalizedOnly: Boolean = false,
    onBannerError: (Int) -> Unit = {},
    onSlotHeightChanged: (Dp) -> Unit = {},
) {
    BannerAd(
        adUnitId = adUnitId,
        adsEnabled = adsEnabled,
        isOnline = isOnline,
        modifier = modifier,
        refreshTick = refreshTick,
        refreshIntervalSec = refreshIntervalSec,
        canRequestAds = canRequestAds,
        nonPersonalizedOnly = nonPersonalizedOnly,
        onBannerError = onBannerError,
        onSlotHeightChanged = onSlotHeightChanged,
    )
}
