<div align="center">

<a href="#quick-start">
  <img src="docs/assets/banner.png" alt="Gost Music — Open-source, audio-only Android music player in Blood & Rust" width="100%" />
</a>

<br />

<h1>Gost Music <sub><em>(Ghost Music)</em></sub></h1>

<p>
  <strong>Free, audio-only, privacy-first open-source music player for Android — built natively with Kotlin &amp; Jetpack Compose.</strong>
</p>

<p>
  Official download site: <a href="https://gost-co.github.io/gost-music/"><strong>gost-co.github.io/gost-music</strong></a> &mdash; stream full-length open audio from <strong>Audius</strong>, live stations from <strong>Radio Browser</strong>, concerts from <strong>Internet Archive</strong>, and public catalogs from <strong>Deezer &amp; iTunes</strong>. Save tracks offline, import public <strong>Spotify &amp; YouTube Music</strong> playlists with <strong>zero API keys</strong>, read synced <strong>LRCLIB</strong> lyrics, and sculpt sound with a <strong>5-band hardware equalizer</strong>. A lightweight Android alternative inspired by <strong>BitChord</strong>, <strong>Nuclear</strong>, and <strong>Spotube</strong>.
</p>

<p>
  <a href="https://developer.android.com/"><img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024--37)-E5193B?style=for-the-badge&logo=android&logoColor=white" alt="Android 7.0+ (API 24-37)" /></a>
  <a href="https://kotlinlang.org/"><img src="https://img.shields.io/badge/Kotlin-2.4-C85A32?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" /></a>
  <a href="https://developer.android.com/compose"><img src="https://img.shields.io/badge/Jetpack_Compose-Material_3-1A1214?style=for-the-badge&logo=jetpackcompose&logoColor=E5193B" alt="Jetpack Compose + Material 3" /></a>
  <img src="https://img.shields.io/badge/Mode-Audio_Only-E5193B?style=for-the-badge" alt="Audio Only" />
  <img src="https://img.shields.io/badge/API_Keys-None_Required-6EE7B7?style=for-the-badge&logoColor=080607" alt="Zero API Keys" />
  <a href="https://gost-co.github.io/gost-music/"><img src="https://img.shields.io/badge/Website-Live_Download_Page-E5193B?style=for-the-badge&logo=googlechrome&logoColor=white" alt="Live Download Website" /></a>
  <a href="https://github.com/Gost-co/gost-music/actions/workflows/android-ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/Gost-co/gost-music/android-ci.yml?branch=main&style=for-the-badge&label=CI&logo=githubactions&logoColor=white" alt="Android CI" /></a>
  <a href="https://github.com/Gost-co/gost-music/stargazers"><img src="https://img.shields.io/github/stars/Gost-co/gost-music?style=for-the-badge&color=E5193B&logo=github" alt="GitHub Stars" /></a>
  <a href="https://github.com/Gost-co/gost-music/issues"><img src="https://img.shields.io/github/issues/Gost-co/gost-music?style=for-the-badge&color=C85A32" alt="Open Issues" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-D99559?style=for-the-badge" alt="MIT License" /></a>
</p>

<p>
  <a href="https://gost-co.github.io/gost-music/"><strong>Download Website</strong></a> &bull;
  <a href="#why-gost-music">Why Gost Music</a> &bull;
  <a href="#features">Features</a> &bull;
  <a href="#architecture">Architecture</a> &bull;
  <a href="#quick-start">Quick Start</a> &bull;
  <a href="#security--privacy">Security</a> &bull;
  <a href="#roadmap">Roadmap</a> &bull;
  <a href="#contributing">Contributing</a>
</p>

</div>

---

## Why Gost Music?

