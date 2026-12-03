# SonicBloom — Codebase Architecture & Engineering Guide

> **Note for AI Agents:** This document is a complete, self-contained technical reference for the **SonicBloom** Android codebase. Every file path, symbol name, route, database column, color value, and build command below is derived directly from the repository on disk.

---

## 1. Project Overview

- **App Name:** SonicBloom (`res/values/strings.xml` -> `app_name = "SonicBloom"`, `metadata.json` -> `"name": "SonicBloom"`).
- **One-Line Description:** An offline-first Android local audio player built with Kotlin, Jetpack Compose (Material 3), Media3 ExoPlayer, and a custom real-time PCM DSP engine.
- **Long Description:** SonicBloom scans local device audio via Android `MediaStore` and imports user-selected files via Storage Access Framework (`OpenMultipleDocuments` / `ACTION_VIEW` intents). It wraps Media3 `ExoPlayer` and `MediaSessionService` with dual-player crossfading, zero-gap same-album transitions, soft resume fade-in, a custom 10-band biquad DSP equalizer + stereo width/balance/mono/preamp processor, hardware `Equalizer`/`BassBoost`/`Virtualizer`/`LoudnessEnhancer` session effects, per-output-route (Speaker / Wired / Bluetooth) EQ profiles, synced `.lrc` & embedded ID3 lyrics with a tap-to-sync editor, real PCM waveform extraction, A–B looping, timestamps/bookmarks, star ratings & mood tags, custom rule-based smart playlists, listening activity heatmaps/streaks, a Drive Mode overlay, a home-screen AppWidget, and a Quick Settings Tile.
- **Problem It Solves & Target Users:** Targets Android listeners with local MP3, FLAC, M4A/AAC, WAV, and OGG/Opus libraries (and long mixes/podcasts) who want studio-grade DSP tuning, clean tag/artwork curation, smart mixes, and offline privacy without streaming accounts or ads.
- **Current Stage:** Feature-complete **pre-production release candidate**. Core playback, DSP, Room v8 persistence (16 entities including transactional session queue/history), structural-vs-volatile catalog/insights caching, offline crash/error diagnostics, guided SAF folder tree import (`OpenDocumentTree`), multi-zone queue pinning/quick-staging, album-aware ReplayGain normalization, R8 release minification, size-responsive multi-tier home widgets (`COMPACT`/`STANDARD`/`EXPANDED`), MiniPlayer quick-scrub & velocity-aware NowPlaying dismissal, batch duplicate cleanup (`MediaStore.createDeleteRequest` + transactional imported cleanup), Quick Settings tile, and 126 local JVM/Robolectric tests across 15 suites are implemented, while template identifiers (`applicationId = "com.example"`), root repo archive zips, and remaining large source file splitting can still be polished before store submission.

### Repository Layout at a Glance

```text
/
├── .aistudio/                     # AI Studio environment metadata and artifacts
├── .build-outputs/                # Prebuilt/cached APK output directory (contains app-debug.apk)
├── .env.example                   # Template Secrets Plugin config (only commented GEMINI_API_KEY; unused)
├── .gitignore                     # Standard Gradle/Android Studio/env ignores
├── build.gradle.kts               # Root Gradle plugin declarations (apply false)
├── settings.gradle.kts            # Repositories (Google, Maven Central, Gradle Plugin Portal) & :app module
├── gradle.properties              # JVM args (-Xmx2048m), AndroidX, non-transitive R class
├── debug.keystore.base64          # Encoded debug signing keystore used by CI/container builds
├── metadata.json                  # AI Studio platform descriptor ("SonicBloom")
├── gradle/
│   ├── libs.versions.toml         # Central Gradle Version Catalog for plugins & dependencies
│   └── wrapper/                   # Gradle wrapper configuration (note: use system `gradle`, not `./gradlew`)
├── sonicbloom_complete_project.zip    # Legacy/archived snapshot zip (repository clutter)
├── sonicbloom_complete_project-1.zip  # Legacy/archived snapshot zip (repository clutter)
├── xmusic_raw_extracted.zip           # Legacy/archived source zip (repository clutter)
└── app/
    ├── build.gradle.kts           # :app module config, signingConfigs, KSP, Secrets plugin, dependencies
    ├── proguard-rules.pro         # R8 / ProGuard keep rules (kotlinx-serialization, Room, Media3, FileProvider, Diagnostics)
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── java/com/example/
        │   │   ├── SonicBloomApplication.kt  # Manual DI AppContainer + AppErrorLogger install
        │   │   ├── MainActivity.kt           # Edge-to-edge host, ACTION_VIEW, dynamic shortcuts
        │   │   ├── data/                     # Domain models, Room DB (v8), DataStore prefs, repositories
        │   │   ├── diagnostics/              # AppErrorLogger (uncaught crash handler + non-fatal capture)
        │   │   ├── playback/                 # Media3 service, controller, PCM DSP processor, AudioFX, QS tile
        │   │   ├── ui/                       # Theme, routes, root shell/launchers/navgraph, 7 screens, 16 component files, 14 utils
        │   │   └── widget/                   # RemoteViews home-screen AppWidget provider
        │   └── res/                          # Adaptive icons, custom fonts, drawables, widget/file_paths XML, strings, themes
        └── test/
            └── java/com/example/             # 15 JVM/Robolectric test suites (126 @Test methods total)
```

---

## 2. Tech Stack

All versions below come directly from `gradle/libs.versions.toml` and `app/build.gradle.kts`.

| Category | Technology / Library | Version | Purpose |
| :--- | :--- | :--- | :--- |
| Language | Kotlin (JVM target Java 11) | `2.2.10` | Application logic, Compose UI, coroutines |
| Build System | Android Gradle Plugin (AGP) | `9.1.1` | Android compilation & packaging (`compileSdk = 36` minor `1`, `minSdk = 24`, `targetSdk = 36`) |
| Annotation Processing | KSP (`com.google.devtools.ksp`) | `2.3.5` | Room DAO/Entity code generation |
| Secrets Plugin | `secrets-gradle-plugin` | `2.0.1` | Reads `.env` / `.env.example` into `BuildConfig` |
| UI Framework | Jetpack Compose BOM | `2024.09.00` | Declarative UI (`ui`, `ui-graphics`, `material3`, `ui-tooling-preview`) |
| Icons | Material Icons Core & Extended | `1.7.0` | Filled & outlined system/media iconography |
| Navigation | `androidx.navigation:navigation-compose` | `2.8.9` | Type-safe `@Serializable` route navigation |
| Serialization | `kotlinx-serialization-json` | `1.7.3` | Route args, JSON backup/restore, smart rules, home layout JSON |
| Concurrency | `kotlinx-coroutines-core` / `-android` | `1.10.2` | Async I/O, Flows, Media3 polling, crossfade & timer jobs |
| Lifecycle & Activity | `lifecycle-runtime-ktx`, `lifecycle-runtime-compose`, `lifecycle-viewmodel-compose`, `activity-compose` | `2.8.7` / `1.10.1` | Edge-to-edge, `ViewModel`, `collectAsStateWithLifecycle` |
| Audio Engine | AndroidX Media3 (`exoplayer`, `session`, `common`) | `1.5.1` | ExoPlayer playback, `MediaSessionService`, `MediaController`, `BaseAudioProcessor` |
| Local Database | AndroidX Room (`runtime`, `ktx`, `compiler`) | `2.7.0` | SQLite persistence (`sonicbloom_library.db`, 16 entities, v8) |
| Key-Value Prefs | AndroidX DataStore Preferences | `1.1.7` | User settings & last playback session snapshot (`sonicbloom_prefs`) |
| Image Loading | Coil (`io.coil-kt:coil-compose`) | `2.7.0` | Async album art loading, disk cache, palette extraction |
| Testing | JUnit 4, Robolectric, Coroutines Test, Compose UI Test, AndroidX Test (`core`, `junit`, `runner`) | `4.13.2` / `4.16.1` / `1.10.2` / `1.7.0` / `1.3.0` | Local JVM unit tests & Robolectric UI/DB tests |
| Linting / Formatting | Android Lint via Gradle (`lint`), Kotlin official style (`kotlin.code.style=official`) | Built into AGP/Kotlin | Static checks (no ktlint/detekt configured) |
| Backend / Cloud | **None** | — | 100% offline/on-device (`metadata.json` retains `MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API` per platform template, unused) |

**Styling Approach:** Pure Jetpack Compose Material 3 (`MaterialTheme`) defined in `app/src/main/java/com/example/ui/theme/` (`Color.kt`, `Theme.kt`, `Type.kt`), plus minimal XML themes (`res/values/themes.xml`, `res/values-night/themes.xml`) for window background and size-responsive RemoteViews widget layouts (`res/layout/widget_sonicbloom.xml`, `widget_sonicbloom_compact.xml`, `widget_sonicbloom_expanded.xml`).

---

## 3. Architecture

