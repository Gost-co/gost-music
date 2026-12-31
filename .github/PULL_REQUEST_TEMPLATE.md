## Summary
<!-- Briefly describe what this PR does and why. -->

## Type of Change
- [ ] `feat`: New feature
- [ ] `fix`: Bug fix
- [ ] `perf`: Performance improvement
- [ ] `refactor`: Code refactoring
- [ ] `docs`: Documentation update
- [ ] `test`: Test additions or fixes

## Related Issue
<!-- e.g., Closes #12 -->

## Screenshots / Recordings
<!-- Add before/after screenshots or a short screen recording for UI changes. -->

## Checklist
- [ ] Stays strictly **audio-only** (no video players/feeds)
- [ ] No ads, telemetry, broad storage permissions, or committed secrets/tokens
- [ ] Follows existing MVVM + Compose architecture (`@Immutable` models, isolated `positionMs`)
- [ ] External URLs / file paths validated where applicable (`UrlSafety`, `offline_audio` confinement)
- [ ] `./gradlew :app:testDebugUnitTest` passes locally
- [ ] `./gradlew assembleDebug` succeeds locally
