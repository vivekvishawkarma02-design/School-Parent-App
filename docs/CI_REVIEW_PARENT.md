# CI Workflows Review — School Parent (`com.vivek.schoolparent`)

> यह दस्तावेज़ तीनों GitHub Actions workflows का वर्तमान सारांश, पढ़े जाने वाले secret/variable नाम (बिना किसी मान के), और पहली बार `release-aab.yml` चलाने के लिए मालिक (owner) के लिए गाइड है। यह repository **public** है — यहाँ कोई असली ईमेल, org code, invite code, SHA fingerprint, keystore, base64 या password न लिखें।

---

## 1. तीनों Workflows का सारांश

| Workflow फ़ाइल | Triggers | Permissions | क्या करता है | पढ़े जाने वाले Secrets / Vars (केवल नाम) |
|---|---|---|---|---|
| `.github/workflows/build-apk.yml` | `push`, `workflow_dispatch` | `contents: write` | JDK 21 और Gradle सेटअप करता है, वैकल्पिक रूप से `app/google-services.json` लिखता है, debug keystore तैयार करता है, `Build Debug APK` (`./gradlew :app:assembleDebug --no-daemon`) चलाकर `school-parent-debug-apk` artifact अपलोड करता है, फिर `Run unit tests` (`./gradlew :app:testDebugUnitTest --no-daemon`) चलाता है, `Show failing unit tests` (`if: always()`) और `Upload unit test reports` (`if: always()`) चलाता है, और अंत में `Publish APK to GitHub Release` चलाता है। | Secrets: `GOOGLE_SERVICES_JSON` (optional), `DEBUG_KEYSTORE_BASE64` (optional), `GITHUB_TOKEN` (built-in) |
| `.github/workflows/release-aab.yml` | `workflow_dispatch` (`version_code`, `version_name`) | `contents: read` | `concurrency` (`release-aab-${{ github.ref }}`, `cancel-in-progress: false`) के साथ चलता है। Inputs (`version_code` positive int, `version_name` semver) और required secrets जाँचता है, AdMob test prefix रोकता है और खाली AdMob secrets पर `::warning::` देता है, `app/google-services.json` लिखकर package `com.vivek.schoolparent` सत्यापित करता है (`WROTE_GOOGLE_SERVICES_JSON=true`), keystore और `.env` तैयार करता है, `./gradlew :app:testDebugUnitTest :app:bundleRelease --no-daemon` चलाता है, `jarsigner -verify` से `"jar verified."` जाँचता है, `mapping.txt` का आकार व 200 MiB से ऊपर होने पर `::warning::` दिखाता है, `app-release.aab` व `mapping.txt` artifact अपलोड करता है, और `if: always()` में keystore/`.env` तथा केवल लिखी हुई होने पर `app/google-services.json` हटाता है। | Secrets: `UPLOAD_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`, `GOOGLE_SERVICES_JSON`, `KEY_ALIAS` (optional, default `'upload'`), `GOOGLE_WEB_CLIENT_ID` (optional), `ADMOB_APP_ID_PARENT` (fallback `ADMOB_APP_ID`), `ADMOB_BANNER_PARENT` (fallback `ADMOB_BANNER_ID`), `ADMOB_INTERSTITIAL_PARENT` (fallback `ADMOB_INTERSTITIAL_ID`), `ADMOB_APPOPEN_PARENT` (optional)। Vars: `PRIVACY_POLICY_URL`, `TERMS_URL`, `SUPPORT_EMAIL`। |
| `.github/workflows/create-upload-keystore.yml` | `workflow_dispatch` (`key_alias`, `validity_days`, `dname`) | `contents: read` | JDK 21 सेटअप करके `STORE_PASSWORD` और `KEY_PASSWORD` की जाँच व `::add-mask::` करता है, `$RUNNER_TEMP` में नया PKCS12 upload keystore बनाता है, `keytool -list -v` से केवल `SHA1` और `SHA256` पंक्तियाँ निकालता है, Step Summary में SHA-1/SHA-256 और base64 लिखता है (कॉपी करने के बाद workflow run हटाने की चेतावनी के साथ), और `if: always()` में अस्थायी keystore फ़ाइल हटा देता है। | Secrets: `STORE_PASSWORD`, `KEY_PASSWORD` |

---

## 2. `build-apk.yml` के बारे में महत्वपूर्ण नोट (मालिक के निर्णय हेतु)

