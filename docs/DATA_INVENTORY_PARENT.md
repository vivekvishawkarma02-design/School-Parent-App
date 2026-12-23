# School Parent (`com.vivek.schoolparent`) — Data Inventory & Play Safety Draft

> **Purpose:** Technical inventory extracted directly from the app's source code (`38` Firestore call-site regex matches, mappers, local stores, Auth/Crashlytics/Ads SDKs) to assist the owner when filling out Google Play Console Data Safety, Account Deletion, and Target Audience forms.  
> **Disclaimer:** This is a code-verified technical inventory—not legal advice. Every external policy/legal declaration must be verified by the owner and legal counsel (**`[OWNER TO CONFIRM — Play Console / Play नीति पन्ने पर देखें]`**).

---

## 1. Audience & Account Authentication

- **Intended User:** Adult parents / legal guardians (`AuthManager.kt:58-165` uses Google Sign-In via AndroidX `CredentialManager` and Firebase Auth; demo mode `DEMO01` is isolated in memory via `FakeParentDataSource` and never writes to Firestore).
- **Auth Data Read/Held in Session (`AuthManager.kt:99-104`):** Firebase Auth UID (`uid`), Google display name (`displayName`), Google email (`email`).

---

## 2. Cloud Firestore Inventory (Read / Write / Delete)

Total Firestore SDK operation call sites across `app/src/main`: **38 regex matches** (`collection`, `document`, `collectionGroup`, `addSnapshotListener`, `batch`).

| Collection / Path | Operation | Code Location (`file:line`) | Data / Fields Read or Written | Personal / Student Data? |
|---|---|---|---|---|
| `orgCodes/{docId}` | Read-only single `get(Source.SERVER)` (`docId` lowercase normalized school code, 4–30 chars) | `data/SchoolCodeLookup.kt:200-202` | Reads `orgId`, `schoolId`, `schoolName` / `displayName` / `schoolDisplayName` / `name`, `code`, `status`, `active`. | No personal user data; school directory metadata only. |
| `collectionGroup("childSummaries")` (`whereArrayContains("guardianUids", uid).limit(50)`) | Read-only query (`Source.CACHE` + `Source.SERVER`) | `data/FirestoreParentDataSource.kt:83-86`, `diagnostics/LinkCheckRunner.kt:169-172` | Discovers child summary documents linked to the signed-in parent UID. | Yes (linked student profile & academic records below). |
| `organisations/{orgId}/childSummaries/{childKey}` | Read (`get` + single foreground `addSnapshotListener` capped at 30 min) + **Self-Link / Self-Unlink updates only** | `data/FirestoreParentDataSource.kt:154`, `data/ParentLinkCodeRepository.kt:568-573,636-639,674-679,694-699`, `diagnostics/LinkCheckRunner.kt:194` | **Read (`ChildSummaryMapper.kt:73-214,234-1039`):** Student identity (`childName`, `className`, `section`, `rollNo`, `admissionNo`, HTTPS `photoUrl`, `schoolDisplayName`, `orgId`, `schoolId`, `session`, `status`, `leftDateMs`, `readOnlyUntilMs`), attendance (`recentDays`, `months`, `percent`, `totalDays30d`), fees (`totalDuePaise`, `totalPaidPaise`, `lastReceiptNo`, `pendingMonths`, `lateFinePaise`, `nextInstallmentDueDate`, `dueItems`, `receipts`, `installments` — read-only, no in-app payments), exam results (`examName`, `date`, `totalObtained`, `totalMax`, `percent`, `grade`, `passed`, `subjects`), `notices`, `diary` (homework up to 60), `nextEvent`, `curriculum`, `library`, `timetable`, `calendar`, `transport` (`busName`, `busNumber`, `stopName`, `pickupTime`, `dropTime`, `busKey`, `stopId`, `pickupOrder`, `dropOrder`, `shift`).<br>**Written ONLY during link/unlink (`ParentLinkCodeRepository.kt:636-639,694-699`):** `guardianUids` (`arrayUnion(uid)` / `arrayRemove(uid)`), `lastLinkCode` (on link), `updatedAtMs`. | **Yes** — Student name, class, roll/admission no, optional HTTPS photo URL, attendance, fee summary, marks/grades, homework/notices, assigned bus stop/route. |
| `organisations/{orgId}/parentLinkCodes/{code}` | Read (`get(Source.SERVER)`) + Batch redeem decrement (`WriteBatch`) | `data/ParentLinkCodeRepository.kt:499-503,636-639`, `diagnostics/LinkCheckRunner.kt:227-232` | **Read:** `orgId`, `schoolId`, `childKey`, `childName`, `schoolDisplayName` / `schoolName`, `expiresAtMs`, `usesLeft`, `maxUses`, `revoked`, `code`.<br>**Written (batch redeem):** decrements `usesLeft` by 1 and updates `updatedAtMs`. | Yes — linked student name & school display name on slip code record. |
| `organisations/{orgId}/busLive/{busKey}` | Read-only `addSnapshotListener` | `bus/BusLiveReader.kt:60-65` | Reads `schemaVersion`, `orgId`, `busKey`, `status`, `shift`, `lat`, `lng`, `speedMps`, `headingDeg`, `accuracyM`, `atStopOrder`, `atStopId`, `atStopName`, `updatedAtMs`, `statusCode`, `statusNoteCode`. **Driver/helper/trip keys (`driverUid`, `driverName`, `helperUid`, `helperName`, `markedBy*`, `tripId`) are stripped immediately in `BusParsers.kt:19-28,36`** and coordinates are dropped when `status == ENDED` (`BusParsers.kt:57-77`). | School bus telemetry (not parent device location). Driver/helper identity stripped at parser boundary. |
| `organisations/{orgId}/busRoutes/{busKey}` | Read-only `get()` | `bus/BusRouteReader.kt:46-50` | Reads `busName`, `busNumber`, `shifts`, `morningStops`, `eveningStops`, `stops` (driver/helper/trip keys stripped via `BusParsers.kt:19-28,124`). | School bus route/stop schedule. |
| `organisations/{orgId}/childBusStatus/{docId}` | Read-only single-doc `get()` (`{childKey}_{yyyyMMdd}_M`, `_E`, legacy) | `bus/ChildBusStatusReader.kt:52-56` | Reads boarding status (`WAITING`, `BOARDED`, `DROPPED`, `ABSENT`), `shift`, `dateKey`, `stopId`, `stopName`, `markedAtMs` (strips `driver*`/`helper*`/`markedBy*`/`tripId`). | Yes — student daily bus boarding status. |

