# Retail page fixtures

Synthetic fixtures for the Smiths search-first aisle parser. No personal data,
cookies, or tokens are included. They model the public-page states exercised by
unit tests; Home Depot and Lowe's fixtures were removed with D-059.

- URL shapes: `/search?query=<query>`, then a product page under `/p/`
- Store context: example selected branch in visible text only; not a real location
- Expected extraction:
  - `smiths-search.html` → first product URL on `smithsfoodanddrug.com` under `/p/` after skipping the unrelated turkey carousel item
  - `smiths-product-aisle.html` → aisle `A12`, bay `3`
  - `smiths-live-product-aisle.html` → sanitized 2026-11-29 public markup;
    visible `Located in AISLE 26` yields aisle `26`, bay stays unset because
    embedded bay data is not visible aisle proof
  - `smiths-live-search.html` → sanitized 2026-11-29 public search markup;
    query `Morton Iodized Table Salt` selects the first matching `/p/` link,
    `morton-iodized-table-salt/0002460001003`, ahead of other Morton and Kroger results
  - `search-carousel.html` → query `milk` selects the milk product, not the first carousel item
  - `../smiths/product-no-public-aisle.html` → not found
  - `search-no-product.html` → no product link (not found)
  - `search-blocked.html` → `Access Denied` challenge; stops before product fetch
