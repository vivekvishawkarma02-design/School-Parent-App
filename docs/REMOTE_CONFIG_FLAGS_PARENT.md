# Firebase Remote Config Flags Register — School Parent (`com.vivek.schoolparent`)

> **उद्देश्य (Purpose):** यह दस्तावेज़ `School Parent` ऐप में मौजूद सभी Firebase Remote Config फ़्लैग्स, उनकी डिफ़ॉल्ट मान (in-app defaults), फ़ीचर चालू करने से पहले की आवश्यक शर्तें, किल-स्विच (kill switch) प्रभाव, कैश/फ़ेच अंतराल और सुरक्षित रोलआउट क्रम (Safe Rollout Order) का पूर्ण तकनीकी रजिस्टर है।

---

## 1. Remote Config फ़्लैग्स तालिका (Flags Register Table)

कुल **20 फ़्लैग्स** `RemoteConfigDefaults.allDefaults()` द्वारा इन-ऐप पंजीकृत हैं:

| फ़्लैग कुंजी (Flag Key) | डिफ़ॉल्ट (In-App Default) | पढ़ने वाली फ़ाइल (Reading File) | क्या करता है (Function & Scope) | चालू करने से पहले क्या जाँचना है (Pre-requisites) | बंद (Kill Switch) करने पर क्या होता है | ऑफ़लाइन में व्यवहार (Offline Behavior) |
|---|---|---|---|---|---|---|
| `use_firestore_data_source` | Release: `true`, Debug: `false` (`BuildConfig.USE_FIRESTORE_DATA_SOURCE`) | `data/ParentFeatureFlags.kt` | लाइव Firebase Firestore बैकएंड (`FirestoreParentDataSource`) और इन-मेमोरी डेमो डेटा (`FakeParentDataSource`) के बीच चयन। रिलीज़ में केवल `VALUE_SOURCE_REMOTE` से आया `false` ही किल-स्विच बनता है। | Firestore डेटाबेस बना हो, `firestore.rules` डिप्लॉय हों, और `orgCodes` संग्रह में लोअरकेस स्कूल कोड मौजूद हों। | यदि रिमोट से `false` मिले, तो लाइव डेटा रुकता है और सुरक्षित किल-स्विच स्क्रीन/मैसेज दिखता है (रिलीज़ में कभी नकली डेमो डेटा पर नहीं जाता)। | अंतिम सक्रिय रिमोट मान या `BuildConfig.USE_FIRESTORE_DATA_SOURCE` (`true`) पर बना रहता है; ऑफ़लाइन होने पर सेटअप-अधूरा कार्ड दिखाता है। |
| `app_check_enabled` | `false` (`BuildConfig.APP_CHECK_ENABLED_DEFAULT`) | `data/ParentAppCheckManager.kt` | Firebase App Check चालू करता है। रिलीज़ में Play Integrity प्रोवाइडर और डिबग में Debug प्रोवाइडर का इस्तेमाल होता है। | Google Play Console में Play Integrity API लिंक्ड हो, और Firebase Console में SHA-256 फ़िंगरप्रिंट पंजीकृत हो। | `false` होते ही App Check टोकन सत्यापन बंद हो जाता है और वैध अभिभावक बिना रुकावट Firestore से जुड़ सकते हैं। | पहले से कैश किया गया टोकन प्रयोग होता है; पहली बार ऑफ़लाइन होने पर ऐप क्रैश नहीं होता। |
| `bus_live_enabled_parent` | `false` (`ParentBusConfig.DEFAULT_BUS_LIVE_ENABLED_PARENT`) | `bus/BusConfig.kt`, `bus/BusLiveReader.kt` | स्कूल बस की रीयल-टाइम GPS लाइव ट्रैकिंग (`busLive/{busKey}`) का मुख्य स्विच। जब `false` हो, तो मैप/लाइव ट्रैकिंग पूरी तरह बंद रहती है। | ट्रांसपोर्ट ऐप (`School Transport`) एक्टिव ट्रिप में GPS कोऑर्डिनेट्स भेज रहा हो और Firestore नियम linked guardian को अनुमति देते हों। | तुरंत एक्टिव स्नैपशॉट लिसनर हट जाता है, लाइव मैप साफ़ हो जाता है और केवल निर्धारित स्टॉप्स दिखते हैं। | ऑफ़लाइन में कोई लिसनर नहीं बनता; पुराना कैश स्टॉप डेटा दिखता है। |
| `bus_contract_v11_enabled_parent` | `false` (`ParentBusConfig.DEFAULT_BUS_CONTRACT_V11_ENABLED_PARENT`) | `bus/BusConfig.kt`, `bus/BusParsers.kt` | शिफ्ट-आधारित बस बोर्डिंग स्थिति (`{childKey}_{yyyyMMdd}_M` और `_E`) और स्थिति बैनर (`statusCode`: RUNNING, DELAYED, आदि) को सक्षम करता है। | बैकएंड नियम शिफ्ट-सफिक्स वाले डॉक पढ़ने की अनुमति देते हों और ट्रांसपोर्ट ऐप v1.1 स्टेटस लिख रहा हो। | पुराने सिंगल-डेट डॉक फ़ॉर्मैट (`{childKey}_{yyyyMMdd}`) पर वापस लौट जाता है; अज्ञात कोड्स सुरक्षित null बनते हैं। | कैश की गई बोर्डिंग स्थिति और समय दिखता है। |
| `bus_live_stale_minutes` | `10` मिनट (दायरा: 3–30) | `bus/BusConfig.kt` | बस लाइव डेटा को पुराना/स्टेल (Stale) मानने की समय सीमा (उदा. ड्राइवर का नेटवर्क कटने पर)। | स्कूल ट्रांसपोर्ट रूट की औसत नेटवर्क कवरेज। | कम समय करने पर जल्दी स्टेल वॉर्निंग दिखेगी; बढ़ाने पर पुरानी लोकेशन देर तक दिखेगी। | ऑफ़लाइन में गणना डिवाइस क्लॉक से होती है। |
| `bus_live_max_listen_minutes` | `30` मिनट (दायरा: 5–120) | `bus/BusConfig.kt`, `data/FirestoreParentDataSource.kt` | फ़ोरग्राउंड में लाइव स्नैपशॉट लिसनर की अधिकतम अवधि ताकि बैटरी व Firestore रीड्स की बचत हो सके। | औसत ट्रिप समय (आमतौर पर 20-40 मिनट)। | समय सीमा पूरी होते ही लिसनर स्वतः बंद हो जाता है और अभिभावक को रीफ़्रेश बटन मिलता है। | लागू नहीं (ऑफ़लाइन में लिसनर नहीं चलता)। |
| `bus_status_refresh_sec` | `60` सेकंड (दायरा: 30–300) | `bus/BusConfig.kt` | बच्चे की बोर्डिंग स्थिति को समय-समय पर री-चेक करने का अंतराल। | स्कूल बोर्डिंग समय और सर्वर लोड। | अंतराल बदलने से पोलिंग फ़्रीक्वेंसी बदलती है। | ऑफ़लाइन में पोलिंग स्वतः रुक जाती है। |
| `bus_route_cache_minutes` | `30` मिनट (दायरा: 5–240) | `bus/BusConfig.kt`, `data/PreferencesRepository.kt` | स्थिर बस रूट और स्टॉप्स सूची (`busRoutes/{busKey}`) के इन-मेमोरी व DataStore कैश का जीवनकाल (TTL)। | रूट में होने वाले बदलावों की आवृत्ति। | TTL पूरा होने पर ही अगला रीड सर्वर से होता है। | ऑफ़लाइन में पुराना कैश रूट हमेशा उपलब्ध रहता है। |
| `ads_enabled_parent` | `true` (`ParentAdsConfig.DEFAULT_ADS_ENABLED_PARENT`) | `ads/AdsConfig.kt`, `ads/AdManager.kt` | Parent ऐप में सभी प्रकार के विज्ञापनों (Banner, Interstitial, Startup App Open) का मास्टर किल-स्विच। | AdMob Console में पैरेंट ऐप आईडी व ऐड यूनिट्स स्वीकृत हों और UMP सहमति लागू हो। | `false` होते ही Mobile Ads SDK इनिशियलाइज़ेशन रुक जाता है और सभी विज्ञापन स्लॉट खाली रहते हैं। | ऑफ़लाइन में कोई ऐड रिक्वेस्ट नहीं भेजी जाती। |
| `ads_enabled` | `true` (`AdsConfig.DEFAULT_ADS_ENABLED`) | `ads/RemoteAdsConfig.kt` | लीगेसी ग्लोबल विज्ञापन किल-स्विच (`adsEnabled = ads_enabled_parent && ads_enabled`)। | बैकवर्ड कंपैटिबिलिटी हेतु। | `false` होने पर सभी विज्ञापन तुरंत बंद हो जाते हैं। | ऑफ़लाइन में कोई नेटवर्क कॉल नहीं होती। |
| `parent_interstitial_interval_min` | `10` मिनट (दायरा: 5–60) | `ads/AdsConfig.kt`, `ads/AdsPolicy.kt` | दो इंटरस्टीशियल विज्ञापनों के बीच न्यूनतम अंतराल (Parent पॉलिसी: टास्क पूरा होने पर ही)। | अभिभावक अनुभव और नीति अनुपालन (कड़ा अंतराल 10 मिनट सुरक्षित है)। | अंतराल बदलने से दो फुल-स्क्रीन ऐड्स के बीच की न्यूनतम दूरी बदलती है। | ऑफ़लाइन में इंटरस्टीशियल नहीं दिखाया जाता। |
| `parent_banner_refresh_sec` | `60` सेकंड (दायरा: 30–120) | `ads/AdsConfig.kt` | बैनर विज्ञापन रीफ़्रेश होने का समय। | AdMob दिशानिर्देश (कम से कम 30 सेकंड)। | बैनर रीफ़्रेश गति नियंत्रित होती है। | ऑफ़लाइन में बैनर खाली रहता है। |
| `parent_startup_interval_min` | `30` मिनट (दायरा: 15–120) | `ads/AdsConfig.kt`, `ads/AdsPolicy.kt` | ऐप ओपन (Startup Ad) दिखाने का न्यूनतम अंतराल (कोल्ड स्टार्ट या बैकग्राउंड से आने पर)। | पहली बार ऐप खुलने पर तुरंत रुकावट न आए। | अंतराल बदलने से स्टार्टअप ऐड की आवृत्ति सीमित रहती है। | ऑफ़लाइन में स्टार्टअप ऐड नहीं दिखाया जाता। |
| `banner_enabled` | `true` | `ads/RemoteAdsConfig.kt` | सिर्फ़ बैनर विज्ञापनों को चालू/बंद करने का विशिष्ट स्विच। | बैनर लेआउट स्थिरता। | `false` होने पर बैनर स्लॉट स्क्रीन पर नहीं दिखता। | ऑफ़लाइन में स्वतः निष्क्रिय। |
| `interstitial_enabled` | `true` | `ads/RemoteAdsConfig.kt` | सिर्फ़ इंटरस्टीशियल विज्ञापनों को चालू/बंद करने का विशिष्ट स्विच। | फुल-स्क्रीन ऐड का व्यवहार। | `false` होने पर कोई इंटरस्टीशियल लोड या शो नहीं होता। | ऑफ़लाइन में स्वतः निष्क्रिय। |
| `banner_refresh_seconds` | `60` सेकंड | `ads/RemoteAdsConfig.kt` | लीगेसी बैनर रीफ़्रेश अंतराल। | बैकवर्ड कंपैटिबिलिटी। | न्यूनतम 30 सेकंड तक सीमित। | ऑफ़लाइन में निष्क्रिय। |
| `interstitial_min_gap_seconds` | `300` सेकंड | `ads/RemoteAdsConfig.kt` | लीगेसी इंटरस्टीशियल न्यूनतम गैप। | बैकवर्ड कंपैटिबिलिटी। | न्यूनतम 120 सेकंड तक सीमित। | ऑफ़लाइन में निष्क्रिय। |
| `privacy_policy_url` | `BuildConfig.PRIVACY_POLICY_URL` | `data/ParentFeatureFlags.kt` | ऐप के अंदर प्राइवेसी पॉलिसी वेबपेज का URL ओवरराइड। | पब्लिक HTTPS यूआरएल लाइव और वैध हो (कोई प्लेसहोल्डर न हो)। | जब तक खाली या अमान्य है, Profile/Settings में बाहरी Privacy लिंक की पंक्ति छिपी रहती है (`delete_account_button` हमेशा दिखता है); वैध `https://` URL डालते ही पंक्ति अपने-आप दिखती है। | ऑफ़लाइन में पिछला वैध URL या BuildConfig मान रहता है। |
| `terms_url` | `BuildConfig.TERMS_URL` | `data/ParentFeatureFlags.kt` | ऐप के अंदर नियम और शर्तें (Terms & Conditions) वेबपेज का URL ओवरराइड। | पब्लिक HTTPS यूआरएल लाइव और वैध हो। | जब तक खाली या अमान्य है, Profile/Settings में बाहरी Terms लिंक की पंक्ति छिपी रहती है; वैध `https://` URL डालते ही पंक्ति अपने-आप दिखती है। | ऑफ़लाइन में सुरक्षित हैंडलिंग। |
| `support_email` | `BuildConfig.SUPPORT_EMAIL` | `data/ParentFeatureFlags.kt` | सहायता और संपर्क ईमेल पता ओवरराइड। | वैध सपोर्ट ईमेल एड्रेस हो। | खाली होने पर ईमेल बटन निष्क्रिय/सुरक्षित रहता है। | स्थानीय रूप से सहेजा मान दिखता है। |

