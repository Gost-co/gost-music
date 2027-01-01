# Releasing Gost Music

Everything is automated: pushing a `v*` tag runs the **Release APK** workflow, which tests the
project, builds an APK, verifies its signature and attaches it to a GitHub Release together with
`SHA256SUMS.txt`.

## Why the download is sometimes called `gost-music-debug.apk`

The asset name reflects how the build was signed:

| Signing key configured | Build | Asset name |
|---|---|---|
| Yes | `assembleRelease`, signed with your key | `gost-music.apk` |
| No | `assembleDebug` (AGP test key) | `gost-music-debug.apk` |

Without a key, GitHub Actions generates a **fresh throwaway key on every run**. That has two
consequences: the file has to be named `…-debug.apk` so nobody mistakes it for a production build,
and Android treats each build as a *different app publisher*, so installing a new version over an
older one fails with “App not installed” until the old one is uninstalled.

Configure a stable key once and both problems disappear.

## One-time setup: create a release keystore

Run this on your own machine (never commit the file, never paste the passwords into chat):

```bash
keytool -genkeypair -v \
  -keystore gost-music-release.jks \
  -alias gost \
  -keyalg RSA -keysize 4096 -validity 10950 \
  -storepass 'CHOOSE_A_STORE_PASSWORD' \
  -keypass 'CHOOSE_A_KEY_PASSWORD' \
  -dname "CN=Gost Music, O=Gost-co, C=NP"

# base64 for the repository secret (single line)
base64 -w0 gost-music-release.jks > gost-music-release.jks.b64
```

Keep `gost-music-release.jks` and its passwords somewhere safe. **If you lose them you can never
ship an update to existing installs** — those users would have to uninstall first.

## Add the four repository secrets

Settings → Secrets and variables → Actions → *New repository secret*, or with the GitHub CLI:

```bash
gh secret set KEYSTORE_BASE64  < gost-music-release.jks.b64
gh secret set STORE_PASSWORD   --body 'CHOOSE_A_STORE_PASSWORD'
gh secret set KEY_PASSWORD     --body 'CHOOSE_A_KEY_PASSWORD'
gh secret set KEY_ALIAS        --body 'gost'
```

Nothing else changes: the workflow detects the secrets and switches to a release-signed
`gost-music.apk` on the next tag.

## Cutting a release

```bash
# 1. bump app/build.gradle.kts: versionCode +1, versionName = the new version
# 2. move the CHANGELOG "Unreleased" entries into a "## [x.y.z] - YYYY-MM-DD" section
# 3. land the bump on main through a pull request
git tag -a vX.Y.Z -m "Gost Music vX.Y.Z"
git push origin vX.Y.Z
# 4. the workflow publishes the release; rewrite the notes if you want them user-facing:
gh release edit vX.Y.Z --notes-file notes.md
```

## Verifying a download

```bash
sha256sum -c SHA256SUMS.txt          # checksum against the release asset
apksigner verify --print-certs gost-music.apk   # signer certificate (Android build-tools)
```

The release workflow also prints the certificate of every uploaded APK under
**Verify APK signature** in the job summary.
