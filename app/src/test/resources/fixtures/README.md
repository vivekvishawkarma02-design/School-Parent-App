# Parent App Contract v1 Test Fixtures

These JSON fixtures mirror the exact documents published by the main School Report Card app to Firestore under:
- `organisations/{orgId}/childSummaries/{childKey}` (`schemaVersion: 1`)
- `organisations/{orgId}/parentLinkCodes/{CODE}`

## Files
- `childSummary_active.json`: Standard `ACTIVE` student summary with monthly `attendance` (`present`, `absent`, `leave`, `recentDays`), integer `rollNo`, and whole-rupee `fees.totalDue` / `lastReceipts[].amount`.
- `childSummary_left.json`: Student with `status: "LEFT"` and `readOnlyUntilMs: 1798761599999`.
- `childSummary_rich.json`: Active student with `photoUrl` (`https://`), `transport` (`busName`, `busNumber`, `stopName`), `nextEvent` (`title`, `date`, `kind`), `results` with fractional `totalObtained`, `notices` (`title`, `shortBody`, `date`), and `diary` (`shortText` with `HW:` / `CW:` separated by `" • "`).
- `childSummary_fee_policy.json`: Student with mixed fee units — `totalDue` (`5850`) and `lastReceipts[].amount` (`2500`) in **WHOLE RUPEES**, alongside `pendingMonths` and optional 1-G-A policy fields (`lateFinePaise: 75000`, `nextInstallmentDueDate`, `nextInstallmentAmountPaise: 255000`) in **PAISE**.
- `childSummary_v1_rich.json`: Full schema v1 document showcasing all optional chapter fields: `publishedAtMs`, `31` `attendance.recentDays`, `10` `fees.lastReceipts`, `fees.installments` (`amountPaise`), `fees.policyNote`, `5` `results` (with `subjects` + fractional `obtained`), `notices` (`pinned`, `publishedAtMs`), and `diary` (`kind`: `HOMEWORK` / `NOTE`, `dueDate`).
- `v1-rich-m9.json`: Hand-written schema v1 fixture (authored from Parent Data Contract v1 M9 spec) adding optional `curriculum` (5 subjects including a `totalChapters: 0` no-plan subject) and `library` (`openLoans`, `openCount`, `overdueCount`, and `pendingFinePaise` in **PAISE** alongside rupee-based `fees.totalDue`).
- `childSummary_truncated.json`: Document with `truncated: true` indicating capped embedded lists.
- `parentLinkCode_active.json`: Active one-time guardian link code document (`usesLeft: 2`, `expiresAtMs: 1798761599999`, `revoked: false`).
