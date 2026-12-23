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

| # | Severity | Area | Finding | Status (P22) | Resolution / Notes |
|---|---|---|---|---|---|
| 1 | **Medium** | C1 (Privacy) | Firestore SDK persistent SQLite disk cache (`PersistentCacheSettings`) is not cleared on sign-out or account deletion. | **Resolved (P22)** | `ParentFirestoreProvider` now uses `ActiveFirestoreListenerRegistry` + `FirestoreCacheLifecycleController` to detach listeners, call `terminate()`, call `clearPersistence()`, clear the reference, and rebuild lazily with the existing named DB and `PersistentCacheSettings`. Failed wipes persist a `MODE_PRIVATE` retry flag retried on next launch before Firestore creation. Real-device Firebase SDK check remains recommended. |
| 2 | **Low** | C1 (Auth/Session) | `CredentialManager.clearCredentialState` cleanup on sign-out and `NoticeUnreadStore` revision. | **Resolved (P22)** | `AuthManager.signOut()` invokes `CredentialManager.clearCredentialState` safely via `clearCredentialStateSafely` (failures swallowed cleanly). Sign-in flow untouched. |
| 3 | **Low** | C4 (State) | `subScreen`, `detailReturnSubScreen`, `requestedNoticesSegment`, and `selectedAttendanceMonth` not persisted across process death. | **Resolved (P22)** | Persisted via `ParentNavigationStateViewModel` / `ParentTransientNavCodec` (`Detail` falls back to `detailReturnSubScreen`, no payload serialized) and `SavedStateHandle[KEY_SELECTED_ATTENDANCE_MONTH]`. `KEY_LAST_TAB` and `KEY_SELECTED_CHILD_ID` untouched. |
| 4 | **Low** | C5 (Read Cost) | Missing `.limit(...)` on `childSummaries`, no foreground cap on selected-child listener, unmetered bus/lookup/link-check reads. | **Resolved (P22)** | Added defensive `.limit(50)` (`MAX_CHILD_SUMMARIES_LIMIT`, generous for joint families), `30 min` foreground listener cap (`DEFAULT_MAX_FOREGROUND_LISTEN_MS`, matching `BusLiveReader`), and `ParentReadMeter.onAuxiliaryServerRead(...)` for bus, school lookup, and link-check reads. |
| 5 | **Low** | C3 (UX) | `OfflineBanner` on the 7 sub-screens did not pass `onRetry`. | **Resolved (P22)** | Wired `onRetry = onRefresh` on `HomeworkScreen`, `CurriculumScreen`, `LibraryScreen`, `ResultsScreen`, `TimetableScreen`, and `SchoolCalendarScreen`; added `onRetry` param on `BusTrackingScreen` wired to `callbacks.onBusTapToContinue`. |
| 6 | **Low** | C3 (UX) | Duplicate offline refresh feedback (`replaceActive = true`, harmless). | Deferred | Low-impact cosmetic overlap; avoids changing `refreshData()` semantics. |
| 7 | **Low** | C6 / Docs | Legacy bilingual `permission_denied_title`/`body` and outdated `PG` rating in `RELEASE_CHECKLIST.md:22`. | **Resolved (P22)** | Split `permission_denied_title`/`body` into pure single-language Hindi/English (matching test updated) and aligned `RELEASE_CHECKLIST.md:22` to `MAX_AD_CONTENT_RATING_G`. |

## P22 Additional Hygiene Notes
- Removed all 3 `!!` lines (5 operators) from `app/src/main` (`DisplayFormatters.kt:199`, `BusModels.kt:83`, `BusModels.kt:132`). Remaining `!!` count (excluding `!!=`) is **0**.
- `ParentReadMeter.shared.reset()` is now invoked in `LocalStateWiper.clearDiagnosticsAndCaches()`.

---

## P23: `orgCodes` Doc ID Alignment & External Audit Verification

### Findings & Fix (Parts 1 & 2)
- **Confirmed bugs before P23:**
  1. `SchoolCodeNormalizer.MAX_LENGTH` (`SchoolCodeLookup.kt:34`) was `16`, rejecting valid longer school codes up to Main's `30`-char rule.
  2. `FirebaseSchoolLookupClient.lookupSchoolByCode` (`SchoolCodeLookup.kt:159-161`) read `db.collection("orgCodes").document(cleanCode)` with an **UPPERCASE** doc id, while Firestore doc ids are case-sensitive and Main's `orgCodes/{I}` rule (`n2`) expects lowercase `[a-z0-9][a-z0-9-]{2,28}[a-z0-9]` (`4..30` chars).
