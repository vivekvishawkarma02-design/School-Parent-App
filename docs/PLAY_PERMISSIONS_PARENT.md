# School Parent (`com.vivek.schoolparent`) — Permissions, Ads & Consent Audit

> **Scope:** Facts below are verified directly against `app/src/main/AndroidManifest.xml`, `app/build.gradle.kts`, and `app/src/main/java/com/example/parent/**`. Items requiring Play Console configuration, business owner review, or legal verification are marked **`[OWNER TO CONFIRM]`**.

---

## 1. Android Manifest Permissions (Exact Count: 3)

Source of truth: `app/src/main/AndroidManifest.xml:5-7` (`app/src/debug/AndroidManifest.xml` adds **0** permissions).

| Permission | Manifest Location | Code Usage (`file:line`) | Purpose | Behavior When Restricted / Unavailable |
|---|---|---|---|---|
| `android.permission.INTERNET` | `app/src/main/AndroidManifest.xml:5` | Firebase Auth (`auth/AuthManager.kt:169-270`), Cloud Firestore (`data/FirestoreParentDataSource.kt:83,154`, `data/SchoolCodeLookup.kt:200`, `data/ParentLinkCodeRepository.kt:499,568,636,674,694`, `bus/BusLiveReader.kt:60`, `bus/BusRouteReader.kt:46`, `bus/ChildBusStatusReader.kt:52`), Firebase Remote Config (`data/ParentFeatureFlags.kt:174`, `ads/RemoteAdsConfig.kt:66`, `ads/AdManager.kt:736`), Firebase App Check (`data/ParentAppCheckManager.kt:101`), Firebase Crashlytics (`diagnostics/CrashReporter.kt:23`), Google Mobile Ads & UMP (`ads/AdManager.kt:113,136,163`, `ads/ConsentManager.kt:71`) | Connects over HTTPS/TLS (`android:usesCleartextTraffic="false"` at `AndroidManifest.xml:19`) to authenticate parents, sync school-shared child/bus summaries, fetch remote config kill switches, and load consented ads. | Sign-in, link redemption, and account deletion fail safely with explicit Offline UI and Retry prompts; cached `childSummaries` and `busRoutes` remain readable where cached locally (`OfflineBanner` / `OfflineBlockingDialog` shown). |
| `android.permission.ACCESS_NETWORK_STATE` | `app/src/main/AndroidManifest.xml:6` | `network/ConnectivityMonitor.kt:20-76` (`ConnectivityManager.activeNetwork`, `getNetworkCapabilities`, `registerDefaultNetworkCallback`), read by `ui/state/ParentAppViewModel.kt:135,255,467` and `ads/AdManager.kt:350` | Detects online vs offline connectivity (`NET_CAPABILITY_INTERNET`) to show offline banners immediately and prevent offline account deletion / link submissions / redundant ad retries. | `AndroidConnectivityMonitor.checkCurrentlyOnline()` (`ConnectivityMonitor.kt:71-76`) wraps lookups cleanly and falls back to `false` if `ConnectivityManager` is absent; zero runtime prompt required (normal permission). |
| `com.google.android.gms.permission.AD_ID` | `app/src/main/AndroidManifest.xml:7` | AdMob SDK & UMP SDK initialization (`ads/AdManager.kt:111-181`, `ads/BannerAd.kt:149`, `ads/AdMobComponents.kt`, `ads/ConsentManager.kt:32-125`) | Required by Google Play services / Mobile Ads SDK on Android 13+ (including Android 16 / API 36) to read the Google Advertising ID when ad requests are allowed after UMP consent. | If the user resets/deletes Advertising ID in Android system settings, declines UMP consent (`canRequestAds == false`), or Remote Config disables ads (`ads_enabled_parent = false` / `ads_enabled = false`), the app either sends zero ad requests (`AdManager.kt:525`) or requests non-personalized ads (`npa=1`, `AdManager.kt:718-720`). |

### Runtime / Dangerous Permissions Requested
- **None (0 runtime/dangerous permission prompts).**
- Verified absent from manifest and code: no `CAMERA`, no `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` (bus coordinates are only read from school Firestore docs, never from parent GPS), no `READ_EXTERNAL_STORAGE` / `READ_MEDIA_*`, no `READ_CONTACTS`, no `READ_CALENDAR` / `WRITE_CALENDAR` (uses OS `Intent.ACTION_INSERT` / `Intent.ACTION_SEND`), no `RECORD_AUDIO`, no `POST_NOTIFICATIONS`.

