# School Parent — UI Screen Migration Status

## 5-Tab Navigation Map

| Tab Position | Hindi Label | English Label | Route Key | Primary Screen / Hub Contents |
| --- | --- | --- | --- | --- |
| 1 | होम | Home | `HOME` | `HomeScreen` (greeting, child switcher, Today 2×2 stats, fee due banner, highlights) |
| 2 | पढ़ाई | Learning | `LEARNING` | `LearningHubScreen` → Homework, Syllabus, Timetable, School Calendar, Results, Library |
| 3 | हाज़िरी | Attendance | `ATTENDANCE` | `AttendanceScreen` |
| 4 | फ़ीस | Fees | `FEES` | `FeesScreen` |
| 5 | सूचनाएँ | Notices | `NOTICES` | `NoticesAndDiaryScreen` |

Top-right header opens `ProfileSettingsScreen` via the profile icon (the language switcher lives exclusively inside Profile → Preferences).

## Screen Status Table

| Screen File | Status | Notes |
| --- | --- | --- |
| `HomeScreen.kt` (+ `HomeComponents.kt`, `CurriculumAndLibraryHomeCards.kt`, `LearningHomeCards.kt`, `FirstRunTipsCard.kt`) | Migrated (UI-P1 / UI-P2) | Greeting header, single tappable child card + `ChildSwitcherBottomSheet`, Today 2×2 `StatCard` grid, fee due banner, `HomeFirstRunTipsCard` (one-time after first real child link), `DesignUpdateRequiredCard`, `DesignDataErrorState`, `DesignStatusChip`, and tokenized home summary cards. |
| `LearningHubScreen.kt` | Migrated (UI-P1 / UI-P2) | Hosts Homework, Syllabus, Timetable, School Calendar, Results, and Library; `DesignUpdateRequiredCard`, `SkeletonCard`, `EmptyState`, `ErrorState`, `OfflineBanner`, pull-to-refresh. |
| `ProfileSettingsScreen.kt` (+ `ProfileSettingsSections.kt`) | Migrated in UI-P1 | Grouped `SectionHeader`s, language toggle exclusive to Profile → Preferences, vibration toggle, placeholder-safe legal/support links, `ConfirmDialog`. |
| `AttendanceScreen.kt` | Migrated in UI-P2 | `ScreenScaffold`, `OfflineBanner`, `ProgressRing`, `InfoCard`, absent-days list, `FormModalSheet` day detail, `DesignLoadingSkeletonList` / `DesignDataErrorState` / `EmptyState`. |
| `FeesScreen.kt` | Migrated in UI-P2 | `ScreenScaffold`, `OfflineBanner`, `StatCard` totals, `DesignStatusTimeline` installments, `FormModalSheet` receipt detail, `DesignKeyValueRow`, `nowMsProvider` wiring. |
| `NoticesAndDiaryScreen.kt` | Migrated in UI-P2 | `ScreenScaffold`, `OfflineBanner`, `DesignSegmentButton`, `FormField` search, filter chips, attachment chips, `InfoCard` rows, shared loading/empty/error states. |
| `NoticeDiaryDetailScreen.kt` | Migrated in UI-P2 | `ScreenScaffold`, `InfoCard`, `DesignStatusChip`, tokenized detail layout and share button. |
| `HomeworkScreen.kt` (+ `HomeworkComponents.kt`) | Migrated in UI-P2 | `ScreenScaffold`, `OfflineBanner`, `FormField` search, subject/kind filters, `EmptyState` with clear-filters CTA, `InfoCard` items, `DesignStatusChip`. |
| `TimetableScreen.kt` | Migrated in UI-P2 | `ScreenScaffold`, `OfflineBanner`, day/week `DesignSegmentButton`, `InfoCard` period cards, `DesignStatusChip`, live-ticker opt-out for tests. |
| `SchoolCalendarScreen.kt` | Migrated in UI-P2 | `ScreenScaffold`, `OfflineBanner`, tokenized month grid & legend, `FormModalSheet` event detail, `DesignStatusChip`. |
| `CurriculumScreen.kt` | Migrated in UI-P2 | `ScreenScaffold`, `OfflineBanner`, `InfoCard`, `ProgressRing`, `DesignStatusChip`, shared loading/empty/error states. |
| `LibraryScreen.kt` | Migrated in UI-P2 | `ScreenScaffold`, `OfflineBanner`, `InfoCard` loan cards, `DesignStatusChip`, pending fine card, shared states. |
| `ResultsScreen.kt` | Migrated in UI-P2 | `ScreenScaffold`, `OfflineBanner`, `results_trend_chip` (`DesignStatusChip`), `FormModalSheet` marks sheet, `DesignKeyValueRow`, optional `onBack`. |
| `BusTrackingScreen.kt` (+ `BusContractV11Components.kt`) | Migrated in UI-P2 / Updated in P-bus | `ScreenScaffold`, `OfflineBanner`, `InfoCard`, `DesignStatusChip`, `PrimaryButton` / `SecondaryButton`, tokenized route card, all `!!` removed; `bus_contract_v11_enabled_parent` (default `false`) gates shift boarding cards, `busLive` operational status banners, and `ENDED` badge/coordinate suppression. |
| `SplashAndSignInScreen.kt` | Migrated in UI-P2 | Safe-drawing insets preserved, `InfoCard`, `SecondaryButton`, `DesignTokens.Radius` tokens; auth logic untouched. |
| `TwoStepAddChildComponents.kt` | Migrated in UI-P2 | `FormField`, `SecondaryButton`, `AppTextButton`, `DesignStatusChip`, `ShortDialog` for `TwoStepAddChildDialog` and `SchoolConfirmationDialog` (no nested scroll or card-in-card). |
| `LinkChildComponents.kt` | Migrated in UI-P2 | `FormField` (with `supportingTextTestTag`), `InfoCard`, `SecondaryButton`, `ShortDialog` for `AddChildDialog`, `ConfirmDialog`, `OfflineCachedDataBanner` delegated to `OfflineBanner`. |
| `LinkCheckScreen.kt` | Migrated in UI-P2 | `ScreenScaffold(applyImePadding = true)`, `InfoCard`, `FormField`, `DesignStatusChip`, `SecondaryButton`. |
| `AppLockScreen.kt` | Migrated in UI-P2 | `InfoCard`, `PrimaryButton`, `SecondaryButton`, tokenized radii and accessibility semantics preserved. |
| `AboutAndLegalScreens.kt` | Migrated in UI-P2 | `ScreenScaffold`, `InfoCard`, `ListItemRow` for open-source licenses, tokenized support contact row with sanitized `safeEmail`. |
| `LegalAndDeletionScreens.kt` | Migrated in UI-P2 | `ScreenScaffold`, `InfoCard`, `PrimaryButton` / `SecondaryButton` / `DestructiveButton`, `ConfirmDialog`, tokenized `StatusMessageBox`. |
| `OfflineBlockingDialog.kt` | Migrated in UI-P1 | Uses `ShortDialogSurface` with `decorFitsSystemWindows = true` and `40%` dim scrim (intentionally retains `Dialog` wrapper for system-window fit). |
