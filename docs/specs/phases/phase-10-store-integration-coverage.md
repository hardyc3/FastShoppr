# Phase 10 — Store Integration Coverage

> Copyright (c) 2026 Hardy Cherry. All rights reserved. Source available for viewing only; no use, copying, modification, distribution, or derivative works permitted.


- **Status:** `done`
- **Depends on:** Phase 9
- **Owner:** unassigned
- **Started:** 2026-11-25
- **Completed:** 2026-11-29
- **Last updated:** 2026-11-29

## Goal

Make aisle finding work for every supported store. Walmart keeps its verified
foreground WebView path. Smiths uses a shared public-page search-first path:
search the retailer, open the first query-matching same-retailer product result,
and parse the visible aisle/bay. Target, Home Depot, and Lowe's are no longer
supported brands (D-056, D-059).

## Context

Phase 9 released a generic WebView branch picker and automated aisle lookup for
Walmart and Home Depot. Phase 10 originally verified no-go states for Home
Depot, Lowe's, Target, and Smiths (D-053/D-054). The user then reported that
Smiths, Lowe's, and Home Depot do show aisles after a user picks a specific item
from a search; Target does not. That superseded the earlier "no aisle anywhere"
conclusion for those three brands.

Live probes from this environment remain mixed: Walmart product pages expose
aisles; repeated Home Depot and Lowe's probes returned HTTP 403/Akamai
`Access Denied`, so those brands were removed under D-059. Smiths product pages
load but can hide availability/aisle when the item is unavailable or the
shopping modality is not in-store. Those states must produce `Blocked` or
`NotFound`, never an invented aisle. See D-055, D-056, and D-059.

## In scope

- Shared search-first HTTP lookup for Smiths, reusing the existing repository,
  cache, and rate-limit contracts.
- Explicit first-match trade-off: the first query-matching same-retailer product
  link is used; unrelated carousel links are skipped. Low-confidence parses
  surface as `NEEDS_REVIEW`, and manual aisle entry remains available.
- Remove Target, Home Depot, and Lowe's from the enum, seeds, locator pages, UI
  pickers, lookup support, and strings. Target's existing `MIGRATION_6_7` stays;
  no new migration is added for Home Depot/Lowe's because the app is unpublished.
- Sanitized fixtures and unit tests for Smiths search links, product aisle
  parsing, blocked pages, no-aisle pages, HTTP 403/429, and two-request rate
  limiting.
- Updated instrumentation tests for the two-brand picker, add-store first-use
  prompt, and saved-branch summary.
- Updated manual matrix with device, date, and live page state for Walmart and
  Smiths.
- Walmart regression smoke only; no redesign of the working WebView lookup.
- Fix status-bar notification icons to match the current launcher icon.

## Out of scope

- Automated lookup or branch location for custom stores; manual aisle entry is
  guaranteed.
- Target, Home Depot, or Lowe's lookup or branch picker; no brand-removal
  migration is added before publication.
- Reworking the Walmart WebView foreground-service design.
- Backend, cloud sync, sharing, or authentication.
- Google Maps Popular Times or busyness scraping.
- Kotlin app source, coroutines, Flow, or Jetpack Compose.
- Bypassing 403s, bot challenges, logins, CAPTCHAs, paywalls, or access controls.

## Requirements

- Follow the store data access policy in `03-store-integration.md`: public pages
  only, identifying User-Agent, at most one request per second per store, the
  shipped 60-day result cache, and a clear stop on HTTP 403/429 or a bot
  challenge. D-058 supersedes the TTL to 90 days, implemented in Phase 12.
- Do not run lookups for items the user did not enter.
- `rawText` is never overwritten by a store match or an AI suggestion; a matched
  product is stored in `matchedProductName`.
- Store branch selection stays explicit user context. A saved branch is not
  proof of an aisle.
- Aisles are stored as strings, sorted with the documented comparator, and
  unknown/unresolved aisles sort last in either direction.
- Walmart WebView lookups continue through the foreground service.
- New Room migrations are validated with `MigrationTestHelper`.
- Required commands pass with no failing, errored, skipped, or unrun tests,
  including `connectedDebugAndroidTest` on a device or emulator.

## Technical approach

- `RetailSiteConfig` holds the Smiths search URL, host, product-path token, and
  `LookupSource`.
