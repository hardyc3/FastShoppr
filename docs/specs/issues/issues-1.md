# Issues 1 — Unaddressed Findings (2026-12-03)

> Copyright (c) 2026 Hardy Cherry. All rights reserved. Source available for viewing only; no use, copying, modification, distribution, or derivative works permitted.


Source: full-codebase review + fix pass on uncommitted cleanup changes.  
Status: partially addressed; architecture and UX fixes below remain for follow-up.

## Not Addressed

### 1. Git history contains old Chrome profile blobs (high, ops/security hygiene)
- **What**: `FastShoppr-spike/chrome-cdp` / Chrome profile blobs remain in git history despite `.gitignore` and working-tree cleanup.
- **Why not fixed**: Requires destructive `git filter-repo` and force-push/rewrite of refs; needs explicit owner confirmation and coordinated remote handling.
- **Next**: Confirm rewrite window, run history purge, force-push, have collaborators re-clone/rebase.

### 2. Subagent coverage (medium, process)
- **Resolved**: Architecture and UX subagent audits rerun on 2026-12-04. Both completed and identified findings now tracked below.

### 3. UI → `data.capture` dependency (medium, architecture) — resolved
- **Resolution**: Camera, review, and capture fragment paths inject `CaptureImageStorage`; UI no longer imports `CaptureImageStore`.

### 4. God ViewModels (medium, maintainability)
- **What**: Large ViewModels (notably capture/list detail/review flows) still own many responsibilities.
- **Why not fixed**: Behavior-preserving split is invasive and needs dedicated tests/refactor pass.
- **Next**: Extract use-case-facing coordinators/state reducers; keep UiState/UiEvent contract stable; add characterization tests first.

### 5. Per-keystroke draft writes (low/medium, performance) — resolved
- **Resolution**: Review snapshots debounce for 250 ms and flush explicitly on reload, screen stop, save, add-line, discard, and ViewModel clear.

### 6. English default list names persisted in DB (low, i18n/product) — resolved
- **Resolution**: Scheduled, overdue, and list-detail fallback names use `DefaultListNameProvider`, backed by Android resources.

## Resolved in this pass
- Redirects now manually validated: HTTPS + same retailer host family, max 3 hops; no implicit OkHttp follow. (`HttpRedirectPolicy`, `RetailHttpLookupService`, `NetworkModule`, tests)
- Dedicated `@Named("lookup")` executor for retailer network work. (`ExecutorsModule`, `LookupModule`, Walmart/Smiths wiring)
- `SingleEvent` made thread-safe with `AtomicBoolean`. (`SingleEvent`, test)
- Review draft snapshot encode/write moved off main thread; `draftDiscarded` made `volatile`.
- `ListDetailViewModel` / `WalmartLookupForegroundService` use injected executor/clock where touched.
- `LookupViewModel` throttled context reload + cached store lookups.
- `OrganizeListWorker` retry cap uses `OrganizingRetryPolicy`; exhaustion resets unfinished non-manual `IN_PROGRESS`/`QUEUED` to `PENDING` via `OrganizingRetryCleanup` (tests added). Hardcoded worker progress strings localized.
- `ShoppingListRepositoryImpl` no longer imports `work.OrganizingScheduler`; uses domain `OrganizingWorkCanceller` port.
- `ListDetailAdapter.sameItem` compares display-relevant `ListItem` fields.
- Docs/privacy updated: Smiths/cookies/cache disclosure, redirect policy D-060, retry-cleanup D-061.
- Removed tracked `data/papertowels.html`; updated `.gitignore`.
- Restored `local.properties` to original Windows SDK path.

