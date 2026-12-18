# School Parent — Bus Tracking ("Where is my child's bus") Architecture & Guide

> **Scope:** Task P18-v2 & Task P-bus (`com.vivek.schoolparent`, namespace `com.example.parent`). Strictly **READ-ONLY** on Firestore named database `ai-studio-android-cpirepor-c096c7ab-e70c-4a6e-a857-45480b7c6954`.

---

## 1. Firestore Read Architecture (Zero Collection Queries, Zero New Writes)

1. **`organisations/{orgId}/childSummaries/{childKey}.transport` (already on existing listener)**
   - Existing fields: `busName`, `busNumber`, `stopName`, `pickupTime`.
   - Additive optional fields: `busKey`, `stopId`, `pickupOrder`, `dropOrder`, `shift` (`"MORNING" | "EVENING" | "BOTH"`), `dropTime`.
   - When `busKey` is blank, the child uses a free/private bus or tracking is unconfigured → show route/stop info only (`NotAvailable` live card) without attaching any `busLive` listener.
2. **`organisations/{orgId}/busLive/{busKey}` — ONE Document Snapshot Listener**
   - Attached **strictly** while all 7 gates hold: `BusTrackingScreen` visible, app in foreground (`AppForegroundRegistry`), App Lock unlocked, online, NOT Demo Mode, `bus_live_enabled_parent == true`, and `busKey` non-blank.
   - Cancelled immediately on screen exit, rotation/child switch cleanup, App Lock, backgrounding, or when `bus_live_max_listen_minutes` (default `30` min, clamped `5..120`) expires (**"Tap to continue"** resumes).
   - `PERMISSION_DENIED` transitions cleanly to `Denied` (`E-BUS-01`).
3. **`organisations/{orgId}/childBusStatus/{childKey}_{yyyyMMdd}` — Single `get()`**
   - Document ID uses **IST (`Asia/Kolkata`)** calendar date `yyyyMMdd` to avoid UTC midnight drift.
   - Triggered on Home open, pull-to-refresh, and every `bus_status_refresh_sec` (default `60s`, clamped `30..300s`) strictly between **`05:00` and `20:00 IST`**.
   - Protected by a **30-second per-child coalescing cooldown**. Missing document resolves safely to `Waiting`.
4. **`organisations/{orgId}/busRoutes/{busKey}` — Single `get()` + DataStore Cache**
   - Cached locally in Jetpack DataStore keyed by SHA-256 of `orgId + "|" + busKey` alongside `updatedAtMs` and `fetchedAtMs`.
   - Reused for `bus_route_cache_minutes` (default `30` min, clamped `5..240`).
   - When offline, cached route renders with a **`"Saved route"`** chip and timestamp. Missing or denied route degrades cleanly to the child's own stop summary (`E-BUS-04` / `E-BUS-01`).

---

## 2. Remote Config Flags (Safe Defaults Off)

| Key | Default | Bounds | Purpose |
|---|---|---|---|
| `bus_live_enabled_parent` | `false` | Boolean | Master kill-switch for Bus UI & reads |
| `bus_contract_v11_enabled_parent` | `false` | Boolean | Enables Bus Contract v1.1 shift-aware boarding reads, shift cards, and `busLive` operational status banners/ENDED handling |
| `bus_live_stale_minutes` | `10` | `3..30` min | Threshold where `Live` transitions to `Stale` |
| `bus_live_max_listen_minutes` | `30` | `5..120` min | Auto-stop timeout for `busLive` listener |
| `bus_status_refresh_sec` | `60` | `30..300` sec | Home boarding status refresh cadence (`05:00–20:00 IST`) |
| `bus_route_cache_minutes` | `30` | `5..240` min | DataStore route cache TTL |

---

## 3. UI States & Route/ETA Engine (`BusTrackingEngine`)

| State | Trigger Condition | Parent UI Behaviour |
|---|---|---|
| `NotAvailable` | Feature flag OFF, blank `busKey`, or free bus without live feed | Displays bus & stop card or free-bus schedule list with zero live reads |
| `Waiting` | `busLive` doc missing or `status == "WAITING"` | Shows waiting-to-start banner + boarding milestones + full stop list |
| `Live` | `status == "ACTIVE"` and age `<= bus_live_stale_minutes` | Animates marker (~2s), shows heading + accuracy halo (`<= 200m`), ETA (`~X min (approx)` or `Arriving now`), and live stop stepper |
| `Stale` | `status == "ACTIVE"` and age `> bus_live_stale_minutes` | Shows amber stale badge (`Updated X min ago`) and falls back gracefully |
| `Ended` | `status == "ENDED"` | Parser drops coordinates immediately; shows trip completed card + boarding times |
| `Denied` | Firestore `PERMISSION_DENIED` (`E-BUS-01`) | Lock card instructing parent to contact school office to verify link |

- **ETA Heuristic:** Projects the bus onto the stop polyline, sums remaining stop-to-stop Haversine distance (`>= 0`), uses reported speed clamped to `8..45 km/h` (or `20 km/h` default if `< 5 km/h`/missing) plus `0.5 min` dwell per intermediate stop, `ceil` capped at `120 min`, always labeled approximate (`अनुमानित`). Falls back to scheduled stop time (`"Scheduled HH:mm"`) if route/bus coordinates are missing.
- **Clock Skew Guard:** Updates `> 5 min` in the future hide raw relative age (`"Updated recently"`); updates `> 30 min` old force `Stale` even if threshold is smaller/larger.

