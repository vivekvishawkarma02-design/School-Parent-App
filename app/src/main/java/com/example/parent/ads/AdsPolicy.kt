package com.example.parent.ads

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Canonical screen names and guard helpers so ads never show on auth, lock, linking,
 * deletion, legal, diagnostics, or active form/typing screens.
 */
object ProtectedAdScreens {
    const val SPLASH = "SPLASH"
    const val SIGN_IN = "SIGN_IN"
    const val APP_LOCK = "APP_LOCK"
    const val ADD_CHILD = "ADD_CHILD"
    const val LINK_CHILD = "LINK_CHILD"
    const val SCHOOL_CONFIRMATION = "SCHOOL_CONFIRMATION"
    const val ACCOUNT_DELETION = "ACCOUNT_DELETION"
    const val OFFLINE_DIALOG = "OFFLINE_DIALOG"
    const val OPEN_SOURCE_LICENSES = "OPEN_SOURCE_LICENSES"
    const val LICENSES = "LICENSES"
    const val LEGAL_OR_DELETE = "LEGAL_OR_DELETE"
    const val PRIVACY_POLICY = "PRIVACY_POLICY"
    const val TERMS_OF_SERVICE = "TERMS_OF_SERVICE"
    const val PROFILE = "PROFILE"
    const val LINK_CHECK = "LINK_CHECK"

    const val BUS_TRACKING = "BUS_TRACKING"

    val PROTECTED_SCREENS: Set<String> = setOf(
        SPLASH,
        SIGN_IN,
        APP_LOCK,
        ADD_CHILD,
        LINK_CHILD,
        SCHOOL_CONFIRMATION,
        ACCOUNT_DELETION,
        OFFLINE_DIALOG,
        OPEN_SOURCE_LICENSES,
        LICENSES,
        LEGAL_OR_DELETE,
        PRIVACY_POLICY,
        TERMS_OF_SERVICE,
        PROFILE,
        LINK_CHECK,
    )

    val INTERSTITIAL_ONLY_PROTECTED_SCREENS: Set<String> = setOf(
        BUS_TRACKING,
    )

    val BANNER_CONTENT_SCREENS: Set<String> = setOf(
        "HOME",
        "ATTENDANCE",
        "FEES",
        "RESULTS",
        "NOTICES",
        BUS_TRACKING,
    )

    fun isProtected(screenName: String?): Boolean {
        val normalized = screenName?.trim()?.uppercase().orEmpty()
        if (normalized.isEmpty()) return true
        return normalized in PROTECTED_SCREENS
    }

    fun isInterstitialOrStartupProtected(screenName: String?): Boolean {
        val normalized = screenName?.trim()?.uppercase().orEmpty()
        if (normalized.isEmpty()) return true
        return normalized in PROTECTED_SCREENS || normalized in INTERSTITIAL_ONLY_PROTECTED_SCREENS
    }

    fun isBannerAllowedScreen(screenName: String?): Boolean {
        val normalized = screenName?.trim()?.uppercase().orEmpty()
        return normalized in BANNER_CONTENT_SCREENS
    }
}

enum class AdsBlockedReason {
    ALLOWED,
    ADS_DISABLED,
    CONSENT_MISSING,
    OFFLINE,
    NOT_IN_FOREGROUND,
    MISSING_AD_UNIT_ID,
    PROTECTED_SCREEN,
    TYPING_OR_FORM_ACTIVE,
    NOT_A_TASK_TRANSITION,
    FIRST_SESSION_GRACE,
    DAILY_CAP_REACHED,
    FULLSCREEN_CROSS_COOLDOWN,
    INTERSTITIAL_COOLDOWN,
    STARTUP_COOLDOWN,
    ALREADY_SHOWN_THIS_START,
    CLOCK_MOVED_BACKWARDS,
}