- `"Publish APK to GitHub Release"` step unit tests के **बाद** है और उस पर `if: always()` **नहीं** है।
- इसका मतलब: **अगर कोई unit test फ़ेल हुआ तो GitHub Release नहीं बनेगा**, लेकिन **Debug APK फिर भी GitHub Actions के Artifact (`school-parent-debug-apk`) में मौजूद रहेगा** (क्योंकि APK build और artifact upload tests से पहले होते हैं)।
- यह व्यवहार इस समीक्षा में **बदला नहीं गया** है — मालिक तय करें कि फ़ेल टेस्ट पर release रोकना ही सही है या नहीं।

## 3. `release-aab.yml` से जुड़े तकनीकी नोट्स

- **Crashlytics upload:** `release-aab.yml` में अलग से कोई Crashlytics upload step नहीं है। `app/build.gradle.kts` में `com.google.firebase.crashlytics` Gradle plugin लगा है, जो `app/google-services.json` मौजूद होने पर `:app:bundleRelease` के दौरान अपने-आप चलता है।
- **`keytool` आउटपुट:** `release-aab.yml` के अंदर `keytool -list -v` कहीं नहीं चलता, इसलिए पूरा keytool आउटपुट log या summary में छपने का जोखिम नहीं है।
- **`jarsigner -verify`:** Self-signed upload key के कारण `jarsigner` की चेतावनी सामान्य है; जाँच केवल यह पक्का करती है कि आउटपुट में `"jar verified."` मौजूद है।
- **`version_name` input default:** Input का default अभी `'1.0'` रखा गया है (trigger परिभाषा बदली नहीं गई), जबकि validation step strict semver regex (`^[0-9]+\.[0-9]+\.[0-9]+([+-][0-9A-Za-z.-]+)?$`) जाँचता है। इसलिए workflow चलाते समय `1.0.0` जैसा 3-भाग वाला semver भरें।

---

## 4. `release-aab.yml` चलाने से पहले मालिक की चेकलिस्ट

### आवश्यक GitHub Secrets (केवल नाम — मान कभी repo में न डालें)
- **अनिवार्य (इनके बिना workflow फ़ेल होगा):**
  - `UPLOAD_KEYSTORE_BASE64`
  - `STORE_PASSWORD`
  - `KEY_PASSWORD`
  - `GOOGLE_SERVICES_JSON`
- **वैकल्पिक (जरूरत के अनुसार; AdMob खाली हों तो `::warning::` आएगी और विज्ञापन बंद रहेंगे):**
  - `KEY_ALIAS` (खाली होने पर `'upload'` माना जाता है)
  - `GOOGLE_WEB_CLIENT_ID`
  - `ADMOB_APP_ID_PARENT` (या fallback `ADMOB_APP_ID`)
  - `ADMOB_BANNER_PARENT` (या fallback `ADMOB_BANNER_ID`)
  - `ADMOB_INTERSTITIAL_PARENT` (या fallback `ADMOB_INTERSTITIAL_ID`)
  - `ADMOB_APPOPEN_PARENT`
- **वैकल्पिक GitHub Repository Variables (hosted पन्ने लाइव होने पर):**
  - `PRIVACY_POLICY_URL`
  - `TERMS_URL`
  - `SUPPORT_EMAIL`

### पहली बार `Release Signed AAB` कैसे चलाएँ
1. अगर पहले से Play upload keystore नहीं है, तो पहले **GitHub → Actions → `Create Play Upload Keystore`** चलाएँ (`STORE_PASSWORD` व `KEY_PASSWORD` पहले से सेट हों), Summary से `UPLOAD_KEYSTORE_BASE64` सेव करें, SHA-1/SHA-256 को Firebase Console (`com.vivek.schoolparent`) में जोड़ें, और वह workflow run हटा दें।
2. ऊपर दिए गए अनिवार्य secrets को **Settings → Secrets and variables → Actions** में जोड़ें।
3. **GitHub → Actions → `Release Signed AAB` → Run workflow (`workflow_dispatch`)** खोलें और `main` branch चुनें।
4. Inputs भरें:
   - `version_code`: धनात्मक पूर्णांक (जैसे पहली बार `1`, और हर अगली Play Store upload पर बढ़ाएँ — `2`, `3`, …)।
   - `version_name`: strict semver फ़ॉर्मैट (जैसे `1.0.0`, न कि `1.0`)।
5. Workflow पूरा होने पर **Artifacts → `school-parent-release-<version_name>-<version_code>`** से `app-release.aab` और `mapping.txt` डाउनलोड करके Play Console पर अपलोड करें।
