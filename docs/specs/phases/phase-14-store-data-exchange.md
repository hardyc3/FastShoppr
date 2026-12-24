# Phase 14 — Store Data Exchange

> Copyright (c) 2026 Hardy Cherry. All rights reserved. Source available for viewing only; no use, copying, modification, distribution, or derivative works permitted.


- **Status:** `in-progress`
- **Depends on:** 13 (Phase 13 must be `done` first; D-020 allows one active phase)
- **Owner:** agent
- **Started:** 2026-12-22
- **Completed:** —
- **Last updated:** 2026-12-22

## Goal

Let a user optionally bundle store aisle data with a day export so the receiver can shop a custom store and resolve new items to valid aisles. Compress the payload before transfer and enforce the existing 32 KB NFC cap on compressed bytes.

## Context

Phase 13 exports one day as plain JSON and skips stores whose `storeId` is unknown on the importing device (`ListExchangeRepositoryImpl:177`). Custom-store UUIDs are device-local, so a receiver cannot shop a sender's custom store or resolve new items for it. Phase 11 stores user-confirmed aisle-sign text in `aisle_signs` and deletes sign photos after review; Phase 12 keeps authoritative manual aisles in `aisle_cache` (`LookupSource.MANUAL`) with a 90-day TTL. `AisleLookupRepositoryImpl` already checks the sign corpus before `MANUAL_ONLY`, so imported signs can resolve new items even for a custom store.

This phase extends the transient Phase 13 exchange schema. No Room migration, backend, account, or image retention is introduced.

Spec precedence for this phase:

- Existing invariants remain: `rawText` is never overwritten, every item has one `storeId`, every list has exactly one `shoppingDate`, all timestamps are UTC epoch milliseconds, active queries exclude soft deletes, unknown or unresolved aisles sort last, manual aisle entries are authoritative.
- Store data access policy, permission set, and privacy rules in `10-security-privacy.md` remain; inventory and retention gain the compressed store bundle.
- Java 21 app source only; no Kotlin app source, Compose, or new Gradle dependency.

## In scope

- Export-day toggle **Include store aisle data**, default **on** (controls sign/manual-cache bundle; store descriptor is always included).
- Transient store bundle for every store represented in the exported day, covering built-in and custom stores. Export includes no internal IDs/timestamps/coordinates.
- Deterministic store mapping on import: built-in brands map by brand to the receiver's seeded store; custom stores match first active store by exact trimmed name, else undelete matching soft-deleted custom store by exact name, else create a new `CUSTOM` store with a fresh UUID.
- Per-store checkboxes in import review showing sign/cache counts and new-vs-matched status; only selected stores/groups are applied.
- Active confirmed aisle signs and manual aisle cache rows imported under remapped local store IDs; local wins on key collision (any existing local row wins), non-conflicting rows appended.
- Gzip compression of UTF-8 exchange JSON via `java.util.zip`, decompression on import, and existing 32 KB NFC cap applied to compressed bytes.
- Share sheet plus NDEF push/read for compressed payload; NFC disabled with clear message when compressed payload exceeds 32 KB.
- Export file pruning, Delete all data coverage, UI/accessibility, tests, and manual demo.

## Out of scope

- No JPEG, camera image, or capture-session transfer; sign photos stay deleted after review.
- No automatic `AisleCache` rows (`CACHE`, `AISLE_SIGN_RULE`, `AISLE_SIGN_AI`, retailer sources) and no `RejectedAisleResult` fingerprints.
- No plain Phase 13 JSON compatibility on import and no dual-format writer.
- No internal IDs exported (import creates/remaps local IDs).
- No server, cloud SDK, account, sync, real-time editing, or background transfer.
- No Room entity, DAO, schema, or version bump; no new SharedPreferences key.
- No new Gradle dependency, Kotlin app source, Compose, Gradle command, or signing change.
- No NFC HCE, tag writing, or background NFC.

## Requirements

### Functional

