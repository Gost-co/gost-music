# Contributing to Gost Music

Thank you for your interest in contributing to **Gost Music** *(Ghost Music)*! Whether you are fixing a bug, improving documentation, tuning performance, or proposing a new open-audio source, your help is genuinely appreciated.

## Project Principles

Before submitting a pull request, please make sure your change aligns with Gost Music's core principles:

- **Audio-Only by Design**: Do not add video players, music video feeds, or video tabs.
- **Privacy-First & Zero Bloat**: No ad SDKs, no analytics/telemetry trackers, and no broad storage permissions (`READ_MEDIA_*`, `READ_EXTERNAL_STORAGE`). Use Android SAF and the zero-permission Photo Picker.
- **Zero Required API Keys**: Core streaming, radio, lyrics, and public playlist imports must work out of the box without forcing users to register API keys or Client IDs.
- **Security Hardening**: Validate external URLs and redirects through [`UrlSafety`](app/src/main/java/com/example/data/remote/UrlSafety.kt), confine offline file operations to `filesDir/offline_audio`, and sanitize exported playlist text.
- **High-FPS UI Performance**: Keep fast-changing playback state (`positionMs`) isolated from root composables, prefer draw-phase animations, and annotate Compose state models with `@Immutable`.

## Development Setup

### Prerequisites
- **Android Studio** (Ladybug or newer recommended)
- **JDK 17+** (target compatibility is Java 11)
- **Android SDK** matching `compileSdk` in `app/build.gradle.kts` (`minSdk = 24` / Android 7.0+)

### Build & Test Commands
```bash
# Make Gradle wrapper executable (Linux/macOS, if needed)
chmod +x gradlew

# Build debug APK
./gradlew assembleDebug

# Run JVM & Robolectric unit tests
./gradlew :app:testDebugUnitTest
```

> No `.env`, API keys, keystores, or Firebase configuration files are needed to build or run tests.

## Pull Request Workflow

1. **Fork** the repository and clone your fork locally.
2. **Create a branch** from `main` using a clear prefix:
   - `feat/short-description` — new feature
   - `fix/short-description` — bug fix
   - `perf/short-description` — performance improvement
   - `docs/short-description` — documentation update
   - `refactor/short-description` — code cleanup without behavior change
   - `test/short-description` — tests
3. **Keep PRs focused**: One logical change per PR makes reviews fast and clean.
4. **Follow accessibility & Compose standards**:
   - Maintain `≥ 48.dp` touch targets for interactive controls.
   - Provide meaningful `contentDescription` labels.
   - Use `snake_case` `testTag` values on key interactive elements.
5. **Add or update tests** when modifying parsing, URL safety, storage, preferences, sync protocol, or playback logic.
6. **Verify locally**: Run `./gradlew :app:testDebugUnitTest assembleDebug` before pushing.
7. **Use Conventional Commits** for commit messages and PR titles (e.g., `feat: add podcast RSS feed support`, `fix: handle empty LRCLIB timestamp`).
8. **Attach screenshots or screen recordings** when changing UI screens or visual polish.

### Database changes

`GostDatabase` intentionally has **no** `fallbackToDestructiveMigration()`: an unhandled version
change throws instead of silently deleting the user's playlists, likes, and history. When you change
schema (add a column, table, or index):

1. Bump `@Database(version = …)`.
2. Write an explicit `Migration` and register it in `addMigrations(…)`.
3. Build once so Room exports the new JSON into `app/schemas/` and **commit it** — that file is the
   reviewable diff of what changed.
4. Add a migration case to the schema tests so the upgrade path is verified, not assumed.

### LAN sync changes

Anything touching `sync/LanSyncController.kt` or `sync/SyncProtocol.kt` changes a trust boundary.
Keep the invariants listed in [SECURITY.md](SECURITY.md#lan-sync-listen-together--connect-to-pc-threat-model):
the pairing code must never appear in a payload sent to an unpaired socket, commands require pairing,
and the socket must stay bound to a site-local address. `LanSyncController` takes an injectable
`bindAddresses` lambda precisely so these rules can be exercised on loopback in JVM tests — extend
`LanSyncControllerTest` rather than testing only the happy path.

## Reporting Bugs & Suggesting Features

- Check existing issues first to avoid duplicates.
- Use the structured [Bug Report](.github/ISSUE_TEMPLATE/bug_report.yml) or [Feature Request](.github/ISSUE_TEMPLATE/feature_request.yml) template.
- For **security vulnerabilities**, please follow [SECURITY.md](SECURITY.md) rather than opening a public issue.

## Code of Conduct

All contributors and maintainers are expected to follow our [Code of Conduct](CODE_OF_CONDUCT.md).

## License

By contributing to Gost Music, you agree that your contributions will be licensed under the [MIT License](LICENSE).
