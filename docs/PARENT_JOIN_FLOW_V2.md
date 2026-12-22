# Parent Join Flow V2 — Two-Step School + Child Code Linking (`com.vivek.schoolparent`)

> **READ-ONLY BOUNDARY:** The School Parent app stays strictly read-only except for the existing two guardian link operations in `data/ParentLinkCodeRepository.kt` (redeem `WriteBatch` and self-unlink `.update`, plus account-deletion self-unlink). V2 adds **zero** new Firestore writes and **only one** single-document server read (`orgCodes/{CODE}`).

---

## 1. Two-Step Flow Overview (No Approval Wait)

1. **Step 1 — Find your school (`Find your school / अपना स्कूल खोजें`):**
   - Parent enters a **4–30 character school code** provided by the school office (e.g., `SCH01` or `DEMO01` in Demo Mode).
   - Input normalisation (`SchoolCodeNormalizer`): trims whitespace, strips zero-width characters, folds full-width ASCII (`\uFF01..\uFF5E`, `\u3000`) and Devanagari/Hindi digits (`०`–`९` → `0`–`9`), uppercases (`Locale.US`) for display, strips non-`[A-Z0-9]` separators (spaces/hyphens), and enforces length `4..30`.
   - App converts the normalized code to lowercase (`Locale.US`) via `orgCodeDocId(cleanCode)` and performs a single Firestore document `get(Source.SERVER)` on `orgCodes/{docId}` (named database `ai-studio-android-cpirepor-c096c7ab-e70c-4a6e-a857-45480b7c6954`, `12s` timeout). It **never** queries or lists `orgCodes`.
   - **Hyphen Limitation (Main-side):** Because `SchoolCodeNormalizer` strips `-`, any school whose `orgCodes` doc id contains a hyphen (`-`) cannot be matched by the Parent lookup step; those families must use the full `orgId~CODE` token path.
2. **Middle Confirmation Popup (`Confirm your school / क्या यही आपका स्कूल है?`):**
   - Shows the resolved school's `name` and normalised `code`.
   - Buttons: **Yes, this is my school (`हाँ, यही मेरा स्कूल है`)** or **No, search again (`नहीं, फिर से खोजें`)**.
   - On confirmation, `{orgId, name, code}` is saved to DataStore (`PreferencesRepository.confirmedSchoolFlow`). Future "Add child" opens jump straight to **Step 2** unless the parent taps **Change school (`स्कूल बदलें`)**.
