# SonicBloom — Codebase Architecture & Engineering Guide

> **Note for AI Agents:** This document is a complete, self-contained technical reference for the **SonicBloom** Android codebase. Every file path, symbol name, route, database column, color value, resource name, and build command below is derived directly from the repository on disk.

---

## 1. Project Overview

- **App Name:** SonicBloom (`app/src/main/res/values/strings.xml` → `app_name = "SonicBloom"`, `settings.gradle.kts` → `rootProject.name = "SonicBloom"`, `metadata.json` → `"name": "SonicBloom"`).
- **One-Line Description:** An offline-first Android local audio player built with Kotlin, Jetpack Compose (Material 3), Media3 ExoPlayer, and a custom real-time PCM DSP engine.
- **Long Description:** SonicBloom scans local device audio via Android `MediaStore` and imports user-selected files or whole directory trees via Storage Access Framework (`OpenMultipleDocuments`, `OpenDocumentTree`, and `ACTION_VIEW` intents), automatically matching companion `.lrc` sidecar files without overwriting user-edited lyrics and pruning vanished/revoked SAF entries on rescan with one-tap Undo. It wraps Media3 `ExoPlayer` and `MediaLibraryService` (exposing an Android Auto / Wear OS recursive `SonicBloomMediaLibraryTree` folder browse and voice-search tree, plus direct `MEDIA_PLAY_FROM_SEARCH` voice intent routing in `MainActivity`) with dual-player crossfading (including a dual-deck overlap waveform preview marker), zero-gap same-album transitions, soft resume fade-in, a custom 10-band biquad DSP equalizer (`31 Hz–16 kHz`) + EqualizerAPO `AutoEq` parametric RBJ biquad filter cascade + interactive draggable frequency curve + stereo width/balance/mono/preamp processor, hardware `Equalizer`/`BassBoost`/`Virtualizer`/`LoudnessEnhancer` session effects with crossfade/route-switch guards, per-output-route (`SPEAKER` / `WIRED` / `BLUETOOTH`) **and per-Bluetooth-device** AutoEq/EQ profile bindings (zero `BLUETOOTH_CONNECT` permission, optional auto-switch toast), synced `.lrc` & embedded ID3/Vorbis/MP4/WAV lyrics with a tap-to-sync LRC studio and optional auto-sync sidecar `.lrc` export back to persisted SAF trees, Room-first metadata/lyrics/artwork overrides with optional `MediaStore.createWriteRequest` writeback (including binary cover art) to `.mp3`, `.flac`, `.m4a`/`.mp4`, `.ogg`, `.opus`, and `.wav` (`LIST/INFO` + `id3 ` `APIC`) files (`AudioTagWriter`, `Mp4TagWriter`, `OggTagWriter`, `WavTagWriter`), real `MediaCodec` PCM waveform extraction, in-app EBU-weighted ReplayGain loudness scanning (`ReplayGainScanner`), track & album ReplayGain leveling, A–B section looping, timestamp bookmarks, star ratings & mood tags, named queue workspace snapshots, rule-based custom smart playlists, Undoable playlist/EQ preset/batch tag/duplicate-hide mutations, listening activity heatmaps/streaks, an interactive Drive Mode overlay, a 2-step first-run `AudioSetupTourDialog`, size-responsive home-screen AppWidgets, Quick Settings tile, dynamic shortcuts, **full Studio Customizations** (AMOLED true-black dark mode, high-contrast mode, 4 bundled local font presets with UI scale, lyrics typography/alignment/spacing/fade, 4 seek-bar styles, subtle zero-permission `NowPlayingVisualizerStrip`, 3 mini-player styles & toggles, Home/list card density, customizable bottom-nav/rail tab order/visibility/label modes, custom `5s/10s/15s/30s` seek intervals & swipe/double-tap gestures, and one-tap **Theme Preset Bundles** with 4 built-ins, custom save/delete, Undo, Reset, and versioned SAF `.json` export/import), and an offline privacy-redacted crash & error diagnostics logger.
- **Problem It Solves & Target Users:** Targets Android listeners with local MP3, FLAC, M4A/AAC, WAV, and OGG/Opus libraries (and long mixes/podcasts) who want studio-grade parametric & graphic DSP tuning, headphone-specific AutoEq profiles, portable multi-format tag/artwork/lyrics curation, smart mixes, tactile playback gestures, clean studio minimalism appearance presets, nested Android Auto folder browsing, and offline privacy without streaming accounts or ads.
- **Current Stage:** Feature-complete **production-hardened release candidate**. Core playback, DSP + parametric AutoEq calibration with per-route and per-Bluetooth-device bindings, Room **v10** persistence (**19 entities** with validated `v1 → v10` migrations and non-destructive builder), **64 `PlayerPreferences` settings** in DataStore including full Studio Customizations & custom `ThemePresetBundle` JSON storage, transactional session queue/history + named queue workspace snapshots, decoupled `trackAnnotations` + structural-vs-volatile catalog projection caching, privacy-redacted offline crash/error diagnostics, guided SAF folder tree import + sidecar `.lrc` auto-sync/export + Undoable stale import pruning, Room-first metadata/lyrics/artwork overrides with optional MP3/FLAC/M4A/OGG/Opus/WAV binary writeback, in-app `ReplayGainScanner`, dual-deck crossfade waveform preview, `MediaLibraryService` Android Auto/Wear OS recursive folder browse tree, voice search intent handling in `MainActivity`, modularized `Home*`, `NowPlaying*`, `Equalizer*`, `Browse*`, `StudioSettings*`, `Library*Delegate`, and `Playback*Delegate` modules, adaptive phone/landscape/tablet layouts, Home ambient album-art glow slider + empty-state recovery chips, bespoke Nocturnal Studio artwork, 5 bundled local `.ttf` fonts (`Inter`, `Lora`, `Syne`, `Plus Jakarta Sans`, `JetBrains Mono`), adaptive launcher mipmaps, `com.sonicbloom.player` application identity, WorkManager charging/battery-constrained waveform pre-indexing, and **215 local JVM/Robolectric unit tests across 25 suites** are implemented and passing (`0` Lint errors, `42` baseline warnings).

### Repository Layout at a Glance

```text
/
├── .aistudio/                         # AI Studio environment metadata and artifacts
├── .build-outputs/                    # Cached debug APK output directory (contains app-debug.apk)
├── .env.example                       # Offline-first comment note (no secrets/API keys packaged)
├── .gitignore                         # Gradle/Android Studio/env/keystore ignores
├── agent.md                           # This codebase guide for AI agents
├── build.gradle.kts                   # Root Gradle plugin declarations (apply false)
├── settings.gradle.kts                # Repositories (google, mavenCentral, gradlePluginPortal) & :app module
├── gradle.properties                  # JVM args (-Xmx2048m), AndroidX, kotlin.code.style=official, nonTransitiveRClass
├── debug.keystore.base64              # Base64-encoded debug signing keystore used by CI/container builds
├── metadata.json                      # AI Studio platform descriptor ("SonicBloom")
├── gradle/
│   ├── libs.versions.toml             # Central Gradle Version Catalog for plugins & dependencies
│   └── wrapper/                       # Gradle wrapper jar/properties (note: container uses system `gradle`)
└── app/
    ├── build.gradle.kts               # :app config (`applicationId = "com.sonicbloom.player"`), signingConfigs, KSP, R8 release shrink, Room schema assets, deps
    ├── schemas/                       # Exported Room JSON schemas (`1.json`–`8.json`, `10.json` packaged in debug assets for migration tests)
    ├── proguard-rules.pro             # R8 / ProGuard keep rules (kotlinx-serialization, Room, WorkManager, Media3, Entrypoints, FileProvider, Diagnostics)
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── java/com/example/
        │   │   ├── SonicBloomApplication.kt  # Manual DI AppContainer, Coil ImageLoaderFactory, shared-log cache cleanup, AppErrorLogger
        │   │   ├── MainActivity.kt           # Edge-to-edge host, ACTION_VIEW, dynamic shortcuts + ShortcutManagerCompat reporting
        │   │   ├── data/                     # Domain models (incl. StudioCustomizationModels), Room DB (v10), DataStore prefs (64 keys), repositories & Worker (16 files)
        │   │   ├── diagnostics/              # AppErrorLogger (uncaught crash handler + non-fatal capture)
        │   │   ├── playback/                 # Media3 MediaLibraryService + recursive Auto browse tree, controller/delegates, crossfade engine, DSP, AudioFX, QS tile (18 files)
        │   │   ├── ui/                       # Theme, routes, root shell/launchers/navgraph/modalhost, 17 screen files, 32 component files, 22 utils, 10 viewmodel files
        │   │   └── widget/                   # Size-responsive RemoteViews home-screen AppWidget provider (partial updates + render signature cache)
        │   └── res/                          # Adaptive icons & mipmap PNGs, 5 bundled fonts (.ttf), raster studio art (drawable-nodpi), widget XML, auto XML, plurals/strings, themes
        └── test/
            └── java/com/example/             # 25 JVM/Robolectric test suites (215 @Test methods total, incl. Room migrations, Phase 10 & Phase 11 UI/theme/codec tests)
```

---

## 2. Tech Stack

All versions below come directly from `gradle/libs.versions.toml`, `gradle.properties`, and `app/build.gradle.kts`.

| Category | Technology / Library | Version | Purpose |
| :--- | :--- | :--- | :--- |
| Language | Kotlin (JVM target Java 11) | `2.2.10` | Application logic, Compose UI, coroutines |
| Build System | Android Gradle Plugin (AGP) | `9.1.1` | Android compilation & packaging (`compileSdk = 36` minor `1`, `minSdk = 24`, `targetSdk = 36`) |
| Annotation Processing | KSP (`com.google.devtools.ksp`) | `2.3.5` | Room DAO/Entity code generation |
| Secrets Plugin | `secrets-gradle-plugin` | `2.0.1` | Reads `.env` / `.env.example` into `BuildConfig` |
| UI Framework | Jetpack Compose BOM | `2024.09.00` | Declarative Material 3 UI (`ui`, `ui-graphics`, `material3`, `ui-tooling-preview`) |
| Icons | Material Icons Core & Extended | `1.7.0` | Filled, outlined, and `AutoMirrored` iconography |
| Navigation | `androidx.navigation:navigation-compose` | `2.8.9` | Type-safe `@Serializable` route navigation |
| Serialization | `kotlinx-serialization-json` | `1.7.3` | Route args, JSON backup/restore, smart rules, home layout, breadcrumbs |
| Concurrency | `kotlinx-coroutines-core` / `-android` | `1.10.2` | Async I/O, Flows, Media3 polling, crossfade & timer jobs |
| Lifecycle & Activity | `lifecycle-runtime-ktx`, `lifecycle-runtime-compose`, `lifecycle-viewmodel-compose`, `activity-compose` | `2.8.7` / `1.10.1` | Edge-to-edge (`enableEdgeToEdge`), `ViewModel`, `collectAsStateWithLifecycle` |
| Audio Engine | AndroidX Media3 (`exoplayer`, `session`, `common`) | `1.5.1` | ExoPlayer playback, `MediaLibraryService` / `MediaLibrarySession`, `MediaController`, `BaseAudioProcessor` |
| Local Database | AndroidX Room (`runtime`, `ktx`, `compiler`, `testing`) | `2.7.0` | SQLite persistence (`sonicbloom_library.db`, **19 entities**, **v10**, schema-validated migrations `v1 → v10`) |
| Background Work | AndroidX WorkManager (`work-runtime-ktx`) | `2.10.0` | Charging & battery-not-low constrained background waveform pre-indexing |
| Key-Value Prefs | AndroidX DataStore Preferences | `1.1.7` | User settings & last playback session snapshot (`sonicbloom_prefs`) |
| Image Loading | Coil (`io.coil-kt:coil-compose`) | `2.7.0` | Async album art loading, bounded memory (`18%`) & `48 MB` `coil_image_cache` disk cache |
| Testing | JUnit 4, Robolectric, Coroutines Test, Compose UI Test, AndroidX Test (`core`, `junit`, `runner`), Espresso, Room Testing | `4.13.2` / `4.16.1` / `1.10.2` / `1.7.0` / `1.3.0` / `3.7.0` / `2.7.0` | Local JVM unit tests, Robolectric UI/DB/Migration tests (**25 suites / 215 tests**) |
| Linting / Formatting | Android Lint (`lintDebug`), Kotlin official style (`kotlin.code.style=official`) | Built into AGP/Kotlin | Static checks (`0` errors, `42` warnings) |
| Backend / Cloud | **None** | — | 100% offline/on-device (`metadata.json` preserves `MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API` per platform rule, unused) |

**Styling Approach:** Pure Jetpack Compose Material 3 (`MaterialTheme`) defined in `app/src/main/java/com/example/ui/theme/` (`Color.kt`, `Theme.kt`, `Type.kt`), minimal XML window themes (`res/values/themes.xml`, `res/values-night/themes.xml`), and size-responsive XML RemoteViews widget layouts (`res/layout/widget_sonicbloom.xml`, `widget_sonicbloom_compact.xml`, `widget_sonicbloom_expanded.xml`).

---

## 3. Architecture

SonicBloom uses a **manual-DI MVVM + Repository + Foreground `MediaLibraryService`** architecture. `AppContainer` inside `SonicBloomApplication` creates singletons at process startup and passes them into `SonicBloomViewModel.provideFactory(container)`.

### Module & Data Flow Diagram

