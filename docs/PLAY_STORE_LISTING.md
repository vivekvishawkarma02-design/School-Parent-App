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
  • School Bus Route & Boarding Status: View your child's assigned bus stop, morning/evening scheduled timings, and daily boarding status when published by your school. (Note: real-time live map GPS tracking is a school-gated companion feature and is enabled only when supported by your school's transport service).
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
  • स्कूल बस मार्ग और बोर्डिंग स्थिति: अपने बच्चे का निर्धारित बस स्टॉप, सुबह/शाम का समय और दैनिक बोर्डिंग स्थिति देखें (ध्यान दें: रीयल-टाइम लाइव मैप GPS ट्रैकिंग एक अतिरिक्त सेवा है और यह तभी सक्रिय होती है जब आपके विद्यालय की ट्रांसपोर्ट सेवा द्वारा इसे सक्षम किया गया हो)।
  • एक से अधिक बच्चों का जुड़ाव: स्कूल कोड और एक बार के बच्चे के कोड से दो आसान चरणों में अपने बच्चों की प्रोफ़ाइल तुरंत जोड़ें।
  • वैकल्पिक ऐप लॉक: फ़ोन के फ़िंगरप्रिंट, फ़ेस या स्क्रीन लॉक से सुरक्षा।
  • द्विभाषी (हिंदी और English) व डार्क/लाइट थीम।

  महत्वपूर्ण सूचना: सभी शैक्षणिक, बस और शुल्क विवरण संबंधित विद्यालय द्वारा उपलब्ध कराए जाते हैं। शुल्क भुगतान केवल स्कूल के अधिकृत काउंटर पर ही मान्य है।
  ```

- **What's New (`v1.0` Initial Release):**
  `Initial release for parents: find your school with your school code, enter your child's one-time code, and view attendance, fees, exam results, homework diary, and notices in Hindi or English.` *([OWNER TO CONFIRM — Play Console / Play नीति पन्ने पर देखें])*

---

## 2. App Metadata & Play Console Categorization

> *([OWNER TO CONFIRM — Play Console / Play नीति पन्ने पर देखें] Confirm every selection in Play Console with your legal counsel)*

- **App / Game:** App | **Free / Paid:** Free
- **Category:** **Education** *(or Parenting — Education is standard for school companion portals)* `[OWNER TO CONFIRM — Play Console / Play नीति पन्ने पर देखें]`
- **Tags:** Education, School, Parent Portal *(max 5 allowed in Console)*
- **Content Rating (IARC):** Likely **Everyone / 3+ (PEGI 3 / ESRB E)** — educational/informational read-only utility, zero user-generated public chat or violence; banner/interstitial ads strictly capped at `MAX_AD_CONTENT_RATING_G` (`RequestConfiguration.MAX_AD_CONTENT_RATING_G` verified in `AdManager.kt:122`). Complete the IARC questionnaire accurately inside Play Console `[OWNER TO CONFIRM — Play Console / Play नीति पन्ने पर देखें]`.
- **Target Audience & Families Policy:**
  - Select **18 and over (Parents / Legal Guardians only)** `[OWNER TO CONFIRM — Play Console / Play नीति पन्ने पर देखें]`.
  - Do **NOT** enroll in Google Play's **Designed for Families** / children's category: this app is operated by adult parents/guardians (`Google Sign-In` via `CredentialManager` + optional biometric/PIN lock + AdMob G ads, `tagForChildDirectedTreatment = false` in `AdManager.kt:120`) and explicitly targets adult guardians. Make sure store screenshots/copy emphasize "for parents and guardians" rather than appealing directly to children `[OWNER TO CONFIRM — Play Console / Play नीति पन्ने पर देखें]`.
- **Ads Declaration:** **Yes, my app contains ads** (Google AdMob banners + post-task interstitials; gated by Google UMP consent SDK & Firebase Remote Config).
- **Government Apps / Financial Features:** Not a government app; does **not** accept online payments or financial transactions.

---

## 3. Data Safety Form Table (Audited Directly from Codebase)

> **Have lawyer/CA approve** all Play Console Data Safety answers against current Google SDK disclosures (Firebase Auth, Firestore, Remote Config, Crashlytics, App Check/Play Integrity, Credential Manager, Google Mobile Ads, UMP). `[OWNER TO CONFIRM — Play Console / Play नीति पन्ने पर देखें]`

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

## 5. Screenshots Checklist & Plan (Phone & Tablet)

