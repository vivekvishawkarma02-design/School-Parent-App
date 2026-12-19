# Privacy Policy & Terms of Service (Draft) / गोपनीयता नीति और नियम (मसौदा)

> **DISCLAIMER / अस्वीकरण:** यह दस्तावेज़ केवल **प्रारंभिक मसौदा (DRAFT)** है। इसे Google Play Store पर प्रकाशित करने या सार्वजनिक वेबसाइट पर अपलोड करने से पहले **योग्य वकील (Legal Counsel) और Play Console नीतियों से अवश्य जाँच/पुष्टि करें**।  
> **App Scope:** `School Parent` (`com.vivek.schoolparent`) एक सार्वभौमिक (Universal) अभिभावक ऐप है और किसी एक विशेष विद्यालय से जुड़ा नहीं है।

---

## PART A — Privacy Policy (Draft) / गोपनीयता नीति (मसौदा)

**Effective Date / प्रभावी तिथि:** [INSERT DATE BEFORE PUBLISH]  
**Developer / Contact Email:** `[DEVELOPER_SUPPORT_EMAIL]`

### 1. Overview / परिचय
School Parent अभिभावकों (Parents/Guardians) के लिए बनाया गया एक companion ऐप है, जिसके माध्यम से वे अपने संबंधित विद्यालय द्वारा साझा की गई छात्र उपस्थिति, फ़ीस सारांश, परीक्षा परिणाम, सूचनाएँ और डायरी विवरण देख सकते हैं। यह ऐप **18+ आयु के अभिभावकों** के उपयोग के लिए है, न कि छोटे बच्चों के लिए।

### 2. Information We Collect & Read / जानकारी का संग्रह और पठन
- **Google Account Info:** Google Sign-In (Firebase Authentication) के माध्यम से अभिभावक का नाम, ईमेल और प्रमाणीकरण ID (UID)।
- **School-Shared Records & Bus Status (Read-Only, have lawyer/CA approve):** जब लाइव डेटा जुड़ा हो, तब ऐप संबंधित स्कूल द्वारा साझा की गई छात्र जानकारी तथा (यदि विद्यालय द्वारा सक्षम हो) स्कूल बस मार्ग व बोर्डिंग स्थिति केवल पढ़ने (Read-Only) के रूप में प्रदर्शित करता है। ऐप अभिभावक के फ़ोन का GPS/स्थान कभी एकत्र नहीं करता, और ड्राइवर की पहचान या ट्रिप ID जैसी आंतरिक जानकारी पार्सर स्तर पर ही हटा दी जाती है।
- **Local Preferences & App Lock:** चुनी हुई भाषा (हिंदी/English), थीम (System/Light/Dark), अंतिम चयनित बच्चा/टैब और वैकल्पिक ऐप लॉक सेटिंग्स डिवाइस के DataStore में सेव रहती हैं। वैकल्पिक **App Lock** आपके फ़ोन के बिल्ट-इन बायोमेट्रिक/स्क्रीन लॉक (`BiometricPrompt`) का उपयोग करता है — ऐप कोई PIN या बायोमेट्रिक डेटा संग्रहीत नहीं करता।
- **Crash & Stability Reports (Firebase Crashlytics — वकील/CA से पुष्टि):** रिलीज़ बिल्ड में ऐप क्रैश और गैर-घातक तकनीकी त्रुटियों के लिए **Firebase Crashlytics** का उपयोग किया जाता है। यह स्वतः क्रैश स्टैक ट्रेस, डिवाइस जानकारी (जैसे डिवाइस मॉडल, Android संस्करण, ऐप संस्करण), और क्रैश समूहन के लिए Crashlytics इंस्टॉलेशन पहचानकर्ता (installation identifier) एकत्र करता है। कस्टम कुंजियों (`appVersion`, `screen`, `dataSourceType`, `language`, `theme`, `lockEnabled`) में अभिभावक का नाम, ईमेल, फ़ोन नंबर, छात्र का नाम, स्कूल का नाम या बस के निर्देशांक शामिल नहीं किए जाते, और गैर-घातक संदेशों को रिकॉर्ड करने से पहले मास्क किया जाता है। आप **Profile → क्रैश रिपोर्ट भेजें / Share crash reports** से इसे कभी भी बंद कर सकते हैं।
  - *(English draft — वकील/CA से पुष्टि)* In release builds, Firebase Crashlytics automatically collects crash stack traces, device information (such as device model, OS version, and app version), and a Crashlytics installation identifier, along with non-PII stability keys (`appVersion`, `screen`, `dataSourceType`, `language`, `theme`, `lockEnabled`). Custom keys and scrubbed non-fatal logs omit parent emails, names, phone numbers, child records, bus coordinates, and school names. Parents can turn crash reporting off anytime in **Profile → Share crash reports**.
