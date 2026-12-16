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

## Phase 1B — 2026-12-16

Foundation cleanup. No intentional visual changes; the only new surfaces are the Privacy and
Last crash screens.

### Changed
- Split the 957-line `MainActivity` into `ui`, `data`, `search`, `sky`, `gestures` and
  `settings`. `MainActivity` is now 362 lines; the largest file is `MoonView` at 332.
- `GlyphRail` caches its 27 glyph strings instead of allocating one per letter per frame.
- `GridAdapter` uses a ViewHolder (`setTag`), so binds no longer call `findViewById`.
- Icon storage moved out of `AppInfo` into `data/IconCache`, an `LruCache` sized to heap/8
  with `trimMemory` handling. The grid binds from the cache only; misses draw a placeholder
  and decode on one worker thread, and arrivals are coalesced into one rebind. A decode that
  fails stays a placeholder (no retry loop), and reloading the app list skips cached icons.
- Launch counts moved from `moonglass` SharedPreferences to `learning.db`
  (`SQLiteOpenHelper`). `launches(component, count)` plus a future-facing
  `sessions(package, start_ms, duration_ms)` table. `LaunchStore` keeps reads in memory,
  writes asynchronously, and imports legacy `n<component>` counts once in a transaction;
  the old keys are removed only after a successful import.
- Settings → Privacy: live manifest permission list with grant state, no-INTERNET and
  no-analytics statements, local store inventory (prefs, SQLite, crash file), and an
  "erase my data" action for learning data and the crash trace.
- `MoonglassApp` installs a crash handler that writes the last uncaught stack trace to
  `last-crash.txt`. Settings → Last crash shows it with copy and clear.
- Notification shade reflection is guarded to API < 31 and all failures are swallowed, so it
  is a silent no-op on newer Android. TODO recorded in `AGENTS.md`: replace with an
  AccessibilityService action in Phase 4.
- Added JUnit 4 tests for pure logic: `TimeRingTest` (6) and `SearchRankingTest` (5).
  CI now runs `testDebugUnitTest` before the release build.

### Verified
- CI run `49686118106` (commit `1f19ff2`) green: unit tests passed, `BUILD SUCCESSFUL`,
  release APK `1.0.11` (`versionCode 11`, `minSdk 26`, `targetSdk 34`), signature verified
  with SHA-256 `d6f0c63088f885b65c0784f933a9a92063977b360b005531ef657ffa0a163482`.
- The documentation pass was re-verified in run `49686358477` (commit `a675a8c`,
  APK `1.0.12`). The `latest` release always serves the newest green build.
- Local `assembleDebug` and `testDebugUnitTest` pass on Windows (wrapper jar invoked
  directly because there is no `gradlew.bat`).
- Release asset was refreshed in place at
  <https://github.com/ri2ch/moonglass/releases/latest/download/Moonglass.apk>.

### Not verified
- No device install or interaction test from this environment. Drawer smoothness with 300+
  apps was not profiled, and the icon cache was not stress-tested under memory pressure.
- The prefs → SQLite migration was not run against a device that actually holds legacy
  counts; the design is idempotent but unproven on real data.
- Privacy screen grant states, the crash handler, and the shade guard were not exercised on
  a device.
- Edge-to-edge/inset behavior on API 34/35/36 still needs a device pass.

### Known issues
- Moon remains decorative: no computed phase/illumination yet.
- Notification shade is a silent no-op on API 31+ until the Phase 4 AccessibilityService.
- `sessions` is schema only; no session rows are written yet.
- `LaunchStore` opens `learning.db` and runs the one-time prefs import on whichever thread
  first reads a count. That is usually the UI thread at startup; it is a single bounded
  read/write, but it has not been timed on a device with legacy counts.
- Hardcoded strings, no `strings.xml`; lint remains non-blocking.
- Local `assembleRelease` without signing env vars falls back to the debug key.

## Phase R1 — 2026-12-16

Reactor home layer. The home screen can now render the bundled CITADEL reactor page in a
WebView under the native UI, with the moon as the fallback.

### Changed
- Copied the CITADEL Reactor Stage v12 page byte-for-byte to
  `app/src/main/assets/reactor/base.html` (252,699 bytes, SHA-256
  `3597f8828a99a5f2b3283c42c0373163d37c97f274f8e3786c8fb840d008d810`). The file is
  never edited by hand.
