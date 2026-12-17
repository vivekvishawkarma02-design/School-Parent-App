# School Parent — UI Design System (UI-P1 / UI-P2)

Shared, school-agnostic Material 3 design system for `com.vivek.schoolparent`. Every screen reads tokens from `com.example.parent.ui.design` and `MaterialTheme.colorScheme` so light/dark themes, Hindi line heights, font scaling up to `2.0x`, and low-RAM devices behave consistently without hardcoded school branding.

## 1. Design Tokens (`ui/design/DesignTokens.kt`)

- **Spacing (dp):** `xxs = 4`, `xs = 8`, `sm = 12`, `md = 16`, `lg = 24`, `xl = 32`, `xxl = 48`. Standard horizontal `screenMargin = 16 dp`, `buttonGap = 8 dp`.
- **Corner Radius (dp):** `xs = 8`, `sm = 10`, `md = 12`, `card = 16`, `button = 14`, `input = 14`, `indicator = 20`, `floatingBottomBar = 24`, `dialog = 28`, `sheet = 28`, `chip = 999`, `skeleton = 10`.
- **Elevation (dp):** `none = 0`, `low = 1`, `medium = 3`, `high = 6`.
- **Type Scale (sp):** `display = 28`, `headline = 22`, `title = 18`, `bodyLarge = 16`, `body = 14`, `label = 12`, `badge = 9` (`badgeLineHeight = 10`). Hindi typography multiplies line height by `1.4x` (`1.3x` for Latin) and adapts cleanly up to `fontScale = 2.0`.
- **Touch & Layout:** minimum interactive target `48 dp`, `dialogMaxWidth = 560 dp`, `dialogSideMargin = 24 dp`, `contentMaxWidth = 680 dp`, dialog/sheet dim scrim `40%` black (`SCRIM_ALPHA = 0.40f`).
- **Brand & Semantic Palette (no `Brush.` gradients):**
  - Brand primary preserved: `#095AB0` (light) / `#7CC4FF` (dark).
  - Semantic roles: `success`, `warning`, `error`, `info`, `neutral` plus `*OnSurface` accents, `dialogScrim` (`40%`), `loadingScrimGlass` (`42%`), and `loadingScrimOpaque` (`68%`). All container and on-surface pairs meet WCAG AA `>= 4.5:1` in both light and dark modes (verified by `UiFoundationUnitTest` and `UiBatch2UnitTest`).
- **Motion & Low-RAM Rules:** `INSTANT_MS = 120`, `TAB_SWITCH_MS = 250`, `INDICATOR_MS = 250`, `SCREEN_TRANSITION_MS = 300`, `EMPHASIZED_MS = 400`, `PROGRESS_MS = 600`, `SKELETON_PULSE_MS = 1200`, easing `FastOutSlowInEasing`.
  - Reduced-motion (`LocalReduceMotion`) replaces slides/springs with fades/snaps.
  - Low-RAM devices (`rememberShouldSkipHeavyMotion()`) skip staggered entrances and skeleton shimmer pulses.

## 2. Shared Components (`ui/design/`)

All files in `ui/design/` are kept strictly under 400 lines:

| File | Key Components |
| --- | --- |
| `DesignTokens.kt` | `DesignTokens`, `LocalVibrationEnabled`, `rememberSemanticPalette`, `rememberMotionSpec`, `rememberShouldSkipHeavyMotion`, `performLightHapticIfEnabled`, `wcagContrastRatio` |
| `DesignScaffoldAndBars.kt` | `AppTopBar`, `ProfileActionButton`, `ScreenScaffold`, `OfflineBanner` |
| `DesignButtons.kt` | `PrimaryButton`, `SecondaryButton`, `AppTextButton`, `DestructiveButton` |
| `DesignCards.kt` | `InfoCard`, `StatCard`, `ActionCard`, `DesignStatusChip`, `SectionHeader`, `ListItemRow` |
| `DesignInputs.kt` | `AppAvatar`, `extractInitials`, `FormField` (with optional `supportingTextTestTag`), `FormValidationCoordinator`, `LocalizedDatePickerField` |
| `DesignStates.kt` | `EmptyState`, `ErrorState`, `SkeletonBlock`, `SkeletonCard` |
| `DesignExtras.kt` | `DesignLoadingSkeletonList`, `DesignKeyValueRow`, `DesignSegmentButton`, `DesignDataErrorState`, `DesignUpdateRequiredCard` |
| `DesignTimeline.kt` | `DesignStatusTimelineItem`, `DesignStatusTimeline` |
| `ProgressAndTimeline.kt` | `ProgressRing` (`Canvas`), `VerticalStepperTimeline` |
| `DialogsAndSheets.kt` | `LocalInsideDialogBodyScroller`, `assertNotNestedDialogScroller`, `DialogBodyScrollContainer`, `ShortDialogSurface`, `ShortDialog`, `ConfirmDialog` |
| `ModalSheets.kt` | `FormModalSheet`, `FormModalLazySheet`, `FormModalSheetChrome`, `ChildSwitcherBottomSheet` |
| `FeedbackHost.kt` | `DesignFeedbackController`, `rememberDesignFeedbackController`, `FeedbackHost` |

