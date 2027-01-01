# Changelog

All notable changes to **Gost Music** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

Nothing yet.

## [1.1.0] - 2027-01-01

BitChord-style shell: on-device Radio and mood mixes, LAN listen-together sync, a rich
media notification, and a website with direct download, About/contact and live counters.

### BitChord-style shell, on-device radio and LAN sync

#### New: Radio tab (on-device, no recommendation API)
- `recommend/LocalRecommender.kt`: deterministic, offline recommendation engine. Ranking blends likes (+55), offline copies (+30), play counts (×7), recency bands (+26/+16/+8/+2), favourite singers (+24), taste categories (+18) and languages (+10); ties break on a stable hash so the same library always orders the same way.
- Ten moods (`relax`, `energize`, `party`, `workout`, `feel-good`, `commute`, `romance`, `sad`, `focus`, `sleep`) with keyword scoring over title/artist/album/genre plus per-mood stable variety.
- New `NavTab.RADIO` and `RadioScreen`: mood chip row, 2-column mix grid with per-mood accent gradients, active-mood track list, "Because you played" carousel, and an empty state explaining the engine needs local listening data.
- `RecommendationFeed` (top picks, recents, mixes, selected mood) is computed on `Dispatchers.Default` from history + likes + offline vault + profile; only the already-fetched home catalogue is used to fill gaps, never a recommendation service.

#### New: Home / Explore / Library layouts
- Home: mood chips, "Top Picks for You" hero cards, two-column "Recents" with overflow menus, and the "Find Your Mood" 3-column tile grid, above the existing shelves.
- Explore: 30 mood / region / genre tiles (Chill → Family) in a 3-column grid, each a local search recipe over zero-key sources.
- Library: "Your listening experience" stat cards (minutes listened, top song with plays, top artist, member-since label), Downloads and Local music entry rows, and Playlists (Liked Music gradient card + covers + New playlist tile) and Artists (circular covers) carousels with "Show all" links.
- Pluralisation helper (`trackCountLabel`) so counts read "1 song" / "3 songs" — fixes the "1 songs" label.

#### New: Listen together / Connect to PC (LAN sync)
- `sync/LanSyncController.kt`: a phone-hosted LAN server (off by default, random ephemeral port, advertises private IPv4 addresses only) speaking plain newline commands: `PAIR <code>`, `STATE`, `PLAY`, `PAUSE`, `TOGGLE`, `NEXT`, `PREV`, `SHUFFLE`, `REPEAT`, `SEEK <ms>`.
- 4-digit per-session pairing code; commands are rejected until paired; state pushes every 1.5 s and on demand, JSON-escaped and built by hand (no new dependency).
- Settings gains a Connect section ("Listen together", "Connect to PC", "Recommendations — on-device") and a `LanSyncDialog` sheet showing the endpoint, pair code, connected device count and last remote event, plus pointers to BitChord-style desktop clients and the YouPlay web player.

#### Website: live visitor counter
- Hero now shows a second live pill next to downloads: a **real, global visitor tally** (keyless counting endpoint, one increment per browsing session, total refreshed every 5 minutes and on tab focus). If the endpoint is blocked or offline the pill keeps its `—` placeholder and says "visitor counter unavailable" — it never displays an invented figure.
- Deliberately not seeded at 1,500: that would tell every visitor something untrue. The tally starts at 0 and is verifiable against the endpoint.

#### Website: live download counter, About section, contact
- Hero shows a live APK download counter that counts up to the real, GitHub-reported total across every published release asset and refreshes every 90 s (paused while the tab is hidden, instant under `prefers-reduced-motion`). The figure is deliberately **not** seeded with an invented baseline — a fake "1000 downloads" would be a false claim to visitors; with zero downloads it reads "counting from the first install".
- New `#about` section (what it is / how it stays private / contact) with the maintainer email `amitmishra986077@gmail.com`, a mailto bug-report button, an issues link, and the MIT-license note; `#about` added to the desktop nav, mobile drawer and footer.
- Fixed: stale "v1.0.1 coming soon" copy in the release drawer, unguarded DOM writes when the releases API returns an empty list or fails, and the preview player burning a timer tick per second in a background tab.

#### Fixes
- Radio: the active track list no longer relies on a conditional `remember` (which can return state belonging to another slot when the mood changes) and now falls back to the first mix instead of showing nothing.
- LAN sync: `STATE` now requires the pairing code like every other command, so an unrelated device on the Wi-Fi can no longer read what is playing.
- LAN sync dialog surfaces start-up errors even when the server failed to open a port.
- New JVM unit tests (`LocalRecommenderTest`, 9 cases) covering ranking order, determinism, recents de-duplication, mood matching, unknown moods, empty pools, unplayable tracks and the `1 song` pluralisation — these run on every CI build.

#### New: rich media notification
- `player/NowPlayingNotification.kt`: platform `MediaSession` + `Notification.MediaStyle` (no new dependency, so no APK size or build-time cost). The shade / lock screen shows the source and quality (`Audius Open · FULL • MP3`), title, artist, a live seek bar driven by the session playback state, and five actions: previous, play/pause, next, favourite star and shuffle.
- `player/PlaybackRemote.kt` + `PlaybackActionReceiver`: notification buttons, lock-screen controls, headset buttons and Bluetooth/car media keys all drive the player without holding a ViewModel reference; the bridge is cleared in `onCleared()`.
- The ViewModel re-posts only when the track, play state or favourite flag changes and ticks the session once a second for the seek bar, so the notification costs no extra recomposition.
- `POST_NOTIFICATIONS` is declared and requested on Android 13+ (a denial only removes the shade controls). New monochrome status icon `ic_stat_gost`.

### Website
- Download panel now offers a **direct APK download** (`/releases/latest/download/gost-music-debug.apk`) instead of routing through the release page.
- Four new feature cards (Radio & mood mixes, Listen together, Your listening experience, Explore grid) and a v1.1.0 "In development" version card with why-download / what-we-fixed lists.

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
