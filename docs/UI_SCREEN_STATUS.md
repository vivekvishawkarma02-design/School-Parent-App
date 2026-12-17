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

| Screen File | UI-P1 Status | Notes |
| --- | --- | --- |
| `HomeScreen.kt` (+ `HomeComponents.kt`) | Migrated in UI-P1 | Greeting header, single tappable child card + `ChildSwitcherBottomSheet` (no duplicate school strip), Today 2×2 `StatCard` grid, fee due banner, `SkeletonCard`s, `EmptyState`, `"Just updated"` caption. |
| `LearningHubScreen.kt` | Migrated in UI-P1 (new) | Hosts Homework (prominent with due/overdue badge), Syllabus, Timetable, School Calendar, Results, and Library; loading/empty/error/offline states + pull-to-refresh. |
| `ProfileSettingsScreen.kt` (+ `ProfileSettingsSections.kt`) | Migrated in UI-P1 | Grouped `SectionHeader`s (Child & account, Preferences with Language + Vibration feedback + Theme + Notifications, Security, Checks, Help, Data, Sign out, Debug-only Developer), placeholder-safe legal/support links, `ConfirmDialog` for debug test crash. |
| `LegalAndDeletionScreens.kt` | Partially migrated in UI-P1 | Replaced raw `AlertDialog` with `ConfirmDialog` and sanitized legal URLs. Full restyle in UI-P2. |
| `AboutAndLegalScreens.kt` | Partially migrated in UI-P1 | Fixed support contact to render sanitized `safeEmail` only. Full restyle in UI-P2. |
| `LinkChildComponents.kt` | Partially migrated in UI-P1 | Replaced raw `AlertDialog` with `ConfirmDialog`. Full restyle in UI-P2. |
| `TwoStepAddChildComponents.kt` | Partially migrated in UI-P1 | Migrated `SchoolConfirmationDialog` to `ShortDialog`. Full restyle in UI-P2. |
| `OfflineBlockingDialog.kt` | Partially migrated in UI-P1 | Uses `ShortDialogSurface` with `decorFitsSystemWindows = true` and `40%` dim scrim. |
| `ResultsScreen.kt` | Partially migrated in UI-P1 | Added optional `onBack` + `BackHandler` + header back button so it opens cleanly under the Learning hub; legacy `MainTab.RESULTS` still works. Full restyle in UI-P2. |
| `AttendanceScreen.kt` | Pending UI-P2 | Works unchanged on tab 3 with transparent bottom clearance. |
| `FeesScreen.kt` | Pending UI-P2 | Works unchanged on tab 4 with transparent bottom clearance. |
| `NoticesAndDiaryScreen.kt` | Pending UI-P2 | Works unchanged on tab 5 with transparent bottom clearance. |
| `NoticeDiaryDetailScreen.kt` | Pending UI-P2 | Works unchanged as detail sub-screen. |
| `HomeworkScreen.kt` (+ `HomeworkComponents.kt`) | Pending UI-P2 | Accessible from Learning hub (first card) and Home. |
| `CurriculumScreen.kt` | Pending UI-P2 | Accessible from Learning hub and Home. |
| `TimetableScreen.kt` | Pending UI-P2 | Accessible from Learning hub and Home. |
| `SchoolCalendarScreen.kt` | Pending UI-P2 | Accessible from Learning hub and Home. |
| `LibraryScreen.kt` | Pending UI-P2 | Accessible from Learning hub and Home. |
| `BusTrackingScreen.kt` | Pending UI-P2 | Accessible from Home transport card; read-only bus logic untouched. |
| `LinkCheckScreen.kt` | Pending UI-P2 | Accessible from Profile → Checks (`जाँच` / `Checks`). |
| `SplashAndSignInScreen.kt` | Pending UI-P2 | Safe-drawing insets preserved; auth logic untouched. |
| `AppLockScreen.kt` | Pending UI-P2 | Biometric / device credential lock untouched. |
