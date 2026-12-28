# HANDOFF — Spoilage Tracker Android test bed

**Updated:** 2026-12-27
**Status:** Phase 0–2 implemented, debug APKs built and exercised on an Android 11 arm64 tablet; repository ready for initial commit.

## Current state

- Standalone Gradle project with `:core` + `:spoilage`; minSdk 30, compile/targetSdk 34, versionCode 1, versionName 0.1.0.
- `core/` is byte-identical to the copy in `barcode-inventory-android`; verify with `diff -qr core/src ../barcode-inventory-android/core/src` before committing changes.
- Default API URL comes from the git-ignored `local.properties` property `groceryBaseUrl` via `BuildConfig.DEFAULT_BASE_URL`; public fallback is `https://example.invalid` and the login screen lets users set the server URL. Do not commit real store domains, credentials, Worker/D1 IDs, or live spoilage exports.
- Session cookies are stored app-private (`SessionCookieJar`); no credentials are persisted.

## Verified on device (Android 11 / API 30)

- Debug APK assembles: `./gradlew :spoilage:assembleDebug` (~84 MB with bundled ML Kit; depends on `JAVA_HOME` JDK 21 and `ANDROID_HOME`).
- Login/session restore loads grouped spoilage list with dashboard cards (7-day bars, red flags, thrown away), search/filter chips and master-detail pane.
- Detail pane lists lot card actions (Edit / Throw away / Delete) and admin Audit stock above the fold; shared note editor and summary below fold.
- Delivery lookup dialog verified via manual UPC entry and simulated HID key burst; product prefilled from reference catalog lookup (read-only; dialog cancelled before save).
- Inventory check wizard verified through all 4 steps including final **Confirm this is all the stock** screen and Cancel-no-save behavior; total/lot validation tested (date + unit assignment, remaining count).
- Edit lot dialog, Settings dialog (theme, server URL, Sync now, Expiry alerts toggle, Sign out), 7-day report dialog, Undo history dialog all open and render correctly.
- Camera button opens runtime CAMERA permission prompt; granting shows live CameraX preview with ML Kit analyzer. Camera close returns to the main screen.
- Expiry alerts WorkManager registration compiles/initialises; notification permission flow is wired for Android 13+.

## Notes / follow-ups

- Automated unit tests for grouping/red-flag/day-bucket calculations, model parsing and outbox retry are not written yet.
- Offline delivery check-in queues in the outbox but does not add an optimistic row to the visible list until sync; the pending banner/count shows queued work.
- Inventory check and audit stock intentionally require connectivity (server rejects offline semantics without fresh lots).
- Tablet verification used temporary `adb`/UI-automation checks; committed source excludes any test data, screenshots, or device state.
- Release signing is wired for `keystore.properties` (git-ignored) when present; debug builds allow cleartext HTTP for test servers only.
- Release signing/distribution, targetSdk 35 move, and optional scanner hardware pairing UX remain Phase 3 work.
