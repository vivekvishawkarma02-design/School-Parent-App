# School Parent

**School Parent** एक सार्वभौमिक (universal) Android अभिभावक साथी ऐप है, जिसे किसी भी विद्यालय के माता-पिता के लिए डिज़ाइन किया गया है। यह मुख्य School Report Card ऐप से बिल्कुल अलग प्रोजेक्ट है और अभी **P0 Shell** के रूप में डेमो डेटा पर चलता है।

## मुख्य विशेषताएँ (P0 Shell)

- **Splash और Google Sign-In**: Firebase Auth + Credential Manager Google साइन-इन सपोर्ट। यदि `google-services.json` या Web Client ID सेट नहीं है, तो ऐप क्रैश नहीं होता बल्कि स्पष्ट सूचना देता है और `debug` बिल्ड में **"डेमो में जाओ"** विकल्प दिखाता है।
- **Home**: मल्टी-चाइल्ड स्विचर (chips) और Liquid Glass सारांश कार्ड्स — आज की हाज़िरी, बकाया फ़ीस, ताज़ा सूचना और अगला एग्जाम/PTM।
- **Attendance**: मासिक कैलेंडर दृश्य (`P`, `A`, `L`, `H` अक्षर + रंग दोनों के साथ) और कुल उपस्थिति प्रतिशत।
- **Fees**: बकाया राशि, भुगतान इतिहास व रसीद सूची (केवल देखने के लिए; स्कूल कार्यालय पर भुगतान की स्पष्ट सूचना — कोई ऑनलाइन पेमेंट गेटवे नहीं)।
- **Results**: परीक्षा-वार अंक तालिका कार्ड और विस्तृत रिपोर्ट कार्ड।
- **Notices & Diary**: सूचनाएँ व गृहकार्य/डायरी सूची और समर्पित विवरण स्क्रीन।
- **Profile / Settings**: जुड़े बच्चों की सूची (`Demo` बैज सहित), भाषा स्विच (हिंदी / English), थीम (System / Light / Dark), साइन आउट, अकाउंट/डेटा मिटाने का अनुरोध (placeholder), और गोपनीयता नीति / नियम लिंक (placeholder)।
- **Online-Only नियम**: `ConnectivityManager` निगरानी — इंटरनेट बंद होने पर नॉन-डिस्मिसिबल **"इंटरनेट जोड़ें"** संवाद दिखता है और इंटरनेट आते ही स्वतः हट जाता है।
- **AdsController**: सभी AdMob नियम अलग `AdsController` में सीमित हैं (केवल Google Test IDs; बॉटम बैनर हर 60 सेकंड में रिफ्रेश; इंटरस्टिशियल केवल कार्य पूर्ण होने पर और न्यूनतम 5 मिनट के अंतर से)।

---

## Firebase सेटअप और Package Name

1. Firebase Console में अपने प्रोजेक्ट (या इस ऐप के प्रोजेक्ट) में Android App जोड़ें:
   - **Android Package Name (`applicationId`)**: `com.vivek.schoolparent`
   - **App Nickname**: `School Parent`
2. Firebase Console → **Project Settings → General → Your Apps** से `google-services.json` डाउनलोड करें।
3. लोकल डेवलपमेंट के लिए इसे `app/google-services.json` पर रखें (यह फ़ाइल `.gitignore` में है और GitHub पर कमिट नहीं होती)।
4. Google Sign-In के लिए **Authentication → Sign-in method → Google** चालू करें और उसका **Web Client ID** `.env` (या AI Studio Secrets) में `GOOGLE_WEB_CLIENT_ID` के रूप में दें।

> **महत्वपूर्ण — Firestore Rules इस रिपॉजिटरी में नहीं हैं:**  
> इस रिपॉजिटरी में `firestore.rules`, `firebase.json` या Firebase rules deploy workflow **नहीं** बनाया जाता है और न ही बदला जाता है। सभी Firestore security rules मुख्य **School Report Card** रिपॉजिटरी में ही प्रबंधित होती हैं।

---

## GitHub Secrets और Debug Keystore

`.github/workflows/build-apk.yml` प्रत्येक `push` पर Debug APK बनाता है और टेस्ट चलाता है।

| Secret / File | उपयोग | आवश्यक? |
|---|---|---|
| `GOOGLE_SERVICES_JSON` | `app/google-services.json` की पूरी JSON सामग्री। यदि सेट नहीं है, तो भी बिल्ड बिना `google-services` प्लगइन के सफलतापूर्वक चलता है। | वैकल्पिक (Firebase टेस्ट के लिए अनुशंसित) |
| `DEBUG_KEYSTORE_BASE64` | `debug.keystore` की base64 एन्कोडेड सामग्री (रिपॉजिटरी रूट में `debug.keystore` के रूप में डिकोड होती है)। | वैकल्पिक (न होने पर रिपॉजिटरी की `debug.keystore.base64` या फ़ॉलबैक कीस्टोर उपयोग होता है) |

### `debug.keystore.base64` कहाँ रखें?
- रिपॉजिटरी के **रूट फ़ोल्डर** (`./debug.keystore.base64`) में पहले से मौजूद पैटर्न के अनुसार रखा जाता है (या GitHub repository secret `DEBUG_KEYSTORE_BASE64` में सेव करें)। बिल्ड के समय इसे `./debug.keystore` में डिकोड किया जाता है, जिसे `app/build.gradle.kts` का `debugConfig` उपयोग करता है।

---

## बिल्ड और टेस्ट कमांड

```bash
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
```