## 3. Dialogs & Modal Sheets

- Raw `AlertDialog(` calls are disallowed in `app/src/main/java` (enforced by `UiFoundationComposeAndGuardTest`).
- **Short dialogs (`ShortDialog`, `ConfirmDialog`):** single `Surface` with `28 dp` radius, `0 dp` tonal/shadow elevation, `null` border, `~40%` dim scrim, `560 dp` max width, `24 dp` horizontal margin, and a plain right-aligned `FlowRow` action row (`short_dialog_action_row`) directly on the surface with no background/border modifier.
- **Modal sheets (`FormModalSheet`, `FormModalLazySheet`):** pinned header, single scroller body, transparent action row padded by `navigationBars` + `ime` + `16 dp`, no card-in-card nesting.
- **Action ordering & null safety:** execute the action (`onConfirm` / `onSelectChild` / `onAddChild`) **first**, then dismiss **after**. Never dereference dialog target/state refs with `!!` inside action lambdas.
- **Nested scroller guard:** `DialogBodyScrollContainer` and `FormModalLazySheet` set `LocalInsideDialogBodyScroller = true` and call `assertNotNestedDialogScroller`, throwing `IllegalStateException` in debug builds if a vertical scroller is nested inside a dialog/sheet body.

## 4. Feedback Host & Haptics

- `FeedbackHost` wraps `AppFeedbackHost` at the app root and fires a light Compose haptic tick on success banners when `LocalVibrationEnabled` is `true` (default ON, persisted in `PreferencesRepository.vibrationEnabledFlow`, toggled in Profile → Preferences → Vibration feedback; requires no `VIBRATE` permission).
- `DesignFeedbackController` enforces one active message at a time (`replaceActive = true`):
  - `showSuccess` (`3000 ms`, green banner + animated check + light haptic)
  - `showError(message, retryLabel, onRetry)` (`4500 ms`)
  - `showInfo` (`3000 ms`)
  - `showUndo(message, undoLabel, onUndo)` (`4000 ms`)
- Banners use TalkBack `LiveRegionMode.Polite`.

## 5. Transparent Floating Bottom Bar & Ad Slot Contract

- 5 primary tabs (`PRIMARY_BOTTOM_TABS`): **Home | Learning | Attendance | Fees | Notices** (`होम | पढ़ाई | हाज़िरी | फ़ीस | सूचनाएँ`). Legacy routes (`RESULTS`, `DIARY`, `SYLLABUS`, `BUS`, `SETTINGS`, `padhai`) resolve via `ParentRouteResolver`.
- `FloatingGlassBottomBar`: `68 dp` height, `12 dp` margin (`< 360 dp`) / `16 dp` (`>= 360 dp`), `10 dp` bottom margin, `24 dp` radius, `1 dp` hairline border, `Surface` `shadowElevation = 3 dp` on capable devices (`0 dp` fallback) strictly on the bar pill itself, `250 ms` sliding pill indicator + filled selected icon, `12 sp` auto-fitting label (wraps to 2 lines only at `fontScale >= 1.6`), `>= 48 dp` targets, TalkBack `Role.Tab` / `selected` / position `stateDescription`.
- **Zero scrim / fill band:** `BottomClusterScrim` is removed. The ad area (`LiquidGlassAdBannerSlot`) and surrounding bottom cluster are 100% transparent so scrolled content passes cleanly beneath them with bottom `contentPadding = ad height + bar height + 16 dp` (`0 dp` added when no ad is shown).
