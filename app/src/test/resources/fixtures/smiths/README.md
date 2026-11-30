# Smiths fixtures (sanitized observation)

These are sanitized summaries of the public page state observed on 2026-11-25.
No live capture data, cookies, tokens, or personal information is included.
The saved branch summary shown by the site was not copied into the fixture.

- URL shape: `https://www.smithsfoodanddrug.com/p/<product>/<upc>`
- Store context: none embedded; public product page only, no selected branch applied
- Observed states from `emulator-5554` Chrome:
  - `product-no-public-aisle.html` -> product page loads with availability and
    price notes, but no public in-store aisle or bay.
- The shared search-first HTTP lookup is covered by the fixtures in `../retail/`.
  A product page with no visible aisle reports `NotFound` and leaves manual aisle
  entry available. See D-055 and D-059.