- Export toggle **Include store aisle data** defaults to on. When off, export still includes store descriptor per group but omits signs/manual cache rows.
- Each exported store group carries:
  - Descriptor (required): `name`, `brand`, `isCustom`, `isDefault`, `isArchived`, `addressLine`, `city`, `state`, `postalCode`. Excludes `id`, `deletedAt`, `createdAt`, `updatedAt`, `latitude`, `longitude`.
  - Items: `rawText`, `displayName`, `normalizedText`, `targetDate`, `quantity`, `aisle`, `bay`, `matchedProductName`, `isChecked`. No item `storeId`.
  - When enabled: active confirmed signs (`deletedAt IS NULL`): `aisle`, `bay`, `rawOcrText`, `normalizedTokensJson`, `confidence`. Excludes IDs and timestamps.
  - When enabled: manual cache rows (`source == LookupSource.MANUAL`): `normalizedQuery`, `aisle`, `bay`, `matchedProductName`, `matchedProductUrl`, `confidence`. Excludes IDs, `source`, and timestamps.
- Export serializes extended model to UTF-8 JSON, then gzip-compresses it. Filename `fastshoppr-YYYY-MM-DD.json.gz`; collisions use `-1`, `-2`, ... suffix. Old exports pruned with existing 10-file cap.
- NFC MIME type becomes `application/x-fastshoppr-exchange`. Compressed payload size is checked against `NfcJsonTransfer.MAX_PAYLOAD_BYTES` (32 KB): if larger, clear NDEF push, show `NFC_TOO_LARGE`, and keep the share sheet path. Never truncate store data to fit NFC.
- Import rejects plain (uncompressed) Phase 13 JSON with a user-visible invalid-file error. Import verifies gzip magic bytes, enforces a compressed-byte cap before decompression and a decompressed-byte cap plus item/sign/cache count caps to bound memory.
- Import review lists each bundled store with its sign count, manual-cache count, and whether it will map to an existing store or create a new one. Each store has a checkbox, default checked. Unticked stores are excluded from both store-data creation and item import.
- Store mapping on confirm:
  - Built-in brands `WALMART` and `SMITHS` map to the receiver's active seeded store for that brand; no duplicate store is created.
  - Custom stores match the first active custom store with the same exact name (trimmed). If no active match exists, a matching soft-deleted custom store is restored; otherwise create one new `CUSTOM` store with a fresh UUID. Ambiguous duplicate names resolve to the first active/deleted match in stable ID order.
  - All imported items, signs, and manual cache rows use the resolved local store ID.
- Conflict keys (`rawText + storeId`) for item union are computed after store remapping, across all non-deleted same-day lists on the target date; local item wins, non-conflicting incoming items added unchecked, active target-date list created if absent.
- Aisle collisions on the mapped store:
  - Sign key = trimmed `aisle + bay`; local sign wins on match, non-conflicting incoming signs appended.
  - Manual cache key = `normalizedQuery`; any existing local cache row wins on match, non-conflicting incoming rows appended.
  - Report added and skipped counts for signs and manual cache rows.
- Imported signs are written as active `AisleSign` rows with fresh IDs and `createdAt`/`updatedAt = now`. Imported manual cache rows are written with `LookupSource.MANUAL`, `fetchedAt = now`, `expiresAt = now + 90 days` (D-058).
- Receiver adding a new item to a mapped store with an imported sign corpus gets on-device sign matching (`AISLE_SIGN_RULE` deterministic, or `AISLE_SIGN_AI` only if opted in and foreground), with `rawText` unchanged. Manual entry still wins.
- Export and import file/network/DB work runs off main thread; results post to main thread via LiveData.
- Export uses batched DB reads (lists-by-day, items-by-listIds, stores-by-ids, signs-by-storeIds, manual-cache-by-storeIds).
- "Delete all data" clears imported store data through existing store/sign/cache cleanup and deletes all compressed exports.
- Export UI shows note: export is not encrypted; share/store only with trusted contacts and safe locations.

### Non-functional

- Zero new Gradle dependencies: compression uses `java.util.zip` from the JDK/Android platform.
- Privacy: exported store data is user-initiated, locally compressed (not encrypted), and contains no photos, coordinates, or internal IDs/timestamps. Address text exports only when present on the store.
- Accessibility: export toggle, import per-store checkboxes, store counts, and error banners have TalkBack labels/content descriptions.
- No raw item text, sign OCR text, store addresses, or payload bytes in logs.

## Technical approach