SonicBloom follows a **manual-DI MVVM + Repository + Foreground `MediaSessionService`** architecture. There is no Hilt/Koin; `AppContainer` inside `SonicBloomApplication` wires singletons at process startup and passes them into `SonicBloomViewModel.provideFactory(container)`.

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
|   17 Sheets/Dialogs/Overlays  |     +-----------------+-----------------+
+---------------+---------------+                       |
                | StateFlow / Events                    ^
                v                                       | MediaController
+-------------------------------+     +-----------------+-----------------+
|   SonicBloomViewModel         |---->|        PlaybackController         |
|   (+ EqualizerPreferences &   |     | (Queue, History, A-B loop, Sleep  |
|    ErrorLogDiagnostics        |     |  timer, Output route detection)   |
|    delegates)                 |     +--------+-----------------+--------+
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

### Layer Responsibilities

- **UI Layer (`app/src/main/java/com/example/ui/`):** Stateless screens (`HomeScreen`, `TracksScreen`, `BrowseScreen`, `PlaylistsScreen`, `CollectionDetailScreen`, `NowPlayingScreen`, `DriveModeScreen`) and modal sheets/dialogs render `LibraryUiState`, `PlaybackUiState`, and `EqualizerState` collected via `collectAsStateWithLifecycle()`. Transient user feedback flows through `SonicBloomViewModel.events` (`SharedFlow<UiEvent>`) to a root `SnackbarHost`.
- **ViewModel Layer (`app/src/main/java/com/example/ui/viewmodel/`):** `SonicBloomViewModel.kt` combines repository `Flow`s, DataStore preferences, and debounced (`180 ms`) search/filter/sort `MutableStateFlow`s via `LibraryUiStateComputer` (backed by `LibraryProjectionCache` with separate `StructuralCatalogSnapshot`, `BaseSlicesSnapshot`, and `InsightsSnapshot` keys so search/filter/sort/theme/rating/bookmark/waveform edits avoid rebuilding structural groupings or insights) into `LibraryUiState` (`WhileSubscribed(5_000)` on `Dispatchers.Default`), delegates EQ profile persistence (`EqualizerPreferencesDelegate.kt`) and diagnostics/error triage (`ErrorLogDiagnosticsDelegate.kt`), derives `dynamicColors` (`Dispatchers.IO`), `currentWaveform`, `currentTrackLyrics` (`Dispatchers.IO`), `currentTrackBookmarks`, `globalSearchResults`, and `duplicateGroups`, and schedules thermal/battery-aware idle background waveform pre-indexing (`isBackgroundIndexingConstrained()`).
- **Playback Layer (`app/src/main/java/com/example/playback/`):**
  - `SonicBloomPlaybackService` hosts the foreground notification, `MediaSession`, dual `ExoPlayer` instances (`activePlayer` / `stagingPlayer`) for crossfading, accelerometer shake-to-skip, audio output route monitoring (`AudioDeviceCallback`), Bluetooth connect auto-play, soft resume fade-in, and media notification custom buttons (Favorite & Repeat).
  - `PlaybackController` binds via `MediaController` (`SessionToken`) to the service, owns the queue, persisted `queueHistory`, A–B loop wrap polling (120 ms / 250 ms ticker), sleep timer countdown/fade-out/auto-bookmark, infinite radio continuation (`RadioMixGenerator`), and 5-second periodic session checkpointing.
  - `StereoBalanceAudioProcessor` extends Media3 `BaseAudioProcessor` for 16-bit PCM and 32-bit float PCM streams, applying a 10-band biquad peaking EQ, preamp gain, stereo balance, mid/side stereo width (`0.0f..2.0f`), mono downmix, soft `tanh` headroom limiting, and real-time stereo VU + 16-band Goertzel spectrum metering (`AtomicReference<AudioMeterSnapshot>`).
  - `AudioEffectManager` binds Android `Equalizer`, `BassBoost`, `Virtualizer`, and `LoudnessEnhancer` to ExoPlayer's `audioSessionId` and mirrors DSP/profile state into `StereoBalanceAudioProcessor`.
- **Data & Diagnostics Layer (`app/src/main/java/com/example/data/` & `diagnostics/`):** `MusicLibraryRepository` reconciles `MediaStore.Audio.Media` with Room tables to emit enriched `AudioTrack` models; `ErrorLogRepository` + `AppErrorLogger` + `ErrorDiagnosticsEngine` persist privacy-redacted fatal/non-fatal errors in Room (`error_logs`, max 500 entries / 30 days) with likely-cause classification and 15-step breadcrumbs; `PreferencesRepository` manages `sonicbloom_prefs` DataStore keys.

### Entry Points

1. `SonicBloomApplication` (`app/src/main/java/com/example/SonicBloomApplication.kt`): Instantiates `AppContainer`.
2. `MainActivity` (`app/src/main/java/com/example/MainActivity.kt`): Hosts `SonicBloomTheme` + `SonicBloomApp`, handles `Intent.ACTION_VIEW` (`audio/*`) and app launcher dynamic shortcuts (`SHORTCUT_PLAY_FAVORITES`, `SHORTCUT_SHUFFLE_ALL`, `SHORTCUT_DRIVE_MODE`).
3. `SonicBloomPlaybackService` (`app/src/main/java/com/example/playback/SonicBloomPlaybackService.kt`): Exported `MediaSessionService` (`foregroundServiceType="mediaPlayback"`), also handles AppWidget intents (`ACTION_WIDGET_PLAY_PAUSE`, `ACTION_WIDGET_NEXT`, `ACTION_WIDGET_PREVIOUS`) when process/session starts cold.
4. `SonicBloomWidgetProvider` (`app/src/main/java/com/example/widget/SonicBloomWidgetProvider.kt`): Size-responsive home-screen `AppWidgetProvider` (`COMPACT`, `STANDARD`, `EXPANDED` layouts via `onAppWidgetOptionsChanged`).
5. `SonicBloomTileService` (`app/src/main/java/com/example/playback/SonicBloomTileService.kt`): Android Quick Settings `TileService`.

---

## 4. Features (Current)

### 4.1 MediaStore Scanning & SAF Audio Import
- **Summary:** Discovers local audio files via `MediaStore` and imports standalone audio files via Android Storage Access Framework or external `ACTION_VIEW` intents.
- **User Behavior:** Grant `READ_MEDIA_AUDIO` (API 33+) or `READ_EXTERNAL_STORAGE` (API ≤ 32), rescan library, import individual/multiple files (`OpenMultipleDocuments`), filter out tracks shorter than `minTrackDurationSec`, and exclude specific folders from scans.
- **Files Involved:** `MusicLibraryRepository.kt`, `SonicBloomApp.kt`, `HomeScreen.kt`, `SonicBloomViewModel.kt`, `SonicBloomTopBar.kt` (`StudioSettingsSheet`).
- **Data / APIs:** `ContentResolver` (`MediaStore.Audio.Media.EXTERNAL_CONTENT_URI`, `MediaStore.Audio.Albums`), `takePersistableUriPermission`, `MediaMetadataRetriever`, `ImportedTrackEntity`.
- **Edge Cases & Limitations:** `ACTION_VIEW` intents targeting non-persistable third-party `content://` URIs may fail after app restart if `takePersistableUriPermission` throws (`SecurityException` is caught via `runCatching`); `MusicLibraryRepository` caps MediaStore art URI probing and filters durations.
- **Status:** ✅ Working

### 4.2 Dual-Player Media3 Playback, Crossfade & Zero-Gap Album Mode
- **Summary:** Background Media3 playback with MediaSession notification controls, dual-player crossfade, album-aware gapless transitions, and soft resume fade-in.
- **User Behavior:** Play/pause, skip next/previous, scrub timeline or waveform, cycle Repeat (`OFF`, `ALL`, `ONE`), toggle Shuffle, enable 1–12 s crossfade, keep zero-gap transitions between consecutive tracks of the same album (`zeroGapAlbumMode`), fade in gently on resume (`softResumeFadeIn`), adjust playback speed (`0.5x–2.0x`), pitch (`0.5x–2.0x`), and skip-silence, or shake device to skip (`shakeToSkipEnabled`).
- **Files Involved:** `SonicBloomPlaybackService.kt`, `PlaybackController.kt`, `NowPlayingScreen.kt`, `SleepAndSpeedDialogs.kt` (`PlaybackSpeedDialog`).
- **Data / APIs:** Media3 `ExoPlayer`, `MediaSession`, `PlaybackParameters`, `SensorManager.TYPE_ACCELEROMETER`, `PlayerPreferences`.
- **Edge Cases & Limitations:** `shouldSkipCrossfadeForAlbum` treats `"Single / Unknown Album"` as non-album tracks so unrelated singles still crossfade; crossfading creates a `stagingPlayer` whose `audioSessionId` differs briefly until it replaces `activePlayer`.
- **Status:** ✅ Working

