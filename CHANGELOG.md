# Changelog

## [1.2.0] — 2027-01-01

### Added

- Room schema export and migration tests for database versions 1→2 and 2→3
- Pinned widgets show a **Stale** label after a failed API refresh and clear it after a later success
- Time-based widgets that use `{{time_now}}` or `{{date_today}}` re-render on a 15-minute WorkManager schedule
- Debug builds allow cleartext HTTP to `localhost`, `127.0.0.1`, and `10.0.2.2` for local AI endpoints

### Changed

- Version **1.2.0** (versionCode 4)
- API fetches cap response bodies at 512 KB and return readable errors such as `HTTP 404` and `Response too large`
- Transient sync failures (timeouts, HTTP 429/5xx) ask WorkManager to retry; permanent failures do not
- The launcher widget picker binds the slot of the provider that opened it and flags mismatched blueprint sizes
- Reconfiguring a pinned widget keeps checkbox/counter state when the same blueprint is selected
- Release builds reject `http://` custom AI provider URLs and ask for `https://`

## [1.1.0] — 2026-12-31

### Added

- Prebuilt Templates catalog with ready-made crypto, weather, notes, and other layouts
- One-tap Use Layout and Pin from Templates, including first-run placement from the empty Library and launcher widget picker
- MIT license

### Fixed

- Deleting a library widget now unpins matching home-screen instances and cancels their background refresh
- Widget `onDeleted` cleanup finishes database work before the receiver process can be torn down
- Failed pin attempts no longer leave a stale pending pin id
- Provider API keys in DataStore are excluded from Android cloud backup
- Widget `OpenUrl` actions only open `http` and `https` links
- Editing a widget API URL immediately refreshes pinned instances instead of waiting for the next poll
- Studio pin now keeps the current simulation state instead of resetting to the blueprint defaults
- Reusing a prebuilt template no longer creates duplicate library entries
- Launcher widget picker schedules per-widget API sync instead of a single global WorkManager job
- Successful pin callbacks clear leftover pending pin ids

### Removed

- Unused global `WidgetSyncWorker.schedulePeriodic` periodic work

### Changed

- Version **1.1.0** (versionCode 3)
- Compile warnings for deprecated pin icons, non-exhaustive codec `when` branches, and a redundant `!!` are cleaned up

## [1.0.1] — 2026-12-20

### Added

- update debug signing configuration for AI Studio compatibility

### Changed

- Version **1.0.1** (versionCode 2)
