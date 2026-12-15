package com.example.parent.ads

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Log
import com.example.parent.BuildConfig
import com.example.parent.data.ParentPreferences
import com.example.parent.data.PreferencesRepository
import com.google.ads.mediation.admob.AdMobAdapter
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Strictly non-secret diagnostic snapshot surfaced in LinkCheckScreen and diagnostics reports.
 * Never holds or prints raw AdMob App IDs or Ad Unit IDs.
 */
data class AdDiagnosticsSnapshot(
    val adsEnabledRemoteConfig: Boolean = true,
    val consentStatusLabel: String = "Pending",
    val canRequestAds: Boolean = false,
    val isPrivacyOptionsRequired: Boolean = false,
    val lastInterstitialShownAtMs: Long = 0L,
    val lastStartupShownAtMs: Long = 0L,
    val lastAdErrorCode: String? = null,
    val isTestIdMode: Boolean = BuildConfig.DEBUG,
    val adsDisabledReason: String? = null,
) {
    fun formatTimestampIst(epochMs: Long): String {
        if (epochMs <= 0L) return "Never"
        return runCatching {
            IST_FORMATTER.format(Instant.ofEpochMilli(epochMs)) + " IST"
        }.getOrDefault("Never")
    }

    fun toShareableSummaryLine(): String {
        val lastInt = formatTimestampIst(lastInterstitialShownAtMs)
        val lastStartup = formatTimestampIst(lastStartupShownAtMs)
        val err = lastAdErrorCode?.takeIf { it.isNotBlank() } ?: "None"
        val mode = if (isTestIdMode) "TestIDs" else "ReleaseIDs"
        return "RC=$adsEnabledRemoteConfig Consent=$consentStatusLabel Mode=$mode LastInt=$lastInt LastStartup=$lastStartup LastErr=$err"
    }

    companion object {
        private val IST_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
        private val IST_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US).withZone(IST_ZONE)
    }
}

object AdDiagnosticsRegistry {
    private val _snapshot = MutableStateFlow(AdDiagnosticsSnapshot())
    val snapshot: StateFlow<AdDiagnosticsSnapshot> = _snapshot.asStateFlow()

    fun update(transform: (AdDiagnosticsSnapshot) -> AdDiagnosticsSnapshot) {
        _snapshot.value = transform(_snapshot.value)
    }

    fun replace(newSnapshot: AdDiagnosticsSnapshot) {
        _snapshot.value = newSnapshot
    }
}

interface AdMobFullScreenSdkBridge {
    fun initializeSdk(context: Context)
    fun configureRequestConfiguration()
    fun loadInterstitial(
        context: Context,
        adUnitId: String,
        request: AdRequest,
        onLoaded: (InterstitialAd) -> Unit,
        onFailed: (code: Int, message: String) -> Unit,
    )

    fun loadAppOpen(
        context: Context,
        adUnitId: String,
        request: AdRequest,
        onLoaded: (AppOpenAd) -> Unit,
        onFailed: (code: Int, message: String) -> Unit,
    )
}

object DefaultAdMobFullScreenSdkBridge : AdMobFullScreenSdkBridge {
    override fun initializeSdk(context: Context) {
        runCatching { MobileAds.initialize(context) {} }
    }

    override fun configureRequestConfiguration() {
        runCatching {
            val updated = MobileAds.getRequestConfiguration()
                .toBuilder()
                .setTagForChildDirectedTreatment(RequestConfiguration.TAG_FOR_CHILD_DIRECTED_TREATMENT_FALSE)
                .setTagForUnderAgeOfConsent(RequestConfiguration.TAG_FOR_UNDER_AGE_OF_CONSENT_FALSE)
                .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
                .build()
            MobileAds.setRequestConfiguration(updated)
        }
    }

    override fun loadInterstitial(
        context: Context,
        adUnitId: String,
        request: AdRequest,
        onLoaded: (InterstitialAd) -> Unit,
        onFailed: (code: Int, message: String) -> Unit,
    ) {
        runCatching {
            InterstitialAd.load(
                context,
                adUnitId,
                request,
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        onLoaded(ad)
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        onFailed(error.code, error.message)
                    }
                },
            )
        }.onFailure { err ->
            onFailed(-1, err::class.java.simpleName)
        }
    }

    override fun loadAppOpen(
        context: Context,
        adUnitId: String,
        request: AdRequest,
        onLoaded: (AppOpenAd) -> Unit,
        onFailed: (code: Int, message: String) -> Unit,
    ) {
        runCatching {
            AppOpenAd.load(
                context,
                adUnitId,
                request,
                object : AppOpenAd.AppOpenAdLoadCallback() {
                    override fun onAdLoaded(ad: AppOpenAd) {
                        onLoaded(ad)
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        onFailed(error.code, error.message)
                    }
                },
            )
        }.onFailure { err ->
            onFailed(-1, err::class.java.simpleName)
        }
    }
}

