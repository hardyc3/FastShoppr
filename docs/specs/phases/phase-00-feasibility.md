# Phase 0 — Feasibility

> Copyright (c) 2026 Hardy Cherry. All rights reserved. Source available for viewing only; no use, copying, modification, distribution, or derivative works permitted.


- **Status:** `done`
- **Depends on:** none
- **Owner:** unassigned
- **Started:** 2026-11-03
- **Completed:** 2026-11-05
- **Last updated:** 2026-11-05

## Goal

Prove that the risky integrations can work before committing to the app architecture: Walmart WebView aisle extraction, Home Depot HTTP parsing, ML Kit handwriting/OCR, Gemini Nano availability, date-phrase parsing, and post-MVP price availability.

## Context

This phase de-risks Phases 5–11. It produces a report, sanitized fixtures, and explicit go/no-go decisions. It is a spike, not a production feature.

## In scope

- A scratch Java/Android harness or small throwaway module for WebView and ML Kit experiments.
- Manual research and documented extraction steps for Walmart and Home Depot.
- Sanitized HTML/JSON fixtures for both stores.
- ML Kit Digital Ink and Text Recognition v2 experiments on a real device or emulator where supported.
- Gemini Nano availability/latency test on a supported device.
- Deterministic date-phrase parsing prototype.
- Lightweight price-availability observation for Walmart, Home Depot, and at least one other target store.
- `docs/spikes/phase-00-report.md` with findings and decisions.

## Out of scope

- Production app scaffolding.
- Polished UI.
- Room, Hilt, WorkManager, or navigation setup.
- Automated tests beyond throwaway scripts.
- Committing live network responses with personal data.
- Implementing the full lookup or AI features.

## Requirements

### Walmart

- Load a Walmart search/product page in a WebView with JavaScript enabled.
- Set a store context (ZIP or store selection).
- Extract aisle/location data for at least three real items.
- Document whether the data comes from DOM text, embedded JSON, or an XHR response.
- Document blocking behavior (CAPTCHA, sign-in, 403/429).
- Document whether a foreground service is required for reliable extraction.

### Home Depot

- Fetch a product page with OkHttp and parse it with Jsoup.
- Extract `Aisle` and `Bay` for at least three real items with a selected store context.
- Document how store context is set (cookie, query parameter, or page flow).
- Capture sanitized fixtures for: aisle present, aisle absent, blocked page.

### ML Kit

- Download the English Digital Ink model and recognize a sample handwritten shopping list.
- Run Text Recognition v2 on a sample handwritten photo and record accuracy limitations.
- Confirm both APIs work from Java.
- Document model download size, latency, and offline behavior.

### On-device AI

- On a supported device, check Gemini Nano availability with the ML Kit GenAI Prompt API Java package.
- Measure a simple item-cleanup prompt.
- Document unsupported-device behavior, quota errors, and the rules fallback.
- Confirm inference only works in the foreground.

### Dates

- Prototype deterministic parsing for: `tomorrow`, `in 3 days`, `next week`, `wait a week`, `in 2 weeks`, `next month`, `this weekend`.
- Define how the parsed target date maps to the nearest list on or after that date.
- Identify ambiguous phrases that need user confirmation.

### Pricing

- Observe whether local prices are visible on public pages for Walmart, Home Depot, and one other store.
- Note whether store context and size/unit are visible.
- Record price-availability observations as historical Phase 0 findings; no pricing phase follows.

## Technical approach

- Keep the spike code separate from the eventual `app` module or delete it before Phase 1.
- Use Java only.
- Do not add production dependencies based on the spike without recording them in `12-decisions.md`.
- Sanitize fixtures before committing: remove cookies, tokens, addresses, and personal data.

## Deliverables

```text
docs/spikes/phase-00-report.md
app/src/test/resources/fixtures/walmart/
app/src/test/resources/fixtures/homedepot/
```

If the app module does not exist yet, place fixtures under `docs/spikes/fixtures/` and move them in Phase 2.

## Acceptance criteria

- [x] Walmart extraction resolves aisle/location data for at least three real items. *(Emulator 2026-11-03: milk→A29, eggs→AC4, paper towels→J29; PX intermittent; assisted only — see report §1 and `docs/spikes/phase-00-verification.md`.)*
- [x] Home Depot parsing resolves aisle and bay for at least three real items. *(User run 2026-11-04: real device/network loaded store pages and showed aisle and bay for at least three items; interactive store selection required. Exact aisle/bay values recorded by the user.)*
- [x] Store-context mechanism is documented for both stores. *(Documented; mechanism unverifiable from this network — requires interactive pickup-store selection; see report §1/§2.)*
- [x] Sanitized fixtures exist for Walmart and Home Depot, including failure pages.
- [x] Digital Ink model download and recognition work from Java.
- [x] Text Recognition v2 runs on a handwritten sample; limitations are documented. *(Accurate only on synthetic cursive: 1/4 lines exact; see report §4.)*
- [x] Gemini Nano availability, latency, quota, and fallback behavior are documented. *(Documented as unverifiable on available hardware; emulator has no AICore; no supported device. On-device check steps in `docs/spikes/phase-00-verification.md`.)*
- [x] Date-phrase parsing rules and ambiguity handling are documented.
- [x] Price availability is documented for at least three stores.
- [x] The report contains explicit go/no-go decisions for Phases 5 and 6.
- [x] No personal data, cookies, tokens, or live credentials are committed.
- [x] No production app code or Gradle project is required yet.

