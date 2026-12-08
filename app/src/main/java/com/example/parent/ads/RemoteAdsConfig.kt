package com.example.parent.ads

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

data class AdsConfig(
    val adsEnabled: Boolean = DEFAULT_ADS_ENABLED,
    val bannerEnabled: Boolean = DEFAULT_BANNER_ENABLED,
    val interstitialEnabled: Boolean = DEFAULT_INTERSTITIAL_ENABLED,
    val bannerRefreshSeconds: Long = DEFAULT_BANNER_REFRESH_SECONDS,
    val interstitialMinGapSeconds: Long = DEFAULT_INTERSTITIAL_MIN_GAP_SECONDS,
) {
    fun sanitized(): AdsConfig = copy(
        bannerRefreshSeconds = bannerRefreshSeconds.coerceAtLeast(MIN_BANNER_REFRESH_SECONDS),
        interstitialMinGapSeconds = interstitialMinGapSeconds.coerceAtLeast(MIN_INTERSTITIAL_MIN_GAP_SECONDS),
    )

    companion object {
        const val KEY_ADS_ENABLED = "ads_enabled"
        const val KEY_BANNER_ENABLED = "banner_enabled"
        const val KEY_INTERSTITIAL_ENABLED = "interstitial_enabled"
        const val KEY_BANNER_REFRESH_SECONDS = "banner_refresh_seconds"
        const val KEY_INTERSTITIAL_MIN_GAP_SECONDS = "interstitial_min_gap_seconds"

        const val DEFAULT_ADS_ENABLED = true
        const val DEFAULT_BANNER_ENABLED = true
        const val DEFAULT_INTERSTITIAL_ENABLED = true
        const val DEFAULT_BANNER_REFRESH_SECONDS = 60L
        const val DEFAULT_INTERSTITIAL_MIN_GAP_SECONDS = 300L

        const val MIN_BANNER_REFRESH_SECONDS = 30L
        const val MIN_INTERSTITIAL_MIN_GAP_SECONDS = 120L
        const val MIN_FETCH_INTERVAL_SECONDS = 43_200L

        fun defaultMap(): Map<String, Any> = mapOf(
            KEY_ADS_ENABLED to DEFAULT_ADS_ENABLED,
            KEY_BANNER_ENABLED to DEFAULT_BANNER_ENABLED,
            KEY_INTERSTITIAL_ENABLED to DEFAULT_INTERSTITIAL_ENABLED,
            KEY_BANNER_REFRESH_SECONDS to DEFAULT_BANNER_REFRESH_SECONDS,
            KEY_INTERSTITIAL_MIN_GAP_SECONDS to DEFAULT_INTERSTITIAL_MIN_GAP_SECONDS,
        )
    }
}

interface RemoteAdsConfigGateway {
    suspend fun fetchAndActivate(): AdsConfig
}

class FirebaseRemoteAdsConfigGateway(
    private val context: Context,
) : RemoteAdsConfigGateway {

    override suspend fun fetchAndActivate(): AdsConfig {
        val defaults = AdsConfig()
        val hasFirebase = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
        if (!hasFirebase) {
            return defaults
        }

        return runCatching {
            val remoteConfig = FirebaseRemoteConfig.getInstance()
            val settings = FirebaseRemoteConfigSettings.Builder()
                .setMinimumFetchIntervalInSeconds(AdsConfig.MIN_FETCH_INTERVAL_SECONDS)
                .build()
            remoteConfig.setConfigSettingsAsync(settings).awaitCompletion()
            remoteConfig.setDefaultsAsync(com.example.parent.data.RemoteConfigDefaults.allDefaults()).awaitCompletion()
            remoteConfig.fetchAndActivate().awaitCompletion()
            readConfig(remoteConfig)
        }.getOrDefault(defaults)
    }

    internal fun readConfig(remoteConfig: FirebaseRemoteConfig): AdsConfig {
        return AdsConfig(
            adsEnabled = remoteConfig.getBoolean(AdsConfig.KEY_ADS_ENABLED),
            bannerEnabled = remoteConfig.getBoolean(AdsConfig.KEY_BANNER_ENABLED),
            interstitialEnabled = remoteConfig.getBoolean(AdsConfig.KEY_INTERSTITIAL_ENABLED),
            bannerRefreshSeconds = remoteConfig.getLong(AdsConfig.KEY_BANNER_REFRESH_SECONDS),
            interstitialMinGapSeconds = remoteConfig.getLong(AdsConfig.KEY_INTERSTITIAL_MIN_GAP_SECONDS),
        ).sanitized()
    }

    private suspend fun <T> Task<T>.awaitCompletion(): T? = suspendCancellableCoroutine { cont ->
        addOnCompleteListener { task ->
            if (!cont.isActive) return@addOnCompleteListener
            if (task.isSuccessful) {
                cont.resume(task.result)
            } else {
                cont.resume(null)
            }
        }
    }
}
