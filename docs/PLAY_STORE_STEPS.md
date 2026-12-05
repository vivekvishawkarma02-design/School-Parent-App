# School Parent — Google Play Store Publishing Steps (Bilingual Guide)

> **Important / महत्वपूर्ण:** यह दस्तावेज़ मार्गदर्शक चेकलिस्ट है। अंतिम सेटिंग्स और नीतियाँ **Play Console और वकील से पुष्टि करें**।  
> This guide is an operational checklist for publishing `com.vivek.schoolparent`. Confirm every Console declaration with Play Console guidance and legal review.

---

## 1. GitHub Upload Keystore & Signing Setup / अपलोड कीस्टोर सेटअप

1. **GitHub Secrets जोड़ें / Add Password Secrets First:**
   - GitHub Repo → **Settings → Secrets and variables → Actions → New repository secret**:
     - `STORE_PASSWORD` (कम से कम 6 अक्षर / min 6 chars, मजबूत पासवर्ड रखें)
     - `KEY_PASSWORD` (मजबूत पासवर्ड रखें)
2. **One-time Keystore Workflow चलाएँ / Run One-time Keystore Workflow:**
   - **Actions → Create Play Upload Keystore → Run workflow** (`key_alias: upload`, `validity_days: 10000`).
   - Job Summary से:
     - `UPLOAD_KEYSTORE_BASE64` कॉपी करके GitHub Secret `UPLOAD_KEYSTORE_BASE64` में सेव करें।
     - **SHA-1** और **SHA-256** फिंगरप्रिंट कॉपी करें और **Firebase Console → Project Settings → Android App (`com.vivek.schoolparent`)** में जोड़ें।
   - सुरक्षा के लिए इस Workflow Run के लॉग/रन को डिलीट कर दें।
3. **अन्य आवश्यक GitHub Secrets जोड़ें / Add Remaining Production Secrets:**
   - `GOOGLE_SERVICES_JSON`: Firebase Console से डाउनलोड की गई `google-services.json` सामग्री (package: `com.vivek.schoolparent`)।
   - `GOOGLE_WEB_CLIENT_ID`: Firebase Authentication → Google Sign-In → Web SDK configuration से Web Client ID।
   - `ADMOB_APP_ID`: AdMob Console से असली App ID (`ca-app-pub-3940256099942544...` टेस्ट ID **नहीं**).
   - `ADMOB_BANNER_ID`: असली AdMob Banner Unit ID।
   - `ADMOB_INTERSTITIAL_ID`: असली AdMob Interstitial Unit ID।

---

## 2. Release AAB और R8 Mapping बनाना / Build Signed AAB + Mapping

1. **GitHub → Actions → Release Signed AAB → Run workflow** चुनें।
2. `version_code` (उदा. `1`, हर अपलोड पर बढ़ाएँ) और `version_name` (उदा. `1.0.0`) दर्ज करें।
3. Workflow स्वतः जाँच करेगा:
   - यूनिट टेस्ट पास हों (`:app:testDebugUnitTest`)
   - कोई भी Google Sample/Test AdMob ID इस्तेमाल न हो
   - `google-services.json` में `com.vivek.schoolparent` मौजूद हो
   - R8 shrink (`minifyEnabled = true`, `shrinkResources = true`) सक्रिय हो
4. Artifact (`school-parent-release-<version_name>-<version_code>`) डाउनलोड करें — इसमें मिलेगा:
   - `app-release.aab`
   - `mapping.txt` (Play Console Deobfuscation फ़ाइल)

---

## 3. Google Play Console Setup / प्ले कंसोल चरण

1. **Create App:**
   - App name: `School Parent`
   - Default language: Hindi (`hi-IN`) + English (`en-US` / `en-IN`)
   - App or Game: **App** | Free or Paid: **Free** (Ads: **Yes, contains ads**)
2. **Play App Signing:**
   - पहली बार Release अपलोड करते समय Google Play App Signing स्वीकार करें।
   - Play Console से मिलने वाले **App Signing Certificate SHA-1 / SHA-256** को भी **Firebase Console** में ज़रूर जोड़ें (ताकि Play Store से डाउनलोड होने पर Google Sign-In चले)।
3. **Policy & Declarations (वकील / Play Console से पुष्टि करें):**
   - **Privacy Policy URL:** सार्वजनिक HTTPS लिंक (देखें `docs/PRIVACY_AND_TERMS_DRAFT.md`).
   - **Data Safety:** `docs/PLAY_DATA_SAFETY.md` के अनुसार भरें।
   - **Account Deletion URL:** `docs/ACCOUNT_DELETION.md` के अनुसार पब्लिक वेब लिंक और इन-ऐप मार्ग।
   - **Target Audience & Content:** **18+ / Parents Only (Not directed to children)** — ऐप अभिभावकों के लिए है, बच्चों के लिए Families Policy में न डालें जब तक स्कूल/लीगल सलाह न हो (Play Console में स्पष्ट पुष्टि करें)।
   - **App Access:** Reviewers के लिए Demo/Reviewer Google खाते या निर्देश स्पष्ट लिखें।
   - **Ads Declaration:** "Yes, my app contains ads" + UMP GDPR/EEA फॉर्म AdMob Console में प्रकाशित करें।
4. **Closed Testing → Production:**
   - व्यक्तिगत Play Developer खातों के लिए पहले Closed Testing (आवश्यक टेस्टर्स और दिनों के अनुसार) पूरा करें, फिर **Production** में `app-release.aab` और `mapping.txt` अपलोड करें।
