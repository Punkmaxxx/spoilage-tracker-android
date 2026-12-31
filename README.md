# Spoilage Tracker — Android test bed

Native Android (Kotlin + Jetpack Compose) client for the Grocery Suite **Spoilage Tracker** app. This is a **test bed** for future Android work: a thin client of the existing Grocery Suite Worker/D1 API using normal user session cookies, preserving server-enforced role permissions and stock parity with Barcode Inventory.

Shared with [barcode-inventory-android](../barcode-inventory-android): the `core/` module is maintained **byte-identical** in both test-bed repos (same pattern as the desktop `suiteqt/` copies). Edit both copies together.

## Status

Phase 0–2 plus the current suite parity wave are implemented:

- **Phase 0** — session login, grouped spoilage list, dashboard cards (7-day bars, red flags, separate short-dated deliveries, thrown away), HID keyboard-wedge + CameraX/ML Kit/manual UPC lookup, delivery check-in flow.
- **Phase 1** — delivery check-in with shelf + backstock split and quick dates/note, 4-step inventory check wizard with final confirmation, grouped lot details, edit lot, throw away, delete, shared group note, admin audit stock, undo history, 7-day report, settings (theme/server URL/sync/logout), expiry alerts toggle, role-gated UI, unknown-product handoff to Barcode Inventory.
- **Phase 2** — Room offline cache, durable FIFO outbox with `op_id` idempotency, WorkManager flush, offline delivery/note/edit queuing with optimistic delivery rows, periodic expiry-alert WorkManager job with local notification (Android 13+ runtime permission requested when enabling alerts).
- **Suite parity wave** — delivery shelf/backstock split; short-dated (≤8 days inclusive) red warning dialog with verbatim message, separate dashboard/report flags and server urgent task; 14-day Trash can with multi-select restore; hidden thrown-away filter (`Thrown away (N)`); unknown-product handoff with `canCreateProducts` gating and `add_upc` intent; server permission gates (`canWriteSpoilage`, `canRemoveStock`, `canResetStock`, `canDeleteSpoilage`, `canAuditStock`, `canCreateProducts`, `canSendReportEmail`, `canManageRecipients`); exports CSV/JSON (filtered or selected, formula-neutralized); activity log; report email send + admin recipients/schedule dialog; corrected exclusive Shelf/Backstock-only and Expiring ≤3d filters.

## Modules

- `:core` — shared API client + session cookie jar, Room cache/outbox, WorkManager sync, HID burst capture, CameraX + bundled ML Kit analyzer, Compose theme/widgets/auth/settings/camera screens.
- `:spoilage` — `com.grocerysuite.spoilage` app (this repo).

## Requirements

- Android SDK with `platforms;android-34` and build-tools 34/35.
- JDK 17+ (tested with JDK 21).
- Android 11 (API 30) minimum; tested against Android 11 arm64 and API 34/35 behavior.

Create a git-ignored `local.properties`:

```properties
sdk.dir=/path/to/Android/Sdk
# Optional — default API base URL baked into the debug build.
# If omitted, the login screen defaults to a placeholder and you can tap
# "Server: …" to enter your Worker URL at runtime.
groceryBaseUrl=https://your-worker.example
```

`groceryBaseUrl` is only a convenience default; it is never committed. The login screen and Settings both allow changing the server URL (debug builds allow cleartext HTTP for local/test servers).

## Build & install

```bash
export JAVA_HOME=/path/to/jdk
export ANDROID_HOME=$HOME/Android/Sdk
./gradlew :spoilage:assembleDebug
adb install -r spoilage/build/outputs/apk/debug/spoilage-debug.apk
```

Release builds use `keystore.properties` (git-ignored) when present: `storeFile`, `storePassword`, `keyAlias`, `keyPassword`.

## What the app does