## Additional fixes (2026-12-04)
- U1: notification taps now carry list ids and `MainActivity` navigates to list detail.
- U2: app foreground resumes queued Walmart lookups through `ContinueQueuedLookupsUseCase`.
- U3: retry exhaustion posts a terminal failure notification and visible retry guidance.
- U4: blocked runs post blocked guidance and reset unfinished non-manual items to `PENDING`.
- U5: manual-only/custom store lookups return `PENDING` with a manual-aisle error instead of remaining `IN_PROGRESS`.
- U6: changing an item's store clears stale aisle/bay values and the item editor blanks them when store selection changes.
- U9: manual items hide refresh actions and show an explanation instead of claiming lookup started.
- U10: forget-store dialog preselects the first saved store.
- U11: removed unused store-verification strings.
- U7: lookup errors are persisted as stable `LookupErrorCode` values and localized in list detail UI.
- U8: organizing count formatting moved into resource-backed summaries and includes pending count.
- #3/#A3: UI capture paths now use `CaptureImageStorage`; branch parsing uses the domain `BranchPageParser` port.
- #6: scheduled and overdue list names now use `DefaultListNameProvider`; no English literals are persisted from domain use cases.
- A6/A9: `ListDetailViewModel` uses cancellable `MainThreadScheduler`; `LookupViewModel` uses injected `Clock`.
- #5: review draft snapshots are debounced by 250 ms and flush on reload, screen stop, save, add-line, discard, and ViewModel clear.
- A7: settings saved-store reads move through the injected executor instead of constructor/main-thread preference reads.
- A3: branch-page parsing now implements the domain `BranchPageParser` port.
- Added provider-based Hilt cycle break for organizing scheduler and shopping-list repository.

## Verification
- `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew assembleDebug testDebugUnitTest lintDebug spotlessCheck` — pass.
- Unit tests: 343, 0 failures, 0 errors.
- Lint: known ML Kit Kotlin metadata version warnings only; task succeeded.

## spec-architecture-auditor (2026-12-03)

**Scope**: full current codebase at commit `fd64113` ("agent findings and fixes") plus the working tree (the only uncommitted file is this issues doc). Checked `AGENTS.md`, `01-architecture.md`, `12-decisions.md` (D-002, D-048, D-060, D-061), phase scope, package/layer direction, Hilt, executor separation, and `data`/`work`/`ui` dependency edges. Existing #3 (UI → `data.capture`) and #4 (god ViewModels) are not repeated; A2/A3 below are distinct layer-direction issues. **Verdict: CONFORMANT WITH GAPS** — no phase-scope, security, or data-invariant blockers; the findings below are layering/testability gaps.

### A1. `data` → `work` inversion remains in `UserDataRepositoryImpl` (MAJOR) — resolved
- **Where**: `app/src/main/java/com/fastshoppr/app/data/repository/UserDataRepositoryImpl.java:21-26`, `:73-122`
- **What**: The data repository imports `NotificationHelper`, `OrganizingContracts`, `OrganizingProgressStore`, `ScheduleCheckWorker`, `ScheduleContracts`, and `WalmartLookupForegroundService`; `deleteAllData()` cancels/re-enqueues WorkManager work, starts/stops the foreground service, cancels notifications, and clears organizing progress.
- **Why**: D-061 (`docs/specs/12-decisions.md:508-514`, especially `:513`) explicitly says a `data` class importing a `work` class inverts the documented layer direction. `AGENTS.md:130-141` and `01-architecture.md:90-104` put WorkManager/service orchestration in `work`, not `data`. This also means the repository cannot be constructed without Android WorkManager, contrary to the D-061 rationale.
- **Severity**: MAJOR
- **Next**: Add/extend a domain port (e.g. `OrganizingWorkCanceller` plus a notification/progress port, or an `OrganizingRuntimeController`) and bind it to a `work` implementation. Move the cancel/service/enqueue block into that `work` coordinator; `UserDataRepositoryImpl` should only clear local data/settings and call the port.

### A2. UI/ViewModels import `work.*` implementation types (MAJOR)
- **Where**:
  - `app/src/main/java/com/fastshoppr/app/ui/lookup/LookupViewModel.java:31-33`
  - `app/src/main/java/com/fastshoppr/app/ui/lookup/LookupFragment.java:26-27`
  - `app/src/main/java/com/fastshoppr/app/ui/capture/ReviewViewModel.java:41`
  - `app/src/main/java/com/fastshoppr/app/ui/listdetail/ListDetailViewModel.java:48`
  - `app/src/main/java/com/fastshoppr/app/ui/settings/ScheduleViewModel.java:26`
- **What**: ViewModels and a Fragment depend directly on `OrganizingScheduler`, `OrganizingProgressStore`, `OrganizingCounts`, and `ScheduleWorkerScheduler`; they call `organizeNow`, `retryFailed`, `cancel`, `scheduleAfterSave`, and observe work progress/counts.
- **Why**: Violates the required UI → ViewModel → use case → repository direction (`AGENTS.md:130`, `01-architecture.md:72-88`) and D-061's port approach. Presentation is coupled to WorkManager/service internals, and `LookupViewModel` bypasses the existing `OrganizingWorkCanceller` domain port.
- **Severity**: MAJOR
- **Next**: Add domain use cases/ports (e.g. `OrganizeListUseCase`, `ObserveOrganizingProgressUseCase`, `ScheduleCheckUseCase`) and inject those. Keep `work` types behind Hilt; expose progress/counts as domain models/`Observable`, not `work`-owned nested classes.

