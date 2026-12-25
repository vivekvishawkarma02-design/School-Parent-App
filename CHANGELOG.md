# Changelog

All notable changes to the School Parent Android app (`com.vivek.schoolparent`) are recorded in this file.

## [P27] — 2026-12-23
- Verified real release (R8) build (`:app:assembleRelease` with temporary sandbox keystore): R8 minification and resource shrinking succeed (7.18 MB APK, 1 `classes.dex`, `mapping.txt` generated, zero missing classes); confirmed `DebugUncaughtExceptionHandler`/`DebugCrashInitProvider` stripped, `isDebugBuild` dead paths unreachable, `firebase-appcheck-debug` absent, `android:debuggable` false, and `usesCleartextTraffic="false"`. Added `-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod` in `proguard-rules.pro`.
- Created Remote Config flags register `docs/REMOTE_CONFIG_FLAGS_PARENT.md` documenting all 20 keys with in-app defaults, reading classes, pre-requisites, kill-switch effect, and safe rollout order; added `P27RemoteConfigFlagRegistryTest` locking `false` defaults for sensitive flags (`bus_live_enabled_parent`, `bus_contract_v11_enabled_parent`, `app_check_enabled`) and enforcing 100% sync between code keys and documentation.
- Added accessibility and 200% fontScale (`fontScale = 2.0f`) regression tests (`P27AccessibilityAndLargeFontTest`): caught and fixed missing `minimumInteractiveComponentSize()` and `contentDescription` on `notifications_disabled_switch` in `ProfileSettingsScreen.kt`; verified all 5 primary tabs (Home, Fees, Attendance, Bus, Profile) and TwoStepAddChildCard render without overlap or clipping with all interactive touch targets `>= 48dp`, and verified 100% string parity between Hindi (`res/values/strings.xml`) and English (`res/values-en/strings.xml`) (730 strings, 0 missing).
- Aligned Play Store listing copy (`docs/PLAY_STORE_LISTING.md`): framed Bus Live GPS tracking as a feature-flagged/companion capability enabled per school/transport partner, corrected AdMob content rating to `MAX_AD_CONTENT_RATING_G`, added `[OWNER TO CONFIRM]` tags across all Play Console declarations, and detailed the 8-screenshot plan with school-agnostic synthetic demo data (fake names "आरव शर्मा" / "Aarav Sharma", "आदर्श पब्लिक स्कूल").
- Updated `docs/RELEASE_CHECKLIST.md` with Section H (including real-phone release APK verification item).

