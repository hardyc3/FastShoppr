# Store Integration Specification

> Copyright (c) 2026 Hardy Cherry. All rights reserved. Source available for viewing only; no use, copying, modification, distribution, or derivative works permitted.


## Scope

MVP automated lookup supports:

| Store | Method | Store context | Status |
|---|---|---|---|
| Walmart | WebView extraction | Branch picked in WebView | Phase 6; Phase 10 regression passed |
| Smiths | Search-first HTTP → first query match → aisle | Branch picked in WebView | Phase 10 follow-up (D-055) |
| Target | Removed | — | No public aisle; stored rows archived as custom (D-056) |
| Custom stores | Manual aisle only | — | No automated lookup |

Home Depot and Lowe's are no longer supported brands; repeated live probes returned HTTP 403 and Akamai `Access Denied` (D-059). No brand-removal migration is needed because the app is unpublished. Manual aisle entry is always available and must never depend on a successful lookup. Smiths shows aisles only after a specific search result is opened, so the app follows the first query-matching same-retailer product result and records that trade-off (D-055). A blocked page, missing product link, or missing aisle produces `Blocked`/`NotFound` with manual fallback. Walmart remains the foreground WebView lookup and passed the regression smoke. Target was removed because it exposes no public aisle (D-056).

## Access policy

- Query only public retailer pages.
- Set a descriptive user agent that identifies FastShoppr.
- Limit to one request per second per store, including each followed redirect hop.
- Cache successful results for 60 days; Phase 12 changes this to 90 days (D-058).
- Follow only validated HTTPS redirects that stay within the original retailer host family; never follow an HTTPS-to-HTTP or cross-host redirect (D-060).
- Do not retry aggressively after a block.
- Stop on HTTP 403, 429, CAPTCHA, or bot challenge and show a clear message.
- Never bypass authentication, paywalls, or access controls.
- Never crawl entire catalogs or run lookups for items the user did not enter.
- Record assumptions in this spec and keep sanitized fixtures for tests.

## Branch picker (Phase 9)

Settings has a brand selector and a **Pick branch** button. Tapping **Pick
branch** opens that brand's public store-locator page in a WebView. The user
navigates the page, selects and confirms a branch, and the app saves one branch
per brand. First use of a store requires a branch pick; Settings can change it
later. The saved branch is displayed on the Organize screen for brands present
on the list. It is **display context only**: it never rewrites `rawText`, never
replaces an aisle, and does not claim that an automated result was proven
against that branch.

Supported locator brands and public pages (documented assumptions, not
guaranteed APIs):

| Brand | Public page |
|---|---|
| Walmart | `https://www.walmart.com/store/finder` |
| Smiths | `https://www.smithsfoodanddrug.com/stores/search` |

Custom stores have no automated locator and no **Pick branch** action.

Rules:

- Save only the selected branch name and street/city/state metadata in
  SharedPreferences, one value per brand. Do not store a ZIP, coordinates, or a
  locator cache; discard postal codes parsed from a retailer page before saving
  or displaying the branch.
- Do not request location permission and do not add a location provider
  dependency.
- Do not fetch, parse, rank, or cache locator responses over HTTP. The WebView
  is the only locator surface and the user drives selection.
- Set the WebView user agent to identify FastShoppr. Restrict navigation to the
  selected brand's public locator domain over HTTPS; expose no
  `JavascriptInterface` and no app data to page scripts.
- If the page is blocked or unavailable, show a clear message and let the user
  retry from Settings. Manual aisle entry remains available.
- **Delete all data** clears all saved branches.

## Lookup contract

```java
public interface StoreLookupService {
    StoreBrand getBrand();
    CompletableFuture<StoreLookupResult> lookup(StoreLookupRequest request);
}

public final class StoreLookupRequest {
    private final String rawText;
    private final String displayName;
    private final String normalizedText;
    private final Store store;
    // constructor and getters omitted
}

public sealed interface StoreLookupResult permits Found, Multiple, NotFound, Blocked, Error {

    record Found(
            String aisle,
            String bay,
            String productName,
            String productUrl,
            Float confidence,
            LookupSource source
    ) implements StoreLookupResult {}

    record Multiple(List<Found> candidates) implements StoreLookupResult {}

    record NotFound(String reason) implements StoreLookupResult {}

    record Blocked(String reason) implements StoreLookupResult {}

    record Error(AppError error) implements StoreLookupResult {}
}
```

The repository decides whether to use cache, network, or a manual override. The UI never calls a store client directly.

## Query normalization

- Lowercase with `Locale.US`.
- Strip punctuation except digits and letters.
- Collapse whitespace.
- Remove leading list markers such as `-`, `*`, `1.`.
- Keep size and quantity words in the query when they may affect matching.
- Generate alternate queries for retries:
  1. Normalized display name.
  2. Display name without quantity/size tokens.
  3. Singularized last word when a simple rule applies.
  4. First two meaningful words.
