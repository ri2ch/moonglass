# Changelog

## Phase 1A — 2026-12-15

Repository, signing, and CI.

### Changed
- Initialized the public repo at <https://github.com/ri2ch/moonglass>.
- Added a proper `.gitignore` for Gradle outputs, local config, IDE files, APKs, and
  signing material.
- Set `targetSdk` to 34 (kept `compileSdk` 36).
- Added release signing from CI secrets (`KEYSTORE_B64`, `KEY_ALIAS`,
  `KEYSTORE_PASSWORD`, `KEY_PASSWORD`); the keystore lives outside the repo at
  `C:\Users\razer\moonglass-keystore\`.
- Workflow now caches Gradle, decodes the keystore into `$RUNNER_TEMP`, builds with the
  run number as `versionCode` (`versionName` = `1.0.<run>`), verifies the APK signature,
  and updates a single release tagged `latest` in place.
- Stable install link:
  <https://github.com/ri2ch/moonglass/releases/latest/download/Moonglass.apk>

### Verified
- Pre-signing CI run `49673661797` green in 1m14s.
- Signing/stable-release CI run `49674466932` green in 1m29s.
- `apksigner` confirmed the release certificate:
  `CN=Moonglass, OU=Moonglass, O=Moonglass, L=Unknown, ST=Unknown, C=US`,
  SHA-256 `d6f0c63088f885b65c0784f933a9a92063977b360b005531ef657ffa0a163482`.
- Release `latest` is the only release, contains `Moonglass.apk` (677,166 bytes), and the
  stable download URL returns HTTP 200 after redirects.
- Keystore generated (RSA 4096, 10,000 days) and all four Actions secrets are present.

### Not verified
- No device install or launch test from this environment.
- Edge-to-edge/inset behavior on API 34/35/36 after the `targetSdk` change.
- Local Windows `assembleRelease` signing (no `gradlew.bat`; CI is the verified path).

### Known issues
- Learning data still lives in SharedPreferences, not SQLite.
- No Privacy screen yet.
- `MainActivity` is 957 lines; classes are still in one flat package.
- Drawer performance and icon memory still need the Phase 1B work.
- Moon is decorative; no computed phase yet.