## [P26] — 2026-12-23
- Verified `MainActivity` cold startup on Robolectric SDK 36 (`ActivityScenario`) under both zero-`FirebaseApp` and initialized fake-`FirebaseOptions` conditions (0 crashes in `main`; documented manual `FirebaseApp.initializeApp` Crashlytics mapping-ID plugin dependency + full startup audit).
- Added debug-only (`app/src/debug/` — 0 code/manifest impact on `release`) uncaught crash capture (`DebugCrashInitProvider`, `DebugUncaughtExceptionHandler`, `DebugCrashStore` writing scrubbed technical-only info to `noBackupFilesDir`, and `DebugCrashRecoveryActivity` in Hindi & English with Share + Delete `>= 48.dp` buttons, TalkBack labels, and zero Firebase/ads/DataStore usage) plus `P26StartupAndDebugCrashTest` suites.
- Added owner real-phone checklist `docs/QA_PARENT_LINK_REAL_PHONE.md` (11 plain-Hindi cases comparing before vs after Main rules deploy) and Play preparation documentation `docs/PLAY_PERMISSIONS_PARENT.md` & `docs/DATA_INVENTORY_PARENT.md` (including minors' data scope, honest account-deletion disclosure, and `[OWNER TO CONFIRM]` markers); updated `docs/RELEASE_CHECKLIST.md`.

## [P25] — 2026-12-23
- Aligned link-code validation to Main's printed-slip alphabet `ABCDEFGHJKLMNPQRSTUVWXYZ23456789` (excluding `0, 1, I, O`; allowing `L, U`) with pre-Firestore error copy (`"इस कोड में 0, 1, I, O नहीं होते — पर्ची दोबारा देखें।"` / English), added `"XXXX XXXX"` 4-4 formatting and 8-char cap for bare slip codes (preserving `<orgId>~<CODE>` and `DEMO_CHILD_CODE`), added school-code hyphen warning hint (keeping `MAX_LENGTH = 30`), and mapped missing `FirebaseApp` to `SCHOOL_SETUP_INCOMPLETE` (`E-CFG-01`, reusing P24's code) with no code values logged.
- Upgraded wrong-code client-side cooldown (mistake prevention only) to `60s → 5 min → 30 min` using monotonic `SystemClock.elapsedRealtime()` persisted in DataStore (safe against wall-clock changes and device reboots), counting only server-verified wrong codes (`NotFound`) and excluding `Expired`, `AlreadyUsed`, `Revoked`, `Offline`, `NotConfigured`, and pre-Firestore typos, with live countdown, disabled submit button, and polite TalkBack labels.
- Updated link success confirmation to show only the child's first name (`%1$s जुड़ गया` / `%1$s linked`), added offline Retry button in Advanced flow, added `P25LinkCodeExperienceTest`, and updated `docs/PARENT_RELIABILITY_AUDIT.md` and `docs/RELEASE_CHECKLIST.md`. No changes to `FLAG_SECURE`, `ParentAppViewModel.kt`, Firestore call sites (`44/45`), manifest permissions (`3`), or Gradle files.

## [P24] — 2026-12-22
- Defaulted release builds to live Firestore (`USE_FIRESTORE_DATA_SOURCE = true`), added pure-Kotlin `resolveUseFirestoreFromRemoteConfig` preserving the SDK's last activated remote value and kill switch (`remote false`), surfaced `DataErrorKind.NOT_CONFIGURED` (`E-CFG-01`) setup-incomplete copy when FirebaseApp is missing (keeping `DEMO01` demo mode working), localized `demo_badge` (`डेमो डेटा` / `Demo data`) and removed the duplicate Profile card badge, synced `docs/PARENT_DATA_CONTRACT.md` (Bus v1.1) and `docs/RELEASE_CHECKLIST.md`, documented `FLAG_SECURE` trade-offs in `docs/PARENT_RELIABILITY_AUDIT.md`, and added `P24DataSourceDefaultTest`.

## [P23] — 2026-12-21
- Aligned `orgCodes` lookup with Main rules: raised `SchoolCodeNormalizer.MAX_LENGTH` from `16` to `30`, added `orgCodeDocId(normalized)` (`Locale.US` lowercase) for Firestore `orgCodes/{docId}` reads while keeping UI display uppercase, updated strings/docs (`4–30`) and LinkCheck `PERMISSION_DENIED` rule-mismatch hint, added `P23SchoolCodeLookupTest`, and documented Part 3 read-only audit verdicts in `docs/PARENT_RELIABILITY_AUDIT.md`.

## [P22] — 2026-12-19

### Added
- `data/ParentFirestoreProvider.kt`: `ActiveFirestoreListenerRegistry`, testable `FirestoreCacheLifecycleController`, and a `MODE_PRIVATE` pending-wipe retry flag (`prepareOnAppStart`, `retryPendingWipeIfNeeded`, `wipeOfflineCacheAndReset`) preserving the existing named database ID and `PersistentCacheSettings`.
- `ui/navigation/ParentNavigationStateSaver.kt`: `ParentTransientNavCodec` and `ParentNavigationStateViewModel` persisting `subScreen`, `detailReturnSubScreen`, and `requestedNoticesSegment` across process death (`SubScreen.Detail` never serialized to Bundle, falls back to `detailReturnSubScreen`).
- `P22ReliabilityAndWipeTest.kt`: unit and Robolectric tests for wipe ordering, failed-wipe retry flag, `clearCredentialStateSafely`, process-death navigation and attendance month restore, foreground listener cap, auxiliary `ParentReadMeter`, and source/string hygiene checks.

