# School Parent (`com.vivek.schoolparent`) — Play Store Listing, Data Safety & Pre-Launch Guide

> **LEGAL & POLICY NOTICE:** Every legal, privacy, terms, tax, monetization, and Play policy statement below is a technical draft prepared from the codebase — **have lawyer/CA approve** every field, URL, and declaration before uploading to Google Play Console or publishing online.

---

## 1. Store Listing Copy

- **App Name / Title (`<= 30 chars`):**
  `School Parent` *(13 characters; clean, no emojis, no ALL CAPS, no promotional buzzwords)*
- **Short Description (`<= 80 chars`):**
  - **English (`en-US` / `en-IN`):** `View your child's school attendance, fees, exam marks, homework and notices.` *(77 chars)*
  - **Hindi (`hi-IN`):** `अपने बच्चे की हाज़िरी, फ़ीस रसीद, परीक्षा अंक, गृहकार्य और सूचनाएँ एक जगह देखें।` *(79 chars)*

- **Full Description (`<= 4,000 chars`, Bilingual Honest Read-Only Copy):**
  > *(Have lawyer/CA approve final marketing/legal wording before publishing)*
  ```text
  School Parent is a simple, read-only companion app for parents and guardians to view updates shared directly by their child's school.

  KEY FEATURES
  • Daily & Monthly Attendance: View attendance percentage, 30-day summary, and color-coded status calendar.
  • Fee Summary & Receipts: Check pending fee breakdowns, installment schedules, and receipts recorded at your school counter (this app does not collect online payments).
  • Exam Results & Subject Marks: Review published report card grades and subject-wise marks when released by your school.
  • Homework Diary & School Notices: Track teacher diary notes, due dates, pinned announcements, and unread notices.
  • School Bus Route & Status (when enabled by your school): View your child's assigned bus stop, scheduled route, today's boarding status, and school-shared bus updates with approximate arrival estimates.
  • Multiple Children Support: Link one or more children in two simple steps using your school code and the one-time child code provided by your school office (full link tokens are also supported).
  • Optional Device App Lock: Protect children's updates with your phone's built-in fingerprint, face lock, or screen PIN.
  • Bilingual Interface: Switch cleanly between Hindi (हिंदी) and English with Light/Dark/System themes.

  IMPORTANT INFORMATION
  • Read-Only Companion: Attendance, marks, fees, notices, and school bus updates are published solely by your respective school. Fee payments must be completed only at authorized school counters.
  • Parent Account Only: Intended for parents and legal guardians (18+ years). Contains limited Google AdMob banner and post-task interstitial ads with regional privacy consent support.

  ---

  School Parent अभिभावकों के लिए एक सरल, केवल-देखने वाला (Read-Only) ऐप है, जहाँ आप अपने बच्चे के विद्यालय द्वारा साझा की गई दैनिक जानकारी आसानी से देख सकते हैं।

  मुख्य विशेषताएँ:
  • हाज़िरी और उपस्थिति कैलेंडर: मासिक व 30-दिन की उपस्थिति प्रतिशत और तारीखवार स्थिति।
  • फ़ीस विवरण व रसीदें: बकाया शुल्क, किस्त अनुसूची और विद्यालय काउंटर से जारी रसीदें देखें (यह ऐप ऑनलाइन भुगतान नहीं लेता)।
  • परीक्षा परिणाम: विद्यालय द्वारा जारी अंक तालिका और विषयवार अंक।
  • गृहकार्य व स्कूल सूचनाएँ: डायरी कार्य, अंतिम तिथि अनुस्मारक और विद्यालय की ज़रूरी सूचनाएँ।
  • स्कूल बस मार्ग और स्थिति (जब आपके स्कूल द्वारा सक्षम हो): अपने बच्चे का बस स्टॉप, समय-सारणी, आज की बोर्डिंग स्थिति और स्कूल द्वारा साझा बस अपडेट व अनुमानित पहुँच समय देखें।
  • एक से अधिक बच्चों का जुड़ाव: स्कूल कोड और एक बार के बच्चे के कोड से दो आसान चरणों में अपने बच्चों की प्रोफ़ाइल तुरंत जोड़ें।
  • वैकल्पिक ऐप लॉक: फ़ोन के फ़िंगरप्रिंट, फ़ेस या स्क्रीन लॉक से सुरक्षा।
  • द्विभाषी (हिंदी और English) व डार्क/लाइट थीम।

  महत्वपूर्ण सूचना: सभी शैक्षणिक, बस और शुल्क विवरण संबंधित विद्यालय द्वारा उपलब्ध कराए जाते हैं। शुल्क भुगतान केवल स्कूल के अधिकृत काउंटर पर ही मान्य है।
  ```

- **What's New (`v1.0` Initial Release):**
  `Initial release for parents: find your school with your school code, enter your child's one-time code, and view attendance, fees, exam results, homework diary, and notices in Hindi or English.` *(Have lawyer/CA approve)*