- `RetailHttpLookupService` fetches the search page, selects the first
  query-matching same-host HTTPS product link, reserves a second rate-limit
  slot, fetches that product page, and hands the HTML to `RetailPageParser`.
- `RetailPageParser` detects access blocks/challenges before parsing, prefers a
  store-specific availability line matching the selected store name/city,
  rejects a labelled line for a different store, treats an unlabelled visible
  aisle as lower confidence than a store-labelled line, and returns `Found`,
  `Multiple`, `NotFound`, or
  `Blocked`.
- Hilt provides the Smiths service instance into the existing
  `Set<StoreLookupService>`; the repository still owns cache, retries, and
  item updates.
- `StoreLookupSupport` marks Walmart/Smiths `ENABLED` and custom/null
  `MANUAL_ONLY`.
- No new dependency; Jsoup and OkHttp are already pinned.

## Data changes

- Room version `7` adds `MIGRATION_6_7`: Target rows become archived custom
  stores named `Removed store`, and the old Target cache row is deleted.
- Home Depot and Lowe's are removed without a schema change because the app is
  unpublished; Phase 12 retains Room version 8 for its rejection table (D-059).
- Cache entries stay brand-scoped via `AisleCache.source` and store brand checks.
- No new entity fields.

## UI changes

- Reuse the existing branch picker, add-store prompt, Organize screen, and
  aisle-sort controls.
- The brand array now has two entries: Walmart and Smiths.
- Existing lookup error, `NEEDS_REVIEW`, and accessibility labels are reused.
- Notification small icon uses `ic_stat_fastshoppr`, matching the launcher silhouette.

## Acceptance criteria

- [x] Smiths search → first product → aisle parse works from sanitized
      fixtures; a product without a visible aisle returns `NotFound`.
- [x] Live Smiths search → first product → aisle succeeds with user-supplied
      public page proof from a desktop browser on 2026-11-29: exact search URL,
      public results page with no challenge, first query-matching same-retailer
      `/p/` link, and product page showing `Located in AISLE 26`. Manual app demo
      was user-reported complete; instrumentation reran on `emulator-5554`
      (Android 16 / API 36).
- [x] Only the first query-matching same-retailer product link is followed;
      off-host and unrelated carousel links are ignored; two requests per lookup
      are rate limited.
- [x] The selected store's availability block wins; a labelled aisle for a
      different store is not inferred.
- [x] HTTP 403/429 and challenge markers stop before any further fetch.
- [x] Low-confidence parses and their cache hits stay `NEEDS_REVIEW`.
- [x] Target, Home Depot, and Lowe's are absent from picker, seeds, branch
      locator, and lookup support; no new migration is needed before publication.
- [x] Cache reuse stays brand-scoped and expires after the shipped 60 days;
  D-058's 90-day TTL is implemented in Phase 12.
- [x] `rawText` and `displayName` are unchanged; `matchedProductName` and
      `matchedProductUrl` are populated separately.
- [x] Walmart regression smoke passes with no change to its lookup behavior.
- [x] Organizing progress, organizing completion, and scheduled notifications use
      the `ic_stat_fastshoppr` status-bar icon on device, asserted by
      `NotificationIconTest`; the manual visual demo remains in the legacy demo steps.
- [x] New behavior has unit and instrumentation tests at the appropriate level.
- [x] All required commands pass on the current code, including
      `connectedDebugAndroidTest`; no test has failed, errored, been skipped, or
      failed to run.
- [x] No secrets, debug shortcuts, or unlogged dependency additions remain.

## Test plan

