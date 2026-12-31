# Changelog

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