data class AdsTimingState(
    val lastInterstitialShownMs: Long = 0L,
    val lastStartupAdShownMs: Long = 0L,
    val firstSessionStartedAtMs: Long = 0L,
    val dailyInterstitialDateIst: String = "",
    val dailyInterstitialCount: Int = 0,
    val startupShownThisStart: Boolean = false,
)

data class AdsTimingDecision(
    val allowed: Boolean,
    val reason: AdsBlockedReason,
    val normalizedState: AdsTimingState,
    val remainingCooldownMs: Long = 0L,
)

/**
 * Pure, deterministic timing engine for Parent app ads (no rewarded, no native, no paid skip).
 *
 * Owner rules:
 * - Banner: visible at bottom of content screens, refreshes every 60s (clamped 30..300s).
 * - Interstitial: at most once every 10 minutes (clamped 5..120m) after task transitions,
 *   never within 60s of startup ad, never during first 60s of first-ever session,
 *   never on protected screens or while typing, silent safety cap of 100/day.
 * - Startup (App Open) ad: when opening app and >= 30 minutes (clamped 10..240m) since last
 *   startup ad, max once per start, never within 60s of an interstitial.
 */
class AdsPolicy(
    private val nowProvider: () -> Long = System::currentTimeMillis,
) {
    fun currentTimeMs(): Long = nowProvider()

    fun ensureFirstSessionStarted(
        state: AdsTimingState,
        nowMs: Long = nowProvider(),
    ): AdsTimingState {
        return when {
            state.firstSessionStartedAtMs <= 0L -> state.copy(firstSessionStartedAtMs = nowMs)
            nowMs < state.firstSessionStartedAtMs -> state.copy(firstSessionStartedAtMs = nowMs)
            else -> state
        }
    }

    /**
     * Evaluates whether a banner refresh/load slot can run right now.
     */
    fun canShowBanner(
        adsEnabled: Boolean,
        consentCanRequestAds: Boolean,
        isOnline: Boolean,
        isForeground: Boolean,
        isImeVisible: Boolean,
        screenName: String?,
        adUnitId: String,
    ): AdsBlockedReason {
        if (!adsEnabled) return AdsBlockedReason.ADS_DISABLED
        if (!consentCanRequestAds) return AdsBlockedReason.CONSENT_MISSING
        if (!isOnline) return AdsBlockedReason.OFFLINE
        if (!isForeground) return AdsBlockedReason.NOT_IN_FOREGROUND
        if (isImeVisible) return AdsBlockedReason.TYPING_OR_FORM_ACTIVE
        if (adUnitId.isBlank()) return AdsBlockedReason.MISSING_AD_UNIT_ID
        if (ProtectedAdScreens.isProtected(screenName) || !ProtectedAdScreens.isBannerAllowedScreen(screenName)) {
            return AdsBlockedReason.PROTECTED_SCREEN
        }
        return AdsBlockedReason.ALLOWED
    }

    /**
     * Evaluates whether an interstitial may be shown right now on a task transition.
     */
    fun evaluateInterstitial(
        state: AdsTimingState,
        adsEnabled: Boolean,
        consentCanRequestAds: Boolean,
        isOnline: Boolean,
        isForeground: Boolean,
        screenName: String?,
        adUnitId: String,
        interstitialIntervalMin: Long = DEFAULT_INTERSTITIAL_INTERVAL_MIN,
        isTaskTransition: Boolean = true,
        isTypingOrFormActive: Boolean = false,
        nowMs: Long = nowProvider(),
    ): AdsTimingDecision {
        var working = ensureFirstSessionStarted(state, nowMs)
        val intervalMs = clampInterstitialIntervalMin(interstitialIntervalMin) * 60_000L

        if (!adsEnabled) {
            return AdsTimingDecision(false, AdsBlockedReason.ADS_DISABLED, working)
        }
        if (!consentCanRequestAds) {
            return AdsTimingDecision(false, AdsBlockedReason.CONSENT_MISSING, working)
        }
        if (!isOnline) {
            return AdsTimingDecision(false, AdsBlockedReason.OFFLINE, working)
        }
        if (!isForeground) {
            return AdsTimingDecision(false, AdsBlockedReason.NOT_IN_FOREGROUND, working)
        }
        if (adUnitId.isBlank()) {
            return AdsTimingDecision(false, AdsBlockedReason.MISSING_AD_UNIT_ID, working)
        }
        if (!isTaskTransition) {
            return AdsTimingDecision(false, AdsBlockedReason.NOT_A_TASK_TRANSITION, working)
        }
        if (isTypingOrFormActive) {
            return AdsTimingDecision(false, AdsBlockedReason.TYPING_OR_FORM_ACTIVE, working)
        }
        if (ProtectedAdScreens.isInterstitialOrStartupProtected(screenName)) {
            return AdsTimingDecision(false, AdsBlockedReason.PROTECTED_SCREEN, working)
        }

        // Handle clock moving backwards against stored ad timestamps cleanly:
        // treat negative elapsed time as NOT elapsed and re-anchor stored future timestamp to nowMs.
        var clockWentBackwards = false
        if (working.lastInterstitialShownMs > nowMs) {
            working = working.copy(lastInterstitialShownMs = nowMs)
            clockWentBackwards = true
        }
        if (working.lastStartupAdShownMs > nowMs) {
            working = working.copy(lastStartupAdShownMs = nowMs)
            clockWentBackwards = true
        }
        if (clockWentBackwards) {
            return AdsTimingDecision(
                allowed = false,
                reason = AdsBlockedReason.CLOCK_MOVED_BACKWARDS,
                normalizedState = working,
                remainingCooldownMs = intervalMs,
            )
        }

        val sessionAge = nowMs - working.firstSessionStartedAtMs
        if (sessionAge < FIRST_SESSION_GRACE_MS) {
            return AdsTimingDecision(
                allowed = false,
                reason = AdsBlockedReason.FIRST_SESSION_GRACE,
                normalizedState = working,
                remainingCooldownMs = (FIRST_SESSION_GRACE_MS - sessionAge).coerceAtLeast(0L),
            )
        }

        val todayIst = istDateKey(nowMs)
        val todayCount = if (working.dailyInterstitialDateIst == todayIst) {
            working.dailyInterstitialCount.coerceAtLeast(0)
        } else {
            0
        }
        if (todayCount != working.dailyInterstitialCount || working.dailyInterstitialDateIst != todayIst) {
            working = working.copy(
                dailyInterstitialDateIst = todayIst,
                dailyInterstitialCount = todayCount,
            )
        }
        if (todayCount >= SILENT_DAILY_INTERSTITIAL_CAP) {
            return AdsTimingDecision(
                allowed = false,
                reason = AdsBlockedReason.DAILY_CAP_REACHED,
                normalizedState = working,
            )
        }

        val lastAnyFullScreen = maxOf(working.lastInterstitialShownMs, working.lastStartupAdShownMs)
        if (lastAnyFullScreen > 0L) {
            val crossElapsed = nowMs - lastAnyFullScreen
            if (crossElapsed < FULLSCREEN_CROSS_COOLDOWN_MS) {
                return AdsTimingDecision(
                    allowed = false,
                    reason = AdsBlockedReason.FULLSCREEN_CROSS_COOLDOWN,
                    normalizedState = working,
                    remainingCooldownMs = FULLSCREEN_CROSS_COOLDOWN_MS - crossElapsed,
                )
            }
        }

        if (working.lastInterstitialShownMs > 0L) {
            val elapsed = nowMs - working.lastInterstitialShownMs
            if (elapsed < intervalMs) {
                return AdsTimingDecision(
                    allowed = false,
                    reason = AdsBlockedReason.INTERSTITIAL_COOLDOWN,
                    normalizedState = working,
                    remainingCooldownMs = intervalMs - elapsed,
                )
            }
        }

        return AdsTimingDecision(
            allowed = true,
            reason = AdsBlockedReason.ALLOWED,
            normalizedState = working,
        )
    }

    /**
     * Evaluates whether a startup (App Open) ad may be shown on this app start / warm resume.
     */
    fun evaluateStartupAd(
        state: AdsTimingState,
        adsEnabled: Boolean,
        consentCanRequestAds: Boolean,
        isOnline: Boolean,
        isForeground: Boolean,
        screenName: String?,
        adUnitId: String,
        startupIntervalMin: Long = DEFAULT_STARTUP_INTERVAL_MIN,
        isTypingOrFormActive: Boolean = false,
        nowMs: Long = nowProvider(),
    ): AdsTimingDecision {
        var working = ensureFirstSessionStarted(state, nowMs)
        val intervalMs = clampStartupIntervalMin(startupIntervalMin) * 60_000L

        if (!adsEnabled) {
            return AdsTimingDecision(false, AdsBlockedReason.ADS_DISABLED, working)
        }
        if (!consentCanRequestAds) {
            return AdsTimingDecision(false, AdsBlockedReason.CONSENT_MISSING, working)
        }
        if (!isOnline) {
            return AdsTimingDecision(false, AdsBlockedReason.OFFLINE, working)
        }
        if (!isForeground) {
            return AdsTimingDecision(false, AdsBlockedReason.NOT_IN_FOREGROUND, working)
        }
        if (adUnitId.isBlank()) {
            return AdsTimingDecision(false, AdsBlockedReason.MISSING_AD_UNIT_ID, working)
        }
        if (working.startupShownThisStart) {
            return AdsTimingDecision(false, AdsBlockedReason.ALREADY_SHOWN_THIS_START, working)
        }
        if (isTypingOrFormActive) {
            return AdsTimingDecision(false, AdsBlockedReason.TYPING_OR_FORM_ACTIVE, working)
        }
        if (ProtectedAdScreens.isInterstitialOrStartupProtected(screenName)) {
            return AdsTimingDecision(false, AdsBlockedReason.PROTECTED_SCREEN, working)
        }

        var clockWentBackwards = false
        if (working.lastStartupAdShownMs > nowMs) {
            working = working.copy(lastStartupAdShownMs = nowMs)
            clockWentBackwards = true
        }
        if (working.lastInterstitialShownMs > nowMs) {
            working = working.copy(lastInterstitialShownMs = nowMs)
            clockWentBackwards = true
        }
        if (clockWentBackwards) {
            return AdsTimingDecision(
                allowed = false,
                reason = AdsBlockedReason.CLOCK_MOVED_BACKWARDS,
                normalizedState = working,
                remainingCooldownMs = intervalMs,
            )
        }

        val lastAnyFullScreen = maxOf(working.lastInterstitialShownMs, working.lastStartupAdShownMs)
        if (lastAnyFullScreen > 0L) {
            val crossElapsed = nowMs - lastAnyFullScreen
            if (crossElapsed < FULLSCREEN_CROSS_COOLDOWN_MS) {
                return AdsTimingDecision(
                    allowed = false,
                    reason = AdsBlockedReason.FULLSCREEN_CROSS_COOLDOWN,
                    normalizedState = working,
                    remainingCooldownMs = FULLSCREEN_CROSS_COOLDOWN_MS - crossElapsed,
                )
            }
        }

        if (working.lastStartupAdShownMs > 0L) {
            val elapsed = nowMs - working.lastStartupAdShownMs
            if (elapsed < intervalMs) {
                return AdsTimingDecision(
                    allowed = false,
                    reason = AdsBlockedReason.STARTUP_COOLDOWN,
                    normalizedState = working,
                    remainingCooldownMs = intervalMs - elapsed,
                )
            }
        }

        return AdsTimingDecision(
            allowed = true,
            reason = AdsBlockedReason.ALLOWED,
            normalizedState = working,
        )
    }

    fun recordInterstitialShown(
        state: AdsTimingState,
        nowMs: Long = nowProvider(),
    ): AdsTimingState {
        val anchored = ensureFirstSessionStarted(state, nowMs)
        val todayIst = istDateKey(nowMs)
        val nextCount = if (anchored.dailyInterstitialDateIst == todayIst) {
            anchored.dailyInterstitialCount.coerceAtLeast(0) + 1
        } else {
            1
        }
        return anchored.copy(
            lastInterstitialShownMs = nowMs,
            dailyInterstitialDateIst = todayIst,
            dailyInterstitialCount = nextCount,
        )
    }

    fun recordStartupAdShown(
        state: AdsTimingState,
        nowMs: Long = nowProvider(),
    ): AdsTimingState {
        val anchored = ensureFirstSessionStarted(state, nowMs)
        return anchored.copy(
            lastStartupAdShownMs = nowMs,
            startupShownThisStart = true,
        )
    }

    fun markAppStart(state: AdsTimingState): AdsTimingState =
        state.copy(startupShownThisStart = false)

    companion object {
        const val DEFAULT_INTERSTITIAL_INTERVAL_MIN = 10L
        const val MIN_INTERSTITIAL_INTERVAL_MIN = 5L
        const val MAX_INTERSTITIAL_INTERVAL_MIN = 120L

        const val DEFAULT_BANNER_REFRESH_SEC = 60L
        const val MIN_BANNER_REFRESH_SEC = 30L
        const val MAX_BANNER_REFRESH_SEC = 300L

        const val DEFAULT_STARTUP_INTERVAL_MIN = 30L
        const val MIN_STARTUP_INTERVAL_MIN = 10L
        const val MAX_STARTUP_INTERVAL_MIN = 240L

        const val FULLSCREEN_CROSS_COOLDOWN_MS = 60_000L
        const val FIRST_SESSION_GRACE_MS = 60_000L
        const val SILENT_DAILY_INTERSTITIAL_CAP = 100
        const val MAX_RETRY_BACKOFF_TRIES = 5

        private val IST_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
        private val IST_DAY_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ISO_LOCAL_DATE.withZone(IST_ZONE)
        private val BACKOFF_SCHEDULE_MS = longArrayOf(
            30_000L,
            60_000L,
            120_000L,
            240_000L,
        )

        fun istDateKey(epochMs: Long): String =
            IST_DAY_FORMATTER.format(Instant.ofEpochMilli(epochMs))

        fun clampInterstitialIntervalMin(value: Long): Long =
            value.coerceIn(MIN_INTERSTITIAL_INTERVAL_MIN, MAX_INTERSTITIAL_INTERVAL_MIN)

        fun clampBannerRefreshSec(value: Long): Long =
            value.coerceIn(MIN_BANNER_REFRESH_SEC, MAX_BANNER_REFRESH_SEC)

        fun clampStartupIntervalMin(value: Long): Long =
            value.coerceIn(MIN_STARTUP_INTERVAL_MIN, MAX_STARTUP_INTERVAL_MIN)

        /**
         * Exponential backoff delay before the next retry after [failedAttempts] failures.
         * Allows at most [MAX_RETRY_BACKOFF_TRIES] total tries per slot (retries after attempts 1..4),
         * then returns `null` until the next slot/resume/online recovery.
         */
        fun computeExponentialBackoffMs(failedAttempts: Int): Long? {
            if (failedAttempts <= 0) return BACKOFF_SCHEDULE_MS.first()
            if (failedAttempts >= MAX_RETRY_BACKOFF_TRIES) return null
            val idx = (failedAttempts - 1).coerceIn(0, BACKOFF_SCHEDULE_MS.lastIndex)
            return BACKOFF_SCHEDULE_MS[idx]
        }
    }
}
