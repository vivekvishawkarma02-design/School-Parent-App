# Parent App: Timetable, School Calendar & Homework Upgrade (P20)

यह दस्तावेज़ **School Parent** ऐप में जोड़े गए **Timetable**, **School Calendar**, **Home सारांश कार्ड्स**, और **Homework / Diary अपग्रेड** की वास्तुकला व अनुबंध का विवरण देता है।

## 1. Read-Only Contract (ZERO New Firestore Reads or Writes)
- कोई नया Firestore `get()`, `addSnapshotListener()`, या `collectionGroup()` कॉल **नहीं** जोड़ा गया है।
- सारा डेटा मुख्य ऐप (M17) द्वारा पहले से प्रकाशित `organisations/{orgId}/childSummaries/{childKey}` दस्तावेज़ से आता है (`schemaVersion` अभी भी `1` है):
  - `timetable` (optional): `{ updatedAtMs, days <= 7 }` → `{ day 1..7 (Mon=1), periods <= 10 }` → `{ n 1..12, subject <= 40, time <= 11, breakAfter? }` (कोई शिक्षक नाम/ID/फ़ोन नहीं)।
  - `calendar` (optional): सूची `<= 20` → `{ dateIso, endDateIso? (>= dateIso), title 1..60, kind in HOLIDAY|EVENT|EXAM|PTM|OTHER }` (कोई कमरा/सीटिंग/PII नहीं)।
  - `diary`: अधिकतम सीमा `20` (पूर्व `MAX_DIARY = 10` मैपर) से बढ़ाकर **`60`** प्रविष्टियाँ की गई हैं; वैकल्पिक `hasAttachment` बूलियन फ़्लैग भी समर्थित है।
- यदि `timetable` या `calendar` अनुपस्थित/खाली हैं, तो होम स्क्रीन पर खाली कार्ड नहीं दिखता और संबंधित स्क्रीन शांत खाली अवस्था (empty state) दिखाती है।
- कोई नया Firestore write **नहीं** जोड़ा गया है (`ParentLinkCodeRepository.kt` अपरिवर्तित है)।

## 2. मुख्य मॉड्यूल (Key Modules)
- `data/TimetableCalendarMapper.kt`: सुरक्षित (defensive) पार्सर जो सीमाएँ लागू करता है, अवैध तिथियों (जैसे `2026-02-30`) को हटाता है, `endDateIso < dateIso` होने पर केवल अंतिम तिथि हटाता है, अज्ञात `kind` को `OTHER` में मैप करता है, और दिनों/पीरियड को क्रमबद्ध करता है।
- `data/LearningScheduleHelpers.kt`: शुद्ध **IST (`Asia/Kolkata`)** सहायक फ़ंक्शन:
  - `istDayOfWeekMon1`, `istMinutesOfDay`, `formatPeriodTimeRange12h` (`am/pm` EN, `पूर्वाह्न/अपराह्न` HI), `findCurrentAndNextPeriod`, `buildShareTimetableText`।
  - कैलेंडर माह ग्रिड गणना (`daysInMonth`, `firstDayOffsetMon0`, `itemsForMonthDay`), `groupCalendarItems` (`Today / This week / Later / Past`), `nextUpcomingCalendarItem`, और `buildAddToPhoneCalendarIntent` (`Intent.ACTION_INSERT` + `CalendarContract.Events.CONTENT_URI`, all-day UTC midnight)।
  - गृहकार्य गणना: `computeHomeworkSummaryCounts`, `computeHomeworkWeeklyProgress`, `extractDistinctSubjects`, `filterAndGroupHomework`, और `buildShareDiaryText`।
- `ui/theme/SubjectPalette.kt`: लाइट और डार्क दोनों थीम में **WCAG AA (`>= 4.5:1`)** कंट्रास्ट वाले विषय रंग चिप्स, तथा `CalendarKind` के लिए अलग-अलग ज्यामितीय आकृतियाँ (`CIRCLE`, `DIAMOND`, `SQUARE`, `TRIANGLE`, `RING`) व आइकन ताकि पहचान केवल रंग पर निर्भर न रहे।
- `ui/screens/TimetableScreen.kt`: आज का IST दिन डिफ़ॉल्ट, `Lifecycle.State.RESUMED` पर 1-मिनट का लाइव टिकर (`enableLiveTicker` टेस्टिंग के लिए नियंत्रित), वर्तमान/अगला पीरियड बैज, `breakAfter` विभाजक, सोम–शनि/(रवि) चिप्स, फुल-वीक ग्रिड (`< 360.dp` या `fontScale >= 1.6f` पर स्टैक्ड डे कार्ड्स में परिवर्तित), और `Intent.ACTION_SEND` शेयर।
- `ui/screens/SchoolCalendarScreen.kt`: मासिक ग्रिड (आकृति चिह्न + मल्टी-डे स्पैन हाइलाइट), संकेत (legend), `आज / इस सप्ताह / आगे` सूची, संकुचनीय `पिछले (N)` खंड, विवरण `ModalBottomSheet`, और **"फ़ोन कैलेंडर में जोड़ें"** (`ActivityNotFoundException` पर शांत फ़ीडबैक बैनर)।
- `ui/screens/HomeworkScreen.kt` & `HomeworkComponents.kt`: संवादात्मक सारांश पट्टी, साप्ताहिक वृत्ताकार प्रगति संकेतक, खोज बॉक्स, `सभी / गृहकार्य / टिप्पणी` व विषय फ़िल्टर चिप्स, `देर हुई / आज / कल / इस हफ़्ते / आगे / पुराने / पूरा किया` समूह, अपठित बिंदु, संलग्नक चिप, और स्थानीय **हो गया / Done** टॉगल।
- `ui/screens/LearningHomeCards.kt`: `HomeTimetableCard` (आज के पहले 3 पीरियड + "सब देखें") और `HomeCalendarNextCard` (अगला कार्यक्रम + बाकी दिन)।
- `ui/screens/NoticeDiaryDetailScreen.kt`: सादा टेक्स्ट **Share / साझा करें** बटन (`Intent.ACTION_SEND`)।
- `ui/navigation/LearningSubScreensHost.kt`: नेविगेशन एडॉप्टर और स्थानीय होमवर्क स्थिति होल्डर (`SchoolParentApp.kt` को छोटा रखने के लिए)।

## 3. स्थानीय संग्रहण, अनुमतियाँ और विज्ञापन (Local Storage, Permissions & Ads)
- **होमवर्क पूर्ण टिक (`PreferencesRepository`):** Jetpack DataStore (`homework_done_tokens_v1`, अधिकतम 500 टोकन) में पूरी तरह **डिवाइस पर** सहेजे जाते हैं; टॉगल पर `AppFeedbackHost` के माध्यम से `"टिक हटाएँ"` / `"Undo"` बैनर दिखता है।
- **अपठित डायरी स्थिति (`NoticeUnreadStore`):** पहले से मौजूद `SharedPreferences` में per-uid/per-child पढ़े गए डायरी IDs ट्रैक होते हैं।
- **शून्य नई अनुमतियाँ:** कोई `READ_CALENDAR` / `WRITE_CALENDAR` या स्टोरेज अनुमति नहीं जोड़ी गई है; सिस्टम `ACTION_INSERT` और `ACTION_SEND` इंटेंट उपयोग होते हैं।
- **विज्ञापन नीति:** `AdsPolicy.kt` अपरिवर्तित है। `Timetable`, `Calendar`, और `Homework` पर बैनर नहीं दिखाया जाता।
