package com.example.parent.ads

import android.app.Activity
import android.content.Context
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.parent.R
import com.example.parent.ui.theme.LocalGlassColors
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

class AdMobInterstitialHost(
    private val context: Context,
    private val adUnitId: String,
) {
    private var loadedInterstitial: InterstitialAd? = null
    private var initialized = false

    fun ensureInitialized() {
        if (initialized) return
        runCatching {
            MobileAds.initialize(context) {}
            initialized = true
        }
        preload()
    }

    fun preload() {
        if (adUnitId.isBlank()) return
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

    fun showIfReady(activity: Activity?): Boolean {
        val ad = loadedInterstitial ?: run {
            preload()
            return false
        }
        if (activity == null) return false
        return runCatching {
            loadedInterstitial = null
            ad.show(activity)
            preload()
            true
        }.getOrDefault(false)
    }
}

/**
 * Dedicated bottom banner slot so ads never overlap interactive buttons or text.
 */
@Composable
fun LiquidGlassAdBannerSlot(
    adUnitId: String,
    refreshTick: Int,
    adsEnabled: Boolean,
    isOnline: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!adsEnabled || !isOnline || adUnitId.isBlank()) return

    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(shape)
            .background(glass.cardFill)
            .border(1.dp, glass.borderTop, shape)
            .height(54.dp)
            .testTag("ad_banner_container"),
        contentAlignment = Alignment.Center,
    ) {
        if (isPreview) {
            Text(
                text = stringResource(R.string.ad_banner_label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val adView = remember(adUnitId) {
                AdView(context).apply {
                    setAdSize(AdSize.BANNER)
                    this.adUnitId = adUnitId
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                    )
                }
            }

            LaunchedEffect(refreshTick, isOnline) {
                if (isOnline) {
                    runCatching {
                        adView.loadAd(AdRequest.Builder().build())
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
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