3. **Step 2 — Enter child code (`Enter child code / बच्चे का कोड दर्ज करें`):**
   - Displays a confirmed school banner (`selected school + Change school`).
   - Parent enters or pastes the one-time **6–8 character child code** (no `I, L, O, U` Crockford characters; hyphens/spaces/Hindi digits/full-width chars tolerated), OR pastes a full `orgId~CODE` token directly.
   - `ChildJoinTokenResolver` constructs `<confirmedOrgId>~<CODE>` (or validates the pasted token's `orgId` against the confirmed school — throwing `E-LINK-07` on school mismatch without making any Firestore call).
   - Immediately calls `ParentLinkCoordinator.prepareLinkConfirmation` + `confirmAndRedeemLink` with **no extra confirmation or teacher/school approval wait**, then emits `"Child added / बच्चा जुड़ गया"`, selects the new child on Home, and keeps the confirmed school saved for linking a second child.
4. **Legacy Full-Token Fallback (`Advanced / I have a full link code`):**
   - Always accessible from Step 1, Step 2, or the `PERMISSION_DENIED` CTA (`Use full link code instead`).
   - Accepts the full `orgId~CODE` token format directly without needing `orgCodes/{CODE}`.

---

## 2. `orgCodes/{docId}` Firestore Document Contract

- **Collection:** Top-level `orgCodes/{docId}` (`docId` lowercase `[a-z0-9]`, length `4..30`, matching Main's `n2` rule; displayed uppercase in Parent UI).
- **Expected Fields (tolerantly parsed by `OrgCodeDocumentParser`):**
  - `orgId`: non-blank `String` without `/` or whitespace (required).
  - `name`: non-blank `String` display name of the school (required).
  - Optional status guards: if `active == false`, `enabled == false`, or `revoked == true`, treated cleanly as not found (`E-LINK-01`).
- **Rule Failure Fallback:** If Firestore rules temporarily deny reading `orgCodes/{CODE}` (`PERMISSION_DENIED`), the UI shows `E-LINK-02` and a direct **"Use full link code instead"** button switching to `ADVANCED_FULL_TOKEN`.

---

## 3. Demo Mode Walkthrough (Zero Firestore Calls)

- While signed into Demo Mode (`DEMO01` + `DEMO-CHILD1`):
  - Entering `DEMO01` (or `demo-01` / `DEMO ०१`) resolves `"Demo Public School"` (`orgId = demo_org_public`).
  - Confirming opens Step 2; entering `DEMO-CHILD1` (or `DEMO CHILD 1`) adds a live demo sibling (`Kabir Verma (Demo)`) under `"Demo Public School"` via `DemoJoinedChildrenRegistry`, making **0** Firestore calls.

---

## 4. Error Codes (`E-LINK-01` .. `E-LINK-18`) & Link Check Diagnostics

Every error surfaced in Step 1, Step 2, or Advanced mode includes a stable bracketed code `(E-LINK-XX)` via `LinkFlowErrorMapper`:

| Code | Meaning | Special UI Behaviour |
|---|---|---|
| `E-LINK-01` | `orgCodes/{CODE}` not found or disabled | Bilingual school-office check message |
| `E-LINK-02` | `orgCodes/{CODE}` permission denied | Offers **Use full link code instead** button |
| `E-LINK-03` | Offline or lookup/link timeout | Shows **Retry** button |
| `E-LINK-04` | Invalid school code format (`<4` or `>30`) | Inline / error box guidance |
| `E-LINK-05` | Invalid child code format | Inline / error box guidance |
| `E-LINK-06` | Ambiguous `I/L/O/U` characters in child code | Inline hint + error code |
| `E-LINK-07` | Pasted `orgId~CODE` belongs to a different school | Suggests **Change school**; 0 Firestore calls |
| `E-LINK-08`..`14` | Child token not found, expired, revoked, used, already linked, 4 guardians max, child `LEFT` | Standard link-flow recovery message |
| `E-LINK-15` | Client rate limit active (5 wrong codes -> 15 min) | Countdown displayed |
| `E-LINK-16`..`18` | Code/batch permission denied or generic failure | Code surfaced for school support |

- **Link Check (`LinkCheckScreen`):** Includes a **"School lookup"** diagnostic card showing `schoolCodeEntered`, masked `orgId` tail (`...last4`), `lookupResultLabel`, and `lastErrorCode` (also included in `toShareableReport()` with zero PII/tokens).

---

## 5. Main Files (V2 Modularisation — `ParentAppViewModel.kt` Untouched)

- `app/src/main/java/com/example/parent/data/SchoolCodeLookup.kt` — Normalizer, tolerant `orgCodes/{CODE}` parser, single-get `FirebaseSchoolLookupClient`, `ChildJoinTokenResolver`, `LinkFlowErrorMapper`, `SchoolLookupDiagnosticsStore`.
- `app/src/main/java/com/example/parent/data/PreferencesRepository.kt` — `ConfirmedSchool` DataStore persistence (`confirmedSchoolFlow`, `setConfirmedSchool`, `clearConfirmedSchool`).
- `app/src/main/java/com/example/parent/data/FakeParentDataSource.kt` — `DemoJoinedChildrenRegistry` for Demo Mode `DEMO01` + `DEMO-CHILD1`.
- `app/src/main/java/com/example/parent/ui/state/AddChildFlowViewModel.kt` — State machine & coroutine coordinator for Step 1, school confirmation popup, Step 2, and Advanced full-token fallback (`ParentAppViewModel.kt` unchanged).
- `app/src/main/java/com/example/parent/ui/screens/TwoStepAddChildComponents.kt` — Bilingual Material 3 Step 1/Step 2/Advanced cards, `TwoStepAddChildDialog`, and `SchoolConfirmationDialog`.
- `app/src/main/java/com/example/parent/ui/navigation/SchoolParentApp.kt`, `HomeScreen.kt`, `ProfileSettingsScreen.kt`, `LinkCheckScreen.kt`, `diagnostics/LinkCheckRunner.kt`.