| Test | Level | Notes |
|---|---|---|
| Retail page parser | Unit | Smiths query-aware link selection, store context, aisle/bay, blocked, no aisle, low confidence |
| Retail page parser — live markup | Unit | Sanitized 2026-11-29 public tag `Located in AISLE 26`; aisle `26`, embedded bay ignored |
| Retail page parser — live search markup | Unit | Sanitized 2026-11-29 public search HTML; first query-matching `/p/` link is the Morton product URL |
| Retail HTTP service — live proof | Unit | Feeds sanitized live search + product fixtures; opens exact product URL and parses aisle `26` |
| Retail HTTP service + repository | Unit | Smiths search-to-product flow, 403/429, no product link, search/product rate-limit slots |
| Lookup/cache/rate-limit | Unit | Brand-scoped cache, shipped 60-day expiry, block stop, first-result behavior |
| Store capability | Unit | Two enabled brands, custom/manual-only, no Target/Home Depot/Lowe's |
| Migration 6→7 | Android | Target row archived as custom; stale cache removed |
| Branch picker + add-store prompt | Espresso | Walmart/Smiths, first-use prompt, prefilled picker, saved summary |
| Aisle sort / custom manual aisle | Unit + Espresso | Unknown aisles last; custom stays manual |
| Notification status icon | Instrumentation + manual | `NotificationIconTest` asserts `ic_stat_fastshoppr` on device; manual demo checks the visual result |
| Per-brand manual matrix | Manual | Walmart regression and Smiths live results recorded in completion log |

## Completion gate

This phase cannot be marked `done` while any required test has failed, errored,
been skipped, or failed to run. That includes every test in the test plan and
`./gradlew connectedDebugAndroidTest` on the simulated device (Android emulator)
or a physical device. An unavailable device is not a pass.

## Manual demo

For Smiths, and once for Walmart as a regression smoke:

1. Add the brand to a list with no saved branch and confirm the brand-prefilled
   branch picker opens; select a branch from the public locator page.
2. Add an item whose aisle is known in that store, then add a second item with
   no resolvable aisle.
3. Organize the list. Confirm that the first query-matching product result's aisle is used or
   held as `NEEDS_REVIEW` when confidence is low, that the unresolved item sorts
   last, and that `rawText` is unchanged.
4. Toggle sort direction and confirm unknown aisles still sort last.
5. Re-run organize from cache and confirm the shipped 60-day cached aisle is
   reused. Phase 12 moves the TTL to 90 days.
6. Confirm a blocked or no-aisle page produces the documented state rather than
   a wrong aisle.
7. While organizing, check the status-bar notification icon. It must use the
   same cart-and-list silhouette as the launcher icon, not the old bag icon.

Custom-store check: add a custom store and confirm aisle entry is manual only.

## Risks

- First query-matching result can be the wrong variant. Mitigation: store the matched
  product URL/name, downgrade low-confidence parses to `NEEDS_REVIEW`, and keep
  manual entry available (D-055).
- Retailer markup changes break parsers. Mitigation: sanitized fixtures and
  fast failure to manual aisle entry.
- Bot challenges or hidden availability on Smiths. Mitigation: stop with a clear
  message; never bypass the challenge or invent an aisle.
- Cache cross-contamination between brands. Mitigation: brand-scoped keys and
  dedicated cache tests.
- Manual tests depend on live retailer pages. Mitigation: record date, device,
  and page state for each result.

## Resolved questions

- Does Target expose a usable public aisle on a product page? **Answered:** no.
  Target is removed from supported brands and stored rows are archived as
  custom (D-056).
- Are Home Depot and Lowe's still supported? **Answered:** no. Repeated HTTP 403
  and Akamai `Access Denied` probes led to removal under D-059; no migration is
  needed because the app is unpublished.
- Does Smiths expose aisles? **Answered:** yes, after a user selects a specific
  search result; the app uses the first query-matching product result as a
  documented trade-off (D-055). Live access can still be blocked or unavailable,
  which must surface as `Blocked`/`NotFound`.
- Is one physical branch enough for the manual matrix? **Answered:** one branch
  is enough while live Smiths pages can be blocked or hide availability; blocked
  states are recorded with device and date.
- Does Walmart remain in scope? **Answered:** yes as a regression smoke only;
  its WebView foreground-service design is unchanged.

## Completion log

