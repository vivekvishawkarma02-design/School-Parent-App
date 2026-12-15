# School Parent — Cold-Start Performance & Firestore Cost Notes

## 1. Cold-Start & Main Thread Behaviour

- `MainActivity.onCreate()` sets edge-to-edge system bars and immediately composes Jetpack Compose (`SchoolParentTheme` + `SchoolParentApp`) starting on the lightweight `SplashScreen`.
- **Zero blocking calls on main thread during cold start:**
  - Google UMP consent (`UmpAdConsentManager.requestConsentInfoUpdate`) executes asynchronously via callback on `MainActivity.onCreate` / launch.
  - Firebase Remote Config fetches (`FirebaseRemoteAdsConfigGateway` and `FirebaseFeatureFlagsGateway`) run inside `viewModelScope.launch` with a 10-second timeout (`DEFAULT_RC_TIMEOUT_MS`) and a 12-hour minimum fetch interval (`43,200` seconds) so cold starts after initial activation hit cached config immediately.
  - `ParentAppCheckManager.initializeIfEnabled(...)` runs after Remote Config inside the background coroutine and never blocks the splash or UI thread.
  - `ConsentManager.shared(...)` (`UmpAdConsentManager`) runs UMP consent asynchronously via callback on `MainActivity.onCreate`, blocking all Banner / Interstitial / Startup ad network requests until consent resolves cleanly.
- No interstitial ad is shown during cold launch or the first 60 seconds of a parent's first-ever session; interstitials follow a 10-minute interval (`5..120 min` Remote Config clamp) with a 60-second cross-cooldown against Startup (`AppOpenAd`) ads (`30 min` default, `10..240 min` clamp, max once per start) and exponential back-off capped at 5 tries.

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
| Bus Boarding Status (`childBusStatus/{childKey}_{yyyyMMdd}`) | **2 – 8 reads/parent/day** *(only when `bus_live_enabled_parent = true`)* | Strictly `05:00–20:00 IST` window; **30-second per-child cooldown** (`60s` Home refresh timer default, `30..300s` clamp) — 0 reads overnight or on other tabs. |
| Bus Route (`busRoutes/{busKey}`) | **0 – 1 read/session** | Cached in Jetpack DataStore keyed by SHA-256 of `orgId+busKey` for `bus_route_cache_minutes` (default `30` min, `5..240` min clamp); offline uses `"Saved route"`. |
| Live Bus Listener (`busLive/{busKey}`) | **0 background reads; bounded foreground** | Single-doc listener runs **strictly** while `BusTrackingScreen` is open, foregrounded, unlocked, and online; auto-stops at `bus_live_max_listen_minutes` (default `30` min) until **"Tap to continue"**. |

## 4. Bus Feature Remote Config Kill-Switches

- `bus_live_enabled_parent` defaults to **`false`** so bus reads stay zero until explicitly rolled out.
- `bus_live_stale_minutes` (`10`, `3..30`), `bus_live_max_listen_minutes` (`30`, `5..120`), `bus_status_refresh_sec` (`60`, `30..300`), and `bus_route_cache_minutes` (`30`, `5..240`) let operations tune Firestore read costs server-side without an app release.

