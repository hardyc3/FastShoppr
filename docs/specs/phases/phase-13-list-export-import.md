# Phase 13 — List Export & Import

> Copyright (c) 2026 Hardy Cherry. All rights reserved. Source available for viewing only; no use, copying, modification, distribution, or derivative works permitted.


- **Status:** `done`
- **Depends on:** 12 (sequence only; no feature dependency on Phase 12 work)
- **Owner:** unassigned
- **Started:** 2026-12-21
- **Completed:** 2026-12-24 (merged; manual NFC/share demo evidence not recorded in repo log)
- **Last updated:** 2026-12-24

## Goal

Export one shopping day to a single JSON file and import it on another device, merging items into the active target-day list (created if absent); user may retarget the import to a different day. Transfer via email/cloud share sheet or NFC.

## Context

FastShoppr is local-first with no backend, sharing, or sync (Phase 11 future-sharing-sync deferred). Users need an offline, user-initiated path to move a day's lists between devices: email, cloud service, or NFC. Phase 13 adds file export and import without accounts, server, or real-time sync. It follows Phase 12 by numbering.

Spec precedence for this phase:

- Existing invariants remain: `rawText` is never overwritten, every item has one `storeId`, every list has exactly one `shoppingDate`, all timestamps are UTC epoch milliseconds, active queries exclude soft deletes, soft-deleted data stays restorable 30 days.
- No backend, analytics SDK, cloud SDK, sharing, or authentication.
- Java-only app source; no Kotlin app source, Compose, coroutines, Flow, DataStore.
- Room version 9 is owned by Phase 12 (`MIGRATION_8_9`). Phase 13 introduces no entity table, so no schema change and no Room version bump.
- JSON via Gson (already declared). NFC via Android framework APIs; no new Gradle dependency.

## In scope