| Date | Commands / checks | Result | Notes |
|---|---|---|---|
| 2026-11-25 | `./gradlew assembleDebug testDebugUnitTest lintDebug spotlessCheck` | PASS | 312 unit tests, 0 failures, 0 errors, 0 skipped. Known ML Kit Kotlin metadata `e:` messages remain from the pinned dependency; `lintDebug` and `spotlessCheck` pass. |
| 2026-11-25 | `ANDROID_SERIAL=emulator-5554 ./gradlew connectedDebugAndroidTest` | PASS | 51 tests, 0 failures, 0 errors, 0 skipped on `emulator-5554` (`sdk_gphone64_x86_64`, API 36). Included five-brand first-use picker, prefilled picker, saved-branch summary, and resource-copy tests. |
| 2026-11-25 | Public-page and emulator browser probes | PASS with no-go results | Original matrix below; no bot challenge was bypassed. |
| 2026-11-25 | Search-first follow-up probes via Chrome DevTools Protocol | Mixed | Walmart aisles confirmed earlier; HD error page and Lowe's `Access Denied` reproduced; Smiths product HTML loaded but the sampled milk item showed `Unavailable` with no aisle. User-confirmed aisle pages for the three brands still need a shared URL/screenshot before live parser verification is claimed. |
| 2026-11-25 | `./gradlew spotlessApply assembleDebug testDebugUnitTest lintDebug spotlessCheck` | PASS | Follow-up with search-first parser, Target removal, migration 6→7, and code-review fixes: 336 unit tests, 0 failures, 0 errors, 0 skipped. Known ML Kit Kotlin metadata `e:` messages remain from the pinned dependency; lint and formatting pass. |
| 2026-11-25 | `ANDROID_SERIAL=emulator-5554 ./gradlew connectedDebugAndroidTest` | PASS | Follow-up: 51 tests, 0 failures, 0 errors, 0 skipped on `emulator-5554` (API 36), including four-brand picker, migration 6→7, and the stabilized typed-capture wait. |
| 2026-11-25 | Two-axis code review and remediation | PASS with one open live gap | Fixed first-match link selection, selected-store availability context, page-title product name, low-confidence cache status, and stale connected assertions. Live aisle success for the three non-Walmart brands still needs user-provided pages. |
| 2026-11-29 | `./gradlew spotlessCheck assembleDebug testDebugUnitTest lintDebug compileDebugAndroidTestJavaWithJavac` | PASS | D-059 removed Home Depot/Lowe's without a Room migration because the app is unpublished, switched Smiths search to `search?query=`, and replaced notification small icons with `ic_stat_fastshoppr`. 328 unit tests, 0 failures, 0 errors, 0 skipped. Known ML Kit Kotlin metadata `e:` messages remain from the pinned dependency; lint and formatting pass. |
| 2026-11-29 | `./gradlew connectedDebugAndroidTest` | PASS | 52 tests, 0 failures, 0 errors, 0 skipped on `R5CT7058L2A` (`SM_A536U1`, API 36). Covers the two-brand UI changes and asserts that organizing progress, organizing completion, and scheduled notifications all use the `ic_stat_fastshoppr` status-bar icon. |
| 2026-11-29 | User-supplied public Smiths product page | Product-page PASS | `https://www.smithsfoodanddrug.com/p/morton-iodized-table-salt/0002460001003` loaded publicly with no login, CAPTCHA, or challenge. Store context `Saratoga Springs Marketplace`; visible tag `Located in AISLE 26`; embedded bay `10` not used as visible proof. Sanitized fixture and parser test added. Device not stated; strict search → first-product proof still open. |
| 2026-11-29 | `./gradlew spotlessCheck assembleDebug testDebugUnitTest lintDebug compileDebugAndroidTestJavaWithJavac` | PASS | After the sanitized live-markup fixture/test: 329 unit tests, 0 failures, 0 errors, 0 skipped. Known ML Kit Kotlin metadata `e:` messages remain from the pinned dependency; lint and formatting pass. |
| 2026-11-29 | `./gradlew connectedDebugAndroidTest` rerun | NOT RUN | No device or emulator attached after the unit-only fixture/test addition. Earlier PASS on `R5CT7058L2A` still applies to unchanged app and instrumentation code; reconnect a device to rerun. |
| 2026-11-29 | User-supplied public Smiths search HTML (desktop browser) | PASS | Exact URL `https://www.smithsfoodanddrug.com/search?query=Morton%20Iodized%20Table%20Salt`; first query-matching same-retailer `/p/` link is `https://www.smithsfoodanddrug.com/p/morton-iodized-table-salt/0002460001003`. Page state: public results, no challenge markers; `Sign In to Add` is a cart action, not an access block. The first card also showed `Aisle 26`. Sanitized live-search fixture, parser test, and end-to-end service test added. Combined with the product-page proof, the strict search → first product → aisle gap is closed. No login, CAPTCHA, or challenge was bypassed. |
| 2026-11-29 | User-reported manual demo | PASS | User confirmed the manual tests were complete after the two-brand UI and notification-icon changes. Page proof source was a desktop browser; instrumentation device is recorded in the final gate below. |
| 2026-11-29 | `./gradlew spotlessCheck assembleDebug testDebugUnitTest lintDebug compileDebugAndroidTestJavaWithJavac connectedDebugAndroidTest` | PASS | Final gate on current code: 331 unit tests and 52 connected tests, 0 failures, 0 errors, 0 skipped. Connected device `emulator-5554` (`sdk_gphone64_x86_64`, Android 16 / API 36). Known ML Kit Kotlin metadata `e:` messages remain from the pinned dependency; lint and formatting pass. |

