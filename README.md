<div align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_launcher_art.jpg" width="112" height="112" alt="SonicBloom frosted glass blossom app icon" style="border-radius: 26px;" />

  <h1>SonicBloom</h1>

  <p>
    <strong>An offline-first local audio player for Android crafted with Jetpack Compose Material 3, Media3 ExoPlayer, a custom real-time PCM DSP engine, and an Apple Liquid Glass sunlit yellow-gold design system.</strong>
  </p>

  <p>
    <img src="https://img.shields.io/badge/Offline--First-100%25%20Local-946D00?style=flat-square" alt="100% Offline" />
    <img src="https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=flat-square" alt="Kotlin 2.2.10" />
    <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square" alt="Jetpack Compose Material 3" />
    <img src="https://img.shields.io/badge/Media3-ExoPlayer%201.5.1-0F9D58?style=flat-square" alt="Media3 1.5.1" />
    <img src="https://img.shields.io/badge/Room-v10%20%E2%80%A2%2019%20Entities-FFD43B?style=flat-square&labelColor=09090B" alt="Room v10" />
    <img src="https://img.shields.io/badge/Android-API%2024%20%E2%80%93%2036-3DDC84?style=flat-square" alt="API 24 to 36" />
    <img src="https://img.shields.io/badge/Tests-345%2F345%20Passing-2EA043?style=flat-square" alt="345 of 345 Tests Passing" />
    <img src="https://img.shields.io/badge/Lint-0%20Errors-2EA043?style=flat-square" alt="0 Lint Errors" />
  </p>

  <p>
    <code>applicationId: com.sonicbloom.player</code> &nbsp;&bull;&nbsp;
    <code>versionName: 1.0</code> &nbsp;&bull;&nbsp;
    <strong>Zero Accounts &bull; Zero Ads &bull; Zero Cloud Tracking</strong>
  </p>
</div>

---

## Table of Contents

