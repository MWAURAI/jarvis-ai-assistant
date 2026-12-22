# Releasing a new APK

Releases are fully automated by [`.github/workflows/release.yml`](../.github/workflows/release.yml).

```bash
git tag v1.0.0
git push origin v1.0.0
```

When the tag arrives, GitHub Actions:

1. Checks the tag looks like `vMAJOR.MINOR.PATCH` and derives the app version (`versionName 1.0.0`, `versionCode 10000`).
2. Runs the backend syntax check and tests.
3. Runs the Android unit tests and lint.
4. Builds the minified release APK and signs it.
5. Verifies the signature with `apksigner`.
6. Publishes a GitHub Release named **JARVIS AI v1.0.0** with:
   * `JARVIS-AI-v1.0.0.apk`
   * `JARVIS-AI-v1.0.0.apk.sha256`
   * installation and update instructions.

Watch progress under the repository's **Actions** tab. A run takes about 6–10 minutes.

Every push to `main` also runs [`ci.yml`](../.github/workflows/ci.yml) (backend tests, Android unit tests, lint and a debug APK you can download from the run's **Artifacts**).

To rebuild an existing tag, use **Actions › Release APK › Run workflow** and enter the tag.

## One-time setup: a permanent signing key

Android only installs an update over an existing app if both APKs are signed with **the same key**. Create one key, keep it safe and store it in GitHub Secrets. It must never be committed.

1. Create the key (needs a JDK, which Android Studio includes):

   ```bash
   keytool -genkeypair -v -keystore jarvis-release.jks -storetype PKCS12 \
     -alias jarvis -keyalg RSA -keysize 4096 -validity 10000
   ```

2. Encode it:

   ```bash
   base64 -w0 jarvis-release.jks > jarvis-release.jks.base64      # Linux
   base64 -i jarvis-release.jks -o jarvis-release.jks.base64      # macOS
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("jarvis-release.jks")) > jarvis-release.jks.base64   # Windows PowerShell
   ```

3. In GitHub: **Settings › Secrets and variables › Actions › New repository secret**, add:

   | Secret | Value |
   |---|---|
   | `ANDROID_KEYSTORE_BASE64` | contents of `jarvis-release.jks.base64` |
   | `ANDROID_KEYSTORE_PASSWORD` | the keystore password |
   | `ANDROID_KEY_ALIAS` | `jarvis` |
   | `ANDROID_KEY_PASSWORD` | the key password (same as the keystore password for PKCS12) |

4. Back up `jarvis-release.jks` and its password somewhere safe (a password manager). If you lose it, future versions can't update the installed app; you'd have to uninstall and reinstall.

If the secrets are missing, the workflow still produces an installable APK signed with a one-off key, and says so in the release notes. Set the secrets before you rely on in-place updates.

## Versioning

* Patch (`v1.0.1`): fixes.
* Minor (`v1.1.0`): new features.
* Major (`v2.0.0`): big changes.

`versionCode = MAJOR*10000 + MINOR*100 + PATCH`, so every newer tag installs as an update.
