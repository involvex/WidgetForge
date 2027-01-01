# WidgetForge Roadmap

> Grounded in the repository on 2027-01-01. v1.2.0 (versionCode 4) ships the widget runtime quality batch below. Every remaining item was checked against the current source before it was added; file paths point at where the work lands.

## How to read this roadmap

- **Status** — `Ready`: scoped and doable with the current stack; `Needs decision`: one product choice is still open.
- **Size** — `S` roughly under a day, `M` a few days, `L` a focused week (or several smaller PRs).
- **Environment note:** Robolectric tests target SDK 36 and require **JDK 21** locally (CI already uses Temurin 21). Run Gradle with a JDK 21 `JAVA_HOME`.
- **Definition of done** for every item: `.gradlew testDebugUnitTest` green, `.gradlew lint` clean, `.gradlew assembleDebug` succeeds, and README / CHANGELOG updated when behaviour is user-visible. Follow AGENTS.md: PowerShell commands, KSP not KAPT, do not touch `signingConfigs`, do not remove dependencies from `app/build.gradle.kts`, dark mode by default.

## Verified baseline

What ships today (all confirmed in source):

- **AI generation** via built-in Gemini (Firebase AI + App Check, primary/fallback model in `ai/AiWidgetGenerator.kt`) and user profiles for OpenAI, Anthropic, Gemini BYOK, and OpenAI-compatible endpoints. Provider keys live in DataStore (`data/ProviderPreferences.kt`).
- **Declarative widget engine**: `WidgetBlueprint`, `WidgetBlueprintCodec` (JSON schema v1), `WidgetEngine` (state actions, placeholder interpolation, JSON path extraction, completion rules).
- **Glance rendering** with responsive sizes, three theme presets (plus default theme), interactive actions, and action callbacks (`glance/ForgeGlanceWidget.kt`, `glance/WidgetReceivers.kt`).
- **Pinning and background sync**: in-app pin prompt, launcher picker configuration (`glance/WidgetPickerConfigureActivity.kt`), per-widget WorkManager polling (15–1440 min) via `glance/WidgetSyncWorker.kt`.
- **12 prebuilt templates** (`model/PrebuiltTemplateCatalog.kt`), 16 prompt templates (`ai/PromptTemplateCatalog.kt`), Studio simulation + telemetry (Room, `model/WidgetTelemetry.kt`), Library import/export/duplicate/quick-edit, Glance Kotlin code generator/export (`model/GlanceKotlinCodeGenerator.kt`).
- **Persistence**: Room v2 (`data/local/WidgetDatabase.kt`), migrations 1→2 present, `exportSchema = false`.
- **Tests**: 16 JVM tests — `WidgetEngineTest` (10), `TemplatePlacementTest` (4), two example tests — plus one example instrumented test. CI runs compile, lint, unit tests, debug assemble, and uploads the debug APK (`.github/workflows/ci.yml`).
- **Local baseline run (this analysis, 2026-12-31)**: `.gradlew testDebugUnitTest` compiled everything and ran 13 tests; the 10 `WidgetEngineTest` tests + `ExampleUnitTest` passed, while both Robolectric classes (`TemplatePlacementTest`, `ExampleRobolectricTest`) failed at sandbox creation with `Android SDK 36 requires Java 21 (have Java 17)` — the local shell JVM is Java 17, while CI uses Temurin 21. Re-run with JDK 21 to confirm the remaining 2 pass. Compiler warnings observed: deprecated `Icons.Rounded.AddToHomeScreen` (4 call sites), non-exhaustive `when` in `WidgetBlueprintCodec.kt:486`, unnecessary `!!` on `WidgetDataSource` (see WF-23).

Gaps found during analysis (each becomes an item below):