**Strictly NOT collected/written by Parent app:** Parent device GPS location, parent phone contacts, photos/files, passwords/PINs (App Lock delegates solely to OS `BiometricPrompt`, `security/BiometricLockAuthenticator.kt`), or payment card/UPI info.

---

## 3. On-Device Caches & Storage

| Store | Storage Mechanism & Location | Contents Stored | Cleared on Sign-Out / Deletion? |
|---|---|---|---|
| **Preferences DataStore** (`school_parent_prefs`) | Jetpack Preferences DataStore (`data/PreferencesRepository.kt:33-160,487`) | `app_language`, `theme_mode`, `selected_child_id`, confirmed school (`confirmed_school_org_id`, `name`, `code`), `app_lock_enabled`, `app_lock_grace_delay`, `crash_reports_enabled`, `last_tab_key`, `link_wrong_attempts`, monotonic link cooldown fields (`link_cooldown_*`), ad pacing timestamps (`ad_*`), `completed_homework_tokens` (device-only homework ticks), `vibration_feedback_enabled`, first-run tips flags, and SHA-256 keyed `bus_route_cache_<digest>`. | **Yes** (`preferences.clearAllPreferences()` on sign-out in `ParentAppViewModel.kt` and account deletion in `AccountDeletionCoordinator.kt:266`). |
| **Firestore Local Offline Cache** | Firestore Persistent SQLite Cache (`ParentFirestoreProvider.kt:238-243`) | Offline cached copies of `childSummaries` and read documents. | **Yes** — listeners detached → `terminate()` → `clearPersistence()` → instance dropped; failures set `pending_persistence_wipe_v1` in `parent_firestore_cache_state` (`MODE_PRIVATE`, `ParentFirestoreProvider.kt:192-342`) to retry before next launch read. |
| **Local Masked Error Log** (`parent_masked_error_log`) | `MODE_PRIVATE` SharedPreferences (`diagnostics/MaskedErrorLog.kt:229`) | Max 20 scrubbed diagnostic entries (timestamp, error code, area tag, `<=120` char single-line hint scrubbed via `CrashLogScrubber.kt`; no stack traces, no PII/emails/child names/org paths). Never auto-uploaded. | **Yes** (`LocalStateWiper.clearDiagnosticsAndCaches()` on sign-out, account deletion, and "Clear diagnostics"). |
| **Notice Unread Store** (`parent_notice_unread`) | `MODE_PRIVATE` SharedPreferences (`data/NoticeUnreadStore.kt:19`) | Seen notice IDs per child. | **Yes** (`NoticeUnreadStore.clearAll()` on sign-out and account deletion). |
| **In-Memory Session Stores** | Process memory (`LocalStateWiper.kt`, `BusDiagnosticsStore`, `SchoolLookupDiagnosticsStore`, `InMemoryAvatarCache`, `AdDiagnosticsRegistry`, `ParentReadMeter`) | Current session diagnostics, bus diagnostics, and avatar cache. | **Yes** (cleared by `LocalStateWiper` + `dataSource.clearSession()` on sign-out and deletion). |
| **Debug Crash Capture File** (`debug_last_crash.txt`) | App-private `noBackupFilesDir` (`app/src/debug/.../DebugCrashStore.kt`) | Technical uncaught exception & scrubbed stack trace (`app/src/debug/` **only**; completely absent from release APK/AAB). | **Manual `"हटाएँ"` / Delete** button in debug recovery UI (never in release). |

