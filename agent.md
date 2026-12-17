# SonicBloom — Codebase Architecture & Engineering Guide

> **Note for AI Agents:** This document is a complete, self-contained technical reference for the **SonicBloom** Android codebase. Every file path, symbol name, route, database column, color value, resource name, and build command below is derived directly from the repository on disk.

---

## 1. Project Overview

- **App Name:** SonicBloom (`app/src/main/res/values/strings.xml` → `app_name = "SonicBloom"`, `settings.gradle.kts` → `rootProject.name = "SonicBloom"`, `metadata.json` → `"name": "SonicBloom"`).
- **One-Line Description:** An offline-first Android local audio player built with Kotlin, Jetpack Compose (Material 3), Media3 ExoPlayer, and a custom real-time PCM DSP engine.
- **Long Description:** SonicBloom scans local device audio via Android `MediaStore` and imports user-selected files or whole directory trees via Storage Access Framework (`OpenMultipleDocuments`, `OpenDocumentTree`, and `ACTION_VIEW` intents). It wraps Media3 `ExoPlayer` and `MediaSessionService` with dual-player crossfading, zero-gap same-album transitions, soft resume fade-in, a custom 10-band biquad DSP equalizer (`31 Hz–16 kHz`) + stereo width/balance/mono/preamp processor, hardware `Equalizer`/`BassBoost`/`Virtualizer`/`LoudnessEnhancer` session effects, per-output-route (`SPEAKER` / `WIRED` / `BLUETOOTH`) EQ profiles, synced `.lrc` & embedded ID3/Vorbis/MP4 lyrics with a tap-to-sync LRC studio, real `MediaCodec` PCM waveform extraction, track & album ReplayGain loudness leveling, A–B section looping, timestamp bookmarks, star ratings & mood tags, rule-based custom smart playlists, listening activity heatmaps/streaks, an interactive Drive Mode overlay, size-responsive home-screen AppWidgets, Quick Settings tile, dynamic shortcuts, and an offline privacy-redacted crash & error diagnostics logger.
- **Problem It Solves & Target Users:** Targets Android listeners with local MP3, FLAC, M4A/AAC, WAV, and OGG/Opus libraries (and long mixes/podcasts) who want studio-grade DSP tuning, non-destructive tag/artwork curation, smart mixes, tactile playback gestures, and offline privacy without streaming accounts or ads.
- **Current Stage:** Feature-complete **pre-production release candidate**. Core playback, DSP, Room v8 persistence (16 entities including transactional session queue/history), structural-vs-volatile catalog/insights projection caching, offline crash/error diagnostics, guided SAF folder tree import, queue pinning/quick-staging with undo snackbars, live equalizer frequency curve preview, adaptive phone/landscape/tablet layouts, bespoke Nocturnal Studio artwork & adaptive launcher mipmaps, and **153 local JVM/Robolectric unit tests across 16 suites** are implemented and passing; template identifiers (`applicationId = "com.example"`) and several large (>500-line) source files remain before store release.

### Repository Layout at a Glance

```text
/
├── .aistudio/                         # AI Studio environment metadata and artifacts
├── .build-outputs/                    # Cached debug APK output directory (contains app-debug.apk)
├── .env.example                       # Secrets Gradle Plugin template (only commented GEMINI_API_KEY; unused)
├── .gitignore                         # Standard Gradle/Android Studio/env ignores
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
    ├── build.gradle.kts               # :app config, signingConfigs, KSP, Secrets plugin, R8 release shrink, deps
    ├── proguard-rules.pro             # R8 / ProGuard keep rules (kotlinx-serialization, Room, Media3, FileProvider, Diagnostics)
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── java/com/example/
        │   │   ├── SonicBloomApplication.kt  # Manual DI AppContainer + AppErrorLogger install
        │   │   ├── MainActivity.kt           # Edge-to-edge host, ACTION_VIEW, dynamic shortcuts
        │   │   ├── data/                     # Domain models, Room DB (v8), DataStore prefs, repositories
        │   │   ├── diagnostics/              # AppErrorLogger (uncaught crash handler + non-fatal capture)
        │   │   ├── playback/                 # Media3 service, controller, PCM DSP processor, AudioFX, QS tile
        │   │   ├── ui/                       # Theme, routes, root shell/launchers/navgraph, 7 screens, 16 component files, 14 utils, 4 viewmodel files
        │   │   └── widget/                   # RemoteViews home-screen AppWidget provider
        │   └── res/                          # Adaptive icons & mipmap PNGs, bundled fonts (.ttf), raster studio art (drawable-nodpi), widget XML, strings, themes
        └── test/
            └── java/com/example/             # 16 JVM/Robolectric test suites (153 @Test methods total)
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
| Audio Engine | AndroidX Media3 (`exoplayer`, `session`, `common`) | `1.5.1` | ExoPlayer playback, `MediaSessionService`, `MediaController`, `BaseAudioProcessor` |
| Local Database | AndroidX Room (`runtime`, `ktx`, `compiler`) | `2.7.0` | SQLite persistence (`sonicbloom_library.db`, 16 entities, v8) |
| Key-Value Prefs | AndroidX DataStore Preferences | `1.1.7` | User settings & last playback session snapshot (`sonicbloom_prefs`) |
| Image Loading | Coil (`io.coil-kt:coil-compose`) | `2.7.0` | Async album art loading, disk cache, palette extraction |
| Testing | JUnit 4, Robolectric, Coroutines Test, Compose UI Test, AndroidX Test (`core`, `junit`, `runner`), Espresso | `4.13.2` / `4.16.1` / `1.10.2` / `1.7.0` / `1.3.0` / `3.7.0` | Local JVM unit tests & Robolectric UI/DB tests |
| Linting / Formatting | Android Lint (`lintDebug`), Kotlin official style (`kotlin.code.style=official`) | Built into AGP/Kotlin | Static checks (no ktlint/detekt configured) |
| Backend / Cloud | **None** | — | 100% offline/on-device (`metadata.json` preserves `MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API` per platform rule, unused) |

**Styling Approach:** Pure Jetpack Compose Material 3 (`MaterialTheme`) defined in `app/src/main/java/com/example/ui/theme/` (`Color.kt`, `Theme.kt`, `Type.kt`), minimal XML window themes (`res/values/themes.xml`, `res/values-night/themes.xml`), and size-responsive XML RemoteViews widget layouts (`res/layout/widget_sonicbloom.xml`, `widget_sonicbloom_compact.xml`, `widget_sonicbloom_expanded.xml`).

---

## 3. Architecture

SonicBloom uses a **manual-DI MVVM + Repository + Foreground `MediaSessionService`** architecture. `AppContainer` inside `SonicBloomApplication` creates singletons at process startup and passes them into `SonicBloomViewModel.provideFactory(container)`.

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
|   NavGraph + ModalHost +      |     |   (MediaSessionService, Dual      |
|   SharedTransitionLayout +    |     |    ExoPlayer, Crossfade, Shake)   |
|   7 Screens + 18 Modals       |     +-----------------+-----------------+
+---------------+---------------+                       |
                | StateFlow / UiEvent                   ^
                v                                       | MediaController
+-------------------------------+     +-----------------+-----------------+
|   SonicBloomViewModel         |---->|        PlaybackController         |
|   (+ EqualizerPreferences &   |     | (Queue, History, A-B loop, Sleep  |
|    ErrorLogDiagnostics        |     |  timer, Output route detection)   |
|    delegates + StateComputer) |     +--------+-----------------+--------+
+-------+---------------+-------+              |                 |
        |               |                      v                 v
        |               |         +-------------------+ +-----------------+
        |               |         | AudioEffectManager| | StereoBalance   |
        |               |         | (Session Eq, BB,  | | AudioProcessor  |
        |               |         |  Virt, Loudness,  | | (10-band Biquad |
        |               |         |  Route profiles)  | |  DSP, Width, VU)|
        |               |         +-------------------+ +-----------------+
        v               v
+---------------+   +-------------------------------------------+
| Preferences   |   | MusicLibraryRepository & ErrorLogRepository|
| Repository    |   | + AppErrorLogger (Crash/Non-fatal capture,|
| (DataStore)   |   |   MediaStore scan, Waveforms, Lyrics, M3U)|
+---------------+   +---------------------+---------------------+
                                          |
                                          v
                           +-----------------------------+
                           |  SonicBloomDatabase (Room)  |
                           |  16 Entities / SonicBloomDao|
                           +-----------------------------+
```

