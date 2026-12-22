# Security and Privacy Specification

> Copyright (c) 2026 Hardy Cherry. All rights reserved. Source available for viewing only; no use, copying, modification, distribution, or derivative works permitted.


## Principles

- Local-first: lists, images, aisle results, and saved branch metadata stay on the device; no ZIP or coordinates are collected.
- No backend, no analytics SDK, no cloud sync, and no account in the MVP.
- Collect the minimum data needed for a feature.
- Request permissions at the moment of use, not at launch.
- Never log personal content.
- Never commit secrets.

## Data inventory

| Data | Where stored | Leaves device? |
|---|---|---|
| Shopping lists and items | Room | No |
| Capture images | App-private cache, deleted after review | No |
| Handwriting strokes | Memory/session only | No |
| Aisle cache | Room | No |
| Aisle sign text (OCR-confirmed, no photo) | Room (`aisle_signs`) | No |
| Soft-deleted store and aisle-sign metadata | Room | No |
| Saved branch (name and address) | SharedPreferences, one per brand | No |
| Preferences | SharedPreferences | No |
| Exported day JSON (`filesDir/exports/*.json`) | App-private files, user-initiated share/NFC | Only when user shares/sends |
| Compressed store bundle in exported day (`filesDir/exports/*.json.gz`, Phase 14) | App-private gzip JSON: store descriptor, confirmed sign OCR text, manual aisle cache; no photos, coordinates, IDs, or timestamps | Only when user shares/sends |

## Threat model

- A malicious or compromised retailer page could attempt to inject scripts or exfiltrate data through the WebView.
- A lost device could expose local list data and saved store selections.
- A parser or AI output could inject unexpected text into the UI.
- A future sharing feature could introduce access-control and conflict risks.

Mitigations:

- Disable unnecessary WebView features.
- Do not enable JavaScript interfaces that expose app objects.
- Validate all data returned from WebView and HTTP before storing.
- Escape or treat all retailer text as untrusted.
- Do not include secrets in WebView URLs.
- Keep local data in app-private storage.
- Use the Android backup rules to exclude sensitive data if appropriate.

## Permissions

| Permission | Purpose | Timing | Denial behavior |
|---|---|---|---|
| `CAMERA` | Photograph a handwritten list or in-store aisle sign | When the user opens camera capture | Keep gallery, typed entry, and manual aisle entry |
| `POST_NOTIFICATIONS` | Background organizing and schedule alerts | When the user enables those features | Create lists silently; queue Walmart lookups |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` | Walmart WebView lookup | Declared in manifest, started by user action | Queue for foreground |
| `INTERNET` | Store lookup (Walmart WebView; Smiths search-first HTTP) and ML Kit model download | When the user starts a lookup or the model downloads | Fall back to cached results and manual aisle entry |
| `NFC` | User-initiated day-list exchange (foreground NDEF push/read) | Declared in manifest; used only when user exports/imports | Share sheet/file import remains available |

Rules:

- No location permission is requested; branch selection uses a WebView page.
- Do not request notification permission until a notification feature is enabled.
- Explain why a permission is needed before requesting it.
- Handle "don't ask again" by directing the user to settings.
- Never block core list editing on a permission.

## Secrets

- No API keys, OAuth secrets, signing keys, or keystores in source control.
- Use environment variables or local Gradle properties for signing.
- Add `.gitignore` entries for keystores, `local.properties`, and build outputs.
- Do not embed retailer credentials.
- Do not add a cloud LLM key.

## Network security

- Use HTTPS only.
- Use OkHttp with certificate validation enabled.
- Do not add a global trust-all `TrustManager`.
- Follow redirects manually only when the target stays on HTTPS within the original retailer host family; treat a cross-host or downgraded redirect as a failed lookup (D-060).
- Do not log request bodies, cookies, or headers containing personal data.
- Set a descriptive user agent.
- Do not proxy traffic through a third party.
- Stop on block responses instead of trying to evade them.
- The WebView branch picker loads the brand's public locator page; no ZIP or
  coordinate is added to the URL and no locator response is parsed or cached.

## WebView security

- Enable JavaScript for Walmart lookup and public store-locator pages.
- Branch picker WebViews are limited to the selected brand's public locator
  domain over HTTPS and are destroyed when the branch is confirmed or the
  screen closes.
- Disable file access, universal access from file URLs, and mixed content.
- Do not add a `JavascriptInterface` that exposes app data.
- Restrict navigation to the intended retailer domain.
- Clear WebView data after the run, except retailer cookies and DOM storage retained for the
  user-confirmed store context under D-032 and D-049. Forget store and Delete all data clear them.
- Destroy the WebView when finished.
- Do not load arbitrary user-supplied URLs.

## Logging

Allowed:

- Item counts, store brand, duration, result status, error category.
- Non-identifying build and version information.

Not allowed:

- Item text, list names, images, image URIs, aisle-sign OCR text, aisle-sign AI prompts, other AI prompts, saved branch addresses, or cookies. No ZIP or coordinates exist to log.
- Full URLs containing personal parameters.
- Stack traces containing user data.

Use a debug-only logger that is disabled in release builds.

## Data retention

- Delete cached capture images after review.
- Delete sign photo temp files after confirm or discard; keep only OCR-confirmed text in `aisle_signs`.
- Keep soft-deleted stores and aisle-sign rows restorable for 30 days, then purge them; restoring a store restores its signs.
- Delete expired aisle cache entries periodically.
- Keep lists until the user deletes or archives them.
- Keep manual aisle entries until the user edits or deletes them.
- Keep exported day JSON (`*.json`) and compressed store-bundle exports (`*.json.gz`, Phase 14) in app-private `filesDir/exports` for user-initiated share; prune old exports (retain recent 10). Delete all data removes exports.
- "Delete all data" also clears aisle-sign rows and aisle-sign settings.
- Provide a "Delete all data" action in settings.

## Backups

- Review Android auto-backup rules.
- Exclude capture images if they are not needed for restore.
- Document the chosen behavior in the phase that adds backup rules.
- Do not back up secrets.

## Future sharing

- Sharing is deferred. See `11-future-sharing-sync.md`.
- When sharing is added, require authentication, access rules, and a privacy review.
- Do not add a backend before that phase.

## Release safety

- Remove debug-only shortcuts.
- Ensure no test credentials or fixture data ship in release.
- Verify the release manifest does not request unused permissions.
- Run a dependency vulnerability check where available.
- Confirm R8 rules do not strip required ML Kit/Room/Hilt classes.

## Incident checklist

If a privacy issue is found:

1. Stop the affected data flow.
2. Remove any logs or fixtures containing personal data.
3. Document the issue and fix in `12-decisions.md` or the relevant phase log.
4. Add a regression test where possible.
5. Re-run the release checks.