- **Flow dependency on `orgCodes` (`docs/PARENT_JOIN_FLOW_V2.md`):**
  - Step 1 (**School code** lookup) performs one `get(Source.SERVER)` on `orgCodes/{docId}`.
  - Full token (**`<orgId>~<CODE>`** via Step 2 paste or **Advanced / I have a full link code**) bypasses `orgCodes` completely.
- **Changes applied:**
  - `SchoolCodeNormalizer.MAX_LENGTH`: `16` → `30` (`MIN_LENGTH = 4`, uppercase `[A-Z0-9]` display preserved).
  - Added `orgCodeDocId(normalized)` (`Locale.US` lowercase) and used it directly before `.document(docId)` in `FirebaseSchoolLookupClient` (Firestore call-site count unchanged at `44`).
  - Updated `16` → `30` in `school_code_helper`, `add_child_faq_body`, and `link_error_school_invalid_format` (`values/strings.xml`, `values-en/strings.xml`) and `docs/PARENT_JOIN_FLOW_V2.md`.
  - Added rule-mismatch diagnostic hint (`link_check_school_permission_rule_hint`) in `LinkCheckScreen` and `SchoolLookupDiagnosticSnapshot.toShareableSummary()` when `PERMISSION_DENIED` / `E-LINK-02` occurs (zero new reads).
- **Known limitation (Main-side):** Because `SchoolCodeNormalizer.normalize` strips hyphens (`-`), any hyphenated `orgCodes` doc id on Main cannot be resolved via Step 1 school-code lookup.

### External Audit Claims (Part 3 — Read-Only Check, No Code Changed)

| # | Claim | Verdict | Code Evidence | Recommendation (Not Applied) |
|---|---|---|---|---|
| 1 | `busRoutes` / `busLive` / `childBusStatus` parsers match Main's contract | **आंशिक (Partial)** | `docs/PARENT_DATA_CONTRACT_V1.md` is absent; this repo has `docs/PARENT_DATA_CONTRACT.md:180-195` and `docs/PARENT_BUS_FEATURE.md:83-101`. `BusParsers.kt:30-107` (`busLive`), `:118-175` (`busRoutes`), `:202-242` (`childBusStatus`), and `ChildBusStatusReader.kt:93-106` match the documented fields plus v1.1 (`statusCode`, `statusNoteCode`, `ABSENT`, `_M`/`_E`) and strip sensitive keys (`BusParsers.kt:19-28`), while also accepting extra legacy aliases and falling back to `morningStops` when `eveningStops` is empty. Main's repo is not in this workspace for direct producer comparison. | Update `docs/PARENT_DATA_CONTRACT.md:190-194` to match `PARENT_BUS_FEATURE.md` v1.1 fields (`statusCode`, `statusNoteCode`, `ABSENT`, `_M`/`_E`). |
| 2 | When is `FLAG_SECURE` applied (with App Lock or always)? | **केवल App Lock लॉक होने पर (Only while locked)** | `MainActivity.kt:70-80`: `shouldSecureWindow = uiState.currentScreen == AppScreen.MAIN && uiState.appLock.isLocked`. Cleared whenever unlocked or disposed (matches `docs/RELEASE_CHECKLIST.md:26`). | Explicitly record whether unlocked receipts/timetable should remain screenshot-able, or extend `FLAG_SECURE` if stricter privacy is desired. |
| 3 | `USE_FIRESTORE_DATA_SOURCE` fallback in release when Remote Config is missing | **सही (False / Demo fallback)** | `app/build.gradle.kts:152` sets `USE_FIRESTORE_DATA_SOURCE = false` in `release`. `ParentFeatureFlags.kt:22,122,129-140,176-188` falls back to `BuildConfig.USE_FIRESTORE_DATA_SOURCE` (`false`), and `ParentViewModelHelpers.kt:286` evaluates `BuildConfig.USE_FIRESTORE_DATA_SOURCE \|\| remoteUseFirestoreFlag`. | Persist last-known Remote Config value or switch release default to `true` once live rollout is confirmed, so transient RC failures don't fall back to Demo mode. |

---

## P24: Release Default Data Source, Remote Config Fallback & Missing-Firebase Handling

