# Parent Data Contract v1 (School Parent App)

यह दस्तावेज़ **School Parent** Android ऐप और **School Report Card** (मुख्य विद्यालय ऐप) के बीच **Read-Only Firestore डेटा अनुबंध (v1)** को परिभाषित करता है।
This document defines the **Read-Only Firestore Data Contract (v1)** between the **School Parent** Android app and the main **School Report Card** app.

---

## 1. Firestore पथ और Query (Path & Query)

- **Collection Path:** `organisations/{orgId}/childSummaries/{childKey}`
- **Collection Group Name:** `childSummaries`
- **Granularity:** प्रति छात्र एक सारांश दस्तावेज़ (One summary document per child).
- **Parent App Query (एकमात्र query / sole query):**
  ```kotlin
  firestore.collectionGroup("childSummaries")
      .whereArrayContains("guardianUids", currentUser.uid)
  ```
- **Additional Collections:** Parent ऐप कोई अतिरिक्त collection या sub-collection **नहीं** पढ़ता। Attendance, Fees, Results, Notices, Diary और Next Event सब इसी एक summary दस्तावेज़ से पढ़े जाते हैं।

---

## 2. दस्तावेज़ संरचना (Document Schema v1)

सभी फ़ील्ड **optional** हैं — यदि कोई फ़ील्ड गायब, `null` या गलत प्रकार का हो, तो Parent ऐप सुरक्षित डिफ़ॉल्ट मान उपयोग करता है और कभी crash नहीं होता।

| Field | Type | Description (Hindi / English) | Limits / Notes |
|---|---|---|---|
| `schemaVersion` | `Number` | अनुबंध संस्करण (अभी `1`) / Contract version (currently `1`) | यदि `> 1` हो तो ऐप "ऐप अपडेट करें" संदेश दिखाता है |
| `orgId` | `String` | संगठन पहचानकर्ता / Organisation identifier | Optional string |
| `childKey` | `String` | छात्र सारांश कुंजी / Child summary key | Optional string |
| `session` | `String` | शैक्षणिक सत्र (जैसे `"2026-27"`) / Academic session | Optional string |
| `schoolDisplayName` | `String` | विद्यालय का नाम (डेटा से) / School display name (from data) | कोड में कभी hardcode नहीं |
| `guardianUids` | `Array<String>` | जुड़े अभिभावकों के Firebase UIDs / Linked guardian UIDs | Array-contains query के लिए |
| `status` | `String` | `"ACTIVE"` या `"LEFT"` | `LEFT` होने पर banner और optional expiry |
| `leftDateMs` | `Number?` | विद्यालय छोड़ने की तिथि (epoch ms) | Optional |
| `readOnlyUntilMs` | `Number?` | इस समय के बाद छात्र सूची से छिप जाता है (epoch ms) | `LEFT` स्थिति के लिए |
| `child` | `Map` | `{ name, className, section, rollNo, admissionNo }` (सभी `String`) | कोई फ़ोटो/आधार/दस्तावेज़ नंबर नहीं |
| `attendance` | `Map` | `{ percent: Number, presentDays: Number, absentDays: Number, leaveDays: Number, months: Map<"YYYY-MM", String> }` | `months` की प्रत्येक string में प्रतिदिन 1 अक्षर: `P`, `A`, `L`, `H`, `"-"` |
| `fees` | `Map` | `{ totalDue: Number, dueItems: List<{label, amount, dueDateMs?}>, receipts: List<{receiptNo, dateMs, amount, mode, forMonths}> }` | `receipts` अधिकतम **12** |
| `results` | `List<Map>` | `[{ examName, dateMs, totalObtained, totalMax, percent, grade, subjects: List<{name, obtained, max, grade}> }]` | अधिकतम **6** परीक्षाएँ |
| `notices` | `List<Map>` | `[{ id, title, body, dateMs, kind }]` | अधिकतम **20** सूचनाएँ |
| `diary` | `List<Map>` | `[{ id, dateMs/date, dueDate?, subject, kind?, text/shortText, hasAttachment? }]` | अधिकतम **60** डायरी प्रविष्टियाँ (M17 में 20 से बढ़ाई गई) |
| `timetable` | `Map?` | `{ updatedAtMs, days: List<{ day: 1..7, periods: List<{ n: 1..12, subject, time, breakAfter? }> }> }` | Optional (M17); `days <= 7`, `periods <= 10`, `subject <= 40`, `time <= 11` |
| `calendar` | `List<Map>?` | `[{ dateIso, endDateIso?, title, kind }]` | Optional (M17); अधिकतम **20**, `title 1..60`, `kind in HOLIDAY\|EVENT\|EXAM\|PTM\|OTHER` |
| `nextEvent` | `Map?` | `{ title: String, dateMs: Number, kind: "EXAM" \| "PTM" \| "EVENT" }` | Optional |
| `updatedAtMs` | `Number` | अंतिम अद्यतन समय (epoch ms) | Optional |

