package com.example.parent.ads

import android.app.Activity
import android.content.Context
import android.graphics.Color as AndroidColor
import android.widget.FrameLayout
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.alpha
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
import com.example.parent.ui.navigation.LocalFloatingBottomBarClearance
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

/**
 * Optional test override for [LiquidGlassAdBannerSlot] load state.
 * Always `null` in production so real [AdView] callbacks control slot visibility and sizing.
 */
val LocalBannerAdTestState = staticCompositionLocalOf<BannerAdLoadState?> { null }

/**
 * Computes the adaptive banner width in dp for a given container width.
 * Keeps full 320dp on narrow 320dp screens and applies 12dp side margins on wider screens.
 */
fun resolveAdaptiveBannerWidthDp(availableWidthDp: Int): Int {
    return if (availableWidthDp <= 344) {
        availableWidthDp.coerceAtLeast(320)
    } else {
        (availableWidthDp - 24).coerceAtLeast(320)
    }
}

/**
 * Resolves an anchored adaptive [AdSize] sized to the container width (minimum 320x50).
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
 * Frameless, adaptive bottom banner slot sitting cleanly above the floating pill bar.
 * Has no opaque background container or heavy border, clips the AdView cleanly to rounded corners,
 * and collapses to 0dp height when loading or failed so no empty frame or black bars ever appear.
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
    if (!adsEnabled || !isOnline || adUnitId.isBlank()) {
        LaunchedEffect(Unit) { onSlotHeightChanged(0.dp) }
        return
    }

    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val barClearance = LocalFloatingBottomBarClearance.current
    val testOverrideState = LocalBannerAdTestState.current
    val shape = RoundedCornerShape(16.dp)
    val hairlineBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = barClearance),
        contentAlignment = Alignment.Center,
    ) {
        val availableWidthDp = maxWidth.value.toInt().coerceAtLeast(320)
        val adSize = remember(availableWidthDp) {
            computeAdaptiveBannerAdSize(context, availableWidthDp)
        }
        val adWidthDp = adSize.width.coerceAtLeast(320).dp
        val adHeightDp = adSize.height.coerceAtLeast(50).dp

        var sdkLoadState by remember(adUnitId, adSize) {
            mutableStateOf(BannerAdLoadState.LOADING)
        }
        val effectiveLoadState = testOverrideState ?: sdkLoadState
        val isLoaded = effectiveLoadState == BannerAdLoadState.LOADED

        LaunchedEffect(isLoaded, adHeightDp) {
            onSlotHeightChanged(if (isLoaded) adHeightDp + 16.dp else 0.dp)
        }

        val containerModifier = if (isLoaded) {
            Modifier
                .fillMaxWidth()
                .testTag("ad_banner_container")
                .padding(top = 12.dp, bottom = 4.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .height(0.dp)
                .clipToBounds()
                .alpha(0f)
                .testTag("ad_banner_container")
        }

        Box(
            modifier = containerModifier,
            contentAlignment = Alignment.Center,
        ) {
            val adFrameModifier = Modifier
                .size(width = adWidthDp, height = adHeightDp)
                .clip(shape)
                .then(
                    if (isLoaded) {
                        Modifier.border(width = 1.dp, color = hairlineBorderColor, shape = shape)
                    } else {
                        Modifier
                    },
                )
                .testTag("ad_banner_frame")

            Box(
                modifier = adFrameModifier,
                contentAlignment = Alignment.Center,
            ) {
                if (isPreview) {
                    if (isLoaded) {
                        Text(
                            text = stringResource(R.string.ad_banner_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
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
