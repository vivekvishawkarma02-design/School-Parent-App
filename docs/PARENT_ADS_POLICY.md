# School Parent — Ads Policy & Implementation Guide

> **Notice:** Legal/privacy wording below is engineering documentation + draft policy notes — **have lawyer/CA approve** before publishing store metadata or live terms.

## 1. Uniform Rules (Every School — Zero Exceptions)

`School Parent` (`com.vivek.schoolparent`) uses **Banner**, **Interstitial**, and **Startup (App Open)** ads uniformly across every school. There are **NO rewarded ads**, **NO native ads**, and **NO ad-free / subscription skip option**.

| Format | Frequency & Behaviour | Clamped Remote Config Key (Default) |
|---|---|---|
| **Banner** | Always visible in a frameless fixed-height adaptive container at the bottom of main content tabs (`HOME`, `ATTENDANCE`, `FEES`, `RESULTS`, `NOTICES`). Refreshes on a single lifecycle-aware timer that stops on `ON_PAUSE` and avoids duplicate timers on rotation. Collapses cleanly to `0dp` when offline, loading without fill, failed, IME open, or protected. | `parent_banner_refresh_sec` = **`60`** (`30..300` sec) |
| **Interstitial** | Triggered only on clean task transitions (e.g., closing detail views or returning Home from Homework / Curriculum / Library / task completions). Enforces `now - lastInterstitialShown >= 10 min`, `now - lastAnyFullScreenAd >= 60 s`, `now - firstSessionStartedAt >= 60 s`, silent safety cap `<= 100/day` (IST calendar day), foreground-only, and zero typing/dialog activity. | `parent_interstitial_interval_min` = **`10`** (`5..120` min) |
| **Startup (App Open)** | Shown on cold start or warm foreground resume when `now - lastStartupAd >= 30 min`, `now - lastAnyFullScreenAd >= 60 s`, max **once per start**, and only on non-protected content screens. | `parent_startup_interval_min` = **`30`** (`10..240` min) |
| **Global Kill Switch** | Immediately disables Banner, Interstitial, and Startup ad requests/impressions when set to `false`. | `ads_enabled_parent` = **`true`** |

## 2. Protected Screens & States (No Banner & No Full-Screen Ads)

From `ProtectedAdScreens` (`ads/AdsPolicy.kt`):

- `SPLASH`
- `SIGN_IN`
- `APP_LOCK`
- `ADD_CHILD` / `LINK_CHILD` / `SCHOOL_CONFIRMATION` (2-step school/child linking and advanced token dialogs)
- `ACCOUNT_DELETION` / `LEGAL_OR_DELETE`
- `OFFLINE_DIALOG`
- `PROFILE` / `LINK_CHECK` / `OPEN_SOURCE_LICENSES` / `PRIVACY_POLICY` / `TERMS_OF_SERVICE`
- Any state where signing-in, linking, account deletion, or keyboard typing/form input (`WindowInsets.ime` / active task dialog) is underway.

## 3. Consent, Content Rating & Failure Guardrails

- **Content Rating & Tagging:** `RequestConfiguration` enforces `tagForChildDirectedTreatment = false`, `tagForUnderAgeOfConsent = false`, and `maxAdContentRating = "G"`, plus `max_ad_content_rating=G` network extra.
- **UMP Consent:** Google User Messaging Platform checks consent before the first ad request. In regions requiring privacy options (EEA/UK), `"Ad privacy options"` is surfaced in **Profile → Legal**. Non-personalized ads (`npa=1`) are requested when consent restricts personalization, and zero requests fire if `!canRequestAds()`.
- **Offline & Failure Back-off:** Failed loads collapse cleanly to `0dp` (never block UI) and use exponential back-off (`30s → 60s → 120s → 240s`, capped at **5 tries per slot**, resetting on connectivity recovery or lifecycle resume).
- **Persistence & Clock-Backwards Guard:** `lastInterstitialShownMs`, `lastStartupAdShownMs`, `firstSessionStartedAtMs`, and IST daily safety counter persist in `PreferencesRepository` (DataStore). Negative elapsed time from backwards clock jumps is treated as *not elapsed* and re-anchored to current time.

## 4. Build Secrets & Test vs Release IDs

- **Debug builds & Demo sessions:** Always use Google's official test IDs (`ca-app-pub-3940256099942544~3347511713` and test Banner/Interstitial/AppOpen units).
- **Release builds:** Read `BuildConfig` fields populated from GitHub Secrets:
  - `ADMOB_APP_ID_PARENT`
  - `ADMOB_BANNER_PARENT`
  - `ADMOB_INTERSTITIAL_PARENT`
  - `ADMOB_APPOPEN_PARENT`
- **No-secret builds:** If secrets are blank in a local or CI build, Gradle logs a warning, uses Google's manifest placeholder fallback so the build succeeds, and runtime `ParentAdUnitResolver` keeps ads cleanly disabled. Raw IDs are never printed to logs, diagnostics, or UI.

## 5. Verification Checklist

1. Fresh cold start on main tab (`>= 30 min` or first run with UMP granted & preloaded AppOpen) -> startup ad eligible once; immediate warm/cold toggle `< 30 min` skipped.
2. First-ever session `< 60 s` or within `< 60 s` of startup ad -> interstitial skipped on task transition.
3. Subsequent task transitions: skipped at `9:59`, allowed at `>= 10:00` (`parent_interstitial_interval_min`).
4. Protected screens (Sign-In, App Lock, Add Child, Profile, Link Check, Deletion, Offline) -> zero banners and zero interstitials/startup ads.
5. Airplane mode -> banner collapses immediately (`0dp`), no empty grey space or overlap; recovers cleanly when online.
6. `Link Check` → `Ads` card displays Remote Config status, consent status, IST timestamps, last error code, and Test/Release ID mode with zero raw ad unit IDs.
