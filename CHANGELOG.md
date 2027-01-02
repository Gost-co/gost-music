# Changelog

All notable changes to **Gost Music** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

Follow-up hardening pass from a full read-through review: one security bug, several main-thread and
lifecycle fixes, dead settings made real or honestly labelled, and the build/CI invariants that were
previously only implied by documentation.

### Fixed: security
- **LAN sync leaked its pairing code.** `buildSyncSnapshotJson()` embedded `pairCode`, and
  `LanSyncController.broadcast()` pushed that frame to *every* connected socket — including clients
  that had never paired. Any device able to reach the port could read the code off the wire and then
  drive the player, which defeated the whole pairing gate. The code is no longer part of any payload,
  broadcasts go only to sockets that paired successfully (`pairedClients`), and a client that is
  dropped mid-session is removed from that set. Covered by the new `LanSyncControllerTest`.
- The sync server now **binds to the device's private IPv4 address** instead of the wildcard
  interface, so a second network interface can no longer expose it, and `start()` reports a clear
  error when there is no LAN address at all.
- Pairing codes come from `SecureRandom` rather than `kotlin.random.Random`.
- `PAIR <code>` parsing moved into `SyncProtocol.pairingCodeFrom()`, which requires the exact verb
  followed by whitespace. Previously any line starting with `PAIR` was treated as a pairing attempt
  (`substringAfter(' ')`), so `PAIRING` and tab-separated frames were mishandled.
- Unknown commands answered `{"ok":true,"type":"ack"}`, lying to clients; they now answer
  `{"ok":false,"type":"error","message":"unknown command"}` and never reach the player.
- The snapshot JSON escaped only `"`, `\` and CR/LF/TAB, so any other control character in track
  metadata produced invalid JSON on the wire. Characters below `0x20` are now `\uXXXX` escaped.
- Radio Browser stream URLs were accepted on `startsWith("https://")`; they now go through
  `UrlSafety.isValidPublicHttpsSyntax`, so a malicious or compromised directory entry can no longer
  offer `https://127.0.0.1:…` / credential-bearing URLs as a "station".
- M3U export used the same weak `https://` prefix test and now uses the same validator, keeping
  loopback and `user:pass@host` URLs out of exported playlists.
- Internet Archive search interpolated the raw user query into the Lucene `q` parameter
  (`mediatype:audio AND ($clean)`), so a quote or parenthesis in a track title broke the query. The
  query is now Lucene-escaped, and the sanitized identifier is used for *all* Archive URLs (artwork
  and details link previously interpolated the unsanitized value).
- Last.fm API keys travelled through a caching OkHttp client (`Cache-Control: max-age=0` is not
  `no-store`). Key-bearing requests now use a `no-store` path so they are never written to the disk cache.
- The server caps simultaneous LAN clients at eight and each frame is written as UTF-8 explicitly.

### Fixed: main thread & ANR risks
- `MusicRepository.recordPlay()` and `flushPendingScrobbles()` issued blocking OkHttp `execute()`
  calls on the caller's dispatcher, and `GostViewModel.onTrackStarted` calls them straight from
  `viewModelScope` (Main). With ListenBrainz enabled every track change could freeze the UI for up to
  25 s per scrobble — and the pending-queue flush repeats that up to 50 times. Both now run on
  `Dispatchers.IO`.
- `LanSyncController.broadcast()` no longer builds a snapshot when nothing is paired.

### Fixed: player
- `startTrack()` returned early when a track had no safe playable target **without releasing the old
  `MediaPlayer`**, so the previous song kept playing audibly underneath the new track's error state.
- A failed playback coroutine cleared `isBuffering` but left `isPlaying = true`, so the UI claimed a
  playing track that was gone.
- Shuffle ignored `RepeatMode`: with shuffle on and repeat off, a completed queue wrapped forever
  instead of ending. The shuffle pass is now tracked and terminates, and it restarts when the queue
  changes instead of trusting stale indices.
- Audio focus was requested on every `startTrack`/resume with a brand-new `AudioFocusRequest` and only
  the last one was ever abandoned — a grant leak per track. One request is now reused, abandoned on
  stop/release, and `AUDIOFOCUS_GAIN` resumes playback after a transient loss (a phone call used to
  require a manual resume). Pre-API 26 devices now request/abandon focus through the legacy API
  instead of silently skipping it, and `autoPlay = false` no longer steals focus for a paused track.
