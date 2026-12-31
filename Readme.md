# WidgetForge

**WidgetForge** is an Android app that generates interactive, API-connected home screen widgets — powered by built-in Gemini (Firebase AI) or by custom AI providers you configure in-app.

| | |
| --- | --- |
| **Platform** | Android (minSdk 24, targetSdk 36, compileSdk 36) |
| **Build** | Gradle (Kotlin DSL), Gradle Wrapper (`gradlew` / `gradlew.bat`) |
| **Language** | Kotlin, Java 11 |
| **UI** | Jetpack Compose + Material 3 |
| **Widgets** | Glance (home-screen app widgets) |
| **Package ID** | `dev.involvex.widgetforge` |
| **Version** | 1.2.0 (versionCode 4) |

## What it does

WidgetForge lets you create home-screen app widgets that:

- **Generate content with AI** — built-in Gemini via Firebase AI (no API key required; App Check attestation handles auth), or user-configured custom providers (OpenAI, Anthropic, custom endpoints) entered in-app — keys are never hardcoded.
- **Start from ready-made layouts** — Templates includes a prebuilt catalog (crypto, weather, notes, and more) that you can load in Studio or pin to the home screen.
- **Run on the home screen** — interactive Glance widgets that refresh in the background via WorkManager.
- **Store data locally** — Room database (KSP codegen) and DataStore Preferences.
- **Call APIs** — OkHttp for networking, Moshi for JSON.
- **Use a modern Compose UI** — Material 3 theming, dark mode by default.
- **Inspect and reuse widgets** — Library import/export/duplicate, Studio simulation with local telemetry, and Glance Kotlin code export.

## Features

- Interactive, API-connected home-screen widgets (Glance + Material 3)
- Prebuilt Templates catalog with one-tap load and home-screen pinning
- Built-in Gemini via Firebase AI Logic (App Check: reCaptcha + debug providers)
- Custom AI provider support (user-entered API keys/endpoints, stored locally)
- Local persistence with Room and DataStore Preferences
- Background widget refresh with WorkManager, including retry for transient API failures
- Stale-data indicator on pinned widgets after a failed sync
- Scheduled re-render for widgets that show `{{time_now}}` or `{{date_today}}`
- Debug-only cleartext HTTP for local AI endpoints (`localhost`, `127.0.0.1`, `10.0.2.2`); release builds require HTTPS
- Jetpack Compose UI with Navigation Compose
- Secrets managed via the Secrets Gradle Plugin (.env / .env.example)
- Unit tests (JUnit4, Robolectric, Compose UI Test) and instrumented tests (Espresso)

## Screenshots

![WidgetForge AI Providers screen](public/assets/aistudio/image_96463fe0.png)

The AI Providers screen shows built-in Gemini (no API key) plus OpenAI, Anthropic, Gemini BYOK, and custom OpenAI-compatible endpoints.

## Tech stack

| Area | Technology | Details |
| --- | --- | --- |
| UI framework | Jetpack Compose | compose = true, Material 3 |
| Widgets | Glance | glance-appwidget, glance-material3 |
| AI / ML | Firebase AI (Gemini) | firebase-ai; no API key needed for built-in Gemini |
| App Check | Firebase App Check | recaptcha + debug providers |
| Database | Room | room-runtime, room-ktx, KSP compiler |
| Preferences | DataStore | datastore-preferences |
| HTTP client | OkHttp | okhttp |
| JSON | Moshi | moshi-kotlin, KSP codegen |
| Coroutines | kotlinx-coroutines | core + android + test |
| Navigation | Navigation Compose | navigation-compose |
| Background work | WorkManager | work-runtime-ktx |
| Secrets | Secrets Gradle Plugin | .env (gitignored), .env.example (committed) |
| Testing | JUnit4, Robolectric, Espresso, Compose UI Test | kotlinx.coroutines.test |

See [metadata.json](metadata.json) for the app's declared capabilities (MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API).

## Prerequisites

- **JDK 21** (CI uses Temurin via actions/setup-java)
- **Android SDK** with compileSdk 36 build tools
- **Android Studio** (recommended) or VS Code with Android tooling
- A GitHub repo secret setup is not required for local builds; release signing needs KEYSTORE_PATH, STORE_PASSWORD, and KEY_PASSWORD environment variables.

## Getting started

These commands are run from the repo root in **PowerShell**.

```powershell
# 1. Clone the repo
git clone <repository-url>
cd WidgetForge

# 2. Set up secrets
Copy-Item .env.example .env
# Edit .env and fill in any values your custom AI provider needs.
# Built-in Gemini works out of the box (no API key required).

# 3. Open the project in Android Studio and sync Gradle
# Or build from the command line:
.gradlew tasks --all
```

### Common Gradle commands (PowerShell)

```powershell
# Show all available Gradle tasks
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

# Verify the build configuration (lint + tests)
.gradlew check
```

> **Note:** This is a Windows PowerShell environment. Use PowerShell-compatible commands: .gradlew (not ./gradlew), Copy-Item (not cp), Select-String (not grep). Never use rm -rf. Do not use interactive Git commands — use --no-edit, -m "msg", and --no-pager flags instead.

## Secrets & signing

- **Never commit .env.** It is gitignored. Copy .env.example to .env and fill in values.
- Custom AI provider keys (OpenAI, Anthropic, custom endpoints) are entered by the user in-app — do not hardcode them.
- Built-in Gemini uses Firebase AI Logic with App Check attestation, so no API key is required for the default provider.
- Android cloud backup keeps widget blueprints and the Room database, and excludes the DataStore file `datastore/ai_providers_prefs.preferences_pb` that holds provider API keys.
- Release signing uses env vars: KEYSTORE_PATH, STORE_PASSWORD, KEY_PASSWORD. The default keystore path falls back to my-upload-key.jks in the project root.
- googleServices.missing.passthrough=true allows builds without google-services.json (warns instead of failing).

## Continuous integration

| Workflow | Triggers | What it does |
| --- | --- | --- |
| .github/workflows/ci.yml | push to main / m0-setup, PR to main | Compiles debug Kotlin, runs lint, runs unit tests, assembles a debug APK, uploads it as an artifact |
| .github/workflows/release.yml | push of v* tags, workflow_dispatch | Assembles a debug APK and creates a GitHub Release with the APK attached |

Both run on ubuntu-latest with JDK 21 (Temurin) and a 45-minute timeout.

## Project structure

```
app/src/main/java/com/example/
  MainActivity.kt
  ai/          # AI provider integration (Firebase Gemini, custom providers)
  data/        # Repository / data sources
  engine/      # Widget generation engine
  firebase/    # Firebase AI + App Check setup
  glance/      # Glance home-screen widgets, pin helper, and launcher picker
  model/       # Data models, prebuilt template catalog, Glance code export
  ui/          # Jetpack Compose screens (Studio, Templates, Library, Providers)
```

Follow this package structure when adding new features. Prefer Compose + Material 3 for UI and Glance for home-screen widget surfaces.

## Contributing

- Use kotlin.code.style=official.
- Keep dark mode as the default appearance for new UI.
- Use KSP (not KAPT) for Room and Moshi codegen.
- Route AI through Firebase AI (built-in Gemini) or user-configured custom providers — do not add new AI SDKs without discussion.
- Do not modify signingConfigs assignments — they are required for building/installing/updating Android apps in AI Studio.
- Do not remove or comment out dependencies in app/build.gradle.kts without reason; unused deps are intentionally commented out for easy re-addition.
- Run .\gradlew test (and lint/check where available) before claiming changes are complete.

## License

This project is licensed under the MIT License. See [LICENSE](LICENSE).