| Finding | Evidence |
| --- | --- |
| Deleting a blueprint leaves pinned widget instances and their periodic work behind | `WidgetForgeViewModel.deleteBlueprint` calls only `WidgetRepository.deleteBlueprint`; no `cancelForWidget` / pinned cleanup |
| Widget-deletion cleanup can be killed mid-flight | `BaseForgeWidgetReceiver.onDeleted` launches on `Dispatchers.IO` without `goAsync()` |
| Failed pin attempts leave `pending_pin_blueprint_id` set | `WidgetPinHelper.pinWidgetToHomeScreen` sets it before the launcher support checks |
| Provider API keys are included in Android cloud backup | `allowBackup="true"`, empty `backup_rules.xml` / `data_extraction_rules.xml`; DataStore file `ai_providers_prefs` |
| `OpenUrl` accepts any URI scheme | `ForgeGlanceWidget.WidgetActionCallback` and the generated callback call `Uri.parse(action.url)` unchecked |
| Pinned data is stale after URL changes until the next period | `updateBlueprintMetadata` saves + reschedules, never refreshes |
| `{{time_now}}` / `{{date_today}}` freeze between polls | only evaluated when Glance renders; used by e.g. "Cyberpunk Status Tile" |
| Background sync never asks WorkManager to retry | `WidgetSyncWorker.doWork` always returns `Result.success()` |
| Picker ignores the slot size it was opened from | `WidgetPickerConfigureActivity.bindAndFinish` derives `slotClass` from `blueprint.sizePreset`, not the receiver that launched it |
| Unused global sync path remains | `WidgetSyncWorker.schedulePeriodic` / `UNIQUE_SYNC_WORK` has no callers |
| Release workflow ships a debug APK and ignores its `version` input | `.github/workflows/release.yml` |
| Room schema is not exported, so migrations are untested | `WidgetDatabase` `exportSchema = false` |
| `http://` endpoints are advertised but cleartext is blocked by default | provider subtitle mentions Ollama/self-hosted; manifest has no cleartext policy |
| Generated Kotlin emits TODO click handlers when callbacks are disabled | `GlanceKotlinCodeGenerator.kt` (~lines 472, 499) |
| Package namespace mismatch | namespace `dev.involvex`, sources `com.example` |
| README lacks screenshots and a LICENSE | `Readme.md`; repo root |
| Compile emits warnings on the current toolchain | deprecated `AddToHomeScreen` icons, `WidgetBlueprintCodec.kt:486` `when`, redundant `!!` |
| Local test runs need JDK 21 for Robolectric SDK 36 | README lists JDK 21 as prerequisite; local shell default is Java 17 |

---

## Done

Shipped in v1.1.0:

- **WF-01** — Delete a widget blueprint without orphaning home-screen widgets
- **WF-02** — Finish cleanup in `onDeleted` reliably
- **WF-03** — Clear the pending pin id when pinning cannot start
- **WF-04** — Keep provider API keys out of cloud backup
- **WF-05** — Validate `OpenUrl` schemes
- **WF-06** — Refresh pinned widgets after API URL / polling changes
- **WF-07** — Remove the dead global periodic sync path
- **WF-23** — Compile-warning cleanup
- **WF-08** — LICENSE (MIT) + README sync

Shipped in v1.2.0:

- **WF-09** — Enable Room schema export and migration tests
- **WF-14** — Harden API fetching
- **WF-10** — Persist and display sync failure / stale state
- **WF-12** — Retry transient background sync failures
- **WF-11** — Refresh time-based widgets on a schedule
- **WF-13** — Size-aware widget picker and state-preserving reconfigure
- **WF-15** — Local AI endpoints: debug cleartext + release guidance

## v1.1.0 — Reliability fixes (shipped)

### WF-01 — Delete a widget blueprint without orphaning home-screen widgets
- **Status:** Done · **Size:** S
- **Why:** A deleted blueprint makes `getPinnedRuntime` return `null`, so placed widgets silently fall back to "Unconfigured" content, and their WorkManager jobs keep firing.
- **Scope:** `WidgetForgeViewModel.deleteBlueprint`, `WidgetRepository.deleteBlueprint`, `WidgetSyncWorker.cancelForWidget`. For each pinned instance of the blueprint: cancel its work, delete the instance row, and refresh its Glance view to the unconfigured state before/after removing the blueprint. Update the Library delete dialog copy when pinned instances exist.
- **Done when:** deleting a pinned blueprint removes its rows, cancels its unique work names, and placed widgets show the configured "Tap to create or pick a widget" tile; a Robolectric/Room test covers the cascade.
- **Verified doable:** DAO already exposes `getPinnedInstancesForBlueprint` and `deletePinnedInstance`; `WidgetSyncWorker.cancelForWidget` already exists.

