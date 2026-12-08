package com.example.parent.ads

import android.app.Activity
import android.content.Context
import android.graphics.Color as AndroidColor
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.parent.R
import com.example.parent.ui.navigation.FloatingBottomBarMetrics
import com.example.parent.ui.navigation.LocalFloatingBottomBarClearance
import com.example.parent.ui.navigation.rememberIsImeVisible
import com.example.parent.ui.theme.LocalGlassCapability
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

enum class BannerAdLoadState {
    LOADING,
    LOADED,
    FAILED,
}

object AdBannerCardMetrics {
    val CARD_CORNER_RADIUS = 14.dp
    val INNER_HORIZONTAL_PADDING = 8.dp
    val INNER_TOP_MARGIN = 12.dp
    val INNER_BOTTOM_PADDING = 6.dp
    val RAIL_MODE_BOTTOM_PADDING = 8.dp
    val TOTAL_VERTICAL_CHROME = INNER_TOP_MARGIN + INNER_BOTTOM_PADDING // 18.dp
}

/**
 * Optional test override for [LiquidGlassAdBannerSlot] load state.
 * Always `null` in production so real [AdView] callbacks control slot visibility and sizing.
 */
val LocalBannerAdTestState = staticCompositionLocalOf<BannerAdLoadState?> { null }

/**
 * Computes the adaptive banner inner width in dp inside the rounded card margins
 * matching the floating pill's horizontal margins (`16dp` on `>=360dp`, `12dp` on `<360dp`)
 * minus inner card horizontal padding (`8dp * 2 = 16dp`).
 */
fun resolveAdaptiveBannerWidthDp(availableWidthDp: Int): Int {
    val cardHorizontalMargin = if (availableWidthDp < 360) 12 else 16
    val innerWidth = availableWidthDp - (cardHorizontalMargin * 2) - 16
    return innerWidth.coerceAtLeast(280)
}

/**
 * Resolves an anchored adaptive [AdSize] sized cleanly to fit inside the rounded ad card.
 */
fun computeAdaptiveBannerAdSize(context: Context, availableWidthDp: Int): AdSize {
    val targetWidth = resolveAdaptiveBannerWidthDp(availableWidthDp)
    val adaptive = runCatching {
        AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, targetWidth)
    }.getOrNull()
    return if (adaptive != null && adaptive.width > 0 && adaptive.height > 0) {
        adaptive
    } else {
        AdSize.BANNER
    }
}

/**
 * Configures global AdMob RequestConfiguration for a parent-facing (non-child-directed) app.
 * Caps content rating at PG and explicitly omits child-directed tagging.
 */
fun configureGlobalAdRequestConfiguration() {
    runCatching {
        val updated = MobileAds.getRequestConfiguration()
            .toBuilder()
            .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_PG)
            .build()
        MobileAds.setRequestConfiguration(updated)
    }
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
                AdRequest.Builder().build(),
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
 * Rounded banner ad card sharing the floating bottom bar's horizontal edges with a 4dp gap above it.
 * Reserves a fixed height while eligible or loading so lists never jump, reserves >= 12dp inner
 * top clearance for the "Test Ad" badge, and collapses to 0dp when ineligible, offline, IME open, or failed.
 */