---

## 2. सुरक्षित रोलआउट क्रम (Safe Rollout Order)

Remote Config में फ़्लैग्स चालू करते समय निम्न क्रम का पालन करना अनिवार्य है:

### चरण 1 — आधारभूत रिलीज़ (Base Release)
- `use_firestore_data_source = true` (रिलीज़ बिल्ड में इन-ऐप डिफ़ॉल्ट है)
- `ads_enabled_parent = true` (AdMob प्रोडक्शन आईडी और UMP सहमति के साथ)
- **`app_check_enabled = false`** रखें (जब तक Play Store पर पहला AAB अपलोड न हो जाए और Play Integrity सक्रिय न हो जाए)
- **`bus_live_enabled_parent = false`** रखें (जब तक स्कूल ट्रांसपोर्ट पार्टनर तैयार न हो)
- **`bus_contract_v11_enabled_parent = false`** रखें (जब तक बैकएंड v1.1 नियम डिप्लॉय न हों)

### चरण 2 — App Check सुरक्षा सक्रियण
1. Google Play Console में **App Integrity → Play Integrity** लिंक करें।
2. Firebase Console में **App Check → Play Integrity** में SHA-256 जोड़ें।
3. असली डिवाइस पर टेस्ट करने के बाद ही Remote Config में **`app_check_enabled = true`** पब्लिश करें।
4. यदि पुराने फ़ोन पर 403 या टोकन एरर बढ़े, तो तुरंत इसे वापस `false` (किल-स्विच) करें।