---

## 2. App Metadata & Play Console Categorization

> *(Confirm every selection in Play Console; have lawyer/CA approve)*

- **App / Game:** App | **Free / Paid:** Free
- **Category:** **Education** *(or Parenting — Education is standard for school companion portals)*
- **Tags:** Education, School, Parent Portal *(max 5 allowed in Console)*
- **Content Rating (IARC):** Likely **Everyone / 3+ (PEGI 3 / ESRB E)** — educational/informational read-only utility, zero user-generated public chat or violence; banner/interstitial ads capped at `MAX_AD_CONTENT_RATING_PG` via `MobileAds.setRequestConfiguration`. Complete the IARC questionnaire accurately inside Play Console.
- **Target Audience & Families Policy:**
  - Select **18 and over (Parents / Legal Guardians only)**.
  - Do **NOT** enroll in Google Play's **Designed for Families** / children's category: this app is operated by adult parents/guardians (`Google Sign-In` + optional biometric/PIN lock + standard AdMob PG ads, no `tagForChildDirectedTreatment`) and explicitly targets adults. Make sure store screenshots/copy emphasize "for parents and guardians" rather than appealing directly to young children *(have lawyer/CA approve)*.
- **Ads Declaration:** **Yes, my app contains ads** (Google AdMob banners + post-task interstitials; gated by Google UMP consent SDK & Firebase Remote Config).
- **Government Apps / Financial Features:** Not a government app; does **not** accept online payments or financial transactions.

---

## 3. Data Safety Form Table (Audited Directly from Codebase)

> **Have lawyer/CA approve** all Play Console Data Safety answers against current Google SDK disclosures (Firebase Auth, Firestore, Remote Config, Crashlytics, App Check/Play Integrity, Credential Manager, Google Mobile Ads, UMP).

| Question / Data Type | Declaration | Shared? | Purpose(s) | Exact Code Source & Notes |
|---|---|---|---|---|
| **Data collected or shared?** | **Yes** | Partially (AdMob IDs/diagnostics with Google) | App functionality, Account management, Analytics/Crash, Advertising | Firebase Auth + Firestore read + Crashlytics (release) + AdMob/UMP |
| **Encrypted in transit?** | **Yes** | — | HTTPS / TLS enforced | `AndroidManifest.xml` (`usesCleartextTraffic="false"`, `network_security_config.xml`) + Firebase/Google Play Services TLS |
| **Data deletion path provided?** | **Yes** | — | Account & app link removal | In-app (`Profile → Account & Legal → Delete Account & Data`, `AccountDeletionCoordinator`) + Web page (`docs/PLAY_DATA_DELETION.md`) |
| **Personal Info — Name** | Collected (Optional? No, from Google profile on sign-in) | No | App functionality, Account management | `AuthManager.kt` (`FirebaseAuth.currentUser.displayName`) |
| **Personal Info — Email address** | Collected | No | App functionality, Account management | `AuthManager.kt` (`FirebaseAuth.currentUser.email`) |
| **Personal Info — User IDs** | Collected | No | App functionality, Account management | Firebase Auth `uid` used to query `guardianUids` (`FirestoreParentDataSource`) & link/unlink (`ParentLinkCodeRepository`) |
| **Device or other IDs (Advertising ID)** | Collected | Yes (Google Mobile Ads / UMP) | Advertising or marketing, Fraud prevention | `AD_ID` permission + `play-services-ads` (`com.google.android.gms.permission.AD_ID`), gated by UMP consent (`canRequestAds`) & Remote Config (`ads_enabled`) |
| **Approximate Location** | Collected ephemerally by SDKs | Yes (Google AdMob / UMP) | Regional ad consent (EEA vs non-EEA) & ad delivery | IP-based region inside AdMob / UMP SDK only (`ACCESS_FINE_LOCATION` / `COARSE_LOCATION` NOT requested) |
| **App Info & Performance — Crash logs & Diagnostics** | Collected in Release (user can opt out) | No (Firebase Crashlytics) | Analytics (Stability / Crash diagnostics) | `FirebaseCrashReporter.kt` (`CRASHLYTICS_ENABLED_BY_DEFAULT = true` in release; `Profile → Share crash reports` toggles `setCrashlyticsCollectionEnabled`; **zero PII**, scrubbed messages) |
| **Financial / Payment / Contacts / Photos / Mic / Camera** | **Not collected** | — | — | App collects zero online payments (`terms_section_3_body`), requests zero dangerous permissions |
| **Data sold to third parties?** | **No** | — | — | No data brokerage or sale *(have lawyer/CA approve)* |

---

## 4. Technical Release Config & Play Requirements