### Business Logic vs. UI vs. Data Layer

- **UI Layer (`app/src/main/java/com/example/ui/`):**
  - Shell & wiring: `SonicBloomApp.kt`, `SonicBloomNavGraph.kt`, `SonicBloomLaunchers.kt`, `SonicBloomModalHost.kt`.
  - 7 primary screens/overlays (`ui/screens/`): `HomeScreen.kt`, `TracksScreen.kt`, `BrowseScreen.kt`, `PlaylistsScreen.kt`, `CollectionDetailScreen.kt`, `NowPlayingScreen.kt`, `DriveModeScreen.kt`.
  - 16 modular component files (`ui/components/`): render `LibraryUiState`, `PlaybackUiState`, and `EqualizerState` via `collectAsStateWithLifecycle()`, firing ViewModel callbacks and receiving one-shot `UiEvent.ShowMessage` (including interactive **Undo** actions) through a root `SnackbarHost`.
- **ViewModel & Pure Domain Logic (`ui/viewmodel/` & `ui/util/`):**
  - `SonicBloomViewModel.kt` combines Room flows, DataStore preferences, and debounced (`180 ms`) search/filter/sort `MutableStateFlow`s via `LibraryUiStateComputer.kt` (backed by `LibraryProjectionCache`, separating `StructuralCatalogSnapshot`, `BaseSlicesSnapshot`, and `InsightsSnapshot` so single-track rating/mood/resume/waveform updates or search/filter/sort/theme edits avoid recomputing album/artist/folder groupings or analytics).
  - Delegates isolate EQ route/preset persistence (`EqualizerPreferencesDelegate.kt`) and diagnostics/error triage (`ErrorLogDiagnosticsDelegate.kt`).
  - `ui/viewmodel/SonicBloomViewModel.kt` also derives `dynamicColors` (`Dispatchers.IO`), `currentWaveform`, `currentTrackLyrics`, `currentTrackBookmarks`, `globalSearchResults`, and `duplicateGroups`, and manages thermal/battery-aware idle background waveform pre-indexing (`isBackgroundIndexingConstrained()`).
  - `ui/util/` houses 14 pure-Kotlin helpers/codecs (`ArtworkColorExtractor.kt`, `AudioTagInspector.kt`, `DuplicateTrackFinder.kt`, `ErrorDiagnosticsEngine.kt`, `FolderTreeBuilder.kt`, `Formatters.kt`, `LibraryBackupCodec.kt`, `ListeningAnalytics.kt`, `LyricsParser.kt`, `LyricsSyncCodec.kt`, `M3uPlaylistCodec.kt`, `RadioMixGenerator.kt`, `SmartPlaylistEvaluator.kt`, `WaveformExtractor.kt`).
- **Playback & DSP Layer (`app/src/main/java/com/example/playback/`):**
  - `SonicBloomPlaybackService.kt`: Exported `MediaSessionService` (`foregroundServiceType="mediaPlayback"`) managing dual `ExoPlayer` instances (`activePlayer` / `stagingPlayer`), crossfade ramping, `SensorManager.TYPE_ACCELEROMETER` shake-to-skip, `AudioDeviceCallback` route detection, Bluetooth connect auto-play, soft resume fade-in, custom media notification buttons (`Favorite`, `Repeat`), and AppWidget intent actions.
  - `PlaybackController.kt`: Binds via `MediaController` (`SessionToken`), maintains the queue/pinned track IDs/history, undoable queue snapshot/reinsertion (`restoreQueueSnapshot`, `reinsertQueueTrack`), A–B loop wrap polling (`120 ms` / `250 ms`), sleep timer countdown/fade-out/auto-bookmark, infinite radio continuation (`RadioMixGenerator`), and 5-second session checkpoints.
  - `StereoBalanceAudioProcessor.kt`: Extends Media3 `BaseAudioProcessor` (`@OptIn(UnstableApi::class)`) for `ENCODING_PCM_16BIT` and `ENCODING_PCM_FLOAT` streams with 10-band peaking biquads, preamp, stereo balance, mid/side stereo width (`0.0f..2.0f`), mono downmix, `tanh` headroom limiting, and real-time stereo VU + 16-band Goertzel metering (`AtomicReference<AudioMeterSnapshot>`).
  - `AudioEffectManager.kt`: Binds Android `Equalizer`, `BassBoost`, `Virtualizer`, and `LoudnessEnhancer` to ExoPlayer's `audioSessionId` and syncs DSP/output-route profiles.
- **Data & Diagnostics Layer (`data/` & `diagnostics/`):**
  - `MusicLibraryRepository.kt`: Reconciles `MediaStore` audio queries with SAF-imported tracks and Room overrides/annotations/waveforms/lyrics/queue tables.
  - `PreferencesRepository.kt`: Manages DataStore preferences (`sonicbloom_prefs`) and legacy session fallback.
  - `AppErrorLogger.kt` + `ErrorLogRepository.kt` + `ErrorDiagnosticsEngine.kt`: Privacy-redacting uncaught crash & non-fatal error capture (`error_logs`, max 500 entries / 30 days) with 15-step breadcrumbs and likely-cause classification.

### Entry Points

1. `SonicBloomApplication` (`app/src/main/java/com/example/SonicBloomApplication.kt`): Builds `AppContainer` and installs `AppErrorLogger`.
2. `MainActivity` (`app/src/main/java/com/example/MainActivity.kt`): Edge-to-edge host (`SonicBloomTheme` + `SonicBloomApp`), handles `Intent.ACTION_VIEW` (`audio/*`) and dynamic launcher shortcuts (`SHORTCUT_PLAY_FAVORITES`, `SHORTCUT_SHUFFLE_ALL`, `SHORTCUT_DRIVE_MODE`).
3. `SonicBloomPlaybackService` (`app/src/main/java/com/example/playback/SonicBloomPlaybackService.kt`): Exported `MediaSessionService` handling background audio, notification actions, and widget actions (`ACTION_WIDGET_PLAY_PAUSE`, `ACTION_WIDGET_NEXT`, `ACTION_WIDGET_PREVIOUS`).
4. `SonicBloomWidgetProvider` (`app/src/main/java/com/example/widget/SonicBloomWidgetProvider.kt`): Size-responsive home-screen `AppWidgetProvider` (`COMPACT`, `STANDARD`, `EXPANDED`).
5. `SonicBloomTileService` (`app/src/main/java/com/example/playback/SonicBloomTileService.kt`): Android Quick Settings `TileService`.

---

## 4. Features (Current)

