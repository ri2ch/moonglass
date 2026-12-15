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
- First CI run (`49673661797`) was green in 1m14s for the pre-signing commit.
- Keystore generated (RSA 4096, 10,000 days) and all four Actions secrets are present.
- The signing/stable-release run is pending at the time of writing; this entry will be
  corrected if it fails.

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
