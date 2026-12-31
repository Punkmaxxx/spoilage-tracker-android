# HANDOFF — Spoilage Tracker Android test bed

**Updated:** 2026-12-31
**Status:** Phase 0–2 plus current suite parity wave implemented (spoilage + shared `:core`); debug Kotlin targets compile and JVM unit tests pass. The earlier Android 11 tablet verification log still applies to the base flows; no tablet was connected for this session's verification.

## Current state

- Standalone Gradle project with `:core` + `:spoilage`; minSdk 30, compile/targetSdk 34, versionCode 1, versionName 0.1.0.
- `core/` is byte-identical to the copy in `barcode-inventory-android`. Verify with `diff -qr core/src ../barcode-inventory-android/core/src` before committing changes.
- Default API URL comes from the git-ignored `local.properties` property `groceryBaseUrl` via `BuildConfig.DEFAULT_BASE_URL`; public fallback is `https://example.invalid` and the login screen lets users set the server URL. Do not commit real store domains, credentials, Worker/D1 IDs, or live spoilage exports.
- Session cookies are stored app-private (`SessionCookieJar`); no credentials are persisted.
- Source map: `SpoilageApp.kt` (UI, dialogs, filters, exports/activity/email wiring), `SpoilageExport.kt` (CSV/JSON export builder), `SpoilageViewModel.kt` (state, API/outbox, trash/activity, split delivery/optimistic offline rows), `ExpiryAlerts.kt` (periodic expiry notifications).

## Suite parity wave (2026-12-31)

- **Delivery split check-in** — the new-delivery dialog shows **Shelf stock** and **Backstock** together (blank = 0, at least one > 0), submits `{shelf, backstock}` atomically, and shows per-location notices. Offline check-in queues one legacy delivery op per non-zero location and adds optimistic pending rows to the visible list until sync.
- **Short-dated deliveries** — expiration ≤ 8 days away (inclusive, including expired) opens the red warning dialog with the verbatim all-caps message (`…RECIEVE CREDIT.`), sets `short_dated`, surfaces a separate **Short-dated deliveries** dashboard card/pill and report section, and relies on the server-created urgent admin task.
- **Trash can** — explicit deletes retain 14 days; owner/admin can open the top-bar Trash dialog, multi-select deleted entries, and restore them; 404/conflict handling refreshes the list.
- **Hidden thrown-away entries** — fully thrown-away groups are hidden by default behind a **Thrown away (N)** chip; `Expiring ≤3d` now matches expired/today/tomorrow/+2 days, and Shelf/Backstock-only filters are exclusive.
- **Unknown-product handoff** — 404 reference lookups open the exact "This product isn't in the database…" dialog with **Open Barcode Inventory** / **Cancel**; the open action sends an explicit `add_upc` intent to `com.grocerysuite.inventory.MainActivity` (fallback web `/inventory/?add=`) and is disabled with a permission note when the account lacks `canCreateProducts`.
- **Permissions** — shared `Permissions` model aligned to the server catalog; new per-user toggles enforced in UI/VM (`canWriteSpoilage`, `canRemoveStock` for throwing away, `canResetStock` for inventory check/audit, `canDeleteSpoilage` for delete/trash, `canAuditStock`, `canCreateProducts` for handoff, `canSendReportEmail`, `canManageRecipients`).
- **Data menu** — top-bar overflow adds **Activity log** (`GET /api/activity?limit=30`, refresh), **Export CSV/JSON** for filtered rows and selected group lots via Android document picker (formula-neutralized CSV, web column order), **Send email** (`POST /api/report/send-email`), and **Email recipients…** admin dialog (`GET/POST /api/report/recipients`, recipient list, send time, frequency, schedule/last-sent info).

## Verification (2026-12-31)

- `./gradlew :core:testDebugUnitTest :spoilage:testDebugUnitTest` — 8/8 JVM tests pass (`CoreModelTest` 4, `SpoilageExportTest` 4; includes split/stock helpers, short-date threshold, short-dated item collection, CSV/JSON export columns/status/formula neutralization).
- `./gradlew :spoilage:compileDebugKotlin` and `:spoilage:assembleDebug` — compile/assemble clean with `JAVA_HOME=/home/zoat/.jdks/jbr-21.0.11` and `ANDROID_HOME=/home/zoat/Android/Sdk`.
- `diff -qr core/src ../barcode-inventory-android/core/src` — identical.
- Tablet verification from 2026-12-27 remains historical; no device was attached on 2026-12-31. No production writes or real store data were used.

## Notes / follow-ups

- Back-stocker mode remains the documented web-only exception (Android intentionally untouched).
- Inventory check and audit stock intentionally require connectivity (server rejects offline semantics without fresh lots).
- Automated tests cover shared models and spoilage export; full grouping/red-flag/day-bucket, MockWebServer, Compose UI and outbox retry tests remain future work.
- Release signing is wired for `keystore.properties` (git-ignored) when present; debug builds allow cleartext HTTP for test servers only.
- Release signing/distribution, targetSdk 35 move, and optional scanner hardware pairing UX remain Phase 3 work.