- Stop after at most three query variants per item per run.
- Do not invent brands or product categories.

## Walmart WebView integration

Walmart is JavaScript-heavy and does not reliably expose aisle data in static HTML. Use a WebView-based extractor.

### Requirements

- Run inside a foreground service with a visible persistent notification during lookup runs (Phase 7). Until then, lookups run only as explicit, user-initiated in-app actions (foreground harness).
- Show progress such as "Checking Walmart: 3 of 12 items".
- Use a dedicated WebView instance; do not reuse a user-visible browser tab.
- Enable JavaScript and DOM storage.
- Set the selected store context before searching.
- Search the user's item, wait for results, and extract aisle/store availability data from the rendered DOM or page JSON.
- Prefer structured JSON embedded in the page over brittle CSS selectors.
- Inject JavaScript through `evaluateJavascript` and parse the returned JSON with Gson.
- Cap each item lookup with a timeout (default 20 seconds).
- Destroy the WebView when the run completes.
- Do not run WebView work in a plain `Worker`.

### Store context

- Use the branch saved for Walmart via **Pick branch**. If none is saved, open
  the branch picker before the lookup.
- The branch can be changed in Settings.
- If store context cannot be established, return `NEEDS_REVIEW` rather than guessing.
- Do not silently use a store from another city or state.

### Failure behavior

- If Walmart shows a CAPTCHA, sign-in wall, or block page, stop the run and surface `Blocked`.
- If the DOM changes, return `ParserFailed`; keep the item unresolved.
- If the item is online-only or not stocked locally, return `NotFound` with a clear reason.
- Cache successful aisle results keyed by store and query.

### Testing

- Keep sanitized HTML/JSON fixtures from Phase 0.
- Unit-test the extractor against fixtures without a WebView.
- Provide one manual instrumentation test or a debug-only harness for live extraction.
- Never run live tests in CI by default.

## Search-first HTTP integration (Smiths)

Smiths product pages can show in-store availability such as `Aisle 52, Bay 016`
after the user opens a specific search result. The shared HTTP lookup follows the
first query-matching same-retailer product result and records that trade-off
(D-055). A blocked page or missing aisle returns `Blocked`/`NotFound` with a
manual-aisle fallback. Home Depot and Lowe's are no longer supported brands
(D-059).

Observed 2026-11-29 on user-supplied public Smiths pages loaded from a desktop
browser: the search page for `Morton Iodized Table Salt` showed the first
query-matching same-retailer `/p/` link as
`https://www.smithsfoodanddrug.com/p/morton-iodized-table-salt/0002460001003`,
with no challenge or access block; the first card also showed `Aisle 26`. That
product page showed the visible location block `<div
data-testid="product-details-location"><span>Located in <!-- -->AISLE
26</span></div>` at `Saratoga Springs Marketplace`. The parser reads visible
aisle text; embedded bay fields without a visible bay label are not treated as
aisle proof. Sanitized fixtures:
`app/src/test/resources/fixtures/retail/smiths-live-search.html` and
`smiths-live-product-aisle.html`.

### Requirements

- Use OkHttp with a descriptive user agent.
- Resolve the selected store context first.
- Search the public site for the item, then fetch the first query-matching
  same-retailer product page.
- Parse with Jsoup and/or structured JSON embedded in the page.
- Extract aisle, bay, product title, product URL, and availability text.
- Prefer the selected store's availability block over shipping-only content.
- Cap at three candidate pages per item.
- Timeout requests after 15 seconds.
- Rate limit to one request per second per store.

### Store context

- Use the branch saved for Smiths via **Pick branch**; open the branch picker
  first if none is saved.
- If the page does not show a local aisle, return `NotFound` or `NEEDS_REVIEW`.
- Do not infer an aisle from a different store.

### Failure behavior

- HTTP 403/429 -> `Blocked`; stop the run.
- Page shape changed -> `ParserFailed`.
- No aisle on an otherwise valid product -> `NotFound` with reason "No in-store aisle shown".
- Network failure -> retry with backoff, then `Error`/`NetworkUnavailable`.
- Unsafe or excessive redirect -> `Error`/`NetworkUnavailable`; the app does not contact the redirect target (D-060).

### Testing

- Sanitized fixtures for product pages with aisle, without aisle, and blocked pages.
- Unit tests for parsing, store context extraction, and candidate selection.
- Optional gated live test that runs only when an environment flag is set.

## Store context