### Verification complete

- Product-page proof: the user-supplied public Smiths page showed `Located in
  AISLE 26` at `Saratoga Springs Marketplace` on 2026-11-29. Sanitized fixture
  and parser test cover the visible markup; embedded bay data is ignored.
- Search-first proof: the user-supplied search HTML from a desktop browser on
  2026-11-29 showed the exact expected product URL as the first query-matching
  same-retailer result, with no challenge or access block. A sanitized fixture,
  parser test, and service test cover the full search → product → aisle path.
- Required commands all pass on the current code, including
  `connectedDebugAndroidTest` on `emulator-5554`; Walmart regression remains PASS.
- Phase 10 is ready for review. Phase 11 and Phase 12 remain `not-started`.

### Original per-brand manual matrix (2026-11-25, `emulator-5554`, API 36)

| Brand | Branch picker | Public page state | Aisle / result | Sort / demo steps 2–5 | Fallback and cache |
|---|---|---|---|---|---|
| Walmart | PASS from Settings and add-store prompt | Three product pages loaded for Payson Supercenter with visible aisles: milk `A40`, two Eggland's Best egg products `A28` | Existing WebView path unchanged | PASS in instrumentation with manual aisle values | Manual aisle available; 60-day cache unit-verified |
| Home Depot | Removed from supported brands (D-059) | HTTP 403 with identifying UA; Chrome error page, no aisle | `Blocked` before removal; no migration before publication | No automated aisle to sort | Manual aisles remain editable |
| Lowe's | Removed from supported brands (D-059) | Akamai `Access Denied` over HTTP and in Chrome | `Blocked` before removal; no migration before publication | No automated aisle to sort | Manual aisles remain editable |
| Target | PASS from Settings and add-store prompt | `Human verification` challenge in Chrome; static HTML has no aisle | Removed from supported brands in the follow-up | N/A | Archived as custom by migration 6→7 |
| Smiths | PASS from Settings and add-store prompt | Product page loads with availability but no public aisle for the sampled item; live aisle proof still open | `NotFound` before the search-first follow-up | No automated aisle to sort | Manual aisle available; fixtures cover parse states |
| Custom | Not required; no locator page | No public-page lookup attempted | No automated lookup | Manual aisle A12 added, edited, checked, and sorted | No automated lookup |

2026-11-29 Smiths proof update: the user supplied public pages loaded from a
desktop browser without a challenge. The product page showed `Located in AISLE
26` for the selected branch `Saratoga Springs Marketplace`. The exact search
page then showed the first query-matching same-retailer `/p/` link pointing to
that product URL, with `Aisle 26` visible on the first card. Sanitized fixtures
record both states; the service test covers the complete flow. No access control
was bypassed.

### Earlier-phase gap reconciliation

- Phase 6 live store context and manual matrix: Walmart live branch context and
  three live aisle results were observed on `emulator-5554` (milk `A40`, two egg
  products `A28`). Smiths live aisle verification remains environment-dependent
  and is recorded above; Home Depot and Lowe's were removed under D-059.
- Phase 5 Gemini Nano availability remains an accepted device limitation; no
  Phase 10 change.
- Phase 8 review-line deferral parsing remains out of Phase 10 scope.
- Stale status wording in previous phase files and D-046–D-054 is historical;
  D-055 and D-056 record the search-first follow-up and Target removal, and
  D-059 records the Home Depot/Lowe's removal without a pre-publication migration.