---

## 4. Map Preview & Google Maps Intent Fallback (No Extra Permissions)

- Because Google Maps Compose / Play Services Maps is not bundled and Play manifest permissions stay locked to `{INTERNET, ACCESS_NETWORK_STATE, AD_ID}` (zero location permission), `BusTrackingScreen` renders a custom Jetpack Compose route canvas card with stop nodes, highlighted `"Your child's stop"`, smooth marker interpolation, directional arrow, and accuracy halo.
- When valid `lat`/`lng` exist, **"Open in Google Maps"** launches `geo:lat,lng?q=lat,lng(label)` via `Intent.ACTION_VIEW`.

---

## 5. Privacy & Security Guarantees

- `BusParsers` strips `driverUid`, `driverName`, `helperUid`, `helperName`, `markedBy`, `markedByUid`, `markedByName`, and `tripId` **at parse ingress** — they never exist in memory models, UI state, Link Check diagnostics, or Crashlytics.
- `BusDiagnosticsSnapshot` records only last-4 masked tails (`childKeyTail`, `busKeyTail`) — **never GPS coordinates (`lat`/`lng`)**, names, or UIDs.
- Banner ads are permitted at bottom of `BusTrackingScreen`; **Interstitial and Startup ads are blocked** on `BUS_TRACKING`.

---

## 6. Troubleshooting Codes (`E-BUS-01` .. `E-BUS-04`)

| Code | Meaning | Action |
|---|---|---|
| `E-BUS-01` | Firestore `PERMISSION_DENIED` | Ask school office to confirm child-bus link & guardian UID |
| `E-BUS-02` | `busLive` network / listener failure | Check internet and tap `"Tap to continue"` |
| `E-BUS-03` | `childBusStatus` read error | Pull down to refresh on Home (`05:00–20:00 IST`) |
| `E-BUS-04` | `busRoutes` doc missing or unreachable | Uses cached `"Saved route"` if present, else child's own stop |

---

## 7. Bus Contract v1.1 (`bus_contract_v11_enabled_parent`)

- **Default OFF:** Keeps exact P18-v2 behaviour (single `get()` of legacy `{childKey}_{yyyyMMdd}`, legacy boarding milestone chips, no operational status banners).
- **Canonical Document ID Builder:** All `childBusStatus` IDs are produced exclusively by `childBusStatusDocId(childKey, dateKeyIst, shift)` (`MORNING -> _M`, `EVENING -> _E`, `BOTH/null -> legacy`). Never run collection queries (`list` is denied).
- **Shift-Aware Reads & Legacy Fallback (Flag ON):**
  - `MORNING` -> `get` `_M`; `EVENING` -> `get` `_E`; `BOTH` or unknown/blank -> `get` `_M` and `_E` (2 gets).
  - Only when all needed shift doc(s) are missing (`exists == false`) does `ChildBusStatusReader` perform one extra `get()` of the legacy ID, cached once per **5 minutes** per child per IST day (`LEGACY_FALLBACK_COOLDOWN_MS`).
  - Hard cap: **at most 3 `get()` calls** per child per refresh. A found legacy doc is assigned strictly to the shift stored in `doc.shift`. Missing documents resolve to `WAITING` with `errorCode = null`.
  - Caller guidance (`ChildBusStatusReadResult`): read `morning` / `evening` for shift cards when the flag is ON; read `status` when the flag is OFF or when displaying a single summary value (preferring `morning`/`evening` matching the active shift when ON).
  - Existing `05:00–20:00 IST` window, 30-second per-child coalescing, offline handling, and `E-BUS-01` / `E-BUS-03` mappings remain unchanged.
- **Operational Status Banners (`busLive`):**
  - Optional `statusCode` (`RUNNING`, `DELAYED`, `BREAKDOWN`, `ARRIVED`, `ENDED`) and `statusNoteCode` (`TRAFFIC`, `TYRE`, `ENGINE`, `OTHER`) are parsed strictly from strings; unknown, missing, or malformed values parse to `null`.
  - Shown only while live (never on `Stale` or older-than-threshold telemetry): `DELAYED` (`WARNING`), `BREAKDOWN` (`DANGER`), `ARRIVED` (`SUCCESS`), `ENDED` (`यात्रा पूरी` / `Trip ended` badge; live coordinates are dropped immediately). `RUNNING` and `null` show no extra banner. Reason copy comes solely from fixed Hindi/English string resources (never raw enum names).
- **Shift Boarding Cards:** Shows `"सुबह पिकअप"` / `"शाम ड्रॉप"` (`"Morning pickup"` / `"Evening drop"`) cards for `BOTH`/unknown shift, or only the assigned shift card for `MORNING`/`EVENING`, with `WAITING` (`"बस की प्रतीक्षा"`), `BOARDED`, `DROPPED`, and `ABSENT` chips plus IST time when present.
- **Rollout Order:**
  1. Deploy updated `firestore.rules` allowing single-doc `get` on `_M`, `_E`, and legacy IDs.
  2. Turn ON the Transport app `T9` flag so drivers publish shift-suffixed docs and `statusCode`/`statusNoteCode`.
  3. Turn ON `bus_contract_v11_enabled_parent` in Firebase Remote Config (alongside `bus_live_enabled_parent`).