```text
+-------------------------------------------------------------------------+
|                           Android Entry Points                          |
|  MainActivity (Compose Host)  |  SonicBloomWidgetProvider  |  TileService|
+---------------+---------------+-------------+--------------+------+------+
                |                             |                     |
                v                             v                     v
+-------------------------------+     +-----------------------------------+
|      UI Layer (Compose)       |     |   Playback & System Integration   |
|  SonicBloomApp + Launchers +  |     |   SonicBloomPlaybackService       |
|   NavGraph + ModalHost +      |     |   (MediaLibraryService + Browse/  |
|   Narrow Hosts (MiniPlayer,   |     |    Voice Search Tree + Caller     |
|   NowPlaying, DriveMode,      |     |    Validation, CrossfadeEngine,   |
|   QuickResume)                |     |    ShakeSkipDetector)             |
+---------------+---------------+     +-----------------+-----------------+
                | StateFlow / UiEvent                   ^
                v                                       | MediaController
+-------------------------------+     +-----------------+-----------------+
|   SonicBloomViewModel         |---->|        PlaybackController         |
|   (+ EqualizerPreferences,    |     | (QueueCoordinator, SleepTimer-  |
|    ErrorLogDiagnostics,       |     |  Coordinator, AbLoopCoordinator,  |
|    LibraryCatalog &           |     |  SessionCheckpointStore,          |
|    PlaybackCommands delegates)|     |  RouteObserver)                   |
+-------+---------------+-------+     +--------+-----------------+--------+
        |               |                      v                 v
        |               |         +-------------------+ +-----------------+
        |               |         | AudioEffectManager| | StereoBalance   |
        |               |         | (Session Eq, BB,  | | AudioProcessor  |
        |               |         |  Virt, Loudness,  | | (Lock-free DSP, |
        |               |         |  Route profiles)  | |  AutoEq RBJ, VU)|
        |               |         +-------------------+ +-----------------+
        v               v
+---------------+   +-------------------------------------------+
| Preferences   |   | MusicLibraryRepository & ErrorLogRepository|
| Repository    |   | (+ MediaStoreScanner, SafImporter,        |
| (DataStore)   |   |   AudioTagWriter, WaveformIndexer, Worker,|
+---------------+   |   LibraryBackupManager, AppErrorLogger)   |
                    +---------------------+---------------------+
                                          |
                                          v
                           +-----------------------------+
                           |  SonicBloomDatabase (Room)  |
                           |  19 Entities / SonicBloomDao|
                           +-----------------------------+
```

### Business Logic vs. UI vs. Data Layer

- **UI Layer (`app/src/main/java/com/example/ui/`):**
  - Shell & wiring: `SonicBloomApp.kt`, `SonicBloomNavGraph.kt`, `SonicBloomLaunchers.kt`, `SonicBloomModalHost.kt`.
  - **Narrow State Scoping (250 ms tick isolation + Annotation decoupling):** Root shell (`SonicBloomApp`), `SonicBloomNavGraph`, and `SonicBloomModalHost` observe `playbackHeaderState` (`PlaybackHeaderState` without `positionMs`), while `miniPlayerState`, `playbackState`, `liveAudioMeter`, `currentWaveform`, `currentTrackLyrics`, `currentTrackBookmarks`, and `errorLogs`/`filteredErrorLogs` are collected only inside dedicated leaf host composables (`MiniPlayerHost`, `NowPlayingHost`, `DriveModeHost`, `QuickResumeHost`, and open modal `if` branches). `trackAnnotations` (`rating`, `moodTags`, `resumePositionMs`) is collected as a separate `StateFlow<Map<String, TrackAnnotation>>` and merged at leaf display sites so 5-second resume saves never re-emit `allTracks` or rebuild catalog projections.
  - 17 screen files (`ui/screens/`): `HomeScreen.kt` + `HomeHeroAndQuickResume.kt` + `HomeLibraryAccessCard.kt` + `HomeCatalogSections.kt`; `NowPlayingScreen.kt` + `NowPlayingHeaderBar.kt` + `NowPlayingStageContent.kt` + `NowPlayingTransportControls.kt` + `NowPlayingAuxiliarySections.kt`; `BrowseScreen.kt` + `BrowseCatalogTabs.kt` + `BrowseFoldersTab.kt` + `BrowseTwoPaneDetail.kt`; plus `TracksScreen.kt`, `PlaylistsScreen.kt`, `CollectionDetailScreen.kt`, `DriveModeScreen.kt`.
  - 32 modular component files (`ui/components/`): includes split Equalizer sheets (`StudioEffectSheets.kt`, `EqualizerCurveCanvas.kt`, `EqualizerAutoEqSection.kt`, `EqualizerControlsSection.kt`, `EqualizerDspAndRoutesSection.kt`), split Settings sheets (`StudioSettingsSheet.kt`, `StudioSettingsAudioSection.kt`, `StudioSettingsLibrarySection.kt`, `StudioSettingsActionsAndDialogs.kt`, `StudioThemePresetsCard.kt`, `StudioCustomizationCards.kt`), `NowPlayingVisualizer.kt`, `AudioSetupTourDialog.kt`, split track/studio dialogs (`TrackDetailsDialog.kt`, `PlaylistPickerDialogs.kt`, `LyricsSyncStudioSheet.kt`, `SmartPlaylistBuilderSheet.kt`), `QueueWorkspacesStrip.kt`, and `FilterRecoveryChipsRow` (`LibraryFeedbackComponents.kt`); renders `LibraryUiState`, `PlaybackHeaderState`/`MiniPlayerState`/`PlaybackUiState`, and `EqualizerState` via `collectAsStateWithLifecycle()`, firing ViewModel callbacks and receiving one-shot `UiEvent.ShowMessage` (including interactive **Undo** actions) through a root `SnackbarHost`.
- **ViewModel & Pure Domain Logic (`ui/viewmodel/` & `ui/util/`):**
  - `SonicBloomViewModel.kt` delegates playlist/tag/annotation/file-writeback/workspace/library mutations (with Undo snapshots for batch edits, duplicate hides, playlist/smart-mix/EQ-preset deletes, and stale SAF pruning) to `LibraryCatalogDelegate.kt` (backed by `LibraryPlaylistsDelegate.kt`, `LibraryTagsDelegate.kt`, and `LibraryLyricsAndReplayGainDelegate.kt`), queue/playback commands to `PlaybackCommandsDelegate.kt`, EQ/AutoEq route & Bluetooth device binding persistence to `EqualizerPreferencesDelegate.kt`, theme/customization presets & SAF `.json` export/import to `ThemePresetDelegate.kt`, and diagnostics triage to `ErrorLogDiagnosticsDelegate.kt`. It combines Room flows, DataStore preferences, and debounced (`180 ms`) search/filter/sort `MutableStateFlow`s via `LibraryUiStateComputer.kt` (`LibraryProjectionCache`).
  - `ui/viewmodel/SonicBloomViewModel.kt` exposes `trackAnnotations`, `queueSnapshots`, `pendingTagWriteBatch`, `dynamicColors` (`Dispatchers.IO`), `currentWaveform`, `currentTrackLyrics`, `currentTrackBookmarks`, `globalSearchResults`, and `duplicateGroups`, and schedules WorkManager `WaveformPreIndexWorker` alongside thermal/battery-aware idle background pre-indexing (`isBackgroundIndexingConstrained()`).
  - `ui/util/` houses 22 pure-Kotlin helpers/codecs (`ArtworkColorExtractor.kt`, `AudioTagInspector.kt`, `AudioTagWriter.kt`, `AutoEqParser.kt`, `DuplicateTrackFinder.kt`, `ErrorDiagnosticsEngine.kt`, `FolderTreeBuilder.kt`, `Formatters.kt`, `LibraryBackupCodec.kt`, `ListeningAnalytics.kt`, `LyricsParser.kt`, `LyricsSyncCodec.kt`, `M3uPlaylistCodec.kt`, `Mp4TagWriter.kt`, `OggTagWriter.kt`, `RadioMixGenerator.kt`, `ReplayGainScanner.kt`, `SidecarLrcWriter.kt`, `SmartPlaylistEvaluator.kt`, `ThemePresetCodec.kt`, `WaveformExtractor.kt`, `WavTagWriter.kt`).
- **Playback & DSP Layer (`app/src/main/java/com/example/playback/`):**
  - `SonicBloomPlaybackService.kt`: Exported `MediaLibraryService` (`foregroundServiceType="mediaPlayback"`, declared for `MediaLibraryService`, `MediaSessionService`, `MediaBrowserService`, and `MEDIA_PLAY_FROM_SEARCH`) delegating library callbacks to `PlaybackServiceLibraryCallbacks.kt` and widget updates to `PlaybackServiceWidgetController.kt`, with memoized recursive `SonicBloomMediaLibraryTree.kt` browse/voice-search resolution, `onGetSession` caller validation (`isTrustedMediaController` / `isTrustedControllerCaller` allowing Android Auto / Car Media / Wear OS & self package), `CrossfadeSafeForwardingPlayer`, `CrossfadeEngine` (equal-power fade curves, overlap progress emissions, + hardware AudioFX suspend/resume across decks), `ShakeSkipDetector`, `AudioDeviceCallback` route + Bluetooth product-name detection, Bluetooth connect auto-play, soft resume fade-in, custom media notification buttons (`Favorite`, `Repeat`), and AppWidget intent actions.
  - `PlaybackController.kt`: Binds via `MediaController` (`SessionToken`), delegates route/session sync/state mapping to `PlaybackRouteDelegate.kt`, `PlaybackSessionSyncDelegate.kt`, and `PlaybackStateMapper.kt`, coordinates `QueueCoordinator` (queue/pins/history/undo snapshots), `SleepTimerCoordinator`, `AbLoopCoordinator`, `RouteObserver`, and `SessionCheckpointStore` (debounced + immediate Room/DataStore checkpoints off the main thread), while publishing split `state`, `miniPlayerState`, and `headerState` `StateFlow`s.
  - `StereoBalanceAudioProcessor.kt`: Extends Media3 `BaseAudioProcessor` (`@OptIn(UnstableApi::class)`) for `ENCODING_PCM_16BIT` and `ENCODING_PCM_FLOAT` streams with lock-free `AtomicReference<DspConfigSnapshot>` swap (zero mutexes on the audio thread), up to 24 parametric RBJ biquad filters (`PEAKING` / `LOW_SHELF` / `HIGH_SHELF`) + AutoEq preamp, 10-band studio peaking biquads, preamp, stereo balance, mid/side stereo width (`0.0f..2.0f`), mono downmix, `tanh` headroom limiting, and a `TeeAudioProcessor.AudioBufferSink` (`AudioMeterTapSink`) publishing stereo VU + 16-band Goertzel metering only after DSP gains are applied (`isMeterPublisher` / `externalMeterTapActive`).
  - `AudioEffectManager.kt`: Binds Android `Equalizer`, `BassBoost`, `Virtualizer`, and `LoudnessEnhancer` to ExoPlayer's `audioSessionId`, syncs DSP/AutoEq/output-route **and per-Bluetooth-device** profiles (exact BT label > route > global fallback), and guards `suspendHardwareEffectsForCrossfade()` / `resumeHardwareEffectsAfterCrossfade(audioSessionId)` against mid-crossfade session switches and HAL exceptions.
- **Data & Diagnostics Layer (`data/` & `diagnostics/`):**
  - `MusicLibraryRepository.kt`: Exposes decoupled `trackAnnotations` (`SharingStarted.WhileSubscribed(0L)` + closed-DB safety guard) + `smartRuleAnnotationsFlow` (`resumePositionMs`/`updatedAt` stripped + `distinctUntilChanged()`), `queueSnapshots`, `bluetoothEqBindings`, Undo helpers (`restoreMetadataOverrides`, `restoreImportedTracks`, `restoreCustomEqPreset`, `restoreCustomSmartPlaylist`), and delegates to `LibraryMetadataStore.kt`, `LibraryEqAndSessionStore.kt`, `MediaStoreScanner.kt` (Android `MediaStore` scan + custom folder filtering + companion `.lrc` auto-scan via `LyricsParser.sidecarLrcKey`), `SafImporter.kt` (SAF file/folder tree import + sibling `.lrc` auto-indexing, stale imported track pruning with Undo snapshot, `SecurityException` isolation, custom artwork disk cache), `AudioTagWriter.kt` + `Mp4TagWriter.kt` + `OggTagWriter.kt` + `WavTagWriter.kt` (ID3v2.4 `TIT2`/`TPE1`/`TALB`/`TCON`/`TYER`/`USLT`/`APIC`, FLAC Vorbis Comment + `METADATA_BLOCK_PICTURE`, M4A/MP4 `ilst` + `covr` + `stco`/`co64` offset adjustment, OGG Vorbis/Opus CRC-32 + Base64 `METADATA_BLOCK_PICTURE`, and WAV `LIST/INFO` + `id3 ` `APIC` binary writeback via `MediaStore.createWriteRequest` or writable SAF descriptors), `SidecarLrcWriter.kt` (exporting `<stem>.lrc` back into persisted writable SAF trees, including automatic sync on save), `ReplayGainScanner.kt`, `WaveformIndexer.kt`, `WaveformPreIndexWorker.kt`, and `LibraryBackupManager.kt`, plus Room tables (`queue_snapshots`, `autoeq_profiles`, `bluetooth_device_eq_bindings`, overrides, annotations, lyrics, queue entries).
  - `PreferencesRepository.kt`: Manages DataStore preferences (`sonicbloom_prefs`, **64 settings** in `PlayerPreferences`, including all Studio Customizations, `customThemePresets`, `selectedAutoEqProfileName`, `autoSyncSidecarLrc`, `btAutoSwitchToastEnabled`, `audioSetupTourCompleted`, and `ambientGlowIntensity`) and legacy session fallback.
  - `AppErrorLogger.kt` + `ErrorLogRepository.kt` + `ErrorDiagnosticsEngine.kt`: Privacy-redacting uncaught crash & non-fatal error capture (`error_logs`, max 500 entries / 30 days) with 15-step breadcrumbs, `PrivacyRedactor.coarsenDeviceModel` (manufacturer + family/SDK without exact build fingerprints), `cleanupSharedLogsCache()` pruning stale `cacheDir/shared_logs/` files, and likely-cause classification.

### Entry Points

1. `SonicBloomApplication` (`app/src/main/java/com/example/SonicBloomApplication.kt`): Builds `AppContainer`, implements Coil `ImageLoaderFactory` (`18%` memory cache cap, `48 MB` `coil_image_cache` disk cache), installs `AppErrorLogger`, and cleans up stale `shared_logs` on startup.
2. `MainActivity` (`app/src/main/java/com/example/MainActivity.kt`): Edge-to-edge host (`SonicBloomTheme` forwarding AMOLED/high-contrast/font/text-scale + `SonicBloomApp`), handles `Intent.ACTION_VIEW` (`audio/*`), `MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH` voice search intents (`extractVoiceSearchQuery`), dynamic launcher shortcuts (`SHORTCUT_PLAY_FAVORITES`, `SHORTCUT_SHUFFLE_ALL`, `SHORTCUT_DRIVE_MODE`), and `ShortcutManagerCompat.reportShortcutUsed`.
3. `SonicBloomPlaybackService` (`app/src/main/java/com/example/playback/SonicBloomPlaybackService.kt`): Exported `MediaLibraryService` with `SonicBloomMediaLibraryTree` Android Auto/Wear OS browse & voice search, trusted caller validation in `onGetSession`, background audio, notification actions, and widget actions (`ACTION_WIDGET_PLAY_PAUSE`, `ACTION_WIDGET_NEXT`, `ACTION_WIDGET_PREVIOUS`).
4. `SonicBloomWidgetProvider` (`app/src/main/java/com/example/widget/SonicBloomWidgetProvider.kt`): Size-responsive home-screen `AppWidgetProvider` (`COMPACT`, `STANDARD`, `EXPANDED`) with `WidgetRenderSignature` cache, `partiallyUpdateAppWidget` for tick/button-only updates, and tier-appropriate artwork downscaling (`96`/`128`/`192` px).
5. `SonicBloomTileService` (`app/src/main/java/com/example/playback/SonicBloomTileService.kt`): Android Quick Settings `TileService`.

