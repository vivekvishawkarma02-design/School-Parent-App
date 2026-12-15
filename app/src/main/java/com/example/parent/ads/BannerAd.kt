package com.example.parent.ads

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
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Tracks a lifecycle-aware resumed state + single coroutine timer for the 60s banner refresh
 * (clamped 30..300s). Stops cleanly on ON_PAUSE and never creates duplicate timers on rotation.
 */
@Composable
fun rememberLifecycleBannerRefreshTick(
    isEligibleAndVisible: Boolean,
    refreshIntervalSec: Long = AdsPolicy.DEFAULT_BANNER_REFRESH_SEC,
    onTickFired: () -> Unit = {},
): Int {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                Lifecycle.Event.ON_DESTROY,
                -> isResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val safeIntervalMs = AdsPolicy.clampBannerRefreshSec(refreshIntervalSec) * 1000L
    var localTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(isResumed, isEligibleAndVisible, safeIntervalMs) {
        if (!isResumed || !isEligibleAndVisible) return@LaunchedEffect
        while (isActive) {
            delay(safeIntervalMs)
            localTick += 1
            onTickFired()
        }
    }
    return localTick
}

/**
 * Adaptive, frameless banner ad composable:
 * - Always visible at the bottom of content screens when loaded & eligible.
 * - Refreshes every 60 seconds (clamped 30..300s) via a single lifecycle-aware coroutine timer
 *   that pauses on ON_PAUSE and avoids duplicate timers across rotation.
 * - Collapses cleanly to 0dp when offline, failed, protected screen, keyboard open, or without consent.
 * - Uses fixed adaptive banner height while active so content never jumps or overlaps system bars.
 */
@Composable
fun BannerAd(
    adUnitId: String,
    adsEnabled: Boolean,
    isOnline: Boolean,
    modifier: Modifier = Modifier,
    refreshTick: Int = 0,
    refreshIntervalSec: Long = AdsPolicy.DEFAULT_BANNER_REFRESH_SEC,
    canRequestAds: Boolean = true,
    nonPersonalizedOnly: Boolean = false,
    onBannerError: (Int) -> Unit = {},
    onSlotHeightChanged: (Dp) -> Unit = {},
) {
    val isImeVisible = rememberIsImeVisible()
    val isSlotEligible = adsEnabled &&
        canRequestAds &&
        isOnline &&
        !isImeVisible &&
        adUnitId.isNotBlank()

    val lifecycleRefreshTick = rememberLifecycleBannerRefreshTick(
        isEligibleAndVisible = isSlotEligible,
        refreshIntervalSec = refreshIntervalSec,
    )
    val effectiveRefreshTick = if (refreshTick > 0 && lifecycleRefreshTick == 0) {
        refreshTick
    } else {
        lifecycleRefreshTick
    }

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
            computeBannerAdaptiveSizeForWidth(context, activeBannerWidthDp)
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
                val delayMs = AdsPolicy.computeExponentialBackoffMs(attemptsInVisit)
                if (delayMs != null) {
                    delay(delayMs)
                    sdkLoadState = BannerAdLoadState.LOADING
                    retryTrigger += 1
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
            AdManager.configureGlobalRequestConfiguration()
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
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        attemptsInVisit += 1
                        sdkLoadState = BannerAdLoadState.FAILED
                        onBannerError(error.code)
                    }
                }
            }
        }

        LaunchedEffect(adView, effectiveRefreshTick, retryTrigger, nonPersonalizedOnly) {
            if (sdkLoadState != BannerAdLoadState.LOADED) {
                sdkLoadState = BannerAdLoadState.LOADING
            }
            AdManager.configureGlobalRequestConfiguration()
            runCatching {
                adView.loadAd(AdManager.buildAdRequest(nonPersonalizedOnly = nonPersonalizedOnly))
            }.onFailure {
                attemptsInVisit += 1
                sdkLoadState = BannerAdLoadState.FAILED
                onBannerError(-1)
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

private fun computeBannerAdaptiveSizeForWidth(context: Context, targetWidthDp: Int): AdSize {
    val adaptive = runCatching {
        AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, targetWidthDp)
    }.getOrNull()
    return if (adaptive != null && adaptive.width > 0 && adaptive.height > 0) {
        adaptive
    } else {
        AdSize.BANNER
    }
}