### WF-02 — Finish cleanup in `onDeleted` reliably
- **Status:** Done · **Size:** S
- **Why:** `BaseForgeWidgetReceiver.onDeleted` calls `CoroutineScope(Dispatchers.IO).launch` without `goAsync()`; the process may be torn down before the DB delete runs.
- **Scope:** `glance/WidgetReceivers.kt`: cancel work synchronously, wrap the DB delete in `goAsync()` with `try/finally finish()`, and keep `super.onDeleted` ordering sensible.
- **Done when:** the receiver completes its DB work through `pendingResult`; existing tests still pass.
- **Verified doable:** same `goAsync()` pattern already used in `WidgetPinnedReceiver.onReceive`.

### WF-03 — Clear the pending pin id when pinning cannot start
- **Status:** Done · **Size:** S
- **Why:** `pinWidgetToHomeScreen` writes `pending_pin_blueprint_id` before the Android 8 / launcher-support checks. A later pin from the launcher picker can consume a stale id and bind the wrong widget.
- **Scope:** `glance/WidgetPinHelper.kt`: only set the pending id once the launcher prompt is actually sent, and clear it on `UnsupportedLauncher` / `sent == false`; add assertions to `TemplatePlacementTest`.
- **Done when:** failed pin leaves no pending id, successful pin still resolves through callback extra → pending id.
- **Verified doable:** `ProviderPreferences.setPendingPinBlueprintId(null)` already exists and is tested.

### WF-04 — Keep provider API keys out of cloud backup
- **Status:** Done · **Size:** S
- **Why:** `allowBackup="true"` with default rules backs up the DataStore file containing every API key. Keys are entered in-app and should not leave the device via Google backup.
- **Scope:** `res/xml/data_extraction_rules.xml` and `res/xml/backup_rules.xml`: exclude `datastore/ai_providers_prefs.preferences_pb` (DataStore files live in `files/datastore/`), keep widget DB + blueprints backed up; add a short note in README's secrets section.
- **Done when:** both XML files declare the exclusion and a lint/build passes; README explains what is and is not backed up.
- **Verified doable:** DataStore name is `"ai_providers_prefs"` in `data/ProviderPreferences.kt`; rules files exist and are wired in the manifest.

### WF-05 — Validate `OpenUrl` schemes
- **Status:** Done · **Size:** S
- **Why:** Imported or AI-generated blueprints can carry arbitrary URLs; the widget and generated Kotlin call `startActivity(ACTION_VIEW, Uri.parse(...))` with no scheme check.
- **Scope:** allow only `http` / `https` at execution in `ForgeGlanceWidget.WidgetActionCallback` and in the generated callback in `GlanceKotlinCodeGenerator`; reject/normalize unsupported schemes when parsing `OpenUrl` in `WidgetBlueprintCodec` (fall back to a safe URL or drop the action).
- **Done when:** a unit test proves `intent:` / `file:` / `javascript:` are refused while `https://` passes.
- **Verified doable:** `WidgetBlueprintCodec.parseAction` (around line 510) is the single parse point; both renderers are in-repo.

### WF-06 — Refresh pinned widgets after API URL / polling changes
- **Status:** Done · **Size:** S
- **Why:** `updateBlueprintMetadata` saves a new URL and reschedules work but never fetches once; the user sees data from the old endpoint until the next period.
- **Scope:** `WidgetForgeViewModel.updateBlueprintMetadata` and `quickUpdateBlueprint`: after saving, reschedule polling (if interval changed) and trigger one immediate refresh for pinned instances, then update their Glance views (reuse `refreshAllPinnedApis` / `syncPinnedWidgetsForBlueprint`). Consider factoring a shared helper with `updatePollingInterval`.
- **Done when:** editing the URL triggers a fetch and widget update without waiting for WorkManager; interval edits still reschedule only.
- **Verified doable:** `WidgetSyncWorker.rescheduleForBlueprint`, `WidgetRepository.refreshAllPinnedApis`, and `syncPinnedWidgetsForBlueprint` already exist.