---

## 4. Features (Current)

| # | Feature | Primary Files | Status |
| :--- | :--- | :--- | :--- |
| 4.1 | MediaStore Scanning, SAF Import, Stale Pruning, Sidecar .lrc & Recovery Chips | `MusicLibraryRepository.kt`, `MediaStoreScanner.kt`, `SafImporter.kt`, `LibraryFeedbackComponents.kt` | ✅ Working |
| 4.2 | Dual-Player Media3 Playback, Crossfade & Zero-Gap Album Mode | `SonicBloomPlaybackService.kt`, `PlaybackController.kt`, `NowPlayingScreen.kt` | ✅ Working |
| 4.3 | 10-Band Biquad DSP, Interactive Curve, AutoEq Route/BT Bindings & Hardware AudioFX | `StereoBalanceAudioProcessor.kt`, `AutoEqParser.kt`, `AudioEffectManager.kt`, `StudioEffectSheets.kt`, `EqualizerAutoEqSection.kt` | ✅ Working |
| 4.4 | Real PCM Waveform Extraction, In-App ReplayGain Scanner & Normalization | `WaveformExtractor.kt`, `ReplayGainScanner.kt`, `AudioTagInspector.kt`, `NowPlayingPanels.kt` | ✅ Working |
| 4.5 | Named Queue Workspaces, Pinning, Staging, Undo Snackbars, History & Radio | `PlaybackController.kt`, `QueueBottomSheet.kt`, `QueueWorkspacesStrip.kt`, `SonicBloomViewModel.kt` | ✅ Working |
| 4.6 | Long-Track Auto-Resume & Timestamp Bookmarks | `PlaybackController.kt`, `V6ToolSheets.kt`, `NowPlayingScreen.kt` | ✅ Working |
| 4.7 | A–B Section Loop & Sleep Timer (Countdown + Fade-Out + Auto-Bookmark) | `PlaybackController.kt`, `SleepAndSpeedDialogs.kt` | ✅ Working |
| 4.8 | Embedded/Sidecar .lrc Lyrics Viewer, Auto-Sync Export & Tap-to-Sync Studio | `LyricsParser.kt`, `LyricsSyncCodec.kt`, `SidecarLrcWriter.kt`, `AudioTagWriter.kt`, `LyricsSyncStudioSheet.kt` | ✅ Working |
| 4.9 | Multi-Tab Catalog Browser (Albums, Artists, Folder Tree, Genres) | `BrowseScreen.kt`, `BrowseCatalogTabs.kt`, `BrowseFoldersTab.kt`, `CollectionDetailScreen.kt`, `FolderTreeBuilder.kt` | ✅ Working |
| 4.10 | Custom Playlists (Undo Delete/Remove), Smart Mixes, Custom Rules & M3U | `PlaylistsScreen.kt`, `SmartPlaylistEvaluator.kt`, `M3uPlaylistCodec.kt`, `SmartPlaylistBuilderSheet.kt` | ✅ Working |
| 4.11 | Room-First Overrides + MP3/FLAC/M4A/OGG/Opus/WAV Tag/Art Writeback & Duplicates | `TrackActionSheets.kt`, `AudioTagWriter.kt`, `Mp4TagWriter.kt`, `OggTagWriter.kt`, `WavTagWriter.kt`, `DuplicateTrackFinder.kt` | ✅ Working |
| 4.12 | Global Search, Listening Insights (Heatmap/Streaks) & JSON Backup | `GlobalSearchSheet.kt`, `ListeningInsightsSheet.kt`, `ListeningAnalytics.kt`, `LibraryBackupCodec.kt` | ✅ Working |
| 4.13 | Ambient Glow, Gestural MiniPlayer/NowPlaying, Drive Mode, Recursive Auto Tree, Widget | `HomeHeroAndQuickResume.kt`, `SonicBloomMediaLibraryTree.kt`, `MiniPlayerBar.kt`, `DriveModeScreen.kt`, `SonicBloomWidgetProvider.kt` | ✅ Working |
| 4.14 | Offline Error Log & Crash Diagnostics | `AppErrorLogger.kt`, `ErrorDiagnosticsEngine.kt`, `ErrorLogRepository.kt`, `ErrorLogSheet.kt` | ✅ Working |
| 4.15 | Studio Customizations & One-Tap Theme Presets (Export/Import JSON) | `StudioCustomizationModels.kt`, `ThemePresetCodec.kt`, `ThemePresetDelegate.kt`, `StudioThemePresetsCard.kt`, `StudioCustomizationCards.kt`, `NowPlayingVisualizer.kt` | ✅ Working |

### 4.1 MediaStore Scanning, SAF Import, Stale Pruning, Sidecar .lrc Scan & Empty-State Recovery
- **Summary:** Discovers local audio files via `MediaStore` and imports standalone audio files or entire SAF directory trees (`OpenDocumentTree`), plus external `ACTION_VIEW` intents, automatically matching companion `.lrc` sidecar files without overwriting user edits, safely pruning vanished/revoked SAF entries on rescan with one-tap **Undo**, and surfacing filter recovery chips when filters hide tracks.
- **User Behavior:** Grant `READ_MEDIA_AUDIO` (API 33+) or `READ_EXTERNAL_STORAGE` (API ≤ 32), rescan library (which prunes confirmed missing/revoked SAF imports and offers **Undo** via snackbar), import individual/multiple files (`OpenMultipleDocuments`) or whole folders (`importAudioFolderTree` via `OpenDocumentTree` with recursive folder traversal), filter out tracks shorter than `minTrackDurationSec`, exclude folders from scans, and tap `empty_state_reset_duration_chip` / `empty_state_restore_folders_chip` (`FilterRecoveryChipsRow`) directly inside empty states on `Home`, `Tracks`, or `Browse` to restore hidden music. Matching `<basename>.lrc` files discovered alongside audio files during `MediaStore` or SAF imports auto-populate `track_lyrics` without overwriting manual user edits (`insertLyricsIfMissing`).
- **Files Involved:** `MusicLibraryRepository.kt`, `MediaStoreScanner.kt`, `SafImporter.kt`, `LyricsParser.kt`, `LibraryFeedbackComponents.kt` (`FilterRecoveryChipsRow`), `SonicBloomLaunchers.kt`, `HomeLibraryAccessCard.kt`, `TracksScreen.kt`, `BrowseScreen.kt`, `StudioSettingsSheet.kt`.
- **Data / APIs:** `ContentResolver` (`MediaStore.Audio.Media.EXTERNAL_CONTENT_URI`, `MediaStore.Audio.Albums`, `MediaStore.Files` for sidecar `.lrc`), `takePersistableUriPermission`, `DocumentFile` / tree URI queries, `MediaMetadataRetriever`, `ImportedTrackEntity`, `TrackLyricsEntity`.
- **Edge Cases & Limitations:** `ACTION_VIEW` intents targeting non-persistable third-party `content://` URIs cannot persist across restarts (`SafImporter` isolates `SecurityException` checks, counts `nonPersistableCount`, and notifies the user with a snackbar); SAF folder imports index children up to safety bounds (`MAX_TREE_IMPORT_FILES`); `insertLyricsIfMissing` skips tracks that already have user-edited `track_lyrics`; stale SAF pruning only deletes permanently missing or revoked rows (never on transient provider errors).
- **Status:** ✅ Working

### 4.2 Dual-Player Media3 Playback, Crossfade & Zero-Gap Album Mode
- **Summary:** Background Media3 playback with MediaSession notification controls, equal-power dual-player crossfade, same-album gapless transitions, and soft resume fade-in.
- **User Behavior:** Play/pause, skip next/previous, scrub timeline or waveform, cycle Repeat (`OFF`, `ALL`, `ONE`), toggle Shuffle, configure 1–12 s crossfade, bypass crossfade between consecutive tracks of the same album (`zeroGapAlbumMode`), apply 350 ms volume ramp on resume (`softResumeFadeIn`), tune speed (`0.5x–2.0x`), pitch (`0.5x–2.0x`), skip-silence, or shake device to skip (`shakeToSkipEnabled`).
- **Files Involved:** `SonicBloomPlaybackService.kt`, `CrossfadeEngine.kt`, `CrossfadeSafeForwardingPlayer.kt`, `ShakeSkipDetector.kt`, `PlaybackController.kt`, `NowPlayingScreen.kt`, `SleepAndSpeedDialogs.kt` (`PlaybackSpeedDialog`).
- **Data / APIs:** Media3 `ExoPlayer`, `MediaSession`, `ForwardingPlayer`, `PlaybackParameters`, `SensorManager.TYPE_ACCELEROMETER`, `PlayerPreferences`.
- **Edge Cases & Limitations:** `shouldSkipCrossfadeForAlbum` excludes `"Single / Unknown Album"` so unrelated singles still crossfade; `CrossfadeSafeForwardingPlayer` commits incoming deck on `SEEK_NEXT` or cleanly cancels active fades on pause/stop/seek/speed edits; hardware `Equalizer`/`BassBoost`/`Virtualizer` effects suspend cleanly during crossfades and re-attach to the winning `audioSessionId` afterward while both `StereoBalanceAudioProcessor` instances stay active.
- **Status:** ✅ Working

### 4.3 Real-Time 10-Band Biquad DSP, Interactive Curve, AutoEq Route/Bluetooth Bindings & Hardware AudioFX
- **Summary:** Dual-layer audio processing combining a lock-free parametric RBJ + 10-band biquad DSP engine with Android `audiofx` session effects, an interactive draggable frequency curve, EqualizerAPO `AutoEq` headphone calibration profiles, and per-output-route plus per-Bluetooth-device automatic bindings.
- **User Behavior:** Toggle global EQ, select 6 built-in presets (`Flat`, `Bass Boost`, `Acoustic`, `Electronic`, `Vocal`, `Late Night`) or save/delete custom presets, import EqualizerAPO `ParametricEQ .txt` headphone/IEM curves (`eq_import_autoeq_button` via `OpenDocument`), toggle/delete saved `AutoEq` chips (`eq_autoeq_chip_<name>`), bind any profile to the active output route (`eq_bind_route_chip`) or connected Bluetooth device (`eq_bind_bt_chip`), manage/remove saved headset bindings (`eq_bt_bindings_card` / `eq_bt_binding_remove_<key>`), drag nodes directly along the logarithmic `EqualizerCurvePreview` canvas (`eq_frequency_curve`) to tune the 10-band studio DSP (`31 Hz–16 kHz`) alongside vertical sliders with haptic zero-crossing detents and tap-to-reset dB pills, and set Preamp (`-12..+12 dB`), Stereo Balance (`L/R`), Stereo Width (`0.0x–2.0x`), and Mono Downmix. Auto-switching resolves **exact Bluetooth device binding → route binding → global fallback** via `AudioDeviceInfo.productName` (zero `BLUETOOTH_CONNECT` permission).
- **Files Involved:** `StereoBalanceAudioProcessor.kt`, `AutoEqParser.kt`, `AudioEffectManager.kt`, `StudioEffectSheets.kt` (`EqualizerBottomSheet`), `EqualizerCurveCanvas.kt`, `EqualizerAutoEqSection.kt`, `EqualizerControlsSection.kt`, `EqualizerDspAndRoutesSection.kt`, `EqualizerPreferencesDelegate.kt`, `PlaybackController.kt`, `Entities.kt` (`CustomEqPresetEntity`, `DeviceEqProfileEntity`, `BluetoothDeviceEqBindingEntity`, `AutoEqProfileEntity`).
- **Data / APIs:** Media3 `BaseAudioProcessor`, `TeeAudioProcessor` (`AudioMeterTapSink`), `AtomicReference<DspConfigSnapshot>`, RBJ Audio EQ Cookbook coefficients (`PEAKING`, `LOW_SHELF`, `HIGH_SHELF`, capped at 24 filters + AutoEq preamp), `android.media.audiofx.{Equalizer, BassBoost, Virtualizer, LoudnessEnhancer}`, `AudioManager.registerAudioDeviceCallback`.
- **Edge Cases & Limitations:** `StereoBalanceAudioProcessor` processes `ENCODING_PCM_16BIT` and `ENCODING_PCM_FLOAT`; other encodings pass through untouched. `AutoEqParser` supports `Preamp` and `ON` `PK`/`PEQ`/`LS`/`LSC`/`HS`/`HSC` filters with `.` or `,` decimal separators (up to 24 filters); hardware `Equalizer`/`Virtualizer` availability depends on device/emulator audio HAL (`AudioEffectManager` guards mid-crossfade session switches and catches HAL failures cleanly).
- **Status:** ✅ Working

### 4.4 Real PCM Waveform Extraction, ReplayGain (Track & Album) & Normalization
- **Summary:** Decodes local audio via `MediaCodec` into 56-bucket RMS waveforms, parses track & album ReplayGain/R128 tags, schedules charging-constrained WorkManager pre-indexing, and drives `LoudnessEnhancer`.
- **User Behavior:** Interactive `WaveformScrubber` on `NowPlayingScreen` with drag-scrub haptic detents, `volumeNormalizationEnabled` toggle, **ReplayGain Album Mode** toggle (`replayGainAlbumMode`) for shared album loudness, and WorkManager + thermal/battery-aware background waveform pre-indexing (`WaveformPreIndexWorker`, `isPreIndexingWaveforms`).
- **Files Involved:** `WaveformExtractor.kt`, `WaveformIndexer.kt`, `WaveformPreIndexWorker.kt`, `AudioTagInspector.kt`, `MusicLibraryRepository.kt`, `SonicBloomViewModel.kt`, `StudioSettingsSheet.kt`, `NowPlayingPanels.kt`.
- **Data / APIs:** `MediaExtractor`, `MediaCodec`, `WorkManager` (`RequiresCharging`, `RequiresBatteryNotLow`), `WaveformPeakEntity` cache (`fileSignature` invalidates stale peaks), `AudioTagInspector.extractReplayGainSummaryFromBytes`, `WaveformExtractor.resolveAlbumOrTrackGainDb`.
- **Edge Cases & Limitations:** Falls back to deterministic hash-seeded `WaveformExtractor.fallbackAmplitudes` if `MediaCodec` cannot decode a file or in Robolectric JVM tests; `AudioTagInspector` scans up to 256 KB header bytes for ID3v2 `TXXX` (`REPLAYGAIN_TRACK_GAIN` / `REPLAYGAIN_ALBUM_GAIN` / `RVA2_*`) and Vorbis/Opus (`REPLAYGAIN_*` / `R128_*`).
- **Status:** ✅ Working