/**
 * Coordinates Banner, Interstitial, and Startup (App Open) ads for School Parent.
 *
 * Enforces:
 * - Uniform policy for every school (no school exceptions, no paid/subscription skip).
 * - Global RequestConfiguration (`tagForChildDirectedTreatment = false`, `maxAdContentRating = "G"`).
 * - UMP consent gating before every ad request (+ `npa=1` when restricted).
 * - Remote Config kill switch & clamped intervals (`10m` interstitial, `60s` banner, `30m` startup).
 * - Persistent DataStore timing state across app restarts.
 */
class AdManager(
    context: Context,
    private val preferences: ParentPreferences = PreferencesRepository(context.applicationContext),
    private val policy: AdsPolicy = AdsPolicy(),
    private val consentManager: ConsentManager = ConsentManager.shared(context.applicationContext),
    private val sdkBridge: AdMobFullScreenSdkBridge = DefaultAdMobFullScreenSdkBridge,
    private val isDebugBuild: Boolean = BuildConfig.DEBUG,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val appContext = context.applicationContext

    private val _parentConfig = MutableStateFlow(ParentAdsConfig())
    val parentConfig: StateFlow<ParentAdsConfig> = _parentConfig.asStateFlow()

    val consentSnapshot: StateFlow<ParentConsentSnapshot> = consentManager.snapshot

    private val _timingState = MutableStateFlow(AdsTimingState())
    val timingState: StateFlow<AdsTimingState> = _timingState.asStateFlow()

    private val _diagnostics = MutableStateFlow(
        AdDiagnosticsSnapshot(isTestIdMode = isDebugBuild),
    )
    val diagnostics: StateFlow<AdDiagnosticsSnapshot> = _diagnostics.asStateFlow()

    private var loadedInterstitial: InterstitialAd? = null
    private var loadedAppOpenAd: AppOpenAd? = null
    private var interstitialFailedAttempts = 0
    private var appOpenFailedAttempts = 0
    private var interstitialRetryJob: Job? = null
    private var appOpenRetryJob: Job? = null
    private var isInterstitialLoading = false
    private var isAppOpenLoading = false
    private var isFullScreenAdCurrentlyShowing = false
    private var sdkInitialized = false
    private var preferencesHydrated = false

    private var currentForeground = false
    private var currentScreenName: String = ProtectedAdScreens.SPLASH
    private var currentOnline: Boolean = true
    private var currentDemoMode: Boolean = false
    private var currentTypingOrDialog: Boolean = false
    private var lastForegroundStartAtMs: Long = 0L

    init {
        sdkBridge.configureRequestConfiguration()
        hydratePreferencesAsync()
        scope.launch {
            consentManager.snapshot.collect { snap ->
                publishDiagnostics()
                if (snap.canRequestAds) {
                    ensureSdkInitializedAndPreload()
                }
            }
        }
    }

    private fun hydratePreferencesAsync() {
        scope.launch {
            val nowMs = policy.currentTimeMs()
            val lastInt = preferences.adLastInterstitialShownMsFlow.firstOrNull() ?: 0L
            val lastStart = preferences.adLastStartupShownMsFlow.firstOrNull() ?: 0L
            val firstSessionStored = preferences.adFirstSessionStartedAtMsFlow.firstOrNull() ?: 0L
            val dailyPair = preferences.adDailyInterstitialStateFlow.firstOrNull() ?: ("" to 0)
            val firstSession = if (firstSessionStored > 0L) {
                if (nowMs < firstSessionStored) nowMs else firstSessionStored
            } else {
                nowMs
            }
            if (firstSession != firstSessionStored) {
                preferences.setAdFirstSessionStartedAtMs(firstSession)
            }
            val current = _timingState.value
            _timingState.value = current.copy(
                lastInterstitialShownMs = maxOf(current.lastInterstitialShownMs, lastInt),
                lastStartupAdShownMs = maxOf(current.lastStartupAdShownMs, lastStart),
                firstSessionStartedAtMs = firstSession,
                dailyInterstitialDateIst = dailyPair.first,
                dailyInterstitialCount = dailyPair.second,
            )
            preferencesHydrated = true
            publishDiagnostics()
        }
    }

    fun initializeConsentAndConfig(
        activity: Activity,
        isOnline: Boolean = currentOnline,
        isDemoMode: Boolean = currentDemoMode,
    ) {
        currentOnline = isOnline
        currentDemoMode = isDemoMode
        refreshRemoteConfigAsync()
        if (!consentManager.snapshot.value.hasCompletedInitialCheck) {
            consentManager.refreshConsentOnLaunch(activity) {
                publishDiagnostics()
                if (consentManager.snapshot.value.canRequestAds) {
                    ensureSdkInitializedAndPreload()
                    if (currentForeground &&
                        !ProtectedAdScreens.isInterstitialOrStartupProtected(currentScreenName) &&
                        withinStartupShowWindow()
                    ) {
                        maybeShowStartupAd(activity)
                    }
                }
            }
        } else {
            publishDiagnostics()
            if (consentManager.snapshot.value.canRequestAds) {
                ensureSdkInitializedAndPreload()
            }
        }
    }

    fun showPrivacyOptions(activity: Activity?) {
        activity ?: return
        consentManager.showPrivacyOptionsForm(activity)
    }

    fun setDebugConsentGeography(mode: DebugConsentGeography, activity: Activity?) {
        consentManager.setDebugGeography(mode, activity)
    }

    fun refreshRemoteConfigAsync() {
        scope.launch {
            val rcConfig = fetchParentAdsConfigFromFirebase(appContext)
            _parentConfig.value = rcConfig
            publishDiagnostics()
            if (consentManager.snapshot.value.canRequestAds) {
                ensureSdkInitializedAndPreload()
            }
        }
    }

    fun applyRemoteConfigForTest(config: ParentAdsConfig) {
        _parentConfig.value = config.clamped()
        publishDiagnostics()
    }

    fun onForegroundChanged(
        inForeground: Boolean,
        activity: Activity? = null,
    ) {
        currentForeground = inForeground
        if (inForeground) {
            lastForegroundStartAtMs = policy.currentTimeMs()
            _timingState.value = policy.markAppStart(_timingState.value)
            if (consentManager.snapshot.value.canRequestAds) {
                ensureSdkInitializedAndPreload()
                if (!ProtectedAdScreens.isInterstitialOrStartupProtected(currentScreenName)) {
                    maybeShowStartupAd(activity)
                }
            }
        }
    }

    fun updateUiContext(
        screenName: String,
        isOnline: Boolean,
        isDemoMode: Boolean,
        isTypingOrDialog: Boolean,
        activity: Activity? = null,
    ) {
        val wasOnline = currentOnline
        currentScreenName = screenName
        currentOnline = isOnline
        currentDemoMode = isDemoMode
        currentTypingOrDialog = isTypingOrDialog
        publishDiagnostics()

        if (!wasOnline && isOnline && consentManager.snapshot.value.canRequestAds) {
            interstitialFailedAttempts = 0
            appOpenFailedAttempts = 0
            preloadInterstitialIfEligible()
            preloadAppOpenIfEligible()
        }

        if (currentForeground &&
            !isFullScreenAdCurrentlyShowing &&
            !ProtectedAdScreens.isInterstitialOrStartupProtected(screenName) &&
            !isTypingOrDialog &&
            !_timingState.value.startupShownThisStart &&
            withinStartupShowWindow()
        ) {
            maybeShowStartupAd(activity)
        }
    }

    fun resolveAdUnits(isDemoMode: Boolean = currentDemoMode): ResolvedAdUnitSet =
        ParentAdUnitResolver.resolve(
            isDebugBuild = isDebugBuild,
            isDemoMode = isDemoMode,
            logWarnings = false,
        )

    fun resolveBannerAdUnitId(isDemoMode: Boolean = currentDemoMode): String {
        val resolved = resolveAdUnits(isDemoMode)
        if (!isEffectiveAdsEnabled(resolved)) return ""
        return resolved.bannerUnitId
    }

    fun maybeShowInterstitialOnTransition(activity: Activity?): Boolean {
        if (isFullScreenAdCurrentlyShowing) return false
        val resolved = resolveAdUnits(currentDemoMode)
        val decision = policy.evaluateInterstitial(
            state = _timingState.value,
            adsEnabled = isEffectiveAdsEnabled(resolved),
            consentCanRequestAds = consentManager.snapshot.value.canRequestAds,
            isOnline = currentOnline,
            isForeground = currentForeground,
            screenName = currentScreenName,
            adUnitId = resolved.interstitialUnitId,
            interstitialIntervalMin = _parentConfig.value.interstitialIntervalMin,
            isTaskTransition = true,
            isTypingOrFormActive = currentTypingOrDialog,
        )
        persistNormalizedIfChanged(decision.normalizedState)
        if (!decision.allowed) {
            if (isDebugBuild) {
                Log.d(TAG, "Interstitial skipped: ${decision.reason}")
            }
            return false
        }

        val ad = loadedInterstitial
        if (ad == null) {
            preloadInterstitialIfEligible()
            return false
        }
        val hostActivity = activity ?: return false
        if (hostActivity.isFinishing || hostActivity.isDestroyed) return false

        loadedInterstitial = null
        isFullScreenAdCurrentlyShowing = true
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                val nowMs = policy.currentTimeMs()
                val next = policy.recordInterstitialShown(_timingState.value, nowMs)
                _timingState.value = next
                persistInterstitialShown(next)
                publishDiagnostics()
            }

            override fun onAdDismissedFullScreenContent() {
                isFullScreenAdCurrentlyShowing = false
                preloadInterstitialIfEligible()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                isFullScreenAdCurrentlyShowing = false
                recordAdError("Interstitial show error ${error.code}")
                preloadInterstitialIfEligible()
            }
        }
        return runCatching {
            ad.show(hostActivity)
            true
        }.getOrElse { err ->
            isFullScreenAdCurrentlyShowing = false
            recordAdError("Interstitial show ${err::class.java.simpleName}")
            false
        }
    }

    fun maybeShowStartupAd(activity: Activity?): Boolean {
        if (isFullScreenAdCurrentlyShowing) return false
        val resolved = resolveAdUnits(currentDemoMode)
        val decision = policy.evaluateStartupAd(
            state = _timingState.value,
            adsEnabled = isEffectiveAdsEnabled(resolved),
            consentCanRequestAds = consentManager.snapshot.value.canRequestAds,
            isOnline = currentOnline,
            isForeground = currentForeground,
            screenName = currentScreenName,
            adUnitId = resolved.appOpenUnitId,
            startupIntervalMin = _parentConfig.value.startupIntervalMin,
            isTypingOrFormActive = currentTypingOrDialog,
        )
        persistNormalizedIfChanged(decision.normalizedState)
        if (!decision.allowed) {
            return false
        }

        val ad = loadedAppOpenAd
        if (ad == null) {
            preloadAppOpenIfEligible()
            return false
        }
        val hostActivity = activity ?: return false
        if (hostActivity.isFinishing || hostActivity.isDestroyed) return false

        loadedAppOpenAd = null
        isFullScreenAdCurrentlyShowing = true
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                val nowMs = policy.currentTimeMs()
                val next = policy.recordStartupAdShown(_timingState.value, nowMs)
                _timingState.value = next
                persistStartupShown(next.lastStartupAdShownMs)
                publishDiagnostics()
            }

            override fun onAdDismissedFullScreenContent() {
                isFullScreenAdCurrentlyShowing = false
                preloadAppOpenIfEligible()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                isFullScreenAdCurrentlyShowing = false
                recordAdError("AppOpen show error ${error.code}")
                preloadAppOpenIfEligible()
            }
        }
        return runCatching {
            ad.show(hostActivity)
            true
        }.getOrElse { err ->
            isFullScreenAdCurrentlyShowing = false
            recordAdError("AppOpen show ${err::class.java.simpleName}")
            false
        }
    }

    fun recordBannerError(code: Int) {
        recordAdError("Banner code=$code")
    }

    private fun recordAdError(label: String) {
        _diagnostics.updateAndPublish { it.copy(lastAdErrorCode = label) }
    }

    private fun ensureSdkInitializedAndPreload() {
        val resolved = resolveAdUnits(currentDemoMode)
        if (!isEffectiveAdsEnabled(resolved) || !consentManager.snapshot.value.canRequestAds) {
            return
        }
        sdkBridge.configureRequestConfiguration()
        if (!sdkInitialized) {
            sdkBridge.initializeSdk(appContext)
            sdkInitialized = true
        }
        preloadInterstitialIfEligible()
        preloadAppOpenIfEligible()
    }

    private fun preloadInterstitialIfEligible() {
        val resolved = resolveAdUnits(currentDemoMode)
        if (!isEffectiveAdsEnabled(resolved) ||
            !consentManager.snapshot.value.canRequestAds ||
            !currentOnline ||
            resolved.interstitialUnitId.isBlank() ||
            loadedInterstitial != null ||
            isInterstitialLoading ||
            interstitialFailedAttempts >= AdsPolicy.MAX_RETRY_BACKOFF_TRIES
        ) {
            return
        }
        isInterstitialLoading = true
        sdkBridge.configureRequestConfiguration()
        sdkBridge.loadInterstitial(
            context = appContext,
            adUnitId = resolved.interstitialUnitId,
            request = buildAdRequest(consentManager.snapshot.value.useNonPersonalizedAdsOnly),
            onLoaded = { ad ->
                isInterstitialLoading = false
                interstitialFailedAttempts = 0
                loadedInterstitial = ad
            },
            onFailed = { code, _ ->
                isInterstitialLoading = false
                loadedInterstitial = null
                interstitialFailedAttempts += 1
                recordAdError("Interstitial code=$code")
                scheduleInterstitialRetry()
            },
        )
    }

    private fun preloadAppOpenIfEligible() {
        val resolved = resolveAdUnits(currentDemoMode)
        if (!isEffectiveAdsEnabled(resolved) ||
            !consentManager.snapshot.value.canRequestAds ||
            !currentOnline ||
            resolved.appOpenUnitId.isBlank() ||
            loadedAppOpenAd != null ||
            isAppOpenLoading ||
            appOpenFailedAttempts >= AdsPolicy.MAX_RETRY_BACKOFF_TRIES
        ) {
            return
        }
        isAppOpenLoading = true
        sdkBridge.configureRequestConfiguration()
        sdkBridge.loadAppOpen(
            context = appContext,
            adUnitId = resolved.appOpenUnitId,
            request = buildAdRequest(consentManager.snapshot.value.useNonPersonalizedAdsOnly),
            onLoaded = { ad ->
                isAppOpenLoading = false
                appOpenFailedAttempts = 0
                loadedAppOpenAd = ad
            },
            onFailed = { code, _ ->
                isAppOpenLoading = false
                loadedAppOpenAd = null
                appOpenFailedAttempts += 1
                recordAdError("AppOpen code=$code")
                scheduleAppOpenRetry()
            },
        )
    }

    private fun scheduleInterstitialRetry() {
        val delayMs = AdsPolicy.computeExponentialBackoffMs(interstitialFailedAttempts) ?: return
        interstitialRetryJob?.cancel()
        interstitialRetryJob = scope.launch {
            delay(delayMs)
            if (currentOnline) {
                preloadInterstitialIfEligible()
            }
        }
    }

    private fun scheduleAppOpenRetry() {
        val delayMs = AdsPolicy.computeExponentialBackoffMs(appOpenFailedAttempts) ?: return
        appOpenRetryJob?.cancel()
        appOpenRetryJob = scope.launch {
            delay(delayMs)
            if (currentOnline) {
                preloadAppOpenIfEligible()
            }
        }
    }

    private fun withinStartupShowWindow(): Boolean {
        if (lastForegroundStartAtMs <= 0L) return false
        val elapsed = policy.currentTimeMs() - lastForegroundStartAtMs
        return elapsed in 0L..STARTUP_SHOW_WINDOW_MS
    }

    private fun isEffectiveAdsEnabled(resolved: ResolvedAdUnitSet): Boolean =
        _parentConfig.value.adsEnabled && !resolved.adsDisabledDueToMissingSecrets

    private fun persistNormalizedIfChanged(normalized: AdsTimingState) {
        val prev = _timingState.value
        if (normalized == prev) return
        _timingState.value = normalized
        if (preferencesHydrated) {
            scope.launch {
                if (normalized.lastInterstitialShownMs != prev.lastInterstitialShownMs) {
                    preferences.setAdLastInterstitialShownMs(normalized.lastInterstitialShownMs)
                }
                if (normalized.lastStartupAdShownMs != prev.lastStartupAdShownMs) {
                    preferences.setAdLastStartupShownMs(normalized.lastStartupAdShownMs)
                }
                if (normalized.firstSessionStartedAtMs != prev.firstSessionStartedAtMs) {
                    preferences.setAdFirstSessionStartedAtMs(normalized.firstSessionStartedAtMs)
                }
                if (normalized.dailyInterstitialDateIst != prev.dailyInterstitialDateIst ||
                    normalized.dailyInterstitialCount != prev.dailyInterstitialCount
                ) {
                    preferences.setAdDailyInterstitialState(
                        normalized.dailyInterstitialDateIst,
                        normalized.dailyInterstitialCount,
                    )
                }
            }
            publishDiagnostics()
        }
    }

    private fun persistInterstitialShown(next: AdsTimingState) {
        scope.launch {
            preferences.setAdLastInterstitialShownMs(next.lastInterstitialShownMs)
            preferences.setAdDailyInterstitialState(next.dailyInterstitialDateIst, next.dailyInterstitialCount)
        }
    }

    private fun persistStartupShown(epochMs: Long) {
        scope.launch {
            preferences.setAdLastStartupShownMs(epochMs)
        }
    }

    private fun publishDiagnostics() {
        val resolved = resolveAdUnits(currentDemoMode)
        val consent = consentManager.snapshot.value
        val timing = _timingState.value
        val next = _diagnostics.value.copy(
            adsEnabledRemoteConfig = _parentConfig.value.adsEnabled,
            consentStatusLabel = consent.statusLabel,
            canRequestAds = consent.canRequestAds,
            isPrivacyOptionsRequired = consent.isPrivacyOptionsRequired,
            lastInterstitialShownAtMs = timing.lastInterstitialShownMs,
            lastStartupShownAtMs = timing.lastStartupAdShownMs,
            isTestIdMode = resolved.isTestMode,
            adsDisabledReason = resolved.disabledReason,
        )
        _diagnostics.value = next
        AdDiagnosticsRegistry.replace(next)
    }

    private inline fun MutableStateFlow<AdDiagnosticsSnapshot>.updateAndPublish(
        transform: (AdDiagnosticsSnapshot) -> AdDiagnosticsSnapshot,
    ) {
        val updated = transform(value)
        value = updated
        AdDiagnosticsRegistry.replace(updated)
    }

    companion object {
        private const val TAG = "ParentAdManager"
        private const val STARTUP_SHOW_WINDOW_MS = 10_000L

        @Volatile
        private var instance: AdManager? = null

        fun getInstance(context: Context): AdManager {
            return instance ?: synchronized(this) {
                instance ?: AdManager(context.applicationContext).also { instance = it }
            }
        }

        fun buildAdRequest(nonPersonalizedOnly: Boolean = false): AdRequest {
            val builder = AdRequest.Builder()
            val extras = Bundle().apply {
                putString("max_ad_content_rating", RequestConfiguration.MAX_AD_CONTENT_RATING_G)
                if (nonPersonalizedOnly) {
                    putString("npa", "1")
                }
            }
            builder.addNetworkExtrasBundle(AdMobAdapter::class.java, extras)
            return builder.build()
        }

        fun configureGlobalRequestConfiguration() {
            DefaultAdMobFullScreenSdkBridge.configureRequestConfiguration()
        }

        suspend fun fetchParentAdsConfigFromFirebase(context: Context): ParentAdsConfig {
            val defaults = ParentAdsConfig()
            val hasFirebase = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
            if (!hasFirebase) return defaults

            return runCatching {
                val remoteConfig = FirebaseRemoteConfig.getInstance()
                val settings = FirebaseRemoteConfigSettings.Builder()
                    .setMinimumFetchIntervalInSeconds(AdsConfig.MIN_FETCH_INTERVAL_SECONDS)
                    .build()
                withTimeoutOrNull(10_000L) {
                    remoteConfig.setConfigSettingsAsync(settings).awaitOrNull()
                    remoteConfig.setDefaultsAsync(com.example.parent.data.RemoteConfigDefaults.allDefaults()).awaitOrNull()
                    remoteConfig.fetchAndActivate().awaitOrNull()
                }
                ParentAdsConfig.fromRemoteConfig(remoteConfig)
            }.getOrDefault(defaults)
        }

        private suspend fun <T> com.google.android.gms.tasks.Task<T>.awaitOrNull(): T? =
            suspendCancellableCoroutine { cont ->
                addOnCompleteListener { task ->
                    if (!cont.isActive) return@addOnCompleteListener
                    if (task.isSuccessful) cont.resume(task.result) else cont.resume(null)
                }
            }
    }
}
