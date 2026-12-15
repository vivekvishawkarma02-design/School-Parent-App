package com.example.parent

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.parent.ads.AdManager
import com.example.parent.ads.AdMobFullScreenSdkBridge
import com.example.parent.ads.AdsBlockedReason
import com.example.parent.ads.AdsPolicy
import com.example.parent.ads.AdsTimingState
import com.example.parent.ads.ConsentManager
import com.example.parent.ads.ParentAdUnitResolver
import com.example.parent.ads.ParentAdsConfig
import com.example.parent.ads.ProtectedAdScreens
import com.example.parent.data.ParentPreferences
import com.example.parent.data.RemoteConfigDefaults
import com.example.parent.model.AppLanguage
import com.example.parent.model.ThemeMode
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdsPolicyAndConfigTest {

    private var clockMs = 1_760_000_000_000L
    private lateinit var policy: AdsPolicy
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        clockMs = 1_760_000_000_000L
        policy = AdsPolicy(nowProvider = { clockMs })
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun eligibleStateAfterFirstGrace(): AdsTimingState {
        return AdsTimingState(firstSessionStartedAtMs = clockMs - 120_000L)
    }

    @Test
    fun `interstitial blocked during first 60s of first-ever session`() {
        val state = policy.ensureFirstSessionStarted(AdsTimingState(), clockMs)
        val graceBlocked = policy.evaluateInterstitial(
            state = state,
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "HOME",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_INTERSTITIAL_ID,
            nowMs = clockMs + 59_000L,
        )
        assertFalse(graceBlocked.allowed)
        assertEquals(AdsBlockedReason.FIRST_SESSION_GRACE, graceBlocked.reason)
        assertEquals(1_000L, graceBlocked.remainingCooldownMs)
    }

    @Test
    fun `interstitial allowed right at 60s after first-ever session start`() {
        val state = policy.ensureFirstSessionStarted(AdsTimingState(), clockMs)
        val allowedAt60 = policy.evaluateInterstitial(
            state = state,
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "HOME",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_INTERSTITIAL_ID,
            nowMs = clockMs + 60_000L,
        )
        assertTrue(allowedAt60.allowed)
        assertEquals(AdsBlockedReason.ALLOWED, allowedAt60.reason)
    }

    @Test
    fun `interstitial blocks at 9m59s with 1s remaining`() {
        val state = policy.recordInterstitialShown(eligibleStateAfterFirstGrace(), clockMs)
        val at959 = policy.evaluateInterstitial(
            state = state,
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "FEES",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_INTERSTITIAL_ID,
            nowMs = clockMs + (9 * 60 + 59) * 1000L,
        )
        assertFalse(at959.allowed)
        assertEquals(AdsBlockedReason.INTERSTITIAL_COOLDOWN, at959.reason)
        assertEquals(1_000L, at959.remainingCooldownMs)
    }

    @Test
    fun `interstitial allows at exact 10m00s boundary`() {
        val state = policy.recordInterstitialShown(eligibleStateAfterFirstGrace(), clockMs)
        val at1000 = policy.evaluateInterstitial(
            state = state,
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "FEES",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_INTERSTITIAL_ID,
            nowMs = clockMs + 10 * 60_000L,
        )
        assertTrue(at1000.allowed)
        assertEquals(AdsBlockedReason.ALLOWED, at1000.reason)
    }

    @Test
    fun `startup ad allowed on first launch and blocked on same app start`() {
        val initial = policy.evaluateStartupAd(
            state = AdsTimingState(),
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "HOME",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_APP_OPEN_ID,
            nowMs = clockMs,
        )
        assertTrue(initial.allowed)

        val shownState = policy.recordStartupAdShown(initial.normalizedState, clockMs)
        val sameStart = policy.evaluateStartupAd(
            state = shownState,
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "HOME",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_APP_OPEN_ID,
            nowMs = clockMs + 40 * 60_000L,
        )
        assertFalse(sameStart.allowed)
        assertEquals(AdsBlockedReason.ALREADY_SHOWN_THIS_START, sameStart.reason)
    }

    @Test
    fun `startup ad blocks at 29m59s and allows at 30m00s on next start`() {
        var state = policy.recordStartupAdShown(eligibleStateAfterFirstGrace(), clockMs)
        state = policy.markAppStart(state)

        val at2959 = policy.evaluateStartupAd(
            state = state,
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "HOME",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_APP_OPEN_ID,
            nowMs = clockMs + (29 * 60 + 59) * 1000L,
        )
        assertFalse(at2959.allowed)
        assertEquals(AdsBlockedReason.STARTUP_COOLDOWN, at2959.reason)
        assertEquals(1_000L, at2959.remainingCooldownMs)

        val at3000 = policy.evaluateStartupAd(
            state = state,
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "HOME",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_APP_OPEN_ID,
            nowMs = clockMs + 30 * 60_000L,
        )
        assertTrue(at3000.allowed)
    }

    @Test
    fun `60s cross-cooldown blocks interstitial right after startup ad then allows at 60s`() {
        val state = policy.recordStartupAdShown(eligibleStateAfterFirstGrace(), clockMs)

        val intAt59 = policy.evaluateInterstitial(
            state = state,
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "HOME",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_INTERSTITIAL_ID,
            nowMs = clockMs + 59_000L,
        )
        assertFalse(intAt59.allowed)
        assertEquals(AdsBlockedReason.FULLSCREEN_CROSS_COOLDOWN, intAt59.reason)
        assertEquals(1_000L, intAt59.remainingCooldownMs)

        val intAt60 = policy.evaluateInterstitial(
            state = state,
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "HOME",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_INTERSTITIAL_ID,
            nowMs = clockMs + 60_000L,
        )
        assertTrue(intAt60.allowed)
    }

    @Test
    fun `60s cross-cooldown blocks startup ad within 60s of interstitial then allows at 60s`() {
        var afterIntState = policy.recordInterstitialShown(
            eligibleStateAfterFirstGrace().copy(lastStartupAdShownMs = clockMs - 40 * 60_000L),
            clockMs,
        )
        afterIntState = policy.markAppStart(afterIntState)

        val startAt59 = policy.evaluateStartupAd(
            state = afterIntState,
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "HOME",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_APP_OPEN_ID,
            nowMs = clockMs + 59_000L,
        )
        assertFalse(startAt59.allowed)
        assertEquals(AdsBlockedReason.FULLSCREEN_CROSS_COOLDOWN, startAt59.reason)

        val startAt60 = policy.evaluateStartupAd(
            state = afterIntState,
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "HOME",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_APP_OPEN_ID,
            nowMs = clockMs + 60_000L,
        )
        assertTrue(startAt60.allowed)
    }

    @Test
    fun `clock moving backwards for interstitial treats elapsed as not elapsed and re-anchors cleanly`() {
        val futureRecordedAt = clockMs + 86_400_000L
        val state = AdsTimingState(
            firstSessionStartedAtMs = clockMs - 120_000L,
            lastInterstitialShownMs = futureRecordedAt,
            lastStartupAdShownMs = futureRecordedAt,
        )

        val intDecision = policy.evaluateInterstitial(
            state = state,
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "HOME",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_INTERSTITIAL_ID,
            nowMs = clockMs,
        )
        assertFalse(intDecision.allowed)
        assertEquals(AdsBlockedReason.CLOCK_MOVED_BACKWARDS, intDecision.reason)
        assertEquals(clockMs, intDecision.normalizedState.lastInterstitialShownMs)
        assertEquals(clockMs, intDecision.normalizedState.lastStartupAdShownMs)

        val recovered = policy.evaluateInterstitial(
            state = intDecision.normalizedState,
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "HOME",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_INTERSTITIAL_ID,
            nowMs = clockMs + 10 * 60_000L,
        )
        assertTrue(recovered.allowed)
    }

    @Test
    fun `clock moving backwards for startup ad and firstSessionStartedAt re-anchors cleanly`() {
        val futureRecordedAt = clockMs + 86_400_000L
        val anchoredSession = policy.ensureFirstSessionStarted(
            AdsTimingState(firstSessionStartedAtMs = futureRecordedAt),
            nowMs = clockMs,
        )
        assertEquals(clockMs, anchoredSession.firstSessionStartedAtMs)

        val startDecision = policy.evaluateStartupAd(
            state = AdsTimingState(
                firstSessionStartedAtMs = clockMs - 120_000L,
                lastStartupAdShownMs = futureRecordedAt,
                startupShownThisStart = false,
            ),
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "HOME",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_APP_OPEN_ID,
            nowMs = clockMs,
        )
        assertFalse(startDecision.allowed)
        assertEquals(AdsBlockedReason.CLOCK_MOVED_BACKWARDS, startDecision.reason)
        assertEquals(clockMs, startDecision.normalizedState.lastStartupAdShownMs)
    }

    @Test
    fun `silent daily safety cap allows 100th interstitial then blocks 101st on same IST day`() {
        val istDayOne = AdsPolicy.istDateKey(clockMs)
        val state99 = eligibleStateAfterFirstGrace().copy(
            dailyInterstitialDateIst = istDayOne,
            dailyInterstitialCount = 99,
            lastInterstitialShownMs = clockMs - 20 * 60_000L,
        )
        val allowed100th = policy.evaluateInterstitial(
            state = state99,
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "HOME",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_INTERSTITIAL_ID,
            nowMs = clockMs,
        )
        assertTrue(allowed100th.allowed)

        val state100 = state99.copy(dailyInterstitialCount = 100)
        val blocked101st = policy.evaluateInterstitial(
            state = state100,
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "HOME",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_INTERSTITIAL_ID,
            nowMs = clockMs,
        )
        assertFalse(blocked101st.allowed)
        assertEquals(AdsBlockedReason.DAILY_CAP_REACHED, blocked101st.reason)
    }

    @Test
    fun `silent daily safety cap resets cleanly on next IST calendar day`() {
        val istDayOne = AdsPolicy.istDateKey(clockMs)
        val state = eligibleStateAfterFirstGrace().copy(
            dailyInterstitialDateIst = istDayOne,
            dailyInterstitialCount = 100,
            lastInterstitialShownMs = clockMs - 20 * 60_000L,
        )
        val nextDayMs = clockMs + 86_400_000L
        val allowedNextDay = policy.evaluateInterstitial(
            state = state,
            adsEnabled = true,
            consentCanRequestAds = true,
            isOnline = true,
            isForeground = true,
            screenName = "HOME",
            adUnitId = ParentAdUnitResolver.GOOGLE_TEST_INTERSTITIAL_ID,
            nowMs = nextDayMs,
        )
        assertTrue(allowedNextDay.allowed)
        assertEquals(0, allowedNextDay.normalizedState.dailyInterstitialCount)
        assertEquals(AdsPolicy.istDateKey(nextDayMs), allowedNextDay.normalizedState.dailyInterstitialDateIst)
    }

    @Test
    fun `protected screens list blocks banner, interstitial, and startup ads`() {
        val state = eligibleStateAfterFirstGrace()
        ProtectedAdScreens.PROTECTED_SCREENS.forEach { screen ->
            assertTrue("Expected $screen to be protected", ProtectedAdScreens.isProtected(screen))
            assertEquals(
                AdsBlockedReason.PROTECTED_SCREEN,
                policy.canShowBanner(
                    adsEnabled = true,
                    consentCanRequestAds = true,
                    isOnline = true,
                    isForeground = true,
                    isImeVisible = false,
                    screenName = screen,
                    adUnitId = ParentAdUnitResolver.GOOGLE_TEST_BANNER_ID,
                ),
            )
            assertEquals(
                AdsBlockedReason.PROTECTED_SCREEN,
                policy.evaluateInterstitial(
                    state = state,
                    adsEnabled = true,
                    consentCanRequestAds = true,
                    isOnline = true,
                    isForeground = true,
                    screenName = screen,
                    adUnitId = ParentAdUnitResolver.GOOGLE_TEST_INTERSTITIAL_ID,
                    nowMs = clockMs,
                ).reason,
            )
            assertEquals(
                AdsBlockedReason.PROTECTED_SCREEN,
                policy.evaluateStartupAd(
                    state = state,
                    adsEnabled = true,
                    consentCanRequestAds = true,
                    isOnline = true,
                    isForeground = true,
                    screenName = screen,
                    adUnitId = ParentAdUnitResolver.GOOGLE_TEST_APP_OPEN_ID,
                    nowMs = clockMs,
                ).reason,
            )
        }
    }

    @Test
    fun `blank or unknown screen names are treated as protected`() {
        assertTrue(ProtectedAdScreens.isProtected(null))
        assertTrue(ProtectedAdScreens.isProtected("  "))
        assertEquals(
            AdsBlockedReason.PROTECTED_SCREEN,
            policy.canShowBanner(true, true, true, true, false, "UNKNOWN_ROUTE", ParentAdUnitResolver.GOOGLE_TEST_BANNER_ID),
        )
    }

    @Test
    fun `banner allowed on all 5 main content tabs`() {
        ProtectedAdScreens.BANNER_CONTENT_SCREENS.forEach { tab ->
            assertEquals(
                AdsBlockedReason.ALLOWED,
                policy.canShowBanner(
                    adsEnabled = true,
                    consentCanRequestAds = true,
                    isOnline = true,
                    isForeground = true,
                    isImeVisible = false,
                    screenName = tab,
                    adUnitId = ParentAdUnitResolver.GOOGLE_TEST_BANNER_ID,
                ),
            )
        }
    }

    @Test
    fun `banner blocks while keyboard is open, offline, backgrounded, without consent, or ads disabled`() {
        assertEquals(
            AdsBlockedReason.TYPING_OR_FORM_ACTIVE,
            policy.canShowBanner(true, true, true, true, isImeVisible = true, "HOME", ParentAdUnitResolver.GOOGLE_TEST_BANNER_ID),
        )
        assertEquals(
            AdsBlockedReason.OFFLINE,
            policy.canShowBanner(true, true, isOnline = false, true, false, "HOME", ParentAdUnitResolver.GOOGLE_TEST_BANNER_ID),
        )
        assertEquals(
            AdsBlockedReason.NOT_IN_FOREGROUND,
            policy.canShowBanner(true, true, true, isForeground = false, false, "HOME", ParentAdUnitResolver.GOOGLE_TEST_BANNER_ID),
        )
        assertEquals(
            AdsBlockedReason.CONSENT_MISSING,
            policy.canShowBanner(true, consentCanRequestAds = false, true, true, false, "HOME", ParentAdUnitResolver.GOOGLE_TEST_BANNER_ID),
        )
        assertEquals(
            AdsBlockedReason.ADS_DISABLED,
            policy.canShowBanner(adsEnabled = false, true, true, true, false, "HOME", ParentAdUnitResolver.GOOGLE_TEST_BANNER_ID),
        )
        assertEquals(
            AdsBlockedReason.MISSING_AD_UNIT_ID,
            policy.canShowBanner(true, true, true, true, false, "HOME", ""),
        )
    }

    @Test
    fun `interstitial blocks while typing, in background, non-transition, offline, or consent missing`() {
        val state = eligibleStateAfterFirstGrace()
        assertEquals(
            AdsBlockedReason.TYPING_OR_FORM_ACTIVE,
            policy.evaluateInterstitial(state, true, true, true, true, "HOME", "u", isTypingOrFormActive = true, nowMs = clockMs).reason,
        )
        assertEquals(
            AdsBlockedReason.NOT_IN_FOREGROUND,
            policy.evaluateInterstitial(state, true, true, true, isForeground = false, "HOME", "u", nowMs = clockMs).reason,
        )
        assertEquals(
            AdsBlockedReason.NOT_A_TASK_TRANSITION,
            policy.evaluateInterstitial(state, true, true, true, true, "HOME", "u", isTaskTransition = false, nowMs = clockMs).reason,
        )
        assertEquals(
            AdsBlockedReason.OFFLINE,
            policy.evaluateInterstitial(state, true, true, isOnline = false, true, "HOME", "u", nowMs = clockMs).reason,
        )
        assertEquals(
            AdsBlockedReason.CONSENT_MISSING,
            policy.evaluateInterstitial(state, true, consentCanRequestAds = false, true, true, "HOME", "u", nowMs = clockMs).reason,
        )
    }

    @Test
    fun `startup ad blocks when ads disabled, consent missing, offline, backgrounded, or typing`() {
        val state = eligibleStateAfterFirstGrace()
        assertEquals(
            AdsBlockedReason.ADS_DISABLED,
            policy.evaluateStartupAd(state, adsEnabled = false, true, true, true, "HOME", "u", nowMs = clockMs).reason,
        )
        assertEquals(
            AdsBlockedReason.CONSENT_MISSING,
            policy.evaluateStartupAd(state, true, consentCanRequestAds = false, true, true, "HOME", "u", nowMs = clockMs).reason,
        )
        assertEquals(
            AdsBlockedReason.OFFLINE,
            policy.evaluateStartupAd(state, true, true, isOnline = false, true, "HOME", "u", nowMs = clockMs).reason,
        )
        assertEquals(
            AdsBlockedReason.NOT_IN_FOREGROUND,
            policy.evaluateStartupAd(state, true, true, true, isForeground = false, "HOME", "u", nowMs = clockMs).reason,
        )
        assertEquals(
            AdsBlockedReason.TYPING_OR_FORM_ACTIVE,
            policy.evaluateStartupAd(state, true, true, true, true, "HOME", "u", isTypingOrFormActive = true, nowMs = clockMs).reason,
        )
    }

    @Test
    fun `remote config clamps lower and upper bounds strictly`() {
        val lowClamped = ParentAdsConfig(
            adsEnabled = true,
            interstitialIntervalMin = 1L,
            bannerRefreshSec = 5L,
            startupIntervalMin = 2L,
        ).clamped()
        assertEquals(5L, lowClamped.interstitialIntervalMin)
        assertEquals(30L, lowClamped.bannerRefreshSec)
        assertEquals(10L, lowClamped.startupIntervalMin)

        val highClamped = ParentAdsConfig(
            adsEnabled = true,
            interstitialIntervalMin = 999L,
            bannerRefreshSec = 999L,
            startupIntervalMin = 999L,
        ).clamped()
        assertEquals(120L, highClamped.interstitialIntervalMin)
        assertEquals(300L, highClamped.bannerRefreshSec)
        assertEquals(240L, highClamped.startupIntervalMin)
    }

    @Test
    fun `RemoteConfigDefaults contains all 4 parent ad keys with expected owner defaults`() {
        val defaults = RemoteConfigDefaults.allDefaults()
        assertEquals(true, defaults[ParentAdsConfig.KEY_ADS_ENABLED_PARENT])
        assertEquals(10L, defaults[ParentAdsConfig.KEY_INTERSTITIAL_INTERVAL_MIN])
        assertEquals(60L, defaults[ParentAdsConfig.KEY_BANNER_REFRESH_SEC])
        assertEquals(30L, defaults[ParentAdsConfig.KEY_STARTUP_INTERVAL_MIN])
    }

    @Test
    fun `exponential backoff returns 30s 60s 120s 240s and stops after 5 tries`() {
        assertEquals(30_000L, AdsPolicy.computeExponentialBackoffMs(1))
        assertEquals(60_000L, AdsPolicy.computeExponentialBackoffMs(2))
        assertEquals(120_000L, AdsPolicy.computeExponentialBackoffMs(3))
        assertEquals(240_000L, AdsPolicy.computeExponentialBackoffMs(4))
        assertNull(AdsPolicy.computeExponentialBackoffMs(5))
        assertNull(AdsPolicy.computeExponentialBackoffMs(6))
    }

    @Test
    fun `debug build always resolves Google test IDs and never release IDs`() {
        val debugResolved = ParentAdUnitResolver.resolve(
            isDebugBuild = true,
            isDemoMode = false,
            releaseAppId = "ca-app-pub-9999999999999999~1111111111",
            releaseBannerId = "ca-app-pub-9999999999999999/2222222222",
            releaseInterstitialId = "ca-app-pub-9999999999999999/3333333333",
            releaseAppOpenId = "ca-app-pub-9999999999999999/4444444444",
            logWarnings = false,
        )
        assertTrue(debugResolved.isTestMode)
        assertEquals(ParentAdUnitResolver.GOOGLE_TEST_APP_ID, debugResolved.appId)
        assertEquals(ParentAdUnitResolver.GOOGLE_TEST_BANNER_ID, debugResolved.bannerUnitId)
        assertEquals(ParentAdUnitResolver.GOOGLE_TEST_INTERSTITIAL_ID, debugResolved.interstitialUnitId)
        assertEquals(ParentAdUnitResolver.GOOGLE_TEST_APP_OPEN_ID, debugResolved.appOpenUnitId)
    }

    @Test
    fun `demo mode in release build resolves Google test IDs instead of release IDs`() {
        val demoInRelease = ParentAdUnitResolver.resolve(
            isDebugBuild = false,
            isDemoMode = true,
            releaseAppId = "ca-app-pub-9999999999999999~1111111111",
            releaseBannerId = "ca-app-pub-9999999999999999/2222222222",
            releaseInterstitialId = "ca-app-pub-9999999999999999/3333333333",
            releaseAppOpenId = "ca-app-pub-9999999999999999/4444444444",
            logWarnings = false,
        )
        assertTrue(demoInRelease.isTestMode)
        assertEquals(ParentAdUnitResolver.GOOGLE_TEST_BANNER_ID, demoInRelease.bannerUnitId)
        assertEquals(ParentAdUnitResolver.GOOGLE_TEST_INTERSTITIAL_ID, demoInRelease.interstitialUnitId)
        assertEquals(ParentAdUnitResolver.GOOGLE_TEST_APP_OPEN_ID, demoInRelease.appOpenUnitId)
    }

    @Test
    fun `release with empty or test secrets disables ads cleanly without crashing`() {
        val emptyRelease = ParentAdUnitResolver.resolve(
            isDebugBuild = false,
            isDemoMode = false,
            releaseAppId = "",
            releaseBannerId = "",
            releaseInterstitialId = "",
            releaseAppOpenId = "",
            logWarnings = false,
        )
        assertFalse(emptyRelease.isTestMode)
        assertTrue(emptyRelease.adsDisabledDueToMissingSecrets)
        assertFalse(emptyRelease.hasAnyAdUnit)

        val testIdInRelease = ParentAdUnitResolver.resolve(
            isDebugBuild = false,
            isDemoMode = false,
            releaseAppId = "ca-app-pub-9999999999999999~1111111111",
            releaseBannerId = ParentAdUnitResolver.GOOGLE_TEST_BANNER_ID,
            releaseInterstitialId = "ca-app-pub-9999999999999999/3333333333",
            releaseAppOpenId = "",
            logWarnings = false,
        )
        assertEquals("", testIdInRelease.bannerUnitId)
        assertEquals("ca-app-pub-9999999999999999/3333333333", testIdInRelease.interstitialUnitId)
        assertEquals("", testIdInRelease.appOpenUnitId)
    }

    @Test
    fun `AdManager restores persisted timestamps from DataStore preferences across restart`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val lastInt = clockMs - 5 * 60_000L
        val lastStartup = clockMs - 20 * 60_000L
        val firstSession = clockMs - 3_600_000L
        val dayIst = AdsPolicy.istDateKey(clockMs)
        val prefs = InMemoryAdPrefs(
            lastIntMs = lastInt,
            lastStartupMs = lastStartup,
            firstSessionMs = firstSession,
            dailyDateIst = dayIst,
            dailyCount = 14,
        )
        val noOpBridge = NoOpFullScreenBridge()

        val manager = AdManager(
            context = app,
            preferences = prefs,
            policy = policy,
            consentManager = ConsentManager(app, isDebugBuild = true),
            sdkBridge = noOpBridge,
            isDebugBuild = true,
        )
        advanceUntilIdle()

        assertEquals(lastInt, manager.timingState.value.lastInterstitialShownMs)
        assertEquals(lastStartup, manager.timingState.value.lastStartupAdShownMs)
        assertEquals(firstSession, manager.timingState.value.firstSessionStartedAtMs)
        assertEquals(dayIst, manager.timingState.value.dailyInterstitialDateIst)
        assertEquals(14, manager.timingState.value.dailyInterstitialCount)
        assertEquals(lastInt, manager.diagnostics.value.lastInterstitialShownAtMs)
        assertEquals(lastStartup, manager.diagnostics.value.lastStartupShownAtMs)
    }

    @Test
    fun `AdManager blocks all SDK preload requests when consent is missing`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val countingBridge = NoOpFullScreenBridge()
        val consent = ConsentManager(app, isDebugBuild = true)
        val manager = AdManager(
            context = app,
            preferences = InMemoryAdPrefs(0L, 0L, clockMs - 120_000L, "", 0),
            policy = policy,
            consentManager = consent,
            sdkBridge = countingBridge,
            isDebugBuild = true,
        )
        advanceUntilIdle()
        manager.onForegroundChanged(true)
        manager.updateUiContext("HOME", isOnline = true, isDemoMode = false, isTypingOrDialog = false)
        assertFalse(manager.maybeShowInterstitialOnTransition(null))
        assertEquals(0, countingBridge.interstitialLoadCalls)
        assertEquals(0, countingBridge.appOpenLoadCalls)
    }

    @Test
    fun `AdDiagnosticsSnapshot formats IST timestamps cleanly without exposing any ad unit IDs`() {
        val snap = com.example.parent.ads.AdDiagnosticsSnapshot(
            adsEnabledRemoteConfig = true,
            consentStatusLabel = "Granted",
            canRequestAds = true,
            isPrivacyOptionsRequired = false,
            lastInterstitialShownAtMs = 1_760_000_000_000L,
            lastStartupShownAtMs = 0L,
            lastAdErrorCode = "Banner code=3",
            isTestIdMode = true,
        )
        val formatted = snap.formatTimestampIst(1_760_000_000_000L)
        assertTrue(formatted.endsWith("IST"))
        assertEquals("Never", snap.formatTimestampIst(0L))
        val line = snap.toShareableSummaryLine()
        assertFalse(line.contains("ca-app-pub-"))
        assertTrue(line.contains("RC=true"))
        assertTrue(line.contains("TestIDs"))
    }

    private class NoOpFullScreenBridge : AdMobFullScreenSdkBridge {
        var interstitialLoadCalls = 0
        var appOpenLoadCalls = 0
        override fun initializeSdk(context: Context) {}
        override fun configureRequestConfiguration() {}
        override fun loadInterstitial(context: Context, adUnitId: String, request: AdRequest, onLoaded: (InterstitialAd) -> Unit, onFailed: (Int, String) -> Unit) {
            interstitialLoadCalls += 1
        }
        override fun loadAppOpen(context: Context, adUnitId: String, request: AdRequest, onLoaded: (AppOpenAd) -> Unit, onFailed: (Int, String) -> Unit) {
            appOpenLoadCalls += 1
        }
    }

    private class InMemoryAdPrefs(
        lastIntMs: Long,
        lastStartupMs: Long,
        firstSessionMs: Long,
        dailyDateIst: String,
        dailyCount: Int,
    ) : ParentPreferences {
        override val languageFlow: Flow<AppLanguage> = MutableStateFlow(AppLanguage.HINDI)
        override val themeModeFlow: Flow<ThemeMode> = MutableStateFlow(ThemeMode.SYSTEM)
        override val selectedChildIdFlow: Flow<String?> = MutableStateFlow(null)
        override val adLastInterstitialShownMsFlow: Flow<Long> = MutableStateFlow(lastIntMs)
        override val adLastStartupShownMsFlow: Flow<Long> = MutableStateFlow(lastStartupMs)
        override val adFirstSessionStartedAtMsFlow: Flow<Long> = MutableStateFlow(firstSessionMs)
        override val adDailyInterstitialStateFlow: Flow<Pair<String, Int>> =
            MutableStateFlow(dailyDateIst to dailyCount)

        override suspend fun setLanguage(language: AppLanguage) {}
        override suspend fun setThemeMode(mode: ThemeMode) {}
        override suspend fun setSelectedChildId(childId: String) {}
    }
}