### 4.5 Named Queue Workspaces, Pinning, Staging, Undo Snackbars, History & Infinite Radio
- **Summary:** Interactive play queue with drag-to-reorder, named saveable queue workspaces (`QueueWorkspacesStrip`), track pinning, quick staging actions, one-tap Undo snackbars on queue removals/clears, session history, and infinite radio auto-mix.
- **User Behavior:** Reorder queue items via drag handles (with reorder haptic ticks), save the active queue + pinned IDs + current index as a named workspace snapshot (`queue_save_workspace_button`), one-tap restore (`queue_workspace_chip_<id>`) or delete workspaces with **Undo** (`queue_workspace_delete_<id>`), pin/unpin tracks (`Pinned` badge), trigger row actions (`Play next`, `Move to end`, `Move up`, `Move down`), clear only unpinned non-current tracks (`Unpinned`), clear all or remove items with **Undo** snackbars (`restoreQueueSnapshot` / non-glitching `reinsertQueueTrack` for non-current items), save queue as a playlist, replay `queueHistory`, or toggle `infiniteRadioEnabled`.
- **Files Involved:** `PlaybackController.kt`, `QueueCoordinator.kt`, `SessionCheckpointStore.kt`, `QueueBottomSheet.kt`, `QueueWorkspacesStrip.kt`, `SonicBloomViewModel.kt`, `RadioMixGenerator.kt`, `Entities.kt` (`QueueSnapshotEntity`).
- **Data / APIs:** Media3 `MediaController` timeline, `QueueCoordinator.pinnedTrackIds`, Room `queue_entries` (`SessionQueueEntryEntity` via `saveSessionQueue`/`getSessionQueueSnapshot`, with legacy DataStore fallback), Room `queue_snapshots` (`QueueSnapshotEntity`), plus `PreferencesRepository` index/position snapshot.
- **Edge Cases & Limitations:** Clearing/removing the *currently active* track uses full `restoreQueueSnapshot` on Undo (which restarts/seeks that item), whereas removing any non-playing track uses `reinsertQueueTrack` without interrupting current playback; restoring a workspace skips track IDs that no longer exist in the library.
- **Status:** ✅ Working

### 4.6 Long-Track Auto-Resume & Bookmarks
- **Summary:** Saves playback progress on tracks ≥ 15 minutes and supports named timestamp bookmarks on any track.
- **User Behavior:** Tracks ≥ `900_000L` ms (`LONG_FORM_RESUME_THRESHOLD_MS`) persist `resumePositionMs` in `track_annotations` and display an inline resume prompt (`Start Over` / dismiss) on restart; users can add, jump to, and delete labeled bookmarks via `TrackBookmarksSheet`.
- **Files Involved:** `PlaybackController.kt`, `SonicBloomViewModel.kt`, `NowPlayingScreen.kt`, `V6ToolSheets.kt`, `Entities.kt` (`TrackAnnotationEntity`, `TrackBookmarkEntity`).
- **Data / APIs:** Room `SonicBloomDao` (`updateResumePosition`, `observeBookmarksForTrack`).
- **Edge Cases & Limitations:** `resumePositionMs` resets to `0L` upon normal track completion or tapping `Start Over`.
- **Status:** ✅ Working

### 4.7 A–B Section Loop & Sleep Timer
- **Summary:** Two-tap A–B segment looping and countdown/end-of-track sleep timer with optional 15s fade-out and auto-bookmarking.
- **User Behavior:** Tap A–B loop pill on `NowPlayingScreen` to mark `A`, tap again to mark `B`, tap a third time to clear; set Sleep Timer (`15`, `30`, `45`, `60`, `90 min`, or `End of current track`) with fade-out and auto-bookmark toggles.
- **Files Involved:** `PlaybackController.kt` (`AbLoopCoordinator`), `SleepTimerCoordinator.kt`, `NowPlayingScreen.kt`, `SleepAndSpeedDialogs.kt` (`SleepTimerDialog`).
- **Data / APIs:** `PlaybackUiState.loopStartMs`/`loopEndMs`/`sleepTimer`, `PreferencesRepository` (`sleepTimerFadeOut`, `sleepTimerAutoBookmark`).
- **Edge Cases & Limitations:** Minimum loop span enforced (`AbLoopCoordinator.MIN_SPAN_MS = 500L`); fade-out pauses cleanly and resets volume to `1.0f`.
- **Status:** ✅ Working

### 4.8 Lyrics Viewer, Sidecar .lrc Export, Multi-Format Writeback & Tap-to-Sync LRC Studio
- **Summary:** Reads embedded ID3/Vorbis/MP4 lyrics or sidecar/imported `.lrc` files, provides synced auto-scrolling lyrics with timing offset nudge, offers a Tap-to-Sync LRC studio with sidecar `.lrc` export back to persisted SAF folders, and optionally embeds edited lyrics into `.mp3`, `.flac`, `.m4a`/`.mp4`, `.ogg`, and `.opus` files.
- **User Behavior:** Toggle Lyrics stage or tablet side pane, tap any synced line to seek, rely on automatic sibling `.lrc` detection during library scans, import `.lrc`/`.txt`, nudge timing (`±250 ms`, `-30s..+30s`), launch `LyricsSyncStudioSheet` to edit text, stamp timestamps per line (`Stamp Next Line`) with local undo, save to Room, export standalone `.lrc`, tap **Save sidecar `.lrc`** (`SidecarLrcWriter`, prompting a one-time folder picker if no writable tree covers the track), or optionally toggle file writeback.
- **Files Involved:** `LyricsParser.kt`, `LyricsSyncCodec.kt`, `SidecarLrcWriter.kt`, `AudioTagWriter.kt`, `Mp4TagWriter.kt`, `OggTagWriter.kt`, `NowPlayingPanels.kt`, `V7StudioSheets.kt` (`LyricsSyncStudioSheet`), `MusicLibraryRepository.kt`, `SonicBloomLaunchers.kt`.
- **Data / APIs:** Room `TrackLyricsEntity` (`insertLyricsIfMissing` / `upsertLyrics`), SAF `OpenDocument` / `CreateDocument("text/plain")` / persisted `OpenDocumentTree` writes, `AudioTagWriter.writeTagsToUri` (`USLT` / `LYRICS` / `©lyr`), `MediaStore.createWriteRequest`.
- **Edge Cases & Limitations:** Sidecar `.lrc` auto-scan never overwrites existing user-edited entries in `track_lyrics`; binary lyrics embedding supports `.mp3`, `.flac`, `.m4a`/`.mp4`, `.ogg`, and `.opus` containers (`.wav` stores lyrics in Room only).
- **Status:** ✅ Working

### 4.9 Library Browsing (Albums, Artists, Hierarchical Folders, Genres) & Detail Views
- **Summary:** Multi-tab catalog browser supporting wide-screen list–detail split panes, subfolder breadcrumbs, scrollable empty-state recovery chips, and batch operations.
- **User Behavior:** Browse `Albums`, `Artists`, `Folders` (recursive directory tree via `FolderTreeBuilder` with breadcrumb trail), and `Genres`; filter catalog; use one-tap `FilterRecoveryChipsRow` pills when duration or excluded-folder rules hide items; open `CollectionDetailScreen` for disc/track badge sorting, Play/Shuffle, `.m3u` export, drag-reorder, and multi-select batch bar.
- **Files Involved:** `BrowseScreen.kt`, `CollectionDetailScreen.kt`, `FolderTreeBuilder.kt`, `LibraryFeedbackComponents.kt`, `SonicBloomRoutes.kt`.
- **Data / APIs:** `LibraryUiState`, `FolderTreeNode`, `AlbumSummary`, `ArtistSummary`, `GenreSummary`.
- **Edge Cases & Limitations:** Directory tree falls back to `folderName` on older Android devices without `MediaStore.Audio.Media.RELATIVE_PATH`.
- **Status:** ✅ Working

### 4.10 Playlists, Smart Mixes, Custom Smart Rule Builder & M3U Codec
- **Summary:** Curated custom playlists (with Undo snackbars on delete/remove/batch-remove), 5 built-in Smart Mixes, a visual AND/OR rule-based Smart Mix Builder, and `.m3u` import/export.
- **User Behavior:** Create/rename/delete playlists, drag-reorder tracks, swipe/remove with Undo snackbar, browse 5 built-in Smart Mixes (`LIKED`, `MOST_PLAYED`, `RECENTLY_ADDED`, `LOSSLESS_VAULT`, `UNPLAYED_GEMS`), create/edit custom rule mixes (`SmartPlaylistBuilderSheet` supporting 13 `SmartRuleField` rules), and import/export `.m3u`.
- **Files Involved:** `PlaylistsScreen.kt`, `CollectionDetailScreen.kt`, `V7StudioSheets.kt`, `SmartPlaylistEvaluator.kt`, `M3uPlaylistCodec.kt`, `SonicBloomViewModel.kt`.
- **Data / APIs:** Room `PlaylistEntity`, `PlaylistTrackCrossRef`, `CustomSmartPlaylistEntity`; SAF `.m3u` launchers.
- **Edge Cases & Limitations:** `.m3u` import matches against already-scanned library tracks by URI/filename/title and reports unmatched lines.
- **Status:** ✅ Working

### 4.11 Room-First Overrides, Multi-Format Tag/Art Writeback, Undo, Ratings, Moods & Duplicate Finder
- **Summary:** Immediate Room-first tag & artwork overrides with optional `MediaStore.createWriteRequest` writeback (including binary cover art) to `.mp3`, `.flac`, `.m4a`/`.mp4`, `.ogg`, and `.opus` files, **Undo** on batch tag edits and duplicate folder hides, 1–5 star ratings, mood tags, and duplicate audio cleanup.
- **User Behavior:** Edit single/batch tags (Title, Artist, Album, Genre, Year) saved immediately in Room with one-tap **Undo** snackbar on batch edits, optionally toggle **Write to audio file** (`edit_tag_write_to_file_switch`) and **Embed custom cover art** (`AudioTagWriter` / `Mp4TagWriter` / `OggTagWriter`, prompting `MediaStore.createWriteRequest` on API 30+ tracks when consent is required), rate tracks 1–5 stars, attach/remove mood chips, assign custom cover art via `PickVisualMedia`, and scan duplicates (`DuplicateTracksSheet`) with codec/bitrate/sample-rate comparison, reclaimable MB summary, `"Select Lower-Quality"`, **Undoable** batch folder hiding, and confirmed deletion (`MediaStore.createDeleteRequest` on API 30+ and Room cleanup for SAF-imported copies).
- **Files Involved:** `TrackActionSheets.kt`, `AudioTagWriter.kt`, `Mp4TagWriter.kt`, `OggTagWriter.kt`, `V6ToolSheets.kt`, `DuplicateTrackFinder.kt`, `MusicLibraryRepository.kt`, `SonicBloomLaunchers.kt`, `ArtworkColorExtractor.kt`.
- **Data / APIs:** Room `TrackMetadataOverrideEntity`, `TrackAnnotationEntity`; `AudioTagWriter` (ID3v2.4 + `APIC`, FLAC Vorbis Comment + `METADATA_BLOCK_PICTURE`, ISO-BMFF M4A/MP4 `ilst` + `covr` + `stco`/`co64` offset adjustment, OGG Vorbis/Opus `OggS` CRC-32 + Base64 `METADATA_BLOCK_PICTURE` via `android.util.Base64`), `MediaStore.createWriteRequest` / `MediaStore.createDeleteRequest`; internal files (`filesDir/custom_art/`).
- **Edge Cases & Limitations:** File writeback supports `.mp3`, `.flac`, `.m4a`/`.mp4`, `.ogg`, and `.opus`; `.wav` remains non-destructive Room overrides only. Undo on batch tag edits reverts Room overrides atomically (on-disk bytes already rewritten remain until overwritten), and batch writeback returns partial per-file counts (`BatchFileWriteSummary`).
- **Status:** ✅ Working

### 4.12 Global Search, Listening Insights & JSON Backup/Restore
- **Summary:** Unified cross-catalog search, listening activity heatmap/streaks dashboard, and full JSON metadata backup/restore.
- **User Behavior:** Search tracks/albums/artists/genres/playlists with recent query history chips; view plays, listening hours, 7-day bar chart, 12-week heatmap, current/longest day streaks, top tracks/artists, and codec share; export/restore `sonicbloom_backup.json`.
- **Files Involved:** `GlobalSearchSheet.kt`, `ListeningInsightsSheet.kt`, `ListeningAnalytics.kt`, `LibraryBackupCodec.kt`, `LibraryBackupManager.kt`, `MusicLibraryRepository.kt`.
- **Data / APIs:** `kotlinx.serialization.json.Json`, Room `DailyListeningStatEntity`, SAF JSON launchers.
- **Edge Cases & Limitations:** `SonicBloomBackupV1` preserves metadata/playlists/EQ/annotations/stats referenced by track ID rather than raw audio files.
- **Status:** ✅ Working

