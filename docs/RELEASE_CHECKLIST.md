# School Parent — Release Readiness Checklist / रिलीज़ चेकलिस्ट

> **Note:** हर आइटम पर अंतिम मुहर लगाने से पहले **Firebase Console, AdMob Console, Play Console और वकील से पुष्टि करें**।

## A. Code & Build Readiness / कोड और बिल्ड
- [x] `applicationId`: `com.vivek.schoolparent` (immutable)
- [x] `namespace`: `com.example.parent`
- [x] Release build: `isMinifyEnabled = true`, `isShrinkResources = true`, targeted `app/proguard-rules.pro`
- [x] Release signing reads strictly from Gradle properties / env vars (no hardcoded keystore paths or passwords in repo)
- [x] release में असली डेटा default; Remote Config न मिले तो अंतिम सक्रिय मान; Firebase न मिले तो सेटअप-अधूरा संदेश। (`BuildConfig.USE_FIRESTORE_DATA_SOURCE = true` in release; debug override untouched.)
- [x] `-PversionCode` and `-PversionName` wired in `app/build.gradle.kts`
- [x] Release build guard fails fast if `ADMOB_APP_ID` / `ADMOB_BANNER_ID` / `ADMOB_INTERSTITIAL_ID` are missing or Google test IDs

## B. GitHub Actions Workflows / गिटहब वर्कफ़्लो
- [x] `.github/workflows/build-apk.yml` (Debug APK CI on JDK 21) intact
- [x] `.github/workflows/create-upload-keystore.yml` (manual keystore generator; passwords masked & never printed)
- [x] `.github/workflows/release-aab.yml` (validates secrets, non-test AdMob IDs, `google-services.json` package, runs `:app:testDebugUnitTest :app:bundleRelease`, uploads `app-release.aab` + `mapping.txt` artifacts, cleans up secrets in `if: always()`)

## C. Ads, Remote Config & UMP Consent / विज्ञापन और सहमति
- [x] Firebase Remote Config integrated (`ads_enabled`, `banner_enabled`, `interstitial_enabled`, `banner_refresh_seconds` min 30s default 60s, `interstitial_min_gap_seconds` min 120s default 300s, 12h fetch interval, safe default fallback)
- [x] Google UMP SDK integrated (`UserMessagingPlatform`), blocks all ad requests until `canRequestAds == true`, skips form when not required (e.g., India), exposes Profile → `विज्ञापन गोपनीयता विकल्प` / `Ad privacy options` when `PRIVACY_OPTIONS_REQUIRED`
- [x] Parent app content rating set via `RequestConfiguration.MAX_AD_CONTENT_RATING_G` with zero child-directed tagging
- [x] Debug-only UMP test geography toggle (`EEA (Test)` / `Non-EEA (Test)`); zero hardcoded test device IDs

## D. App Lock & Privacy-Safe Crashlytics / ऐप लॉक और क्रैशलिटीक्स
- [x] Optional device biometric/screen-lock `App Lock` via AndroidX `BiometricPrompt` (default OFF, zero custom PIN stored, `FLAG_SECURE` active only while locked, zero child data composed while locked)
- [x] Firebase Crashlytics SDK + Gradle plugin active in release builds (`CRASHLYTICS_ENABLED_BY_DEFAULT = false` in debug, `true` in release), automatically uploading R8 `mapping.txt` when `app/google-services.json` is present
- [x] Strict Crashlytics PII scrubber & custom-key whitelist (`appVersion`, `screen`, `dataSourceType`, `language`, `theme`, `lockEnabled`) + instant opt-out toggle in Profile settings

## E. Pre-Publish Manual Steps for Developer / प्रकाशन से पहले मैन्युअल काम
- [ ] Run `Create Play Upload Keystore` workflow & save `UPLOAD_KEYSTORE_BASE64` secret
- [ ] Add SHA-1 & SHA-256 (Upload + Play App Signing) in Firebase Console (`com.vivek.schoolparent`)
- [ ] Enable **Crashlytics** in Firebase Console for `com.vivek.schoolparent` and ensure `GOOGLE_SERVICES_JSON` GitHub secret is up-to-date so `release-aab.yml` uploads R8 mapping files automatically
- [ ] Add production GitHub Secrets (`GOOGLE_SERVICES_JSON`, `GOOGLE_WEB_CLIENT_ID`, `ADMOB_APP_ID`, `ADMOB_BANNER_ID`, `ADMOB_INTERSTITIAL_ID`, `STORE_PASSWORD`, `KEY_PASSWORD`)
- [ ] Create Remote Config parameters in Firebase Console (`ads_enabled`, `banner_enabled`, `interstitial_enabled`, `banner_refresh_seconds`, `interstitial_min_gap_seconds`)
- [ ] Create & publish GDPR/EEA UMP message in AdMob Console
- [ ] Review & host Privacy Policy (`PRIVACY_AND_TERMS_DRAFT.md`) and Account Deletion page (`ACCOUNT_DELETION.md`) on public HTTPS URLs after legal review:
  - **GitHub Repository Variables (`.github/workflows/release-aab.yml` → `app/build.gradle.kts` `BuildConfig`)**: set `PRIVACY_POLICY_URL`, `TERMS_URL`, and `SUPPORT_EMAIL` (no placeholder brackets; valid `https://...` only). Until non-blank, Profile/Settings hides the external Privacy/Terms rows automatically while keeping in-app `delete_account_button` always visible; as soon as real HTTPS URLs are supplied, both rows appear automatically.
  - **Firebase Remote Config (live update without new AAB)**: set `privacy_policy_url`, `terms_url`, and `support_email` in Firebase Console (overrides `BuildConfig` defaults; documented in `docs/REMOTE_CONFIG_FLAGS_PARENT.md`).
  - **Google Play Console**: paste the hosted Account Deletion URL in **App Content → Account Deletion** and Privacy Policy URL in **App Content → Privacy Policy**.