### चरण 3 — बस अनुबंध v1.1 (Shift-Aware Status)
1. पुष्टि करें कि Firestore में `{childKey}_{yyyyMMdd}_M` और `_E` दस्तावेज़ सही लिखे जा रहे हैं।
2. Remote Config में **`bus_contract_v11_enabled_parent = true`** पब्लिश करें।
3. सुबह और शाम की शिफ्ट के बोर्डिंग कार्ड्स की जाँच करें।

### चरण 4 — लाइव बस ट्रैकिंग (Live GPS Tracking)
1. ट्रांसपोर्ट ऐप द्वारा लाइव ट्रिप शुरू करने और `busLive/{busKey}` में सही अक्षांश/देशांतर आने की पुष्टि करें।
2. Remote Config में **`bus_live_enabled_parent = true`** पब्लिश करें।
3. 30 मिनट की सीमा (max listen) और स्टेल वार्निंग का परीक्षण करें।

---

## 3. फ़ेच अंतराल और ऑफ़लाइन नियम (Fetch Intervals & Offline Policy)

- **न्यूनतम फ़ेच अंतराल (Minimum Fetch Interval):** सामान्य संचालन में `43,200` सेकंड (12 घंटे) है। ऐप लॉन्च पर `fetchAndActivate()` बैकग्राउंड में चलता है ताकि नेटवर्क डेटा की खपत सीमित रहे।
- **आपातकालीन स्थिति (Emergency Kill Switch):** यदि किसी गंभीर समस्या के कारण विज्ञापन या लाइव बस तुरंत बंद करनी हो, तो Firebase Console में मान बदलकर पब्लिश करें; जैसे ही अभिभावक ऐप रीस्टार्ट करेंगे, नया मान सक्रिय हो जाएगा।
- **ऑफ़लाइन व्यवहार (Offline Behavior):** ऑफ़लाइन होने पर Remote Config कभी भी डिफ़ॉल्ट मान को ओवरराइट नहीं करता; पिछला कैश्ड मान या BuildConfig का सुरक्षित डिफ़ॉल्ट सक्रिय रहता है।