The app must know which physical store's layout to query. One generic WebView
branch picker supplies that context for Walmart and Smiths (D-043); Target,
Home Depot, and Lowe's were removed under D-056 and D-059. Walmart keeps the
automated WebView flow documented above. Smiths uses the search-first
public-page flow in D-055. The saved branch is explicit user context; it is not
silently applied as a lookup result or treated as proof of an aisle.

Priority order for a user-visible store context:

1. Branch explicitly saved for the brand in **Settings → Pick branch**.
2. No branch saved: open the WebView branch picker when the brand is first added
   to a list or when Organize first uses that brand.

**Explicit selection flow:**

- Choose the brand in Settings and tap **Pick branch**.
- The app opens that brand's public store-locator page in a WebView.
- The user navigates the page, selects a branch, and confirms it.
- The app saves one branch per brand and shows it in Settings and on the
  Organize screen when that brand is present on the list.

Rules:

- First use of a store requires picking its branch; adding a supported brand to
  a list opens the brand-prefilled picker when no branch is saved. Settings can
  change the saved branch.
- Save only branch name and address metadata. No ZIP, coordinates, location
  permission, HTTP locator parsing, or locator cache.
- Show the saved store name and address so the user can verify it.
- If the locator page is blocked or unavailable, show a clear message; manual
  aisle entry remains available.
- Saved branches never change `rawText` or aisles.
- **Delete all data** clears all saved branches.

## Caching

- Cache key: `storeId + normalizedQuery`. Later `displayName`, `normalizedText`, or store edits do not rekey existing rows.
- Shipped TTL: 60 days; Phase 12 changes it to 90 days (D-058). Every successful write resets the clock.
- Cache successful `Found` results from Walmart WebView, Smiths HTTP, aisle-sign, and manual entry paths. Phase 12 supersedes Phase 11's "no cache write for sign results" test note.
- Do not cache `Blocked`, `ParserFailed`, or transient `Error` results.
- Manual overrides take precedence over sign, cache, and website results and are stored as `LookupSource.MANUAL` cache rows. Automatic and sign results never overwrite them.
- Lookup precedence: manual → sign → cache → website. Rejected-result fingerprints gate sign, cache, and website results but never manual entry.
- Rejection fingerprint: `storeId + normalizedQuery + aisle + bay + matchedProductName`. `source` is excluded because cache writes normalize it to `CACHE`.
- Rejection rows live in `rejected_lookup_results`, separate from `aisle_cache`. Invalidating a cache row preserves suppression; rows expire 90 days after rejection, soft-delete with the store, and clear on "Delete all data".
- Allow the user to refresh a single item or an entire store section. Refresh bypasses cache but still enforces rejection rows.
- Show a subtle "cached" indicator when a result is older than the TTL but still usable offline. Expired cache does not bypass rejection gating.

## Retries and alternates

- Retry transient network errors twice with exponential backoff.
- Do not retry blocked responses.
- Use alternate query variants only after the primary query returns no result.
- If multiple plausible products are found, return `Multiple` and mark the item `NEEDS_REVIEW`.
- If the best match is low confidence, keep the result but mark `NEEDS_REVIEW`.
- The user can accept a candidate, edit the item, or enter an aisle manually.

## Preserving the written name

- `rawText` is never changed by a lookup.
- `matchedProductName` is stored and shown below the written name.
- The UI shows a "Not right?" action that opens candidate selection or manual aisle entry.
- "Mark aisle incorrect" invalidates the shared cache row for the item's store and normalized name, records a rejected-result fingerprint, and optionally saves a manual correction.
- Accepting a match updates only the aisle/bay/match fields, never `rawText`.

## Fixtures

Store fixtures live under:

```text
app/src/test/resources/fixtures/walmart/
app/src/test/resources/fixtures/smiths/
```

Rules:

- Sanitize cookies, tokens, account data, addresses, and scripts that are not needed for parsing.
- Keep a small README in each fixture directory describing the capture date, URL shape, store context, and expected extraction.
- Update fixtures when a parser changes; do not delete failing fixtures to make tests pass.

## Observability

- Log only item counts, store brand, duration, and result status.
- Never log item text, product URLs with personal parameters, cookies, or coordinates.
- Surface a per-item status in the UI: pending, found, needs review, not found, error.

## Auto-organize flow

When the user taps "Organize list" from the list detail screen:

1. Navigate to the lookup progress screen.
2. If a saved branch exists for the brand, start the lookup automatically.
3. If no branch is saved for a brand on the list, open the generic WebView
   branch picker for that brand. After the user selects and confirms a branch,
   return to the lookup screen and start the lookup automatically.
4. Changing the branch in Settings takes effect on the next organize run.
5. **Delete all data** clears saved branches; the next organize run prompts for
   a branch again.

This minimizes button clicks: the user picks a branch only on first use of a
store or when changing it in Settings. No separate "Verify store" or "Start
lookup" button is needed on the normal path.