### WF-07 — Remove the dead global periodic sync path
- **Status:** Done · **Size:** S
- **Why:** `WidgetSyncWorker.schedulePeriodic` and `UNIQUE_SYNC_WORK` have no callers since per-widget sync landed; leaving them invites accidental double-scheduling.
- **Scope:** delete the method and constant from `glance/WidgetSyncWorker.kt`; check no references remain; note in CHANGELOG under "Removed".
- **Done when:** `rg schedulePeriodic` returns only `schedulePeriodicForWidget`, tests and assemble pass.
- **Verified doable:** reference search shows only the definition.

### WF-23 — Compile-warning cleanup (can ship in v1.1.0)
- **Status:** Done · **Size:** S
- **Why:** The current build prints warnings: deprecated `Icons.Rounded.AddToHomeScreen` in `PrebuiltTemplateCard`, `QuickEditWidgetSheet`, `LibraryScreen`, `StudioScreen`; a non-exhaustive `when` over `Any?` in `WidgetBlueprintCodec.kt:486`; and an unnecessary `!!` on a non-null `WidgetDataSource` in `AiWidgetGenerator`. Warnings hide real regressions.
- **Scope:** switch to `Icons.AutoMirrored.Rounded.AddToHomeScreen`, add the missing branch (and verify parsed actions are unchanged), remove the `!!`; re-run compileDebugKotlin until warning-free.
- **Done when:** `compileDebugKotlin` (and unit-test compile) print no warnings from `app/src/main`.
- **Verified doable:** warnings are listed verbatim in the build output from this analysis.

### WF-08 — LICENSE + README sync
- **Status:** Done · **Size:** S
- **Why:** README explicitly says to add a license before publishing; the Screenshots section is a placeholder while `public/assets/aistudio/image_96463fe0.png` exists.
- **Scope:** add `LICENSE` (MIT), embed the existing screenshot and add real feature notes (Templates, telemetry, Glance export, import/export), update CI/workflow table once WF-18 lands.
- **Done when:** license chosen by maintainer, README links resolve, version mentions match `app/build.gradle.kts`.

---

## v1.2.0 — Widget runtime quality (shipped)

### WF-09 — Enable Room schema export and migration tests
- **Status:** Done · **Size:** S
- **Why:** `exportSchema = false` means any schema change (starting with WF-10) is untested; migration 1→2 exists but has no test.
- **Scope:** set `exportSchema = true`, configure the schemas output directory in `app/build.gradle.kts` (KSP arg), commit the v2 schema JSON, add a Robolectric migration test using `MigrationTestHelper`; add `androidx.room:room-testing` as a test dependency.
- **Done when:** schema JSON is committed and a 1→2 migration test passes.
- **Verified doable:** migration 1→2 is a plain `CREATE TABLE`; test stack already uses Robolectric 4.16.1.

### WF-10 — Persist and display sync failure / stale state
- **Status:** Done · **Size:** M
- **Why:** A failed background fetch leaves old values and an old `last_updated` with no visual hint; users cannot tell live data from stale data.
- **Scope:** add `lastAttemptAt` / `lastSyncError` (or a success flag) to `PinnedWidgetInstanceEntity` via Room v3 + migration (after WF-09); record on success/failure in `refreshPinnedWidgetApi`; expose a stale indicator in `ForgeGlanceWidget` (e.g. a subtle muted dot/text or `{{last_updated}}` tone) without changing the blueprint JSON schema.
- **Done when:** a failed refresh is visible on the widget and a later success clears it; migration test covers 2→3.
- **Verified doable:** `PinnedWidgetRuntime` already carries `lastApiFetchAt`; `WidgetApiFetcher` returns a `Result` with the exception message.

### WF-11 — Refresh time-based widgets on a schedule
- **Status:** Done · **Size:** M
- **Why:** `{{time_now}}` and `{{date_today}}` are interpolated at render time, so clock widgets (prebuilt "Cyberpunk Status Tile", "Daily Wisdom Card", etc.) freeze until something else updates them.
- **Scope:** add a helper in `WidgetEngine` that detects time placeholders in a blueprint; when pinning/syncing a widget that uses them, enqueue a lightweight 15-minute update-only periodic work (no network constraint) that just re-renders pinned Glance widgets without fetching. Avoid duplicate work per widget and cancel it with WF-01/WF-02 cleanup.
- **Done when:** unit test detects placeholders across nested nodes, a clock widget updates within the WorkManager minimum period, and non-time widgets schedule no extra work.
- **Verified doable:** `WidgetEngine.PLACEHOLDER_REGEX` and `interpolate` already handle the tokens; WorkManager is already wired.