### A3. UI/ViewModel imports the data-layer `BranchPageExtractor` (MAJOR) — resolved
- **Where**: `app/src/main/java/com/fastshoppr/app/ui/lookup/BranchPickerViewModel.java:12`, `:130-161`; `app/src/main/java/com/fastshoppr/app/ui/lookup/BranchPickerFragment.java:26`
- **What**: The branch-picker ViewModel directly parses retailer WebView JS/DOM payloads with the concrete `data.remote.storelocator.BranchPageExtractor`.
- **Why**: Presentation calls infrastructure parsing directly and bypasses a domain use case/seam. The ViewModel depends on a `data` class, breaking the package boundary in the same direction as existing issue #3 (but for `data.remote`, not `data.capture`).
- **Severity**: MAJOR
- **Next**: Define a domain `BranchPageParser` interface and a `ParseBranchPageUseCase`; bind `BranchPageExtractor` to it in `di/`. The ViewModel should pass the raw JS value to the use case and receive a domain `BranchPage`.

### A4. Work-layer permission plumbing depends on UI fragments/activities (MAJOR)
- **Where**: `app/src/main/java/com/fastshoppr/app/work/AndroidPermissionRequester.java:10-13`, `:27-28`, `:113-120`; `app/src/main/java/com/fastshoppr/app/work/AndroidPermissionStatus.java:23-28`
- **What**: A `@Singleton` in `work` implements the UI-owned `PermissionLauncherBinder` and stores `Fragment`/`ActivityResultLauncher` bindings plus `Fragment` references in `Binding`. `AndroidPermissionStatus` is another `@Singleton` holding `AtomicReference<Activity>`.
- **Why**: Creates a `work` → `ui` dependency and stores Fragment/Activity lifecycle objects in app-scoped singletons, which risks leaks and reverses the layer direction. `01-architecture.md:81` forbids holding View/Activity references in ViewModels; the same lifecycle rule should apply more strongly to DI singletons. The fragment `unbind` calls mitigate but do not remove the coupling.
- **Severity**: MAJOR
- **Next**: Move the Fragment launcher adapter into `ui/common` (e.g. `FragmentPermissionLauncher`) and keep the `work`/data `PermissionRequester` implementation free of `Fragment`. For `PermissionStatus.shouldShowRationale`, use a `WeakReference<Activity>` or a UI-owned current-activity provider instead of a singleton activity cache.

### A5. Work-layer scheduler writes the Room DAO directly (MINOR) — resolved
- **Where**: `app/src/main/java/com/fastshoppr/app/work/OrganizingScheduler.java:21`, `:70-77`, `:90-93`, `:132-136`
- **What**: `OrganizingScheduler` injects `ListItemDao` and calls `setLookupStatusForList` directly for retry/enqueue/cancel transitions.
- **Why**: Bypasses `domain/repository/ListItemRepository`, duplicates lookup-state rules outside the repository, and makes the scheduler harder to fake/test. The repository has no bulk status method, which is why the DAO leaked upward.
- **Severity**: MINOR
- **Next**: Add a bulk `setLookupStatuses(listId, from, to, updatedAt)` method to `ListItemRepository` (and impl) and have `OrganizingScheduler` depend on the repository. Keep lookup-state transition validation in a domain use case if it grows.

### A6. `ListDetailViewModel` hardcodes `Handler(Looper.getMainLooper())` (MINOR) — resolved
- **Where**: `app/src/main/java/com/fastshoppr/app/ui/listdetail/ListDetailViewModel.java:8-9`, `:95`, `:367`, `:394`, `:622`, `:639`, `:684`
- **What**: The ViewModel posts/removes main-thread callbacks with a locally constructed `Handler` instead of the injected `MainThreadExecutor`.
- **Why**: Inconsistent with `ReviewViewModel`/`BranchPickerViewModel`; makes the ViewModel depend on Android's main looper and harder to unit test. `01-architecture.md:168` requires injected executors for testability.
- **Severity**: MINOR
- **Next**: Inject `MainThreadExecutor` and use it for posting. If `removeCallbacksAndMessages` is required, add a small cancellable `MainThreadScheduler` port (or inject a `Handler` factory) rather than constructing one in the ViewModel.