### Changed
- Sign-out (`ParentAppViewModel.signOut` via `executeSignOutSequence`) and account deletion (`AccountDeletionCoordinator`) now detach active Firestore listeners, `terminate()`, `clearPersistence()`, and discard the old Firestore instance; failures set a retry flag retried on next cold launch before Firestore access.
- `AuthManager.kt`: extracted `clearCredentialStateSafely` around `CredentialManager.clearCredentialState` on sign-out so failures are ignored cleanly without affecting sign-in.
- `ParentAppViewModel.kt` / `ParentViewModelHelpers.kt`: persisted `selectedAttendanceMonth` via `SavedStateHandle[KEY_SELECTED_ATTENDANCE_MONTH]` (cleared on sign-out) without touching `KEY_LAST_TAB` or `KEY_SELECTED_CHILD_ID`.
- `FirestoreParentDataSource.kt`: added defensive `.limit(50)` (`MAX_CHILD_SUMMARIES_LIMIT`), `30 min` foreground listener cap (`DEFAULT_MAX_FOREGROUND_LISTEN_MS`), and pending-wipe retry before server queries.
- `ParentReadMeter.kt` + bus/lookup/link-check readers + `LocalStateWiper.kt`: added `busReads`, `lookupReads`, and `linkCheckReads` counters via `onAuxiliaryServerRead(...)` and reset shared meter on sign-out/deletion.
- Wired `onRetry` on `OfflineBanner` across all 7 secondary sub-screens (`HomeworkScreen`, `CurriculumScreen`, `LibraryScreen`, `ResultsScreen`, `TimetableScreen`, `SchoolCalendarScreen`, `BusTrackingScreen` via `MainPortalContent.kt`).
- Removed all 3 `!!` lines (5 operators) in `DisplayFormatters.kt` and `BusModels.kt` (0 remaining in `app/src/main`).
- Split `permission_denied_title`/`body` into pure single-language Hindi/English strings (test updated) and corrected `docs/RELEASE_CHECKLIST.md:22` from `MAX_AD_CONTENT_RATING_PG` to `MAX_AD_CONTENT_RATING_G`.
- Updated `docs/PARENT_RELIABILITY_AUDIT.md`.

## [P21] — 2026-12-18

### Added
- `diagnostics/MaskedErrorLog.kt` (`MaskedErrorEntry`, `MaskedErrorLog`, `MaskedErrorLogRegistry`): non-blocking, never-throwing FIFO ring buffer (max 20 entries) backed by `MODE_PRIVATE` `SharedPreferences` (`parent_masked_error_log`), storing only timestamp, normalized error code, area tag, and scrubbed single-line hint (`<= 120` chars) with no stack traces.
- `diagnostics/SupportReportBuilder.kt` (`SupportReportInput`, `SupportReportBuilder`, `LastSyncTracker`): pure-Kotlin, API-24-safe builder emitting strictly non-PII device/app/flag/child-count/sync-age-bucket telemetry, scrubbed optional note (`<= 280` chars), and the last 20 masked error entries formatted in IST (`dd MMM yyyy, hh:mm a`).
- `diagnostics/LocalStateWiper.kt`: central helper wiping `MaskedErrorLogRegistry`, `LastSyncTracker`, `BusDiagnosticsStore`, `SchoolLookupDiagnosticsStore`, `AdDiagnosticsRegistry`, `DemoJoinedChildrenRegistry`, `InMemoryAvatarCache`, and `NoticeUnreadStore` on sign-out and account deletion.
- `ui/screens/ReportProblemSheet.kt`: `FormModalSheet`-based user-initiated report UI with privacy reassurance banner, optional scrubbed note with live counter, read-only monospace preview, **Copy**, **Share** (`mailto:` / `ACTION_SEND` with clipboard + calm info fallback on `ActivityNotFoundException`, zero network calls of our own), and **Clear diagnostics**, reporting status through `DesignFeedbackController` / `AppFeedbackHost`.
- 20 matching single-language Hindi/English string pairs in `values/strings.xml` and `values-en/strings.xml`.
- `docs/PARENT_RELIABILITY_AUDIT.md` covering C1–C6 audit results, verified store wipe matrix, listener inventory, and prioritized unfixed backlog.
- Unit, Compose UI (`320 dp`, Hindi, `fontScale = 1.3f`), and source-scan tests covering `MaskedErrorLog`, `CrashLogScrubber`, `SupportReportBuilder`, `ReportProblemSheet`, unlinked-child recovery, sign-out wipe, and release-hygiene guards.