### 4.3 Real-Time 10-Band Biquad DSP & Hardware Audio Effects
- **Summary:** Dual-layer audio processing combining custom PCM biquad filtering with Android `audiofx` session effects and per-output-route presets.
- **User Behavior:** Toggle global EQ, pick 6 built-in presets (`Flat`, `Bass Boost`, `Acoustic`, `Electronic`, `Vocal`, `Late Night`) or save/delete custom presets, tune the 5-band hardware EQ + Bass Boost + Virtualizer, tune the 10-band studio DSP (`31 Hz`–`16 kHz`), Preamp (`-12..+12 dB`), Stereo Balance (`L/R`), Stereo Width (`0.0x–2.0x`), Mono Downmix, and auto-switch saved EQ profiles across `SPEAKER`, `WIRED`, and `BLUETOOTH`.
- **Files Involved:** `StereoBalanceAudioProcessor.kt`, `AudioEffectManager.kt`, `StudioEffectSheets.kt` (`EqualizerBottomSheet`), `PlaybackController.kt`, `SonicBloomViewModel.kt`, `Entities.kt` (`CustomEqPresetEntity`, `DeviceEqProfileEntity`).
- **Data / APIs:** Media3 `BaseAudioProcessor`, `android.media.audiofx.{Equalizer, BassBoost, Virtualizer, LoudnessEnhancer}`, `AudioManager.registerAudioDeviceCallback`.
- **Edge Cases & Limitations:** `StereoBalanceAudioProcessor` supports 16-bit PCM (`C.ENCODING_PCM_16BIT`) and 32-bit float (`C.ENCODING_PCM_FLOAT`); other exotic PCM bit depths pass through untouched. Hardware `Equalizer`/`Virtualizer` availability varies by OEM HAL and Android emulator audio drivers (sheet surfaces `statusMessage` when unavailable).
- **Status:** ✅ Working (DSP works everywhere PCM 16/float is decoded; hardware FX depends on device HAL)

### 4.4 Real PCM Waveform Extraction, ReplayGain (Track & Album) & Normalization
- **Summary:** Decodes local tracks via `MediaCodec` to compute 56-bucket RMS waveforms, parses track & album ReplayGain/R128 tags, and drives `LoudnessEnhancer`.
- **User Behavior:** Interactive waveform scrub bar on `NowPlayingScreen` (`WaveformScrubber`), automatic volume normalization toggle in Settings (`volumeNormalizationEnabled`), **ReplayGain Album Mode** toggle (`replayGainAlbumMode`) for full-album consistent loudness, and idle background waveform pre-indexing (`isPreIndexingWaveforms`).
- **Files Involved:** `WaveformExtractor.kt`, `AudioTagInspector.kt`, `MusicLibraryRepository.kt`, `SonicBloomViewModel.kt`, `StudioSettingsSheet.kt`, `NowPlayingPanels.kt`.
- **Data / APIs:** `MediaExtractor`, `MediaCodec`, `WaveformPeakEntity` cache (`fileSignature` invalidates stale extractions), `AudioTagInspector.extractReplayGainSummaryFromBytes`, `WaveformExtractor.resolveAlbumOrTrackGainDb` (prefers `REPLAYGAIN_ALBUM_GAIN`/`R128_ALBUM_GAIN` or averages cached album peer gains when album tags are absent).
- **Edge Cases & Limitations:** Falls back cleanly to deterministic hash-seeded `WaveformExtractor.fallbackAmplitudes` if `MediaCodec` cannot decode a format/URI or during Robolectric JVM execution; `AudioTagInspector` scans up to 256 KB header bytes for ID3v2 `TXXX` (`REPLAYGAIN_TRACK_GAIN` / `REPLAYGAIN_ALBUM_GAIN` / `RVA2_*`) and Vorbis/Opus (`REPLAYGAIN_*` / `R128_*`).
- **Status:** ✅ Working

### 4.5 Queue Management, Pinning, Quick Staging, History & Infinite Radio Mix
- **Summary:** Interactive play queue with drag-to-reorder, track pinning, quick staging actions, swipe/remove, save-as-playlist, played-track history stack, and infinite radio auto-queueing.
- **User Behavior:** View current queue, drag handles to reorder (`reorder` callback), pin/unpin priority tracks (`Pinned` badge), open per-row staging menu (`Play next`, `Move to end`, `Move up`, `Move down`), tap `Unpinned` in header to clear unpinned non-current tracks while preserving pinned ones, jump to items, remove items, clear queue, save queue as a playlist, view & replay `queueHistory`, or toggle `infiniteRadioEnabled` to append similar artist/genre/folder tracks automatically when reaching queue end.
- **Files Involved:** `PlaybackController.kt`, `QueueBottomSheet.kt`, `RadioMixGenerator.kt`.
- **Data / APIs:** Media3 `MediaController` timeline, `PlaybackUiState.pinnedTrackIds`, Room `queue_entries` (`SessionQueueEntryEntity` via `MusicLibraryRepository.saveSessionQueue`/`getSessionQueueSnapshot`, falling back cleanly to legacy DataStore `session_queue_ids`/`session_queue_history_ids`), plus `PreferencesRepository` index/position/metadata snapshot.
- **Edge Cases & Limitations:** Large queues and playback histories persist transactionally in Room (`queue_entries`) without bloating DataStore; legacy DataStore session lists are read only as a fallback when Room `queue_entries` is empty.
- **Status:** ✅ Working

### 4.6 Long-Track Auto-Resume & Bookmarks
- **Summary:** Remembers playback position for long tracks and lets users pin named timestamp bookmarks.
- **User Behavior:** Tracks ≥ 15 minutes (`LONG_FORM_RESUME_THRESHOLD_MS = 900_000L` in `PlaybackController.kt`) auto-save `resumePositionMs` in Room (`track_annotations`); when restarted, playback restores the saved position and shows an inline resume prompt pill (`Start Over` / dismiss). Users can also create, jump to, and delete named bookmarks on any track (`TrackBookmarksSheet`).
- **Files Involved:** `PlaybackController.kt`, `SonicBloomViewModel.kt`, `NowPlayingScreen.kt`, `V6ToolSheets.kt` (`TrackBookmarksSheet`), `Entities.kt` (`TrackAnnotationEntity`, `TrackBookmarkEntity`).
- **Data / APIs:** Room `SonicBloomDao` (`updateResumePosition`, `observeBookmarksForTrack`).
- **Edge Cases & Limitations:** Resume position clears to `0L` when track completes normally or user taps Start Over.
- **Status:** ✅ Working

### 4.7 A–B Section Loop & Sleep Timer
- **Summary:** Two-tap A–B segment looping and countdown/end-of-track sleep timer with optional volume fade-out.
- **User Behavior:** Tap A–B button on `NowPlayingScreen` to mark start `A`, tap again to mark end `B`, tap a third time (or `X`) to clear; open Sleep Timer dialog (`15`, `30`, `45`, `60`, `90 min`, or `End of current track`) with fade-out toggle.
- **Files Involved:** `PlaybackController.kt` (`AbLoopCoordinator`, sleep timer coroutine), `NowPlayingScreen.kt`, `SleepAndSpeedDialogs.kt` (`SleepTimerDialog`).
- **Data / APIs:** `PlaybackUiState.loopStartMs`/`loopEndMs`/`sleepTimer`, `PreferencesRepository` (`sleepTimerFadeOut`).
- **Edge Cases & Limitations:** Minimum loop span enforced (`AbLoopCoordinator.MIN_SPAN_MS = 500L`); fade-out pauses playback cleanly and resets player volume to `1.0f`.
- **Status:** ✅ Working

### 4.8 Lyrics Viewer & Tap-to-Sync LRC Studio
- **Summary:** Displays embedded ID3 `USLT`/Vorbis/MP4 lyrics or external `.lrc` files with live sync highlighting, timing offset nudge, and an in-app LRC editor/tap-syncer.
- **User Behavior:** View lyrics tab in `NowPlayingScreen`, import `.lrc`/`.txt` files, nudge timing by `±250 ms` (`-30s..+30s`), tap any synced line to seek, or open `LyricsSyncStudioSheet` to edit text, stamp current playback timestamps per line (`Tap to Sync`), save to Room, or export as `.lrc`.
- **Files Involved:** `LyricsParser.kt`, `LyricsSyncCodec.kt`, `NowPlayingPanels.kt`, `V7StudioSheets.kt` (`LyricsSyncStudioSheet`), `MusicLibraryRepository.kt`.
- **Data / APIs:** Room `TrackLyricsEntity`, Android `CreateDocument("text/plain")` / `OpenDocument`.
- **Edge Cases & Limitations:** Saved edits live in Room (`track_lyrics`) rather than rewriting embedded tags inside the audio file on disk.
- **Status:** ✅ Working

