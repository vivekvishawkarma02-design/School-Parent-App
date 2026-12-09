package com.example.parent.ads

import android.app.Activity
import android.content.Context
import android.graphics.Color as AndroidColor
import android.util.Log
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.parent.BuildConfig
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
import kotlinx.coroutines.delay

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
 * Frameless banner ad slot anchored 4dp above the floating bottom bar pill with matching left/right edges.
 * Draws zero background fill, zero border, and zero inner card padding around the ad creative (only a 14dp
 * creative corner clip when loaded). Collapses completely to 0dp whenever an ad is failed, not ready,
 * ineligible, ad-free, offline, IME-obscured, or lacks UMP consent.
 */
@Composable
fun LiquidGlassAdBannerSlot(
    adUnitId: String,
    refreshTick: Int,
    adsEnabled: Boolean,
    isOnline: Boolean,
    modifier: Modifier = Modifier,
    canRequestAds: Boolean = true,
    onSlotHeightChanged: (Dp) -> Unit = {},
) {
    val isImeVisible = rememberIsImeVisible()
    val isSlotEligible = adsEnabled &&
        canRequestAds &&
        isOnline &&
        !isImeVisible &&
        adUnitId.isNotBlank()

    if (BuildConfig.DEBUG) {
        LaunchedEffect(isSlotEligible, adsEnabled, canRequestAds, isOnline, isImeVisible) {
            Log.w(
                "AdBanner",
                "eligibility=$isSlotEligible adsEnabled=$adsEnabled consent=$canRequestAds online=$isOnline ime=$isImeVisible",
            )
        }
    }

    if (!isSlotEligible) {
        LaunchedEffect(Unit) { onSlotHeightChanged(0.dp) }
        return
    }

    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val barClearance = LocalFloatingBottomBarClearance.current
    val supportsGlass = LocalGlassCapability.current.supportsLiquidGlass
    val testOverrideState = LocalBannerAdTestState.current
    val creativeShape = RoundedCornerShape(BannerAdSlotMetrics.CREATIVE_CORNER_RADIUS)

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val availableWidthDp = maxWidth.value.toInt().coerceAtLeast(320)
        val geometry = FloatingBottomBarMetrics.compute(
            availableWidth = maxWidth,
            supportsGlass = supportsGlass,
        )
        val rawBannerWidthDp = resolveAdaptiveBannerWidthDp(availableWidthDp)
        var activeAdUnitId by remember { mutableStateOf(adUnitId) }
        var activeBannerWidthDp by remember { mutableIntStateOf(rawBannerWidthDp) }
        if (BannerAdSlotMetrics.shouldRecreateAdView(
                previousWidthDp = activeBannerWidthDp,
                currentWidthDp = rawBannerWidthDp,
                previousAdUnitId = activeAdUnitId,
                currentAdUnitId = adUnitId,
            )
        ) {
            activeAdUnitId = adUnitId
            activeBannerWidthDp = rawBannerWidthDp
        }

        val adSize = remember(activeAdUnitId, activeBannerWidthDp) {
            computeAdaptiveBannerAdSizeForWidth(context, activeBannerWidthDp)
        }
        if (BuildConfig.DEBUG) {
            LaunchedEffect(adSize) {
                Log.w("AdBanner", "adSize=${adSize.width}x${adSize.height}dp slotWidth=${activeBannerWidthDp}dp")
            }
        }

        val adHeightDp = resolveBannerCreativeHeightDp(adSize.height)
        val bottomSpacing = if (barClearance > 0.dp) {
            barClearance
        } else {
            BannerAdSlotMetrics.RAIL_MODE_BOTTOM_PADDING
        }

        var sdkLoadState by remember(activeAdUnitId, activeBannerWidthDp) {
            mutableStateOf(BannerAdLoadState.LOADING)
        }
        var attemptsInVisit by remember(activeAdUnitId, activeBannerWidthDp) {
            mutableIntStateOf(0)
        }
        var retryTrigger by remember(activeAdUnitId, activeBannerWidthDp) {
            mutableIntStateOf(0)
        }
        var wasOnline by remember { mutableStateOf(isOnline) }
        LaunchedEffect(isOnline) {
            if (!wasOnline && isOnline && sdkLoadState == BannerAdLoadState.FAILED) {
                attemptsInVisit = 0
                retryTrigger += 1
            }
            wasOnline = isOnline
        }

        LaunchedEffect(sdkLoadState, attemptsInVisit) {
            if (sdkLoadState == BannerAdLoadState.FAILED && testOverrideState == null && !isPreview) {
                val delayMs = BannerAdSlotMetrics.computeRetryDelayMs(attemptsInVisit)
                if (delayMs != null) {
                    if (BuildConfig.DEBUG) {
                        Log.w("AdBanner", "retryScheduled nextAttempt=${attemptsInVisit + 1} delayMs=$delayMs")
                    }
                    delay(delayMs)
                    sdkLoadState = BannerAdLoadState.LOADING
                    retryTrigger += 1
                } else if (BuildConfig.DEBUG) {
                    Log.w("AdBanner", "retryExhausted attempts=$attemptsInVisit")
                }
            }
        }

        val effectiveLoadState = testOverrideState ?: sdkLoadState
        val isAdVisible = effectiveLoadState == BannerAdLoadState.LOADED
        val reportedHeight = resolveVisibleBannerSlotHeightDp(
            adsEnabled = adsEnabled,
            canRequestAds = canRequestAds,
            isOnline = isOnline,
            isImeVisible = isImeVisible,
            adUnitId = adUnitId,
            loadState = effectiveLoadState,
            adSizeHeightDp = adSize.height,
            barClearance = barClearance,
        )

        LaunchedEffect(reportedHeight) {
            onSlotHeightChanged(reportedHeight)
        }

        if (isPreview || testOverrideState != null) {
            if (!isAdVisible) {
                return@BoxWithConstraints
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ad_banner_container")
                    .padding(
                        top = BannerAdSlotMetrics.TOP_BADGE_CLEARANCE,
                        bottom = bottomSpacing,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = geometry.horizontalMargin)
                        .height(adHeightDp)
                        .clip(creativeShape)
                        .clipToBounds()
                        .testTag("ad_banner_frame"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.ad_banner_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            return@BoxWithConstraints
        }

        val adView = remember(activeAdUnitId, activeBannerWidthDp) {
            configureGlobalAdRequestConfiguration()
            AdView(context).apply {
                setBackgroundColor(AndroidColor.TRANSPARENT)
                setAdSize(adSize)
                this.adUnitId = activeAdUnitId
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                )
                adListener = object : AdListener() {
                    override fun onAdLoaded() {
                        attemptsInVisit = 0
                        sdkLoadState = BannerAdLoadState.LOADED
                        if (BuildConfig.DEBUG) {
                            Log.w("AdBanner", "onAdLoaded ${adSize.width}x${adSize.height}dp")
                        }
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        attemptsInVisit += 1
                        sdkLoadState = BannerAdLoadState.FAILED
                        if (BuildConfig.DEBUG) {
                            Log.w("AdBanner", "onAdFailedToLoad code=${error.code} message=${error.message}")
                        }
                    }
                }
            }
        }

        LaunchedEffect(adView, refreshTick, retryTrigger) {
            if (sdkLoadState != BannerAdLoadState.LOADED) {
                sdkLoadState = BannerAdLoadState.LOADING
            }
            configureGlobalAdRequestConfiguration()
            runCatching {
                adView.loadAd(AdRequest.Builder().build())
            }.onFailure { throwable ->
                attemptsInVisit += 1
                sdkLoadState = BannerAdLoadState.FAILED
                if (BuildConfig.DEBUG) {
                    Log.w("AdBanner", "loadAdException type=${throwable.javaClass.simpleName}")
                }
            }
        }

        val lifecycleOwner = LocalLifecycleOwner.current
        var hasPaused by remember(adView) { mutableStateOf(false) }
        DisposableEffect(adView, lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> {
                        hasPaused = true
                        runCatching { adView.pause() }
                    }

                    Lifecycle.Event.ON_RESUME -> {
                        runCatching { adView.resume() }
                        if (hasPaused) {
                            hasPaused = false
                            if (sdkLoadState == BannerAdLoadState.FAILED) {
                                attemptsInVisit = 0
                                retryTrigger += 1
                            }
                        }
                    }

                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        DisposableEffect(adView) {
            onDispose {
                runCatching { adView.destroy() }
            }
        }

        val outerModifier = if (isAdVisible) {
            Modifier
                .fillMaxWidth()
                .testTag("ad_banner_container")
                .padding(
                    top = BannerAdSlotMetrics.TOP_BADGE_CLEARANCE,
                    bottom = bottomSpacing,
                )
        } else {
            // Keep AdView measured invisibly at 0dp layout height while loading/retrying so onAdLoaded can fire without empty gap.
            Modifier
                .fillMaxWidth()
                .height(0.dp)
                .clipToBounds()
                .alpha(0f)
        }
        val innerModifier = if (isAdVisible) {
            Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.horizontalMargin)
                .height(adHeightDp)
                .clip(creativeShape)
                .clipToBounds()
                .testTag("ad_banner_frame")
        } else {
            Modifier.requiredSize(
                width = activeBannerWidthDp.dp,
                height = adHeightDp,
            )
        }

        Box(
            modifier = outerModifier,
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = innerModifier,
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    factory = { adView },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