### 4.13 Visual Studio Polish, Ambient Glow, Gestural Controls, Drive Mode, Android Auto Tree, Widget & QS Tile
- **Summary:** Nocturnal Studio raster artwork, dynamic Home album-art radial ambient glow, gestural MiniPlayer & Now Playing stage (`Cover` / `Vinyl` / `Spectrum`), Drive Mode, Android Auto/Wear OS `MediaLibraryService` browse/search tree, multi-tier AppWidgets, Quick Settings tile, and dynamic shortcuts.
- **User Behavior:** Switch Theme (`SYSTEM`, `LIGHT`, `DARK`), toggle Material You or 6 Studio Accent Presets, reorder/hide Home sections, see `QuickResumeCard` softly tinted by the active track's radial `dynamicColors.accentColor` ambient glow, scrub or swipe `MiniPlayerBar` (swipe horizontally to skip, swipe up to open Now Playing, scrub bar with haptic detents), drag down Now Playing header/stage to dismiss, swipe Now Playing stage left/right to skip tracks, inspect compact landscape (`np_compact_landscape`) or tablet two-pane (`np_tablet_two_pane`) views, browse Favorites/Albums/Artists/**recursive nested Folders**/Playlists/Smart Mixes/Queue Workspaces & voice search from Android Auto / Wear OS, launch `DriveModeScreen`, control playback from size-responsive widgets or QS Tile.
- **Files Involved:** `Theme.kt`, `HomeScreen.kt`, `HomeHeroAndQuickResume.kt`, `HomeLibraryAccessCard.kt`, `HomeCatalogSections.kt`, `NowPlayingScreen.kt`, `NowPlayingHeaderBar.kt`, `NowPlayingStageContent.kt`, `NowPlayingTransportControls.kt`, `NowPlayingAuxiliarySections.kt`, `NowPlayingV6Stage.kt`, `MiniPlayerBar.kt`, `DriveModeScreen.kt`, `SonicBloomMediaLibraryTree.kt`, `SonicBloomPlaybackService.kt`, `LibraryFeedbackComponents.kt`, `SonicBloomWidgetProvider.kt`, `SonicBloomTileService.kt`, `MainActivity.kt`, `res/xml/automotive_app_desc.xml`.
- **Data / APIs:** `VelocityTracker`, `LocalHapticFeedback`, Media3 `MediaLibraryService` (`NODE_ROOT`, memoized recursive `sb_folder:<normalizedPath>`, `sb_play|<parentId>|<trackId>` parsed via `lastIndexOf('|')` to preserve `"album||artist"` keys), `RemoteViews` (`COMPACT` / `STANDARD` / `EXPANDED`), `WidgetRenderSignature` cache + `partiallyUpdateAppWidget`, `TileService`, `ShortcutManagerCompat` (`reportShortcutUsed`).
- **Edge Cases & Limitations:** `LiveAudioMeter` rests at idle when paused; `SonicBloomWidgetProvider` falls back to `R.drawable.img_widget_vinyl_art` when no album cover resolves; `onGetSession` rejects untrusted third-party callers via `isTrustedControllerCaller`.
- **Status:** ✅ Working

### 4.14 Offline Error Log & Crash Diagnostics
- **Summary:** Automatic offline capture, privacy redaction, cause classification, triage workflow, and redacted export/sharing for crashes and non-fatal errors.
- **User Behavior:** Open Settings → **Diagnostics & Error Log** card (shows live unresolved badge), filter by severity/status/cause or search, inspect telemetry (`Timestamp`, `App Version`, `Device Model` coarsened to manufacturer/family + SDK, `OS Version`, `Steps to Reproduce`, redacted stack trace), toggle status, delete/clear resolved/clear all logs, copy to clipboard, save `.json`/`.txt` via SAF, or share via `FileProvider`.
- **Files Involved:** `AppErrorLogger.kt`, `ErrorDiagnosticsEngine.kt`, `ErrorLogModels.kt`, `ErrorLogRepository.kt`, `ErrorLogDiagnosticsDelegate.kt`, `ErrorLogSheet.kt`, `StudioSettingsSheet.kt`, `res/xml/file_paths.xml`.
- **Data / APIs:** Chained `Thread.UncaughtExceptionHandler` + `filesDir/pending_crash_log.json`, 15-step `BreadcrumbRecorder`, `PrivacyRedactor` (masks `/storage/...`, `content://`, emails, Bearer/JWT tokens, URLs, IPv4s, and coarsens device models), `ErrorCauseClassifier`, Room `error_logs` (500 entries / 30 days max), `FileProvider` (`${applicationId}.fileprovider`, `cacheDir/shared_logs/` cleaned up after 24h at startup).
- **Edge Cases & Limitations:** Captures JVM/Kotlin uncaught & non-fatal exceptions and app breadcrumbs; cannot capture native C/C++ tombstones.
- **Status:** ✅ Working

### 4.15 Studio Customizations & One-Tap Theme Presets
- **Summary:** Full client-side studio look, feel, typography, playback visuals, navigation layout, and gesture customization bundled into shareable/importable versioned JSON theme presets.
- **User Behavior:** Apply 4 built-in presets (*Studio Minimal*, *Midnight OLED*, *Paper Editorial*, *Compact Pro*), save up to 12 named custom presets, delete presets with Undo snackbar, reset all customizations with Undo, and export/import `.json` preset bundles via SAF. Customize AMOLED true-black dark surfaces, High Contrast mode, 4 local font presets (`Studio Syne`, `Modern Clean`, `Editorial Serif`, `Mono Tech`) + UI text scale (`0.9x–1.2x`), Lyrics font scale (`0.85x–1.6x`), alignment (`LEFT`/`CENTER`), line spacing (`1.0x–1.5x`), inactive-line dimming, 4 Now Playing seek-bar styles (`WAVEFORM_BARS`, `MIRROR_WAVE`, `SMOOTH_PROGRESS`, `MINIMAL_LINE`), subtle zero-permission `NowPlayingVisualizerStrip` (`OFF`, `BARS`, `AMBIENT_PULSE`), 3 mini-player styles (`STANDARD`, `COMPACT`, `GLASS_PILL`) with progress/favorite toggles, `HomeCardDensity` (`COMFORTABLE`, `BALANCED`, `COMPACT`) synced via `LocalHomeCardDensity`, customizable bottom-nav/rail tab ordering, visibility (Home pinned, minimum 2 visible tabs enforced), label modes (`ALWAYS`, `SELECTED_ONLY`, `HIDDEN`), custom rewind/forward seek intervals (`5s`, `10s`, `15s`, `30s`), mini-player horizontal swipe action (`SKIP_TRACK`, `SEEK_INTERVAL`, `DISABLED`), and Now Playing artwork swipe / left-right double-tap seek toggles.
- **Files Involved:** `StudioCustomizationModels.kt`, `ThemePresetCodec.kt`, `ThemePresetDelegate.kt`, `StudioThemePresetsCard.kt`, `StudioCustomizationCards.kt`, `StudioSettingsAudioSection.kt`, `StudioSettingsSheet.kt`, `NowPlayingVisualizer.kt`, `Type.kt`, `Theme.kt`, `MiniPlayerBar.kt`, `NowPlayingPanels.kt`, `NowPlayingStageContent.kt`, `NowPlayingTransportControls.kt`, `NowPlayingAuxiliarySections.kt`, `NowPlayingScreen.kt`, `HomeScreen.kt`, `HomeCatalogSections.kt`, `AudioArtwork.kt`, `SonicBloomApp.kt`, `SonicBloomLaunchers.kt`, `SonicBloomModalHost.kt`.
- **Data / APIs:** DataStore (`sonicbloom_prefs`, 22 new keys including `customThemePresets`), `kotlinx.serialization.json.Json` (schema `version = 1`, bounds clamping & invalid-JSON rejection), SAF `CreateDocument("application/json")` / `OpenDocument`, bundled static `.ttf` fonts (`inter.ttf`, `lora.ttf`, `syne.ttf`, `plus_jakarta_sans.ttf`, `jetbrains_mono.ttf`). Zero cloud dependencies and zero new permissions.
- **Edge Cases & Limitations:** AMOLED true-black overrides only activate when `darkTheme == true`. `normalizeBottomNavTabs()` pins `HOME` visible and forces ≥ 2 visible tabs; if the active tab is hidden, `SonicBloomApp` redirects cleanly to `HomeRoute`. Custom preset lists deduplicate names case-insensitively and cap at 12 entries.
- **Status:** ✅ Working

---

## 5. UI / UX

### Screen-by-Screen Inventory

| Screen / Overlay | File | Purpose & Key Elements |
| :--- | :--- | :--- |
| **Home** | `HomeScreen.kt`, `HomeHeroAndQuickResume.kt`, `HomeLibraryAccessCard.kt`, `HomeCatalogSections.kt` (`ui/screens/`) | Customizable sections (`HomeSectionKey`), permission/empty onboarding card (`img_empty_library_art`) + `FilterRecoveryChipsRow`, hero banner (`img_sonicbloom_hero`) with directional obsidian scrim, `QuickResumeCard` with dynamic album-art radial ambient glow, Listening Insights card (`img_smart_mix_studio`), Quick Actions, Smart Mixes (grid on wide viewports), Recently Played, Favorites Mix, Audio Folders |
| **Tracks** | `app/src/main/java/com/example/ui/screens/TracksScreen.kt` | Search, filter chips (`All`, `Liked`, `MP3`, `Lossless`, `Imported`), sort (`Title`, `Artist`, `Duration`, `Date Added`, `Most Played`, asc/desc), A–Z fast-scroller rail, empty studio illustration (`img_empty_library_art`) + `FilterRecoveryChipsRow`, swipe actions & batch multi-select |
| **Browse** | `BrowseScreen.kt`, `BrowseCatalogTabs.kt`, `BrowseFoldersTab.kt`, `BrowseTwoPaneDetail.kt` (`ui/screens/`) | Tabbed `Albums`, `Artists`, `Folders` (recursive tree + breadcrumb bar), `Genres`, scrollable empty states with `FilterRecoveryChipsRow`; two-pane List–Detail split at `maxWidth >= 840.dp` |
| **Playlists** | `app/src/main/java/com/example/ui/screens/PlaylistsScreen.kt` | `SmartMixShowcaseBanner` (`img_smart_mix_studio`), 5 built-in Smart Mixes, Custom Smart Mixes, Custom Playlists (empty-state `img_empty_library_art`), M3U import; two-pane List–Detail at `maxWidth >= 840.dp` |
| **Collection Detail** | `app/src/main/java/com/example/ui/screens/CollectionDetailScreen.kt` | Reusable Album/Artist/Folder/Genre/Playlist/SmartMix detail screen with cover header, Play/Shuffle, `.m3u` export, drag-reorder, empty-state artwork, and multi-select batch bar |
| **Now Playing (Overlay)** | `NowPlayingScreen.kt`, `NowPlayingHeaderBar.kt`, `NowPlayingStageContent.kt`, `NowPlayingTransportControls.kt`, `NowPlayingAuxiliarySections.kt` (`ui/screens/`) | Full-screen modal overlay (`np_container`/`np_artwork` shared bounds), pull-to-dismiss handle & stage gesture (`VelocityTracker`), adaptive `np_tablet_two_pane` (`>= 840.dp`) and `np_compact_landscape` (`w >= 560.dp && h < 560.dp`), swipeable Cover/Vinyl/Spectrum stage (`NowPlayingV6Stage`), dynamic palette tinting, `48.dp` accessible `WaveformScrubber`, A–B loop, Bookmarks/Lyrics/Up Next/Drive Mode/EQ/Speed/Sleep actions |
| **Drive Mode (Overlay)** | `app/src/main/java/com/example/ui/screens/DriveModeScreen.kt` | High-contrast `#0B0D12` dock/car overlay with oversized Play/Pause (`92.dp`), Skip (`72.dp`), Favorite (`58.dp`), `keepScreenOn`, and `640.dp` tablet max-width |
| **Modal Sheets & Dialogs** | `StudioEffectSheets.kt` (+ `Equalizer*.kt`), `SleepAndSpeedDialogs.kt`, `QueueBottomSheet.kt`, `QueueWorkspacesStrip.kt`, `StudioSettingsSheet.kt` (+ `StudioSettings*.kt`), `ErrorLogSheet.kt`, `TrackActionSheets.kt`, `V6ToolSheets.kt`, `V7StudioSheets.kt`, `GlobalSearchSheet.kt`, `ListeningInsightsSheet.kt` | `EqualizerBottomSheet` (+ interactive `EqualizerCurvePreview`, AutoEq route/BT bindings), `SleepTimerDialog`, `PlaybackSpeedDialog`, `QueueBottomSheet` (+ `QueueWorkspacesStrip`), `StudioSettingsSheet`, `ErrorLogSheet`, `ErrorLogDetailDialog`, `ListeningInsightsSheet`, `GlobalSearchSheet`, `TrackBookmarksSheet`, `DuplicateTracksSheet`, `HomeCustomizeDialog`, `SmartPlaylistBuilderSheet`, `LyricsSyncStudioSheet` (+ **Save sidecar `.lrc`**), `TrackOptionsBottomSheet` (+ embed cover art & file writeback switches), `AddToPlaylistDialog`, `BatchTagEditorDialog`, `MultiTrackPickerDialog`, `TrackDetailsDialog` |

### Component Library, Custom Artwork & Visual Assets

- **Core Compose Components (`app/src/main/java/com/example/ui/components/`):**
  - `SonicBloomTopBar.kt`: Top editorial bar with global search, rescan, and settings triggers.
  - `MiniPlayerBar.kt`: Floating/docked bar with `AnimatedContent` track crossfades, horizontal swipe-to-skip, vertical swipe-up to open Now Playing, `48.dp` favorite/play/next buttons, and interactive `mini_player_scrub_bar` with haptic detents and wide-mode (`>= 500.dp`) timestamps.
  - `AudioArtwork.kt`: Coil-backed `TrackArtwork` (`img_vinyl_bloom_art` fallback), animated `PlayingWaveformIndicator`, and swipeable `TrackRowItem`.
  - `LibraryFeedbackComponents.kt`: `BatchSelectionBar`, `StudioErrorBanner`, `StudioEmptyState` (supporting optional `@DrawableRes illustrationResId` studio banner art & `recoveryContent`), and `FilterRecoveryChipsRow` (`empty_state_reset_duration_chip`, `empty_state_restore_folders_chip`).
  - `QueueWorkspacesStrip.kt`: Horizontal saved-workspace pill strip + Save Workspace dialog embedded inside `QueueBottomSheet.kt`.
  - `NowPlayingPanels.kt` & `NowPlayingV6Stage.kt`: Custom `Canvas` `WaveformScrubber`, 16-band spectrum + stereo VU strips, rotating vinyl platter + animated tonearm, synced lyrics panel, and inline Up Next panel.
  - `StudioEffectSheets.kt` + `EqualizerCurveCanvas.kt` + `EqualizerAutoEqSection.kt` + `EqualizerControlsSection.kt` + `EqualizerDspAndRoutesSection.kt`: `EqualizerBottomSheet` with sticky top bar (Preset save + Master switch), interactive draggable `EqualizerCurvePreview` (`eq_frequency_curve`), `AutoEq Parametric Calibration` section (`eq_autoeq_section`, import + chip selector + route/BT binding chips + saved BT bindings card), tap-to-reset dB pills, zero-crossing haptic detents, and output-route card showing active device label + bound AutoEq name.
  - `StudioSettingsSheet.kt` + `StudioSettingsAudioSection.kt` + `StudioSettingsLibrarySection.kt` + `StudioSettingsActionsAndDialogs.kt`: Modularized audio engine, library/filters/backup, diagnostics, and quick-action dialogs.