### Changed
- `diagnostics/CrashLogScrubber.kt`: strengthened scrubbing to also redact bare/malformed `@` emails, `<orgId>~<CODE>` link tokens (and stray `~`), Firestore document paths (`organisations/`, `childSummaries/`, etc.), and 20+ character alphanumeric IDs, plus added `scrubOneLine` and `scrubNote`.
- `diagnostics/CrashReporter.kt`: hooked `recordNonFatal` to record locally in `MaskedErrorLogRegistry` before the `collectionEnabled` guard so local troubleshooting works even when "Share crash reports" is OFF.
- `data/SchoolCodeLookup.kt`, `bus/BusDiagnosticsStore.kt`, `ui/state/ParentAppViewModel.kt`, and `ui/state/ParentViewModelHelpers.kt`: added single central hooks in `LinkFlowErrorMapper.formatWithCode`, `BusDiagnosticsStore.replace` (deduplicated per newly added error code), and `ParentAppViewModel.handleLoadState` (plus `LastSyncTracker.record` on fresh Firestore-backed non-demo syncs via `ParentViewModelHelpers`).
- `MainActivity.kt`: initialized `MaskedErrorLogRegistry.init(applicationContext)` on launch (loads asynchronously on `Dispatchers.IO`).
- `ui/screens/ProfileSettingsScreen.kt` & `ui/screens/LinkCheckScreen.kt`: added the **समस्या बताओ / Report a problem** entry in a dedicated card (`profile_report_problem_card`) directly under Help & Legal and in the bottom action row of Link Check (without changing Link Check measurements), hosted and ad-suppressed by `SchoolParentApp.kt`.
- C1 wipe fixes: `ParentAppViewModel.signOut()` now also invokes `preferences?.clearAllPreferences()` and `LocalStateWiper.clearAllSessionStores`; `AccountDeletionCoordinator` invokes `clearDiagnostics`; `FirestoreParentDataSource.clearSession()` calls the new `ParentReadMeter.reset()`; `BusDiagnosticsStore.reset()` and `clearChildAvatarCache()` added.
- C2 unlinked-child & C3 offline UX: added `hasUnlinkedChildNotice` on `ParentUiState` to show a calm `"यह बच्चा अब लिंक नहीं है"` / `"This child is no longer linked"` empty state with a single re-link action across Home, Learning, and secondary tabs; added optional `onRelink` on `DesignDataErrorState` and switched `LearningHubScreen` errors to it; added optional `onRetry` on `OfflineBanner` wired to `onRefresh` on all 5 primary tabs; updated `OfflineBlockingDialog` retry to call `retryLoad()` when reconnected in error state.
- C6 release hygiene: guarded the 2 previously unguarded `Log.w` calls in `ads/AdsConfig.kt` with `BuildConfig.DEBUG &&` (ad resolution and policy unchanged).
- Updated `docs/PLAY_DATA_SAFETY.md` and `docs/PRIVACY_AND_TERMS_DRAFT.md` with factual disclosures for **Crash logs**, **Diagnostics**, and **Device or other IDs** (including Crashlytics installation identifier, device info, local masked error log, and user-initiated report, marked `वकील/CA से पुष्टि`).

## [P-bus] — 2026-12-17