| # | Feature | Primary Files | Status |
| :--- | :--- | :--- | :--- |
| 4.1 | MediaStore Scanning & SAF File/Folder Import | `MusicLibraryRepository.kt`, `SonicBloomLaunchers.kt`, `HomeScreen.kt` | ✅ Working |
| 4.2 | Dual-Player Media3 Playback, Crossfade & Zero-Gap Album Mode | `SonicBloomPlaybackService.kt`, `PlaybackController.kt`, `NowPlayingScreen.kt` | ✅ Working |
| 4.3 | 10-Band Biquad DSP, Live Frequency Curve & Hardware AudioFX | `StereoBalanceAudioProcessor.kt`, `AudioEffectManager.kt`, `StudioEffectSheets.kt` | ✅ Working |
| 4.4 | Real PCM Waveform Extraction, ReplayGain (Track/Album) & Normalization | `WaveformExtractor.kt`, `AudioTagInspector.kt`, `NowPlayingPanels.kt` | ✅ Working |
| 4.5 | Queue Pinning, Staging, Undo Snackbars, History & Infinite Radio | `PlaybackController.kt`, `QueueBottomSheet.kt`, `SonicBloomViewModel.kt`, `RadioMixGenerator.kt` | ✅ Working |
| 4.6 | Long-Track Auto-Resume & Timestamp Bookmarks | `PlaybackController.kt`, `V6ToolSheets.kt`, `NowPlayingScreen.kt` | ✅ Working |
| 4.7 | A–B Section Loop & Sleep Timer (Countdown + Fade-Out + Auto-Bookmark) | `PlaybackController.kt`, `SleepAndSpeedDialogs.kt` | ✅ Working |
| 4.8 | Embedded/LRC Lyrics Viewer & Tap-to-Sync LRC Studio | `LyricsParser.kt`, `LyricsSyncCodec.kt`, `NowPlayingPanels.kt`, `V7StudioSheets.kt` | ✅ Working |
| 4.9 | Multi-Tab Catalog Browser (Albums, Artists, Folder Tree, Genres) | `BrowseScreen.kt`, `CollectionDetailScreen.kt`, `FolderTreeBuilder.kt` | ✅ Working |
| 4.10 | Custom Playlists (Undo Delete/Remove), Smart Mixes, Custom Rules & M3U | `PlaylistsScreen.kt`, `SmartPlaylistEvaluator.kt`, `M3uPlaylistCodec.kt`, `V7StudioSheets.kt` | ✅ Working |
| 4.11 | Metadata Overrides, Custom Art, Ratings, Moods & Duplicate Finder | `TrackActionSheets.kt`, `V6ToolSheets.kt`, `DuplicateTrackFinder.kt`, `ArtworkColorExtractor.kt` | ✅ Working |
| 4.12 | Global Search, Listening Insights (Heatmap/Streaks) & JSON Backup | `GlobalSearchSheet.kt`, `ListeningInsightsSheet.kt`, `ListeningAnalytics.kt`, `LibraryBackupCodec.kt` | ✅ Working |
| 4.13 | Nocturnal Artwork, Gestural MiniPlayer/NowPlaying, Drive Mode, Widget, QS Tile | `MiniPlayerBar.kt`, `NowPlayingV6Stage.kt`, `DriveModeScreen.kt`, `SonicBloomWidgetProvider.kt`, `SonicBloomTileService.kt` | ✅ Working |
| 4.14 | Offline Error Log & Crash Diagnostics | `AppErrorLogger.kt`, `ErrorDiagnosticsEngine.kt`, `ErrorLogRepository.kt`, `ErrorLogSheet.kt` | ✅ Working |

### 4.1 MediaStore Scanning & SAF Audio File/Folder Import
- **Summary:** Discovers local audio files via `MediaStore` and imports standalone audio files or entire SAF directory trees (`OpenDocumentTree`), plus external `ACTION_VIEW` intents.
- **User Behavior:** Grant `READ_MEDIA_AUDIO` (API 33+) or `READ_EXTERNAL_STORAGE` (API ≤ 32), rescan library, import individual/multiple files (`OpenMultipleDocuments`) or whole folders (`importAudioFolderTree` via `OpenDocumentTree` with recursive folder traversal), filter out tracks shorter than `minTrackDurationSec`, and exclude folders from scans.
- **Files Involved:** `MusicLibraryRepository.kt`, `SonicBloomLaunchers.kt`, `SonicBloomApp.kt`, `HomeScreen.kt`, `TracksScreen.kt`, `StudioSettingsSheet.kt`.
- **Data / APIs:** `ContentResolver` (`MediaStore.Audio.Media.EXTERNAL_CONTENT_URI`, `MediaStore.Audio.Albums`), `takePersistableUriPermission`, `DocumentFile` / tree URI queries, `MediaMetadataRetriever`, `ImportedTrackEntity`.
- **Edge Cases & Limitations:** `ACTION_VIEW` intents targeting non-persistable third-party `content://` URIs cannot persist across restarts (`SecurityException` handled via `runCatching`); SAF folder imports index children up to safety bounds (`MAX_TREE_IMPORT_FILES`).
- **Status:** ✅ Working

### 4.2 Dual-Player Media3 Playback, Crossfade & Zero-Gap Album Mode
- **Summary:** Background Media3 playback with MediaSession notification controls, dual-player crossfade, same-album gapless transitions, and soft resume fade-in.
- **User Behavior:** Play/pause, skip next/previous, scrub timeline or waveform, cycle Repeat (`OFF`, `ALL`, `ONE`), toggle Shuffle, configure 1–12 s crossfade, bypass crossfade between consecutive tracks of the same album (`zeroGapAlbumMode`), apply 350 ms volume ramp on resume (`softResumeFadeIn`), tune speed (`0.5x–2.0x`), pitch (`0.5x–2.0x`), skip-silence, or shake device to skip (`shakeToSkipEnabled`).
- **Files Involved:** `SonicBloomPlaybackService.kt`, `PlaybackController.kt`, `NowPlayingScreen.kt`, `SleepAndSpeedDialogs.kt` (`PlaybackSpeedDialog`).
- **Data / APIs:** Media3 `ExoPlayer`, `MediaSession`, `PlaybackParameters`, `SensorManager.TYPE_ACCELEROMETER`, `PlayerPreferences`.
- **Edge Cases & Limitations:** `shouldSkipCrossfadeForAlbum` excludes `"Single / Unknown Album"` so unrelated singles still crossfade; crossfade swaps `activePlayer` and `stagingPlayer` after volume ramping.
- **Status:** ✅ Working

### 4.3 Real-Time 10-Band Biquad DSP, Live Curve Preview & Hardware AudioFX
- **Summary:** Dual-layer audio processing combining a custom PCM biquad engine with Android `audiofx` session effects, a live Bezier response curve preview, and per-output-route profiles.
- **User Behavior:** Toggle global EQ, select 6 built-in presets (`Flat`, `Bass Boost`, `Acoustic`, `Electronic`, `Vocal`, `Late Night`) or save/delete custom presets, adjust 5-band hardware EQ + Bass Boost + Virtualizer, tune 10-band DSP (`31 Hz–16 kHz`) with haptic zero-crossing detents and tap-to-reset dB pills, inspect the real-time logarithmic `EqualizerCurvePreview` (`eq_frequency_curve` showing both active DSP curve and preamp offset), set Preamp (`-12..+12 dB`), Stereo Balance (`L/R`), Stereo Width (`0.0x–2.0x`), Mono Downmix, and auto-switch profiles across `SPEAKER`, `WIRED`, and `BLUETOOTH`.
- **Files Involved:** `StereoBalanceAudioProcessor.kt`, `AudioEffectManager.kt`, `StudioEffectSheets.kt` (`EqualizerBottomSheet`, `EqualizerCurvePreview`), `EqualizerPreferencesDelegate.kt`, `PlaybackController.kt`, `Entities.kt` (`CustomEqPresetEntity`, `DeviceEqProfileEntity`).
- **Data / APIs:** Media3 `BaseAudioProcessor`, `android.media.audiofx.{Equalizer, BassBoost, Virtualizer, LoudnessEnhancer}`, `AudioManager.registerAudioDeviceCallback`.
- **Edge Cases & Limitations:** `StereoBalanceAudioProcessor` processes `ENCODING_PCM_16BIT` and `ENCODING_PCM_FLOAT`; other encodings pass through untouched. Hardware `Equalizer`/`Virtualizer` availability depends on device/emulator audio HAL (`statusMessage` explains unavailability when hardware bands fail to initialize).
- **Status:** ✅ Working

### 4.4 Real PCM Waveform Extraction, ReplayGain (Track & Album) & Normalization
- **Summary:** Decodes local audio via `MediaCodec` into 56-bucket RMS waveforms, parses track & album ReplayGain/R128 tags, and drives `LoudnessEnhancer`.
- **User Behavior:** Interactive `WaveformScrubber` on `NowPlayingScreen` with drag-scrub haptic detents, `volumeNormalizationEnabled` toggle, **ReplayGain Album Mode** toggle (`replayGainAlbumMode`) for shared album loudness, and thermal/battery-aware background waveform pre-indexing (`isPreIndexingWaveforms`).
- **Files Involved:** `WaveformExtractor.kt`, `AudioTagInspector.kt`, `MusicLibraryRepository.kt`, `SonicBloomViewModel.kt`, `StudioSettingsSheet.kt`, `NowPlayingPanels.kt`.
- **Data / APIs:** `MediaExtractor`, `MediaCodec`, `WaveformPeakEntity` cache (`fileSignature` invalidates stale peaks), `AudioTagInspector.extractReplayGainSummaryFromBytes`, `WaveformExtractor.resolveAlbumOrTrackGainDb`.
- **Edge Cases & Limitations:** Falls back to deterministic hash-seeded `WaveformExtractor.fallbackAmplitudes` if `MediaCodec` cannot decode a file or in Robolectric JVM tests; `AudioTagInspector` scans up to 256 KB header bytes for ID3v2 `TXXX` (`REPLAYGAIN_TRACK_GAIN` / `REPLAYGAIN_ALBUM_GAIN` / `RVA2_*`) and Vorbis/Opus (`REPLAYGAIN_*` / `R128_*`).
- **Status:** ✅ Working

