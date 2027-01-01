# Changelog

All notable changes to **Gost Music** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [1.0.1] - 2027-01-01

First patch release: high-FPS rendering pass and a fully adaptive layout for phones,
tablets, foldables, ChromeOS and desktop windows.

### Adaptive layout (phone → tablet → desktop)
- New `ui/adaptive` window size classes (Compact < 600 dp, Medium 600-899, Expanded 900-1279, Large >= 1280) provided as `LocalAppWindowClass`, following the Material 3 breakpoints, so split-screen, foldables, tablets, ChromeOS and desktop windows each get a first-class layout.
- The navigation shell switches between the floating glass dock (phones) and a labelled navigation rail (tablets/desktop, icon-only rail in short landscape or small desktop windows), with settings reachable from the rail.
- Content columns are capped and centred per window class (880 / 1080 / 1320 dp) instead of a fixed 840 dp, so text stays readable on wide monitors while phones stay edge-to-edge.
- Library albums and artists become multi-column grids (2 / 3 / 4 columns by window class) instead of one long stretched list.
- The full-screen player becomes an inset, width-capped glass panel on Medium+ windows (full-bleed on phones) and scales the artwork up on big screens.
- Desktop/ChromeOS/DeX: `Ctrl+Space` play/pause, `Ctrl+←/→` seek 10 s, `Ctrl+↑/↓` previous/next track; manifest now declares `resizeableActivity`, large/xlarge screen support, optional touchscreen (installable on desktops without a touch panel) and handles window resize via `configChanges` instead of recreating the activity.
- `PerformanceProfile` detected once at startup: low-RAM devices and the system "remove animations" setting skip the continuously animated backdrop and waveform, and scale Coil memory/disk cache budgets (10 % / 40 MB on low-RAM, 20 % / 80 MB elsewhere).

### Performance
- Replaced per-frame full-screen radial-gradient `Canvas` shading in `LiquidAmbientBackdrop` with a cached `drawWithCache` layer moved by a GPU-only `graphicsLayer` transform; reduced orb radii and removed duplicate backdrop/vignette fill passes when the full-screen player is open.
- Removed all `Modifier.shadow` blur `RenderEffect` passes from Liquid Glass surfaces and the transport play button, substituting cheap painted elevation silhouettes and a painted halo.
- Isolated full `PlaybackState` collection into mini-player and now-playing hosts; screens and the navigation shell now observe a distinct-until-changed `PlaybackSnapshot`, so sleep-timer ticks, EQ tweaks, and buffering no longer recompose the UI tree.
- Isolated importer, settings, insights, source-switcher, and track-inspector sheets into hosts that collect their own flows (and subscribe to `listeningInsights` only while the sheet is visible).
- Moved library album/artist grouping and listening insights derivation off the main thread with `flowOn(Dispatchers.Default)`, slowed the progress clock to 200 ms, and enabled Coil hardware bitmaps for smoother artwork scrolling.

## [1.0.0] - 2026-12-31

### Added
- **Multi-Source Zero-Key Audio Engine**: Stream and discover audio across Audius Open Network, Deezer Public Catalog, Radio Browser Live, Internet Archive Audio, iTunes Audio Catalog, and local device audio (via Android SAF).
- **Zero-Key Playlist Importer**: Import public Spotify, Deezer, and YouTube Music playlists/albums (with 1-tap re-sync), Exportify CSV, Nuclear/Gost JSON, M3U/M3U8, or plain `Artist - Title` text, plus Android `ACTION_SEND` share-sheet support.
- **Listening Insights Dashboard**: Modal analytics with total/weekly play counts, unique tracks, estimated listening minutes, like ratio, combined favorite ranking formula, most-repeated songs with `Canvas` chart, and shareable summary card.
- **Time-Synced Lyrics**: Real LRC line-synced karaoke lyrics powered by LRCLIB with tap-to-seek, adjustable sync offset (`±0.1s`), and text scaling.
- **Hardware AudioFX & Playback Engine**: 5-band Equalizer, Bass Boost, 7 presets, Karaoke vocal reduction dip, Loudness Normalization, Skip Silence, Gapless Playback, Crossfade (`0–12s`), Automix transitions, Playback Speed (`0.5×–2.0×`), Sleep Timer, Output Signal Path indicator, and upcoming stream prefetching.
- **Offline Audio Vault & Library**: Save tracks or batch-cache playlists offline, organize by Playlists, Albums, Artists (with live top tracks), Liked, Offline, and History, export JSON/M3U, and back up the full library.
- **Profile & Taste Discovery**: Customize identity, genres, favorite singers, song languages, and avatar (zero-permission Photo Picker) to auto-tune Home recommendations and instant Taste Mixes.
- **Optional Scrobbling & Self-Hosted Support**: ListenBrainz (with offline pending queue), Last.fm, Resonance server ping, and Rich Presence status copy button.
- **Blood & Rust Obsidian UI**: Native Jetpack Compose + Material 3 design system with adaptive `NavigationBar`/`NavigationRail`, Liquid Glass surfaces, and bundled `Space Grotesk`, `Plus Jakarta Sans`, and `JetBrains Mono` typography.
- **Community & CI Infrastructure**: GitHub Actions CI & tag-triggered release workflows, Dependabot config, issue/PR templates, contribution guide, security policy, and social preview banner.

### Security
- Added `UrlSafety` to enforce `https://` and block private, loopback, link-local, metadata, CGNAT, and IPv6-local endpoints across custom pings, prefetching, and offline downloads.
- Confined offline audio reads, writes, and deletions strictly inside `filesDir/offline_audio` with a 50 MB download cap and `.part` cleanup on failure.
- Excluded DataStore preferences and offline audio from cloud backups and device transfers.
- Sanitized M3U exports against header/scheme injection, capped API responses (5 MB), playlist text imports (200 KB), and shared intents (4096 chars).
- Hardened credential storage and player lifecycle guards against stale listener races and live radio scrubbing issues.
- Added automated unit and Robolectric security test suites (`SecurityAndParserUnitTest`, `GostSecurityRobolectricTest`).