Prepare clean, professional screenshots (9:16 portrait PNG/JPEG, `min 320px`, `max 3840px`; recommended `1080 × 1920 px`).
- **कड़े नियम:** किसी भी स्क्रीनशॉट में कोई असली स्कूल नाम/लोगो/कोड नहीं होना चाहिए। कोई असली बच्चे का नाम या असली फ़ोटो नहीं। किसी भी स्क्रीनशॉट में `Demo Mode` की पीली पट्टी, एरर बैनर, या डिबग बैज नहीं दिखना चाहिए।
- **काल्पनिक टेस्ट डेटा (Synthetic Demo Data):**
  - स्कूल नाम: `"आदर्श पब्लिक स्कूल"` (Hindi) / `"Model Public School"` (English)
  - छात्र नाम: `"आरव शर्मा"` (Class 5-A, Roll 12) और `"अनन्या शर्मा"` (Class 2-B, Roll 08)
  - रसीद नंबर: `"RCP-2026-001"` (भुगतान प्रकार: `"Bank Counter"`)
  - बस नंबर: `"DL-01-AB-1234"` (रूट: `"Sector 21 Main Gate"`)

### स्क्रीनशॉट योजना (8 Screens Plan):
1. **Screen 1 — Home / Dashboard (होम व छात्र सारांश):**
   - शीर्ष पर बच्चे का प्रोफ़ाइल कार्ड (`आरव शर्मा, कक्षा 5-A, आदर्श पब्लिक स्कूल`), 91% मासिक उपस्थिति की त्वरित झलक, बकाया शुल्क स्थिति, और आज के गृहकार्य का शॉर्टकट।
2. **Screen 2 — Attendance Calendar (उपस्थिति और मासिक कैलेंडर):**
   - दिसंबर 2026 का 30-दिन का रंग-कोडित कैलेंडर ग्रिड (हरा: उपस्थित, लाल: अनुपस्थित, पीला: अवकाश) और उपस्थिति प्रतिशत बार।
3. **Screen 3 — Fee Summary & Receipts (शुल्क सारांश व रसीदें):**
   - बकाया शुल्क कार्ड, अगली देय तिथि, किस्त समय-सारणी, और स्कूल काउंटर से जारी आधिकारिक रसीद की विवरण शीट (साफ़ नोट: "ऑनलाइन भुगतान नहीं लिया जाता")।
4. **Screen 4 — Exam Results (परीक्षा परिणाम व अंकतालिका):**
   - टर्म 1 परीक्षा परिणाम कार्ड (कुल अंक, प्रतिशत 89%, ग्रेड A), और विषयवार अंक (गणित, विज्ञान, हिंदी, अंग्रेज़ी) का मॉडल दृश्य।
5. **Screen 5 — Homework Diary & Notices (गृहकार्य डायरी व स्कूल सूचनाएँ):**
   - कक्षा 5 की डायरी प्रविष्टियाँ, आज व कल की देय तिथियाँ, और स्कूल द्वारा जारी पिन की गई आधिकारिक सूचनाएँ।
6. **Screen 6 — School Bus Route & Boarding (स्कूल बस रूट व बोर्डिंग स्थिति):**
   - बच्चे का निर्धारित स्टॉप (`Sector 21 Main Gate`), सुबह/शाम का समय (`07:30 AM / 02:15 PM`), और दैनिक बोर्डिंग स्थिति चिप (`बोर्डेड / WAITING`)।
7. **Screen 7 — Two-Step Child Link Flow (स्कूल कोड व पर्ची कोड से जोड़ना):**
   - दो आसान चरणों वाला कार्ड: पहले चरण में स्कूल कोड (`SCH01`) द्वारा विद्यालय की पुष्टि, और दूसरे चरण में 8-अक्षर का पर्ची कोड (`XXXX XXXX`) डालने का सुरक्षित दृश्य।
8. **Screen 8 — Profile, Theme & Security (डार्क मोड व ऐप सुरक्षा):**
   - डार्क थीम में प्रोफ़ाइल स्क्रीन, हिंदी/अंग्रेज़ी भाषा बदलने का टॉगल, और डिवाइस बायोमेट्रिक ऐप लॉक (फ़िंगरप्रिंट/फ़ेस लॉक) का विकल्प।

- **अतिरिक्त ग्राफ़िक्स:**
  - **Feature Graphic (`1024 × 500 px` PNG/JPEG):** स्वच्छ द्विभाषी शीर्षक `"School Parent — अभिभावकों के लिए स्कूल साथी ऐप"` बिना किसी एक स्कूल के ट्रेडमार्क के।
  - **Hi-res App Icon (`512 × 512 px` PNG):** आधिकारिक अडैप्टिव आइकन।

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