### 4.5 Queue Management, Pinning, Staging, Undo Snackbars, History & Infinite Radio
- **Summary:** Interactive play queue with drag-to-reorder, track pinning, quick staging actions, one-tap Undo snackbars on queue removals/clears, session history, and infinite radio auto-mix.
- **User Behavior:** Reorder queue items via drag handles (with reorder haptic ticks), pin/unpin tracks (`Pinned` badge), trigger row actions (`Play next`, `Move to end`, `Move up`, `Move down`), clear only unpinned non-current tracks (`Unpinned`), clear all or remove items with **Undo** snackbars (`restoreQueueSnapshot` / non-glitching `reinsertQueueTrack` for non-current items), save queue as a playlist, replay `queueHistory`, or toggle `infiniteRadioEnabled`.
- **Files Involved:** `PlaybackController.kt`, `QueueBottomSheet.kt`, `SonicBloomViewModel.kt`, `RadioMixGenerator.kt`.
- **Data / APIs:** Media3 `MediaController` timeline, `PlaybackUiState.pinnedTrackIds`, Room `queue_entries` (`SessionQueueEntryEntity` via `saveSessionQueue`/`getSessionQueueSnapshot`, with legacy DataStore fallback), plus `PreferencesRepository` index/position snapshot.
- **Edge Cases & Limitations:** Clearing/removing the *currently active* track uses full `restoreQueueSnapshot` on Undo (which restarts/seeks that item), whereas removing any non-playing track uses `reinsertQueueTrack` without interrupting current playback.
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
- **Files Involved:** `PlaybackController.kt` (`AbLoopCoordinator`, sleep timer coroutine), `NowPlayingScreen.kt`, `SleepAndSpeedDialogs.kt` (`SleepTimerDialog`).
- **Data / APIs:** `PlaybackUiState.loopStartMs`/`loopEndMs`/`sleepTimer`, `PreferencesRepository` (`sleepTimerFadeOut`, `sleepTimerAutoBookmark`).
- **Edge Cases & Limitations:** Minimum loop span enforced (`AbLoopCoordinator.MIN_SPAN_MS = 500L`); fade-out pauses cleanly and resets volume to `1.0f`.
- **Status:** ✅ Working

### 4.8 Lyrics Viewer & Tap-to-Sync LRC Studio
- **Summary:** Reads embedded ID3/Vorbis/MP4 lyrics or external `.lrc` files, provides synced auto-scrolling lyrics with timing offset nudge, and includes a Tap-to-Sync LRC studio.
- **User Behavior:** Toggle Lyrics stage or tablet side pane, tap any synced line to seek, import `.lrc`/`.txt`, nudge timing (`±250 ms`, `-30s..+30s`), or launch `LyricsSyncStudioSheet` to edit text, stamp timestamps per line (`Stamp Next Line`) with local undo, save to Room, or export `.lrc`.
- **Files Involved:** `LyricsParser.kt`, `LyricsSyncCodec.kt`, `NowPlayingPanels.kt`, `V7StudioSheets.kt` (`LyricsSyncStudioSheet`), `MusicLibraryRepository.kt`.
- **Data / APIs:** Room `TrackLyricsEntity`, SAF `OpenDocument` / `CreateDocument("text/plain")`.
- **Edge Cases & Limitations:** Edited lyrics persist in Room (`track_lyrics`) rather than rewriting tags inside external audio files.
- **Status:** ✅ Working

### 4.9 Library Browsing (Albums, Artists, Hierarchical Folders, Genres) & Detail Views
- **Summary:** Multi-tab catalog browser supporting wide-screen list–detail split panes, subfolder breadcrumbs, and batch operations.
- **User Behavior:** Browse `Albums`, `Artists`, `Folders` (recursive directory tree via `FolderTreeBuilder` with breadcrumb trail), and `Genres`; filter catalog; open `CollectionDetailScreen` for disc/track badge sorting, Play/Shuffle, `.m3u` export, drag-reorder, and multi-select batch bar.
- **Files Involved:** `BrowseScreen.kt`, `CollectionDetailScreen.kt`, `FolderTreeBuilder.kt`, `SonicBloomRoutes.kt`.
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

### 4.11 Metadata Overrides, Custom Cover Art, Ratings, Mood Tags & Duplicate Finder
- **Summary:** Non-destructive tag & artwork overrides, 1–5 star ratings, mood tags, and duplicate audio cleanup.
- **User Behavior:** Edit single/batch tags (Title, Artist, Album, Genre, Year), rate tracks 1–5 stars, attach/remove mood chips, assign custom cover art via `PickVisualMedia`, and scan duplicates (`DuplicateTracksSheet`) with codec/bitrate/sample-rate comparison, reclaimable MB summary, `"Select Lower-Quality"`, batch folder hiding, and confirmed deletion (`MediaStore.createDeleteRequest` on API 30+ and Room cleanup for SAF-imported copies).
- **Files Involved:** `TrackActionSheets.kt`, `V6ToolSheets.kt`, `DuplicateTrackFinder.kt`, `MusicLibraryRepository.kt`, `SonicBloomLaunchers.kt`, `ArtworkColorExtractor.kt`.
- **Data / APIs:** Room `TrackMetadataOverrideEntity`, `TrackAnnotationEntity`; `MediaStore.createDeleteRequest`; internal files (`filesDir/custom_art/`).
- **Edge Cases & Limitations:** Tag/cover edits persist in Room/app storage rather than modifying audio file binaries on shared storage.
- **Status:** ✅ Working

### 4.12 Global Search, Listening Insights & JSON Backup/Restore
- **Summary:** Unified cross-catalog search, listening activity heatmap/streaks dashboard, and full JSON metadata backup/restore.
- **User Behavior:** Search tracks/albums/artists/genres/playlists with recent query history chips; view plays, listening hours, 7-day bar chart, 12-week heatmap, current/longest day streaks, top tracks/artists, and codec share; export/restore `sonicbloom_backup.json`.
- **Files Involved:** `GlobalSearchSheet.kt`, `ListeningInsightsSheet.kt`, `ListeningAnalytics.kt`, `LibraryBackupCodec.kt`, `MusicLibraryRepository.kt`.
- **Data / APIs:** `kotlinx.serialization.json.Json`, Room `DailyListeningStatEntity`, SAF JSON launchers.
- **Edge Cases & Limitations:** `SonicBloomBackupV1` preserves metadata/playlists/EQ/annotations/stats referenced by track ID rather than raw audio files.
- **Status:** ✅ Working

### 4.13 Visual Studio Polish, Gestural Controls, Drive Mode, Widget, QS Tile & Shortcuts
- **Summary:** Nocturnal Studio raster artwork (`generate_image`), dynamic palette extraction, gestural MiniPlayer & Now Playing stage (`Cover` / `Vinyl` / `Spectrum`), Drive Mode, Home customization, multi-tier AppWidgets, Quick Settings tile, and dynamic shortcuts.
- **User Behavior:** Switch Theme (`SYSTEM`, `LIGHT`, `DARK`), toggle Material You or 6 Studio Accent Presets, reorder/hide Home sections, scrub or swipe `MiniPlayerBar` (swipe horizontally to skip, swipe up to open Now Playing, scrub bar with haptic detents), drag down Now Playing header/stage to dismiss, swipe Now Playing stage left/right to skip tracks, inspect compact landscape (`np_compact_landscape`) or tablet two-pane (`np_tablet_two_pane`) views, launch `DriveModeScreen`, control playback from size-responsive home-screen widgets or QS Tile.
- **Files Involved:** `Theme.kt`, `HomeScreen.kt`, `NowPlayingScreen.kt`, `NowPlayingV6Stage.kt`, `MiniPlayerBar.kt`, `DriveModeScreen.kt`, `LibraryFeedbackComponents.kt`, `SonicBloomWidgetProvider.kt`, `SonicBloomTileService.kt`, `MainActivity.kt`.
- **Data / APIs:** `SharedTransitionLayout` (`np_container`, `np_artwork`), `VelocityTracker`, `LocalHapticFeedback`, `RemoteViews` (`COMPACT` / `STANDARD` / `EXPANDED`), `TileService`, `ShortcutManagerCompat`.
- **Edge Cases & Limitations:** `LiveAudioMeter` rests at idle when paused; `SonicBloomWidgetProvider` falls back to `R.drawable.img_widget_vinyl_art` when no album cover resolves.
- **Status:** ✅ Working