### WF-12 — Retry transient background sync failures
- **Status:** Done · **Size:** M
- **Why:** `WidgetSyncWorker.doWork` always returns `Result.success()`; a 429/5xx/timeout simply waits for the next period.
- **Scope:** classify failures in `WidgetApiFetcher` / `ApiFetchOutcome` (network, timeout, 429/5xx = transient; 4xx/bad URL/parse = permanent); return `Result.retry()` from the worker for transient failures on the target widget (with default backoff), never for misconfiguration. Keep telemetry recording both.
- **Done when:** worker test (Robolectric WorkManager test harness) shows retry for a 503 and success for a 404; existing sync tests pass.
- **Verified doable:** `ApiFetchOutcome` is the single fetch result type; Worker returns result on one line.

### WF-13 — Size-aware widget picker and state-preserving reconfigure
- **Status:** Done · **Size:** M
- **Why:** All three widget providers share one configure activity and declare `widgetFeatures="reconfigurable"`. Picking a 4×4 blueprint while configuring the 2×2 provider binds the wrong `slotClass`, and reconfiguring an existing widget overwrites its runtime state.
- **Scope:** in `WidgetPickerConfigureActivity`, resolve the actual provider via `AppWidgetManager.getAppWidgetInfo(appWidgetId).provider` → map receiver class to `slotClass`; filter or clearly mark incompatible blueprints (compact slots hide/flag large presets and vice versa); use the real slot class for `bindPinnedInstance` and sync; when reconfiguring (existing pinned instance for the id), preserve runtime state and only rebind when the blueprint changed. Add tests for slot resolution and state preservation.
- **Done when:** a widget configured from the Compact provider reports `CompactWidgetReceiver` and hides/redirects 4×4 layouts; reconfiguring keeps current checkbox/counter state.
- **Verified doable:** `slotClassForSize`, three receivers, and `PinnedWidgetInstanceEntity` already exist; `getAppWidgetInfo` is framework API.

### WF-14 — Harden API fetching
- **Status:** Done · **Size:** M
- **Why:** `WidgetApiFetcher` accepts `http://`, reads an unbounded response body, and surfaces raw exceptions. http URLs fail on device (cleartext blocked) with a confusing network error; huge responses can stall a worker.
- **Scope:** cap body size (e.g. 512 KB) while reading, reject empty/non-JSON bodies explicitly, allow HTTPS for release and cleartext only for localhost/10.0.2.2 in debug (see WF-15), and return human-readable messages ("HTTP 404", "URL blocked: use https", "Response too large"). Add `okhttp3:mockwebserver` as a testImplementation and cover success, 404, oversized body, malformed JSON, and JSON path bindings.
- **Done when:** new fetcher tests pass and Studio error/telemetry messages are actionable.
- **Verified doable:** fetcher is a 60-line OkHttp client; `WidgetEngine.extractJsonPaths` already parses bindings.

### WF-15 — Local AI endpoints: debug cleartext + release guidance
- **Status:** Done · **Size:** S
- **Why:** The Custom Endpoint provider advertises Ollama/self-hosted, but release builds block `http://` endpoints (no `usesCleartextTraffic` / network security config), and the screen gives no hint.
- **Scope:** add a debug-only manifest/network-security config permitting cleartext for `localhost`, `10.0.2.2`, and `127.0.0.1`; in `ProvidersScreen` + `AiWidgetGenerator` show a clear validation message when a release build uses `http://`; unit-test the URL policy.
- **Done when:** debug build can call a local Ollama endpoint over http; release validation explains the https requirement.
- **Verified doable:** `ProviderPreferences` already holds per-profile base URLs; there is no extra dependency needed.

---

## v1.3.0 — Creator workflow and distribution

