# Play Store Data & Account Deletion Disclosure / खाता व डेटा हटाने का वेब पेज

> **Important Legal Notice:** Every legal, privacy, and policy statement in this document is a draft template prepared from the codebase — **have lawyer/CA approve** before publishing on your website or submitting to Google Play Console.

---

## 1. Two Compliant Deletion Paths (In-App + Web)

1. **In-App Deletion Flow (Implemented in `School Parent`):**
   - Path: **Profile & Settings → Account & Legal → Delete Account & Data** (`LegalAndDeletionScreens.kt` + `AccountDeletionCoordinator.kt`).
   - Behaviour:
     - Requires confirmation checkbox + explicit confirmation dialog.
     - First removes the user's `uid` (`FieldValue.arrayRemove`) from `guardianUids` on every linked `organisations/{orgId}/childSummaries/{childKey}` document via `ParentLinkCodeRepository.unlinkSelfFromChildSummary`.
     - If unlinking fails or device is offline, deletion stops cleanly and keeps the Google/Firebase Auth login intact so the guardian can retry without becoming orphaned.
     - Deletes the Firebase Authentication user (`FirebaseUser::delete`), automatically prompting Google Sign-In re-authentication (`AuthManager.reauthenticateWithGoogle`) if Firebase returns `FirebaseAuthRecentLoginRequiredException`.
     - Clears local device storage (`PreferencesRepository.clearAllPreferences()`, `NoticeUnreadStore.clearAll()`, selected child path, and signs out cleanly).

2. **Public Web Deletion URL (Required by Google Play App Content):**
   - Publish the bilingual copy below on a public HTTPS page such as `https://<your-domain>/school-parent/delete-account` and paste that exact URL into **Google Play Console → App Content → Account Deletion** *(have lawyer/CA approve)*.
   - **Note on External Privacy / Terms Links Inside the App:** Profile/Settings hides external Privacy Policy and Terms rows whenever URLs are blank (no fake URL or `"Not available"` dead row is shown), while **Delete Account & Data (`delete_account_button`)** always stays visible. Once your website pages go live, fill:
     - **GitHub Repository Variables (compile-time `BuildConfig`)** or `-P` Gradle properties: `PRIVACY_POLICY_URL`, `TERMS_URL` (and `SUPPORT_EMAIL`), read in `app/build.gradle.kts` (`release-aab.yml`).
     - **Firebase Remote Config (live runtime override)**: `privacy_policy_url`, `terms_url` (and `support_email`), read in `app/src/main/java/com/example/parent/data/ParentFeatureFlags.kt`. Both external rows appear automatically once valid `https://` URLs are present.

---

## 2. Ready-to-Publish Web Page Copy (English + Hindi)

### School Parent (`com.vivek.schoolparent`) — Account & Data Deletion

**How to delete your School Parent account inside the app:**
1. Open **School Parent** on your Android phone and sign in with your Google account.
2. Tap the **Profile & Settings** icon at the top right.
3. Scroll to **Account & Legal → Delete Account & Data**.
4. Review what gets removed, check the confirmation box, tap **Delete Account & Linked Data**, and confirm. If prompted for security, verify your Google Sign-In.

**How to request account deletion without using the app:**
- Send an email from your registered Google account email address to **`[INSERT_SUPPORT_EMAIL]`** with the subject **`Delete School Parent Account`** *(have lawyer/CA approve timeline & verification method)*.
- Alternatively, submit your registered Google email via our support request form *(if hosted)*.
- Verified web/email deletion requests are processed within **`[INSERT_SLA_DAYS, e.g., 7–14 business days]`** *(have lawyer/CA approve)*.

**What data is deleted:**
- Your **Google/Firebase sign-in account** for School Parent (UID, name, email).
- Your **guardian access link (`guardianUids`)** on any linked child summary profiles in School Parent, immediately revoking app read access.
- All **local device data** stored by School Parent (theme/language preferences, App Lock setting, notice unread markers, cached summary state) when using in-app deletion.

**What data is NOT deleted & why (School-Owned Academic Records):**
- Underlying student enrollment, attendance registers, fee ledger/receipts, exam marks, notices, and homework records are maintained by the respective **school organization**, not by School Parent. Deleting your parent app login revokes your app access without erasing official school records.
- Guardians wishing to update or remove official student records maintained by a school must contact their school office directly *(have lawyer/CA approve retention wording)*.

---

### हिंदी संस्करण (Hindi Copy for Public Web Page)

**ऐप के अंदर खाता हटाने की प्रक्रिया:**
1. अपने फ़ोन में **School Parent** ऐप खोलें और अपने Google खाते से साइन-इन करें।
2. ऊपर दाईं ओर **प्रोफ़ाइल और सेटिंग्स** खोलें।
3. **खाता और कानूनी जानकारी → अकाउंट और डेटा हटाएँ** पर जाएँ।
4. हटाई जाने वाली जानकारी पढ़ें, पुष्टि बॉक्स चुनें, **खाता और लिंक डेटा हटाएँ** दबाएँ और पुष्टि करें। सुरक्षा सत्यापन माँगने पर Google से पुनः साइन-इन करें।

**बिना ऐप खोले खाता हटाने का अनुरोध कैसे करें:**
- अपने पंजीकृत Google ईमेल पते से **`[INSERT_SUPPORT_EMAIL]`** पर **`Delete School Parent Account`** विषय के साथ ईमेल भेजें *(वकील/CA से सत्यापन व समय-सीमा की पुष्टि कराएँ)*।
- सत्यापित अनुरोध **`[INSERT_SLA_DAYS, जैसे 7–14 कार्यदिवस]`** के भीतर संसाधित किया जाएगा *(वकील/CA से पुष्टि कराएँ)*।

**क्या हटाया जाता है बनाम क्या नहीं हटाया जाता:**
- **हटाया जाने वाला डेटा:** आपका School Parent Google/Firebase लॉगिन खाता (UID, नाम, ईमेल), जुड़े बच्चों से आपका अभिभावक लिंक (`guardianUids`) और फ़ोन की स्थानीय सेटिंग्स/कैश।
- **नहीं हटाया जाने वाला डेटा:** छात्र की हाज़िरी, फ़ीस रसीद, परीक्षा अंक और विद्यालय रिकॉर्ड संबंधित **स्कूल** की संपत्ति व प्रशासनिक रिकॉर्ड हैं; ऐप खाता हटाने से स्कूल के मूल रिकॉर्ड नहीं मिटते। स्कूल रिकॉर्ड में बदलाव के लिए कृपया सीधे अपने विद्यालय कार्यालय से संपर्क करें *(वकील/CA से अंतिम भाषा स्वीकृत कराएँ)*।
