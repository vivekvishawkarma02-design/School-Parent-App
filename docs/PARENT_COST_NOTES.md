# School Parent — Cold-Start Performance & Firestore Cost Notes

## 1. Cold-Start & Main Thread Behaviour

- `MainActivity.onCreate()` sets edge-to-edge system bars and immediately composes Jetpack Compose (`SchoolParentTheme` + `SchoolParentApp`) starting on the lightweight `SplashScreen`.
- **Zero blocking calls on main thread during cold start:**
  - Google UMP consent (`UmpAdConsentManager.requestConsentInfoUpdate`) executes asynchronously via callback on `MainActivity.onCreate` / launch.
  - Firebase Remote Config fetches (`FirebaseRemoteAdsConfigGateway` and `FirebaseFeatureFlagsGateway`) run inside `viewModelScope.launch` with a 10-second timeout (`DEFAULT_RC_TIMEOUT_MS`) and a 12-hour minimum fetch interval (`43,200` seconds) so cold starts after initial activation hit cached config immediately.
  - `ParentAppCheckManager.initializeIfEnabled(...)` runs after Remote Config inside the background coroutine and never blocks the splash or UI thread.
  - `NoticeUnreadStore` and `PreferencesRepository` read small key-value sets asynchronously / lazily off-UI-path.
- No interstitial ad is requested or shown on cold launch (`AdMobInterstitialHost.ensureInitialized` waits until `canRequestAds` and `interstitialEnabled` resolve, and interstitials only show on explicit task completion cooldown >= 120s floor / 300s default).

## 2. Firestore Listener Lifecycle & Read Guardrails

- **Single foreground listener:** `FirestoreParentDataSource` attaches **at most 1 active `childSummaries` query listener** (`whereArrayContains("guardianUids", uid).limit(MAX_GUARDIAN_LINKS)`) while the app is unlocked and foregrounded.
- **Background detach:** `ParentAppViewModel.onBackgrounded()` schedules a 4-second grace timer (`setDataScreenActive(false)`), after which the Firestore snapshot listener detaches cleanly — producing **0 background reads**.
- **Lock / Sign-out detach:** Locking the app via `App Lock` or signing out cancels active Firestore listeners immediately.
- **Read-only guarantee:** `School Parent` performs 0 periodic polling writes and only 2 user-triggered self-link writes (`redeemLinkBatch` and `unlinkSelfFromChildSummary` in `ParentLinkCodeRepository.kt`).

## 3. Estimated Reads per Parent per Day (Estimates Only)

> **Important:** The numbers below are **estimates** based on typical usage with Firestore offline persistence enabled; actual reads depend on how frequently schools publish updates to `childSummaries` while parents have the app open.

| Scenario | Server Reads (Estimate) | Notes |
|---|---|---|
| Normal launch + 2 app opens/day, no new school updates | **0 – 2 reads/parent/day** | Firestore local cache serves `childSummaries` (`MetadataChanges.INCLUDE` resumes cheaply; offline cache suppresses unchanged docs when persistent cache delta applies). |
| Active parent opening 4 times/day on a day when teacher publishes attendance + homework + notice | **3 – 6 reads/parent/day** | Each linked child (`<= 10`, typically 1–2) is already bundled into a single denormalized `childSummaries/{childKey}` document — navigating tabs (Attendance, Fees, Results, Notices, Homework) costs **0 extra reads**. |
| Pulling down to refresh manually (`Refresh`) | **1 server read per linked child** | Uses `Source.SERVER` strictly on explicit user pull-to-refresh (`refreshNow`), throttled naturally by user action. |
| One-time Link Child flow | **2 reads + 1 batch write** | Lookup `parentLinkCodes/{code}` (1 read), optional preview or post-redeem `childSummaries` fetch (0–1 read), 1 batch write (2 doc updates inside `redeemLinkBatch`). |
| Account Deletion flow | **0 extra reads + 1 write per linked child** | Unlinks each linked `documentPath` using existing cached/loaded `ChildSummary` list (`arrayRemove`), then deletes Firebase Auth user and clears local storage. |
| Link Check Diagnostics (manual button in Profile) | **0 – 3 reads per manual run** | Bounded by `ParentReadMeter` (`MAX_READS_PER_CHECK = 3`); never runs automatically. |