### Attendance `months` String नियम
- Key प्रारूप: `"YYYY-MM"` (उदाहरण: `"2026-12"`)।
- String का index `0` = महीने का दिन `1`, index `1` = दिन `2`, इत्यादि।
- प्रत्येक अक्षर का अर्थ:
  - `'P'` → उपस्थित (Present)
  - `'A'` → अनुपस्थित (Absent)
  - `'L'` → अवकाश (Leave)
  - `'H'` → छुट्टी (Holiday)
  - `'-'` → कोई डेटा नहीं (No data)

### जो कभी शामिल नहीं होगा (Strictly Excluded Fields)
- आधार नंबर, पैन, पासपोर्ट या अन्य सरकारी दस्तावेज़ नंबर
- किसी अन्य व्यक्ति/कर्मचारी का फ़ोन नंबर
- स्टाफ वेतन, लेखा या आंतरिक प्रशासनिक रिकॉर्ड
- किसी अन्य छात्र का डेटा

---

## 3. उदाहरण JSON (Sample Document)

```json
{
  "schemaVersion": 1,
  "orgId": "org_sample_01",
  "childKey": "stu_1042",
  "session": "2026-27",
  "schoolDisplayName": "Sample Public Academy",
  "guardianUids": ["uid_parent_abc"],
  "status": "ACTIVE",
  "leftDateMs": null,
  "readOnlyUntilMs": null,
  "child": {
    "name": "आरव शर्मा",
    "className": "6",
    "section": "A",
    "rollNo": "14",
    "admissionNo": "ADM-2021-104"
  },
  "attendance": {
    "percent": 92,
    "presentDays": 22,
    "absentDays": 1,
    "leaveDays": 1,
    "months": {
      "2026-12": "PPPPPHPPPPPPAHPPPPPLPPPPPHPPPP-"
    }
  },
  "fees": {
    "totalDue": 2850,
    "dueItems": [
      { "label": "Q4 Tuition Fee", "amount": 2850, "dueDateMs": 1797292800000 }
    ],
    "receipts": [
      {
        "receiptNo": "REC-2026-410",
        "dateMs": 1791158400000,
        "amount": 4800,
        "mode": "Counter Cash",
        "forMonths": "Oct–Dec 2026"
      }
    ]
  },
  "results": [
    {
      "examName": "Half-Yearly Exam 2026",
      "dateMs": 1792454400000,
      "totalObtained": 432,
      "totalMax": 500,
      "percent": 86.4,
      "grade": "A",
      "subjects": [
        { "name": "Mathematics", "obtained": 92, "max": 100, "grade": "A+" }
      ]
    }
  ],
  "notices": [
    {
      "id": "n_1",
      "title": "PTM Notice",
      "body": "Half-yearly review meeting on Saturday.",
      "dateMs": 1796342400000,
      "kind": "MEETING"
    }
  ],
  "diary": [
    {
      "id": "d_1",
      "dateMs": 1796428800000,
      "subject": "Mathematics",
      "text": "Solve Exercise 7.2 Q1 to Q6."
    }
  ],
  "nextEvent": {
    "title": "Half-Yearly PTM",
    "dateMs": 1797206400000,
    "kind": "PTM"
  },
  "updatedAtMs": 1796472000000
}
```

---

## 4. कौन लिखेगा (Who Writes)

- **Main School Report Card App / Admin Backend (बाद में):** केवल विद्यालय प्रशासन/अधिकृत सर्वर ही `organisations/{orgId}/childSummaries/{childKey}` दस्तावेज़ बनाएगा और अपडेट करेगा।
- **School Parent App:** **पूर्णतः Read-Only** — यह ऐप Firestore में कोई `set()`, `update()`, `add()`, या `delete()` कॉल **कभी नहीं** करता।

---

## 5. ज़रूरी Firestore Rules और Index (मुख्य Repo में बनेंगे — इस प्रोजेक्ट में नहीं)

> **महत्वपूर्ण:** `firestore.rules`, `firebase.json` और Firebase Deploy workflow केवल मुख्य School Report Card repository में रहेंगे।

1. **Collection Group Index (मुख्य repo `firestore.indexes.json`):**
   - Collection Group: `childSummaries`
   - Field: `guardianUids` (`arrayConfig: CONTAINS`)
   - Query Scope: `COLLECTION_GROUP`

2. **Security Rules (मुख्य repo `firestore.rules`):**
   - **Read:** केवल प्रमाणीकृत उपयोगकर्ता (`request.auth != null`) जिसका `request.auth.uid` दस्तावेज़ के `resource.data.guardianUids` में मौजूद हो:
     ```
     match /{path=**}/childSummaries/{childKey} {
       allow read: if request.auth != null
                   && request.auth.uid in resource.data.guardianUids;
       allow write: if false;
     }
     ```
   - **Write:** किसी भी parent क्लाइंट को write की अनुमति नहीं (`allow write: if false`)।

---

## 6. P18-v2 बस ट्रैकिंग अनुबंध (Additive Bus Read-Only Contract)

सभी नए बस पथ और फ़ील्ड **100% वैकल्पिक (optional)** और **Read-Only** हैं (कोई नया collection-group query या Firestore write नहीं):