### 4.9 Library Browsing (Albums, Artists, Hierarchical Folders, Genres) & Detail Views
- **Summary:** Multi-tab catalog browser supporting wide-screen list–detail split panes, subfolder breadcrumbs, and batch operations.
- **User Behavior:** Browse `Albums`, `Artists`, `Folders` (recursive directory tree with breadcrumb navigation via `FolderTreeBuilder`), and `Genres`; filter catalog; enter `CollectionDetailScreen` for track listings, album disc/track sorting, play-all, shuffle, M3U export, and multi-select batch actions.
- **Files Involved:** `BrowseScreen.kt`, `CollectionDetailScreen.kt`, `FolderTreeBuilder.kt`, `SonicBloomRoutes.kt`.
- **Data / APIs:** `LibraryUiState`, `FolderTreeNode`, `AlbumSummary`, `ArtistSummary`, `GenreSummary`.
- **Edge Cases & Limitations:** Folder hierarchy relies on `MediaStore.Audio.Media.RELATIVE_PATH` (API 29+) or falls back to `DATA` parent folder name (`folderName`).
- **Status:** ✅ Working

### 4.10 Playlists, Built-in Smart Mixes, Custom Smart Rule Builder & M3U Codec
- **Summary:** User playlists with drag-reordering, 5 built-in smart mixes, a custom rule-based smart playlist builder, and `.m3u` import/export.
- **User Behavior:** Create, rename, delete, and drag-reorder playlists; multi-pick tracks; browse 5 built-in smart mixes (`LIKED`, `MOST_PLAYED`, `RECENTLY_ADDED`, `LOSSLESS_VAULT`, `UNPLAYED_GEMS`); build custom smart playlists with AND/OR rules (`RATING_AT_LEAST`, `LOSSLESS_ONLY`, `GENRE_CONTAINS`, `MOOD_CONTAINS`, `ARTIST_CONTAINS`, `YEAR_AT_LEAST`, `YEAR_RANGE`, `ADDED_WITHIN_DAYS`, `BITRATE_AT_LEAST`, `NEVER_PLAYED`, `MIN_PLAYS`, `MAX_PLAYS`, `MIN_DURATION_MIN`); export/import `.m3u`.
- **Files Involved:** `PlaylistsScreen.kt`, `CollectionDetailScreen.kt`, `V7StudioSheets.kt` (`SmartPlaylistBuilderSheet`), `SmartPlaylistEvaluator.kt`, `M3uPlaylistCodec.kt`.
- **Data / APIs:** Room `PlaylistEntity`, `PlaylistTrackCrossRef`, `CustomSmartPlaylistEntity`; SAF `.m3u` launchers.
- **Edge Cases & Limitations:** `.m3u` import matches tracks against existing scanned tracks by filename/title/URI and reports unmatched lines in snackbar feedback.
- **Status:** ✅ Working

### 4.11 Metadata Overrides, Custom Cover Art, Ratings, Mood Tags & Duplicate Finder
- **Summary:** Non-destructive tag & artwork customization, 1–5 star ratings, mood tags, and duplicate track detection/cleanup.
- **User Behavior:** Edit single-track or batch Title/Artist/Album/Genre/Year overrides, set 1–5 star ratings, attach/remove mood tag chips, assign custom cover art via Android Photo Picker (`PickVisualMedia`), reset overrides, and scan for duplicate tracks (exact title+artist+duration or file size) with side-by-side codec/bitrate/sample-rate/size comparison, reclaimable storage readout, one-tap `"Select Lower Quality"`, batch folder exclusion, and confirmed deletion (`MediaStore.createDeleteRequest` on API 30+ and transactional Room cleanup for SAF-imported copies).
- **Files Involved:** `TrackActionSheets.kt` (`TrackDetailsDialog`, `BatchTagEditorDialog`), `V6ToolSheets.kt` (`DuplicateTracksSheet`), `DuplicateTrackFinder.kt`, `MusicLibraryRepository.kt`, `SonicBloomLaunchers.kt`, `ArtworkColorExtractor.kt` (`ArtDiskCacheManager`).
- **Data / APIs:** Room `TrackMetadataOverrideEntity`, `TrackAnnotationEntity`; `MediaStore.createDeleteRequest` (`ActivityResultContracts.StartIntentSenderForResult`); internal app storage (`filesDir/custom_art/`).
- **Edge Cases & Limitations:** Metadata overrides live in Room and do not write back to `.mp3`/`.flac` file headers on shared storage (avoids Scoped Storage `RecoverableSecurityException` prompts).
- **Status:** ✅ Working

### 4.12 Global Search, Listening Insights (Heatmap & Streaks) & JSON Backup/Restore
- **Summary:** Unified search across tracks/albums/artists/genres/playlists, listening analytics dashboard, and full JSON library metadata backup/restore.
- **User Behavior:** Search globally with persisted recent query chips; inspect total plays, listening hours, 7-day bar chart, multi-week GitHub-style activity heatmap, current/longest day streaks, top tracks/artists, and codec breakdown; export/import `sonicbloom_backup.json` (playlists, favorites, play history, bookmarks, tag overrides, lyrics, custom EQ presets, annotations, smart playlists, daily stats, device EQ profiles).
- **Files Involved:** `GlobalSearchSheet.kt`, `ListeningInsightsSheet.kt`, `ListeningAnalytics.kt`, `LibraryBackupCodec.kt`, `MusicLibraryRepository.kt`.
- **Data / APIs:** `kotlinx.serialization.json.Json`, Room `DailyListeningStatEntity`, SAF JSON launchers.
- **Edge Cases & Limitations:** `SonicBloomBackupV1` backs up app-owned metadata and playlist references (track IDs), not raw audio binaries.
- **Status:** ✅ Working

### 4.13 Visual Polish, Adaptive Layouts, Drive Mode, Widget, QS Tile & Shortcuts
- **Summary:** Dynamic album-art palette extraction, Vinyl/Spectrum stage modes, swipe-to-skip artwork, Drive Mode, Home customization, AppWidget, QS Tile, and Dynamic Shortcuts.
- **User Behavior:** Switch Theme (`SYSTEM`, `LIGHT`, `DARK`), toggle Android 12+ Material You or pick 6 Studio Accent Presets, reorder/hide Home screen sections (`HomeCustomizeDialog`), swipe Now Playing artwork horizontally to skip tracks or switch between `COVER`, spinning `VINYL` (with animated tonearm), and real-time 16-band `SPECTRUM` + VU meters (`NowPlayingV6Stage.kt`), launch distraction-free `DriveModeScreen`, control playback from home-screen widget or Quick Settings tile.
- **Files Involved:** `Theme.kt`, `HomeScreen.kt`, `NowPlayingScreen.kt`, `NowPlayingV6Stage.kt`, `DriveModeScreen.kt`, `MiniPlayerBar.kt`, `V7StudioSheets.kt`, `SonicBloomWidgetProvider.kt`, `SonicBloomTileService.kt`, `MainActivity.kt`.
- **Data / APIs:** `SharedTransitionLayout` (`np_container`, `np_artwork`), `RemoteViews`, `TileService`, `ShortcutManagerCompat`.
- **Edge Cases & Limitations:** `LiveAudioMeter` spectrum falls back to idle/zero when paused; `SonicBloomWidgetProvider` inspects `AppWidgetManager.getAppWidgetOptions` (`onAppWidgetOptionsChanged` + updates) to pick `COMPACT` (`widget_sonicbloom_compact.xml`, `< 230dp` width), `STANDARD` (`widget_sonicbloom.xml`), or `EXPANDED` (`widget_sonicbloom_expanded.xml`, `>= 115dp` height with `widget_time_elapsed` / `widget_time_total` timestamps) and updates `widget_progress` on playback ticks, track transitions, play-state/favorite changes, and widget taps (`updatePeriodMillis="0"`).
- **Status:** ✅ Working

### 4.14 Error Log & Offline Crash Diagnostics
- **Summary:** Automatic offline capture, privacy redaction, root-cause classification, triage workflow, and secure export/sharing for crashes and non-fatal errors.
- **User Behavior:** Open Settings → **Diagnostics & Error Log** card (shows live unresolved `NEW` + `OPEN` count badge); search, filter by Severity (`FATAL`, `ERROR`, `WARNING`), Status (`NEW`, `OPEN`, `RESOLVED`, `IGNORED`), and Likely Cause (`APP`, `DEVICE`, `NETWORK`, `THIRD_PARTY_SERVICE`, `UNKNOWN`); inspect detail dialog telemetry (`Timestamp`, `App Version`, `Device Model`, `OS Version`, `Steps to Reproduce` breadcrumbs, redacted monospace stack trace); toggle status, delete individual logs, clear resolved/all logs, copy summary to clipboard, save redacted `.json`/`.txt` via SAF, or share via `FileProvider`.
- **Files Involved:** `AppErrorLogger.kt`, `ErrorDiagnosticsEngine.kt`, `ErrorLogModels.kt`, `ErrorLogRepository.kt`, `ErrorLogDiagnosticsDelegate.kt`, `ErrorLogSheet.kt`, `StudioSettingsSheet.kt`, `SonicBloomLaunchers.kt`, `res/xml/file_paths.xml`.
- **Data / APIs:** Chained `Thread.UncaughtExceptionHandler` + `pending_crash_log.json` crash recovery, `BreadcrumbRecorder` (15-step FIFO), `PrivacyRedactor` (strips `/storage/...` paths, `content://` URIs, emails, JWT/Bearer secrets, URLs, IPv4 addresses before persistence), `ErrorCauseClassifier`, Room `ErrorLogEntity` (`error_logs`, capped at 500 entries / 30 days), `FileProvider` (`cacheDir/shared_logs/`).
- **Edge Cases & Limitations:** 100% offline/local; diagnostics only capture in-app fatal/non-fatal exceptions and recent app breadcrumbs, not OS-level native tombstones.
- **Status:** ✅ Working