- **Local Masked Error Log & User-Initiated Problem Report (वकील/CA से पुष्टि):**
  - ऐप समस्या की जाँच में सहायता के लिए केवल अभिभावक के डिवाइस की निजी स्टोरेज (`MODE_PRIVATE`) में अधिकतम **20 मास्क की गई त्रुटि प्रविष्टियाँ** (समय, त्रुटि कोड, क्षेत्र टैग और अधिकतम 120 अक्षरों का एक-पंक्ति संकेत; कोई स्टैक ट्रेस, नाम, फ़ोन, ईमेल, फ़ीस या लिंक टोकन नहीं) सहेजता है। यह लॉग साइन-आउट, खाता विलोपन, या रिपोर्ट शीट में **डायग्नोस्टिक्स साफ़ करें** दबाने पर हट जाता है।
  - **समस्या बताओ (Report a problem)** पूरी तरह उपयोगकर्ता द्वारा शुरू की जाने वाली सुविधा है (Profile → Help या Link Check से)। ऐप अपनी ओर से कोई नेटवर्क कॉल या स्वचालित अपलोड नहीं करता; अभिभावक पूरी रिपोर्ट का प्रीव्यू देखकर स्वयं चुनते हैं कि उसे कॉपी करना है या अपने ईमेल/शेयर ऐप से भेजना है।
  - *(English draft — वकील/CA से पुष्टि)* To help troubleshoot issues, the app stores up to 20 masked error entries (timestamp, error code, area tag, and a single-line hint up to 120 characters; no stack traces or raw messages) in private on-device storage only. It is cleared on sign-out, account deletion, or when the user taps **Clear diagnostics**. The **Report a problem** flow is strictly user-initiated; the app makes no network request of its own, and the previewed text is shared only if the user chooses to copy it or send it through an email (`mailto:`) or Android share app.
- **Advertising & Consent Data (have lawyer/CA approve):** ऐप में Google AdMob बैनर, कार्य-पूर्ण होने पर सीमित इंटरस्टिशियल (न्यूनतम 10 मिनट अंतराल) और ऐप खुलने पर स्टार्टअप विज्ञापन (न्यूनतम 30 मिनट अंतराल) दिखाए जाते हैं। इस ऐप में कोई Rewarded या Native विज्ञापन नहीं है। लागू क्षेत्रों (जैसे EEA/UK) में Google User Messaging Platform (UMP) के माध्यम से विज्ञापन सहमति ली जाती है; बिना अनुमति विज्ञापन अनुरोध नहीं भेजे जाते और जहाँ आवश्यक हो वहाँ Profile → Legal → **Ad privacy options** उपलब्ध रहता है। डिवाइस पर विज्ञापन कूलडाउन समय (timestamp) स्थानीय DataStore में सेव रहते हैं।
  - *(English draft — have lawyer/CA approve)* School Parent displays Google AdMob banner ads, frequency-capped transition interstitials, and startup (app-open) ads uniformly for all schools (no rewarded or native ads). Regional consent is requested via Google UMP before any ad request, and device Advertising ID / non-personalized ad preferences are processed strictly according to user consent.

### 3. How Data Is Used / डेटा का उपयोग
- अभिभावक की पहचान सत्यापित करके सही छात्र रिकॉर्ड दिखाना।
- ऑफ़लाइन स्थिति में डेटा सुरक्षा बनाए रखने के लिए नेटवर्क जाँच करना।
- बिना व्यक्तिगत जानकारी साझा किए ऐप क्रैश पहचानकर स्थिरता सुधारना।
- सीमित, अभिभावक-अनुकूल (`G` तक सीमित सामग्री रेटिंग, `tagForChildDirectedTreatment = false`) विज्ञापन दिखाना।
- हम उपयोगकर्ताओं का व्यक्तिगत डेटा किसी तृतीय पक्ष को **नहीं बेचते**। (have lawyer/CA approve before publishing)

### 4. Data Security & Deletion / डेटा सुरक्षा और विलोपन
- सभी नेटवर्क संचार HTTPS/TLS के माध्यम से एन्क्रिप्टेड होते हैं।
- अभिभावक **Profile → Account & Legal → Request Account / Data Deletion** या सार्वजनिक deletion URL (`docs/ACCOUNT_DELETION.md`) के माध्यम से अपना ऐप खाता हटाने का अनुरोध कर सकते हैं।

---

## PART B — Terms & Conditions (Draft) / नियम और शर्तें (मसौदा)

1. **Universal Read-Only Companion:** School Parent किसी भी विद्यालय का प्रशासनिक स्वामी नहीं है। ऐप में प्रदर्शित हाज़िरी, अंक, सूचनाएँ या फ़ीस विवरण संबंधित विद्यालय के रिकॉर्ड पर आधारित होते हैं।
2. **Data Accuracy:** किसी भी शैक्षणिक या फ़ीस विसंगति के लिए अभिभावक सीधे अपने संबंधित विद्यालय कार्यालय से संपर्क करें।
3. **No In-App Fee Collection:** यह ऐप ऑनलाइन फ़ीस भुगतान स्वीकार या प्रोसेस नहीं करता। शुल्क भुगतान केवल विद्यालय द्वारा अधिकृत काउंटर/माध्यम से ही मान्य होगा।
4. **Acceptable Use:** अभिभावक केवल अपने वैध और अधिकृत Google खाते से ही ऐप का उपयोग करेंगे।
5. **Changes & Legal Review:** सेवा शर्तों को समय-समय पर अद्यतन किया जा सकता है। अंतिम प्रकाशित संस्करण के लिए **वकील से पुष्टि करें**।