---

## 4. Sign-Out & Account Deletion — Honest Scope

1. **Sign-Out Wipe (`ParentAppViewModel` + `ParentFirestoreProvider.kt` + `LocalStateWiper.kt` + `AuthManager.kt`):**
   - Detaches all active Firestore listeners (`ActiveFirestoreListenerRegistry.detachAll()`), clears DataStore, unread store, in-memory caches, and `parent_masked_error_log`, runs Firestore `terminate()` + `clearPersistence()` + instance discard (or schedules cold-launch retry via `pending_persistence_wipe_v1` if persistence cannot clear immediately), signs out Firebase Auth, and clears `CredentialManager` state.
2. **In-App Account Deletion (`data/AccountDeletionCoordinator.kt:76-278`):**
   - Requires internet (`OFFLINE_BLOCKED` otherwise).
   - Step 1: Calls `unlinkSelfFromChildSummary` (`FieldValue.arrayRemove(uid)` + `updatedAtMs`) on each linked `childSummaries` doc. Stops immediately if any unlink fails so a guardian account is never deleted while orphaned in `guardianUids`.
   - Step 2: Deletes the Firebase Auth account (`FirebaseUser.delete()`), prompting Google re-authentication if required (`FirebaseAuthRecentLoginRequiredException`).
   - Step 3: Clears DataStore, `NoticeUnreadStore`, diagnostics, Firestore SQLite offline cache, and signs out.
3. **What Is Deleted vs What Remains Server-Side (Honest Disclosure for Play Data Deletion / Privacy Policy):**
   - **Deleted:** Parent's Firebase Auth identity (UID, email link to auth), parent's `uid` entry inside `childSummaries.guardianUids`, and all local caches/preferences on the parent's phone.
   - **Remains on School/Main Backend:** The student's institutional `organisations/{orgId}/childSummaries/{childKey}` record (without the deleted parent's UID), historical attendance/fee receipts/exam marks, and `parentLinkCodes` records remain managed and owned by the school in Firestore (another guardian linked to the same child, or the school administrator via Main, retains institutional records unless removed by the school).

---

## 5. Minors' Data & Play Store Data Safety Summary (Code Facts + Owner Confirmation)

### A. Minors' Data — What Code Shows
- **App User Is Parent/Guardian, Not the Child:** Authentication requires a parent Google account via `CredentialManager` (`AuthManager.kt:58-165`), and the app exposes no child-facing games, social features, or child accounts. Student academic/bus records displayed in `childSummaries` / `childBusStatus` are data *about* minor students shared read-only by the school to authenticated guardians.
- **Ads Tagged Non-Child-Directed (`AdManager.kt:120-122`, `ConsentManager.kt:112`):**
  - `TAG_FOR_CHILD_DIRECTED_TREATMENT_FALSE`
  - `TAG_FOR_UNDER_AGE_OF_CONSENT_FALSE`
  - `MAX_AD_CONTENT_RATING_G`
  - `ConsentRequestParameters.Builder().setTagForUnderAgeOfConsent(false)`

### B. Play Data Safety Draft Checklist (Rough Reference)
- **Encrypted in transit:** Yes — HTTPS/TLS via Firebase SDKs, Google Mobile Ads, UMP (`usesCleartextTraffic="false"`).
- **Data types potentially involved in release builds (`[OWNER TO CONFIRM — Play Console / Play नीति पन्ने पर देखें]`):**
  - Personal Info: Name, Email address, User IDs (Firebase Auth UID).
  - App Info & Performance: Crash logs & diagnostics (Firebase Crashlytics in release; default ON, opt-out switch in Profile → Share crash reports; non-PII keys + scrubbed messages).
  - Device or other IDs / Approximate IP region: Advertising ID / App Set ID & IP-based consent region (Google AdMob & UMP SDK after UMP consent where required).
  - School academic / financial-receipt summary records: Displayed read-only from school Firestore (`[OWNER TO CONFIRM — Play Console / Play नीति पन्ने पर देखें]` how school-owned read-only institutional summaries vs user-submitted data are categorized in Play Console).
- **Unverifiable Policy & Legal Decisions (`[OWNER TO CONFIRM — Play Console / Play नीति पन्ने पर देखें]`):**
  - `[OWNER TO CONFIRM — Play Console / Play नीति पन्ने पर देखें]` Play Console **Target Audience & Content** age selection (`18+` vs mixed age / Families policy exemption / parent companion classification).
  - `[OWNER TO CONFIRM — Play Console / Play नीति पन्ने पर देखें]` Verification of third-party SDK disclosures (Firebase Auth, Firestore, Remote Config, Crashlytics, App Check, Google Mobile Ads, UMP) against the latest Play Console Data Safety SDK guides.
  - `[OWNER TO CONFIRM — Play Console / Play नीति पन्ने पर देखें]` Public HTTPS Privacy Policy URL, Terms URL, Web Account Deletion URL, and support email hosting + legal counsel approval. (This document makes **no legal compliance claim**.)
