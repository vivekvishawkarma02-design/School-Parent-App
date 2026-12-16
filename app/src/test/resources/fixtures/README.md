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
- `v1-rich-m17.json`: Schema v1 fixture adding optional M17 `timetable` (Mon–Sat with `breakAfter` markers), `calendar` (all 5 `CalendarKind` values including multi-day exam/holiday spans), and exact `60` `diary` entries (`HOMEWORK`, `NOTE`, and `hasAttachment`).
- `childSummary_m17_edge.json`: Malformed/boundary M17 fixture verifying `TimetableCalendarMapper` drops out-of-range days/periods/impossible dates (`2026-02-30`), drops `endDateIso < dateIso` while keeping valid start items, maps unknown `kind` to `OTHER`, deduplicates duplicate weekdays, sorts days/periods, and clamps string lengths (`40`/`11`/`60`) and period cap (`10`).
- `childSummary_truncated.json`: Document with `truncated: true` indicating capped embedded lists.
- `parentLinkCode_active.json`: Active one-time guardian link code document (`usesLeft: 2`, `expiresAtMs: 1798761599999`, `revoked: false`).

## P18-v2 Bus Tracking Fixtures
- `bus-live/waiting.json`: `organisations/{orgId}/busLive/{busKey}` trip in `WAITING` state before departure.
- `bus-live/active_moving.json`: `ACTIVE` moving trip with coordinates, `speedMps`, `headingDeg`, `accuracyM`, plus raw `driverUid` and `tripId` keys to test immediate parser stripping.
- `bus-live/active_at_child_stop.json`: `ACTIVE` trip arrived at `stop_3` (`atStopOrder: 3`).
- `bus-live/ended.json`: `ENDED` trip containing stale coordinates/driver fields to verify `BusParsers` clears location & kinematics on ended trips.
- `bus-live/corrupt_partial.json`: Malformed numeric strings, out-of-range latitude (`125.5`), out-of-range speed/accuracy, negative heading, and `driverUid`/`tripId` to verify tolerant fallback.
- `bus-route/full_route_2_shifts.json`: Two-shift (`MORNING` + `EVENING`) ordered stops route with scheduled times and coordinates.
- `bus-route/morning_only_no_coords.json`: Single-shift (`MORNING`) route without lat/lng coordinates.
- `bus-status/waiting.json`: `organisations/{orgId}/childBusStatus/{childKey}_{yyyyMMdd}` pre-boarding (`WAITING`) document.
- `bus-status/boarded.json`: Child marked `BOARDED` with IST `boardedAtMs`.
- `bus-status/dropped.json`: Child marked `DROPPED` with both `boardedAtMs` and `droppedAtMs`.