Most modern music apps are bloated with video feeds, mandatory accounts, ads, and tracking SDKs. **Gost Music** fuses the best ideas from **[BitChord](https://github.com/TeamBitChord/BitChord)**, **[Nuclear](https://github.com/nukeop/nuclear)**, and **[Spotube](https://github.com/team-spotube/spotube)** into one sleek, strictly **audio-only** native Android client.

| Principle | What It Means for You |
| :--- | :--- |
| **Audio-Only by Design** | Zero video players, zero music-video tabs, zero distracting thumbnails. Faster startup, lower RAM use, pure sound focus. |
| **Zero API Keys Needed** | Stream open audio, live radio, synced lyrics, and import public Spotify / Deezer / YouTube Music playlists out of the box. |
| **Privacy-First & Local-First** | Playlists, likes, play history, offline vault, and preferences stay on-device in Room SQLite & DataStore. Zero ads or telemetry. |
| **Zero Broad Storage Permissions** | Local audio (`FLAC`, `MP3`, `M4A`, `OGG`, `WAV`), playlist imports, and avatars use Android SAF and the zero-permission Photo Picker. |
| **Blood & Rust Obsidian UI** | Deep obsidian canvas (`#080607`), Blood Crimson (`#E5193B`), Oxidized Rust (`#C85A32`), Liquid Glass surfaces, and bundled typography. |
| **Every Screen, One Binary** | Adaptive Material 3 window classes: phone dock or tablet/desktop navigation rail, centred columns, 2-4 column library grids, an inset player panel on large windows, desktop `Ctrl+Space`/`Ctrl+←→` shortcuts, and low-RAM aware decoration. |
| **High-FPS Engineering** | Isolated `positionMs` playback clock, cached GPU-composited ambient backdrop, blur-free painted glass elevation, recomposition-isolated screens & sheets, hardware-bitmap artwork caching, and `@Immutable` Compose models. |

---

## Features

### Multi-Source Audio Engine & Plugin Hub
- **Audius Open Network** ([`AudiusProject/audius-protocol`](https://github.com/AudiusProject/audius-protocol)) — Full-length, ad-free independent MP3 streams.
- **Deezer Public Catalog** — Zero-key global charts, track search, artist top tracks, and public playlist/album imports.
- **Radio Browser Live** ([`segler-alex/radiobrowser-api-rust`](https://github.com/segler-alex/radiobrowser-api-rust)) — Community directory of live HTTPS internet radio stations browsable by name or tag.
- **Internet Archive Audio** ([`internetarchive/dweb-archive`](https://github.com/internetarchive/dweb-archive)) — Open-access full-length recordings, live concerts, and public-domain sets.
- **iTunes Audio Catalog** — Global discovery, high-resolution `600×600` album art, and fast AAC previews.
- **Local Audio Vault** — Import device audio via Android SAF with automatic `MediaMetadataRetriever` metadata extraction.
- **Live Source Controls** — Toggle plugins, set priority (`Balanced`, `Audius Full First`, `Deezer First`, `iTunes First`), switch a track's source live, inspect codec/bitrate metadata, and run latency health pings (`ms`).

### Zero-Key Playlist Import & Library Ownership
Kept cleanly inside the **Profile** tab so Home, Search, and Library stay clutter-free:
- **Spotify Public Playlists & Albums** — Paste any `open.spotify.com/playlist/...` or album link with **1-tap re-sync** (no login or Client ID required).
- **Deezer Public Playlists & Albums** — Paste any `deezer.com/playlist/...` or `album/...` URL (or numeric ID) with 1-tap re-sync.
- **YouTube Music Public Playlists** — Audio-only track list import from public `music.youtube.com` / YouTube playlists with 1-tap re-sync.
- **Universal File & Text Import** — **Exportify CSV**, **Nuclear/Gost JSON**, **M3U/M3U8**, or plain `Artist - Title` text lines.
- **Share Sheet Capture** — Share playlist links directly into Gost Music via Android's `ACTION_SEND` menu.
- **Full Ownership & Export** — Export playlists as **JSON** or **M3U**, or create a full library backup JSON.
- **Offline Audio Vault** — Save individual tracks or batch-cache entire playlists for offline listening.
- **Organized Library** — Browse Playlists, Albums, Artists (with live Top Tracks), Liked, Offline, and History with Global Library Search, sorting, rename, duplicate, and instant radio.

### Hardware AudioFX & Playback Engine
- **5-Band Equalizer** (`60Hz`, `230Hz`, `910Hz`, `3.6kHz`, `14kHz`) + **Bass Boost** + **7 Presets** (`Blood Bass`, `Rust Warmth`, `Heavy Rust`, `Night Ghost`, `Dark Synth`, `Vocal Edge`, `Flat`).
- **Karaoke Vocal Reduction** — Targeted EQ dip that pauses Automix while active.
- **Studio Playback Tools** — Loudness Normalization (`LoudnessEnhancer`), Gapless Playback, Crossfade (`0–12s`), Automix DJ Transitions, Playback Speed (`0.5×–2.0×`), and Sleep Timer.
- **Signal Path & Prefetch** — Live audio output route badge via `AudioManager.getDevices`, upcoming stream prefetching, and endless autoplay radio.

### Time-Synced Lyrics (`LRCLIB`)
- Real LRC line-synced karaoke lyrics powered by **[LRCLIB](https://lrclib.net/)** with **zero API key**.
- Tap any lyric line to seek directly to that timestamp.
- Fine-grained **Sync Offset** (`±0.1s`, tap to reset) and **Text Scale** (`A-` / `A+`).

### Listening Insights Dashboard
- Total plays, rolling 7-day weekly plays, unique tracks played, and estimated listening minutes.
- Total liked tracks and like ratio percentage.
- Combined favorite ranking formula (`plays + (liked ? 3 : 0)`) for **Favorite Song (All-Time)** and **Best Song of the Week**.
- **Most Repeated** tracking (`2+` plays, `HEAVY` badge at `3+` plays) with a native Compose `Canvas` horizontal repeat-intensity chart.
- Shareable text summary card via Android's Share Sheet.

### Profile Taste Discovery & Optional Scrobbling
- Customize display name, handle, bio, accent ring, and avatar (zero-permission Photo Picker).
- Select **Categories & Genres**, **Favorite Singers**, **Song Languages**, and custom tags to power instant **Taste Mix** playback and the **Picked For You** Home shelf.
- Optional **ListenBrainz** (with offline pending scrobble queue), **Last.fm** API verification, self-hosted **Resonance** server ping, and **Rich Presence Status** copy button.

---

<details>
<summary><strong>Feature Fusion Matrix — How Gost Music Compares</strong></summary>

<br />

| Feature | BitChord / PC | Nuclear | Spotube | **Gost Music** |
| :--- | :---: | :---: | :---: | :---: |
| Sleek dark UI + floating mini-player + swipe skip | ✅ | — | — | ✅ |
| Blood & Rust obsidian theme + Liquid Glass surfaces | — | — | — | ✅ |
| Strictly audio-only (zero video) | — | — | ✅ | ✅ |
| Multi-source plugin hub + live latency ping (`ms`) | — | ✅ | ✅ | ✅ |
| Audius full-length streams + Radio Browser + Internet Archive | — | — | — | ✅ |
| Zero-key Spotify, Deezer & YT Music public import + re-sync | ✅ | ✅ | ✅ | ✅ |
| CSV / M3U / JSON / plain-text import & library backup | — | ✅ | — | ✅ |
| Listening Insights modal (weekly + repeat analytics) | — | — | — | ✅ |
| Profile taste discovery (categories, singers, languages) | — | — | — | ✅ |
| Synced LRCLIB lyrics + offset & font scaling | ✅ | ✅ | ✅ | ✅ |
| 5-band EQ, Bass Boost, Karaoke dip, Normalization | ✅ | ✅ | — | ✅ |
| Offline audio vault & batch playlist download | ✅ | ✅ | ✅ | ✅ |
| ListenBrainz (offline queue), Last.fm & Resonance | ✅ | ✅ | — | ✅ |
| Zero telemetry / privacy-first local storage | ✅ | ✅ | ✅ | ✅ |

</details>

---

## Architecture

Gost Music uses clean **MVVM** with manual `AppContainer` dependency injection, keeping build times fast and dependencies minimal.

```mermaid
flowchart LR
    subgraph Sources["Zero-Key Open Sources"]
        A["Audius Open"]
        B["Deezer Public"]
        C["Radio Browser"]
        D["Internet Archive"]
        E["iTunes Catalog"]
        F["LRCLIB Lyrics"]
    end

    subgraph Data["Data & Security Layer"]
        MS["MultiSourceClient\n(OkHttp 20 MB Cache)"]
        US["UrlSafety\n(HTTPS & SSRF Guard)"]
        MR["MusicRepository &\nPlaylistParser"]
        DB[("Room SQLite\nTracks • Playlists • Insights")]
        DS[("DataStore\nSettings • Profile • Plugins")]
    end

    subgraph Core["State & Audio Layer"]
        VM["GostViewModel\n(StateFlow)"]
        AE["AudioEngineController\n(EQ • BassBoost • Crossfade)"]
    end

    subgraph UI["Jetpack Compose UI (Blood & Rust)"]
        H["Home / Search"]
        L["Library & Details"]
        NP["Now Playing & Lyrics"]
        P["Profile & Insights"]
    end

    Sources --> MS
    MS --> US
    MS --> MR
    MR --> DB
    MR --> DS
    DB --> VM
    DS --> VM
    VM --> AE
    VM --> H
    VM --> L
    VM --> NP
    VM --> P
```

<details>
<summary><strong>Explore Full Source Tree</strong></summary>

```text
app/src/main/java/com/example/
├── GostMusicApp.kt                  # Manual DI AppContainer + tuned Coil ImageLoader
├── MainActivity.kt                  # Edge-to-edge host & shared/opened link receiver (SEND + VIEW)
├── data/
│   ├── local/
│   │   ├── GostDatabase.kt          # Room DB (Tracks, Playlists, CrossRefs, History, PlayEvents)
│   │   └── PreferencesRepository.kt # DataStore for AudioFX, plugins, theme & user profile
│   ├── model/
│   │   └── Track.kt                 # @Immutable domain models, Insights, Profile & source enums
│   ├── remote/
│   │   ├── MultiSourceClient.kt     # Audius, Deezer, Radio Browser, Archive, iTunes, LRCLIB & importers
│   │   └── UrlSafety.kt             # HTTPS-only, SSRF & redirect safety validator
│   └── repository/
│       ├── MusicRepository.kt       # Offline vault (canonical path checks), SAF import & Room sync
│       └── PlaylistParser.kt        # CSV / M3U / JSON / text parser & sanitized exporter
├── player/
│   ├── AudioEngineController.kt     # MediaPlayer, Equalizer, BassBoost, LoudnessEnhancer & Crossfade
│   ├── NowPlayingNotification.kt    # MediaSession, lock-screen / Bluetooth controls & shade seek
│   └── PlaybackRemote.kt            # Notification → player command bridge (+ action receiver)
├── recommend/
│   └── LocalRecommender.kt          # Deterministic on-device ranking (history, likes, moods)
├── sync/
│   ├── LanSyncController.kt         # LAN-only TCP server behind "Listen together" / "Connect to PC"
│   └── SyncProtocol.kt              # Pairing-code rules, command grammar & seek clamping
└── ui/
    ├── adaptive/
    │   └── AppAdaptivity.kt         # Window size classes & low-RAM / reduced-motion performance profile
    ├── GostViewModel.kt             # Reactive StateFlow state machine + Listening Insights
    ├── GostMusicRoot.kt             # Adaptive NavigationBar / NavigationRail + Liquid Glass shell
    ├── components/
    │   ├── LiquidGlass.kt           # Glass surfaces, ambient glow orbs & floating pill dock
    │   └── SharedComponents.kt      # Top bar, artwork, wave bars, track rows & FloatingMiniPlayer
    ├── screens/
    │   ├── HomeScreen.kt            # Picked For You, Recent, Quick Picks, Live Radio & Open Streams
    │   ├── SearchScreen.kt          # Multi-source search, filters & genre discovery tiles
    │   ├── LibraryScreen.kt         # Playlists, Albums, Artists, Liked, Offline, History & search
    │   ├── LibraryDetails.kt        # Album & Artist detail screens with live Top Tracks & Radio
    │   ├── ProfileScreen.kt         # Taste identity, Listening Insights entry & playlist importer
    │   ├── ListeningInsightsSheet.kt# Modal analytics dashboard & repeat-intensity Canvas chart
    │   ├── NowPlayingSheet.kt       # Artwork, Synced Lyrics, Up Next Queue & Audio Engine controls
    │   ├── Dialogs.kt               # ImportPlaylistSheet, Settings & Source Plugins Hub
    │   └── LanSyncDialog.kt         # Pairing code, TCP endpoint & connected-device status sheet
    └── theme/                       # Blood & Rust ColorScheme, Typography & Shapes
```

</details>

---

## Quick Start

### Prerequisites
- **Android Studio** (Ladybug or newer recommended)
- **JDK 17+** (Gradle compiles with Java 11 bytecode compatibility)
- **Android SDK** matching `compileSdk` in `app/build.gradle.kts` (`minSdk = 24` / Android 7.0+)

### Build from Source

```bash
git clone https://github.com/Gost-co/gost-music.git
cd gost-music

# Make Gradle wrapper executable (Linux/macOS)
chmod +x gradlew

# Run unit & Robolectric tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew assembleDebug
```

### Install on a Connected Device

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

> **Zero setup required:** No `.env`, no API keys, no Client IDs, no Firebase config, and no custom keystores are required to build, test, or run Gost Music. Custom signing configs activate automatically only when keystore files and environment variables are provided.

---

## Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Language** | Kotlin (Coroutines, `StateFlow`, `Flow`) |
| **UI** | Jetpack Compose + Material Design 3 (adaptive `NavigationBar` / `NavigationRail`) |
| **Architecture** | MVVM + manual `AppContainer` DI |
| **Persistence** | Room SQLite (`@Transaction` batch queries) + Jetpack DataStore |
| **Networking** | OkHttp (disk cache, connection pool) + `org.json` — no Retrofit/Moshi; see the note in [`app/build.gradle.kts`](app/build.gradle.kts) on why they were dropped |
| **Images** | Coil Compose (`ARGB_8888`, hardware bitmaps; heap/disk cache sized by `PerformanceProfile` — 10–20% of heap and 40–80 MB disk) |
| **Audio** | Android `MediaPlayer`, `Equalizer`, `BassBoost`, `LoudnessEnhancer`, `AudioManager` |
| **Typography** | Bundled local `.ttf` (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`) |
| **CI/CD** | GitHub Actions (`android-ci.yml`, `release.yml`) + Dependabot |
| **Testing** | JUnit 4, Robolectric, Coroutines Test, Compose UI Test |

<details>
<summary><strong>Design System — Blood &amp; Rust Palette</strong></summary>

<br />

| Token | Hex | Role |
| :--- | :--- | :--- |
| `ObsidianVoid` | `#080607` | Primary deep background |
| `EmberSurface` | `#120D0E` | Cards, bottom sheets & navigation bars |
| `EmberContainerHigh` | `#211619` | Inputs, chips & secondary controls |
| `BloodCrimson` | `#E5193B` | Primary actions, active progress & play controls |
| `OxidizedRust` | `#C85A32` | Secondary accents, EQ sliders & source badges |
| `BurntAmber` | `#D99559` | Highlight badges & analytics accents |
| `BoneWhite` | `#F7ECEE` | High-contrast primary typography |
| `AshRose` | `#A89194` | Secondary labels & metadata |

</details>

---

## Security & Privacy

Gost Music is hardened out of the box and backed by automated security tests (`SecurityAndParserUnitTest` & `GostSecurityRobolectricTest`):

- **HTTPS-Only**: `usesCleartextTraffic="false"`, no `WebView`, and no custom trust managers.
- **SSRF & Redirect Protection**: [`UrlSafety`](app/src/main/java/com/example/data/remote/UrlSafety.kt) rejects unsafe schemes and blocks loopback, private, link-local, metadata (`169.254.169.254`), CGNAT, multicast, and IPv6-local addresses across custom pings, prefetching, and every redirect hop during downloads.
- **Confined Offline Storage**: Offline reads, writes, and deletions verify canonical paths stay strictly inside `filesDir/offline_audio`.
- **Bounded Limits**: 50 MB max offline download (`.part` cleanup on failure), 5 MB API response cap, 200 KB playlist import cap, and 4096-character share intent cap.
- **Protected Backups**: `backup_rules.xml` and `data_extraction_rules.xml` exclude DataStore preferences (optional scrobbler tokens) and offline audio from cloud backups and device transfers.
- **Sanitized Exports & Credentials**: M3U exports block line/scheme injection; saved tokens strip CR/LF; avatar URIs accept only `content://` or `https://`.
- **Minimal Permissions**: Only `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, and `POST_NOTIFICATIONS` (runtime-requested on Android 13+ for the now-playing controls).
- **LAN Sync Trust Boundary**: the "Listen together" server binds only to the device's private IPv4 address, requires a per-session pairing code before commands or state are accepted, and never leaves the local network. See [SECURITY.md](SECURITY.md) for the threat model.

Found a vulnerability? See [SECURITY.md](SECURITY.md) for private disclosure instructions.

---

## Roadmap

- [x] Android `MediaSession` & rich lock-screen / Bluetooth metadata controls ([`NowPlayingNotification`](app/src/main/java/com/example/player/NowPlayingNotification.kt), [`PlaybackRemote`](app/src/main/java/com/example/player/PlaybackRemote.kt))
- [ ] Home screen mini-player widget
- [ ] Tablet / foldable split-pane Now Playing layout polish
- [ ] Additional zero-key open-audio & podcast RSS sources
- [ ] Automated F-Droid / IzzyOnDroid reproducible metadata support
- [ ] Community localization (additional UI languages)

Want to help build one of these? Jump into the issues or open a PR!

---

## Contributing

Contributions of every kind — bug fixes, new zero-key sources, UI polish, performance tuning, tests, and docs — are welcome!

Please read [CONTRIBUTING.md](CONTRIBUTING.md) and our [Code of Conduct](CODE_OF_CONDUCT.md) before opening a pull request.

- **Report a bug**: [Open a Bug Report](.github/ISSUE_TEMPLATE/bug_report.yml)
- **Request a feature**: [Open a Feature Request](.github/ISSUE_TEMPLATE/feature_request.yml)
- **Security issue**: [Security Policy](SECURITY.md)

---

## Acknowledgements

Gost Music stands on the shoulders of remarkable open-source projects and communities:

- **[TeamBitChord/BitChord](https://github.com/TeamBitChord/BitChord)** & **[BitChord-PC](https://github.com/TeamBitChord/BitChord-PC)** — Sleek dark mobile UX, floating mini-player, crossfade/automix, EQ, and Rich Presence inspiration.
- **[nukeop/nuclear](https://github.com/nukeop/nuclear)** — Multi-source plugin architecture, live source switching, metadata inspector, lyrics offset, and library ownership inspiration.
- **[team-spotube/spotube](https://github.com/team-spotube/spotube)** — Spotify playlist matching, open audio resolution, batch offline caching, and endless radio inspiration.
- **[AudiusProject/audius-protocol](https://github.com/AudiusProject/audius-protocol)** — Zero-key decentralized open music network.
- **[segler-alex/radiobrowser-api-rust](https://github.com/segler-alex/radiobrowser-api-rust)** — Zero-key live internet radio directory.
- **[internetarchive/dweb-archive](https://github.com/internetarchive/dweb-archive)** — Zero-key open-access audio archive.
- **[tranxuanthang/lrclib](https://github.com/tranxuanthang/lrclib)** — Zero-key time-synced karaoke lyrics API.

---

## Disclaimer

Gost Music *(Ghost Music)* is an independent open-source audio client and is not affiliated with, endorsed by, or sponsored by Spotify, Apple, Google/YouTube, Deezer, BitChord, Nuclear, or Spotube. Users are responsible for complying with the terms of service and copyright laws applicable to the APIs, streams, and local files they access.

---

<div align="center">

### Enjoying Gost Music?

If this project saves you time or brings back the joy of fast, ad-free audio, **consider giving it a ⭐ on GitHub** — it helps more developers and music lovers discover the project!

Released under the [MIT License](LICENSE) &bull; Built for pure sound.

</div>