- **Bundled Studio Raster Artwork (`app/src/main/res/drawable-nodpi/`):**
  - `img_sonicbloom_hero.jpg`: Nocturnal turntable platter & glowing vacuum-tube preamp studio banner.
  - `img_vinyl_bloom_art.jpg`: Matte obsidian vinyl cover with iridescent coral/sage-teal center bloom (default album cover fallback).
  - `img_widget_vinyl_art.jpg`: 256×256 widget fallback derived from `img_vinyl_bloom_art.jpg`.
  - `img_empty_library_art.jpg`: Reference planar-magnetic headphones & portable DAC desk illustration for empty/onboarding states.
  - `img_smart_mix_studio.jpg`: Translucent glass-prism acoustic ribbon waves used on `SmartMixShowcaseBanner` (`PlaylistsScreen`) and `ListeningInsightsCard` (`ListeningInsightsSheet`).
  - `ic_launcher_art.jpg` + regenerated `mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png` and circular-masked `ic_launcher_round.png` (matching `#0A0D12` `ic_launcher_background.xml`).

### Color Palette, Typography & Shapes

Defined in `app/src/main/java/com/example/ui/theme/Color.kt`, `Theme.kt`, and `Type.kt`:

| Token / Role | Dark ("Nocturnal Studio") | Light ("Warm Editorial Studio") |
| :--- | :--- | :--- |
| `background` | `#0B0D12` (`ObsidianNight`) | `#F7F6F2` (`AlabasterDay`) |
| `surface` | `#141821` (`SlateSurface`) | `#FFFFFF` (`PaperSurface`) |
| `surfaceVariant` / `surfaceContainer` | `#1C222E` (`SlateElevated`) | `#E9E6DE` (`StoneSurfaceContainer`) |
| `surfaceContainerHigh` | `#252D3D` (`SlateHighlight`) | `#DFDBD1` (`StoneSurfaceHigh`) |
| `onBackground` / `onSurface` | `#F5F3EE` (`AlabasterText`) | `#13161E` (`InkBlack`) |
| `onSurfaceVariant` | `#A7B0C0` (`MutedSlate`) | `#535B6B` (`InkMuted`) |
| `primary` (Default Coral preset) | `#FF7556` (`BloomCoralDark`) | `#D94A2B` (`BloomCoralLight`) |
| `secondary` | `#45E8B9` (`SageTealDark`) | `#0A7D60` (`SageTealLight`) |
| `tertiary` | `#FFCD66` (`AmberGoldDark`) | `#996600` (`AmberGoldLight`) |
| `error` | `#FF6B86` (`ErrorRoseDark`) | `#BA1A3A` (`ErrorRoseLight`) |

- **6 Studio Accent Presets (`StudioAccentPreset`):** `CORAL` (`#FF7556`), `TEAL` (`#45E8B9`), `AMBER` (`#FFCD66`), `COBALT` (`#5D9BFF`), `VIOLET` (`#B388FF`), `CRIMSON` (`#FF5978`) — plus optional Android 12+ `dynamicDarkColorScheme`/`dynamicLightColorScheme`.
- **Typography (`Type.kt`, 4 switchable `AppFontPreset`s + `uiTextScale` `0.9x–1.2x`):**
  - Bundled static `.ttf` fonts in `app/src/main/res/font/`: `syne.ttf`, `plus_jakarta_sans.ttf`, `jetbrains_mono.ttf`, `inter.ttf`, and `lora.ttf`.
  - `STUDIO_SYNE` (`Syne` display + `Plus Jakarta Sans` body + `JetBrains Mono` labels), `MODERN_CLEAN` (`Inter` across surfaces), `EDITORIAL_SERIF` (`Lora` display + `Inter` body), `MONO_TECH` (`JetBrains Mono` display with tightened tracking + `Inter` body); `labelMedium`/`labelSmall` always enforce tabular figures (`fontFeatureSettings = "tnum"`).
- **Shapes (`Theme.kt`):** `small = 10.dp`, `medium = 16.dp`, `large = 22.dp`, `extraLarge = 28.dp`.
- **AMOLED & High Contrast (`Theme.kt`):** `applyAmoledDarkSurfaces()` forces `#000000` `background` and `surfaceContainerLowest` in dark mode; `applyHighContrast()` sharpens `onBackground`/`onSurface` to pure white/black and elevates `outline`/`outlineVariant`.

### Layout Breakpoints, Navigation & Accessibility

- **Navigation (`SonicBloomRoutes.kt`, `SonicBloomNavGraph.kt`, `SonicBloomApp.kt`):** `NavHost` with 4 top-level tabs (`HomeRoute`, `TracksRoute`, `BrowseRoute`, `PlaylistsRoute`) + 6 `@Serializable` detail routes (`AlbumDetailRoute`, `ArtistDetailRoute`, `FolderDetailRoute`, `GenreDetailRoute`, `PlaylistDetailRoute`, `CustomSmartPlaylistDetailRoute`), plus `SonicBloomLaunchers.kt` and `SonicBloomModalHost.kt`.
- **Responsive Breakpoints (`BoxWithConstraints`):**
  - `< 600.dp`: Bottom `NavigationBar` + docked `MiniPlayerBar` (`84.dp` overlay clearance).
  - `>= 600.dp`: Left `NavigationRail` + floating centered `MiniPlayerBar` (`widthIn(max = 600.dp)`, `100.dp` bottom clearance).
  - `>= 680.dp` (Home): Centered max-width `920.dp` feed; Smart Mixes & Quick Actions switch to multi-column rows at `>= 600.dp`.
  - `>= 840.dp`: Two-pane List–Detail in `BrowseScreen` and `PlaylistsScreen`, and `np_tablet_two_pane` side-by-side layout in `NowPlayingScreen`.
  - `maxWidth >= 560.dp && maxHeight < 560.dp && maxWidth < 840.dp`: `np_compact_landscape` split stage + controls layout in `NowPlayingScreen`.
  - `DriveModeScreen`: Content capped at `widthIn(max = 640.dp)`.
- **Accessibility & Haptics:** Interactive targets enforce `>= 48.dp` (`minimumInteractiveComponentSize()`, `size(48.dp)` on MiniPlayer buttons, `72–92.dp` in Drive Mode), TalkBack `ProgressBarRangeInfo` + `SetProgress` semantics on `WaveformScrubber` and `mini_player_scrub_bar`, dynamic seek interval labels (`Rewind X seconds` / `Forward X seconds`), `contrastOnAccent()` adaptive foreground text/icon contrast, **371 unique `Modifier.testTag(...)` literals** (`375` total occurrences) across UI files, `LocalHapticFeedback` detents (`TextHandleMove` / `LongPress`) on swipe thresholds, scrubbing, EQ zero-crossings, and reorder steps, and `LocalReduceMotion` honoring both system `ANIMATOR_DURATION_SCALE == 0f` and user Reduce Motion toggle.
- **Look & Feel:** Dark-first "Nocturnal Studio" studio hardware aesthetic (paired with a warm editorial alabaster light theme) combining expressive `Syne` headings, `JetBrains Mono` tabular telemetry, tactile studio artwork, and dense pro-audio tooling organized into clean bottom sheets.

---

## 6. Data & State

### Domain Models (`app/src/main/java/com/example/data/model/AudioTrack.kt` & `ErrorLogModels.kt`)

| Model | Key Fields |
| :--- | :--- |
| `AudioTrack` | `id: String`, `contentUri: String`, `title: String`, `artist: String`, `album: String`, `albumId: Long`, `durationMs: Long`, `albumArtUri: String?`, `folderName: String`, `mimeType: String`, `bitrateKbps: Int?`, `sizeBytes: Long`, `dateAddedSec: Long`, `isImported: Boolean`, `isFavorite: Boolean`, `playCount: Int`, `lastPlayedAt: Long`, `isMetadataOverridden: Boolean`, `genre: String`, `trackNumber: Int`, `discNumber: Int`, `year: Int`, `sampleRateHz: Int?`, `channelCount: Int?`, `replayGainDb: Float?`, `hasCustomArtwork: Boolean`, `rating: Int`, `moodTags: List<String>`, `resumePositionMs: Long`, `relativeFolderPath: String` |
| `PlaylistInfo` | `id: Long`, `name: String`, `trackIds: List<String>`, `coverArtUri: String?` |
| `CustomSmartPlaylist` | `id: Long`, `name: String`, `ruleSet: SmartPlaylistRuleSet` (`matchAll: Boolean`, `rules: List<SmartPlaylistRule>`), `trackIds: List<String>`, `coverArtUri: String?` |
| `TrackBookmark` | `id: Long`, `trackId: String`, `positionMs: Long`, `label: String`, `createdAt: Long` |
| `TrackLyrics` | `trackId: String`, `lines: List<LyricsLine>`, `isSynced: Boolean`, `sourceLabel: String`, `offsetMs: Int` |
| `WaveformData` | `trackId: String`, `amplitudes: List<Float>`, `isRealPcm: Boolean`, `suggestedGainDb: Float`, `replayGainDb: Float?`, `albumReplayGainDb: Float?`, `sampleRateHz: Int?`, `channelCount: Int?` |
| `EqualizerState` | `isAvailable`, `isEnabled`, `minLevelMb`, `maxLevelMb`, `bands: List<EqualizerBandUi>`, `dspBands: List<EqualizerBandUi>` (`31..16000 Hz`), `stereoWidth: Float`, `activeOutputRoute: AudioOutputRoute`, `autoSwitchByOutput`, `activePreset`, `bassBoostStrength`, `virtualizerAvailable`, `virtualizerStrength`, `normalizationAvailable`, `customPresets: List<String>`, `autoEqProfiles: List<AutoEqProfileSummary>`, `activeAutoEqProfileName: String?`, `autoEqPreampDb: Float`, `activeOutputDeviceLabel: String`, `routeAutoEqBindings: Map<AudioOutputRoute, String>`, `bluetoothEqBindings: List<BluetoothDeviceEqBinding>`, `statusMessage: String?` |
| `AutoEqProfile` / `AutoEqFilterSpec` | `AutoEqProfile(name, sourceFormat, preampDb, filters: List<AutoEqFilterSpec>)`, `AutoEqFilterSpec(enabled, type: AutoEqFilterType { PEAKING, LOW_SHELF, HIGH_SHELF }, freqHz, gainDb, q)`, `AutoEqProfileSummary(name, preampDb, filterCount)` |
| `TrackAnnotation` / `QueueSnapshotSummary` | `TrackAnnotation(trackId, rating, moodTags, resumePositionMs, updatedAt)` + `AudioTrack.withAnnotation(...)`; `QueueSnapshotSummary(id, name, trackIds, pinnedTrackIds, currentIndex, trackCount, updatedAt)` |
| `DeviceEqProfile` / `BluetoothDeviceEqBinding` | `DeviceEqProfile(route, dspBandLevelsMb, preampDb, stereoWidth, bassBoostStrength, virtualizerStrength, monoDownmix, autoEqProfileName)`; `BluetoothDeviceEqBinding(deviceKey, displayName, autoEqProfileName, dspBandLevelsMb, preampDb, stereoWidth, bassBoostStrength, virtualizerStrength, monoDownmix, updatedAt)` |
| `ListeningInsights` | `totalPlays`, `totalListeningMs`, `topTracks`, `topArtists`, `formatBreakdown`, `dominantFormat`, `currentStreakDays`, `longestStreakDays`, `heatmapDays: List<ListeningHeatmapDay>`, `weeklyBars: List<WeeklyListeningBar>` |
| `ErrorLogEntry` | `id: Long`, `timestampMs`, `appVersion`, `deviceModel`, `osVersion`, `severity: ErrorSeverity`, `status: ErrorStatus`, `likelyCause: ErrorCause`, `component`, `errorType`, `message`, `stackTrace`, `contextSummary`, `stepsToReproduce: List<String>` *(in `ErrorLogModels.kt`)* |
| `PlaybackUiState` | `queue`, `currentIndex`, `currentTrack`, `queueHistory`, `pinnedTrackIds`, `isPlaying`, `positionMs`, `durationMs`, `shuffleEnabled`, `repeatMode`, `playbackSpeed`, `playbackPitch`, `skipSilenceEnabled`, `stereoBalance`, `preampGainDb`, `monoDownmixEnabled`, `infiniteRadioEnabled`, `activeRouteInfo: DeviceRouteInfo`, `pendingResumePromptTrackId`, `sleepTimer: SleepTimerState`, `loopStartMs`, `loopEndMs`, `isReady`, `errorMessage` *(in `PlaybackController.kt`)* |

### Room Database (`sonicbloom_library.db`, Version 10, `Entities.kt` & `SonicBloomDatabase.kt`)

