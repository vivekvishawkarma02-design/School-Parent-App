# Changelog

All notable changes to the School Parent Android app (`com.vivek.schoolparent`) are recorded in this file.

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