---

## 5. UI / UX

### Screen-by-Screen Inventory

| Screen / Overlay | File | Purpose & Key Elements |
| :--- | :--- | :--- |
| **Home** | `app/src/main/java/com/example/ui/screens/HomeScreen.kt` | Customizable sections (`HomeSectionKey`), permission onboarding card, hero banner (`img_sonicbloom_hero`), Quick Resume card, Listening Insights card, Quick Actions, Smart Mixes carousel, Recently Played, Favorites Mix, Audio Folders |
| **Tracks** | `app/src/main/java/com/example/ui/screens/TracksScreen.kt` | Searchable, filterable (`All`, `Liked`, `MP3`, `Lossless`, `Imported`), sortable (`Title`, `Artist`, `Duration`, `Date Added`, `Most Played`, asc/desc) list with swipe gestures & multi-select batch bar |
| **Browse** | `app/src/main/java/com/example/ui/screens/BrowseScreen.kt` | Tabbed `Albums`, `Artists`, `Folders` (hierarchical tree + breadcrumbs), `Genres`; uses two-pane List–Detail split when `maxWidth >= 840.dp` |
| **Playlists** | `app/src/main/java/com/example/ui/screens/PlaylistsScreen.kt` | 5 built-in Smart Mixes, user-created Playlists, Custom Rule Smart Playlists (`SmartPlaylistBuilderSheet`), M3U import; two-pane List–Detail when `maxWidth >= 840.dp` |
| **Collection Detail** | `app/src/main/java/com/example/ui/screens/CollectionDetailScreen.kt` | Reusable detail view for Album, Artist, Folder, Genre, Playlist, Smart Mix, and Custom Smart Playlist with artwork header, Play/Shuffle, M3U export, playlist drag-reorder, and multi-select batch editing |
| **Now Playing (Overlay)** | `app/src/main/java/com/example/ui/screens/NowPlayingScreen.kt` | Full-screen modal overlay (with shared-bounds transition from `MiniPlayerBar`), two-pane adaptive layout at `>= 840.dp`, swipeable artwork/Vinyl/Spectrum stage (`NowPlayingV6Stage`), active output route pill, dynamic palette tinting, `48.dp` accessible Waveform scrubber, A–B loop, Bookmarks/Lyrics/Up Next/Drive Mode/EQ/Speed/Sleep Timer actions |
| **Drive Mode (Overlay)** | `app/src/main/java/com/example/ui/screens/DriveModeScreen.kt` | High-contrast car/dock overlay with oversized Play/Pause (`92.dp`), Skip Prev/Next (`72.dp`), Favorite toggle, and tablet max-width (`640.dp`) |
| **Modal Sheets & Dialogs** | `StudioEffectSheets.kt`, `SleepAndSpeedDialogs.kt`, `QueueBottomSheet.kt`, `StudioSettingsSheet.kt`, `ErrorLogSheet.kt`, `TrackActionSheets.kt`, `V6ToolSheets.kt`, `V7StudioSheets.kt`, `GlobalSearchSheet.kt`, `ListeningInsightsSheet.kt` | 18 modals: `EqualizerBottomSheet`, `SleepTimerDialog`, `PlaybackSpeedDialog`, `QueueBottomSheet`, `StudioSettingsSheet`, `ErrorLogSheet`, `ErrorLogDetailDialog`, `ListeningInsightsSheet`, `GlobalSearchSheet`, `TrackBookmarksSheet`, `DuplicateTracksSheet`, `HomeCustomizeDialog`, `SmartPlaylistBuilderSheet`, `LyricsSyncStudioSheet`, `TrackOptionsBottomSheet`, `AddToPlaylistDialog`, `BatchTagEditorDialog`, `MultiTrackPickerDialog`, `TrackDetailsDialog` |

### Component Library & Design System

Built exclusively on **Material Design 3** (`androidx.compose.material3`) with shared custom components in `app/src/main/java/com/example/ui/components/`:
- `SonicBloomTopBar.kt`: Editorial header bar with global search, rescan, insights, and settings triggers.
- `StudioSettingsSheet.kt`: Modularized Studio Preferences, DSP normalization/crossfade toggles, backup/restore, and **Diagnostics & Error Log** card with unresolved count badge.
- `ErrorLogSheet.kt`: Offline crash & error viewer with search, multi-facet filter chips, redacted export/share/copy bar, and `ErrorLogDetailDialog`.
- `LibraryFeedbackComponents.kt`: Reusable `BatchSelectionBar`, `StudioEmptyState`, and `StudioErrorBanner`.
- **NowPlayingScreen (`app/src/main/java/com/example/ui/screens/NowPlayingScreen.kt`):** Velocity-aware header swipe-to-dismiss (`VelocityTracker` + spring `translationY` feedback), shared-bounds transition, artwork/Vinyl/Spectrum stage, and adaptive two-pane layout.
- `MiniPlayerBar.kt`: Persistent playback bar with shared-bounds container (`np_container`) and artwork (`np_artwork`), horizontal swipe-to-skip, vertical swipe-up to expand, interactive `mini_player_scrub_bar` (tap, drag scrub, and TalkBack `SetProgress`), and inline elapsed/total timestamps when `maxWidth >= 500.dp`.
- `AudioArtwork.kt`: Coil-backed cover renderer with vinyl fallback (`img_vinyl_bloom_art`), plus `BatchSelectionBar` and `StudioEmptyState`.
- `NowPlayingPanels.kt` & `NowPlayingV6Stage.kt`: Custom `Canvas` waveform scrubber, 16-band audio spectrum/VU visualizer, rotating vinyl disc + animated tonearm, synced lyrics pager, and inline queue panel.

### Color Palette, Typography & Shapes

Defined in `Color.kt`, `Theme.kt`, and `Type.kt`:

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
  - `display*` / `headline*`: `Syne` (`res/font/syne.ttf`, `19.sp`–`36.sp`, SemiBold/Bold)
  - `title*` / `body*` / `labelLarge`: `Plus Jakarta Sans` (`res/font/plus_jakarta_sans.ttf`, `12.sp`–`19.sp`)
  - `labelMedium` / `labelSmall`: `JetBrains Mono` (`res/font/jetbrains_mono.ttf`, `10.sp`–`11.sp`, `fontFeatureSettings = "tnum"` for timestamps, bitrates, and EQ dB readouts)
- **Shapes (`Theme.kt`):** `small = 10.dp`, `medium = 16.dp`, `large = 22.dp`, `extraLarge = 28.dp`.

### Layout Breakpoints & Navigation Model

- **Top-Level Navigation (`SonicBloomRoutes.kt`, `SonicBloomNavGraph.kt`, `SonicBloomApp.kt`):** `NavHost` with 4 saved-state destinations (`HomeRoute`, `TracksRoute`, `BrowseRoute`, `PlaylistsRoute`) + 6 `@Serializable` detail destinations (`AlbumDetailRoute`, `ArtistDetailRoute`, `FolderDetailRoute`, `GenreDetailRoute`, `PlaylistDetailRoute`, `CustomSmartPlaylistDetailRoute`), plus `SonicBloomLaunchers.kt` for permission/SAF/PhotoPicker activity results.
- **Responsive Breakpoints (`BoxWithConstraints`):**
  - `< 600.dp` (Compact phone): Bottom `NavigationBar` + full-width `MiniPlayerBar` docked above it.
  - `>= 600.dp` (Medium/Expanded): Left `NavigationRail` + floating `MiniPlayerBar` centered at bottom (`widthIn(max = 600.dp)`).
  - `>= 840.dp` (Tablet/Landscape): Two-pane List–Detail layout in `BrowseScreen`, `PlaylistsScreen`, and side-by-side artwork/lyrics-queue stage in `NowPlayingScreen`.
  - `DriveModeScreen`: Content constrained to `.widthIn(max = 640.dp)`.
- **Overlays:** `NowPlayingScreen` and `DriveModeScreen` use `AnimatedVisibility` + `BackHandler` inside `SharedTransitionLayout` rather than `NavHost` destinations so state-driven shared-bounds expansion (`np_container`, `np_artwork`) works smoothly across any tab.

### Accessibility, Animations & Look/Feel