| Table Name | Entity Class | Primary Key & Notable Columns |
| :--- | :--- | :--- |
| `favorite_tracks` | `FavoriteTrackEntity` | `trackId` (PK), `addedAt` |
| `play_history` | `PlayHistoryEntity` | `trackId` (PK), `playCount`, `lastPlayedAt` |
| `playlists` | `PlaylistEntity` | `id` (PK auto), `name`, `createdAt` |
| `playlist_tracks` | `PlaylistTrackCrossRef` | `(playlistId, trackId)` PK, FK `CASCADE` on `playlists.id`, `position`, `addedAt` |
| `imported_tracks` | `ImportedTrackEntity` | `id` (PK), `contentUri`, `title`, `artist`, `album`, `durationMs`, `mimeType`, `bitrateKbps`, `sizeBytes`, `folderName`, `albumArtUri`, `addedAt` |
| `track_lyrics` | `TrackLyricsEntity` | `trackId` (PK), `rawLyrics`, `sourceLabel`, `offsetMs`, `updatedAt` |
| `track_metadata_overrides` | `TrackMetadataOverrideEntity` | `trackId` (PK), `title`, `artist`, `album`, `genre`, `year`, `customArtUri`, `updatedAt` |
| `custom_eq_presets` | `CustomEqPresetEntity` | `name` (PK), `bandLevelsCsv`, `bassBoostStrength`, `virtualizerStrength`, `createdAt` |
| `waveform_peaks` | `WaveformPeakEntity` | `trackId` (PK), `fileSignature`, `peaksCsv`, `suggestedGainDb`, `replayGainDb`, `sampleRateHz`, `channelCount`, `updatedAt` |
| `track_bookmarks` | `TrackBookmarkEntity` | `id` (PK auto), `trackId` (indexed), `positionMs`, `label`, `createdAt` |
| `track_annotations` | `TrackAnnotationEntity` | `trackId` (PK), `rating`, `moodTagsCsv`, `resumePositionMs`, `updatedAt` |
| `custom_smart_playlists` | `CustomSmartPlaylistEntity` | `id` (PK auto), `name`, `rulesJson`, `createdAt` |
| `daily_listening_stats` | `DailyListeningStatEntity` | `epochDay` (PK), `playCount`, `listeningMs` |
| `device_eq_profiles` | `DeviceEqProfileEntity` | `routeType` (PK), `dspBandLevelsCsv`, `preampDb`, `stereoWidth`, `bassBoostStrength`, `virtualizerStrength`, `monoDownmix`, `autoEqProfileName`, `updatedAt` |
| `bluetooth_device_eq_bindings` | `BluetoothDeviceEqBindingEntity` | `deviceKey` (PK), `displayName`, `autoEqProfileName`, `dspBandLevelsCsv`, `preampDb`, `stereoWidth`, `bassBoostStrength`, `virtualizerStrength`, `monoDownmix`, `updatedAt` |
| `error_logs` | `ErrorLogEntity` | `id` (PK auto), `timestampMs` (indexed), `appVersion`, `deviceModel`, `osVersion`, `severity`, `status` (indexed), `likelyCause`, `component`, `errorType`, `message`, `stackTrace`, `contextSummary`, `stepsJson` |
| `queue_entries` | `SessionQueueEntryEntity` | `(listKind, position)` PK, `listKind` (indexed: `"QUEUE"` or `"HISTORY"`), `trackId` |
| `queue_snapshots` | `QueueSnapshotEntity` | `id` (PK auto), `name`, `trackIdsCsv`, `pinnedTrackIdsCsv`, `currentIndex`, `trackCount`, `createdAt`, `updatedAt` |
| `autoeq_profiles` | `AutoEqProfileEntity` | `name` (PK), `sourceFormat`, `filtersJson`, `preampDb`, `createdAt` |

*Migrations:* Explicit `MIGRATION_1_2` through `MIGRATION_9_10` are registered on `SonicBloomDatabase` without destructive fallback (verified via `RoomMigrationTest` against exported schemas `1.json`–`8.json` and `10.json` in `app/schemas/com.example.data.local.SonicBloomDatabase/`; `9.json` is not present on disk).

### DataStore, Internal Files, StateFlows & Permissions

- **DataStore (`sonicbloom_prefs`, `PreferencesRepository.kt`):** Persists `PlayerPreferences` (**64 settings** across DSP/AutoEq/playback/UI/layout/Studio Customizations/`customThemePresets`, including `selectedAutoEqProfileName`, `autoSyncSidecarLrc`, `btAutoSwitchToastEnabled`, `audioSetupTourCompleted`, and `ambientGlowIntensity`) and `PlaybackSessionSnapshot` (position/index/metadata + legacy `session_queue_ids` fallback).
- **Internal Storage:** Custom track covers (`filesDir/custom_art/` managed by `ArtDiskCacheManager`), Coil artwork disk cache (`cacheDir/coil_image_cache`, capped at `48 MB`), pending uncaught crash JSON (`filesDir/pending_crash_log.json`), and shared error logs (`cacheDir/shared_logs/` via `${applicationId}.fileprovider`, cleaned up >24h on app launch).
- **ViewModel StateFlows (`SonicBloomViewModel.kt`, `EqualizerPreferencesDelegate.kt`, `ErrorLogDiagnosticsDelegate.kt`, `PlaybackCommandsDelegate.kt`):** `libraryState`, `trackAnnotations`, `queueSnapshots`, `pendingTagWriteBatch`, `playbackState`, `playbackHeaderState`, `miniPlayerState`, `equalizerState`, `liveAudioMeter`, `dynamicColors`, `currentWaveform`, `currentTrackLyrics`, `currentTrackBookmarks`, `selectedTrackIds`, `globalSearchQuery`, `globalSearchResults`, `duplicateGroups`, `deviceEqProfiles`, `errorLogFilter`, `errorLogs`, `filteredErrorLogs`, `unresolvedErrorCount`, plus `events: SharedFlow<UiEvent>`.
- **Permissions (`AndroidManifest.xml`):**
  - Runtime: `READ_MEDIA_AUDIO` (API 33+) or `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`), plus `POST_NOTIFICATIONS` (API 33+).
  - Normal / Service: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`, `MODIFY_AUDIO_SETTINGS`.
  - Auth / Network: None (100% local/offline; uses `PickVisualMedia`, `MediaStore.createWriteRequest`, and SAF).

---

## 7. How to Run / Build / Test / Deploy

### Prerequisites

- **JDK:** Java 11+ (`JavaVersion.VERSION_11` in `app/build.gradle.kts`).
- **Android SDK:** `compileSdk` 36 (minor 1) installed, `ANDROID_SDK_ROOT` set in environment (never create `local.properties`).
- **Gradle:** `./gradlew` (uses pinned Gradle `9.3.1`) or system `gradle` on `PATH`.

### Setup & Dependencies

1. Keep `.env.example` in root (Secrets Gradle Plugin reads it automatically; `.env` is optional).
2. Repositories (`google()`, `mavenCentral()`, `gradlePluginPortal()`) are declared in `settings.gradle.kts`.

### Build, Lint & Run Commands

```bash
# Compile debug APK (resolves dependencies + KSP + Kotlin/Compose)
./gradlew :app:assembleDebug

# Run Android Lint
./gradlew :app:lintDebug

# Build release APK (requires KEYSTORE_PATH, STORE_PASSWORD, KEY_PASSWORD env vars)
./gradlew :app:assembleRelease
```

*Note:* Native Android app (no web dev server). Install `app/build/outputs/apk/debug/app-debug.apk` on a connected device/emulator with `adb install -r` locally, or preview via AI Studio's streaming emulator.

### Test Commands

```bash
# Standard JVM unit + Robolectric tests (when Maven Central is reachable)
./gradlew :app:testDebugUnitTest