### 4.14 Offline Error Log & Crash Diagnostics
- **Summary:** Automatic offline capture, privacy redaction, cause classification, triage workflow, and redacted export/sharing for crashes and non-fatal errors.
- **User Behavior:** Open Settings → **Diagnostics & Error Log** card (shows live unresolved badge), filter by severity/status/cause or search, inspect telemetry (`Timestamp`, `App Version`, `Device Model`, `OS Version`, `Steps to Reproduce`, redacted stack trace), toggle status, delete/clear resolved/clear all logs, copy to clipboard, save `.json`/`.txt` via SAF, or share via `FileProvider`.
- **Files Involved:** `AppErrorLogger.kt`, `ErrorDiagnosticsEngine.kt`, `ErrorLogModels.kt`, `ErrorLogRepository.kt`, `ErrorLogDiagnosticsDelegate.kt`, `ErrorLogSheet.kt`, `StudioSettingsSheet.kt`, `res/xml/file_paths.xml`.
- **Data / APIs:** Chained `Thread.UncaughtExceptionHandler` + `filesDir/pending_crash_log.json`, 15-step `BreadcrumbRecorder`, `PrivacyRedactor` (masks `/storage/...`, `content://`, emails, Bearer/JWT tokens, URLs, IPv4s), `ErrorCauseClassifier`, Room `error_logs` (500 entries / 30 days max), `FileProvider` (`cacheDir/shared_logs/`).
- **Edge Cases & Limitations:** Captures JVM/Kotlin uncaught & non-fatal exceptions and app breadcrumbs; cannot capture native C/C++ tombstones.
- **Status:** ✅ Working

---

## 5. UI / UX

### Screen-by-Screen Inventory

| Screen / Overlay | File | Purpose & Key Elements |
| :--- | :--- | :--- |
| **Home** | `app/src/main/java/com/example/ui/screens/HomeScreen.kt` | Customizable sections (`HomeSectionKey`), permission/empty onboarding card (`img_empty_library_art`), hero banner (`img_sonicbloom_hero`) with directional obsidian scrim, Quick Resume card, Listening Insights card (layered with `img_smart_mix_studio`), Quick Actions, Smart Mixes (grid on wide viewports), Recently Played, Favorites Mix, Audio Folders |
| **Tracks** | `app/src/main/java/com/example/ui/screens/TracksScreen.kt` | Search, filter chips (`All`, `Liked`, `MP3`, `Lossless`, `Imported`), sort (`Title`, `Artist`, `Duration`, `Date Added`, `Most Played`, asc/desc), A–Z fast-scroller rail, empty studio illustration (`img_empty_library_art`), swipe actions & batch multi-select |
| **Browse** | `app/src/main/java/com/example/ui/screens/BrowseScreen.kt` | Tabbed `Albums`, `Artists`, `Folders` (recursive tree + breadcrumb bar), `Genres`; two-pane List–Detail split at `maxWidth >= 840.dp` |
| **Playlists** | `app/src/main/java/com/example/ui/screens/PlaylistsScreen.kt` | `SmartMixShowcaseBanner` (`img_smart_mix_studio`), 5 built-in Smart Mixes, Custom Smart Mixes, Custom Playlists (empty-state `img_empty_library_art`), M3U import; two-pane List–Detail at `maxWidth >= 840.dp` |
| **Collection Detail** | `app/src/main/java/com/example/ui/screens/CollectionDetailScreen.kt` | Reusable Album/Artist/Folder/Genre/Playlist/SmartMix detail screen with cover header, Play/Shuffle, `.m3u` export, drag-reorder, empty-state artwork, and multi-select batch bar |
| **Now Playing (Overlay)** | `app/src/main/java/com/example/ui/screens/NowPlayingScreen.kt` | Full-screen modal overlay (`np_container`/`np_artwork` shared bounds), pull-to-dismiss handle & stage gesture (`VelocityTracker`), adaptive `np_tablet_two_pane` (`>= 840.dp`) and `np_compact_landscape` (`w >= 560.dp && h < 560.dp`), swipeable Cover/Vinyl/Spectrum stage (`NowPlayingV6Stage`), dynamic palette tinting, `48.dp` accessible `WaveformScrubber`, A–B loop, Bookmarks/Lyrics/Up Next/Drive Mode/EQ/Speed/Sleep actions |
| **Drive Mode (Overlay)** | `app/src/main/java/com/example/ui/screens/DriveModeScreen.kt` | High-contrast `#0B0D12` dock/car overlay with oversized Play/Pause (`92.dp`), Skip (`72.dp`), Favorite (`58.dp`), `keepScreenOn`, and `640.dp` tablet max-width |
| **Modal Sheets & Dialogs** | `StudioEffectSheets.kt`, `SleepAndSpeedDialogs.kt`, `QueueBottomSheet.kt`, `StudioSettingsSheet.kt`, `ErrorLogSheet.kt`, `TrackActionSheets.kt`, `V6ToolSheets.kt`, `V7StudioSheets.kt`, `GlobalSearchSheet.kt`, `ListeningInsightsSheet.kt` | `EqualizerBottomSheet` (+ `EqualizerCurvePreview`), `SleepTimerDialog`, `PlaybackSpeedDialog`, `QueueBottomSheet`, `StudioSettingsSheet`, `ErrorLogSheet`, `ErrorLogDetailDialog`, `ListeningInsightsSheet`, `GlobalSearchSheet`, `TrackBookmarksSheet`, `DuplicateTracksSheet`, `HomeCustomizeDialog`, `SmartPlaylistBuilderSheet`, `LyricsSyncStudioSheet`, `TrackOptionsBottomSheet`, `AddToPlaylistDialog`, `BatchTagEditorDialog`, `MultiTrackPickerDialog`, `TrackDetailsDialog` |

### Component Library, Custom Artwork & Visual Assets

- **Core Compose Components (`app/src/main/java/com/example/ui/components/`):**
  - `SonicBloomTopBar.kt`: Top editorial bar with global search, rescan, and settings triggers.
  - `MiniPlayerBar.kt`: Floating/docked bar with `AnimatedContent` track crossfades, horizontal swipe-to-skip, vertical swipe-up to open Now Playing, `48.dp` favorite/play/next buttons, and interactive `mini_player_scrub_bar` with haptic detents and wide-mode (`>= 500.dp`) timestamps.
  - `AudioArtwork.kt`: Coil-backed `TrackArtwork` (`img_vinyl_bloom_art` fallback), animated `PlayingWaveformIndicator`, and swipeable `TrackRowItem`.
  - `LibraryFeedbackComponents.kt`: `BatchSelectionBar`, `StudioErrorBanner`, and `StudioEmptyState` (supporting optional `@DrawableRes illustrationResId` studio banner art).
  - `NowPlayingPanels.kt` & `NowPlayingV6Stage.kt`: Custom `Canvas` `WaveformScrubber`, 16-band spectrum + stereo VU strips, rotating vinyl platter + animated tonearm, synced lyrics panel, and inline Up Next panel.
  - `StudioEffectSheets.kt`: `EqualizerBottomSheet` with sticky top bar (Preset save + Master switch), live cubic Bezier `EqualizerCurvePreview` (`eq_frequency_curve`), tap-to-reset dB pills, zero-crossing haptic detents, and route profile selector.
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
- **Typography (`Type.kt`):**
  - `display*` / `headline*`: `Syne` (`res/font/syne.ttf`, `19.sp–36.sp`, SemiBold/Bold)
  - `title*` / `body*` / `labelLarge`: `Plus Jakarta Sans` (`res/font/plus_jakarta_sans.ttf`, `12.sp–19.sp`)
  - `labelMedium` / `labelSmall`: `JetBrains Mono` (`res/font/jetbrains_mono.ttf`, `10.sp–11.sp`, `fontFeatureSettings = "tnum"` for timestamps, bitrates, and EQ dB values)
- **Shapes (`Theme.kt`):** `small = 10.dp`, `medium = 16.dp`, `large = 22.dp`, `extraLarge = 28.dp`.