1. **`childSummaries/{childKey}.transport` (Additive Optional Fields):**
   - पूर्व फ़ील्ड: `busName`, `busNumber`, `stopName`, `pickupTime`
   - नए वैकल्पिक फ़ील्ड: `busKey` (`String`), `stopId` (`String`), `pickupOrder` (`Int`), `dropOrder` (`Int`), `shift` (`"MORNING" | "EVENING" | "BOTH"`), `dropTime` (`String`)।
2. **`organisations/{orgId}/busRoutes/{busKey}` (Single Document `get()` + DataStore Cache):**
   - Fields: `schemaVersion`, `orgId`, `busKey`, `busName`, `busNumber`, `shifts` (`<= 2`), `morningStops` / `eveningStops` (`<= 40` stops, प्रत्येक में `order`, `stopId`, `name`, `scheduledTime`, और optional both-or-none `lat`/`lng`), `updatedAtMs`।
3. **`organisations/{orgId}/busLive/{busKey}` (Single Document Snapshot Listener — केवल Bus स्क्रीन खुले होने पर, `MAX_MAX_LISTEN_MINUTES = 120L`, `MAX_ETA_MINUTES = 120`):**
   - Fields: `schemaVersion`, `orgId`, `busKey`, `status` (`"WAITING" | "ACTIVE" | "ENDED"`), `shift`, optional `lat`/`lng` (`ENDED` पर साफ़), `speedMps`, `headingDeg`, `accuracyM`, `atStopOrder`, `atStopId`, `atStopName`, `updatedAtMs`, और Bus Contract v1.1 वैकल्पिक फ़ील्ड: `statusCode` (`"RUNNING" | "DELAYED" | "BREAKDOWN" | "ARRIVED" | "ENDED"`), `statusNoteCode` (`"TRAFFIC" | "TYRE" | "ENGINE" | "OTHER"`, केवल `ENDED` से पहले; अज्ञात मान `null`)।
   - **Privacy Stripping:** यदि दस्तावेज़ में `driverUid`, `driverName`, `helperUid`, `helperName`, `markedBy`, `markedByUid`, `markedByName`, या `tripId` मौजूद भी हों, तो `BusParsers` उन्हें तुरंत हटा देता है और मेमोरी/लॉग/UI में कभी नहीं रखता।
4. **`organisations/{orgId}/childBusStatus/{docId}` (Single Document `get()`, `yyyyMMdd` IST में; `list` अनुमत नहीं):**
   - Canonical doc ID (`childBusStatusDocId`): `MORNING` → `{childKey}_{yyyyMMdd}_M`, `EVENING` → `{childKey}_{yyyyMMdd}_E`, `BOTH`/अज्ञात → `_M` और `_E`; दोनों अनुपस्थित होने पर ही 5 मिनट cooldown के साथ एक बार legacy `{childKey}_{yyyyMMdd}` fallback (प्रति refresh अधिकतम 3 `get()`)।
   - Fields: `dateKey`, `status` (`"WAITING" | "BOARDED" | "DROPPED" | "ABSENT"`), `shift`, `stopName`, `boardedAtMs`, `droppedAtMs`, `updatedAtMs`।
   - दस्तावेज़ अनुपस्थित होने पर ऐप सुरक्षित रूप से `WAITING` मानता है।

---

## 7. M17 / P20 समय-सारणी, स्कूल कैलेंडर और डायरी विस्तार (Additive Optional Fields)

ये तीनों विस्तार मौजूदा `organisations/{orgId}/childSummaries/{childKey}` दस्तावेज़ के भीतर **100% वैकल्पिक** और **Read-Only** हैं (`schemaVersion` अभी भी `1` है; कोई नया Firestore query या listener नहीं):

1. **`timetable` (Optional Map):**
   - `{ updatedAtMs: Number, days: List<Map> (<= 7) }`
   - प्रत्येक `day`: `{ day: 1..7 (Mon=1), periods: List<Map> (<= 10) }`
   - प्रत्येक `period`: `{ n: 1..12, subject: String (<= 40), time: String (<= 11, e.g. "09:00-09:40"), breakAfter?: Boolean }`
   - **PII बहिष्करण:** कोई शिक्षक नाम, ID, या फ़ोन नंबर नहीं।
2. **`calendar` (Optional List, `<= 20`):**
   - प्रत्येक प्रविष्टि: `{ dateIso: "YYYY-MM-DD", endDateIso?: "YYYY-MM-DD" (>= dateIso), title: String (1..60), kind: "HOLIDAY" | "EVENT" | "EXAM" | "PTM" | "OTHER" }`
   - अवैध तिथि (जैसे `2026-02-30`) वाली प्रविष्टि छोड़ी जाती है; `endDateIso < dateIso` होने पर केवल `endDateIso` छोड़ा जाता है; अज्ञात `kind` को `OTHER` माना जाता है।
3. **`diary` (Cap Raised 20 → 60):**
   - `ChildSummaryMapper.MAX_DIARY = 60`। वैकल्पिक `hasAttachment: Boolean` फ़ील्ड समर्थित है।


