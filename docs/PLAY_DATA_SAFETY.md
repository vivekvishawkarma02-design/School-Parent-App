# Play Console Data Safety Form Guide / डेटा सुरक्षा प्रपत्र मसौदा

> **Notice / सूचना:** यह एक मसौदा मार्गदर्शक है। सबमिट करने से पहले **वकील और Play Console Data Safety प्रश्नावली से पुष्टि करें**।  
> This is a draft declaration guide aligned with SDKs currently integrated in `School Parent`. Verify every answer in Google Play Console and with legal counsel prior to submission.

---

## 1. Overview / सारांश

| Question / प्रश्न | Recommended Answer / संभावित उत्तर | Notes / टिप्पणी |
|---|---|---|
| Does your app collect or share any of the required user data types? | **Yes** | Google Sign-In (Auth) + AdMob/UMP SDKs handle identifiers and diagnostics. |
| Is all of the user data collected by your app encrypted in transit? | **Yes** | Firebase Auth, Firestore, Remote Config, AdMob, and UMP use HTTPS/TLS. |
| Do you provide a way for users to request that their data be deleted? | **Yes** *(once live deletion endpoint/process is published)* | Publish web deletion link per `docs/ACCOUNT_DELETION.md`. |

---

## 2. Data Types Potentially Collected / एकत्र किए जाने वाले डेटा प्रकार

### A. Personal Info / व्यक्तिगत जानकारी
- **Name** (`displayName` from Google Sign-In)
  - Collected: Yes (when live Google Sign-In is active) | Shared: No | Purpose: **App functionality, Account management**
- **Email address** (Google Sign-In email)
  - Collected: Yes | Shared: No | Purpose: **App functionality, Account management**
- **User IDs** (Firebase Auth UID + linked school student/parent identifiers)
  - Collected: Yes | Shared: No | Purpose: **App functionality, Account management**

### B. App Activity / Info & Performance / Device IDs (AdMob & UMP SDK)
- **Device or other IDs** (Android Advertising ID / App Set ID via Google Mobile Ads SDK for Banner, Interstitial, and App Open startup ads, plus Google UMP)
  - Collected: Yes (only after UMP consent where required) | Shared: Yes (with Google AdMob for ads/measurement) | Purpose: **Advertising or marketing, Analytics, Fraud prevention & compliance**
- **Approximate location** (IP-derived region by AdMob / UMP)
  - Collected / Processed by AdMob/UMP SDK for regional ad consent (EEA vs non-EEA) and ad delivery.
- **Diagnostics & App Interactions** (Ad load/impression telemetry by Mobile Ads SDK + crash stack traces & diagnostics via Firebase Crashlytics in release builds)
  - Collected: Yes *(Crashlytics is OFF by default in debug builds; ON by default in release builds and users can opt out anytime via Profile → Share crash reports)* | Shared: No (processed by Firebase Crashlytics for stability only) | Purpose: **App functionality, Analytics (Crash Diagnostics)**
  - **Strict PII Exclusion:** Parent email, display name, phone number, child names, school names, and Firestore document contents are never sent to Crashlytics custom keys or logs; strings are scrubbed before recording non-fatal errors.

### C. Financial Info / भुगतान जानकारी
- **Online Payments:** **No** — यह ऐप ऑनलाइन फ़ीस भुगतान नहीं लेता (स्कूल के काउंटर पर भुगतान की सूचना केवल टेक्स्ट के रूप में दिखती है)।
- **School Academic & Transport Records (Read-Only):** हाज़िरी, फ़ीस रसीद सारांश, परीक्षा अंक, समय-सारणी (Timetable), स्कूल कैलेंडर, गृहकार्य/डायरी (अधिकतम 60 प्रविष्टियाँ), सूचनाएँ तथा (जब स्कूल द्वारा सक्षम हो) स्कूल बस मार्ग व बोर्डिंग स्थिति केवल पढ़ने (read-only) के रूप में दिखाई जाती हैं।
- **Homework Completion Ticks (Device-Only):** गृहकार्य के "हो गया" (Done) टिक और पढ़े गए डायरी IDs केवल अभिभावक के डिवाइस पर (Jetpack DataStore / SharedPreferences) सहेजे जाते हैं; वे कभी सर्वर या Firestore पर नहीं भेजे जाते।
- **Calendar & Sharing Permissions:** **None Requested** — "फ़ोन कैलेंडर में जोड़ें" सिस्टम `Intent.ACTION_INSERT` (`CalendarContract.Events`) और साझा करना `Intent.ACTION_SEND` का उपयोग करता है; ऐप `READ_CALENDAR`, `WRITE_CALENDAR`, या स्टोरेज अनुमतियाँ नहीं माँगता।
- **Parent Device Location:** **Not Collected** — ऐप `ACCESS_FINE_LOCATION` या `ACCESS_COARSE_LOCATION` अनुमति नहीं माँगता और अभिभावक के फ़ोन का GPS कभी एकत्र नहीं करता। स्कूल बस की स्थिति केवल स्कूल के सर्वर दस्तावेज़ से स्क्रीन पर प्रदर्शित होती है।

---

## 3. Compliance Notes / अनुपालन बिंदु

- जब `ads_enabled_parent = false` हो, रिलीज़ AdMob सीक्रेट्स खाली हों, या UMP `canRequestAds() == false` हो, ऐप कोई भी AdMob नेटवर्क अनुरोध नहीं भेजता।
- ऐप केवल बैनर, इंटरस्टिशियल और स्टार्टअप (App Open) विज्ञापन दिखाता है — कोई Rewarded या Native विज्ञापन नहीं है। `BusTrackingScreen` पर केवल निचला बैनर दिखता है (इंटरस्टिशियल/स्टार्टअप विज्ञापन बंद हैं)। सामग्री रेटिंग `G` तक सीमित है और `tagForChildDirectedTreatment = false` लागू है।
- जब अभिभावक **Profile → Share crash reports / क्रैश रिपोर्ट भेजें** बंद करते हैं, तो `setCrashlyticsCollectionEnabled(false)` तुरंत लागू होता है।
- वैकल्पिक **App Lock** पूरी तरह डिवाइस-आधारित (`BiometricPrompt` / स्क्रीन लॉक) है; कोई अलग PIN ऐप में सेव या सर्वर पर नहीं भेजा जाता।
- ऐप किसी तीसरे पक्ष को व्यक्तिगत डेटा नहीं बेचता (Data is not sold).
- **अंतिम पुष्टि (have lawyer/CA approve):** Play Console में शामिल सभी SDKs (Firebase Auth, Cloud Firestore, Firebase Remote Config, Firebase Crashlytics, Google Mobile Ads, Google UMP) के ताज़ा SDK Data Safety disclosures के साथ मिलान करके **वकील/CA और Play Console से पुष्टि करें**।