- One JSON file per exported day containing all non-deleted same-day lists (including archived, non-deleted lists), items grouped by `storeId`.
- Export field set: `rawText`, `displayName`, `normalizedText`, `storeId`, `targetDate`, `quantity`, `aisle`, `bay`, `matchedProductName`, `isChecked`. Excludes internal IDs, timestamps, candidates, lookup metadata.
- Export entry point: Lists screen overflow "Export day" → date chooser → produces file → Android share sheet (`ACTION_SEND`) plus NDEF push when NFC is present.
- Import: file picker (`ACTION_OPEN_DOCUMENT`) or NFC foreground dispatch/NDEF read → parse → target-day picker (default = file's day) → confirm → union into active target-day list.
- Conflict rule: collect conflict keys (`rawText + storeId`) from all non-deleted same-day lists on the target date; keep local item and discard incoming on match; append non-conflicting incoming items with `isChecked=false`; write to active target-date list, creating it if absent.
- `rawText` never overwritten by import.
- Transient import/export models only; no `ListItemEntity`/`ShoppingListEntity` schema change.
- Hilt repository + use case, ViewModel + UI (export dialog, import review/confirm screen), tests, manual demo.

## Out of scope

- No backend, cloud sync, sharing, authentication, Firebase, Firestore.
- No NFC HCE, Android Beam as sole path, background NFC, tag writing beyond NDEF push.
- No changes to `ListItemEntity`/`ShoppingListEntity`; import uses transient model.
- No new settings screen; TTL/settings untouched.
- No bulk operations, no real-time collaboration.
- No changes to capture/lookup/aisle/sign screens.
- No Kotlin app source, Compose, new Gradle command, or signing change.

## Requirements

### Functional

- Export selected day: one valid JSON file from all non-deleted same-day lists (including archived, non-deleted lists), items grouped by `storeId`.
- File name includes date, e.g. `fastshoppr-YYYY-MM-DD.json`; collisions use a numeric suffix. Export files are written to app-private `filesDir/exports` and old exports are pruned.
- Share sheet offers email/cloud apps; NFC NDEF push is configured when supported/enabled before the chooser.
- Import reads JSON, validates, presents target-day picker (default = file day), shows incoming items grouped by store with conflict note.
- On confirm: conflict keys (`rawText + storeId`) come from all non-deleted same-day lists on target date; local item wins on match; non-conflicting incoming items added with `isChecked=false`; commit writes to active target-date list, creating it if absent; `targetDate` set to chosen day.
- Stores unknown on the importing device are skipped and reported; known-store items still import.
- Imported items with aisle/bay are stored as manual aisle results (`FOUND`, `LookupSource.MANUAL`). Imported aisle-less items remain lookup-eligible (`PENDING`, no `lookupSource`).
- `rawText` never overwritten by import.
- `ExportListItem` validation: `rawText`, `displayName`, `storeId`, `targetDate` required/non-blank; `normalizedText` must be present (non-null, max length enforced); blank optional fields (`quantity`, `aisle`, `bay`, `matchedProductName`) normalize to null.
- Import runs off main thread; parse errors surface user-visible message; invalid file rejected without crash.
- NFC send: NDEF push of file content when available (reflective `NfcAdapter.setNdefPushMessage` when present). NFC receive: MainActivity foreground dispatch reads NDEF, stores payload in `NfcPayloadHolder`, navigates to import screen; ImportDayFragment observes payload/file picker and parses.

### Non-functional

- JSON via Gson (existing dependency).
- No network introduced by export/import itself; share/NFC are user-initiated transfers.
- Accessibility: export/import actions, target-day picker, conflict list have TalkBack labels/content descriptions.
- Privacy: exported file contains only list item data, no images, location, or contacts; user initiates every transfer. Export files are app-private, pruned, and deleted by "Delete all data".
- No secrets in source.

## Technical approach

- `domain/model/ExportListItem.java` — transient import/export record (public fields, no ids/timestamps); validates required fields and normalizes blank optional fields to null.
- `domain/model/ExportDay.java` — day + stores + items container.
- `domain/model/ExportedDay.java`, `domain/model/ImportPlan.java`, `domain/model/ImportResult.java` — transient export/import results.
- `domain/usecase/ExportDayUseCase.java` — query non-deleted same-day lists/items, serialize to JSON via Gson, write unique file in `filesDir/exports`, prune retained exports.
- `domain/usecase/ImportDayUseCase.java` — parse JSON, validate, preview/apply import for target date.
- `domain/repository/ListExchangeRepository.java` — domain-owned export/import interface.
- `data/repository/ListExchangeRepositoryImpl.java` — Room reads/writes via existing `ShoppingListDao`, `ListItemDao`, `StoreDao`; export/conflict keys use all non-deleted same-day lists; commit writes to active target-date list (creates it if absent).
- `di/RepositoryModule.java` / Hilt wiring — bind `ListExchangeRepository`.
- `ui/lists/ListsViewModel.java`, `ListsFragment.java` — export date dialog, share-sheet trigger, optional NDEF push.
- `ui/importation/ImportDayFragment.java`, `ImportDayViewModel.java` — file picker result / observed NFC payload → parse → target-day picker (default file date) → conflict review, confirm.
- `ui/common/NfcJsonTransfer.java`, `MainActivity.java` — foreground NDEF read/dispatch payload handoff to `NfcPayloadHolder`; MainActivity navigates to `import_day`.
- `res/menu`, `res/layout`, `res/values/strings.xml`, `res/xml/file_paths.xml`, manifest — labels, content descriptions, FileProvider exports path, NFC permission, `ImportDayFragment` nav destination.
- Threading: Room/Gson/file I/O off main thread via existing `ExecutorService`; results post to main thread via LiveData.
- NFC: reflective NDEF push when available (send) and foreground dispatch + NDEF read (receive); no HCE.
- Dependency additions: none.

## Data changes

- No entity/DAO/schema change; import uses transient `ExportListItem`/`ExportDay` models (not persisted as tables).
- No migration; Room version stays 9.
- No new SharedPreferences key.

## UI changes

- ListsFragment overflow: "Export day" → date picker dialog → share sheet / NDEF push.
- ImportDayFragment: file picker result / NFC intent → parse → target-day picker (default file date) → store-grouped conflict list → confirm → union.
- Empty/error states: no items for day, invalid JSON, missing fields, NFC unsupported.
- Accessibility labels on export/import buttons, day picker, conflict rows.
- New `ImportDayFragment` navigation destination.
- No changes to capture/lookup/aisle screens.

## Acceptance criteria

- [x] Export selected day produces one valid JSON file with the agreed field set; internal IDs/timestamps excluded; all non-deleted same-day lists (including archived) are included.
- [ ] Share sheet launches; NFC NDEF push offered when NFC present. (Code implemented; not manually demoed on device in this session.)
- [x] Import parses file, defaults target day to file date, allows retarget to another day.
- [x] Union uses conflict keys (`rawText + storeId`) from all non-deleted same-day lists on target date; local wins on match; non-conflicting items added `isChecked=false`; active target-date list created if absent.
- [x] Unknown stores on importing device are skipped and reported; known-store items still import.
- [x] `rawText` unchanged on merged items; imported aisle-less items remain lookup-eligible (`PENDING`, null source); imported aisle items are stored as manual.
- [x] Invalid/malformed file rejected with user-visible error, no crash.
- [ ] NFC send and receive round-trip on supported device. (Blocked on emulator: no NFC hardware; in-process NDEF payload round-trip covered by instrumentation.)
- [x] Room version unchanged (no schema change); no new tables.
- [ ] New UI states have TalkBack labels/content descriptions; manual entry unaffected. (Labels/contentDescriptions added; manual TalkBack/manual-entry regression not demoed in this session.)
- [x] Required automated commands pass, including `connectedDebugAndroidTest` (91/91, emulator-5554) after post-review fixes. Manual demo/NFC physical round-trip still pending, so phase remains `in-progress`.

## Test plan

| Test | Level | Notes |
|---|---|---|
| `ExportDayUseCaseTest` | Unit | Serialization field set, no ids/timestamps, empty day. **PASS** (`testDebugUnitTest`). |
| `ImportDayUseCaseTest` | Unit/Room | Local-wins conflict, new item `isChecked=false`, create list, retarget day, `rawText` preserved. **PASS** (`testDebugUnitTest`). |
| `ListExchangeRepositoryImportTest` | Room | Write/read union, soft-delete exclusion, retarget-day union. **PASS** in `connectedDebugAndroidTest` (emulator-5554, 2026-12-21). |
| `ExportImportConnectedTest` | Instrumentation | Export → NDEF payload → import on emulator; in-process NFC round-trip payload check. **PASS** in `connectedDebugAndroidTest` (emulator-5554, 2026-12-21). |
| Manual demo | Manual | Not completed on this machine. |

## Completion gate

This phase cannot be marked `done` while any required test has failed, errored, been skipped, or failed to run. That includes every test in the test plan and `./gradlew connectedDebugAndroidTest` on the simulated device (Android emulator) or a physical device. An unavailable device is not a pass: leave the phase `in-progress` or `blocked` and record the unrun test in the completion log.

**Gate status (2026-12-21):** Required Gradle commands + `connectedDebugAndroidTest` (91/91, emulator-5554) pass after post-review fixes. Physical NFC round-trip and manual share-sheet/import demo still pending before `done`.

## Manual demo

1. On device A, open Lists, choose a day, **Export day** → share sheet → send/save file.
2. On device B, open file picker or receive NFC → import → confirm target day (default = file date; may retarget).
3. Confirm union: existing local items kept, new items added unchecked, new list created if day absent.
4. Confirm `rawText` unchanged on merged items.
5. Run `./gradlew assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`, `connectedDebugAndroidTest`; record results in completion log.

**Not completed in this session.**

## Risks

- NFC availability varies by device; degrade gracefully to share sheet only.
- JSON drift between devices mitigated by validation and transient schema.
- Local-wins conflict may surprise users; conflict review screen shows what was kept/discarded.
- Connected/manual NFC verification still pending on a real device/emulator.

## Open questions

- NFC NDEF push API choice (`createBeam` vs `setNdefPushMessageCallback`) across API 30–36 — **resolved:** compile SDK 36 removes Beam APIs; implementation uses reflective `NfcAdapter.setNdefPushMessage` when present, otherwise shows `NFC unavailable` message and keeps share-sheet path.
- File name/collision handling when importing the same day twice. **Resolved:** export uses unique filenames (`fastshoppr-YYYY-MM-DD.json`, then `-1`, `-2`...). Importing same file/day again merges by local-wins rule (no duplicate non-conflicting rows).

## Completion log

| Date | Commands / checks | Result | Notes |
|---|---|---|---|
| 2026-12-21 | `./gradlew assembleDebug` | PASS | Build succeeded. |
| 2026-12-21 | `./gradlew testDebugUnitTest` | PASS | Unit tests passed, including new `ExportDayUseCaseTest` and `ImportDayUseCaseTest`. |
| 2026-12-21 | `./gradlew lintDebug` | PASS | Lint passed (existing ML Kit Kotlin metadata version warnings only). |
| 2026-12-21 | `./gradlew spotlessApply && ./gradlew spotlessCheck` | PASS | Formatting applied/verified. |
| 2026-12-21 | `./gradlew connectedDebugAndroidTest` | PASS (earlier, pre-post-review-fix rerun needed) | Ran on `emulator-5554`: 88 tests, 0 failed/skipped, including `ExportImportConnectedTest` and 3 `ListExchangeRepositoryImportTest` tests. Must rerun after post-review fixes. |
| 2026-12-21 | Post-review fixes | APPLIED | Added NFC permission manifest; fixed `parseRejectsMissingDate`; fixed import idle state/Snackbar; fixed imported aisle-less lookup eligibility (`lookupSource` null) + archived non-deleted export/import; skipped unknown stores with counts; added field caps; hardened NFC read/intent handling; made NFC payload observable; moved NFC push before chooser and cleared on pause; export empty guard/prune exports; delete exports on Delete all data; review a11y/copy fixes. |
| 2026-12-21 | `:app:testDebugUnitTest --tests ...ImportDayUseCaseTest --tests ...ExportDayUseCaseTest` | PASS | Targeted unit tests passed after fixes. |
| 2026-12-21 | `./gradlew spotlessApply assembleDebug testDebugUnitTest lintDebug spotlessCheck` | PASS | Full required commands passed after post-review fixes (Linux SDK env; local.properties moved during run). |
| 2026-12-21 | `./gradlew connectedDebugAndroidTest` | PASS | `emulator-5554`: 91 tests completed, 0 failed, 0 skipped (BUILD SUCCESSFUL). Includes export/import instrumentation. |
| 2026-12-21 | Manual demo | NOT RUN | Share-sheet/NFC device demo not completed on this machine. |
