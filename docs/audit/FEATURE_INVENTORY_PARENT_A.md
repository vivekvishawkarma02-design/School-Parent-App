# Feature Inventory — Parent App (`P-A` / `feat/parent-a-consolidate`)

| Feature Area | Existing Files | Overlap / Duplicates | Status | Decision / Action |
|---|---|---|---|---|
| **Security: `guardianLinks` self-link** | `ParentSuiteCloudSync.kt` | Client REST `:commit` (`proofChildKey`) duplicated Cloud Function `registerParentSuiteAccess` | Fixed in `P-A` | Removed client REST self-link completely; calls ONLY `registerParentSuiteAccess`. No fallback write. |
| **Security: Games, Chess & AI Helper** | `OfflineChessAndWikiComponents.kt`, `OfflineBlockingDialog.kt`, `HomeScreen.kt`, `ParentCommunityAndFeeGatewayComponents.kt` | `OfflineBlockingDialog` had an un-gated Chess button; AI tab lacked policy gate; defaults were `true` | Fixed in `P-A` | Defaults set to `false` (`allowParentOfflineChess`, `allowParentChildWiki`, `allowParentAiHelper`). Removed Chess button from `OfflineBlockingDialog`. AI tab & Chess button hidden when `false`. |
| **Security: Regional Languages Flag** | `OfflineChessAndWikiComponents.kt`, `ProfileSettingsScreen.kt` | Rendered unconditionally without checking flag | Fixed in `P-A` | Gated `ParentRegionalLanguagePickerCard` behind `regionalLanguagesEnabled` (default `false` -> EN/HI only). |
| **Security: UTR / Payment Notice Text** | `ParentCommunityAndFeeGatewayComponents.kt`, `values/strings.xml` | `circular_acknowledged_badge` HI said `"सत्यापित व पढ़ा गया"`; fee notice lacked explicit non-confirmation wording | Fixed in `P-A` | Updated EN/HI text to `"यह केवल स्कूल को सूचना है; भुगतान की पुष्टि स्कूल करेगा"` and removed `"सत्यापित"` from local acknowledgment badge. |
| **Security: `bus_live_enabled_parent`** | `bus/BusConfig.kt`, `P27RemoteConfigFlagRegistryTest.kt` | Verified single source | OK (`false`) | Kept `DEFAULT_BUS_LIVE_ENABLED_PARENT = false`. |
| **1. Onboarding & Link-Code Help** | `FirstRunTipsCard.kt`, `ChildDigitalIdAndHandbookSheets.kt`, `TwoStepAddChildComponents.kt`, `LinkChildComponents.kt` | `LinkChildComponents` kept as fallback; docs lacked 7-day/4-use note | Updated | Added EN/HI `link_code_rules_hint` (8-char alphabet excluding `0, 1, I, O`, 7-day expiry, max 4 guardians). Existing `testTag`s preserved. |
| **2. Share / Export Layer** | `ParentReportPdfGenerator.kt`, `ParentSchedulePdfExports.kt`, `ResultsScreen.kt`, `FeesScreen.kt`, `AttendanceScreen.kt` | Inline string formatting duplicated across screens | Unified core | Added `ParentShareExport.kt` unifying minimal header & payment-notice formatting (EN/HI, no extra PII). Existing generators preserved. |
| **3. Demo Mode** | `FakeParentDataSource.kt`, `DemoLearningData.kt`, `DemoBusSimulator.kt`, `LocalStateWiper.kt` | Scattered mentions; no standalone reviewer doc | Documented | Added `docs/DEMO_MODE_REVIEWER_GUIDE.md` (`DEMO01`, zero real credentials, cleanup confirmed). |
| **4. Fee Reminders (In-App)** | `HomeComponents.kt`, `FeesScreen.kt` | Zero FCM / notification permissions | OK (3 perms) | Kept strictly in-app (`fees_due_banner`, installments timeline); manifest remains exactly 3 permissions. |
| **5. Help / Feedback / Transport Desk** | `ReportProblemSheet.kt`, `ParentFeedbackModuleSheet.kt`, `BusTrackingScreen.kt` | `ReportProblemSheet` (offline diagnostics) vs `ParentFeedbackModalSheet` (cloud desk) | Documented | Both verified; no phone/address auto-attached; zero driver phone/call UI in `BusTrackingScreen`. |

## REST Writes Summary (`ParentSuiteCloudSync.kt`)
- `guardianLinks/{uid}`: **0 client writes** (strictly Cloud Function `registerParentSuiteAccess`).
- `communityPosts/{docId}`: parent feedback/leave/fee notice (`wireChannelOverride = "parents"`) & class group chat (`"group"`). Allowed by `firestore.rules` once `guardianLinks/{uid}` exists.
- `crossSchoolPosts/{docId}`: read-only for parents (composer hidden in UI because `firestore.rules` requires `members/{uid}`).
- `communityPosts/{id}` / `crossSchoolPosts/{id}` likes: `increment(1)` transform with `runCatching`.