### WF-16 — Quick Edit covers API URL and polling interval
- **Status:** Ready · **Size:** M
- **Why:** `QuickEditWidgetSheet` edits title/description/category/size/theme only; changing polling or the API URL requires opening Studio. It also never reschedules sync after edits.
- **Scope:** add `ApiPollingConfigCard` (or a compact field pair) and URL editing to the sheet when a data source exists, and have `quickUpdateBlueprint` reschedule polling + trigger one refresh (shared helper with WF-06). Decide and document what size changes mean for already-pinned widgets (keep current slot size, update blueprint metadata only).
- **Done when:** saving the sheet updates WorkManager and refreshes pinned data; existing Quick Edit behaviour preserved.
- **Verified doable:** `ApiPollingConfigCard` is already a standalone composable taking `WidgetDataSource` + `onIntervalSelected`.

### WF-17 — Generated Kotlin without TODO callbacks
- **Status:** Ready · **Size:** M
- **Why:** With "Receiver & callbacks" off, `GlanceKotlinCodeGenerator` emits `{ /* TODO: hook up ... */ }` click handlers, and the generated file is unverified by tests.
- **Scope:** generate working state handling for the no-callback option (DataStore-backed toggle/increment/cycle/reset like the current callback path) or, if callbacks are off by design, emit plain non-interactive widgets without dangling TODOs; add unit tests asserting no `TODO` appears in generated output for every prebuilt template and that imports stay complete for each node/action type. Update the helper text on `GlanceCodeScreen`.
- **Done when:** all generated variants are TODO-free and covered by generator tests.
- **Verified doable:** generator already has full action-callback emission (~line 544) and existing test `glanceKotlinCodeGeneratorProducesValidGlanceStructure`.