### A7. Synchronous `SharedPreferences` reads on main-thread ViewModel paths (MINOR) — resolved
- **Where**: `app/src/main/java/com/fastshoppr/app/ui/lookup/BranchPickerViewModel.java:109`, `:232-236`; `app/src/main/java/com/fastshoppr/app/ui/settings/SettingsViewModel.java:296-298`
- **What**: `BranchPickerViewModel` calls `GetSelectedStoresUseCase.execute(brand)` from `publish()` in its constructor and after save/forget; `SettingsViewModel.refreshStoreState()` does the same. `SelectedStoreRepositoryImpl` reads `SettingsPreferences` synchronously.
- **Why**: `AGENTS.md:139-140` and `01-architecture.md:160-168` require disk work off the main thread; a first `SharedPreferences` read can block the UI. This is a small but real main-thread I/O path.
- **Severity**: MINOR
- **Next**: Load saved stores on the injected executor and post the `PickerState`/`SettingsUiState`, or expose an observable selected-store stream from the repository. Avoid synchronous use-case reads in constructors and UI callbacks.

### A8. Domain is Android-free but still depends on `javax.inject` and Gson (MINOR)
- **Where**: `app/src/main/java/com/fastshoppr/app/domain/usecase/AddItemUseCase.java:19` (representative; `javax.inject` across `domain/`), `app/src/main/java/com/fastshoppr/app/domain/lookup/LookupCandidatesCodec.java:9-10` (Gson)
- **What**: Domain classes use `javax.inject.Inject`/`Singleton` and a Gson-based codec. No `android.*`, `androidx.*`, Hilt, Room, or `work` imports were found in `domain/`, so the Android-free rule is met.
- **Why**: `01-architecture.md:85` says domain is "Java only; no Android, AndroidX, Hilt, Room, or `work` imports"; D-048 (`12-decisions.md:397-403`) requires an Android-free domain. JSR-330 annotations are not Android, but they are a DI-framework dependency; Gson is an infrastructure serialization dependency. The boundary is weaker than "pure Java" and undocumented.
- **Severity**: MINOR
- **Next**: Decide and record the allowed exception (e.g. a D-048 addendum permitting `javax.inject` only), and move the candidate JSON codec behind a domain interface implemented in `data/` (or document Gson as an allowed domain dependency in `12-decisions.md`). Do not claim a pure-Java domain until this is explicit.

### A9. `LookupViewModel` uses `System.currentTimeMillis()` instead of injected `Clock` (MINOR) — resolved
- **Where**: `app/src/main/java/com/fastshoppr/app/ui/lookup/LookupViewModel.java:125`
- **What**: The progress-throttle timestamp uses `System.currentTimeMillis()`; the ViewModel does not inject `Clock`.
- **Why**: `01-architecture.md:103` says inject a `Clock` instead of `System.currentTimeMillis()` (domain rule); `AGENTS.md:139-140` emphasizes injected/testable time. Other ViewModels (`ListDetailViewModel`, `ReviewViewModel`) use `Clock`, so this is inconsistent and untestable.
- **Severity**: MINOR
- **Next**: Inject `Clock` and replace the call with `clock.nowMillis()`; add a unit test with a fixed clock if the throttle is covered.

### A10. `01-architecture.md` integration interfaces and `RecognitionModule` bindings diverge (NOTE) — resolved
- **Where**: `docs/specs/01-architecture.md:211-217`; `app/src/main/java/com/fastshoppr/app/di/RecognitionModule.java:21-27`; `app/src/main/java/com/fastshoppr/app/domain/date/DatePhraseParser.java` (concrete, unbound)
- **What**: The architecture doc names `HandwritingRecognizer`, `ImageTextRecognizer`, and `DatePhraseParser` as integration interfaces; the code binds `InkRecognitionRepository`/`ImageTextRecognitionRepository`, and `DatePhraseParser` is a concrete domain class.
- **Why**: Spec/code drift makes the documented seam inaccurate for future implementers; not a runtime defect.
- **Severity**: NOTE
- **Next**: Either update `01-architecture.md` to the repository names (and describe `DatePhraseParser` as a domain collaborator) or introduce the named interfaces and bind them. Reconcile the doc and DI in the same change.