- [ ] Complete Play Console Data Safety (`PLAY_DATA_SAFETY.md`), Store Graphics (512×512 icon, 1024×500 feature graphic, phone/tablet screenshots), and upload `app-release.aab` + `mapping.txt`

## F. Real-Phone Link-Code Verification (P25) / असली फ़ोन जाँच
- [ ] Printed slip code `"abcd-2345"` paste/type cleans automatically, caps at 8 chars, and displays as `"ABCD 2345"` (full `<orgId>~<CODE>` paste still works in Step 2 / Advanced).
- [ ] Entering `0`, `1`, `I`, or `O` shows `"इस कोड में 0, 1, I, O नहीं होते — पर्ची दोबारा देखें।"` (and English) before sending any network request.
- [ ] School code accepts both 8-char new codes and up to 28-char old codes; hyphenated school codes display the warning hint.
- [ ] 5 consecutive wrong codes trigger a `60s` cooldown (disabled button + live countdown + TalkBack `"X सेकंड बाद दोबारा"`), survive closing/reopening the app and changing device date/time, escalate `60s → 5 min → 30 min`, and reset after a successful link.
- [ ] Successful link displays only the child's first name (`"<FirstName> जुड़ गया"` / `"<FirstName> linked"`), and `"बच्चा जोड़ें"` in Profile/switcher links a second child cleanly.
- [ ] Turning off internet and submitting a link code shows the offline message with an explicit Retry button (no queued background write).

## G. Startup Hardening, Real-Phone Link QA & Play Prep Docs (P26) / शुरुआत, फ़ोन QA और Play तैयारी
- [x] `MainActivity` startup verified via Robolectric `ActivityScenario` on SDK 36 (both without `FirebaseApp` and with fake `FirebaseOptions`), plus debug-only `app/src/debug/` uncaught crash capture + next-launch recovery UI (0% included in release).
- [x] Created `docs/QA_PARENT_LINK_REAL_PHONE.md` (11 plain-Hindi real-phone cases with `"deploy से पहले"` / `"deploy के बाद"` columns), `docs/PLAY_PERMISSIONS_PARENT.md`, and `docs/DATA_INVENTORY_PARENT.md`.
- [ ] Owner runs all 11 cases in `docs/QA_PARENT_LINK_REAL_PHONE.md` before and after Main Firestore rules deploy and fills `"deploy से पहले"` / `"deploy के बाद"`.
- [ ] `[OWNER TO CONFIRM]` Owner verifies Play Console Data Safety, Advertising ID, Target Audience (18+ / Minors policy), public HTTPS Privacy/Deletion URLs, and support email (`docs/PLAY_PERMISSIONS_PARENT.md`, `docs/DATA_INVENTORY_PARENT.md`) with legal counsel.

## H. Release (R8) Build, Flag Register, Large Font & Play Listing (P27) / रिलीज़ (R8) जाँच, फ़्लैग्स और पहुँच
- [x] `:app:assembleRelease` tested with temporary signing keystore: R8 minification and resource shrinking succeed (release APK ~7.18 MB, classes.dex, mapping.txt generated with 0 missing classes).
- [x] Merged release manifest verified: `DebugUncaughtExceptionHandler` and `DebugCrashInitProvider` stripped, `android:debuggable` is false/absent, `usesCleartextTraffic="false"`, `firebase-appcheck-debug` not present.
- [x] `docs/REMOTE_CONFIG_FLAGS_PARENT.md` created with complete 20-flag register table, safe rollout order, and locked by `P27RemoteConfigFlagRegistryTest`.
- [x] Accessibility at 200% fontScale (`fontScale = 2.0f`) tested across all 5 primary tabs (Home, Fees, Attendance, Bus, Profile) and TwoStepAddChildCard (`P27AccessibilityAndLargeFontTest`): fixed missing `minimumInteractiveComponentSize()` + `contentDescription` on `notifications_disabled_switch` in `ProfileSettingsScreen.kt`; all touch targets >= 48dp, zero clipping/overlap, 100% strings parity between Hindi and English (0 missing).
- [x] Play Store Listing aligned (`docs/PLAY_STORE_LISTING.md`): Bus Live GPS tracking marked as feature-flagged / companion capability, AdMob rating corrected to G, school-agnostic synthetic demo data (fake names "आरव शर्मा" / "Aarav Sharma") specified for 8-screenshot plan, zero real school logos.
- [ ] **Real-phone release APK verification:** [सत्यापित नहीं — sandbox में Robolectric से release APK नहीं चलाया जा सकता] Install release APK/AAB on a real Android phone and verify clean app launch, Google Sign-In, and navigation to main screen.