- `NowPlayingNotification`'s media session mapped both `onPlay()` and `onPause()` onto
  `PlaybackRemote.onTogglePlayPause()`, so an explicit "play" from a headset or Assistant could
  *pause*. `PlaybackRemote` gained `onPlay`/`onPause` and the engine `play()`/`pause()` methods, and
  LAN `PLAY`/`PAUSE` frames use them too — the old code read a stale `isPlaying` snapshot, so two
  frames in quick succession could invert the intended state.
- Cancelling the notification cleared its de-dup cache but not `lastKnown`, letting the 1 s progress
  tick re-publish "now playing" after the notification was dismissed.
- `gaplessEnabled` was stored and displayed but never used. It now controls the fade-in path, so the
  switch changes behaviour.

### Fixed: landing page (website)
- **Every live counter was dead.** `docs/app.js` called `setupThemeSwitch()` before the `const THEMES`
  it reads is initialised, so the IIFE threw `ReferenceError: Cannot access 'THEMES' before
  initialization` during page load and *nothing after that line ran* - the GitHub release fetch, the
  download tallies, the version history, the charts and the live download links. Reproduced with the
  new `tools/site-live-check.mjs`; the setup call now runs in the boot block. Present since the theme
  switch landed (also broken at the `v1.1.1` tag), so it is not a regression from this release.
- **Rate-limit blindness.** The page re-fetched the GitHub API every 90 s and again on every tab
  focus. Unauthenticated GitHub calls are capped at 60/hour **per IP**, and visitors are usually
  behind a shared carrier/NAT address, so the quota ran out and `if (!res.ok) return` left every
  counter silently at "-" for the rest of the hour. Counter reads are now cached in `sessionStorage`
  with an `ETag` and revalidated with `If-None-Match` (a 304 is not charged, and GitHub exposes the
  `ETag` header via `Access-Control-Expose-Headers`, which was verified against the live API), the
  refresh floor is 5 minutes, and a 403/429 is reported honestly as "GitHub rate limit reached -
  retrying in Nm" using the API's own reset time.
- **Unconsented third-party call.** The visitor counter sent a write request to
  `abacus.jasoncameron.dev` on every first page load while the page's own FAQ claimed "zero analytics
  trackers". The total is now read-only until the visitor taps "count this visit", and the FAQ says
  exactly which two hosts the page contacts.
- **`147%` "conversion" figure.** The ring chart rendered downloads-per-visitor as a percentage, which
  exceeds 100% for any repo where downloads outnumber counted visitors (normal). It is a ratio now,
  matching the stat card.
- **Stale hand-copied test count.** The stat grid claimed 33 automated tests while the suite had 45.
  Corrected, and `android-ci.yml` now derives the number from `@Test` annotations and fails if the
  page drifts again.
- **A real zero is a reading, not a failure.** Stars/forks/issues render `0` when the repository has
  none instead of "-", and the hero star/fork pills stay hidden until they have a value.
- More live numbers, all derived from payloads already fetched: newest-release downloads, combined APK
  size, release count, publish date, stars, forks and open issues.
- A render error inside the release loader was swallowed whole; it now logs, because "loading..."
  forever is indistinguishable from a dead counter.
- `docs/app.js` is served with a version query so a returning visitor cannot keep running a cached
  script after a fix ships.
- New `tools/site-live-check.mjs` (run in CI): asserts every id `app.js` looks up exists in the
  markup, that no placeholder is left unwired, and - with `--live` - that executing the page script
  against the real API fills the counters.

### Fixed: data correctness
- `fallbackToDestructiveMigration(dropAllTables = true)` meant any future schema bump without a
  migration silently deleted every playlist, like, play event and offline reference. It is removed —
  an unmigrated version change now fails loudly — `exportSchema` is turned on with
  `app/schemas/` wired into KSP, and `CONTRIBUTING.md`/`RELEASING.md` describe the required steps.
  Only `MIGRATION_2_3` is registered: the last published tag (v1.1.1, versionCode 4) already shipped
  schema version 3, so no installed app can be on 1 or 2. A pre-1.1.1 debug build opening this
  database will crash on launch instead of wiping it — add the missing `MIGRATION_1_2` before
  supporting such a build, which needs the never-exported version-1 schema.
- Cloud backup and device transfer excluded the DataStore and the audio cache but **not the Room
  database**, so a restore could advertise offline tracks whose files were never backed up.
  `backup_rules.xml`/`data_extraction_rules.xml` now exclude the database for cloud backup while
  keeping it for device transfer (where the library is exactly what the user expects to move).
- `deletePlaylist()` ran two statements outside a transaction; it now uses a `@Transaction` DAO
  method.