### Changes Applied (Parts 1–4)
- `app/build.gradle.kts:152`: flipped release `USE_FIRESTORE_DATA_SOURCE` from `"false"` to `"true"` (debug line `:166` untouched).
- `ParentFeatureFlags.kt`: added pure-Kotlin `resolveUseFirestoreFromRemoteConfig(...)`; `VALUE_SOURCE_REMOTE` (current fetch or SDK's last activated cached value) is authoritative so remote `false` works as a kill switch even when `BuildConfig.USE_FIRESTORE_DATA_SOURCE` is `true`, and never-fetched defaults fall back to `BuildConfig.USE_FIRESTORE_DATA_SOURCE`. Missing `FirebaseApp` sets `fetchSucceeded = false, firebaseAppMissing = true` without dropping release onto fake data.
- `ParentViewModelHelpers.kt:286`: `resolveTargetUseFirestore` uses `remoteUseFirestoreFlag` directly (removing `BuildConfig || ...`) while keeping `if (isDemoUser) return false` and debug `AUTO/FAKE/FIRESTORE` override intact.
- `ParentDataSource.kt` / `FirestoreParentDataSource.kt` / `MaskedErrorLog.kt` / `DesignExtras.kt` / `LiquidGlass.kt` / `SplashAndSignInScreen.kt`: added `DataErrorKind.NOT_CONFIGURED` (`E-CFG-01`) showing `"ऐप का सेटअप अधूरा है, कृपया स्कूल से संपर्क करें।"` / `"App setup is incomplete. Please contact your school."` without crashing or showing fake data; demo path (`DEMO01`, `demo_org_public`, `DEMO_CHILD_CODE`) stays working.
- `values/strings.xml`, `values-en/strings.xml`, `ProfileSettingsScreen.kt`: localized `demo_badge` (`"डेमो डेटा"` / `"Demo data"`) and removed the duplicate second `DemoBadge()` inside the Profile user card row (top header already shows it).
- `docs/PARENT_DATA_CONTRACT.md` & `docs/RELEASE_CHECKLIST.md`: aligned bus contract v1.1 (`statusCode`, `statusNoteCode`, `ABSENT`, `_M`/`_E`, 8 stripped keys, `120` caps) and updated release checklist line 10.
- `ParentAppViewModel.kt` unchanged (`1,409` lines); Firestore call-site count unchanged (`44` lines / `45` matches).

### Part 5 — `FLAG_SECURE` Analysis (Read-Only, No Code Changed)
- **Current behavior (`MainActivity.kt:70-80`):** `FLAG_SECURE` is enabled only when `currentScreen == AppScreen.MAIN && appLock.isLocked`; cleared when unlocked and on dispose.
- **Risks while unlocked:**
  - Any user/app holding the phone while unlocked (or recent-apps preview thumbnail in Android OS switcher before App Lock re-engages) can capture fee receipts, marksheets, attendance, timetable, or bus stop details.
  - Note: actual live screenshots require physical access to the unlocked device; remote apps still need user-granted MediaProjection/accessibility permission.
- **Costs of always-on `FLAG_SECURE`:**
  - Parents legitimately screenshot fee receipts, exam results, timetables, holiday calendars, or homework to share on family WhatsApp groups or print — blocking screenshots creates support friction and makes user-initiated bug-report screenshots impossible.
- **Estimated effort for an optional Transport-style "Screen protection" toggle (default OFF):**
  - **Small (~2–4 hours, ~60–90 lines across 5 files):** 1 DataStore boolean pref (`PreferencesRepository.kt`), 1 toggle row in `ProfileSettingsScreen.kt`, 2 `hi`/`en` string pairs, 1 boolean read in `MainActivity.kt` (`shouldSecureWindow = isLocked || screenProtectionEnabled`), and 1 Robolectric/unit test.

---

## P25: Printed-Slip Link-Code UX, Monotonic Cooldown & Offline Behavior

### Changes Applied
- **Slip-code alphabet alignment (`ParentLinkCodeRepository.kt`):**
  - Aligned `LinkCodeValidator` from legacy Crockford (`I, L, O, U` excluded) to Main's printed-slip alphabet `ABCDEFGHJKLMNPQRSTUVWXYZ23456789` (**excludes `0, 1, I, O`; allows `L, U`**). Demo bypass (`DEMO_CHILD_CODE = "DEMOCHILD1"`) remains evaluated before slip validation so demo mode continues working.
  - Added `LinkCodeValidator.formatSlipCodeInput(...)` (cleans lowercase/spaces/hyphens/underscores/zero-width chars, folds full-width & Devanagari digits, caps bare slip codes at `8` chars, displays grouped as `"XXXX XXXX"`). Full tokens (`<orgId>~<CODE>`) remain preserved via `LinkCodeValidator.normalizeInput(...)`.
  - Updated `link_child_error_ambiguous` to `"इस कोड में 0, 1, I, O नहीं होते — पर्ची दोबारा देखें।"` / `"This code never uses 0, 1, I, or O — please check the slip again."` — checked **before** any Firestore read.
- **School-code hyphen hint & setup-incomplete mapping (`SchoolCodeLookup.kt`, `TwoStepAddChildComponents.kt`):**
  - Kept `SchoolCodeNormalizer.MAX_LENGTH = 30` (supports 8-char new codes and up to 28-char older codes).
  - Added `SchoolCodeNormalizer.hasHyphen(raw)` and warning box (`school_code_hyphen_hint`) when a parent enters a hyphenated school code.
  - Mapped missing `FirebaseApp` (`IllegalStateException`) in `FirebaseSchoolLookupClient` and `FirebaseParentLinkCodeClient` to `NotConfigured` → `LinkErrorCode.SCHOOL_SETUP_INCOMPLETE` (`E-CFG-01`, reusing P24's setup-incomplete code) without logging any code values.
- **Client-side escalating cooldown — mistake prevention only (`LinkCodeRateLimiter`, `PreferencesRepository.kt`, `AddChildFlowViewModel.kt`):**
  - **Important:** This cooldown is a client-side mistake-prevention helper only; real brute-force protection and code validation are enforced server-side in Firestore Security Rules / Main backend.
  - **What counts vs. what does NOT count:** Only server-verified wrong codes (`LinkCodeLookupResult.NotFound` / missing summary `LinkSummaryPreview.NotFound`) increment the counter. **`Expired`, `AlreadyUsed`, `Revoked`, `Offline`, `NotConfigured` (`E-CFG-01`), permission errors, and pre-Firestore `0/1/I/O` or format typos do NOT increment the counter**, so a genuine parent holding an old/used/revoked slip or hitting connectivity/setup issues is never locked out.
  - After `5` consecutive wrong codes: `60s → 5 min → 30 min` (capped at `30 min`). Persisted atomically in DataStore (`link_wrong_attempts`, `link_cooldown_tier`, `link_cooldown_anchor_elapsed_ms`, `link_cooldown_duration_ms`). Reset to `0` on successful link.
  - **Monotonic clock (`SystemClock.elapsedRealtime()`):** Wall-clock (`System.currentTimeMillis()`) changes forward or backward have **zero** effect on active cooldowns.
  - **Reboot behavior:** If the device reboots during an active cooldown, `elapsedRealtime()` resets below `anchorElapsedMs`. `LinkCodeRateLimiter.needsRebootReanchor` detects this and re-anchors `anchorElapsedMs = elapsedNowMs` so remaining wait is bounded safely by the persisted tier duration (`<= 30 min`) — never stuck forever and never silently bypassed.
  - UI disables submit button during cooldown, ticks down live on screen only while visible, and exposes polite accessibility text (`"X सेकंड बाद दोबारा"` / `"Try again in X seconds"`).
- **Success confirmation, second-child linking & offline retry:**
  - Confirmation message shows **only the child's first name** via `LinkCodeValidator.extractFirstName(...)` (`"%1$s जुड़ गया"` / `"%1$s linked"`), never fees/marks/phone/other child info.
  - Parents with 1+ linked children can add another child via **Profile → बच्चा जोड़ें / Add child** (`profile_add_child_button`) or **Home child switcher sheet → बच्चा जोड़ें** (`child_switcher_add_button`). Confirmed school is remembered for Step 2 with `"स्कूल बदलें"` / `"Change school"` available; on success the app navigates Home, refreshes, and auto-selects the new child.
  - Offline attempts never queue writes silently; Step 1, Step 2, and Advanced flows all display explicit offline Retry buttons.
- **Unchanged (per scope):** `FLAG_SECURE` / `"Screen protection"` was NOT modified (read-only note in P24 remains authoritative). `ParentAppViewModel.kt` untouched (`1,408` lines); Firestore call-sites unchanged (`44` lines / `45` matches); permissions unchanged (`3`).