### Layout Breakpoints, Navigation & Accessibility

- **Navigation (`SonicBloomRoutes.kt`, `SonicBloomNavGraph.kt`, `SonicBloomApp.kt`):** `NavHost` with 4 top-level tabs (`HomeRoute`, `TracksRoute`, `BrowseRoute`, `PlaylistsRoute`) + 6 `@Serializable` detail routes (`AlbumDetailRoute`, `ArtistDetailRoute`, `FolderDetailRoute`, `GenreDetailRoute`, `PlaylistDetailRoute`, `CustomSmartPlaylistDetailRoute`), plus `SonicBloomLaunchers.kt` and `SonicBloomModalHost.kt`.
- **Responsive Breakpoints (`BoxWithConstraints`):**
  - `< 600.dp`: Bottom `NavigationBar` + docked `MiniPlayerBar` (`84.dp` overlay clearance).
  - `>= 600.dp`: Left `NavigationRail` + floating centered `MiniPlayerBar` (`widthIn(max = 600.dp)`, `100.dp` bottom clearance).
  - `>= 680.dp` (Home): Centered max-width `920.dp` feed; Smart Mixes & Quick Actions switch to multi-column rows at `>= 600.dp`.
  - `>= 840.dp`: Two-pane List–Detail in `BrowseScreen` and `PlaylistsScreen`, and `np_tablet_two_pane` side-by-side layout in `NowPlayingScreen`.
  - `maxWidth >= 560.dp && maxHeight < 560.dp && maxWidth < 840.dp`: `np_compact_landscape` split stage + controls layout in `NowPlayingScreen`.
  - `DriveModeScreen`: Content capped at `widthIn(max = 640.dp)`.
- **Accessibility & Haptics:** Interactive targets enforce `>= 48.dp` (`minimumInteractiveComponentSize()`, `size(48.dp)` on MiniPlayer buttons, `72–92.dp` in Drive Mode), TalkBack `ProgressBarRangeInfo` + `SetProgress` semantics on `WaveformScrubber` and `mini_player_scrub_bar`, `contrastOnAccent()` adaptive foreground text/icon contrast, **331 `Modifier.testTag(...)` occurrences** across UI files, `LocalHapticFeedback` detents (`TextHandleMove` / `LongPress`) on swipe thresholds, scrubbing, EQ zero-crossings, and reorder steps, and `LocalReduceMotion` honoring both system `ANIMATOR_DURATION_SCALE == 0f` and user Reduce Motion toggle.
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
| `EqualizerState` | `isAvailable`, `isEnabled`, `minLevelMb`, `maxLevelMb`, `bands: List<EqualizerBandUi>`, `dspBands: List<EqualizerBandUi>` (`31..16000 Hz`), `stereoWidth: Float`, `activeOutputRoute: AudioOutputRoute`, `autoSwitchByOutput`, `activePreset`, `bassBoostStrength`, `virtualizerAvailable`, `virtualizerStrength`, `normalizationAvailable`, `customPresets: List<String>`, `statusMessage: String?` |
| `DeviceEqProfile` | `route: AudioOutputRoute`, `dspBandLevelsMb: List<Int>`, `preampDb: Float`, `stereoWidth: Float`, `bassBoostStrength: Int`, `virtualizerStrength: Int`, `monoDownmix: Boolean` |
| `ListeningInsights` | `totalPlays`, `totalListeningMs`, `topTracks`, `topArtists`, `formatBreakdown`, `dominantFormat`, `currentStreakDays`, `longestStreakDays`, `heatmapDays: List<ListeningHeatmapDay>`, `weeklyBars: List<WeeklyListeningBar>` |
| `ErrorLogEntry` | `id: Long`, `timestampMs`, `appVersion`, `deviceModel`, `osVersion`, `severity: ErrorSeverity`, `status: ErrorStatus`, `likelyCause: ErrorCause`, `component`, `errorType`, `message`, `stackTrace`, `contextSummary`, `stepsToReproduce: List<String>` *(in `ErrorLogModels.kt`)* |
| `PlaybackUiState` | `queue`, `currentIndex`, `currentTrack`, `queueHistory`, `pinnedTrackIds`, `isPlaying`, `positionMs`, `durationMs`, `shuffleEnabled`, `repeatMode`, `playbackSpeed`, `playbackPitch`, `skipSilenceEnabled`, `stereoBalance`, `preampGainDb`, `monoDownmixEnabled`, `infiniteRadioEnabled`, `activeRouteInfo: DeviceRouteInfo`, `pendingResumePromptTrackId`, `sleepTimer: SleepTimerState`, `loopStartMs`, `loopEndMs`, `isReady`, `errorMessage` *(in `PlaybackController.kt`)* |

### Room Database (`sonicbloom_library.db`, Version 8, `Entities.kt` & `SonicBloomDatabase.kt`)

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
| `device_eq_profiles` | `DeviceEqProfileEntity` | `routeType` (PK), `dspBandLevelsCsv`, `preampDb`, `stereoWidth`, `bassBoostStrength`, `virtualizerStrength`, `monoDownmix`, `updatedAt` |
| `error_logs` | `ErrorLogEntity` | `id` (PK auto), `timestampMs` (indexed), `appVersion`, `deviceModel`, `osVersion`, `severity`, `status` (indexed), `likelyCause`, `component`, `errorType`, `message`, `stackTrace`, `contextSummary`, `stepsJson` |
| `queue_entries` | `SessionQueueEntryEntity` | `(listKind, position)` PK, `listKind` (indexed: `"QUEUE"` or `"HISTORY"`), `trackId` |

*Migrations:* Explicit `MIGRATION_1_2` through `MIGRATION_7_8` are registered with `.fallbackToDestructiveMigration(dropAllTables = false)`.

### DataStore, Internal Files, StateFlows & Permissions

- **DataStore (`sonicbloom_prefs`, `PreferencesRepository.kt`):** Persists `PlayerPreferences` (38 settings across DSP/playback/UI/layout) and `PlaybackSessionSnapshot` (position/index/metadata + legacy `session_queue_ids` fallback).
- **Internal Storage:** Custom track covers (`filesDir/custom_art/` managed by `ArtDiskCacheManager`), pending uncaught crash JSON (`filesDir/pending_crash_log.json`), and shared error logs (`cacheDir/shared_logs/` via `FileProvider`).
- **ViewModel StateFlows (`SonicBloomViewModel.kt`, `EqualizerPreferencesDelegate.kt`, `ErrorLogDiagnosticsDelegate.kt`):** `libraryState`, `playbackState`, `equalizerState`, `liveAudioMeter`, `dynamicColors`, `currentWaveform`, `currentTrackLyrics`, `currentTrackBookmarks`, `selectedTrackIds`, `globalSearchQuery`, `globalSearchResults`, `duplicateGroups`, `deviceEqProfiles`, `errorLogFilter`, `errorLogs`, `filteredErrorLogs`, `unresolvedErrorCount`, plus `events: SharedFlow<UiEvent>`.
- **Permissions (`AndroidManifest.xml`):**
  - Runtime: `READ_MEDIA_AUDIO` (API 33+) or `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`), plus `POST_NOTIFICATIONS` (API 33+).
  - Normal / Service: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`, `MODIFY_AUDIO_SETTINGS`.
  - Auth / Network: None (100% local/offline; uses `PickVisualMedia` & SAF).

---

## 7. How to Run / Build / Test / Deploy

### Prerequisites

- **JDK:** Java 11+ (`JavaVersion.VERSION_11` in `app/build.gradle.kts`).
- **Android SDK:** `compileSdk` 36 (minor 1) installed, `ANDROID_SDK_ROOT` set in environment (never create `local.properties`).
- **Gradle:** System `gradle` on `PATH` (or `./gradlew` where wrapper files exist; in this AI Studio container invoke `gradle` directly).

### Setup & Dependencies

1. Keep `.env.example` in root (Secrets Gradle Plugin reads it automatically; `.env` is optional).
2. Repositories (`google()`, `mavenCentral()`, `gradlePluginPortal()`) are declared in `settings.gradle.kts`.

### Build, Lint & Run Commands

```bash
# Compile debug APK (resolves dependencies + KSP + Kotlin/Compose)
gradle :app:assembleDebug

# Run Android Lint
gradle :app:lintDebug