- `domain/model/ExportDay.java`, `domain/model/ExportListItem.java` — transient store group with required `store` descriptor and optional `signs`/`manualCache`; no IDs; validate caps and required fields on parse.
- `domain/model/ExportStore.java`, `domain/model/ExportAisleSign.java`, `domain/model/ExportManualCache.java` — transient value models for store bundle; no IDs or timestamps.
- `domain/format/ExchangeJsonCodec.java` — serialize/deserialize extended model; keep JSON validation separate from compression.
- `domain/format/ExchangeGzipCodec.java` — `GZIPOutputStream`/`GZIPInputStream` wrapper with compressed/decompressed byte caps and gzip magic check.
- `domain/usecase/ExportDayUseCase.java` — accept `includeStoreData`, write `.json.gz`, apply existing prune.
- `domain/usecase/ImportDayUseCase.java` — decompress, parse, validate, preview/apply with selected group keys.
- `domain/repository/ListExchangeRepository.java`, `data/repository/ListExchangeRepositoryImpl.java` — load/store bundles via batched DAO reads, resolve store mapping, remap IDs, merge signs/manual cache in same Room transaction as item commit.
- `ui/lists/ListsViewModel.java`, `ListsFragment.java` — export toggle (default on), filename/NFC push for compressed bytes.
- `ui/importation/ImportDayViewModel.java`, `ImportDayFragment.java`, `ImportReviewAdapter.java`, `ImportPlan.java`, `ImportResult.java` — per-store selection state and applied store-data counts.
- `ui/common/NfcJsonTransfer.java`, `MainActivity.java`, `res/xml/file_paths.xml`, manifest MIME filter — compressed MIME type and `.json.gz` share path.
- `res/layout`, `res/values/strings.xml` — toggle, per-store rows, count summaries, error strings.
- `10-security-privacy.md` — data inventory and retention entries for the compressed store bundle.
- Threading: existing `ExecutorService` for Room, Gson, gzip, and file I/O.
- Dependency additions: none.

## Data changes

- No Room entity, DAO, migration, or version bump; Room stays version 9.
- No new SharedPreferences key.
- New transient exchange models only; imported rows reuse `stores`, `aisle_signs`, `aisle_cache`, `list_items`, and `shopping_lists` tables.

## UI changes

- Lists screen export dialog gains **Include store aisle data** switch, default on.
- ImportDayFragment review gains per-store checkbox rows showing store name, mapped/new status, sign count, and manual cache count.
- Error states: oversized compressed payload, gzip magic/size failure, malformed JSON, uncompressed Phase 13 file rejected, all stores unticked.
- TalkBack labels/content descriptions on the toggle, each store checkbox, and error banners.

## Acceptance criteria

- [ ] Export toggle defaults on; off produces item-only payload; on includes store descriptor, active confirmed signs, and manual cache rows for every store in the day with no IDs or timestamps.
- [ ] Payload is gzip-compressed UTF-8 JSON written to `fastshoppr-YYYY-MM-DD.json.gz` with collision suffixes and 10-file pruning.
- [ ] NFC push uses `application/x-fastshoppr-exchange`; compressed payload over 32 KB disables NDEF push with `NFC_TOO_LARGE` while share sheet remains available.
- [ ] Import decompresses valid payloads and rejects plain Phase 13 JSON, invalid gzip, and oversized/bomb payloads with a user-visible error and no crash.
- [ ] Import review shows per-store checkboxes, sign/cache counts, and new-vs-matched status; unticked stores are excluded.
- [ ] Built-in stores map by brand to seeded stores; custom stores map to first active exact-name match or create a new custom store with fresh UUID.
- [ ] Item conflict keys use remapped `storeId`; local wins, non-conflicting items added unchecked, active target-date list created if absent, `rawText` unchanged.
- [ ] Sign and manual-cache merges are local-wins per key with counts reported; imported manual cache rows use `LookupSource.MANUAL` and 90-day TTL from import time.
- [ ] New items added on the receiver for a mapped store with imported signs resolve via sign matching; manual entry still wins.
- [ ] "Delete all data" clears imported store data and compressed exports.
- [ ] Room version unchanged (9); no new tables; no new Gradle dependency.
- [ ] New UI states have TalkBack labels/content descriptions.
- [ ] Every test in the test plan has run and passed, including `connectedDebugAndroidTest` on the simulated device (emulator); no test has failed, errored, or been skipped.

## Test plan