- **Accessibility:** Interactive buttons and badges enforce M3 `48.dp+` touch targets (`NowPlayingScreen` route/A–B badges wrapped in `defaultMinSize(48.dp)`, Drive Mode buttons `72.dp`–`92.dp`), `InteractiveWaveformBar` enforces `48.dp` min height with TalkBack `ProgressBarRangeInfo` and `SetProgress` seeking semantics, strings reside in `strings.xml`, icons/images specify `contentDescription` (null for purely decorative visuals), and **270+ `Modifier.testTag(...)`** annotations cover controls and cards.
- **Animations & Reduce Motion:** `LocalReduceMotion` combines system `Settings.Global.ANIMATOR_DURATION_SCALE == 0f` with the in-app **Reduce Motion** toggle in `StudioSettingsSheet`, disabling spinning vinyl/pulse/spectrum/VU oscillations, navigation transitions (`EnterTransition.None`/`ExitTransition.None`), and `MiniPlayerBar`/`NowPlayingScreen`/`DriveModeScreen` `AnimatedVisibility` motion when enabled. When enabled normally: `SharedTransitionLayout` shared bounds (`np_container`, `np_artwork`), `animateColorAsState` (450 ms dynamic palette transitions), spring slide-ins, continuous vinyl rotation, tonearm angle tween, and 16-band spectrum bars.
- **Look & Feel:** Editorial dark-first "Nocturnal Studio" aesthetic (with warm alabaster light counterpart) blending geometric display headers (`Syne`), crisp tabular telemetry (`JetBrains Mono`), subtle tinted surfaces, and dense pro-audio tooling presented cleanly via bottom sheets.

---

## 6. Data & State

### Domain Models (`app/src/main/java/com/example/data/model/AudioTrack.kt`)

| Model | Key Fields |
| :--- | :--- |
| `AudioTrack` | `id: String`, `contentUri: String`, `title: String`, `artist: String`, `album: String`, `albumId: Long`, `durationMs: Long`, `albumArtUri: String?`, `folderName: String`, `mimeType: String`, `bitrateKbps: Int?`, `sizeBytes: Long`, `dateAddedSec: Long`, `isImported: Boolean`, `isFavorite: Boolean`, `playCount: Int`, `lastPlayedAt: Long`, `isMetadataOverridden: Boolean`, `genre: String`, `trackNumber: Int`, `discNumber: Int`, `year: Int`, `sampleRateHz: Int?`, `channelCount: Int?`, `replayGainDb: Float?`, `hasCustomArtwork: Boolean`, `rating: Int`, `moodTags: List<String>`, `resumePositionMs: Long`, `relativeFolderPath: String` |
| `PlaylistInfo` | `id: Long`, `name: String`, `trackIds: List<String>`, `coverArtUri: String?` |
| `CustomSmartPlaylist` | `id: Long`, `name: String`, `ruleSet: SmartPlaylistRuleSet` (`matchAll: Boolean`, `rules: List<SmartPlaylistRule>`), `trackIds: List<String>`, `coverArtUri: String?` |
| `TrackBookmark` | `id: Long`, `trackId: String`, `positionMs: Long`, `label: String`, `createdAt: Long` |
| `TrackLyrics` | `trackId: String`, `lines: List<LyricsLine>`, `isSynced: Boolean`, `sourceLabel: String`, `offsetMs: Int` |
| `WaveformData` | `trackId: String`, `amplitudes: List<Float>`, `isRealPcm: Boolean`, `suggestedGainDb: Float`, `replayGainDb: Float?`, `albumReplayGainDb: Float?`, `sampleRateHz: Int?`, `channelCount: Int?` |
| `EqualizerState` | `isAvailable`, `isEnabled`, `minLevelMb`, `maxLevelMb`, `bands: List<EqualizerBandUi>`, `dspBands: List<EqualizerBandUi>` (10 bands: `31..16000 Hz`), `stereoWidth: Float`, `activeOutputRoute: AudioOutputRoute`, `autoSwitchByOutput`, `activePreset`, `bassBoostStrength`, `virtualizerAvailable`, `virtualizerStrength`, `normalizationAvailable`, `customPresets: List<String>`, `statusMessage: String?` |
| `DeviceEqProfile` | `route: AudioOutputRoute`, `dspBandLevelsMb: List<Int>`, `preampDb: Float`, `stereoWidth: Float`, `bassBoostStrength: Int`, `virtualizerStrength: Int`, `monoDownmix: Boolean` |
| `ListeningInsights` | `totalPlays`, `totalListeningMs`, `topTracks`, `topArtists`, `formatBreakdown`, `dominantFormat`, `currentStreakDays`, `longestStreakDays`, `heatmapDays: List<ListeningHeatmapDay>`, `weeklyBars: List<WeeklyListeningBar>` |
| `ErrorLogEntry` | `id: Long`, `timestampMs`, `appVersion`, `deviceModel`, `osVersion`, `severity: ErrorSeverity`, `status: ErrorStatus`, `likelyCause: ErrorCause`, `component`, `errorType`, `message` (redacted), `stackTrace` (redacted), `contextSummary`, `stepsToReproduce: List<String>` *(defined in `ErrorLogModels.kt`)* |
| `PlaybackUiState` | `queue`, `currentIndex`, `currentTrack`, `queueHistory`, `pinnedTrackIds`, `isPlaying`, `positionMs`, `durationMs`, `shuffleEnabled`, `repeatMode`, `playbackSpeed`, `playbackPitch`, `skipSilenceEnabled`, `stereoBalance`, `preampGainDb`, `monoDownmixEnabled`, `infiniteRadioEnabled`, `activeRouteInfo: DeviceRouteInfo`, `pendingResumePromptTrackId`, `sleepTimer: SleepTimerState`, `loopStartMs`, `loopEndMs`, `isReady`, `errorMessage` *(defined in `PlaybackController.kt`)* |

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
| `error_logs` | `ErrorLogEntity` | `id` (PK auto), `timestampMs` (indexed), `appVersion`, `deviceModel`, `osVersion`, `severity` (indexed), `status` (indexed), `likelyCause`, `component`, `errorType`, `message`, `stackTrace`, `contextSummary`, `stepsJson` |
| `queue_entries` | `SessionQueueEntryEntity` | `(listKind, position)` PK, `listKind` (indexed: `"QUEUE"` or `"HISTORY"`), `trackId` |

*Migrations:* Explicit `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`, `MIGRATION_4_5`, `MIGRATION_5_6`, `MIGRATION_6_7`, and `MIGRATION_7_8` are defined with `.fallbackToDestructiveMigration(dropAllTables = false)`.

### DataStore & File Storage (`PreferencesRepository.kt`, `ArtworkColorExtractor.kt`, `ErrorLogRepository.kt`)

- **DataStore (`sonicbloom_prefs`):** Stores 38 preference keys covering speed, pitch, skip-silence, stereo balance, preamp gain, mono downmix, stereo width, 10-band DSP CSV, hardware EQ/preset/bass/virtualizer, auto-switch device EQ, shuffle/repeat, crossfade seconds, zero-gap album mode, soft resume fade-in, normalization, ReplayGain album mode, min track duration, excluded folders JSON, theme mode, Material You, accent preset, reduce motion override, Bluetooth autoplay, keep screen on, artwork stage mode, sleep timer fade-out & auto-bookmark, infinite radio, shake-to-skip, recent searches JSON, Home layout JSON, and `PlaybackSessionSnapshot` (`session_queue_ids`, `session_queue_history_ids`, `session_current_index`, `session_position_ms`, `session_last_*`).
- **Internal App Files:** Custom track artwork copied into `context.filesDir/custom_art/` (`ArtDiskCacheManager` manages cleanup of orphaned files & Coil disk cache size reporting); synchronous uncaught crash fallback saved to `filesDir/pending_crash_log.json` and promoted to Room on next launch; shareable diagnostics written cleanly to `cacheDir/shared_logs/` (`FileProvider` `@xml/file_paths`).

### State Management & Android Permissions

- **StateFlows (`SonicBloomViewModel.kt`, `ErrorLogDiagnosticsDelegate.kt`, `EqualizerPreferencesDelegate.kt`):**
  - `libraryState: StateFlow<LibraryUiState>`
  - `playbackState: StateFlow<PlaybackUiState>`
  - `equalizerState: StateFlow<EqualizerState>`
  - `liveAudioMeter: StateFlow<AudioMeterSnapshot>`
  - `dynamicColors: StateFlow<DynamicTrackColors>`
  - `currentWaveform: StateFlow<WaveformData>`
  - `currentTrackLyrics: StateFlow<TrackLyrics?>`
  - `currentTrackBookmarks: StateFlow<List<TrackBookmark>>`
  - `selectedTrackIds: StateFlow<Set<String>>`
  - `globalSearchQuery: StateFlow<String>` & `globalSearchResults: StateFlow<GlobalSearchResults>`
  - `duplicateGroups: StateFlow<List<DuplicateGroup>>`
  - `deviceEqProfiles: StateFlow<Map<AudioOutputRoute, DeviceEqProfile>>`
  - `errorLogFilter: StateFlow<ErrorLogFilter>`, `errorLogs: StateFlow<List<ErrorLogEntry>>`, `filteredErrorLogs: StateFlow<List<ErrorLogEntry>>`, `unresolvedErrorCount: StateFlow<Int>`