@Composable
fun LiquidGlassAdBannerSlot(
    adUnitId: String,
    refreshTick: Int,
    adsEnabled: Boolean,
    isOnline: Boolean,
    modifier: Modifier = Modifier,
    onSlotHeightChanged: (Dp) -> Unit = {},
) {
    val isImeVisible = rememberIsImeVisible()
    if (!adsEnabled || !isOnline || isImeVisible || adUnitId.isBlank()) {
        LaunchedEffect(Unit) { onSlotHeightChanged(0.dp) }
        return
    }

    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val barClearance = LocalFloatingBottomBarClearance.current
    val supportsGlass = LocalGlassCapability.current.supportsLiquidGlass
    val testOverrideState = LocalBannerAdTestState.current

    val cardShape = RoundedCornerShape(AdBannerCardMetrics.CARD_CORNER_RADIUS)
    val cardFill = MaterialTheme.colorScheme.surfaceContainer
    val cardBorderColor = MaterialTheme.colorScheme.outlineVariant

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val availableWidthDp = maxWidth.value.toInt().coerceAtLeast(320)
        val geometry = FloatingBottomBarMetrics.compute(
            availableWidth = maxWidth,
            supportsGlass = supportsGlass,
        )
        val adSize = remember(availableWidthDp) {
            computeAdaptiveBannerAdSize(context, availableWidthDp)
        }
        val adHeightDp = adSize.height.coerceAtLeast(50).dp
        val totalCardHeight = adHeightDp + AdBannerCardMetrics.TOTAL_VERTICAL_CHROME
        val bottomSpacing = if (barClearance > 0.dp) {
            barClearance
        } else {
            AdBannerCardMetrics.RAIL_MODE_BOTTOM_PADDING
        }
        val reportedReservedHeight = if (barClearance > 0.dp) {
            totalCardHeight
        } else {
            totalCardHeight + AdBannerCardMetrics.RAIL_MODE_BOTTOM_PADDING
        }

        var sdkLoadState by remember(adUnitId, adSize) {
            mutableStateOf(BannerAdLoadState.LOADING)
        }
        val effectiveLoadState = testOverrideState ?: sdkLoadState
        val isFailed = effectiveLoadState == BannerAdLoadState.FAILED

        LaunchedEffect(isFailed, reportedReservedHeight) {
            onSlotHeightChanged(if (isFailed) 0.dp else reportedReservedHeight)
        }

        if (isFailed) {
            return@BoxWithConstraints
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = bottomSpacing)
                .testTag("ad_banner_container"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = geometry.horizontalMargin)
                    .height(totalCardHeight)
                    .clip(cardShape)
                    .background(color = cardFill, shape = cardShape)
                    .border(width = 1.dp, color = cardBorderColor, shape = cardShape)
                    .clipToBounds()
                    .testTag("ad_banner_card")
                    .padding(
                        start = AdBannerCardMetrics.INNER_HORIZONTAL_PADDING,
                        top = AdBannerCardMetrics.INNER_TOP_MARGIN,
                        end = AdBannerCardMetrics.INNER_HORIZONTAL_PADDING,
                        bottom = AdBannerCardMetrics.INNER_BOTTOM_PADDING,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(adHeightDp)
                        .clipToBounds()
                        .testTag("ad_banner_frame"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isPreview) {
                        Text(
                            text = stringResource(R.string.ad_banner_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val adView = remember(adUnitId, adSize) {
                            configureGlobalAdRequestConfiguration()
                            AdView(context).apply {
                                setBackgroundColor(AndroidColor.TRANSPARENT)
                                setAdSize(adSize)
                                this.adUnitId = adUnitId
                                layoutParams = FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                )
                                adListener = object : AdListener() {
                                    override fun onAdLoaded() {
                                        sdkLoadState = BannerAdLoadState.LOADED
                                    }

                                    override fun onAdFailedToLoad(error: LoadAdError) {
                                        sdkLoadState = BannerAdLoadState.FAILED
                                    }
                                }
                            }
                        }

                        LaunchedEffect(adView, refreshTick, isOnline, adsEnabled) {
                            if (isOnline && adsEnabled && testOverrideState == null) {
                                configureGlobalAdRequestConfiguration()
                                runCatching {
                                    adView.loadAd(AdRequest.Builder().build())
                                }.onFailure {
                                    sdkLoadState = BannerAdLoadState.FAILED
                                }
                            }
                        }

                        DisposableEffect(adView) {
                            onDispose {
                                runCatching { adView.destroy() }
                            }
                        }

                        AndroidView(
                            factory = { adView },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}