### Added
- Remote Config flag `bus_contract_v11_enabled_parent` (strict default `false`) in `ParentBusConfig` (`bus/BusConfig.kt`), keeping flag-OFF behaviour identical to P18-v2.
- `BusBoardingStatus.ABSENT`, `BusLiveStatusCode` (`RUNNING`, `DELAYED`, `BREAKDOWN`, `ARRIVED`, `ENDED`), `BusLiveStatusNoteCode` (`TRAFFIC`, `TYRE`, `ENGINE`, `OTHER`), and optional `statusCode`/`statusNoteCode` fields on `BusLiveSnapshot` (`bus/BusModels.kt`).
- Canonical `childBusStatusDocId(childKey, dateKeyIst, shift)` helper and shift-aware `ChildBusStatusReader.getTodayStatus` (`_M`, `_E`, legacy fallback once per 5 minutes only when all needed shift docs are missing, hard cap 3 gets per refresh, `morning`/`evening` fields on `ChildBusStatusReadResult`).
- `ui/screens/BusContractV11Components.kt` (`BusLiveContractStatusSection`, `BusShiftBoardingCards`) built on existing `InfoCard`, `DesignStatusChip`, `StatusMessageBox`, `DesignTokens`, and `LocalReduceMotion`.
- 17 matching Hindi/English string pairs in `values/strings.xml` and `values-en/strings.xml` for shift cards, boarding chips, `busLive` operational banners, reason notes, and the `ENDED` badge.
- `BusContractV11UnitTest.kt` and `BusContractV11UiTest.kt` covering the flag, ID builder + source scan, shift-aware reader/cache/coalescing, parser safety, `ENDED` coordinate dropping, UI cards/banners (Hindi `320 dp` / `1.3x` font scale & English), and raw-enum / `Brush.` / string parity guards.

### Changed
- `BusParsers.kt`: added defensive string-only parsers for `statusCode` and `statusNoteCode` (clearing `statusNoteCode` on `ENDED`), added `ABSENT`/`NOT_COMING`/`SKIPPED` boarding parsing, and expanded `SENSITIVE_STRIPPED_KEYS` to strip `markedBy*`, `helper*`, and `driver*` identity fields.
- `BusTrackingEngine.kt` & `BusTrackingViewModel.kt`: gated `statusCode == ENDED` transition (dropping live coordinates/kinematics) and shift-aware boarding caching/selection behind `bus_contract_v11_enabled_parent`, keeping `ParentAppViewModel.kt` unchanged.
- `BusTrackingScreen.kt` & `HomeComponents.kt`: wired v1.1 status banners/badge (suppressed for `RUNNING`, `null`, and stale telemetry), `ENDED` coordinate suppression, shift boarding cards, and `ABSENT` warning chip tone.
- `ui/theme/SystemInsetsHeader.kt`: replaced `Brush.verticalGradient` in `TopStatusBarScrim` with a flat translucent tonal background (`bgColor.copy(alpha = scrimAlpha)`), bringing `Brush.` usage in `app/src/main` to 0.
- `values/strings.xml` & `values-en/strings.xml`: removed parenthetical suffixes from `link_check_ads_id_mode_test` and `link_check_ads_id_mode_real` (single language each).
- Updated `docs/PARENT_BUS_FEATURE.md` (flag, read/fallback rules, rollout order) and `docs/UI_SCREEN_STATUS.md`.

## [UI-P2] — 2026-12-16