### WF-18 — Signed release APK in GitHub Releases
- **Status:** Ready · **Size:** M
- **Why:** `.github/workflows/release.yml` builds and attaches a **debug** APK, ignores its `version` workflow_dispatch input, and `scripts/release.ps1` already pushes version tags that trigger it.
- **Scope:** when keystore secrets are configured (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`, optional `KEYSTORE_PATH` → temp file), decode the keystore, export env vars, run `assembleRelease`, and attach the signed APK (and `mapping.txt` if minify is ever enabled); fall back to the debug APK otherwise and say which artifact was built. Wire or remove the unused `version` input. Do not edit `signingConfigs` in `app/build.gradle.kts`.
- **Done when:** a manual dispatch with secrets produces a signed APK; without secrets the existing debug flow still succeeds; workflow YAML validates.
- **Verified doable:** `signingConfigs.release` already reads `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD` with key alias `upload`.

### WF-19 — Dependency refresh (gated by CI)
- **Status:** Ready · **Size:** M
- **Why:** Compose BOM is pinned to `2024.09.00` while AGP 9.1.1 / Kotlin 2.4.21 / compileSdk 36 are current; Material3, lifecycle, navigation, and room have known newer releases.
- **Scope:** bump Compose BOM, Material3, lifecycle, activity-compose, navigation, Room, Glance, WorkManager, OkHttp/Moshi in `gradle/libs.versions.toml` in one PR; fix API fallout; keep `googleServices.missing.passthrough` and toolchain remarks intact. Run all four CI steps.
- **Done when:** compile, lint, tests, and assembleDebug are green on the bumped stack; otherwise revert per-library in follow-ups.
- **Verified doable:** version catalog centralizes every dependency; no toolchain auto-provisioning is used.

### WF-20 — Align package name with the application id
- **Status:** Ready · **Size:** L
- **Why:** namespace is `dev.involvex`, application id `dev.involvex.widgetforge`, but every source file, test, manifest entry, and generated-code default package still uses `com.example`. That leaks into exported project structure and Glance code defaults.
- **Scope:** move `com.example` → `dev.involvex.widgetforge` across `app/src/main`, `app/src/test`, `app/src/androidTest`, manifest names, the default generated-code package, and `Readme.md`'s project-structure section. Keep application id/namespace contract unchanged; do this after WF-21 has tests in place.
- **Done when:** `rg com.example app/src` is empty (except intentional docs/history), tests + assemble pass, and stored blueprint JSON still loads (no class-name coupling).
- **Verified doable:** blueprint JSON has no package names; only manifest/config/test imports reference `com.example`.

### WF-21 — Expand automated test coverage
- **Status:** Ready · **Size:** M
- **Why:** Only the engine/catalog/template-pin helpers have JVM tests; the repository, ViewModel workflows, codec round-trip, and fetcher have none, which makes refactors risky.
- **Scope:** add Robolectric/Room in-memory tests for `WidgetRepository` (save/load, delete cascade, pinned runtime actions, JSON updates, telemetry trimming), `WidgetForgeViewModel` workflow tests using `kotlinx-coroutines-test` (import/duplicate/delete, metadata/polling reschedule paths), `WidgetBlueprintCodec` round-trip + malformed-input tests, and `WidgetApiFetcher` tests with MockWebServer. Keep everything JVM-first; add instrumented tests to CI only if data justifies the runtime.
- **Done when:** new tests run in `testDebugUnitTest` and cover WF-01/03/05/06/10 regressions.
- **Verified doable:** `room-ktx`, Robolectric, `kotlinx-coroutines-test`, `androidx.test:core` are already test dependencies; only MockWebServer is new.

### WF-22 — Accessibility pass on icon-only actions
- **Status:** Ready · **Size:** S
- **Why:** Many icon buttons in Library/Studio/Glance code screens pass `contentDescription = null` while relying only on test tags; TalkBack users hear nothing.
- **Scope:** audit `LibraryScreen`, `StudioScreen`, `GlanceCodeScreen`, `TemplatesScreen` for icon-only controls, add content descriptions/state descriptions (including "Pinned" counts and generation state), verify minimum 48 dp touch targets and switch/toggle semantics.
- **Done when:** every icon-only action has a description; lint reports no related warnings; UI strings added to `strings.xml` where appropriate.
- **Verified doable:** touch targets are largely 48 dp already and test tags give a map of the controls.

---

## Backlog (realistic, but needs design or a prerequisite)

- **Custom API request headers with a secret store** — useful for authenticated JSON APIs, but headers must not leak into exported/shared blueprint JSON; needs an encrypted/on-device secret store and redaction (depends on WF-04 decisions).
- **Versioned import envelope + forward-compatible validation** — `WidgetBlueprintCodec` currently tolerates missing fields; add an explicit envelope (schemaVersion, app version, checksum) and clearer error messages before sharing templates widely.
- **Custom theme editor** — only three presets today; a color picker + contrast checker would extend `WidgetTheme` without schema changes.
- **More prebuilt templates** — catalog pattern is proven (12 entries, tested); add templates per category alongside new widget node types only if the engine grows.
- **Telemetry export (JSON/CSV share)** — telemetry is local and capped at 200 rows; exporting would help bug reports.
- **Import/export of full library** — build on WF-20/WF-21; current export is per-widget only.
- **Tablet/foldable polish** — the navigation rail breakpoint at 720 dp exists; audit Studio/telemetry layouts at large widths.
- **Generated Kotlin compile verification in CI** — once WF-17 lands, compile generated samples with a small Gradle test project or snapshot-compile fixture (needs extra test infrastructure).

## Not planned

- Cloud accounts, cross-device sync, or a remote template marketplace (blueprints stay local; Templates catalog is baked into the APK).
- iOS, Wear OS, or non-Glance widget renderers.
- New AI SDKs or providers (OpenAI/Anthropic/Gemini/openai-compatible REST is deliberate; no dependency additions without discussion).
- Automated Play Store publishing.

---

## Suggested execution order

1. **v1.1.0 shipped:** WF-01 → WF-02 → WF-03 → WF-04 → WF-05 → WF-06 → WF-07 → WF-23 → WF-08.
2. **v1.2.0 shipped:** WF-09 → WF-14 → WF-10 → WF-12 → WF-11 → WF-13 → WF-15.
3. **WF-21** foundations (tests) before touching packages.
4. **WF-16 → WF-17 → WF-18 → WF-22 → WF-19 → WF-20** for v1.3.0, running WF-19/WF-20 last with full CI gates.

## Verification notes

- Produced by reading the current tree on `cursor/templates-first-run-placement` (commits through `458d437`): build files, manifest, workflows, all app sources, tests, and scripts.
- Each "Verified doable" line cites an existing symbol/file that the item extends, rather than proposing a new subsystem.
- Baseline check for this roadmap: `.gradlew testDebugUnitTest` was run on 2026-12-31 under the local Java 17 default — 11 tests passed and 2 Robolectric classes failed only on the JDK 21 requirement (details under Verified baseline). CI mirrors `compileDebugKotlin`, `lint`, `testDebugUnitTest`, `assembleDebug` on JDK 21.