- [Overview](#overview)
- [Screenshots](#screenshots)
  - [Core Library & Playback Screens](#core-library--playback-screens)
  - [DSP, Lyrics, Drive Mode & Night Listening](#dsp-lyrics-drive-mode--night-listening)
  - [Studio Settings & Customization](#studio-settings--customization)
  - [Bundled In-App Liquid Glass Artwork](#bundled-in-app-liquid-glass-artwork)
- [Design System: Sunlit Yellow-Gold & Liquid Glass](#design-system-sunlit-yellow-gold--liquid-glass)
- [Complete Feature Breakdown](#complete-feature-breakdown)
  - [Library Scanning, SAF Import & Sidecar Lyrics](#1-library-scanning-saf-import--sidecar-lyrics)
  - [Dual-Player Media3 Engine & Transitions](#2-dual-player-media3-engine--transitions)
  - [Custom PCM DSP, Parametric AutoEq & Headphone Ergonomics](#3-custom-pcm-dsp-parametric-autoeq--headphone-ergonomics)
  - [Waveforms, ReplayGain / R128 & Cue Chapters](#4-waveforms-replaygain--r128--cue-chapters)
  - [Queue Workspaces, A–B Loops, Sleep Timer & Bedside Clock](#5-queue-workspaces-ab-loops-sleep-timer--bedside-clock)
  - [Synced Lyrics, Tap-to-Sync Studio & Quote Cards](#6-synced-lyrics-tap-to-sync-studio--quote-cards)
  - [Catalog Browsing, Smart Mixes & Library Hygiene](#7-catalog-browsing-smart-mixes--library-hygiene)
  - [Room-First Metadata & Multi-Format Binary Tag Writeback](#8-room-first-metadata--multi-format-binary-tag-writeback)
  - [Drive Mode 2.0, Android Auto, Widgets & Quick Settings](#9-drive-mode-20-android-auto-widgets--quick-settings)
  - [Listening Insights, Recap Cards, Backups & Diagnostics](#10-listening-insights-recap-cards-backups--diagnostics)
  - [Studio Customizations, Theme Presets & Accessibility](#11-studio-customizations-theme-presets--accessibility)
- [Architecture & Project Structure](#architecture--project-structure)
- [Data Layer, Room v10 Schema & Backup Compatibility](#data-layer-room-v10-schema--backup-compatibility)
- [Multi-Format Audio Writeback Matrix](#multi-format-audio-writeback-matrix)
- [Privacy, Offline Guarantee & Permissions](#privacy-offline-guarantee--permissions)
- [Tech Stack & Dependencies](#tech-stack--dependencies)
- [Building, Testing & Linting](#building-testing--linting)
- [Recent Release Milestones](#recent-release-milestones)

---

## Overview

**SonicBloom** is a production-grade, 100% offline Android music player built for listeners with local **MP3, FLAC, M4A/AAC, ALAC, WAV, OGG, and Opus** collections — from hi-res studio albums to long-form mixes and podcasts.

It combines minimalist **Apple Liquid Glass** clarity with studio-grade audio tooling: a lock-free **10-band biquad + up to 24-filter EqualizerAPO AutoEq parametric DSP processor**, **Bauer headphone crossfeed** and **Night Leveler compression**, **per-output-route / per-Bluetooth-device / per-genre automatic EQ switching** (with zero `BLUETOOTH_CONNECT` permission), real `MediaCodec` PCM waveforms, multi-format binary tag & cover-art writeback, synced `.lrc` lyrics editing with sidecar export, Drive Mode 2.0, an AMOLED Bedside Clock, Android Auto / Wear OS recursive folder browsing, size-responsive home-screen widgets, and privacy-redacted offline crash diagnostics.

---

## Screenshots

> **Note:** The 10 mobile screen renders below are styled UI showcase previews modeled directly after SonicBloom's live Jetpack Compose screens, sunlit yellow-gold palette, and Apple Liquid Glass components (this project is built in a headless cloud environment without an attached emulator or ADB for live frame grabs). The [Bundled In-App Liquid Glass Artwork](#bundled-in-app-liquid-glass-artwork) gallery underneath displays the **actual raster assets** packaged inside `app/src/main/res/drawable-nodpi/`.

### Core Library & Playback Screens

<table>
  <tr>
    <th width="33%">Home — Light Mode</th>
    <th width="33%">Now Playing — Dark Mode</th>
    <th width="33%">Browse Albums — Light Mode</th>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/home_light.jpg" width="260" alt="SonicBloom Home screen in light mode with sunlit yellow-gold Liquid Glass cards" />
    </td>
    <td align="center">
      <img src="docs/screenshots/now_playing_dark.jpg" width="260" alt="SonicBloom Now Playing screen in dark obsidian mode with glowing waveform and calm glass action capsule" />
    </td>
    <td align="center">
      <img src="docs/screenshots/browse_albums_light.jpg" width="260" alt="SonicBloom Browse Albums grid in light mode with frosted year pill overlays" />
    </td>
  </tr>
  <tr>
    <td>
      <sub>Pure white <code>#FFFFFF</code> canvas, Liquid Glass hero banner with live yellow playback dot, runtime &amp; lossless badges, Quick Resume card, floating studio chips, codec micro-badges on recent tracks, glass capsule mini-player, and floating capsule navigation bar.</sub>
    </td>
    <td>
      <sub>Deep obsidian <code>#09090B</code> stage with warm blurred album-art backdrop, inline <code>FLAC • 96 kHz</code> micro-pill beside <em>NOW PLAYING</em>, grouped translucent glass header capsule, glowing 56-bar PCM waveform scrubber, DR badge, and stereo VU meter strip.</sub>
    </td>
    <td>
      <sub>Frosted pill search bar, single-choice segmented tab row (<em>Albums</em>, <em>Artists</em>, <em>Folders</em>, <em>Genres</em>), 2-column (3-column on tablets) Liquid Glass album cards with bottom-right frosted release year badges and tabular-numeral metadata.</sub>
    </td>
  </tr>
</table>

### DSP, Lyrics, Drive Mode & Night Listening

<table>
  <tr>
    <th width="33%">Tracks Library — Light Mode</th>
    <th width="33%">Studio Equalizer &amp; DSP — Dark</th>
    <th width="33%">Synced Lyrics — Dark Mode</th>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/tracks_light.jpg" width="260" alt="SonicBloom Tracks screen with frosted pill search, filter chips, live duration summary, and format badges" />
    </td>
    <td align="center">
      <img src="docs/screenshots/equalizer_dsp_dark.jpg" width="260" alt="SonicBloom 10-band parametric Equalizer and Headphone Ergonomics DSP sheet" />
    </td>
    <td align="center">
      <img src="docs/screenshots/lyrics_dark.jpg" width="260" alt="SonicBloom Synced Lyrics stage with glowing active line, timing nudge pills, and Quote Card share" />
    </td>
  </tr>
  <tr>
    <td>
      <sub>Pill search field, rounded filter chips (<em>All</em>, <em>Favorites</em>, <em>Lossless</em>, <em>Hi-Res</em>, <em>Recent</em>), sort pill control paired with a live filtered count &amp; total runtime readout, and compact one-tap format / dynamic-range badges on every row.</sub>
    </td>
    <td>
      <sub>Recessed oscilloscope panel with interactive draggable 10-band curve (<code>31 Hz – 16 kHz</code>), <em>AutoEq</em> parametric profile pill, JSON preset share/import, vertical sliders with haptic zero detents, and live Crossfeed (<code>700 Hz</code>) &amp; Night Leveler (<code>3.5:1</code>) curves.</sub>
    </td>
    <td>
      <sub>Editorial auto-scrolling synced lyrics over a diffused album-art glow. Tap any line to seek, nudge offset in <code>±250 ms</code> steps, launch the Tap-to-Sync LRC Studio, export sidecar <code>.lrc</code> files, or render an offline <code>1080×1080</code> PNG Lyric Quote Card.</sub>
    </td>
  </tr>
</table>

<table>
  <tr>
    <th width="33%">Playlists &amp; Smart Mixes — Light</th>
    <th width="33%">Drive Mode 2.0 — Dark Mode</th>
    <th width="33%">Bedside Clock — AMOLED Black</th>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/playlists_light.jpg" width="260" alt="SonicBloom Playlists and Smart Mixes screen with pinned playlists, M3U8 export, and storage breakdown" />
    </td>
    <td align="center">
      <img src="docs/screenshots/drive_mode_dark.jpg" width="260" alt="SonicBloom Drive Mode 2.0 with oversized car-safe controls, plus/minus 15s seek, and playlist switcher" />
    </td>
    <td align="center">
      <img src="docs/screenshots/bedside_clock_dark.jpg" width="260" alt="SonicBloom AMOLED Bedside Clock mode with dimmed warm champagne time and sleep timer badge" />
    </td>
  </tr>
  <tr>
    <td>
      <sub>Smart Mix showcase banner, rule-based mixes (<em>Favorites</em>, <em>Lossless Vault</em>, <em>Most Played</em>, <em>Unplayed Gems</em>, <em>Recently Added</em>), starter mix templates, pinned custom playlists, bulk <code>.m3u8</code> ZIP export, and Library Storage Stats codec bar.</sub>
    </td>
    <td>
      <sub>High-contrast night-driving interface with horizontal swipe-to-skip, oversized <code>-15s</code> / <code>+15s</code> seek pills, massive circular Pause control, active Bluetooth route badge, and a one-tap quick playlist switcher sheet.</sub>
    </td>
    <td>
      <sub>True-black <code>#000000</code> late-night clock launched directly from the Now Playing header capsule. Features keep-screen-on, live bedtime ETA sleep badge, warm champagne-gold tabular numerals, brightness dimmer slider, and calm low-glare transport buttons.</sub>
    </td>
  </tr>
</table>

### Studio Settings & Customization

<table>
  <tr>
    <td width="38%" align="center">
      <img src="docs/screenshots/settings_themes_light.jpg" width="280" alt="SonicBloom Studio Settings screen showing Theme Preset live preview cards, typography options, and diagnostics" />
    </td>
    <td width="62%" valign="top">
      <h4>Theme Preset Bundles, Typography &amp; Library Tools</h4>
      <ul>
        <li><strong>4 Built-In Theme Preset Bundles</strong> with live miniature previews: <em>Studio Minimal</em> (default sunlit yellow-gold + pure white / obsidian), <em>Midnight OLED</em>, <em>Paper Editorial</em>, and <em>Compact Pro</em>.</li>
        <li><strong>Custom Presets &amp; Sharing:</strong> Save up to 12 named custom preset bundles, delete with Undo, reset with Undo, and export/import versioned <code>.json</code> preset files via SAF.</li>
        <li><strong>Typography &amp; Contrast:</strong> 4 bundled local font pairings (<em>Syne</em>, <em>Inter</em>, <em>Lora</em>, <em>JetBrains Mono</em>), UI text scale (<code>0.9x–1.2x</code>), AMOLED True Black dark mode, High Contrast mode, and custom <code>#RRGGBB</code> hex accents.</li>
        <li><strong>Library &amp; Diagnostics:</strong> 4-tab <em>Library Health Scanner</em>, versioned v4 JSON Backup &amp; Restore with relative freshness timestamp, <em>Missing Cover Art Finder</em>, and offline privacy-redacted <em>Diagnostics &amp; Error Log</em> with live unresolved count badge.</li>
      </ul>
    </td>
  </tr>
</table>

### Bundled In-App Liquid Glass Artwork

These actual raster assets ship directly inside `app/src/main/res/drawable-nodpi/` and load asynchronously via Coil with `LocalInspectionMode` preview fallbacks:

<table>
  <tr>
    <td align="center" width="25%"><img src="app/src/main/res/drawable-nodpi/ic_launcher_art.jpg" width="128" alt="App icon" /><br /><sub><code>ic_launcher_art.jpg</code><br />Adaptive Blossom Icon</sub></td>
    <td align="center" width="25%"><img src="app/src/main/res/drawable-nodpi/img_sonicbloom_hero.jpg" width="128" alt="Hero banner art" /><br /><sub><code>img_sonicbloom_hero.jpg</code><br />Home Hero Banner</sub></td>
    <td align="center" width="25%"><img src="app/src/main/res/drawable-nodpi/img_smart_mix_studio.jpg" width="128" alt="Smart Mix banner" /><br /><sub><code>img_smart_mix_studio.jpg</code><br />Smart Mix Showcase</sub></td>
    <td align="center" width="25%"><img src="app/src/main/res/drawable-nodpi/img_vinyl_bloom_art.jpg" width="128" alt="Vinyl Bloom art" /><br /><sub><code>img_vinyl_bloom_art.jpg</code><br />Insights &amp; Widget Art</sub></td>
  </tr>
  <tr>
    <td align="center" width="25%"><img src="app/src/main/res/drawable-nodpi/img_empty_library_art.jpg" width="128" alt="Empty library illustration" /><br /><sub><code>img_empty_library_art.jpg</code><br />Empty State Backdrop</sub></td>
    <td align="center" width="25%"><img src="app/src/main/res/drawable-nodpi/img_placeholder_artist.jpg" width="128" alt="Artist placeholder" /><br /><sub><code>img_placeholder_artist.jpg</code><br />Artist Glass Sculpture</sub></td>
    <td align="center" width="25%"><img src="app/src/main/res/drawable-nodpi/img_placeholder_folder.jpg" width="128" alt="Folder placeholder" /><br /><sub><code>img_placeholder_folder.jpg</code><br />Folder Glass Sculpture</sub></td>
    <td align="center" width="25%"><img src="app/src/main/res/drawable-nodpi/img_placeholder_genre.jpg" width="128" alt="Genre placeholder" /><br /><sub><code>img_placeholder_genre.jpg</code><br />Genre Glass Sculpture</sub></td>
  </tr>
</table>

---

## Design System: Sunlit Yellow-Gold & Liquid Glass

SonicBloom pairs **pure white** (`#FFFFFF`) light surfaces and **deep obsidian** (`#09090B`) dark surfaces with a sunlit yellow-gold default accent (`StudioAccentPreset.AMBER`) engineered for crisp WCAG legibility in both modes.

| Token | Light Mode (`#FFFFFF`) | Dark Mode (`#09090B`) | Purpose |
| :--- | :--- | :--- | :--- |
| **Background** | `#FFFFFF` | `#09090B` (AMOLED: `#000000`) | Primary screen canvas |
| **Surface Containers** | `#F8F8FA` / `#F2F2F6` / `#EAEAEF` | `#111114` / `#151519` / `#1C1C22` | Layered translucent glass cards & pills |
| **Primary Accent** | `#946D00` (`SunGoldLight`, white ink) | `#FFD43B` (`SunYellowDark`, `#09090B` ink) | Active buttons, indicators, waveform & sliders |
| **Primary Container** | `#FFF0A6` (butter-yellow pill) | Deep gold tint | Selected bottom nav pill, active chips & tabs |
| **Shapes** | `12.dp` / `20.dp` / `26.dp` / `32.dp` | `12.dp` / `20.dp` / `26.dp` / `32.dp` | Soft continuous Apple-style rounded geometry |
| **Glass Surface** | `Modifier.liquidGlassSurface(...)` | `Modifier.liquidGlassSurface(...)` | Scroll-safe frosted fill + vertical sheen + dual hairline rim (avoids heavy per-item blur passes) |
| **Glass Border** | `Modifier.studioGlassBorder(...)` | `Modifier.studioGlassBorder(...)` | Top specular reflection + bottom refraction hairlines |
| **Local Fonts** | `Inter`, `Plus Jakarta Sans`, `Syne`, `Lora`, `JetBrains Mono` | Same 5 bundled `.ttf` assets | Zero runtime Google Fonts network dependency |

**Adaptive & Accessible Layouts:**
- Supports **Compact phones**, **Landscape split views** (`np_compact_landscape`), **Foldables**, and **Expanded tablets** (`NavigationRail`, two-pane Browse list–detail, two-pane Playlists, and `np_tablet_two_pane` Now Playing with dedicated lyrics/queue side pane).
- Enforces **`>= 48.dp`** interactive touch targets across every control, `Modifier.testTag(...)` identifiers for automated UI testing, `contentDescription` semantics, `Icons.AutoMirrored` directional icons, tabular numerals (`tnum`) on counters/clocks/dB readouts, and `LocalReduceMotion` support.

---

## Complete Feature Breakdown

### 1. Library Scanning, SAF Import & Sidecar Lyrics
- Discovers local audio via Android `MediaStore` with minimum-duration filters and folder exclusion rules.
- Imports standalone files (`OpenMultipleDocuments`), entire nested directory trees (`OpenDocumentTree`), and external `ACTION_VIEW` (`audio/*`) intents.
- Automatically discovers and matches companion `<basename>.lrc` sidecar files during scans without overwriting user-edited lyrics (`insertLyricsIfMissing`).
- Safely prunes vanished or revoked SAF imports on rescan with one-tap **Undo** snackbars.
- Empty states across Home, Tracks, and Browse surface inline `FilterRecoveryChipsRow` pills to immediately clear duration limits or restore excluded folders.

### 2. Dual-Player Media3 Engine & Transitions
- Runs inside an exported foreground `MediaLibraryService` (`SonicBloomPlaybackService`) with `MediaSession` notification controls (`Favorite`, `Repeat`).
- Equal-power **dual-player crossfading** (`1–12 s`) with `CrossfadeSafeForwardingPlayer`, visual overlap preview markers on the waveform scrubber, and clean hardware AudioFX suspension/re-attachment across deck swaps.
- **Zero-Gap Album Mode** bypasses crossfading between consecutive tracks of the same album while still crossfading unrelated singles.
- **Soft Resume Fade-In** (`350 ms` ramp), **Skip Silence**, independent **Speed & Pitch** (`0.5x–2.0x`), Quick Mood Presets (*Natural*, *Slowed*, *Nightcore*, *Podcast 1.5x*), **Per-Track Audio Memory** (up to 250 entries), **Per-Playlist Custom Crossfade/Speed Overrides**, and optional **Shake-to-Skip** accelerometer control.

### 3. Custom PCM DSP, Parametric AutoEq & Headphone Ergonomics
- Custom Media3 `BaseAudioProcessor` (`StereoBalanceAudioProcessor`) supporting `ENCODING_PCM_16BIT` and `ENCODING_PCM_FLOAT` with **lock-free `AtomicReference<DspConfigSnapshot>` swaps** (zero mutex contention on the audio thread).
- **10-band studio peaking biquad EQ** (`31 Hz – 16 kHz`) with 6 built-in presets (*Flat*, *Bass Boost*, *Acoustic*, *Electronic*, *Vocal*, *Late Night*), custom named presets, draggable logarithmic frequency curve with phosphor bloom glow, haptic zero-crossing detents, and tap-to-reset dB pills.
- **EqualizerAPO `AutoEq` Parametric Engine:** Parses `Preamp` and up to 24 `PEQ`/`PK`/`LS`/`LSC`/`HS`/`HSC` RBJ biquad filters directly from `.txt` profiles.
- **Automatic Profile Switching:** Resolves EQ/AutoEq profiles by priority: **Exact Bluetooth Device (`AudioDeviceInfo.productName`) → Output Route (`SPEAKER` / `WIRED` / `BLUETOOTH`) → Genre → Global**. Requires **zero `BLUETOOTH_CONNECT` permission**.
- **Headphone Ergonomics & Spatial DSP:** `HeadphoneCrossfeedStage` (~700 Hz Bauer crossfeed), `NightCompressorStage` (3.5:1 dynamic range leveling), software Mid/Side stereo width (`0.0x–2.0x`), L/R stereo balance, mono downmix, `tanh` headroom limiting, and **auto-saved crossfeed/night leveling per output route**.
- **Interactive Signal-Chain Inspector & Clipping Alerts:** Live ordered DSP pipeline sheet (`SignalChainInspectorSheet`) with per-album skip-intro/skip-outro trims, real-time peak `dBFS` / `CLIP` badge, `ClippingAlertBanner` with one-tap `-2.0 dB` preamp auto-trim, and **portable 10-band EQ JSON sharing/import** (`EqPresetJsonCodec`).

### 4. Waveforms, ReplayGain / R128 & Cue Chapters
- Decodes local files via `MediaExtractor` + `MediaCodec` into cached 56-bucket RMS waveforms (`WaveformPeakEntity`, invalidated by `fileSignature`) with charging & battery-constrained WorkManager background pre-indexing (`WaveformPreIndexWorker`).
- Supports **4 waveform/seek-bar styles**: *Waveform Bars*, *Mirror Wave*, *Smooth Progress*, and *Minimal Line*, plus a subtle zero-permission `NowPlayingVisualizerStrip` (*Off*, *Bars*, *Ambient Pulse*) and a 16-band Goertzel spectrum + calibrated stereo VU meter stage.
- **In-App ReplayGain Scanner (`ReplayGainScanner`):** Computes EBU-weighted track loudness, reads ID3v2 `TXXX`/`RVA2`, Vorbis `REPLAYGAIN_*`, and Opus RFC 7845 `R128_*` tags, and supports both **Track** and **Album** ReplayGain leveling via `LoudnessEnhancer`.
- **In-App `.cue` Sheets & Chapter Markers:** Imports/exports `.cue` chapters with `REM NOTE` round-trip support (`CueSheetParser`, `CueSheetSharer`) stored in `TrackBookmarkEntity`.

### 5. Queue Workspaces, A–B Loops, Sleep Timer & Bedside Clock
- Interactive drag-to-reorder play queue with inline search filtering (`queue_search_input`), live remaining queue count/ETA readout, track pinning, `Play next` / `Move to end`, **Clear Unpinned**, **Infinite Radio** auto-mix, session history, and **Undo** snackbars for removals and clears.
- **Named Queue Workspaces (`QueueWorkspacesStrip`):** Save and one-tap restore entire queues including pinned tracks and playback position.
- **Named A–B Section Loops:** Two-tap loop marking, `±0.5 s` fine-tune nudge controls for start/end points, and saved named loop ranges per track (`SavedAbLoopsSheet`).
- **Long-Track Auto-Resume & Bookmarks:** Tracks `>= 15 min` automatically persist playback progress with an inline *Start Over* prompt; add searchable, annotated timestamp bookmarks on any track.
- **Sleep Timer & Bedside Clock:** Presets (`15`, `30`, `45`, `60`, `90 min`, or *End of current track*) with `15 s` fade-out, auto-bookmarking, live **Bedtime ETA** clock readouts, and a pure-black AMOLED **Bedside Clock Mode** featuring a brightness dimmer and keep-screen-on toggle.

### 6. Synced Lyrics, Tap-to-Sync Studio & Quote Cards
- Reads embedded ID3/Vorbis/MP4 lyrics and sidecar/imported `.lrc` or `.txt` files.
- Auto-scrolling synced display with tap-to-seek, timing offset nudge (`±250 ms`, `-30s..+30s`), configurable typography/alignment/line spacing/inactive fade, and live preview inside Settings.
- **Tap-to-Sync LRC Studio (`LyricsSyncStudioSheet`):** Edit lyrics text, stamp timestamps line-by-line with local undo, export standalone `.lrc`, perform **single or batch sidecar `.lrc` export** back to persisted writable SAF trees (`SidecarLrcWriter`), or embed directly into supported containers.
- **Offline Lyric Quote Card Renderer (`LyricQuoteCardRenderer`):** Generates high-resolution `1080×1080` PNG lyric quote cards via Android `Canvas` and shares them offline via `FileProvider`.

### 7. Catalog Browsing, Smart Mixes & Library Hygiene
- **Browse (`Albums`, `Artists`, `Folders`, `Genres`):** Recursive directory tree browser (`FolderTreeBuilder`) with breadcrumbs, frosted pill search bar, Liquid Glass cards, album release-year overlays, and tablet two-pane master–detail split view.
- **Custom Playlists:** Create, rename, **pin to top**, drag-reorder, Undoable delete/remove, duplicate-track detection & one-tap deduplication, smart sorting (incl. `SPREAD_ARTISTS` interleaving), and **bulk export to portable `.m3u8` ZIP archives** (`BulkM3uExporter`).
- **5 Built-In Smart Mixes + Custom Rule Builder + Starter Templates:** *Favorites*, *Most Played*, *Recently Added*, *Lossless Vault*, and *Unplayed Gems*, plus an AND/OR rule builder (`SmartPlaylistBuilderSheet` with 13 `SmartRuleField` options) and one-tap Smart Mix template cards showing live track match counts.
- **Library Health Scanner (`LibraryHealthSheet`, 4 tabs):**
  1. Dead/missing files & metadata gap detector + shareable plain-text health report (`LibraryHealthReportFormatter`).
  2. **Filename-to-Tag Parser** for untagged audio files.
  3. **Artist & Album Casing Cleanup Merger**.
  4. **Batch Title Cleaner** (strips noise like `[Official Audio]`, bitrate tags, etc.).
- **Duplicate Finder & Missing Cover Art Scanner:** Compares codec/bitrate/sample-rate, calculates reclaimable MB, selects lower-quality copies, hides folders with Undo, and matches missing covers from same-album / same-folder tracks.

### 8. Room-First Metadata & Multi-Format Binary Tag Writeback
- Edits to **Title, Artist, Album, Genre, Year**, **1–5 star ratings**, **mood tags**, **track liner-notes/memos**, and **custom cover art** (`PickVisualMedia`, zero broad storage permissions) save instantly in Room without touching source bytes.
- Optional **Write to audio file** and **Embed custom cover art** toggle binary file writeback via `MediaStore.createWriteRequest` (API 30+) or writable SAF descriptors, with batch **Undo** for Room overrides.

### 9. Drive Mode 2.0, Android Auto, Widgets & Quick Settings
- **Drive Mode 2.0:** Responsive oversized car-safe layout with horizontal swipe-to-skip, `±15s` seek pills, quick Favorites/playlist switcher sheet, and active Bluetooth badge.
- **Android Auto & Wear OS:** Full `MediaLibraryService` browse tree (`SonicBloomMediaLibraryTree`) exposing Favorites, Albums, Artists, recursive nested Folders, Playlists, Smart Mixes, Queue Workspaces, and direct `MEDIA_PLAY_FROM_SEARCH` voice intent routing with caller validation.
- **Size-Responsive Home-Screen AppWidgets:** `COMPACT`, `STANDARD`, and `EXPANDED` layouts with `WidgetRenderSignature` caching, `partiallyUpdateAppWidget` optimization, plus quick actions for **Favorites** and **Drive Mode**.
- **Quick Settings Tile & Dynamic Shortcuts:** `SonicBloomTileService` and launcher shortcuts (`Play Favorites`, `Shuffle All`, `Drive Mode`) with `ShortcutManagerCompat.reportShortcutUsed`.

### 10. Listening Insights, Recap Cards, Backups & Diagnostics
- **Listening Analytics:** Tracks plays, listening hours, 7-day bar chart, 12-week activity heatmap, current/longest streaks, top tracks/artists, mood breakdown, lossless %, ReplayGain loudness buckets, and Library Storage Stats.
- **Offline Recap Card Sharing:** `ListeningRecapCardRenderer` paints a `1080×1350` PNG recap card offline and shares via `FileProvider`.
- **Versioned JSON Backups (`LibraryBackupCodec`, Schema `v4`):** Full metadata, playlist, override, EQ, AutoEq, route/BT/genre binding, theme preset, A–B loop, liner notes, and pinned playlist backup/restore (backwards-compatible with `v1`–`v3`) with relative *last backup* freshness indicator.
- **Offline Crash & Error Diagnostics:** Chained `Thread.UncaughtExceptionHandler` + non-fatal capture into `error_logs` (max 500 entries / 30 days) with 15-step breadcrumbs, `PrivacyRedactor` (scrubs `/storage/...`, `content://`, emails, Bearer/JWT tokens, URLs, IPv4s, and coarsens device models), likely-cause classification, triage filters, clipboard copy, SAF `.json`/`.txt` export, and `FileProvider` sharing.

### 11. Studio Customizations, Theme Presets & Accessibility
- Customizable **bottom navigation / rail tab order**, visibility (Home pinned, minimum 2 visible tabs), and label modes (*Always*, *Selected Only*, *Hidden*).
- Configurable **Home section ordering/visibility**, **card density** (*Comfortable*, *Balanced*, *Compact*), **mini-player style** (*Glass Pill* default, *Standard*, *Compact*), **rewind/forward seek intervals** (`5s`/`10s`/`15s`/`30s`), **swipe gestures**, and **left/right double-tap seek**.
- Active **per-playlist & per-album theme overrides** with global toggle and subtle header pill indicator.
- **Scheduled AMOLED Night Window**, custom `#RRGGBB` hex accent picker, and 2-step first-run `AudioSetupTourDialog`.

---

## Architecture & Project Structure

SonicBloom uses a **manual-DI MVVM + Repository + Foreground `MediaLibraryService`** architecture with **narrow state scoping** (`playbackHeaderState` isolates `250 ms` playback ticks from the root shell; `trackAnnotations` is decoupled from `allTracks` so 5-second resume saves never rebuild catalog projections).

```text
+-----------------------------------------------------------------------------+
|                            Android Entry Points                             |
|   MainActivity (Compose Host)  |  SonicBloomWidgetProvider  |  TileService  |
+----------------+---------------+--------------+-------------+-------+-------+
                 |                              |                     |
                 v                              v                     v
+--------------------------------+     +--------------------------------------+
|        UI Layer (Compose)      |     |    Playback & System Integration     |
|  SonicBloomApp + Launchers +   |     |    SonicBloomPlaybackService         |
|  NavGraph + ModalHost + Narrow |     |    (MediaLibraryService, Browse/     |
|  Hosts (MiniPlayer, NowPlaying,|     |     Voice Tree, Caller Validation,   |
|  DriveMode, QuickResume)       |     |     CrossfadeEngine, ShakeSkip)      |
+----------------+---------------+     +------------------+-------------------+
                 | StateFlow / UiEvent                    ^
                 v                                        | MediaController
+--------------------------------+     +------------------+-------------------+
|      SonicBloomViewModel       |---->|          PlaybackController          |
|  (Delegated to Library, Theme, |     |  (Queue, SleepTimer, AbLoop, Route,  |
|   Playback, EQ, ErrorLog, and  |     |   Transport & SessionCheckpoints)    |
|   Phase 15–17 feature classes) |     +---------+------------------+---------+
+-------+----------------+-------+               v                  v
        |                |         +--------------------+ +-------------------+
        |                |         | AudioEffectManager | | StereoBalance     |
        |                |         | (Session FX, Route | | AudioProcessor    |
        |                |         |  & BT bindings)    | | (Lock-free DSP,   |
        v                v         +--------------------+ |  AutoEq RBJ, VU)  |
+---------------+  +------------------------------------+ +-------------------+
| Preferences   |  | MusicLibraryRepository & ErrorLog  |
| Repository    |  | (MediaStoreScanner, SafImporter,   |
| (DataStore)   |  |  AudioTagWriter, WaveformIndexer,  |
+---------------+  |  LibraryBackupManager, Diagnostics)|
                   +-----------------+------------------+
                                     |
                                     v
                        +-------------------------+
                        |   SonicBloomDatabase    |
                        |  Room v10 (19 Entities) |
                        +-------------------------+
```

### Repository Map (`189` Main `.kt` Files & `34` Test Suites)

```text
/
├── README.md                          # This guide & screenshot gallery
├── agent.md                           # Detailed internal engineering reference
├── docs/screenshots/                  # 10 styled portrait UI preview renders (excluded from APK)
├── app/
│   ├── build.gradle.kts               # App config (applicationId = com.sonicbloom.player), R8, Room schemas
│   ├── schemas/                       # Exported Room JSON schemas (1.json – 8.json, 10.json)
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/
│       │   │   ├── SonicBloomApplication.kt  # Manual AppContainer, Coil cache caps, AppErrorLogger
│       │   │   ├── MainActivity.kt           # Edge-to-edge host, ACTION_VIEW, voice search, shortcuts
│       │   │   ├── data/                     # Domain models, Room DB v10 (19 entities), DataStore prefs, repos & Worker
│       │   │   ├── diagnostics/              # Offline privacy-redacting crash & error logger
│       │   │   ├── playback/                 # Media3 service, Auto tree, DSP engine, crossfade, AudioFX (23 files)
│       │   │   ├── ui/
│       │   │   │   ├── screens/              # 23 modular screen files (Home, Tracks, Browse, Playlists, NowPlaying, Drive, Bedside)
│       │   │   │   ├── components/           # 54 reusable Liquid Glass & Studio UI component files
│       │   │   │   ├── util/                 # 35 pure-Kotlin codecs, parsers, renderers & analyzers
│       │   │   │   ├── theme/                # Color tokens, shapes, Theme.kt & bundled local fonts
│       │   │   │   └── viewmodel/            # SonicBloomViewModel + focused feature delegates
│       │   │   └── widget/                   # Size-responsive RemoteViews AppWidget provider
│       │   └── res/
│       │       ├── drawable-nodpi/           # 9 cohesive Liquid Glass studio rasters & launcher art
│       │       ├── font/                     # 5 bundled .ttf fonts (Inter, Plus Jakarta Sans, Syne, Lora, JetBrains Mono)
│       │       ├── mipmap-*/                 # Custom light frosted blossom adaptive & legacy PNG icons
│       │       └── xml/                      # FileProvider paths, Android Auto descriptor, AppWidget metadata
│       └── test/java/com/example/            # 34 JVM & Robolectric test suites (295 passing tests)
├── gradle/libs.versions.toml          # Central Version Catalog
└── settings.gradle.kts
```

---

## Data Layer, Room v10 Schema & Backup Compatibility

- **Room Database (`sonicbloom_library.db`, Version `10`, `19` Entities)** with schema-validated migrations (`v1 → v10`) and exported JSON schemas packaged for migration tests:
  - Core catalog & overrides: `ImportedTrackEntity`, `TrackMetadataOverrideEntity`, `TrackAnnotationEntity`, `TrackLyricsEntity`, `TrackBookmarkEntity`, `WaveformPeakEntity`
  - Playlists & smart mixes: `PlaylistEntity`, `PlaylistTrackCrossRef`, `CustomSmartPlaylistEntity`
  - Session & queue workspaces: `SessionQueueEntryEntity`, `QueueSnapshotEntity`
  - Audio EQ & bindings: `CustomEqPresetEntity`, `DeviceEqProfileEntity`, `BluetoothDeviceEqBindingEntity`, `AutoEqProfileEntity`
  - Analytics & diagnostics: `DailyListeningStatEntity`, `SearchHistoryEntity`, `ErrorLogEntity` (plus legacy/supporting relation tables)
- **DataStore (`sonicbloom_prefs`):** Persists playback session pointers, DSP/route/BT/genre bindings, Studio Customizations, theme preset bundles, saved A–B loops, bookmark notes, album trims, route ergonomics profiles, per-playlist overrides, track liner notes, pinned playlist IDs, and backup timestamp.
- **JSON Backup Compatibility (`LibraryBackupCodec`):**

| Schema Version | Contents Included | Import Support |
| :--- | :--- | :--- |
| `v1` | Metadata overrides, playlists, custom EQ, annotations, listening stats | Backwards-compatible |
| `v2` | `v1` + smart playlists, bookmarks, lyrics overrides, device profiles | Backwards-compatible |
| `v3` | `v2` + custom theme presets, genre EQ bindings, per-track audio memory, collection theme overrides, saved A–B loops, bookmark notes | Backwards-compatible |
| `v4` *(current)* | `v3` + per-playlist overrides, track liner notes, pinned playlist IDs | Read & Write |

---

## Multi-Format Audio Writeback Matrix

Room overrides always work for **every** audio format. Optional binary file writeback (`AudioTagWriter`, `Mp4TagWriter`, `OggTagWriter`, `WavTagWriter`) supports:

| Format | Metadata Tags | Lyrics Writeback | Cover Art (`APIC` / `covr` / `METADATA_BLOCK_PICTURE`) | ReplayGain / R128 Read |
| :--- | :---: | :---: | :---: | :---: |
| **MP3** (`.mp3`) | ID3v2.4 (`TIT2`/`TPE1`/`TALB`/`TCON`/`TYER`) | `USLT` | `APIC` | ID3v2 `TXXX` / `RVA2` |
| **FLAC** (`.flac`) | Vorbis Comments | `LYRICS` | `METADATA_BLOCK_PICTURE` | `REPLAYGAIN_*` |
| **M4A / MP4** (`.m4a`, `.mp4`) | ISO-BMFF `ilst` (`stco`/`co64` adjusted) | `©lyr` | `covr` | Read supported |
| **OGG Vorbis** (`.ogg`) | Vorbis Comments (`OggS` CRC-32) | `LYRICS` | Base64 `METADATA_BLOCK_PICTURE` | `REPLAYGAIN_*` |
| **Opus** (`.opus`) | OpusTags (`OggS` CRC-32) | `LYRICS` | Base64 `METADATA_BLOCK_PICTURE` | RFC 7845 `R128_*` |
| **WAV** (`.wav`) | `LIST/INFO` | Room only | `id3 ` `APIC` | Room override |

---

## Privacy, Offline Guarantee & Permissions

SonicBloom has **no cloud backend, no sign-in, no telemetry, no analytics SDKs, no ad SDKs, and no tracking**.

- **Zero Broad Media-Write Permissions:** Uses Android Photo Picker (`PickVisualMedia`) for custom artwork and `MediaStore.createWriteRequest` / `createDeleteRequest` for user-confirmed file edits and deletes.
- **Zero `BLUETOOTH_CONNECT` Permission:** Per-Bluetooth-device EQ auto-switching resolves headset labels strictly through `AudioManager` `AudioDeviceInfo.productName`.
- **Zero `RECORD_AUDIO` Permission:** Stereo VU meters, 16-band spectrum displays, and waveform visualizers read decoded PCM buffers inside SonicBloom's own audio pipeline (`AudioMeterTapSink`).
- **Privacy-Redacted Crash Logs:** `PrivacyRedactor` strips file paths, `content://` URIs, emails, tokens, URLs, IPv4 addresses, and coarsens device build identifiers before export or sharing. Shared temp files (`shared_logs/`, `shared_cues/`, `shared_recaps/`, `shared_quotes/`, `shared_eq_presets/`, `shared_playlists/`) reside in app cache and are cleaned up on startup.

---

## Tech Stack & Dependencies

| Category | Technology / Library | Version |
| :--- | :--- | :--- |
| **Language** | Kotlin (JVM target 11, official style) | `2.2.10` |
| **Build System** | Android Gradle Plugin (AGP) | `9.1.1` |
| **SDK Targets** | `compileSdk = 36` (minor 1) / `targetSdk = 36` / `minSdk = 24` | Android 7.0 – 16 |
| **UI Framework** | Jetpack Compose BOM + Material 3 + Icons Extended | `2024.09.00` / `1.7.0` |
| **Navigation** | `androidx.navigation:navigation-compose` (type-safe `@Serializable`) | `2.8.9` |
| **Audio Engine** | AndroidX Media3 (`exoplayer`, `session`, `common`) | `1.5.1` |
| **Database** | AndroidX Room (`runtime`, `ktx`, `compiler`, `testing`) + KSP `2.3.5` | `2.7.0` |
| **Preferences** | AndroidX DataStore Preferences | `1.1.7` |
| **Background Work** | AndroidX WorkManager (`work-runtime-ktx`) | `2.10.0` |
| **Serialization** | `kotlinx-serialization-json` | `1.7.3` |
| **Coroutines** | `kotlinx-coroutines-core` / `-android` | `1.10.2` |
| **Image Loading** | Coil Compose (`18%` mem cap, `48 MB` disk cache) | `2.7.0` |
| **Testing** | JUnit 4, Robolectric, Compose UI Test, Coroutines Test, Room Testing | `4.13.2` / `4.16.1` |

---

## Building, Testing & Linting

### Prerequisites
- JDK 11+ (or Android Studio bundled JBR)
- Android SDK 36 (minor 1)

### Common Gradle Commands

```bash
# Build Debug APK
./gradlew :app:assembleDebug

# Run all 40 JVM & Robolectric unit test suites (345 tests)
./gradlew :app:testDebugUnitTest

# Run offline Robolectric tests in container environments
./gradlew :app:testDebugUnitTest \
  -Drobolectric.offline=true \
  -Drobolectric.dependency.dir=/home/appuser/.m2/repository/org/robolectric/android-all-instrumented/16-robolectric-13921718-i7

# Run Android Lint static analysis
./gradlew :app:lintDebug
```

### Current Verification Status

| Check | Result |
| :--- | :--- |
| **Debug Build (`:app:assembleDebug`)** | Passing |
| **Unit & Robolectric Tests (`:app:testDebugUnitTest`)** | **345 / 345 passed** across **40 suites** (`0` failures, `0` errors, `0` skipped) |
| **Android Lint (`:app:lintDebug`)** | **0 errors** (zero code warnings; pre-existing environment/dependency/icon-shape warnings) |

---

## Recent Release Milestones

- **Phase 26 — Deep Settings Studio & Total App Customization (Backup v9):** Added searchable, category-filtered Settings hub with 3 drill-in studio sub-pages (`Palette`, `Tabs & Bar`, `Screen Layouts`), 8-slot full palette editor with WCAG contrast guard & Auto-Fix, interactive 2–3 stop angled custom gradient builder with per-stop color/hex/swatch pickers, album-art dynamic harmony modes (`Natural / Saturated / Pastel / Monochrome / Analogous / Complementary / Triadic`), border/divider/icon-tint controls, customizable bottom bar styles/labels/icons/indicators/height/corners, mini-player dock position/artwork shapes/button set, per-screen layout controls across Home, Tracks (incl. sticky vs. scrolling filter bar), Browse, Playlists, Queue (incl. swipe-to-remove on non-current/non-pinned rows), Lyrics, and Now Playing (incl. zero-permission inline `STREAM_MUSIC` volume slider), and JSON backup schema `v9` (backwards-compatible with `v1–v9`).
- **Phase 25 — Appearance, Vinyl, Now Playing Layout, Profiles & Feel Studio (Backup v8):** Added frosted glass intensity, corner roundness, mesh/gradient/aura/solid backgrounds, vinyl spin/label/border options, Now Playing layout presets (`Classic / Compact / Hero / Minimal`), custom transport shapes & play icon styles, one-tap Studio Profiles switcher with live preview and inline save panel, custom greeting, haptic strength, and animation speed controls.
- **Phase 24 — EQ Snapshots, Tilt EQ, Hearing-Safe Guard, Decade Timeline & Quick Peek (Backup v7):** Added saveable EQ A/B snapshot slots, one-knob Tilt EQ (`-6..+6 dB`), hearing-safe volume cap guard, stereo channel swap & phase invert, Browse decade/year timeline, Home *On This Day* throwback memories, Smart Radio mood lock & artist skip list, backup reminder & diff summary, and Quick Track Peek sheet.
- **Phase 23 — Loudness-Matched EQ A/B, Sub-Bass Mono, Spatial Presets, Backup Preview v6 & Secondary Liquid Glass:** Added smoothed dry/wet RMS loudness-matched EQ A/B comparison with live dB readout, Mid/Side 2nd-order Butterworth sub-bass mono maker (`Off / 60 / 90 / 120 Hz`), one-tap Spatial Soundstage presets (`Off / Intimate / Studio / Concert Hall / Custom`), album mood tag cover micro-badges, `trackAnnotations`-powered mood mixes, two-step Backup Restore Preview dialog (`schemaVersion = 6`, compatible with `v1–v6`), one-tap playlist cloning, searchable Recently Played timeline with confirmed clear & Undo, contrast-clamped album-art ambient tinting on the mini-player/bottom bar/nav rail, unified Liquid Glass + wide-screen framing across all remaining secondary sheets/dialogs, and split the top 5 largest source files strictly below 450 lines.
- **Phase 22 — Backup v5, EQ A/B Compare, Silence-Aware Transitions & Core Liquid Glass Unification:** Wired the live Batch ReplayGain dashboard, soft fade-out-and-pause interception, silence-aware track transitions, non-destructive one-tap EQ A/B bypass comparison, album mood tag assignment with Browse & Tracks filtering, dedicated long-form audiobook chapter bar inside Now Playing, JSON backup schema `v5` (backwards-compatible with `v1–v4`), Liquid Glass styling across six core modal sheets/dialogs, wide-viewport EQ framing, and refactored the five largest remaining source files.
- **Phase 21 — Analog DSP, Crossfade Curves, Playlist Collages & Full Liquid Glass:** Added Tube Warmth and Room Ambience PCM DSP stages with live signal-chain entries, selectable crossfade curve presets and soft fade-out pause, a Batch ReplayGain scanner dashboard, enhanced audiobook chapter progress bars, 2×2 playlist collage artwork, day-grouped Recently Played timeline, album tag chips, listening-history mood mixes, unified Apple Liquid Glass styling across Folders, Playlists, Collection Detail, Drive Mode, and Bedside Clock, and refactored the five largest source files below 450 lines.
- **Phase 20 — Liquid Glass Detail & Cohesive Artwork:** Regenerated all 3 Browse category glass sculptures (`artist`, `folder`, `genre`) and detailed frosted blossom launcher icon; added Home hero live dot, lossless badge & runtime telemetry; codec micro-badges on recent tracks; pill-shaped Tracks search, filters & live count/duration summary; Browse Liquid Glass cards with album year overlays & chevrons; calm grouped Now Playing glass action capsule with zero-height-growth inline audio quality pill.
- **Phase 19 — Sunlit Yellow-Gold & Apple Liquid Glass System:** Switched default theme accent to `StudioAccentPreset.AMBER` (pure white `#FFFFFF` / `#946D00` light & obsidian `#09090B` / `#FFD43B` dark), added `Modifier.liquidGlassSurface(...)`, defaulted `MiniPlayerStyle.GLASS_PILL`, introduced the floating glass capsule bottom navigation bar, regenerated studio artwork, and memoized Coil `ImageRequest`s.
- **Phase 18 — Backup v4, Pinned Playlists & Queue Ergonomics:** Upgraded JSON backups to schema `v4`, added relative backup freshness timestamps, pinned custom playlists, queue search & remaining ETA, shareable health reports, speed mood presets, bedtime ETA clocks, and collection stats strips.
- **Phase 17 — Bedside Clock, Drive Mode 2.0 & EQ JSON Sharing:** Added pure-black AMOLED Bedside Clock mode, upgraded Drive Mode (`±15s`, swipe-to-skip, playlist switcher), interactive crossfeed/night curves, clipping alert auto-trim, per-playlist overrides, Batch Title Cleaner, Smart Mix templates, and bulk `.m3u8` ZIP export.
- **Phase 16 — Signal-Chain Inspector & Library Hygiene:** Added live DSP signal-chain inspector, per-album skip-intro/outro trims, A–B loop `±0.5s` nudging, auto-saved route ergonomics, 4-tab Library Health Scanner, offline `1080×1080` Lyric Quote Card renderer, row format/DR badges, and expanded AppWidget quick actions.
- **Phase 15 — Headphone DSP & Recap Sharing:** Added Bauer crossfeed, Night Leveler compressor, peak `dBFS`/`CLIP` metering, named A–B loops, chapter notes & `.cue` export, Missing Cover Art Finder, and offline `1080×1350` Listening Recap Card sharing.

---

<div align="center">
  <sub>Built with care for local music collectors — 100% offline, fast, and uncluttered.</sub>
</div>