- Re-syncing an imported playlist re-inserted it with `OnConflictStrategy.REPLACE`, resetting
  `createdAt` and overwriting a user-renamed title/description with the import-generated one. Existing
  metadata is now preserved.
- Profile photos: the photo picker's `content://` URI only carries a *temporary* read grant (and
  `takePersistableUriPermission()` always failed for it, which the code ignored), so the avatar broke
  after a process restart. The picked image is now copied into `filesDir/avatars/` and that durable
  `file://` URI is stored; `UrlSafety.isSafeAvatarUri` accepts only that exact shape, and
  `ProfileScreen` validates through the same helper instead of its own `startsWith` checks.
- "Source switch" replaced the track only in the playlist that happened to be open, leaving the
  broken track in every other playlist; it now updates all playlists referencing the track.
- The 7-day insights window was computed once at ViewModel construction, so a long-lived process
  reported a "week" that kept growing. The cutoff is refreshed hourly.
- A resync that threw left `_isSyncingPlaylist` stuck on forever (it was cleared only in the success
  callback); it now clears in a `finally`.
- `PlaylistParser.splitArtistTitle()` located separators case-insensitively but cut them
  case-sensitively, so `"Genesis BY Justice"` became a title with no artist. CSV headers now prefer an
  exact `Artist` column over `Album Artist`.
- The 40-track import cap was silent; the progress and final messages now say how many tracks were
  skipped and why.
- `emitMessage()` used `tryEmit` on an 8-slot buffer, dropping toasts during bursts; the buffer is 32
  and a drop is logged instead of vanishing. Recommendations now include the radio pool.

### Fixed: UI
- Settings → **Recommendations** opened the LAN sync sheet (copy-paste `onClick`); it now opens the
  listening insights sheet.
- The LAN pairing-code toast was never shown: `LanSyncDialogHost` called `showSnackbar()` on a
  `SnackbarHostState` with no `SnackbarHost` rendered anywhere, so the coroutine suspended forever and
  the state was never cleared (this was also the only `!!` in `app/src/main`). The host is now part of
  the dialog and passed in from the caller.
- `LanSyncState.endpoint` was labelled `http://host:port` for a raw TCP protocol; it is now
  `host:port` and the dialog says plainly that browsers need a bridge (the YouPlay web-player pointer,
  which could never work, is gone).
- Settings rows that persist a preference without changing behaviour are now labelled as such instead
  of implying support: Skip Silence (no `MediaPlayer` silence trimming), "Enable Last.fm" (verifies a
  key; plays are not scrobbled there) and "Enable Server Sync" (reachability ping only).

