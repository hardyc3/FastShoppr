# Phase 13 — List Export & Import

> Copyright (c) 2026 Hardy Cherry. All rights reserved. Source available for viewing only; no use, copying, modification, distribution, or derivative works permitted.


- **Status:** `not-started`
- **Depends on:** 12 (sequence only; no feature dependency on Phase 12 work)
- **Owner:** unassigned
- **Started:** —
- **Completed:** —
- **Last updated:** 2026-12-15

## Goal

Export one shopping day to a single JSON file and import it on another device, merging items into the day's lists by store; user may retarget the import to a different day. Transfer via email/cloud share sheet or NFC.

## Context

FastShoppr is local-first with no backend, sharing, or sync (Phase 11 future-sharing-sync deferred). Users need an offline, user-initiated path to move a day's lists between devices: email, cloud service, or NFC. Phase 13 adds file export and import without accounts, server, or real-time sync. It follows Phase 12 by numbering.

Spec precedence for this phase:

- Existing invariants remain: `rawText` is never overwritten, every item has one `storeId`, every list has exactly one `shoppingDate`, all timestamps are UTC epoch milliseconds, active queries exclude soft deletes, soft-deleted data stays restorable 30 days.
- No backend, analytics SDK, cloud SDK, sharing, or authentication.
- Java-only app source; no Kotlin app source, Compose, coroutines, Flow, DataStore.
- Room version 9 is owned by Phase 12 (`MIGRATION_8_9`). Phase 13 introduces no entity table, so no schema change and no Room version bump.
- JSON via Gson (already declared). NFC via Android framework APIs; no new Gradle dependency.

## In scope

