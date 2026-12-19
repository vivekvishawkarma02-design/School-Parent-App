# Parent App Reliability & Privacy Audit (P21)

- **Package:** `com.vivek.schoolparent` (namespace `com.example.parent`)
- **Audit date:** 2026-12-18
- **Scope:** Local storage wipe on sign-out/account deletion (C1), unlinked child / revoked access (C2), offline behaviour (C3), process death/restore (C4), Firestore read meter & listener inventory (C5), and release hygiene (C6).

---

## C1. Local Store Inventory & Wipe Verification

| # | Store / Location | Backing Type | Cleared on Sign-Out (Before → After) | Cleared on Account Deletion (Before → After) | Notes / Fix |
|---|---|---|---|---|---|
| 1 | `PreferencesRepository` (`school_parent_prefs`) | Jetpack DataStore (`MODE_PRIVATE`) | Partial (`selected_child_id` only) → **Yes** (`clearSelectedChildId()` + `clearAllPreferences()`) | Yes → **Yes** | Includes `selected_child_id`, `last_tab_key`, `app_lock_enabled` / `app_lock_*`, `confirmed_school_*`, `link_wrong_attempts`, `link_cooldown_until_ms`, `homework_done_tokens`, `bus_route_cache_*`, `first_run_tips_dismissed`, `has_completed_first_child_link`, `ad_*` cooldowns, `language`, `theme_mode`, `vibration_enabled`, `crash_reports_enabled`, `debug_data_source_override`. |
| 2 | `NoticeUnreadStore` (`parent_notice_read_store`) | `SharedPreferences` (`MODE_PRIVATE`) | No → **Yes** (`LocalStateWiper.clearAllSessionStores`) | Yes → **Yes** | Stores read notice and diary IDs per account/child. |
| 3 | `MaskedErrorLogRegistry` (`parent_masked_error_log`) | `SharedPreferences` (`MODE_PRIVATE`) + in-memory `ArrayDeque` (max 20) | N/A (new) → **Yes** | N/A (new) → **Yes** | Also cleared via **Clear diagnostics** button in `ReportProblemSheet`. |
| 4 | `LastSyncTracker` | In-memory `@Volatile Long` | N/A (new) → **Yes** | N/A (new) → **Yes** | Cleared by `LocalStateWiper.clearDiagnosticsAndCaches()`. |
| 5 | `FirestoreParentDataSource` (`latestSummariesById`, `selectedChildPath`, listener) | In-memory `LinkedHashMap` + `StateFlow` | Yes → **Yes** (`dataSource.clearSession()`) | Yes → **Yes** | `SwitchableParentDataSource.clearSession()` delegates to Firestore source. |
| 6 | `ParentReadMeter` | In-memory volatile counters | No → **Yes** (`readMeter.reset()` in `clearSession()`) | No → **Yes** | Also stops debug periodic logging job. |
| 7 | `BusDiagnosticsStore` | In-memory singleton `MutableStateFlow` | No → **Yes** (`BusDiagnosticsStore.reset()`) | No → **Yes** | Previously retained `*tail4` child/bus suffix until lazily overwritten. |
| 8 | `SchoolLookupDiagnosticsStore` | In-memory singleton `MutableStateFlow` | UI-only → **Yes** (`SchoolLookupDiagnosticsStore.reset()`) | UI-only → **Yes** | Previously cleared only via `AddChildFlowViewModel.onSignedOut()`, not direct `vm.signOut()` or `AccountDeletionCoordinator`. |
| 9 | `AdDiagnosticsRegistry` | In-memory singleton `MutableStateFlow` | No → **Yes** (`AdDiagnosticsRegistry.replace(AdDiagnosticsSnapshot())`) | No → **Yes** | Display-only diagnostics snapshot; ad policy & frequency logic untouched. |
| 10 | `DemoJoinedChildrenRegistry` | In-memory singleton `MutableStateFlow` | UI-only → **Yes** (`DemoJoinedChildrenRegistry.clear()`) | UI-only → **Yes** | Now cleared centrally in `LocalStateWiper`. |
| 11 | `InMemoryAvatarCache` (`ChildAvatarImage.kt`) | In-memory LRU (`LinkedHashMap`, max 24 bitmaps keyed by HTTPS URL) | No → **Yes** (`clearChildAvatarCache()`) | No → **Yes** | Previously kept decoded child avatar bitmaps & URLs in RAM until process death. |
| 12 | `AppLockStateMachine` + `SavedStateHandle` (`KEY_SELECTED_CHILD_ID`, `KEY_LAST_TAB`) | In-memory + Android `Bundle` | Yes → **Yes** (`resetLocalSessionState()`) | Yes → **Yes** | Verified in `ParentAppViewModel.resetLocalSessionState()`. |
| 13 | Firestore SDK persistent cache (`PersistentCacheSettings` in `ParentFirestoreProvider.kt`) | SDK-managed SQLite | **No** (see unfixed #1) | **No** (see unfixed #1) | Requires `terminate()` + `clearPersistence()`; Account B UI cannot read Account A docs because queries filter `whereArrayContains("guardianUids", uid)` and `latestSummariesById` is cleared. |
| 14 | `BusTrackingController` in-memory `cachedRoute` / `cachedBoarding*` | ViewModel in-memory | Via UI `LaunchedEffect` (`selectedChild = null`) | Via UI `LaunchedEffect` | Cleared when `SchoolParentApp` updates `BusTrackingViewModel` with `selectedChild = null`. |
| 15 | App-created `filesDir` / `cacheDir` / Room / SQLite | None | N/A | N/A | Zero `openFileOutput`, `filesDir`, `cacheDir`, Room, or SQLite calls in `app/src/main/java`. |

---

## C2. Unlinked Child / Revoked Access (Server-Side)

- **Observed paths in `FirestoreParentDataSource.kt`:**
  - `handleServerFailure` maps `PERMISSION_DENIED` to `Error(DataErrorKind.PERMISSION_DENIED)` after clearing `latestSummariesById`.
  - `handleSelectedChildSnapshot` removes the child when `snapshot.exists() == false`, when `currentUid !in guardianUids`, or on `PERMISSION_DENIED` (emitting `Success(emptyList(), removedChildCount = 1)` or `Error(PERMISSION_DENIED)` when no children remain).
  - Neither path leaves `childrenState` stuck in `Loading` or `isFirstLoadPending = true`.
- **Gaps fixed in P21:**
  1. Added `hasUnlinkedChildNotice` on `ParentUiState`, set when a previously linked session transitions to `Error(PERMISSION_DENIED)` or empty `Success` with `removedChildCount > 0` (or non-cache empty after having a child/persisted child ID), and cleared on non-empty `Success`, `requiresAppUpdate`, or sign-out.
  2. `HomeScreen`, `LearningHubScreen`, and `MainPortalContent` (for Attendance, Fees, Results, Notices) now render a calm `EmptyState` (`child_unlinked_state`) with `"यह बच्चा अब लिंक नहीं है"` / `"This child is no longer linked"` and a single `"दोबारा लिंक करें"` / `"Link again"` action opening the add-child flow.
  3. `LearningHubScreen` switched from generic `ErrorState` to `DesignDataErrorState`, and `DesignDataErrorState` now supports an optional `onRelink` action for `PERMISSION_DENIED`.

---

## C3. Offline Behaviour Matrix

- **Offline with cached children (`canBrowseCachedOffline = true`):**
  - **5 primary tabs** (`HomeScreen`, `LearningHubScreen`, `AttendanceScreen`, `FeesScreen`, `NoticesAndDiaryScreen`): all show cached content + `OfflineBanner` (now wired with an explicit **Retry** button calling `onRefresh` in P21) + pull-to-refresh. None go blank.
  - **7 data sub-screens** (`HomeworkScreen`, `CurriculumScreen`, `LibraryScreen`, `ResultsScreen`, `TimetableScreen`, `SchoolCalendarScreen`, `BusTrackingScreen`): all render cached content + `OfflineBanner`. None go blank.
  - **3 utility/detail sub-screens** (`ProfileSettingsScreen`, `LinkCheckScreen`, `NoticeDiaryDetailScreen`): intentionally omit `OfflineBanner` (Profile works locally, Link Check renders an explicit `Offline` chip, Detail renders the already-loaded item).
- **Offline with no cached children (`children.isEmpty()`):**
  - `OfflineBlockingDialog` displays with a single Retry button. Fixed in P21 so if `viewModel.refreshConnectivity()` returns `true` and `childrenState is ScreenDataState.Error`, it also calls `viewModel.retryLoad()`.

---

## C4. Process Death & Restore

- **Selected tab (`currentTab`):** Persisted to both `SavedStateHandle[KEY_LAST_TAB]` and `PreferencesRepository.setLastTabKey`, restored immediately from `SavedStateHandle` in `ParentAppViewModel` init and via DataStore on cold start. `MainPortalContent` also wraps each tab in `rememberSaveableStateHolder()`.
- **Selected child (`selectedChildId`):** Persisted to both `SavedStateHandle[KEY_SELECTED_CHILD_ID]` and `PreferencesRepository.setSelectedChildId`, restored in init, `startObservingChildren`, and `handleLoadState`.
- `MainActivity` obtains `ParentAppViewModel` via `by viewModels()`, which automatically injects `SavedStateHandle`.
- Minor non-critical fields not saved across process death are listed under unfixed findings (#3).

---

## C5. Firestore Read Meter & Listener Inventory

- **`ParentReadMeter` wiring:** Active in `FirestoreParentDataSource` (`onCacheFetch`, `onServerFetch`, `onListenerAttached`, `onListenerDetached`, `onSnapshotReceived`, `startPeriodicLogging`, `stopPeriodicLogging`, and now `reset()` in `clearSession()`) and passed to `ParentLinkCoordinator`.
- **`addSnapshotListener` inventory (2 total across `app/src/main/java`; untouched in P21):**
  1. `data/FirestoreParentDataSource.kt:133` — single selected child document (`db.document(cleanPath).addSnapshotListener`). At most 1 active listener; detached on background (4 s grace delay), app lock, child switch, sign-out, account deletion, `PERMISSION_DENIED`, and `onCleared()`. Bounded by document count and lifecycle, without a hard foreground wall-clock cap.
  2. `bus/BusLiveReader.kt:61` — single `organisations/{orgId}/busLive/{busKey}` document. Gated by `bus_live_enabled_parent` (default `false`), Firestore mode, Bus screen visibility, foreground, unlocked state, online state, and a hard wall-clock timeout `bus_live_max_listen_minutes` (default 30 min, clamped 5–120 min).
- **One-shot queries / periodic refresh (untouched in P21):**
  - `FirestoreParentDataSource.kt:79-81`: one-shot `collectionGroup("childSummaries").whereArrayContains("guardianUids", guardianUid).get(source)` (no `.limit(...)`).
  - `BusTrackingViewModel.kt:430-438`: periodic boarding refresh every `bus_status_refresh_sec` (default 60 s, min 30 s) while Home is visible, foreground, unlocked, and `bus_live_enabled_parent == true` (capped at <= 3 gets per refresh by `ChildBusStatusReader`).

---

## C6. Release Hygiene Scan (`app/src/main`)

- `printStackTrace`: **0** matches.
- `http://` (excluding XML schema namespaces `schemas.android.com` / `www.w3.org`): **0** matches.
- `Log.(v|d|i|w|e|wtf)(`: **5** total calls across 4 files:
  1. `ads/AdManager.kt:411` — `Log.d` — guarded by `if (isDebugBuild)`.
  2. `ads/BannerAd.kt:137` — `Log.w` — guarded by `if (BuildConfig.DEBUG)`.
  3. `data/ParentReadMeter.kt:90` — `Log.d` — guarded by `if (!isDebugBuild) return`.
  4. `ads/AdsConfig.kt:107` — `Log.w` — **was unguarded** (`if (logWarnings)` only); fixed to `if (BuildConfig.DEBUG && logWarnings)`.
  5. `ads/AdsConfig.kt:128` — `Log.w` — **was unguarded** (`if (allFormatsEmpty && logWarnings)` only); fixed to `if (BuildConfig.DEBUG && allFormatsEmpty && logWarnings)`.
- Result: **2 → 0** unguarded `Log.` calls in `app/src/main`.

---

## Unfixed Findings (Follow-Up Backlog)

| # | Severity | Area | Finding | Why Not Fixed in P21 | Proposed Fix |
|---|---|---|---|---|---|
| 1 | **Medium** | C1 (Privacy) | Firestore SDK persistent SQLite disk cache (`PersistentCacheSettings`) is not cleared on sign-out or account deletion. | `clearPersistence()` requires calling `terminate()` and rebuilding the `FirebaseFirestore` instance across `ParentFirestoreProvider`, risking stale SDK handles and touching Firestore wiring outside P21 scope. | Recreate `ParentFirestoreProvider` lazily and await `terminate()` + `clearPersistence()` inside a coordinated sign-out/deletion flow, or evaluate switching to `MemoryCacheSettings` if offline multi-session caching is unnecessary. |
| 2 | **Low** | C1 (Auth/Session) | `CredentialManager.clearCredentialStateAsync` is not invoked on sign-out, and `NoticeUnreadStore` in-memory `_revision` in `SchoolParentApp` is only reset after `SharedPreferences` is wiped (re-read triggers when `activeUid` changes). | Auth/token logic is frozen in P21; `activeUid` already changes on sign-out/re-sign-in and `SharedPreferences` is immediately cleared. | Call `CredentialManager.clearCredentialState` in `AuthManager.signOut()` in an auth task and expose a singleton revision helper on `NoticeUnreadStore` if same-UID re-login without recomposition is ever added. |
| 3 | **Low** | C4 (State) | `subScreen`, `detailReturnSubScreen`, and `requestedNoticesSegment` in `SchoolParentApp.kt` use plain `remember` (not `rememberSaveable`), and `selectedAttendanceMonth` in `ParentAppViewModel` is not stored in `SavedStateHandle`. | C4 scopes restore to selected child and selected tab (both already restored); `DetailPayload` is not `Parcelable`. | Save lightweight non-Detail `SubScreen` route keys and `selectedAttendanceMonth` in `rememberSaveable` / `SavedStateHandle`. |
| 4 | **Low** | C5 (Read Cost) | `collectionGroup("childSummaries").whereArrayContains(...)` has no `.limit(...)`; the selected-child single-doc listener has no foreground wall-clock timeout; bus/lookup/link-check doc reads do not increment `ParentReadMeter`. | P21 forbids changing Firestore call sites or listeners. | Add a generous defensive `.limit(20)` on `childSummaries`, consider a foreground listen cap matching `BusLiveReader`, and report optional bus/lookup reads to a shared `ParentReadMeter`. |
| 5 | **Low** | C3 (UX) | `OfflineBanner` on the 7 sub-screens (`HomeworkScreen`, `CurriculumScreen`, `LibraryScreen`, `ResultsScreen`, `TimetableScreen`, `SchoolCalendarScreen`, `BusTrackingScreen`) does not pass `onRetry` (only the 5 primary tabs pass `onRetry = onRefresh`; sub-screens still have pull-to-refresh). | Kept P21 diff minimal; pull-to-refresh remains available on all sub-screens. | Pass `onRetry = onRefresh` (or `onRetry`) to `OfflineBanner` in those 7 sub-screens. |
| 6 | **Low** | C3 (UX) | When offline and refreshing, `SchoolParentApp.onRefresh` calls `designFeedback.showError` and `viewModel.refreshData()` also posts an error banner (safe because `replaceActive = true`, one banner shown at a time). | Harmless visual duplicate replaced synchronously; avoids altering `ParentAppViewModel.refreshData()`. | Consolidate offline refresh feedback into a single caller. |
| 7 | **Low** | C6 / Docs | `permission_denied_title` and `permission_denied_body` remain legacy bilingual strings (`"Account Not Linked • अकाउंट जुड़ा नहीं है"`), and `docs/RELEASE_CHECKLIST.md:22` references `PG` ad rating while `AdManager.kt:122` enforces `MAX_AD_CONTENT_RATING_G` (matching `PLAY_DATA_SAFETY.md`). | Existing test `FirestoreParentDataSourceAndContractTest` asserts the exact string `"Account Not Linked • अकाउंट जुड़ा नहीं है"`, and `RELEASE_CHECKLIST.md` edit was deferred. | Split `permission_denied_title`/`body` into pure single-language Hindi/English alongside updating that test, and align `RELEASE_CHECKLIST.md:22` to `G`. |