### Fixed: platform integration
- The manifest comment promised "opening Spotify / audio playlist links directly" but only declared
  `ACTION_SEND`; tapping a link never reached the app. An `ACTION_VIEW` filter now covers
  Spotify / YouTube Music / Deezer / Archive URLs (per-host filters, no `autoVerify`, since those
  domains aren't ours to claim), and `MainActivity` extracts the URL from `EXTRA_TEXT` or the view
  data instead of handing a whole share message to the importer (a share usually reads "listen to
  this: https://…", which the importer could not parse). `MainActivity` also remembers the link it
  already consumed, so Android re-delivering the launching intent on a config change or process
  restore no longer pops the import sheet open again.

### Changed
- `gradle/libs.versions.toml`: Room runtime/ktx 2.8.5 vs compiler 2.7.0, and coroutines `android`
  1.10.2 vs `core`/`test` 1.11.0, are collapsed onto single `room` / `coroutines` refs. The Room skew
  is the kind that surfaces as a release-only "cannot find implementation" crash.
- `app/build.gradle.kts`: `KEY_ALIAS` defaults to `gost`, matching the keystore `RELEASING.md` tells
  you to create, so a missing secret can't sign with the wrong alias.
- `.github/workflows/release.yml` fails fast on a *partially* configured signing setup instead of
  silently publishing a debug-signed build under a release tag.
- `.github/workflows/android-ci.yml` also compiles the release variant (previously only exercised when
  a tag was pushed) and checks that `docs/index.html`'s `softwareVersion` matches `versionName` and
  that the committed Room schema still matches the entities.
- `app/proguard-rules.pro` replaced the untouched Android Studio template with the rules this project
  actually needs (Room `_Impl`, entities, the notification receiver), plus a note that release
  minification stays off until the R8 mapping file is attached to releases.
- Docs: `README.md` no longer claims Retrofit/Moshi (removed in 1.1.1), `RGB_565` caching, a
  three-permission list, or an unfinished MediaSession roadmap item, and its source tree now lists
  `sync/`, `recommend/`, `player/` and `ui/adaptive/`. `SECURITY.md` documents the LAN sync threat
  model, the backup exclusions and the real playback-time SSRF limits.

### Added
- `LanSyncControllerTest` — real-socket JVM tests for pairing, broadcast gating, unknown-command
  handling and socket release on stop.
- `SyncProtocolTest` cases for `pairingCodeFrom()`; `SecurityAndParserUnitTest` cases for
  case-insensitive playlist separators, the `Artist` vs `Album Artist` column choice, private-URL M3U
  exports and the avatar URI allow-list.
- `CONTRIBUTING.md` documents the database-migration and LAN-sync trust-boundary rules that were
  previously tribal knowledge; `RELEASING.md` lists the four places a version has to be bumped.

### Known, deliberately unchanged
- `skipSilenceEnabled` still has no effect on playback (no `MediaPlayer` silence trimming); the switch
  is now labelled that way rather than removed.
- Last.fm scrobbling and Resonance library sync are still not implemented — only key verification and
  a reachability ping exist, and both switches now say so.
- Playback URLs are validated syntactically, not by DNS resolution, because `MediaPlayer` resolves and
  redirects internally; DNS-validated fetching stays on the download/prefetch paths.
- Release builds remain unminified until a mapping file is published with each release.

## [1.1.1] - 2027-01-02

Stability release. Everything below is a bug fix or a size/CPU win — no new screens, no
behaviour removals.

### Fixed: background failures could kill the process
- Every `viewModelScope` coroutine (75 launches) ran without a `CoroutineExceptionHandler`, so a
  throw from a provider, a DataStore write or the Room database reached the thread's default
  uncaught-exception handler and crashed the app. All of them now go through `crashGuard`, which
  logs and shows a single-line message instead of taking the process down.
- `AudioEngineController`'s fade / progress / sleep-timer scope had the same gap while driving
  `MediaPlayer`; a failure there now reports a playback error rather than dying mid-track.

### Fixed: player and queue
- `removeFromQueue()` stopped updating the audio engine, so the removed track kept streaming while
  `queueIndex` pointed at a different song. Removing the playing track now advances to the next
  one, keeps the play/pause state, and stops cleanly when the queue empties.

### Fixed: LAN sync (Connect to PC / Listen together)
- `broadcast()` did blocking socket writes from a main-dispatcher coroutine every 1.5 s, so a
  stalled desktop client could freeze the UI. It runs on `Dispatchers.IO` and returns immediately
  when nothing is connected.
- Remote commands drove the player straight from an IO reader thread; they are dispatched onto the
  ViewModel's main scope.
- A state broadcast and a request/response reply could interleave bytes on the same socket and
  corrupt the JSON frame — both now serialize under a per-socket lock.
- Client sockets had no read timeout, leaking a thread and a socket for every silent client; they
  now time out after 120 s with `TCP_NODELAY`.
- The 4-digit pairing code accepted unlimited guesses. Five wrong codes drop the connection, twenty
  wrong codes rotate the code, and comparison is constant-time.

### Fixed: spinners that never stopped
- Home feed, search, source switcher and lyrics lookups set their loading flag before an unguarded
  suspend call, so any provider exception left a spinner turning forever. All four are guarded.
- Snackbar messages were collected sequentially, so a burst appeared seconds apart and blocked each
  other; each message now shows from its own coroutine.

### Fixed: data correctness
- Android's `org.json` turns a JSON `null` into the string `"null"`, so iTunes singles, artwork and
  artist fields could show the literal text "null". Null tokens are normalized before parsing.
- Lyrics were prefetched on *every* track change (`loadedForTrackId != track.id` is true for each new
  song, which made the guard useless). They are fetched only while the lyrics panel is open, and
  opening the panel still triggers the fetch.
- `automixEnabled` was persisted, copied into `PlaybackState` and never read. Automix now guarantees
  a 2 s blend even with the crossfade slider at zero.

### Changed
- Dropped `retrofit`, `converter-moshi`, `moshi-kotlin` and `logging-interceptor` (plus their KSP
  step and catalog entries): nothing imported them, and the Dependabot bumps had left retrofit 3.0.0
  paired with a 2.x converter while forcing okhttp 5 onto code written for 4.10. OkHttp and Room's
  KSP stay. Smaller APK, no mismatched library pair.

### Known, deliberately unchanged
- `skipSilenceEnabled` and `gaplessEnabled` are still decorative: `MediaPlayer` cannot trim silence
  or do true gapless playback, and the native DSP path is deferred.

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