- Added `tools/make_reactor.py`, which verifies that hash and every patch anchor exactly
  once, then generates `index.html` as UTF-8 with a BOM. The generated page adds:
  - `window.CITADEL_LOCAL = 'three/'` and `window.CITADEL_LAUNCHER = true`;
  - a shared `requestAnimationFrame` gate at 30/45/60 fps from `?q=`;
  - `devicePixelRatio` caps of 1.25 (lite) and 1.5 (balanced);
  - a 2 s FPS report plus forwarding of `onerror`, `unhandledrejection` and `console.error`
    to the `CitadelNative` bridge;
  - end-of-head CSS that hides the reactor's control panels and sets `pointer-events: none`;
  - `launcher_bridge.js` before `</body>`; it waits for `window.stage` and three drawable
    frames, then reports ready (or fails after 7 s).
- Bundled three.js r128 locally: `three.min.js` plus `EffectComposer`, `RenderPass`,
  `ShaderPass`, `CopyShader`, `LuminosityHighPassShader` and `UnrealBloomPass` in the
  original `build/` and `examples/js/` layout. The page has no CDN fallback need.
- Added the `reactor` package:
  - `ReactorLayer` owns the WebView page, the ready timeout, the error/console capture and
    the 8 s native fallback. A failed page is paused, so it cannot keep rendering behind
    the moon.
  - `ReactorWeb` creates a black, hardware-layered, non-interactive WebView with JavaScript,
    DOM storage, file access and no zoom/scrollbars/overscroll.
  - `ReactorSurface` owns the bottom-of-layout view, the ready-gated crossfade, drawer
    state, the screen-off/on receiver and the storage wipe reload.
  - `ReactorBridge` is the narrow JS interface (`ready`, `fail`, `fps`, `log`);
    `ReactorLog` is an in-memory ring of the last 30 messages and the measured fps.
  - `ReactorConfig` normalizes Lite/Balanced/Full and builds the `file://` URL.
- Settings gained Reactor on/off, Reactor quality (Lite default, then Balanced, then Full)
  and Classic moon. `Store` persists `reactor_on`, `reactor_q` and `classic_moon`.
- Last crash now shows a Reactor section: loaded yes/no, measured fps, the last 30 JS
  errors/console messages, and a Copy button.
- Privacy now lists the reactor assets, the in-memory reactor log and WebView storage.
  Erase clears launch/session data, the crash trace and WebStorage, then reloads the page
  with `wipe=1` so its in-memory state is discarded too.
- CI runs `python3 tools/make_reactor.py --check` before Gradle. `.gitattributes` pins the
  reactor tree to LF; `.gitignore` excludes `node_modules/` and `*.tgz`.
- Extracted first-run pin probing to `data/FirstRunPins` and moved the wallpaper window
  flags into `BackgroundView.applyWindowMode`, keeping `MainActivity` at 400 lines (the
  hard ceiling).

### Verified
- Local Windows `testDebugUnitTest` and `assembleDebug` pass: 16 tests (`TimeRingTest` 6,
  `SearchRankingTest` 5, `ReactorConfigTest` 5).
- `py tools/make_reactor.py --check` reports the committed `index.html` is up to date, and
  running the generator twice produces identical bytes.
- The debug APK contains `assets/reactor/index.html`, `base.html`, `launcher_bridge.js` and
  all seven three.js files.
- The working `base.html` SHA-256 matches the source copy in `Downloads`.
- GitHub Actions run `49692778334` (commit `2626bdf`) green: the reactor patch check passed,
  `testDebugUnitTest` passed (16 tests), the release APK `1.0.16` (`versionCode 16`) was
  built, and `apksigner` confirmed certificate SHA-256
  `d6f0c63088f885b65c0784f933a9a92063977b360b005531ef657ffa0a163482`. The same run
  published the new `latest` APK (1,055,782 bytes).

### Not verified
- No device install or interaction test. WebView/WebGL startup, the 30/45/60 fps pacing,
  the DPR caps, the ready/fallback paths, pause/resume on screen off, renderer-crash
  recovery, the crossfade and the storage wipe have not run on a device.
- Reactor performance on low-end devices, memory use and battery impact are unknown.
- The page's optional network diagnostics cannot connect (no INTERNET permission); the
  resulting errors are expected to stay in the local reactor log.

### Known issues
- The reactor log is memory-only: lost on process death and cleared when the page reloads.
- Privacy erasure of WebView storage is implemented but untested on a device.
- The hide CSS targets the Stage v12 panel IDs; a future asset refresh must update it.
- The reactor defaults to on, so a WebView renderer starts with the launcher. Startup cost,
  memory and battery use have not been measured.
- `MainActivity` is exactly at the 400-line hard ceiling; the next phase should extract
  another host group.