---

## 2. AdMob, Advertising ID & UMP Consent Configuration (Verified from Code)

1. **Manifest AdMob App ID & Cleartext Hardening:**
   - `app/src/main/AndroidManifest.xml:21-23`: sets `com.google.android.gms.ads.APPLICATION_ID` via `${ADMOB_APP_ID}`.
   - `app/build.gradle.kts:156-170`: debug builds bind Google's official test App ID (`ca-app-pub-3940256099942544~3347511713`); release builds inject `ADMOB_APP_ID_PARENT` from secrets, and `ParentAdUnitResolver.resolve()` (`ads/AdsConfig.kt:103-141`) disables ad formats at runtime in release if production secrets are blank or test-prefixed.
   - `app/src/main/AndroidManifest.xml:10,19`: `android:allowBackup="false"`, `android:usesCleartextTraffic="false"`.
2. **UMP Consent Gating & Privacy Options:**
   - `ads/ConsentManager.kt:32-89` & `ads/AdConsentManager.kt:40-59`: wraps Google `UserMessagingPlatform`.
   - `ConsentManager.buildConsentRequestParameters` (`ads/ConsentManager.kt:111-112`) calls `.setTagForUnderAgeOfConsent(false)`.
   - `AdManager` (`ads/AdManager.kt:240-245, 523-526, 539-541`) blocks Mobile Ads SDK initialization and all Interstitial / App Open ad requests until `consentManager.snapshot.value.canRequestAds == true`.
   - Restricted consent attaches `"npa" to "1"` (`AdManager.kt:718-720`).
   - EEA/UK privacy entry point is exposed when `privacyOptionsRequirementStatus == REQUIRED` (`ConsentManager.kt:181`, `ProfileSettingsScreen`).
   - Debug geography test switcher (`EEA` / `NOT_EEA`) is strictly gated on `isDebugBuild` (`ConsentManager.kt:100-101`).
3. **Non-Child-Directed & Content Rating Configuration:**
   - `DefaultAdMobFullScreenSdkBridge.configureRequestConfiguration()` (`ads/AdManager.kt:116-126`) configures:
     - `TAG_FOR_CHILD_DIRECTED_TREATMENT_FALSE` (`AdManager.kt:120`)
     - `TAG_FOR_UNDER_AGE_OF_CONSENT_FALSE` (`AdManager.kt:121`)
     - `MAX_AD_CONTENT_RATING_G` (`AdManager.kt:122`, and `"max_ad_content_rating"` extra `"G"` at `AdManager.kt:717`)
   - Protected screens (`ProtectedAdScreens`, `BusTrackingScreen`, Splash, Sign-In, Add Child, Link Check, App Lock, Legal/Deletion) suppress interstitial/startup ads.

---

## 3. Owner Verification Checklist (`[OWNER TO CONFIRM]`)

- `[OWNER TO CONFIRM]` **Advertising ID declaration in Play Console:** Declare `Yes` (used for Advertising/Marketing + Analytics/Fraud prevention via AdMob/UMP), matching `com.google.android.gms.permission.AD_ID` (`AndroidManifest.xml:7`).
- `[OWNER TO CONFIRM]` **AdMob Console & Production IDs:** Verify production `ADMOB_APP_ID_PARENT`, `ADMOB_BANNER_PARENT`, `ADMOB_INTERSTITIAL_PARENT`, `ADMOB_APPOPEN_PARENT` are populated in GitHub Release Secrets before release AAB build, and UMP GDPR/EEA message is published in AdMob Console.
- `[OWNER TO CONFIRM]` **Support Contact Email & Public Legal URLs:** Confirm production values for `SUPPORT_EMAIL`, `PRIVACY_POLICY_URL`, and `TERMS_URL` (`app/build.gradle.kts:56-64`, `data/ParentFeatureFlags.kt:64-105`, placeholder tokens are automatically suppressed in UI until real values are configured).
- `[OWNER TO CONFIRM]` **Target Audience & Play Policy Review:** Confirm Play Console App Content answers (e.g., 18+ parent/guardian target audience, Families Policy applicability, Data Safety form, and legal review with counsel).