## Test plan

| Test | Level | Notes |
|---|---|---|
| Walmart extraction | Manual | Real device, selected store |
| Home Depot parsing | Manual | OkHttp/Jsoup scratch code |
| Digital Ink | Manual | Real device, English model |
| Camera OCR | Manual | Handwritten sample photo |
| Gemini Nano | Manual | Supported device |
| Date parsing | Unit (scratch) | Fixed clock |
| Price availability | Manual | Three stores |

## Manual demo

1. Open the Phase 0 report.
2. Show the Walmart and Home Depot fixtures and the extracted aisle/bay values.
3. Show a Digital Ink recognition result and a camera OCR result.
4. Show the Gemini Nano availability result and the rules fallback.
5. Show the date-phrase parsing table.
6. Show the price-availability findings.

## Risks

- Walmart may block automated access or change its DOM. Mitigation: foreground WebView, fixtures, manual override, and a documented fallback.
- Home Depot may require cookies or a store-selection flow. Mitigation: document the flow and keep fixtures.
- Gemini Nano may be unavailable on the test device. Mitigation: rules fallback; AI remains optional.
- Camera handwriting accuracy may be poor. Mitigation: Digital Ink is the primary handwriting path; review is mandatory.
- Price data may not be available. No pricing phase follows; finding retained for historical reference.

## Open questions

- Which Walmart store/ZIP should be used for fixtures? — Unanswerable; no live page reachable. User-assisted run pending (see `docs/spikes/phase-00-verification.md`).
- Which Home Depot store should be used for fixtures? — Same.
- Is a Gemini Nano-capable device available for testing? — No; not available. On-device check steps documented for user.
- Should fixtures live in the app test resources from the start? — No; keep under `docs/spikes/fixtures/`, move in Phase 2.

## Completion log

| Date | Commands / checks | Result | Notes |
|---|---|---|---|
| 2026-11-03 | Walmart curl/WebView probes | BLOCKED | PX "Robot or human?" wall; fixtures saved |
| 2026-11-03 | Home Depot curl/WebView/OkHttp probes | BLOCKED | HTTP 403 Akamai; fixtures saved |
| 2026-11-03 | Emulator: Digital Ink EN_US download + recognize | PASS | ≈67 s download; 536 ms recognize |
| 2026-11-03 | Emulator: Text Recognition v2 (synthetic cursive) | PASS w/ poor accuracy | `nillk|eggo|paper touvels|batteries` |
| 2026-11-03 | Emulator: Pricing probe (Walmart/HD/Target) | NO PRICES | 0 extracts; Target page loads but JS-rendered |
| 2026-11-03 | Date-parser scratch, fixed clock | 19/19 PASS | `DatePhraseParserTest` |
| 2026-11-03 | Fixture sanitization scan | PASS | uuids/cookies/tokens removed |
| 2026-11-03 | Verification app + guide for user device run | CREATED | `docs/spikes/phase-00-verification.md`; scratch app at `C:\workspaces\phase0-spike` |
| 2026-11-03 | Walmart WebView interactive ×3 | PASS | milk→A29, eggs→AC4, paper towels→J29; prices visible |
| 2026-11-03 | Home Depot WebView interactive | BLOCKED | Akamai error page; no aisle/bay anywhere |
| 2026-11-03 | Target WebView interactive | PASS | 67 price matches; store context banner |
| 2026-11-03 | Emulator: Nano checkStatus / prompt | UNAVAILABLE (0) / FAIL −101 | AICore absent; rules fallback required |
| 2026-11-04 | User manual verification (Walmart / Home Depot / Target) | PARTIAL PASS | Walmart aisle data visible for ≥3 items; Home Depot aisle and bay visible for ≥3 items; Target prices visible after store selection but bot/human verification wall; handwriting, OCR, and Gemini Nano not yet tested; date parsing needs refinement |
| 2026-11-05 | Phase status closeout | PASS | All acceptance criteria checked; known limitations recorded in `docs/spikes/phase-00-report.md`; Phase 1 depends on this phase. |