# Build release APK (requires KEYSTORE_PATH, STORE_PASSWORD, KEY_PASSWORD env vars)
gradle :app:assembleRelease
```

*Note:* Native Android app (no web dev server). Install `app/build/outputs/apk/debug/app-debug.apk` on a connected device/emulator with `adb install -r` locally, or preview via AI Studio's streaming emulator.

### Test Commands

```bash
# Standard JVM unit + Robolectric tests (when Maven Central is reachable)
gradle :app:testDebugUnitTest

# Offline Robolectric execution in restricted/cached environments
gradle :app:testDebugUnitTest -Drobolectric.offline=true -Drobolectric.dependency.dir=/home/appuser/.m2/repository/org/robolectric/android-all-instrumented/16-robolectric-13921718-i7
```

- **Current Test Suite (`app/src/test/java/com/example/` — 153 `@Test` methods across 16 files):**
  - `AuditFixesAndRegressionTest.kt` (28 tests)
  - `V7FeaturesAndUiTest.kt` (18 tests)
  - `V6FeaturesAndUiTest.kt` (16 tests)
  - `V5FeaturesAndUiTest.kt` (13 tests)
  - `PolishAndAdaptiveUxTest.kt` (10 tests)
  - `SonicBloomUiRobolectricTest.kt` (10 tests)
  - `ErrorLogDiagnosticsTest.kt` (8 tests)
  - `Phase2ImprovementsTest.kt` (7 tests)
  - `Phase3ImprovementsTest.kt` (7 tests)
  - `Phase7ImprovementsTest.kt` (7 tests)
  - `FormattersAndModelsTest.kt` (6 tests)
  - `Phase6ImprovementsTest.kt` (6 tests)
  - `Phase4ImprovementsTest.kt` (5 tests)
  - `V4EngineAndLibraryTest.kt` (5 tests)
  - `Phase5ImprovementsTest.kt` (4 tests)
  - `LyricsAndArtworkUtilsTest.kt` (3 tests)
- **Instrumented Tests:** None (`app/src/androidTest/` does not exist).

### Deployment Target & Signing

- `debug`: uses `${rootDir}/debug.keystore` (generated from `debug.keystore.base64` in container builds).
- `release`: `isMinifyEnabled = true`, `isShrinkResources = true` (`app/proguard-rules.pro`), reading `KEYSTORE_PATH` (default `${rootDir}/my-upload-key.jks`), `STORE_PASSWORD`, `KEY_PASSWORD`, alias `"upload"`.
- **Important:** `defaultConfig.applicationId` is still `"com.example"` (`app/build.gradle.kts:14`); update to a unique reverse-domain ID before Google Play publication.

---

## 8. Conventions & Code Style

- **Naming Conventions:**
  - Kotlin files & Composables use `PascalCase` (`NowPlayingScreen.kt`, `MiniPlayerBar.kt`).
  - ViewModel state classes end in `UiState` (`LibraryUiState`, `PlaybackUiState`); one-shot snackbar/toast events use `sealed interface UiEvent`.
  - Room entities end in `Entity` or `CrossRef`.
  - Navigation keys are `@Serializable` types ending in `Route` (`SonicBloomRoutes.kt`).
  - XML strings follow snake_case prefixes (`nav_`, `action_`, `home_`, `empty_`, `filter_`, `sort_`, `browse_tab_`, `playlist_`, `cd_`).
  - Compose UI testing uses `Modifier.testTag("<snake_case_name>")` (331 occurrences across UI files).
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

1. **Large Source Files (>500 lines — 23 of 66 main `.kt` files, 31,442 LOC total):**
   - `MusicLibraryRepository.kt` (1,698 lines), `SonicBloomViewModel.kt` (1,693 lines), `NowPlayingScreen.kt` (1,494 lines), `PlaybackController.kt` (1,443 lines), `HomeScreen.kt` (1,215 lines), `StudioEffectSheets.kt` (1,142 lines), `BrowseScreen.kt` (1,068 lines), `StudioSettingsSheet.kt` (1,059 lines), `SonicBloomPlaybackService.kt` (1,017 lines), `V7StudioSheets.kt` (938 lines), `TrackActionSheets.kt` (933 lines), `TracksScreen.kt` (901 lines), `PlaylistsScreen.kt` (853 lines), `ErrorLogSheet.kt` (797 lines), `V6ToolSheets.kt` (712 lines), `SonicBloomApp.kt` (702 lines), `NowPlayingPanels.kt` (659 lines), `LibraryUiStateComputer.kt` (631 lines), `ListeningInsightsSheet.kt` (601 lines), `QueueBottomSheet.kt` (590 lines), `CollectionDetailScreen.kt` (560 lines), `PreferencesRepository.kt` (547 lines), `MiniPlayerBar.kt` (515 lines).
2. **Default Template `applicationId` (`app/build.gradle.kts:14`):** `applicationId = "com.example"` blocks Play Store upload and side-by-side installs with other template apps.
3. **Remaining Platform Template Metadata:**
   - `.build-outputs/app-debug.apk` holds a platform build output cache outside git.
   - `metadata.json` (`MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API`) and `.env.example` (`# GEMINI_API_KEY=...`) remain from the platform template despite SonicBloom making zero network/LLM calls.
4. **Non-Destructive Tag & Lyrics Edits Only:** Metadata and lyrics edits save inside Room (`track_metadata_overrides`, `track_lyrics`) without writing back into `.mp3`/`.flac` files on shared storage.
5. **Crossfade Hardware AudioFX Handoff:** `SonicBloomPlaybackService` runs two `StereoBalanceAudioProcessor` instances cleanly during crossfades, but Android's hardware `Equalizer`/`BassBoost`/`Virtualizer` HAL attaches to one `audioSessionId` at a time during the brief handoff.
6. **Android Lint Warnings & Hint (`lintDebug` → 0 errors, 54 warnings, 1 hint):** Non-dependency findings include `ExportedService` on `SonicBloomPlaybackService` (`AndroidManifest.xml:43`), 6 `PluralsCandidate` strings (`res/values/strings.xml`), 11 `UseKtx` style warnings (`Uri.parse` / `Bitmap.createScaledBitmap`), `IconLauncherShape` on full-bleed mipmap icons, and a `ReportShortcutUsage` hint in `MainActivity.kt:128`.
7. **No On-Device Instrumentation Tests (`androidTest/`):** Real `MediaCodec` PCM decoding, Bluetooth HAL AudioFX, and physical lock-screen `MediaSession` controls are only verified via Robolectric/unit shadows or manual device runs.

### Performance Concerns

- **Unified `allTracks` Flow Re-emission (`MusicLibraryRepository.kt` & `SonicBloomViewModel.kt`):** While `LibraryProjectionCache` (`LibraryUiStateComputer.kt`) avoids rebuilding albums/artists/folders/insights when only volatile fields (`rating`, `moodTags`, `resumePositionMs`, search/sort/theme) change, `MusicLibraryRepository.allTracks` still emits a full `List<AudioTrack>` copy whenever `track_annotations` updates.
- **Idle Background Waveform Pre-Indexing (`MusicLibraryRepository.kt`):** Pauses under Power Saver or `THERMAL_STATUS_MODERATE`+ and paces every 350 ms; large unindexed libraries (5,000+ lossless files) could still benefit from an explicit charging-only toggle or worker queue.

---

## 10. Open Areas for Improvement

### 🚀 New Feature Ideas
1. **True File-Tag Writing via Scoped Storage (`MediaStore.createWriteRequest`):** Let users optionally write `TrackMetadataOverrideEntity` fields and `.lrc` lyrics (`USLT`/`SYLT`) directly into `.mp3`/`.flac` headers so edits travel with files across devices.
2. **Parametric AutoEq Profile Importer:** Extend `StereoBalanceAudioProcessor` to parse standard `.txt` parametric EQ filter banks (frequency, Q, gain) for popular IEMs and wireless headphones alongside the 10-band graphic DSP.
3. **Named Queue Workspaces (`QueueSnapshotEntity`):** Complement queue pinning and unpinned clearing with named saved queue snapshots (e.g., "Workout Mix", "Late Night Podcasts") so listeners can switch contexts without losing queue state.
4. **Media3 `MediaLibraryService` Browse Tree for Android Auto / Wear OS:** Expose Albums, Artists, Folders, Playlists, and Smart Mixes over `MediaLibrarySession` for native car head-unit browsing beyond `DriveModeScreen`.

