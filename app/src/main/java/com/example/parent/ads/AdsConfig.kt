package com.example.parent.ads

import android.util.Log
import com.example.parent.BuildConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfig

/**
 * Resolved Parent ads configuration from Firebase Remote Config with safe clamps.
 */
data class ParentAdsConfig(
    val adsEnabled: Boolean = DEFAULT_ADS_ENABLED_PARENT,
    val interstitialIntervalMin: Long = AdsPolicy.DEFAULT_INTERSTITIAL_INTERVAL_MIN,
    val bannerRefreshSec: Long = AdsPolicy.DEFAULT_BANNER_REFRESH_SEC,
    val startupIntervalMin: Long = AdsPolicy.DEFAULT_STARTUP_INTERVAL_MIN,
) {
    fun clamped(): ParentAdsConfig = copy(
        interstitialIntervalMin = AdsPolicy.clampInterstitialIntervalMin(interstitialIntervalMin),
        bannerRefreshSec = AdsPolicy.clampBannerRefreshSec(bannerRefreshSec),
        startupIntervalMin = AdsPolicy.clampStartupIntervalMin(startupIntervalMin),
    )

    companion object {
        const val KEY_ADS_ENABLED_PARENT = "ads_enabled_parent"
        const val KEY_INTERSTITIAL_INTERVAL_MIN = "parent_interstitial_interval_min"
        const val KEY_BANNER_REFRESH_SEC = "parent_banner_refresh_sec"
        const val KEY_STARTUP_INTERVAL_MIN = "parent_startup_interval_min"

        const val DEFAULT_ADS_ENABLED_PARENT = true
        const val TAG = "ParentAdsConfig"

        fun defaultMap(): Map<String, Any> = mapOf(
            KEY_ADS_ENABLED_PARENT to DEFAULT_ADS_ENABLED_PARENT,
            KEY_INTERSTITIAL_INTERVAL_MIN to AdsPolicy.DEFAULT_INTERSTITIAL_INTERVAL_MIN,
            KEY_BANNER_REFRESH_SEC to AdsPolicy.DEFAULT_BANNER_REFRESH_SEC,
            KEY_STARTUP_INTERVAL_MIN to AdsPolicy.DEFAULT_STARTUP_INTERVAL_MIN,
        )

        fun fromRemoteConfig(remoteConfig: FirebaseRemoteConfig): ParentAdsConfig {
            val enabledParent = remoteConfig.getBoolean(KEY_ADS_ENABLED_PARENT)
            val legacyEnabled = remoteConfig.getBoolean(AdsConfig.KEY_ADS_ENABLED)
            return ParentAdsConfig(
                adsEnabled = enabledParent && legacyEnabled,
                interstitialIntervalMin = remoteConfig.getLong(KEY_INTERSTITIAL_INTERVAL_MIN),
                bannerRefreshSec = remoteConfig.getLong(KEY_BANNER_REFRESH_SEC),
                startupIntervalMin = remoteConfig.getLong(KEY_STARTUP_INTERVAL_MIN),
            ).clamped()
        }
    }
}

data class ResolvedAdUnitSet(
    val appId: String,
    val bannerUnitId: String,
    val interstitialUnitId: String,
    val appOpenUnitId: String,
    val isTestMode: Boolean,
    val adsDisabledDueToMissingSecrets: Boolean,
    val disabledReason: String? = null,
) {
    val hasAnyAdUnit: Boolean
        get() = !adsDisabledDueToMissingSecrets &&
            (bannerUnitId.isNotBlank() || interstitialUnitId.isNotBlank() || appOpenUnitId.isNotBlank())
}

/**
 * Resolves AdMob IDs safely across debug builds, demo mode, and release builds.
 *
 * - Debug builds & Demo mode ALWAYS use Google's official test ad unit IDs.
 * - Release builds read BuildConfig fields populated from GitHub secrets (`ADMOB_*_PARENT`).
 * - Empty or test-prefixed IDs in release never crash or ship test ads; the affected format
 *   (or all ads if App ID is empty) stays cleanly disabled with a non-secret log message.
 */
object ParentAdUnitResolver {
    const val TEST_PREFIX = "ca-app-pub-3940256099942544"
    const val GOOGLE_TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"
    const val GOOGLE_TEST_BANNER_ID = "ca-app-pub-3940256099942544/6300978111"
    const val GOOGLE_TEST_INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"
    const val GOOGLE_TEST_APP_OPEN_ID = "ca-app-pub-3940256099942544/9257395921"

    private const val LOG_TAG = "ParentAdUnits"

    fun resolve(
        isDebugBuild: Boolean = BuildConfig.DEBUG,
        isDemoMode: Boolean = false,
        releaseAppId: String = BuildConfig.ADMOB_APP_ID_PARENT,
        releaseBannerId: String = BuildConfig.ADMOB_BANNER_PARENT,
        releaseInterstitialId: String = BuildConfig.ADMOB_INTERSTITIAL_PARENT,
        releaseAppOpenId: String = BuildConfig.ADMOB_APPOPEN_PARENT,
        logWarnings: Boolean = true,
    ): ResolvedAdUnitSet {
        if (isDebugBuild || isDemoMode) {
            return ResolvedAdUnitSet(
                appId = GOOGLE_TEST_APP_ID,
                bannerUnitId = GOOGLE_TEST_BANNER_ID,
                interstitialUnitId = GOOGLE_TEST_INTERSTITIAL_ID,
                appOpenUnitId = GOOGLE_TEST_APP_OPEN_ID,
                isTestMode = true,
                adsDisabledDueToMissingSecrets = false,
                disabledReason = null,
            )
        }

        val cleanAppId = sanitizeReleaseId(releaseAppId)
        if (cleanAppId.isBlank()) {
            if (BuildConfig.DEBUG && logWarnings) {
                runCatching {
                    Log.w(LOG_TAG, "Release ads disabled: ADMOB_APP_ID_PARENT secret is empty or invalid.")
                }
            }
            return ResolvedAdUnitSet(
                appId = "",
                bannerUnitId = "",
                interstitialUnitId = "",
                appOpenUnitId = "",
                isTestMode = false,
                adsDisabledDueToMissingSecrets = true,
                disabledReason = "Missing ADMOB_APP_ID_PARENT secret",
            )
        }

        val cleanBanner = sanitizeReleaseId(releaseBannerId)
        val cleanInterstitial = sanitizeReleaseId(releaseInterstitialId)
        val cleanAppOpen = sanitizeReleaseId(releaseAppOpenId)

        val allFormatsEmpty = cleanBanner.isBlank() && cleanInterstitial.isBlank() && cleanAppOpen.isBlank()
        if (BuildConfig.DEBUG && allFormatsEmpty && logWarnings) {
            runCatching {
                Log.w(LOG_TAG, "Release ads disabled: all ad unit secrets (banner/interstitial/appopen) are empty.")
            }
        }

        return ResolvedAdUnitSet(
            appId = cleanAppId,
            bannerUnitId = cleanBanner,
            interstitialUnitId = cleanInterstitial,
            appOpenUnitId = cleanAppOpen,
            isTestMode = false,
            adsDisabledDueToMissingSecrets = allFormatsEmpty,
            disabledReason = if (allFormatsEmpty) "Missing unit secrets" else null,
        )
    }

    internal fun sanitizeReleaseId(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith(TEST_PREFIX)) return ""
        return trimmed
    }
}