- **Login** — store username/password against the Worker; session cookie persisted privately; forced password change supported; server URL override.
- **Scan modes** — toggle **Delivery check-in** (logs incoming stock + expiration) vs **Inventory check** (counts shelf/backstock lots).
- **Scanning** — hardware HID keyboard-wedge bursts (digit burst + Enter, 8–24 digits, ≤80 ms intervals), CameraX/ML Kit barcode scanning, or manual UPC entry. UPCs are resolved through the shared reference catalog (`GET /api/products/:upc`), cached for offline lookups.
- **Dashboard cards** — next-7-days expiration bar chart, red-flag count (expiring within configured days at/above configured units threshold), separate **Short-dated deliveries** card (check-in ≤8 days, contact-vendor-for-credit reminder), thrown-away total; 7-day text report dialog including short-dated section.
- **Search & filters** — All / Expiring ≤3d (expired, today, tomorrow, +2 days) / Expired / Shelf only / Backstock only (exclusive split) / **Thrown away (N)** (fully thrown-away hidden by default) with match count and Clear filters.
- **Grouped list** — rows merge all shelf + backstock lots sharing `(upc, expiration_date)` with remaining, shelf/back split, thrown count, shared note, and short-dated pill. Details pane/dialog lists every lot with Edit / Throw away / Delete.
- **Delivery check-in** — expiration date (with Today/+1 week/+1 month shortcuts), **Shelf stock** and **Backstock** entered together (blank = 0, at least one > 0), optional shared note; short-dated dates show the red warning before saving; submits split delivery atomically via `POST /api/expirations`.
- **Inventory check** — 4-step wizard: location → total counted (0 allowed) → assign lots (date + units; must match total) → final **Confirm this is all the stock** dialog showing old stock and resulting Barcode Inventory stock. Back/Cancel saves nothing; confirm replaces that location's lots and mirrors stock. Requires connectivity and `canWriteSpoilage` + `canResetStock`.
- **Shared note** — saved to every lot in a `(upc, expiration_date)` group via `POST /api/expirations/note` (max 1000 chars).
- **Throw away / Delete / Audit stock** — sets total thrown count with remaining recalculated (`canRemoveStock` for throwing units), permission-gated soft delete with 14-day Trash can (multi-select restore), admin-only atomic stock audit with shelf/backstock replacement (`canAuditStock` + `canResetStock`). Conflict prompt with Keep server version or Force.
- **Unknown-product handoff** — 404 reference lookup opens the exact suite dialog ("This product isn't in the database…") with **Open Barcode Inventory** (explicit `add_upc` intent to the inventory app, web `?add=` fallback; disabled without `canCreateProducts`) and **Cancel**.
- **Data menu & activity** — top-bar overflow: Activity log (`GET /api/activity?limit=30`), Export CSV/JSON for filtered entries or selected group lots via document picker (formula-neutralized CSV), Send email (`POST /api/report/send-email`, admin), Email recipients… (admin list/send time/frequency/schedule, `GET/POST /api/report/recipients`).
- **Undo history** — recent spoilage edits with one-tap Undo.
- **Expiry alerts** — optional WorkManager periodic check using cached entries/meta; posts a local notification (Android 11 channel; Android 13+ requests `POST_NOTIFICATIONS` when enabled).
- **Offline mode** — entries/meta cached in Room; offline delivery check-in queues split shelf/backstock ops with `op_id` and shows optimistic pending rows until sync; notes, edits and deletes queue similarly via WorkManager or Sync now. Inventory check/audit stock require a connection.

## Verification

Built with Gradle 8.14.8, AGP 8.13.2, Kotlin 1.9.22, Compose BOM 2024.03.00 (Material 3 1.2.1). JVM unit tests: `./gradlew :core:testDebugUnitTest :spoilage:testDebugUnitTest` (8/8 pass). See `HANDOFF.md` for the current verification log and known follow-ups. No real store data, credentials, or production URLs are included in this repository.

## License

AGPL-3.0-or-later — see `LICENSE`.