## spec-alignment-ux-review (2026-12-03)

**Scope**: full current codebase at commit `fd64113` plus the working tree (only this issues doc is uncommitted). Checked user-facing lookup/organizing flows against `00-product.md` (fail-soft: `:119`, `:129`), `03-store-integration.md` (`:201`, `:205`, `:248`, `:318`), `07-background-work.md` (`:33`, `:79`, `:112`, `:129`, `:139-140`), D-004 (`12-decisions.md:42-48`), and the `AGENTS.md` data invariants. Existing architecture findings (#3-#6, A1-A10) are not repeated. **Verdict: PASS WITH GAPS** — no phase-scope or data-invariant blockers, but several lookup outcomes dead-end or mislead the user.

### U1. Notification taps do not open the list (MEDIUM)
- **Where**: `app/src/main/java/com/fastshoppr/app/work/NotificationHelper.java:126-137`, `app/src/main/java/com/fastshoppr/app/work/ScheduleNotificationHelper.java:98-103`, `app/src/main/java/com/fastshoppr/app/MainActivity.java:24-38`, `app/src/main/res/navigation/nav_graph.xml` (no deep links).
- **What**: Both helpers put `OrganizingContracts.EXTRA_LIST_ID` on a `MainActivity` intent, but `MainActivity` never reads the intent and the nav graph declares no list deep link. Every progress, completion, and "list created" notification opens the app's start destination only.
- **Why**: `07-background-work.md:33`, `:79`, and `:129` explicitly require "Tapping the notification opens the list." A user who taps a completion notification sees the lists screen and must re-find the list, which is a dead end for the primary organizing flow.
- **Severity**: MEDIUM
- **Next**: Handle the list id in `MainActivity` (new intent + `onCreate`) and navigate to the list detail destination, or add a `nav_graph.xml` deep link and use `NavDeepLinkBuilder`. Cover progress, completion, and schedule notifications; add a test for id present/absent.

### U2. Notification-denied Walmart items never run in the foreground (HIGH)
- **Where**: `app/src/main/java/com/fastshoppr/app/work/OrganizeListWorker.java:169-180`, `:236`; `app/src/main/java/com/fastshoppr/app/ui/lookup/LookupFragment.java:191-193`; `app/src/main/java/com/fastshoppr/app/work/WalmartLookupForegroundService.java:84`.
- **What**: When `POST_NOTIFICATIONS` is denied, the worker leaves Walmart items `QUEUED`, sets `walmartNeedsForeground=true`, cancels the notification, and does not reschedule (`:236` requires `blocked` or no Walmart items). Nothing starts `WalmartLookupForegroundService` when the app returns to the foreground; the only start site is the same permission-gated branch (`:182-189`), and the lookup screen only appends the queued message. Strings `lookup_permission_denied_message` and `lookup_walmart_queued_permission` are also unreferenced.
- **Why**: `07-background-work.md:112` and D-004 (`12-decisions.md:46-48`) require Walmart lookups to "remain queued until the app is in the foreground." Today they remain queued forever unless the user re-triggers organize with permission granted, and the UI offers no action. This is a core dead-end (the list never resolves Walmart aisles automatically) and conflicts with `00-product.md:129` fail-soft.
- **Severity**: HIGH
- **Next**: On app foreground (e.g. `MainActivity.onResume` or the lookup screen) detect queued Walmart items with notifications denied and start the foreground WebView session/continue lookups while visible, or explicitly reset them to `PENDING` and present a "Continue in foreground" action. Remove or wire the two dead permission strings.

### U3. Retry exhaustion is silent (MEDIUM) — resolved
- **Where**: `app/src/main/java/com/fastshoppr/app/work/OrganizeListWorker.java:51-57`; `app/src/main/java/com/fastshoppr/app/work/OrganizingRetryPolicy.java:12-22`.
- **What**: After three attempts the worker resets unfinished items, cancels the notification, clears progress, and returns `Result.failure()`. No completion notification, in-app error, or status is posted, and the lookup screen shows nothing because progress was cleared.
- **Why**: `07-background-work.md:139` requires "mark the run failed," and `00-product.md:119` requires every lookup failure to produce an actionable state, not a silent drop. The user sees "Lookup: pending"/"queued" items with no signal that organizing gave up.
- **Severity**: MEDIUM
- **Resolution**: Retry exhaustion now posts a terminal failure notification and keeps progress visible with retry guidance.

### U4. Blocked runs report "List organized" and give no run-level guidance (MEDIUM) — resolved
- **Where**: `app/src/main/java/com/fastshoppr/app/work/OrganizeListWorker.java:153-158`, `:211-220`, `:236-238`.
- **What**: On `Blocked` the worker breaks, then takes the "no Walmart work" branch and posts a completion notification titled "List organized" with counts, clears progress, and leaves the remaining items `QUEUED`. The follow-up `scheduleAfterSave` uses `ExistingWorkPolicy.KEEP` while this same unique work is still running, so it does not enqueue a later run.
- **Why**: `07-background-work.md:140` says to stop the run, mark blocked, and show guidance; `03-store-integration.md:24`, `:205`, and `:269` say stop on 403/429/CAPTCHA and do not retry blocked responses. "List organized" is misleading, and the remaining `QUEUED` items have no recovery path until the user manually starts organizing again.
- **Severity**: MEDIUM
- **Resolution**: Blocked runs post a blocked terminal notification and guidance. Unfinished non-manual items reset to `PENDING`; no follow-up is scheduled during the blocked run.

### U5. Manual-only/custom store items get stuck `IN_PROGRESS` (MEDIUM)
- **Where**: `app/src/main/java/com/fastshoppr/app/work/OrganizeListWorker.java:118-146`; `app/src/main/java/com/fastshoppr/app/data/repository/AisleLookupRepositoryImpl.java:119-121`, `:144-146`; `app/src/main/java/com/fastshoppr/app/work/OrganizeListWorker.java:224-238`; `app/src/main/java/com/fastshoppr/app/ui/listdetail/ListDetailAdapter.java:237-241`, `:273`.
- **What**: The worker marks every non-Walmart item `IN_PROGRESS` before calling `lookupItem`. For a custom/manual-only store whose item is not already `LookupSource.MANUAL`, `lookupItem` returns `LookupOutcome.unchanged(item, null)` without writing a new status. The item stays `IN_PROGRESS`, and the follow-up check only looks for `PENDING`/`QUEUED`, so no later run is scheduled.
- **Why**: `00-product.md:129` and `03-store-integration.md:14` require manual aisle entry to remain available and lookups to fail soft. Instead the row shows "Lookup: checking…" forever with no error or prompt, which looks like a hung run. Because `IN_PROGRESS` items are re-eligible (`:66-68`), every future organize repeats the same non-progress.
- **Severity**: MEDIUM
- **Next**: Have `lookupItem` return/reset an explicit `NOT_FOUND` or `PENDING` outcome for `MANUAL_ONLY` instead of `unchanged`, or skip manual-only stores in the worker and leave them `PENDING`. Ensure the terminal state explains "Enter aisle manually."

### U6. Changing an item's store keeps the old store's aisle as a manual override (MEDIUM)
- **Where**: `app/src/main/java/com/fastshoppr/app/domain/usecase/UpdateItemUseCase.java:63-74`; `app/src/main/java/com/fastshoppr/app/ui/listdetail/ItemEditFragment.java:95-102`.
- **What**: On store change the use case resets product/lookup metadata but writes `location.aisle()`/`bay()` from the submitted fields. `ItemEditFragment` initializes those fields once, so the old store's aisle/bay are resubmitted. `ItemLocation.of` then classifies them as a manual override for the new store.
- **Why**: `03-store-integration.md:201` says "Do not infer an aisle from a different store," and the D-043 store-context rule treats an aisle as meaningful only for its store. The user gets a plausible-looking but wrong aisle in the new store section, and it is stored as `MANUAL`, which lookups must never overwrite.
- **Severity**: MEDIUM
- **Next**: Clear aisle/bay when `storeChanged` unless the user explicitly re-enters them (e.g. blank the fields on store selection and require a new manual entry), and keep the lookup status `PENDING` rather than `MANUAL` from stale input. Add a unit test for store-change with prefilled aisle.

### U7. User-facing lookup errors are hardcoded English in the data layer (LOW/MEDIUM)
- **Where**: `app/src/main/java/com/fastshoppr/app/data/repository/AisleLookupRepositoryImpl.java:155`, `:204-205`, `:219`, `:231`, `:264`, `:275`, `:388-391`, `:409-410`, `:507-524`; rendered at `app/src/main/java/com/fastshoppr/app/ui/listdetail/ListDetailAdapter.java:244-257`.
- **What**: `lookupError` values such as "Blocked: Store access blocked.", "Network unavailable. Try again when connected.", "Multiple matches found...", "Low confidence match...", and "Showing saved aisle (may be outdated)." are English literals persisted by the repository and displayed verbatim. `:231` also prepends `"Blocked: "` to a reason that can already identify as blocked.
- **Why**: The rest of the UI is resource-backed; these strings cannot be localized and can render duplicated prefixes. `10-security-privacy.md` and the product's plain-language UX expect consistent, controlled copy. This is also the main reason blocked errors look technical.
- **Severity**: LOW/MEDIUM
- **Next**: Persist a stable error code/reason enum on the item (or keep the repository message internal) and resolve display text in the UI from `strings.xml`; keep any retailer-supplied reason as a separate detail. At minimum, strip an existing "Blocked:" prefix before adding one.

### U8. Completion counts are hardcoded English concatenation (LOW/MEDIUM)
- **Where**: `app/src/main/java/com/fastshoppr/app/work/OrganizingCounts.java:52-61`; used by `app/src/main/java/com/fastshoppr/app/work/NotificationHelper.java:107-110` and `app/src/main/java/com/fastshoppr/app/ui/lookup/LookupFragment.java:212`.
- **What**: `summary()` builds "Found 1, needs review 0, not found 0, errors 0" in code, including inside notifications, and omits the pending/queued count. `notification_organizing_done_body` and `lookup_completed_counts` only wrap that English blob.
- **Why**: Notifications and the lookup screen cannot be localized, and a partial run can look complete because queued items are absent from the summary. `07-background-work.md:168` requires accurate, non-sensitive completion notifications.
- **Severity**: LOW/MEDIUM
- **Next**: Build the summary in the UI/notification layer from resource plurals (or pass the counts and format there), and include a "still pending" phrase when `pending > 0`. Keep `OrganizingCounts` as data only.

### U9. "Refresh lookup" on a manual item silently no-ops while claiming to start (LOW/MEDIUM)
- **Where**: `app/src/main/java/com/fastshoppr/app/ui/listdetail/ListDetailViewModel.java:439-448`; `app/src/main/java/com/fastshoppr/app/data/repository/AisleLookupRepositoryImpl.java:119-121`; `app/src/main/java/com/fastshoppr/app/ui/listdetail/ListDetailFragment.java:390-396`, `:406-407`.
- **What**: The overflow action and the set-aisle dialog's neutral "Refresh lookup" both call `refreshLookup`. For `LookupSource.MANUAL` items the repository returns `unchanged` immediately; the ViewModel posts nothing on success, and the overflow path still shows "Starting lookup…". The set-aisle neutral path shows no feedback at all.
- **Why**: Manual overrides are common (and the default for custom stores), so this is a dead control that reports success. It contradicts `00-product.md:129` (actionable state) and makes users think a lookup is running.
- **Severity**: LOW/MEDIUM
- **Next**: Hide/disable refresh for manual items, or explain "Manual aisle — clear it to look up again," and only show "Starting lookup…" after an actual request. Post a completion message on success/failure for both entry points.

### U10. Forget-store dialog can dismiss without doing anything (LOW)
- **Where**: `app/src/main/java/com/fastshoppr/app/ui/settings/SettingsFragment.java:159-182`.
- **What**: No radio button is preselected. If the user taps "Remove" without choosing, `brandByOption.get(...)` returns null, the handler does nothing, and the dialog closes as if the store was removed.
- **Why**: Silent no-op on a destructive settings action; the saved branch remains, and the user has no confirmation or error. Violates the general "no silent failure" UX rule.
- **Severity**: LOW
- **Next**: Preselect the first option (or disable the positive button until a selection exists) and show a confirmation/error snackbar after removal.

### U11. Dead "store verification" strings contradict the current flow (LOW)
- **Where**: `app/src/main/res/values/strings.xml:280-281`; no code references; `03-store-integration.md:318` says there is no separate "Verify store" action.
- **What**: `store_verification_needed_title`/`store_verification_needed_message` remain in resources but are unused and describe a branch-verification prompt that the spec removed.
- **Why**: Stale copy invites future wiring of a non-spec flow and makes string audits noisy; it also suggests behavior the app does not have.
- **Severity**: LOW
- **Next**: Delete both strings (and the already-unused permission strings noted in U2), or document the intentional reserved copy. No code change is required for correctness.