### ✨ Existing-Feature Enhancements
5. **Interactive Node Dragging on `EqualizerCurvePreview`:** Allow dragging frequency control nodes directly on `eq_frequency_curve` in `StudioEffectSheets.kt` in addition to vertical sliders.
6. **Multi-File `.lrc` Auto-Matcher & Sidecar Scanner:** Automatically match companion `<filename>.lrc` files during `MusicLibraryRepository` folder tree and `MediaStore` scans without manual per-track `.lrc` import.
7. **Play-Queue Batch Undo & Undoable Batch Tag Edits:** Extend the snackbar Undo pattern (`UiEvent.ShowMessage(..., actionLabel = "Undo")`) to `clearDuplicateSelection`/folder hides and batch tag edits.

### 🎨 UI Polish Opportunities
8. **Dynamic Album-Art Ambient Glow on `HomeScreen` `QuickResumeCard`:** Blend `dynamicColors.accentColor` softly into `QuickResumeCard` so the Home screen reflects the currently paused/playing cover art seamlessly.
9. **Modularize Heavy UI Files Below 500 Lines:** Split `NowPlayingScreen.kt`, `HomeScreen.kt`, `BrowseScreen.kt`, `StudioEffectSheets.kt`, and `StudioSettingsSheet.kt` into focused sub-composables.

### 🧭 UX Flow Improvements
10. **First-Run Audio Engine Quick-Setup Tour:** Offer an optional 2-step studio tour highlighting ReplayGain normalization, per-route Bluetooth/Wired EQ profiles, and gesture shortcuts (`MiniPlayer` swipe-to-skip / drag-to-expand).
11. **Persistent "Recently Excluded Folders" Recovery Chip in Empty Library States:** When `StudioEmptyState` appears solely because `minTrackDurationSec` or `excludedFolders` hid tracks, display a one-tap reset shortcut right inside the empty state.

### 🐛 Likely Bug Fixes
12. **Set Unique `applicationId` Before Store Release:** Replace `"com.example"` in `app/build.gradle.kts` (keep `namespace = "com.example"`) with a unique reverse-domain package ID prior to Google Play publication.
13. **Improve Exported Service & Shortcut Lint Hygiene:** Review `SonicBloomPlaybackService` exported binding protections (`AndroidManifest.xml:43`) and call `ShortcutManagerCompat.reportShortcutUsed` in `MainActivity.kt` when shortcuts launch (`ReportShortcutUsage`).

### ⚡ Performance / Code-Quality Wins
14. **Decouple `track_annotations` (`rating`, `moodTags`, `resumePositionMs`) from `MusicLibraryRepository.allTracks`:** Expose annotations as a dedicated `Map<String, TrackAnnotation>` `StateFlow` merged lazily at display time so 5-second resume checkpoints never re-emit the entire catalog list.
15. **Decompose `SonicBloomViewModel.kt`, `MusicLibraryRepository.kt` & `PlaybackController.kt`:** Extract MediaStore/SAF scanning, Media3 playback listeners, and sleep/A–B coordinators into standalone testable delegates under 500 lines each.

---

## 11. Quick-Reference Cheat Sheet

| If you want to change… | Look at… |
| :--- | :--- |
| App name, strings, accessibility labels | `app/src/main/res/values/strings.xml`, `metadata.json`, `settings.gradle.kts` |
| App ID, SDK versions, build variants, R8, signing | `app/build.gradle.kts`, `app/proguard-rules.pro`, `gradle/libs.versions.toml` |
| Permissions, Activity intents, Service/Widget/Tile/FileProvider | `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/file_paths.xml` |
| Theme colors, accent presets, Material You, Reduce Motion, shapes | `app/src/main/java/com/example/ui/theme/Color.kt`, `Theme.kt` |
| Fonts & typography scale (`Syne`, `Plus Jakarta Sans`, `JetBrains Mono`) | `app/src/main/java/com/example/ui/theme/Type.kt`, `app/src/main/res/font/` |
| Studio raster artwork & adaptive launcher icons | `app/src/main/res/drawable-nodpi/`, `res/drawable/ic_launcher_*.xml`, `res/mipmap-*` |
| Navigation routes & arguments | `app/src/main/java/com/example/ui/navigation/SonicBloomRoutes.kt` |
| Root scaffold, adaptive rail/bar, snackbar Undo, launchers | `app/src/main/java/com/example/ui/SonicBloomApp.kt`, `SonicBloomNavGraph.kt`, `SonicBloomLaunchers.kt`, `SonicBloomModalHost.kt` |
| ViewModel `StateFlow`s, UI projection cache & delegates | `app/src/main/java/com/example/ui/viewmodel/SonicBloomViewModel.kt`, `LibraryUiStateComputer.kt`, `EqualizerPreferencesDelegate.kt`, `ErrorLogDiagnosticsDelegate.kt` |
| Domain models & enums (`AudioTrack`, `SmartRuleField`, `EqualizerState`, `ErrorLogEntry`) | `app/src/main/java/com/example/data/model/AudioTrack.kt`, `ErrorLogModels.kt` |
| Room tables, DAOs, schema migrations (v1 → v8) | `app/src/main/java/com/example/data/local/Entities.kt`, `SonicBloomDao.kt`, `SonicBloomDatabase.kt` |
| DataStore preferences & session snapshot keys | `app/src/main/java/com/example/data/local/PreferencesRepository.kt` |
| MediaStore scan, SAF file/folder import, JSON backup, waveform pacing | `app/src/main/java/com/example/data/repository/MusicLibraryRepository.kt` |
| Offline crash capture, redaction, cause classification & export | `app/src/main/java/com/example/diagnostics/AppErrorLogger.kt`, `data/repository/ErrorLogRepository.kt`, `ui/util/ErrorDiagnosticsEngine.kt`, `ui/components/ErrorLogSheet.kt` |
| ExoPlayer, crossfade, shake-to-skip, Bluetooth/output route listeners | `app/src/main/java/com/example/playback/SonicBloomPlaybackService.kt` |
| Playback queue, Undo restore/reinsert, history, A–B loop, sleep timer, infinite radio | `app/src/main/java/com/example/playback/PlaybackController.kt` |
| 10-band biquad DSP, stereo width, balance, mono, preamp, VU/FFT meter | `app/src/main/java/com/example/playback/StereoBalanceAudioProcessor.kt` |
| Android hardware EQ, BassBoost, Virtualizer, LoudnessEnhancer, device profiles | `app/src/main/java/com/example/playback/AudioEffectManager.kt` |
| Now Playing stage, pull-to-dismiss, tablet/landscape modes, waveform scrubber | `app/src/main/java/com/example/ui/screens/NowPlayingScreen.kt`, `ui/components/NowPlayingV6Stage.kt`, `NowPlayingPanels.kt`, `MiniPlayerBar.kt` |
| EQ sheet + live frequency curve, Queue, Sleep/Speed, Settings, Track tags | `app/src/main/java/com/example/ui/components/StudioEffectSheets.kt`, `QueueBottomSheet.kt`, `SleepAndSpeedDialogs.kt`, `StudioSettingsSheet.kt`, `TrackActionSheets.kt` |
| Library empty-state illustrations, error banners & batch selection bar | `app/src/main/java/com/example/ui/components/LibraryFeedbackComponents.kt` |
| Smart rule builder, Home customizer, Lyrics sync studio, Bookmarks, Duplicates | `app/src/main/java/com/example/ui/components/V7StudioSheets.kt`, `V6ToolSheets.kt` |
| Pure codecs & analyzers (LRC, M3U, ReplayGain/ID3, Waveform, Backup, Analytics) | `app/src/main/java/com/example/ui/util/*.kt` |
| Home-screen widget & Quick Settings tile | `app/src/main/java/com/example/widget/SonicBloomWidgetProvider.kt`, `res/layout/widget_sonicbloom*.xml`, `playback/SonicBloomTileService.kt` |
| Automated tests (JVM + Robolectric, 16 suites / 153 tests) | `app/src/test/java/com/example/*.kt` |

---

## How to Use This Document

Read sections **1–6** for context, then jump to section **10** to pick an improvement area. Use section **11** to locate the exact files to inspect before making edits, and verify any changes using the build, lint, and offline Robolectric test commands in section **7**.