- One JSON file per exported day containing all non-deleted lists for that day, items grouped by `storeId`.
- Export field set: `rawText`, `displayName`, `normalizedText`, `storeId`, `targetDate`, `quantity`, `aisle`, `bay`, `matchedProductName`, `isChecked`. Excludes internal IDs, timestamps, candidates, lookup metadata.
- Export entry point: Lists screen overflow "Export day" → date chooser → produces file → Android share sheet (`ACTION_SEND`) plus NDEF push when NFC is present.
- Import: file picker (`ACTION_OPEN_DOCUMENT`) or NFC foreground dispatch/NDEF read → parse → target-day picker (default = file's day) → confirm → union into day's lists.
- Conflict rule: on `rawText + storeId` match keep the local item and discard the incoming one; non-conflicting incoming items appended with `isChecked=false`; create list for day/store if absent, append to existing store list if present.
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

- Export selected day: one valid JSON file, all non-deleted lists for that day, items grouped by `storeId`.
- File name includes date, e.g. `fastshoppr-YYYY-MM-DD.json`.
- Share sheet offers email/cloud apps; NFC offer appears when supported via NDEF push.
- Import reads JSON, validates, presents target-day picker (default = file day), shows incoming items grouped by store with conflict note.
- On confirm: union per day+store; local item wins on `rawText + storeId`; incoming non-conflicting items added with `isChecked=false`; new list created if needed; `targetDate` set to chosen day.
- `rawText` never overwritten by import.
- Import runs off main thread; parse errors surface user-visible message; invalid file rejected without crash.
- NFC send: NDEF push of file content. NFC receive: foreground dispatch reads NDEF and opens import flow.

### Non-functional

- JSON via Gson (existing dependency).
- No network introduced by export/import itself; share/NFC are user-initiated transfers.
- Accessibility: export/import actions, target-day picker, conflict list have TalkBack labels/content descriptions.
- Privacy: exported file contains only list item data, no images, location, or contacts; user initiates every transfer.
- No secrets in source.

## Technical approach

- `domain/model/ExportListItem.java` — transient import/export record (public fields, no ids/timestamps).
- `domain/model/ExportDay.java` — day + stores + items container.
- `domain/usecase/ExportDayUseCase.java` — query non-deleted lists/items for day, serialize to JSON via Gson.
- `domain/usecase/ImportDayUseCase.java` — parse JSON, validate, compute union per day+store with local-wins rule, write lists/items.
- `domain/repository/ListExchangeRepository.java` — domain-owned export/import interface.
- `data/repository/ListExchangeRepositoryImpl.java` — Room writes via existing `ShoppingListDao`, `ListItemDao`, `StoreDao`.
- `di/RepositoryModule.java` — bind `ListExchangeRepository`.
- `ui/lists/ListsViewModel.java`, `ListsFragment.java` — export date dialog, share/NDEF trigger.
- `ui/import/ImportDayFragment.java`, `ImportDayViewModel.java` — file/NFC intake, target-day picker, conflict review, confirm.
- `res/menu`, `res/layout`, `res/values/strings.xml` — labels, content descriptions; add `ImportDayFragment` nav destination.
- Threading: Room/Gson off main thread via existing `ExecutorService`; results post to main thread via LiveData.
- NFC: NDEF push (send) and foreground dispatch + NDEF read (receive) wired in `MainActivity`/import entry; no HCE.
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

- [ ] Export selected day produces one valid JSON file with the agreed field set; internal IDs/timestamps excluded.
- [ ] Share sheet launches; NFC NDEF push offered when NFC present.
- [ ] Import parses file, defaults target day to file date, allows retarget to another day.
- [ ] Union per day+store: local wins on `rawText + storeId`; new items added `isChecked=false`; list created if absent.
- [ ] `rawText` unchanged on merged items.
- [ ] Invalid/malformed file rejected with user-visible error, no crash.
- [ ] NFC send and receive round-trip on supported device.
- [ ] Room version unchanged (no schema change); no new tables.
- [ ] New UI states have TalkBack labels/content descriptions; manual entry unaffected.
- [ ] Every test in the test plan has run and passed, including `connectedDebugAndroidTest` on the simulated device (emulator); no test has failed, errored, or been skipped.

## Test plan

| Test | Level | Notes |
|---|---|---|
| `ExportDayUseCaseTest` | Unit | Serialization field set, no ids/timestamps, empty day. |
| `ImportDayUseCaseTest` | Unit/Room | Local-wins conflict, new item `isChecked=false`, create list, retarget day, `rawText` preserved. |
| `ListExchangeRepositoryImportTest` | Room | Write/read union, soft-delete exclusion. |
| `ExportImportConnectedTest` | Instrumentation | Export → share file → import on emulator; NFC round-trip if device supports. |
| Manual demo | Manual | Steps below; result recorded in completion log. |

## Completion gate

This phase cannot be marked `done` while any required test has failed, errored, been skipped, or failed to run. That includes every test in the test plan and `./gradlew connectedDebugAndroidTest` on the simulated device (Android emulator) or a physical device. An unavailable device is not a pass: leave the phase `in-progress` or `blocked` and record the unrun test in the completion log.

## Manual demo

1. On device A, open Lists, choose a day, **Export day** → share sheet → send/save file.
2. On device B, open file picker or receive NFC → import → confirm target day (default = file date; may retarget).
3. Confirm union: existing local items kept, new items added unchecked, new list created if day absent.
4. Confirm `rawText` unchanged on merged items.
5. Run `./gradlew assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`, `connectedDebugAndroidTest`; record results in completion log.

## Risks

- NFC availability varies by device; degrade gracefully to share sheet only.
- JSON drift between devices mitigated by validation and transient schema.
- Local-wins conflict may surprise users; conflict review screen shows what was kept/discarded.

## Open questions

- NFC NDEF push API choice (`createBeam` vs `setNdefPushMessageCallback`) across API 30–36 — decide at implementation.
- File name/collision handling when importing the same day twice.

## Completion log

| Date | Commands / checks | Result | Notes |
|---|---|---|---|
| — | — | — | — |