### Added
- `ui/design/DesignExtras.kt` (`DesignLoadingSkeletonList`, `DesignKeyValueRow`, `DesignSegmentButton`, `DesignDataErrorState`, `DesignUpdateRequiredCard`) and `ui/design/DesignTimeline.kt` (`DesignStatusTimelineItem`, `DesignStatusTimeline`), keeping all `ui/design/*.kt` files under 400 lines.
- `ui/screens/ScreenViewStateMappers.kt` with pure view-state helpers (attendance absent-day extraction & date formatting, overflow-safe fee totals & installment status, capped diary filtering, exam results trend, and first-run tips visibility).
- `ui/screens/FirstRunTipsCard.kt` (`HomeFirstRunTipsCard`) showing a one-time dismissible 3-tip onboarding card on Home (switch child, learning hub, notices) after the parent's first successful real child link, backed by local-only `PreferencesRepository` flags (`firstRunTipsDismissedFlow`, `hasCompletedFirstChildLinkFlow`) and `rememberFirstRunTipsState` in `ParentShellComponents.kt` with 0 net lines added to `ParentAppViewModel.kt`.
- Matching Hindi and English string pairs in `values/strings.xml` and `values-en/strings.xml` (36 pairs) for UI-P2 labels, statuses, and first-run tips.
- `UiBatch2UnitTest.kt`, `UiBatch2ScreensTest.kt`, and `UiBatch2GuardAndEntryTest.kt`.

### Changed
- Migrated all remaining screens to `ui/design/*` (`ScreenScaffold`, `InfoCard`, `StatCard`, `DesignStatusChip`, `FormField`, `PrimaryButton`/`SecondaryButton`/`AppTextButton`/`DestructiveButton`, `ShortDialog`, `FormModalSheet`, `OfflineBanner`, shared loading/empty/error states): Attendance, Fees, Notices & Diary, Notice/Diary Detail, Homework, Timetable, School Calendar, Curriculum, Library, Results, Bus Tracking, Splash & Sign-In, Two-Step Add Child, Legacy Link Child, Link Check, App Lock, About & Licenses, and Legal & Account Deletion.
- Wired `isOffline` (and `nowMsProvider` for `FeesScreen`) from `MainPortalContent.kt` and `LearningSubScreensHost.kt`, and wired first-run tips completion (both two-step and legacy real-child linking) and dismissal from `SchoolParentApp.kt`.
- Swept remaining hardcoded colors, radii, font sizes, `LiquidGlassCard(`, `GlassErrorStateCard`/`GlassAppUpdateRequiredCard`, `OutlinedTextField(`, and bare `StatusChip(` references outside `ui/theme/` and `ui/design/` (including `AppFeedbackHost.kt`, `FloatingGlassBottomBar.kt`, `HomeScreen.kt`, `HomeComponents.kt`, `CurriculumAndLibraryHomeCards.kt`, `LearningHomeCards.kt`, and `LearningHubScreen.kt`), and localized `"अभिभावक (Demo)"` in `ParentAppViewModel.kt` to `R.string.demo_parent_name`.
- Updated `DesignTokens.kt` (added `Radius.xs/sm/md`, `TypeScale.badge/badgeLineHeight`, `Semantic.loadingScrimGlass/Opaque`), `DesignInputs.kt` (`supportingTextTestTag` on `FormField`), `docs/UI_DESIGN_SYSTEM.md`, `docs/UI_SCREEN_STATUS.md`, and `docs/INDEX.md`.
- Kept Firestore call sites unchanged, manifest permissions unchanged (`INTERNET`, `ACCESS_NETWORK_STATE`, `AD_ID`), and `bus_live_enabled_parent` / ads policy / auth / repositories (outside local-only tips prefs) untouched.

## [UI-P1] — 2026-12-16