| Test | Level | Notes |
|---|---|---|
| `ExchangeGzipCodecTest` | Unit | Round-trip, gzip magic, compressed/decompressed caps, corrupt gzip, plain JSON rejected. |
| `ExportDayStoreDataTest` | Unit | Toggle default/on/off, descriptor field set, no IDs/timestamps/coordinates, `.json.gz` naming and pruning. |
| `ImportDayStoreDataTest` | Unit/Room | Decompress → validate → preview/apply, per-store exclusion, invalid file errors. |
| `ListExchangeRepositoryStoreDataTest` | Room | Store mapping (brand, first active exact name, create new), ID remap, local-wins sign/cache merge, 90-day TTL, item conflict keys after remap. |
| `ImportStoreResolutionTest` | Unit | Built-in brand mapping, duplicate-name tie-break, archived/soft-deleted store exclusion, new item sign resolution. |
| `NfcJsonTransferGzipTest` | Unit/Instrumentation | MIME type, fitsNdef on compressed bytes, 32 KB boundary, NDEF read/write round-trip. |
| `ExportImportStoreDataConnectedTest` | Instrumentation | Device A export → compressed payload → Device B import review → confirm → new item resolves via imported sign corpus; Delete all data cleanup. |
| Manual demo | Manual | Steps below. |

## Completion gate

This phase cannot be marked `done` while any required test has failed, errored, been skipped, or failed to run. That includes every test in the test plan and `./gradlew connectedDebugAndroidTest` on the simulated device (Android emulator) or a physical device. An unavailable device is not a pass: leave the phase `in-progress` or `blocked` and record the unrun test in the completion log.

## Manual demo

1. On device A, create a custom store with a name and address, capture and confirm aisle signs, and enter manual aisles for items.
2. Open Lists, select that day, leave **Include store aisle data** on, export, and send the `.json.gz` file (share sheet, or NFC if ≤ 32 KB).
3. On device B, import the file, inspect per-store checkboxes and counts, untick one store to confirm exclusion, then confirm.
4. Verify new store/sign/manual-cache rows, `rawText` unchanged, local-wins merges, and manual cache TTL.
5. Add a new item to the mapped custom store on device B; confirm it resolves via the imported sign corpus and manual entry still wins.
6. Repeat export with **Include store aisle data** off; confirm unknown-store skip behavior still matches Phase 13.
7. Run `./gradlew assembleDebug`, `testDebugUnitTest`, `lintDebug`, `spotlessCheck`, `connectedDebugAndroidTest`; record results in the completion log.

## Risks

- Gzip payload can still exceed 32 KB; NFC is blocked with a clear message and share sheet remains. Accepted tradeoff: no lossy truncation.
- Exact-name matching can attach aisles to a different branch with the same name; per-store review shows matched store name and count.
- Plain Phase 13 JSON is intentionally rejected; all devices must run Phase 14+ to exchange files (app is unpublished).
- Imported manual cache and signs can be stale; 90-day manual TTL, local-wins rule, and "Not right?" correction remain available.
- Zip-bomb input is bounded by compressed and decompressed byte caps plus row-count caps before allocation.

## Open questions

- None. Product decisions settled 2026-12-22 during the grill-me interview.

## Completion log

| Date | Commands / checks | Result | Notes |
|---|---|---|---|
| 2026-12-22 | `./gradlew :app:compileDebugJavaWithJavac :app:compileDebugUnitTestJavaWithJavac :app:compileDebugAndroidTestJavaWithJavac` | pass | Main/unit/androidTest compile. |
| 2026-12-22 | `./gradlew testDebugUnitTest` | pass | All unit tests pass (includes ExchangeGzipCodecTest, ExportDayStoreDataTest, ImportDayStoreDataTest, ImportStoreResolutionTest, NfcJsonTransferGzipTest, updated exchange tests). |
| 2026-12-22 | `./gradlew assembleDebug lintDebug spotlessApply spotlessCheck` | pass | Build/lint/format pass. |
| 2026-12-23 | `./gradlew connectedDebugAndroidTest` (emulator-5554) | pass | 94/94 passed, 0 failed, 0 skipped (includes ExportImportConnectedTest, ListExchangeRepositoryStoreDataTest, ExportImportStoreDataConnectedTest). |
| 2026-12-23 | Manual demo | not run | No interactive two-device/manual UI demo executed; phase remains in-progress. |
| 2026-12-24 | Schema/behavior updates + refactor | pass | Export has no IDs (store descriptor required); import keys by group index; soft-deleted custom store undeleted on exact-name match; export note added (not encrypted/trusted share); URL/token validation added; export uses batched DAO reads; merge logic split to `AisleExchangeMerger`; unit+connected tests rerun. |
