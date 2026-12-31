# Security Policy

## Supported Versions

| Version | Supported |
| :--- | :---: |
| `1.x` (`main`) | ✅ |
| `< 1.0` | ❌ |

## Security Architecture Highlights

Gost Music is designed with privacy and defensive security in mind:

- **HTTPS-Only Network Policy**: `android:usesCleartextTraffic="false"`, no `WebView`, and no custom trust managers.
- **SSRF & Redirect Validation**: Custom endpoint pings, prefetching, and offline downloads validate schemes, block loopback/private/link-local/metadata/CGNAT/IPv6-local addresses, and inspect redirect hops via [`UrlSafety`](app/src/main/java/com/example/data/remote/UrlSafety.kt).
- **Offline Storage Confinement**: Local cached audio reads, writes, and deletions verify canonical paths stay strictly inside `filesDir/offline_audio`.
- **Bounded Resource Limits**: Offline downloads are capped at 50 MB (with `.part` temp cleanup on failure), API responses at 5 MB, playlist imports at 200 KB, and shared text intents at 4096 characters.
- **Backup Protection**: Cloud backups and device transfers exclude `datastore/gost_music_prefs.preferences_pb` and `offline_audio` via `backup_rules.xml` and `data_extraction_rules.xml`.
- **Playlist Export & Import Hygiene**: M3U exports strip CR/LF control characters and emit only `https://` URLs. Saved scrobbler tokens strip line breaks and avatar URIs only accept `content://` or `https://`.
- **Minimal Permissions**: Only `INTERNET`, `ACCESS_NETWORK_STATE`, and `WAKE_LOCK` are requested — no broad storage permissions and zero third-party ad/analytics SDKs.

## Reporting a Vulnerability

Please **do not** report security vulnerabilities through public GitHub issues.

Instead, please report them privately using **GitHub Security Advisories** (`Security` tab → `Report a vulnerability` on this repository).

Please include as much of the following as possible:
- Affected version or commit SHA
- Component/file involved
- Clear steps to reproduce or proof of concept
- Potential security impact and suggested remediation (if any)

We aim to acknowledge reports within **72 hours** and keep you informed while investigating and preparing a fix. Never include real personal tokens, credentials, or private user data in your report.
