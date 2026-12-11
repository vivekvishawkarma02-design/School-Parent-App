# Firebase App Check — School Parent App (`com.vivek.schoolparent`)

This document covers App Check readiness in the **School Parent** Android app and the exact Firebase Console steps to turn it on safely.

## CRITICAL WARNING — DO NOT ENFORCE YET
**Do NOT enable Firestore or Authentication App Check enforcement in Firebase Console until BOTH apps are updated and live in users' hands:**
1. **School Parent** (`com.vivek.schoolparent`) — this app (ships App Check code gated behind `app_check_enabled`, defaulting to `false`).
2. **School Report Card** (main school admin/teacher app) — must also ship App Check support before enforcement is turned on.

Enabling App Check enforcement on Firestore or Firebase Auth while either app version lacks App Check tokens will immediately block existing signed-in parents and school staff (`PERMISSION_DENIED` / `UNAUTHENTICATED`).

---

## How App Check Is Wired in School Parent
- **Flag-gated (safe rollout):** Controlled by Remote Config boolean key `app_check_enabled` (default `BuildConfig.APP_CHECK_ENABLED_DEFAULT = false`).
- **Release provider:** `com.google.firebase:firebase-appcheck-playintegrity` (`releaseImplementation` only — Play Integrity attestation).
- **Debug provider:** `com.google.firebase:firebase-appcheck-debug` (`debugImplementation` only — never bundled in release APKs/AABs).
- **Crash-safe initialization:** `ParentAppCheckManager.initializeIfEnabled(...)` wraps provider installation in `runCatching`, records any failure as a non-fatal Crashlytics error (`app_check_init`), and never crashes startup.
- **Diagnostics visibility:** `Profile -> Link Check` (`LinkCheckScreen`) surfaces App Check state (`OFF` / `ON` / `ERROR`) and includes it in the PII-free shareable diagnostic report.

---

## Step 1 — Play Integrity Setup for Production Release
1. Open **Google Play Console -> School Parent (`com.vivek.schoolparent`) -> Release -> Setup -> App integrity -> Play Integrity API** and ensure Play Integrity API is linked to the same Google Cloud / Firebase project.
2. Copy the **SHA-256 certificate fingerprint** of the Play App Signing key from Play Console (`App integrity -> App signing -> App signing key certificate`).
3. Open **Firebase Console -> Project Settings -> Your apps -> `com.vivek.schoolparent`** and add the SHA-256 fingerprint (if not already present).
4. Open **Firebase Console -> Build -> App Check -> Apps**, select `com.vivek.schoolparent`, click **Register -> Play Integrity**, paste/verify the **SHA-256**, set token TTL (default `1 hour` is recommended), and click **Save**.

---

## Step 2 — Debug Token Setup for Local Testing (`debug` builds)
1. Enable App Check temporarily for a debug device by setting a test/RC value or testing in debug mode with `app_check_enabled = true`.
2. Run the debug build and inspect **Logcat** for:
   `Enter this debug secret into the allow list in the Firebase Console for your project: <UUID-DEBUG-TOKEN>`
3. In **Firebase Console -> Build -> App Check -> Apps -> `com.vivek.schoolparent` -> Overflow menu (`⋮`) -> Manage debug tokens**, click **Add debug token**, label it (e.g. `Pixel test phone`), paste the UUID, and save.
4. Keep `FIREBASE_APPCHECK_DEBUG_TOKEN` out of source code/git (note `app/build.gradle.kts` `secrets.ignoreList` already excludes it from generated `BuildConfig`).

---

## Step 3 — Staged Monitoring & Enforcement Checklist
1. Ship both **School Parent** and **School Report Card** builds containing App Check SDKs.
2. In **Firebase Console -> Remote Config**, publish `app_check_enabled = true`.
3. Wait **24–72 hours** and monitor **Firebase Console -> App Check -> Metrics** (`Cloud Firestore` and `Authentication`) until **Verified requests** exceed **99%** and `Unverified invalid` drops near zero.
4. Confirm in `Profile -> Link Check` on test devices that Step 6 reports `PASS — ON (PLAY_INTEGRITY)` (release) / `ON (DEBUG)` (debug).
5. Only after confirming BOTH apps report verified traffic, click **Enforce** on Cloud Firestore (do not enforce before both apps are adopted by active users).
