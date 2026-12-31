# WidgetForge — Agent Instructions

WidgetForge is an Android app that generates interactive, API-connected home screen widgets with built-in Gemini (Firebase AI) or custom AI providers.

## Project Facts

- **Platform:** Android (minSdk 24, targetSdk 36, compileSdk 36)
- **Build:** Gradle (Kotlin DSL), Gradle Wrapper (`gradlew` / `gradlew.bat`)
- **Language:** Kotlin, Java 11
- **UI:** Jetpack Compose + Material 3, Glance (home-screen app widgets)
- **AI:** Firebase AI (Gemini) via `firebase-ai`; Firebase App Check (reCaptcha + debug)
- **Local data:** Room (KSP), DataStore Preferences
- **Networking:** OkHttp, Moshi (JSON)
- **Background work:** WorkManager (`work-runtime-ktx`)
- **Navigation:** Navigation Compose
- **Secrets:** Secrets Gradle Plugin (`.env` / `.env.example`)
- **Testing:** JUnit4, Robolectric, Espresso, Compose UI Test, `kotlinx.coroutines.test`
- **Kotlin code style:** `official`
- **Gradle:** parallel execution, configuration cache, build cache, max 4 workers, in-process Kotlin compiler

## Useful Commands

Run these from the repo root using PowerShell.

```powershell
# Show available Gradle tasks
.gradlew tasks --all

# Assemble a debug APK
.gradlew assembleDebug

# Assemble a release APK (needs KEYSTORE_PATH, STORE_PASSWORD, KEY_PASSWORD env vars)
.gradlew assembleRelease

# Run unit tests
.gradlew test

# Run instrumented tests (requires a connected device/emulator)
.gradlew connectedAndroidTest

# Clean build outputs
.gradlew clean

# Dependency report for the app module
.gradlew app:dependencies

# Verify the build configuration
.gradlew check
```

> **Note:** This is a Windows PowerShell environment. Use PowerShell-compatible commands: `dir` instead of `ls`, `Remove-Item` instead of `rm`, `Copy-Item` instead of `cp`, `Select-String` instead of `grep`, etc. Never use `rm -rf`. Do not use interactive Git commands (`git add -p`, `git rebase -i`) — use `--no-edit`, `-m "msg"`, and `--no-pager` flags instead.

## Technologies

| Area | Technology | Details |
|------|-----------|---------|
| UI framework | Jetpack Compose | `compose = true`, Material 3 |
| Widgets | Glance | `glance-appwidget`, `glance-material3` |
| AI / ML | Firebase AI (Gemini) | `firebase-ai`; no API key needed for built-in Gemini (App Check attestation) |
| App Check | Firebase App Check | `recaptcha` + `debug` providers |
| Database | Room | `room-runtime`, `room-ktx`, KSP compiler |
| Preferences | DataStore | `datastore-preferences` |
| HTTP client | OkHttp | `okhttp` |
| JSON | Moshi | `moshi-kotlin`, KSP codegen |
| Coroutines | kotlinx-coroutines | `core` + `android` + `test` |
| Navigation | Navigation Compose | `navigation-compose` |
| WorkManager | WorkManager | `work-runtime-ktx` |
| Secrets | Secrets Gradle Plugin | `.env` (gitignored), `.env.example` (committed) |

See `metadata.json` for the app's declared capabilities (`MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API`).

## Best Practices

### 1. Secrets & Environment
- Never commit `.env`. It is gitignored. Copy `.env.example` to `.env` and fill in values.
- Custom AI provider keys (OpenAI, Anthropic, custom endpoints) are entered by the user in-app — do not hardcode them.
- Release signing uses env vars: `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`. Default keystore path falls back to `my-upload-key.jks` in the project root.

### 2. Gradle
- Keep `org.gradle.caching=true`, `org.gradle.configuration-cache=true`, `org.gradle.parallel=true`.
- Keep `kotlin.compiler.execution.strategy=in-process` to avoid Kotlin compile daemon connection errors.
- Do not remove or modify the `signingConfigs` (`release`, `debugConfig`) — they are required for building/installing/updating Android apps in AI Studio.
- `googleServices.missing.passthrough=true` allows builds without `google-services.json` (warns instead of failing).

### 3. Kotlin / Compose
- Use `kotlin.code.style=official`.
- Prefer Jetpack Compose for UI; Material 3 theming.
- Use KSP (not KAPT) for Room and Moshi codegen.
- Keep dark mode as the default appearance for any new UI (per global Kilo instructions).

### 4. Testing
- Run .\gradlew test before claiming changes are complete.
- Use Robolectric for unit tests that need Android resources; Espresso + Compose UI Test for instrumented UI tests.
- `testOptions.unitTests.isIncludeAndroidResources = true` is enabled.

### 5. Shell (Windows PowerShell)
- Non-interactive only: no editors, pagers, or interactive Git modes.
- Use `git --no-pager log`, `git commit -m "msg"`, `git merge --no-edit`, `git pull --no-edit`.
- Use `GIT_TERMINAL_PROMPT=0` for git operations that might need credentials.
- Do not `sudo -S` with piped passwords; use `sudo -n` only when passwordless.

## Guidelines

### Before claiming work complete
- Run the project's lint/typecheck/test commands if they exist; otherwise state that none are defined.
- Only report success after verification commands actually pass.
- Match local commands to the project's CI pipeline to avoid "works on my machine" failures.

### Before committing or pushing
- Run local lint and typecheck scripts first.
- Ensure local checks pass before creating a commit.
- Do not bypass git hooks without explicit user instruction.

### Files not to edit
- Do not change application source code unless asked — only edit documentation files.
- Do not remove/comment-out dependencies in `app/build.gradle.kts` without reason; unused deps are intentionally commented out for easy re-addition.
- Do not modify `signingConfigs` assignments.

### Adding new features
- Follow the existing package structure under `app/src/main/java`.
- Prefer Compose + Material 3 for UI; Glance for home-screen widget surfaces.
- Route AI through Firebase AI (built-in Gemini) or user-configured custom providers — do not add new AI SDKs without discussion.
- Keep secrets in `.env` via the Secrets Gradle Plugin.

## Current work
- v1.2.0 widget runtime quality (WF-09–WF-15) is implemented on `cursor/v120-widget-runtime-quality-b3ee`. Next planned work is ROADMAP v1.3.0 starting with WF-16.

## Learned workspace facts
- Launcher widget placement and in-app pin schedule API refresh with `WidgetSyncWorker.schedulePinnedWidgetWork()`, which also starts 15-minute update-only work for `{{time_now}}` / `{{date_today}}` widgets.
- Prebuilt template Use/Pin reuses a saved copy when title, prompt, and data-source URL still match the catalog source.
- Provider API keys live in DataStore `ai_providers_prefs` and are excluded from cloud backup via `backup_rules.xml` and `data_extraction_rules.xml`.
- `WidgetOpenUrlPolicy` allows only `http` and `https` for blueprint `OpenUrl` actions at parse time and at execution.