- **Permissions (`AndroidManifest.xml` & `SonicBloomApp.kt`):**
  - Runtime: `READ_MEDIA_AUDIO` (API 33+) or `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`), plus `POST_NOTIFICATIONS` (API 33+, requested after audio access is granted).
  - Normal / Service: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`, `MODIFY_AUDIO_SETTINGS`.
  - No user accounts or authentication model exist; media selection uses zero-permission `PickVisualMedia` (images) and SAF `OpenDocument`/`OpenMultipleDocuments`/`OpenDocumentTree`.

---

## 7. How to Run / Build / Test / Deploy

### Prerequisites

- **JDK:** Java 11+ (matching `JavaVersion.VERSION_11` in `app/build.gradle.kts`).
- **Android SDK:** `compileSdk` 36 (minor 1) installed, `ANDROID_SDK_ROOT` set in environment (do **not** create `local.properties`).
- **Gradle:** System `gradle` binary on `PATH` (in this container environment, `./gradlew` / `gradlew` wrapper is unsupported — invoke `gradle` directly).

### Setup & Dependencies

1. Ensure `.env.example` exists (Secrets Gradle Plugin reads it automatically; `.env` is optional since no third-party API keys are required).
2. Dependencies resolve from `google()` and `mavenCentral()` configured in `settings.gradle.kts`.

### Build, Lint & Run Commands

```bash
# Compile debug APK (resolves dependencies + KSP + Kotlin/Compose)
gradle :app:assembleDebug

# Run Android Lint
gradle :app:lintDebug

# Build release APK (requires KEYSTORE_PATH, STORE_PASSWORD, KEY_PASSWORD env vars)
gradle :app:assembleRelease
```

*Note:* There is no dev server (native Android app). In AI Studio, the streaming emulator installs `:app:assembleDebug` automatically after builds. On a local workstation with `adb`, install `app/build/outputs/apk/debug/app-debug.apk` via `adb install -r`.

### Test Commands

```bash
# Standard JVM unit + Robolectric tests (when Maven Central is reachable)
gradle :app:testDebugUnitTest

# Offline Robolectric execution in restricted/cached environments (passes properties via app/build.gradle.kts)
gradle :app:testDebugUnitTest -Drobolectric.offline=true -Drobolectric.dependency.dir=<path-to-cached-robolectric-jars>
```

- **Current Test Suite (`app/src/test/java/com/example/` — 126 `@Test` methods across 15 files):**
  - `FormattersAndModelsTest.kt` (6 tests)
  - `LyricsAndArtworkUtilsTest.kt` (3 tests)
  - `SonicBloomUiRobolectricTest.kt` (10 tests)
  - `V4EngineAndLibraryTest.kt` (5 tests)
  - `V5FeaturesAndUiTest.kt` (13 tests)
  - `V6FeaturesAndUiTest.kt` (16 tests)
  - `V7FeaturesAndUiTest.kt` (18 tests)
  - `AuditFixesAndRegressionTest.kt` (11 tests)
  - `Phase2ImprovementsTest.kt` (7 tests)
  - `Phase3ImprovementsTest.kt` (7 tests)
  - `ErrorLogDiagnosticsTest.kt` (8 tests)
  - `Phase4ImprovementsTest.kt` (5 tests)
  - `Phase5ImprovementsTest.kt` (4 tests)
  - `Phase6ImprovementsTest.kt` (6 tests)
  - `Phase7ImprovementsTest.kt` (7 tests)
- **Instrumented Tests:** None (`app/src/androidTest/` does not exist).

### Deployment Target & Signing

- **`app/build.gradle.kts` Signing Configs:**
  - `debug`: uses `${rootDir}/debug.keystore` (generated from `debug.keystore.base64` in AI Studio builds).
  - `release`: enables `isMinifyEnabled = true` and `isShrinkResources = true` (with `app/proguard-rules.pro`), reading `KEYSTORE_PATH` (default `${rootDir}/my-upload-key.jks`), `STORE_PASSWORD`, `KEY_PASSWORD`, alias `"upload"`.
- **Important Caveat:** `defaultConfig.applicationId` is currently still `"com.example"` (`app/build.gradle.kts:14`), which must be changed to a unique reverse-domain ID before Google Play / Play Console publication.

---

## 8. Conventions & Code Style

- **Naming Conventions:**
  - Kotlin files & Composables use `PascalCase` (`NowPlayingScreen.kt`, `MiniPlayerBar.kt`).
  - ViewModel state classes end in `UiState` (`LibraryUiState`, `PlaybackUiState`); one-shot events use `sealed interface UiEvent`.
  - Room entities end in `Entity` (`TrackAnnotationEntity`, `ErrorLogEntity`) or `CrossRef` (`PlaylistTrackCrossRef`).
  - Route keys are `@Serializable` `data object` / `data class` ending in `Route` (`SonicBloomRoutes.kt`).
  - XML string keys follow snake_case domain prefixes (`nav_`, `action_`, `home_`, `empty_`, `filter_`, `sort_`, `browse_tab_`, `playlist_`, `cd_`).
  - Compose testability uses `Modifier.testTag("<snake_case_name>")` (270+ tags placed across screens and sheets).
- **Folder Organization (`app/src/main/java/com/example/`):**
  - `data/local/` — Room entities, DAO, DB + migrations, DataStore preferences
  - `data/model/` — Domain models & enums
  - `data/repository/` — Repositories (`MusicLibraryRepository`, `ErrorLogRepository`)
  - `diagnostics/` — Offline crash handler & non-fatal diagnostic logger (`AppErrorLogger`)
  - `playback/` — Service, controller, AudioProcessor, AudioFX manager, Quick Settings tile
  - `widget/` — `AppWidgetProvider`
  - `ui/theme/` — Colors, M3 theme, Typography, Shapes, `LocalReduceMotion`
  - `ui/navigation/` — `@Serializable` routes
  - `ui/screens/` — Full-page screen composables
  - `ui/components/` — Reusable bars, sheets, dialogs, artwork renderers
  - `ui/util/` — Pure Kotlin codecs, parsers, extractors, analytics, diagnostics redaction/classification (`object` singletons)
  - `ui/viewmodel/` — `SonicBloomViewModel`, `LibraryUiStateComputer`, `EqualizerPreferencesDelegate`, `ErrorLogDiagnosticsDelegate`
- **Formatting & Imports:** Follows `kotlin.code.style=official` (`gradle.properties`), 4-space indentation, explicit imports (no wildcard overuse), `@OptIn(UnstableApi::class)` for Media3 `BaseAudioProcessor`, `@OptIn(ExperimentalSharedTransitionApi::class)` for shared transitions.
- **Git / Commit Conventions:** No `.git` hooks, commitlint, or changelog templates exist in the repository (`⚠️ UNCLEAR — verify` if external git history exists outside the workspace).

---

## 9. Known Issues, TODOs & Tech Debt

### TODO / FIXME / HACK Comments

- **0 unresolved `TODO` / `FIXME` / `HACK` / `XXX` / `WORKAROUND` markers** exist in `app/src/`. *(Note: `"TXXX"` appears in `AudioTagInspector.kt:96` and `V5FeaturesAndUiTest.kt:88` solely as the ID3v2 User-Defined Text frame identifier.)*

### Architectural Debt, Bugs & Incomplete Edges

1. **Remaining Large Source Files (>500 lines):** While `SonicBloomApp.kt`, `StudioEffectSheets.kt`, `StudioSettingsSheet.kt`, `SonicBloomModalHost.kt`, `LibraryUiStateComputer.kt`, and ViewModel delegates were modularized, several files remain over 500 lines:
   - `SonicBloomViewModel.kt`, `MusicLibraryRepository.kt`, `PlaybackController.kt`, `NowPlayingScreen.kt`, `BrowseScreen.kt`, `HomeScreen.kt`, `V7StudioSheets.kt`, `TrackActionSheets.kt`, `SonicBloomPlaybackService.kt`.
2. **Default Template `applicationId` (`app/build.gradle.kts:14`):** `applicationId = "com.example"` prevents publishing to Play Store or co-installing alongside other template apps.
3. **Unused AI Template Artifacts & Repository Clutter:**
   - Root contains three large unreferenced `.zip` archives (`sonicbloom_complete_project.zip`, `sonicbloom_complete_project-1.zip`, `xmusic_raw_extracted.zip`) and `.build-outputs/app-debug.apk`.
   - `metadata.json` (`MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API`) and `.env.example` (`# GEMINI_API_KEY=...`) remain from the project template even though SonicBloom makes zero Gemini/network calls.