# Offline Robolectric execution in restricted/cached environments
./gradlew :app:testDebugUnitTest -Drobolectric.offline=true -Drobolectric.dependency.dir=/home/appuser/.m2/repository/org/robolectric/android-all-instrumented/16-robolectric-13921718-i7
```

- **Current Test Suite (`app/src/test/java/com/example/` — 215 `@Test` methods across 25 files):**
  - `AuditFixesAndRegressionTest.kt` (28 tests)
  - `V7FeaturesAndUiTest.kt` (18 tests)
  - `V6FeaturesAndUiTest.kt` (16 tests)
  - `V5FeaturesAndUiTest.kt` (13 tests)
  - `Phase11CustomizationsTest.kt` (11 tests — AMOLED/High Contrast, fonts & clamping, nav normalization, seek sanitization, `ThemePresetCodec`, DataStore presets, Compose UI)
  - `Phase9UpgradesTest.kt` (11 tests)
  - `PolishAndAdaptiveUxTest.kt` (10 tests)
  - `SonicBloomUiRobolectricTest.kt` (10 tests)
  - `ErrorLogDiagnosticsTest.kt` (9 tests)
  - `Phase10UpgradesTest.kt` (9 tests — WAV writeback, ReplayGain scanner, crossfade preview, undo EQ/smart mixes, voice search intent, tour)
  - `Phase2ImprovementsTest.kt` (7 tests)
  - `Phase3ImprovementsTest.kt` (7 tests)
  - `Phase7ImprovementsTest.kt` (7 tests)
  - `Phase8UiFeaturesTest.kt` (7 tests)
  - `CodeReviewRemediationP1P2Test.kt` (6 tests)
  - `FormattersAndModelsTest.kt` (6 tests)
  - `Phase6ImprovementsTest.kt` (6 tests)
  - `Phase8BackendFeaturesTest.kt` (6 tests)
  - `Phase4ImprovementsTest.kt` (5 tests)
  - `PlaybackControllerCrossfadeTest.kt` (5 tests)
  - `V4EngineAndLibraryTest.kt` (5 tests)
  - `Phase5ImprovementsTest.kt` (4 tests)
  - `LyricsAndArtworkUtilsTest.kt` (3 tests)
  - `RoomMigrationTest.kt` (3 tests — validates `v1 → v10`, with `v8 → v10` run end-to-end against real exported `8.json` & `10.json` since `9.json` is not exported)
  - `StereoBalanceAudioProcessorTest.kt` (3 tests)
- **Instrumented Tests:** None (`app/src/androidTest/` does not exist; Room migrations run under Robolectric in `RoomMigrationTest.kt` against exported `app/schemas/`).

### Deployment Target & Signing

- `defaultConfig.applicationId`: `com.sonicbloom.player` (`namespace = "com.example"`).
- `debug`: uses `${rootDir}/debug.keystore` (generated from `debug.keystore.base64` in container builds).
- `release`: `isMinifyEnabled = true`, `isShrinkResources = true` (`app/proguard-rules.pro`), reading `KEYSTORE_PATH` (default `${rootDir}/my-upload-key.jks`), `STORE_PASSWORD`, `KEY_PASSWORD`, alias `"upload"`.

---

## 8. Conventions & Code Style

- **Naming Conventions:**
  - Kotlin files & Composables use `PascalCase` (`NowPlayingScreen.kt`, `MiniPlayerBar.kt`).
  - ViewModel state classes end in `UiState` (`LibraryUiState`, `PlaybackUiState`); one-shot snackbar/toast events use `sealed interface UiEvent`.
  - Room entities end in `Entity` or `CrossRef`.
  - Navigation keys are `@Serializable` types ending in `Route` (`SonicBloomRoutes.kt`).
  - XML strings follow snake_case prefixes (`nav_`, `action_`, `home_`, `empty_`, `filter_`, `sort_`, `browse_tab_`, `playlist_`, `cd_`, `recovery_`).
  - Compose UI testing uses `Modifier.testTag("<snake_case_name>")` (371 unique tag literals across 127 main Kotlin files).
  - Raster studio art lives in `app/src/main/res/drawable-nodpi/` (matching actual JPEG MIME format) so density scaling does not inflate APK size, while adaptive vector XMLs stay in `app/src/main/res/drawable/` without duplicate resource names.
- **Folder Organization (`app/src/main/java/com/example/`):**
  - `data/local/`, `data/model/`, `data/repository/`, `diagnostics/`, `playback/`, `widget/`, `ui/` (root shell + `theme/`, `navigation/`, `screens/`, `components/`, `util/`, `viewmodel/`).
- **Formatting & Imports:** `kotlin.code.style=official` (`gradle.properties`), 4-space indentation, explicit imports, `@OptIn(UnstableApi::class)` for Media3 `BaseAudioProcessor`, `@OptIn(ExperimentalSharedTransitionApi::class)` for shared transitions.
- **Commit / Branch Conventions:** `⚠️ UNCLEAR — verify` (no `.git` hooks, commitlint, or changelog conventions exist in the workspace).

---

## 9. Known Issues, TODOs & Tech Debt

### TODO / FIXME / HACK Comments

- **0 unresolved `TODO` / `FIXME` / `HACK` / `XXX` markers** in `app/src/`. *(Note: `"TXXX"` in `AudioTagInspector.kt:116`, `Phase7ImprovementsTest.kt:85`, and `V5FeaturesAndUiTest.kt:88` is the ID3v2 User-Defined Text frame tag.)*

### Known Bugs, Incomplete Edges & Technical Debt

1. **Modularized Large UI Files & Remaining >500-Line Files (127 main `.kt` files total):**
   - `HomeScreen.kt`, `StudioEffectSheets.kt`, `BrowseScreen.kt`, and `StudioSettingsSheet.kt` are split into sub-500-LOC siblings.
   - Largest remaining >500-line files: `SonicBloomViewModel.kt` (`1044`), `StereoBalanceAudioProcessor.kt` (`990`), `TracksScreen.kt` (`914`), `SonicBloomApp.kt` (`874`), `PreferencesRepository.kt` (`868`), `PlaylistsScreen.kt` (`858`), `ErrorLogSheet.kt` (`806`), `NowPlayingPanels.kt` (`804`), `AudioTagWriter.kt` (`751`), `V6ToolSheets.kt` (`741`), `SonicBloomMediaLibraryTree.kt` (`741`), `LibraryUiStateComputer.kt` (`737`), `PlaybackController.kt` (`645`), `QueueBottomSheet.kt` (`626`), `AudioEffectManager.kt` (`625`), `MiniPlayerBar.kt` (`616`), `StudioCustomizationCards.kt` (`612`), `ListeningInsightsSheet.kt` (`601`), `SonicBloomPlaybackService.kt` (`583`), `AudioTrack.kt` (`578`), `CollectionDetailScreen.kt` (`560`), `SonicBloomModalHost.kt` (`557`), `LibraryCatalogDelegate.kt` (`531`), `MusicLibraryRepository.kt` (`523`), `NowPlayingScreen.kt` (`506`), `TrackDetailsDialog.kt` (`501`).
2. **AI Studio Platform Metadata Preserved:**
   - `metadata.json` preserves `MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API` per AI Studio platform requirements (unused by the offline app); `.env.example` contains only offline-first comments (no secrets).
3. **Container Scope for File-Tag Writeback:** `AudioTagWriter.kt`, `Mp4TagWriter.kt`, `OggTagWriter.kt`, and `WavTagWriter.kt` write text tags, lyrics, and embedded cover art across `.mp3` (ID3v2.4 + `APIC`), `.flac` (Vorbis Comment + `METADATA_BLOCK_PICTURE`), `.m4a`/`.mp4` (`moov/udta/meta/ilst` + `covr` + `stco`/`co64` adjustment), `.ogg`/`.opus` (`OggS` CRC-32 + Base64 `METADATA_BLOCK_PICTURE`), and `.wav` (`LIST/INFO` + `id3 ` `APIC`).
4. **Missing `9.json` Room Schema Snapshot:** `app/schemas/com.example.data.local.SonicBloomDatabase/` contains `1.json`–`8.json` and `10.json`; `RoomMigrationTest` validates `MIGRATION_8_9` + `MIGRATION_9_10` end-to-end against `8.json` and `10.json`.
5. **Crossfade Hardware AudioFX Handoff:** `AudioEffectManager.kt` guards `attachToAudioSession`, `setEnabled`, `setVirtualizerStrength`, and `setNormalizationEnabled` while suspended during crossfades and isolates per-effect resume failures (releasing broken handles and logging warnings via `AppErrorLogger`). Both `StereoBalanceAudioProcessor` DSP instances remain active throughout dual-deck fades.
6. **Android Lint (`lintDebug` → 0 errors, 42 warnings):** Remaining warnings are AGP/library update suggestions (`OldTargetApi`, `AndroidGradlePluginVersion`, `GradleDependency`, `NewerVersionAvailable`), `UnusedAttribute` for API 31+ sizing attributes in `sonicbloom_widget_info.xml`, `ExportedService` on `SonicBloomPlaybackService` (required for `MediaLibraryService`, guarded at runtime by `onGetSession` caller validation), and `IconLauncherShape` on full-bleed mipmaps.
7. **No On-Device Instrumentation Tests (`androidTest/`):** Real `MediaCodec` PCM decoding, `MediaStore.createWriteRequest` scoped-storage prompts, Bluetooth HAL AudioFX, physical Android Auto/Wear OS controller handshakes, real SAF persistable-permission expiry, and Compose GPU frame timing are verified via Robolectric/unit shadows or require manual device testing.

### Performance Concerns

- **Annotation, Tick & Browse Tree Isolation (Resolved):** `track_annotations` is decoupled into its own `StateFlow<Map<String, TrackAnnotation>>`, 250 ms position ticks are isolated to leaf hosts, and `SonicBloomMediaLibraryTree` memoizes both its recursive `FolderTreeBuilder` root and child lists keyed by snapshot identity.

---

## 10. Open Areas for Improvement

### 🚀 New Feature Ideas
1. **Per-Playlist / Per-Album Theme Preset Overrides:** Allow attaching any saved `ThemePresetBundle` accent/visualizer mood to a specific playlist or genre while listening.
2. **Scheduled Automatic Dark/AMOLED Night Window:** Automatically switch to AMOLED true-black or a chosen saved `ThemePresetBundle` between sunset and sunrise without needing location permissions.
3. **Interactive Live Preview Strip in `StudioThemePresetsCard`:** Render a miniature live mini-player + waveform bar preview inside the preset card before applying or exporting a `.json` bundle.
4. **Embedded ReplayGain Tag Writeback:** Extend `ReplayGainScanner` to optionally persist computed `REPLAYGAIN_TRACK_GAIN` / `REPLAYGAIN_ALBUM_GAIN` values back into `.mp3`/`.flac`/`.m4a`/`.ogg`/`.opus` headers.

### ✨ Existing-Feature Enhancements
5. **Drag-and-Drop Tab Reordering in `SettingsNavigationBarCard`:** Complement the accessible Up/Down buttons with direct drag handles for bottom navigation tab reordering.
6. **Batch Sidecar `.lrc` Export Across SAF Trees:** Export all user-edited Room lyrics as `<stem>.lrc` sidecar files into matching writable SAF trees in a single batch action with progress and Undo reporting.
7. **Custom Accent Color Hex Picker:** Add an optional custom primary/secondary accent color slot alongside the 6 built-in `StudioAccentPreset`s and Material You, serialized cleanly inside `ThemePresetBundle`.

### 🎨 UI Polish Opportunities
8. **Modularize Top Remaining >800-LOC Files:** Split `SonicBloomViewModel.kt`, `StereoBalanceAudioProcessor.kt`, `TracksScreen.kt`, `SonicBloomApp.kt`, `PreferencesRepository.kt`, `PlaylistsScreen.kt`, `ErrorLogSheet.kt`, and `NowPlayingPanels.kt` into focused sub-500-LOC modules.
9. **Lyrics Typography Live Sample Preview:** Add a two-line sample lyrics preview inside `SettingsTypographyAndLyricsCard` so scale, alignment, line spacing, and dimming updates read immediately without switching back to Now Playing.

### 🧭 UX Flow Improvements
10. **Theme Preset Quick-Share Intent:** Add a `Share preset (.json)` action using `FileProvider` alongside SAF save so custom themes can be sent directly to messaging or cloud-drive apps.
11. **SAF Directory Tree Match Hardening (`SidecarLrcWriter.kt`):** Add diagnostics/preview when a track sits in a nested subfolder of a persisted SAF tree whose provider uses opaque non-hierarchical document IDs.

### ⚡ Performance / Code-Quality Wins
12. **Add `androidTest/` Instrumentation Suite on Connected Hardware:** Exercise real `MediaCodec` PCM extraction, `MediaStore.createWriteRequest` writeback, Bluetooth AudioFX handoff, and Android Auto/Wear media controller connections on physical devices.
13. **Replace Deprecated `Virtualizer` & Media3 `seekToNextWindow` Calls:** Migrate `AudioEffectManager.kt` and `CrossfadeSafeForwardingPlayer.kt` off deprecated Java/Media3 APIs to reach zero compiler deprecation warnings.

---

## 11. Quick-Reference Cheat Sheet

| If you want to change… | Look at… |
| :--- | :--- |
| App name, strings, plurals, accessibility labels | `app/src/main/res/values/strings.xml`, `metadata.json`, `settings.gradle.kts` |
| App ID (`com.sonicbloom.player`), SDK versions, build variants, R8, signing | `app/build.gradle.kts`, `app/proguard-rules.pro`, `gradle/libs.versions.toml` |
| Permissions, Activity intents, Service/Auto, Widget/Tile/FileProvider | `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/file_paths.xml`, `automotive_app_desc.xml` |
| Theme colors, AMOLED, High Contrast, accent presets, Material You, shapes | `app/src/main/java/com/example/ui/theme/Color.kt`, `Theme.kt` |
| Fonts (`Syne`, `Plus Jakarta Sans`, `JetBrains Mono`, `Inter`, `Lora`) & text scale | `app/src/main/java/com/example/ui/theme/Type.kt`, `app/src/main/res/font/` |
| Studio customization models, built-in presets & JSON codec | `app/src/main/java/com/example/data/model/StudioCustomizationModels.kt`, `ui/util/ThemePresetCodec.kt`, `ui/viewmodel/ThemePresetDelegate.kt` |
| Studio raster artwork & adaptive launcher icons | `app/src/main/res/drawable-nodpi/`, `res/drawable/ic_launcher_*.xml`, `res/mipmap-*` |
| Navigation routes & arguments | `app/src/main/java/com/example/ui/navigation/SonicBloomRoutes.kt` |
| Root scaffold, dynamic nav bar/rail tabs, density provider, launchers, modals | `app/src/main/java/com/example/ui/SonicBloomApp.kt`, `SonicBloomNavGraph.kt`, `SonicBloomLaunchers.kt`, `SonicBloomModalHost.kt` |
| ViewModel `StateFlow`s, UI projection cache & delegates | `app/src/main/java/com/example/ui/viewmodel/SonicBloomViewModel.kt`, `LibraryCatalogDelegate.kt`, `LibraryPlaylistsDelegate.kt`, `LibraryTagsDelegate.kt`, `LibraryLyricsAndReplayGainDelegate.kt`, `PlaybackCommandsDelegate.kt`, `LibraryUiStateComputer.kt`, `EqualizerPreferencesDelegate.kt`, `ThemePresetDelegate.kt`, `ErrorLogDiagnosticsDelegate.kt` |
| Domain models & enums (`AudioTrack`, `AutoEqProfile`, `ThemePresetBundle`, `ErrorLogEntry`) | `app/src/main/java/com/example/data/model/AudioTrack.kt`, `StudioCustomizationModels.kt`, `ErrorLogModels.kt` |
| Room tables, DAOs, exported schemas & migrations (v1 → v10) | `app/src/main/java/com/example/data/local/Entities.kt`, `SonicBloomDao.kt`, `SonicBloomDatabase.kt`, `app/schemas/` |
| DataStore preferences (64 keys) & session snapshot keys | `app/src/main/java/com/example/data/local/PreferencesRepository.kt` |
| MediaStore scan, SAF import & stale pruning, ReplayGain, backup, waveform worker | `app/src/main/java/com/example/data/repository/MusicLibraryRepository.kt`, `MediaStoreScanner.kt`, `SafImporter.kt`, `LibraryMetadataStore.kt`, `LibraryEqAndSessionStore.kt`, `WaveformIndexer.kt`, `WaveformPreIndexWorker.kt`, `LibraryBackupManager.kt` |
| MP3/FLAC/M4A/OGG/Opus/WAV tag, lyrics, art writeback, ReplayGain & `.lrc` writer | `app/src/main/java/com/example/ui/util/AudioTagWriter.kt`, `Mp4TagWriter.kt`, `OggTagWriter.kt`, `WavTagWriter.kt`, `ReplayGainScanner.kt`, `SidecarLrcWriter.kt`, `AudioTagInspector.kt` |
| Equalizer sheet, interactive curve canvas, AutoEq route/BT bindings, DSP & routes | `app/src/main/java/com/example/ui/components/StudioEffectSheets.kt`, `EqualizerCurveCanvas.kt`, `EqualizerAutoEqSection.kt`, `EqualizerControlsSection.kt`, `EqualizerDspAndRoutesSection.kt` |
| Browse screen, Albums/Artists/Genres tabs, folder tree & two-pane detail | `app/src/main/java/com/example/ui/screens/BrowseScreen.kt`, `BrowseCatalogTabs.kt`, `BrowseFoldersTab.kt`, `BrowseTwoPaneDetail.kt` |
| Settings sheet, Theme Presets, Customization cards, Audio/Library & Tour dialog | `app/src/main/java/com/example/ui/components/StudioSettingsSheet.kt`, `StudioThemePresetsCard.kt`, `StudioCustomizationCards.kt`, `StudioSettingsAudioSection.kt`, `StudioSettingsLibrarySection.kt`, `StudioSettingsActionsAndDialogs.kt`, `AudioSetupTourDialog.kt` |
| Offline crash capture, redaction, cause classification & export | `app/src/main/java/com/example/diagnostics/AppErrorLogger.kt`, `data/repository/ErrorLogRepository.kt`, `ui/util/ErrorDiagnosticsEngine.kt`, `ui/components/ErrorLogSheet.kt` |
| ExoPlayer `MediaLibraryService`, Android Auto nested folder tree, crossfade, shake/route | `app/src/main/java/com/example/playback/SonicBloomPlaybackService.kt`, `PlaybackServiceLibraryCallbacks.kt`, `PlaybackServiceWidgetController.kt`, `SonicBloomMediaLibraryTree.kt`, `CrossfadeEngine.kt`, `CrossfadeSafeForwardingPlayer.kt`, `ShakeSkipDetector.kt`, `RouteObserver.kt` |
| Playback queue, Sleep/A–B coordinators, delegates, checkpointing, infinite radio | `app/src/main/java/com/example/playback/PlaybackController.kt`, `PlaybackRouteDelegate.kt`, `PlaybackSessionSyncDelegate.kt`, `PlaybackStateMapper.kt`, `QueueCoordinator.kt`, `SleepTimerCoordinator.kt`, `SessionCheckpointStore.kt` |
| Lock-free parametric AutoEq RBJ + 10-band DSP, stereo width/balance/mono, VU/FFT | `app/src/main/java/com/example/playback/StereoBalanceAudioProcessor.kt`, `ui/util/AutoEqParser.kt` |
| Android hardware EQ, BassBoost, Virtualizer, LoudnessEnhancer, device profiles | `app/src/main/java/com/example/playback/AudioEffectManager.kt` |
| Home sections, onboarding/recovery card & Quick Resume radial ambient glow | `app/src/main/java/com/example/ui/screens/HomeScreen.kt`, `HomeHeroAndQuickResume.kt`, `HomeLibraryAccessCard.kt`, `HomeCatalogSections.kt` |
| Now Playing stage, visualizer, controls, lyrics, seek-bar styles, mini-player | `app/src/main/java/com/example/ui/screens/NowPlayingScreen.kt`, `NowPlayingHeaderBar.kt`, `NowPlayingStageContent.kt`, `NowPlayingTransportControls.kt`, `NowPlayingAuxiliarySections.kt`, `ui/components/NowPlayingV6Stage.kt`, `NowPlayingVisualizer.kt`, `NowPlayingPanels.kt`, `MiniPlayerBar.kt` |
| Queue + Workspaces, Sleep/Speed dialogs, Track tags/details, Playlist pickers | `app/src/main/java/com/example/ui/components/QueueBottomSheet.kt`, `QueueWorkspacesStrip.kt`, `SleepAndSpeedDialogs.kt`, `TrackActionSheets.kt`, `TrackDetailsDialog.kt`, `PlaylistPickerDialogs.kt` |
| Library empty-state illustrations, filter recovery chips & batch selection bar | `app/src/main/java/com/example/ui/components/LibraryFeedbackComponents.kt` |
| Smart rule builder, Home customizer, Lyrics sync studio, Bookmarks, Duplicates | `app/src/main/java/com/example/ui/components/SmartPlaylistBuilderSheet.kt`, `LyricsSyncStudioSheet.kt`, `V7StudioSheets.kt`, `V6ToolSheets.kt` |
| Pure codecs & analyzers (ThemePreset, AutoEq, LRC, M3U, ReplayGain, Waveform, Backup) | `app/src/main/java/com/example/ui/util/*.kt` |
| Home-screen widget & Quick Settings tile | `app/src/main/java/com/example/widget/SonicBloomWidgetProvider.kt`, `res/layout/widget_sonicbloom*.xml`, `playback/SonicBloomTileService.kt` |
| Automated tests (JVM + Robolectric, 25 suites / 215 tests) | `app/src/test/java/com/example/*.kt` |

---

## How to Use This Document

Read sections **1–6** for context, then jump to section **10** to pick an improvement area. Use section **11** to locate the exact files to inspect before making edits, and verify any changes using the build, lint, and offline Robolectric test commands in section **7**.