### Added
- Shared Material 3 design system under `app/src/main/java/com/example/parent/ui/design/` (all files strictly under 400 lines): `DesignTokens.kt`, `DesignScaffoldAndBars.kt`, `DesignButtons.kt`, `DesignCards.kt`, `DesignInputs.kt`, `DesignStates.kt`, `ProgressAndTimeline.kt`, `DialogsAndSheets.kt`, `ModalSheets.kt`, and `FeedbackHost.kt`.
- Modular navigation shell files under `ui/navigation/`: `ParentRoutes.kt`, `ParentShellComponents.kt`, and `MainPortalContent.kt` (supporting `SaveableStateHolder`, `300 ms` fade + `24 dp` slide sub-screen transitions, `250 ms` tab crossfade, reduced-motion fade-only fallback, back-to-Home from non-Home tab roots, and legacy route resolution via `ParentRouteResolver`).
- New **Learning** (`पढ़ाई`) bottom tab (`LearningHubScreen.kt`) grouping Homework (prominent with due/overdue badges), Syllabus, Timetable, School Calendar, Results, and Library.
- `HomeComponents.kt` and `ProfileSettingsSections.kt` helper modules, plus `ChildSwitcherBottomSheet` for switching linked children from Home.
- `vibrationEnabledFlow` / `setVibrationEnabled` (default ON, no new permission) and first-launch `defaultDeviceLanguage` in `PreferencesRepository.kt`.
- Dependency-free internal Kotlin import checker (`scripts/check-kotlin-imports.mjs`).
- `UiFoundationUnitTest.kt` and `UiFoundationComposeAndGuardTest.kt` covering contrast ratios, feedback host replacement, tab back stack, route resolver, legal placeholder sanitization, preferences, 320 dp / `2.0x` font scale 5-tab bar, ad/bar surround transparency, single-surface dialogs/sheets, nested scroller debug guard, screen smoke tests, and static architectural guards.
- Documentation: `docs/UI_DESIGN_SYSTEM.md`, `docs/UI_SCREEN_STATUS.md`, `docs/INDEX.md`, and `CHANGELOG.md`.

### Changed
- Rearranged bottom navigation to 5 tabs: **Home | Learning | Attendance | Fees | Notices** (`होम | पढ़ाई | हाज़िरी | फ़ीस | सूचनाएँ`), moving Results under the Learning hub while preserving `MainTab.RESULTS` and legacy routes.
- Updated `FloatingGlassBottomBar.kt`: `24 dp` corner radius, `250 ms` indicator animation, hairline outline, `Surface` `shadowElevation = 3 dp` on capable devices (`0 dp` fallback) strictly on the bar pill, light haptic feedback gated by `LocalVibrationEnabled`, and 2-line label wrapping at `fontScale >= 1.6`.
- Removed `BottomClusterScrim` so the floating bar surround and `LiquidGlassAdBannerSlot` stay 100% transparent with scrolled content passing underneath.
- Slimmed `SchoolParentApp.kt` from 1,344 lines to 679 lines while leaving `ParentAppViewModel.kt` untouched at 1,406 lines.
- Refreshed `HomeScreen.kt` (removed duplicate school-name strip, added Today 2×2 `StatCard` grid, fee due banner, skeletons, empty state CTA, and `"Just updated"` caption) and `ProfileSettingsScreen.kt` (grouped `SectionHeader`s, Vibration feedback toggle, Checks and Data sections, placeholder-safe legal/support handling).
- Replaced all remaining raw `AlertDialog(` calls in `app/src/main/java` with `ConfirmDialog` / `ShortDialog` / `ShortDialogSurface` (action first, dismiss after).
- Fixed `AboutAndLegalScreens.kt` to display sanitized `safeEmail` instead of raw `supportEmail`.
- Cleaned double-language Hindi/English strings in `values/strings.xml` and `values-en/strings.xml` and added matching UI-P1 Hindi and English string keys (38 pairs).

### Test Updates (Superseded Assertions)
- `FloatingBottomBarTest.kt`: updated capable-device expected corner radius from `28.dp` to `24.dp` and `shadowElevation` from `0.dp` to `3.dp` to match the UI-P1 floating bar specification (`fallback.shadowElevation` remains `0.dp`).
- `FormattingNoiseAndBottomBarTest.kt`: replaced the `floating_bottom_bar_scrim` displayed/height assertion with `assertDoesNotExist()` to match the UI-P1 transparent bottom-cluster requirement.
- `ContrastAndAdSlotTest.kt`: updated the two Hindi label assertions from `"Developer विकल्प (Debug)"` / `"विज्ञापन सहमति क्षेत्र (Debug)"` to `"डेवलपर विकल्प"` / `"विज्ञापन सहमति क्षेत्र"` to match the UI-P1 double-language string cleanup.
- `LocalizationAndArchitectureTest.kt`: added `LearningHubScreen.kt` to `headerRequiredScreens`.