4. **Non-Destructive Tag & Lyrics Edits Only:** `TrackDetailsDialog`, `BatchTagEditorDialog`, and `LyricsSyncStudioSheet` save changes to Room (`track_metadata_overrides`, `track_lyrics`), never writing back to the underlying audio files (`ID3` / `FLAC` tags) on external storage.
5. **Dual-Player Crossfade Hardware EQ Transition:** While `SonicBloomPlaybackService` isolates active and staging players on separate `StereoBalanceAudioProcessor` DSP instances (gating meter writes via `isMeterPublisher`) and `AudioEffectManager` preserves `"Custom"` and `"Device:"` bands across `attachToAudioSession` handoffs, Android's hardware `Equalizer`/`BassBoost` HAL still attaches one `audioSessionId` at a time.
6. **Testing Gaps:** Zero real-device instrumentation tests (`androidTest/`), meaning real `MediaCodec` PCM decoding, `Equalizer` HAL behavior across Bluetooth codecs, and `MediaSession` lock-screen controls are only exercised manually or via Robolectric shadows.

### Performance Concerns

- **Combined `StateFlow` Recomputation (`SonicBloomViewModel.kt` & `LibraryUiStateComputer.kt`):** `LibraryProjectionCache` splits structural catalog keys (`StructuralTrackKey`: ID/title/artist/album/genre/year/folders/art/duration/size) from insights keys (`InsightsTrackKey`) and volatile playback/annotation slices (`BaseSlicesSnapshot`), so single-track rating/mood/resume/waveform updates or search/filter/sort/theme changes avoid rebuilding albums, artists, folders, folder trees, genres, or insights; only Room `combine(...)` itself still emits an updated `allTracks` list on annotation writes.
- **Idle Waveform Pre-Indexing (`MusicLibraryRepository.kt`):** `runIdleWaveformPreIndex()` already pauses when `isBackgroundIndexingConstrained()` detects Power Saver mode or `THERMAL_STATUS_MODERATE`+, and paces tracks at 350 ms; additional charging-only or user-configurable limits could help on massive unindexed libraries.

---

## 10. Open Areas for Improvement

### 🚀 New Feature Ideas
1. **True File-Tag Writing (Scoped Storage `createWriteRequest`):** Allow users to optionally commit `TrackMetadataOverrideEntity` and synced `USLT`/`SYLT` lyrics directly into `.mp3`/`.flac` files using `MediaStore.createWriteRequest()` so edits survive device transfers.
2. **31-Band / Parametric Equalizer & AutoEq Headphone Import:** Extend `StereoBalanceAudioProcessor` to load `.txt` parametric AutoEq curves (Q-factor + frequency + gain) for specific wired/Bluetooth headphone models alongside the 10-band graphic DSP.
3. **Saved Named Queue Snapshots (`QueueSnapshotEntity`):** Complement the existing queue pinning and quick-staging (`Play next`, `Move to end`, `Unpinned`) with named queue snapshots so users can switch between a workout queue and a podcast queue without losing positions.

### ✨ Existing-Feature Enhancements
4. **Media3 `MediaLibraryService` / Android Auto Browse Tree:** Expose `Albums`, `Artists`, `Playlists`, and `Smart Mixes` via Media3 `MediaLibrarySession` for native car head-unit browsing alongside `DriveModeScreen`.

### 🐛 Likely Bug Fixes & ⚡ Code-Quality Wins
5. **Clean Up `applicationId` & Repo Bloat:** Change `applicationId` from `"com.example"` in `app/build.gradle.kts` to a unique reverse-domain package ID, and remove legacy `.zip` archives from the root directory.
6. **Further Decompose Remaining Large Files:** Split `SonicBloomViewModel.kt`, `MusicLibraryRepository.kt`, `PlaybackController.kt`, and `NowPlayingScreen.kt` below ~500 lines each for maintainability.
7. **Isolate Annotation & Bookmark Tables Outside `MusicLibraryRepository.allTracks`:** Move per-track `rating`/`moodTags`/`resumePositionMs` lookups out of `allTracks`'s Room `combine(...)` into a lightweight map `StateFlow` so single-track writes never re-emit the entire catalog list on huge (5,000+ track) libraries.

---

## 11. Quick-Reference Cheat Sheet

| If you want to change… | Look at… |
| :--- | :--- |
| App name, strings, accessibility labels | `app/src/main/res/values/strings.xml`, `metadata.json`, `settings.gradle.kts` |
| App ID, SDK versions, build variants, R8, signing | `app/build.gradle.kts`, `app/proguard-rules.pro`, `gradle/libs.versions.toml` |
| Permissions, Activity intents, Service/Widget/Tile/FileProvider | `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/file_paths.xml` |
| Theme colors, accent presets, Material You, Reduce Motion, shapes | `app/src/main/java/com/example/ui/theme/Color.kt`, `Theme.kt` |
| Fonts & typography scale (`Syne`, `Plus Jakarta Sans`, `JetBrains Mono`) | `app/src/main/java/com/example/ui/theme/Type.kt`, `app/src/main/res/font/` |
| Navigation routes & arguments | `app/src/main/java/com/example/ui/navigation/SonicBloomRoutes.kt` |
| Root scaffold, adaptive rail/bar, NavHost & SAF launchers | `app/src/main/java/com/example/ui/SonicBloomApp.kt`, `SonicBloomNavGraph.kt`, `SonicBloomLaunchers.kt`, `SonicBloomModalHost.kt` |
| ViewModel `StateFlow`s, UI computation cache & delegates | `app/src/main/java/com/example/ui/viewmodel/SonicBloomViewModel.kt`, `LibraryUiStateComputer.kt`, `EqualizerPreferencesDelegate.kt`, `ErrorLogDiagnosticsDelegate.kt` |
| Domain models & enums (`AudioTrack`, `SmartRuleField`, `EqualizerState`, `ErrorLogEntry`) | `app/src/main/java/com/example/data/model/AudioTrack.kt`, `ErrorLogModels.kt` |
| Room tables, DAOs, schema migrations (v1 → v8) | `app/src/main/java/com/example/data/local/Entities.kt`, `SonicBloomDao.kt`, `SonicBloomDatabase.kt` |
| DataStore preferences & session snapshot keys | `app/src/main/java/com/example/data/local/PreferencesRepository.kt` |
| MediaStore scan, SAF import, JSON backup, thermal/battery waveform pacing | `app/src/main/java/com/example/data/repository/MusicLibraryRepository.kt` |
| Offline crash capture, redaction, cause classification & export | `app/src/main/java/com/example/diagnostics/AppErrorLogger.kt`, `data/repository/ErrorLogRepository.kt`, `ui/util/ErrorDiagnosticsEngine.kt`, `ui/components/ErrorLogSheet.kt` |
| ExoPlayer, crossfade, shake-to-skip, Bluetooth/output route listeners | `app/src/main/java/com/example/playback/SonicBloomPlaybackService.kt` |
| Playback queue, queue history, A–B loop, sleep timer, infinite radio | `app/src/main/java/com/example/playback/PlaybackController.kt` |
| 10-band biquad DSP, stereo width, balance, mono, preamp, VU/FFT meter | `app/src/main/java/com/example/playback/StereoBalanceAudioProcessor.kt` |
| Android hardware EQ, BassBoost, Virtualizer, LoudnessEnhancer, device profiles | `app/src/main/java/com/example/playback/AudioEffectManager.kt` |
| Now Playing screen, Vinyl/Spectrum stage, waveform scrubber, lyrics panel | `app/src/main/java/com/example/ui/screens/NowPlayingScreen.kt`, `ui/components/NowPlayingV6Stage.kt`, `NowPlayingPanels.kt` |
| EQ, Queue, Sleep/Speed dialogs, Settings sheet, Track details/tags | `app/src/main/java/com/example/ui/components/StudioEffectSheets.kt`, `QueueBottomSheet.kt`, `SleepAndSpeedDialogs.kt`, `StudioSettingsSheet.kt`, `TrackActionSheets.kt` |
| Library empty/feedback states & batch selection bar | `app/src/main/java/com/example/ui/components/LibraryFeedbackComponents.kt` |
| Smart rule builder, Home customizer, Lyrics sync studio, Bookmarks, Duplicates | `app/src/main/java/com/example/ui/components/V7StudioSheets.kt`, `V6ToolSheets.kt` |
| Pure codecs & analyzers (LRC, M3U, ReplayGain/ID3, Waveform, Backup, Analytics) | `app/src/main/java/com/example/ui/util/*.kt` |
| Home-screen widget & Quick Settings tile | `app/src/main/java/com/example/widget/SonicBloomWidgetProvider.kt`, `res/layout/widget_sonicbloom*.xml`, `playback/SonicBloomTileService.kt` |
| Automated tests (JVM + Robolectric) | `app/src/test/java/com/example/*.kt` |

---

## How to Use This Document

Read sections **1–6** for context, then jump to section **10** to pick an improvement area. Use section **11** to locate the exact files to read before making edits, and verify any changes using the build and Robolectric test commands in section **7**.