- **`applicationId`:** `com.vivek.schoolparent` (immutable)
- **`minSdk` / `targetSdk`:** `24` / **`36`** (exceeds Google Play's current `targetSdk 35` requirement for new apps and updates)
- **`versionCode` strategy:** Pass incrementing integer `-PversionCode=<N>` on every upload via `.github/workflows/release-aab.yml` (defaults to `1` locally). Google Play requires strictly increasing `versionCode` across Internal, Closed, and Production tracks.
- **16 KB Page Size Compatibility:** `School Parent` ships zero custom C/C++ NDK `.so` binaries and builds on AGP `9.1.1` / `compileSdk = 36` / `targetSdk = 36`. Verify in Play Console **App Bundle Explorer → Native libraries / 16 KB check** after uploading the signed AAB.
- **Auto-Backup Disabled:** `android:allowBackup="false"` plus `<exclude>` rules in `backup_rules.xml` and `data_extraction_rules.xml` prevent Auth state or child summary cache from leaving the device in unencrypted backups.
- **Play App Signing & Firebase SHA Fingerprints:** After accepting Google Play App Signing on your first upload, copy the **App signing key certificate SHA-1 & SHA-256** from Play Console into **Firebase Console → Project Settings (`com.vivek.schoolparent`)** alongside your **Upload key SHA-1 & SHA-256**, otherwise Google Sign-In (`CredentialManager`) will fail on Play Store installs!

---

## 5. Screenshots Checklist (Phone & Tablet)

Prepare clean screenshots (16:9 or 9:16 portrait PNG/JPEG, `min 320px`, `max 3840px`; upload with **live/clean data — NEVER debug badges, error banners, or `Demo Mode` pill visible**):
1. **Home / Overview:** Clean child header, attendance glance, quick fee status, homework shortcut.
2. **Attendance Calendar:** Monthly % bar + color-coded calendar grid.
3. **Fee Summary & Receipts:** Pending dues card, installment schedule, receipt detail sheet.
4. **Exam Results:** Result card + subject-wise breakdown modal.
5. **Notices & Homework Diary:** Pinned/unread notices + homework due-today/tomorrow filters.
6. **Profile / Security / Dark Mode:** Language toggle (`हिंदी` / `English`), Dark theme showcase, optional App Lock setting.
7. **Feature Graphic (`1024 × 500 px` PNG/JPEG)** + **Hi-res App Icon (`512 × 512 px` PNG)**.

---

## 6. Internal → Closed Testing → Production Pre-Launch Checklist

1. **GitHub Secrets & Variables Ready:** Upload keystore (`UPLOAD_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`), `GOOGLE_SERVICES_JSON`, `GOOGLE_WEB_CLIENT_ID`, production AdMob secrets (`ADMOB_APP_ID`, `ADMOB_BANNER_ID`, `ADMOB_INTERSTITIAL_ID` — never `ca-app-pub-3940256099942544`), and optional GitHub Variables (`PRIVACY_POLICY_URL`, `TERMS_URL`, `SUPPORT_EMAIL`).
2. **Publish Live HTTPS Pages (`have lawyer/CA approve`):** Privacy Policy, Terms & Conditions, Public Account Deletion page (`docs/PLAY_DATA_DELETION.md`), and set `privacy_policy_url` / `terms_url` / `support_email` in **Firebase Remote Config** as well.
3. **Build Signed AAB:** Run **GitHub Actions → `Release Signed AAB`** (`release-aab.yml`) with incremented `version_code` & `version_name`. Download both `app-release.aab` and `mapping.txt`.
4. **Internal Testing Track First:** Upload `app-release.aab` + R8 `mapping.txt` to **Internal testing**; install via Play Store internal link on a real Android phone to verify:
   - Google Sign-In works with Play App Signing SHA-1/SHA-256.
   - Two-step School Code + Child Code flow (and legacy full link code fallback) + real AdMob production banner (`ALLOW_TEST_AD_IDS = false`) + Crashlytics deobfuscation.
   - Pre-launch report in Play Console shows **0 crashes** across test devices and passes 16 KB alignment check.
5. **App Access Instructions for Play Reviewers:** Under **Play Console → App Content → App Access**, provide reviewer sign-in instructions (e.g., dedicated reviewer Google account pre-linked to a sample `childSummaries` document OR a valid School Code + Child Code pair, since Play Reviewers must be able to inspect screens behind login; never ship an unauthenticated debug bypass in release!).
6. **Closed Testing Requirements:**
   - Check your Play Console account type: **Personal Play Developer accounts created after Nov 2023 require Closed Testing with 12+ opted-in testers continuously opted in for 14+ days before Production access** (exact tester count / duration is governed by your specific Play Console Dashboard status and Organization vs Personal account classification).
7. **Submit to Production:** Complete **App Content** declarations (Privacy Policy, Ads, Target Audience, Data Safety, Account Deletion URL, App Access) and promote verified release with `mapping.txt`.
