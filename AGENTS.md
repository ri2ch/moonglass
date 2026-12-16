# AGENTS.md — Moonglass

Standing contract for every session. Read this file completely before touching code.
Last project read: 2026-12-16.

---

## 1. Vision

The most original, polished launcher ever shipped. Look: glass, moon rock and alien
technology. Minimal and calm. The home screen is a living glass moon surrounded by an
alien-glyph time ring. It is not a grid of icons.

---

## 2. Hard rules

1. **Plain Java, no third-party libraries unless I approve. Min SDK 26, target SDK 34.**
2. **Every phase must end with a green GitHub Actions build.** After each change, push,
   wait for the run, read the logs, and fix failures yourself until green. Never leave
   `main` broken.
3. **Never rearrange the user's layout by itself.** Suggestions may glow, but nothing moves.
4. **Privacy is a feature.** The main build has **NO INTERNET permission**, no analytics,
   no trackers. All learning data stays on the device in a local SQLite database. Add a
   **Privacy screen** listing exactly which permissions are granted.
5. **Request every permission lazily**, only when the user first uses the feature that
   needs it, with a one-line explanation. If denied, the feature hides gracefully. Never crash.
6. **Never invent data.** If something needs a table (eclipses, meteor showers), compute
   it or omit it. Do not make numbers up.
7. **Performance:** no allocation in `onDraw`, cache bitmaps, drawer scrolling must hold
   60fps with 300 apps.
8. **Keep files small and organized in packages** (`ui`, `data`, `search`, `sky`,
   `gestures`, `settings`). No 1,000-line files.
9. After each phase, write a short `CHANGELOG.md` entry and a **"Known issues"** list.
   Be honest about anything untested.

### How the rules translate into practice

- **No dependencies** means no AndroidX, no Kotlin, no Room, no Retrofit, no Glide, no
  analytics SDKs. Platform APIs + plain Java only. Build plugins (AGP/Gradle) are tooling,
  not app dependencies. Ask before adding anything new.
- **Green means green.** A phase is not done because it compiles locally. It is done when
  the GitHub Actions run for the pushed commit is green and the log has been read.
- **Ranking is not layout.** Sorting *search results* by relevance is fine. Auto-moving
  icons, changing columns, promoting apps on the home surface, or reordering the dock is not.
- **Privacy screen is a live audit**, not marketing copy: enumerate manifest permissions,
  show granted/denied/not-requested state from `PackageManager`, state that the app has no
  INTERNET permission, and say where local data lives. Add a local "erase my data" action.
- **Lazy permissions:** one-line explanation immediately before the system prompt, e.g.
  "Notification dots need notification access. Deny and dots stay hidden." Denial must
  hide the feature and leave no dead buttons, crashes, or repeated prompts.
- **Astronomy is computed** from deterministic math (e.g. synodic phase, Meeus-style
  algorithms) or omitted. No hardcoded eclipse/meteor tables, no fake percentages. If a
  number cannot be computed correctly on-device, do not show it.
- **Draw-loop discipline:** preallocate `Paint`/`Path`/`RectF`, cache shaders and bitmaps in
  `onSizeChanged`, no `new`, no boxing, no `String.valueOf`, no `Calendar` allocation, and
  no binder/system-service calls inside `onDraw`. Battery/time reads happen on a timer.
- **Files stay small.** Target ≤ 300 lines; 400 is a smell; 957 is debt (see baseline).
  One concern per file, one package per concern.

---

## 3. Baseline inventory (what exists today)

### Build

| Item | Value |
|---|---|
| Language | Java 17 source/target, plain Java only |
| Build system | Gradle 9.3.1 wrapper, AGP 9.1.1 (Kotlin DSL build files) |
| `applicationId` / namespace | `com.moonglass.launcher` |
| minSdk / targetSdk / compileSdk | 26 / 34 / 36 |
| Versioning | `versionCode` = GitHub run number, `versionName` = `1.0.<run>` |
| Release | signed with the project release key from CI secrets, `isMinifyEnabled = false` |
| Lint | `checkReleaseBuilds = false`, `abortOnError = false` |
| Tests | 16 JUnit 4 tests (pure logic only); `testImplementation("junit:junit:4.13.2")` is test-only and not in the APK |

### Repository / CI

- Repo: <https://github.com/ri2ch/moonglass> (public, branch `main`).
- `.github/workflows/build.yml`: on every push and manual dispatch, Ubuntu + Temurin 21
  with Gradle caching, installs `platforms;android-36` and `build-tools;36.0.0`, verifies
  the signing secrets, decodes `KEYSTORE_B64` into `$RUNNER_TEMP`, runs
  `testDebugUnitTest`, builds `assembleRelease` with `-PversionCode=<run_number>` and
  `-PversionName=1.0.<run_number>`, verifies the APK signature and package metadata with
  `apksigner`/`aapt`, uploads an artifact, and updates the single release tagged `latest`
  in place.
- Before Gradle runs, CI regenerates the reactor page with
  `python3 tools/make_reactor.py --check` and fails if `index.html` is stale.
- Stable install link:
  <https://github.com/ri2ch/moonglass/releases/latest/download/Moonglass.apk>
- Signing: JKS release key at `C:\Users\razer\moonglass-keystore\moonglass-release.jks`
  (outside the repo), alias `moonglass`, credentials in `credentials.txt` beside it.
  Certificate SHA-256: `d6f0c63088f885b65c0784f933a9a92063977b360b005531ef657ffa0a163482`.
  GitHub Actions secrets: `KEYSTORE_B64`, `KEY_ALIAS`, `KEYSTORE_PASSWORD`,
  `KEY_PASSWORD`. **Back this folder up; losing the key means no future updates.**
  Never commit the keystore, the credentials file, or any password.
- No `gradlew.bat`; local Windows builds need `bash gradlew ...` (or generate the batch
  wrapper).

### Manifest

- Permissions: `EXPAND_STATUS_BAR`, `REQUEST_DELETE_PACKAGES`.
- **No `INTERNET` permission** (verified in the manifest and by the Privacy screen).
- `<queries>` for launcher, dial, messaging, browser, image capture.
- `allowBackup="false"`; `MoonglassApp` installs the local crash recorder; one
  `MainActivity` (`singleTask`, `stateNotNeeded`, portrait), exported, with
  `MAIN/LAUNCHER` and `MAIN/HOME` filters.
- Theme: translucent `Material.NoActionBar`, wallpaper shown, transparent system bars.

### Source map (packages under `com.moonglass.launcher`)

| File | Lines | Role |
|---|---:|---|
| `MainActivity.java` | 400 | Lifecycle, insets, home clock, repository wiring, sheet hosts |
| `MoonglassApp.java` | 10 | Installs the local crash recorder before any activity |
| `data/AppInfo.java` | 12 | App record (label, package, component; no bitmaps) |
| `data/AppRepository.java` | 144 | Background app load, icon decode worker, style restyle |
| `data/IconCache.java` | 32 | `LruCache` sized to heap/8 with `trimMemory` handling |
| `data/IconProvider.java` | 9 | Icon lookup plus async miss callback |
| `data/IconStyler.java` | 82 | Raw icon render; original/moonstone/orb styles |
| `data/Store.java` | 64 | SharedPreferences: pins, hidden, look, reactor, wallpaper, tilt, keyboard |
| `data/LearningDb.java` | 90 | SQLite `launches` and `sessions(package, start_ms, duration_ms)` |
| `data/LaunchStore.java` | 99 | In-memory counts, async writes, one-time prefs migration |
| `data/CrashLog.java` | 74 | Saves/reads/clears `last-crash.txt` in app-private files |
| `data/FirstRunPins.java` | 44 | One-time dial/messaging/browser/camera pin probes |
| `ui/MoonView.java` | 364 | Procedural moon, glass shell, time ring, battery arc, radial overlay |
| `ui/DrawerController.java` | 298 | Search field, grid, A–Z rail, open/close animation, filtering |
| `ui/AppSheet.java` | 166 | Long-press sheet: shortcuts, pin, hide, info, uninstall |
| `ui/GridAdapter.java` | 81 | ViewHolder binds; async icon misses |
| `ui/Dock.java` | 74 | Glass dock from user pins, press scale |
| `ui/GlyphRail.java` | 73 | A–Z rail; cached glyph strings, no per-frame allocation |
| `ui/SheetHost.java` | 50 | One bottom sheet at a time, dim layer, animations |
| `ui/SheetUi.java` | 60 | Shared sheet rows, titles, panels |
| `ui/BackgroundView.java` | 80 | Cached starfield + nebulae, tilt drift, wallpaper/window mode |
| `ui/Ui.java` / `Runes.java` / `RuneDrawable.java` | 34/49/28 | Palette, drawables, procedural glyphs |
| `gestures/HomeLayer.java` | 134 | Swipe up/down, hold moon for radial, hold space for settings |
| `gestures/PullDownLayout.java` | 70 | Drawer drag-down-to-dismiss |
| `gestures/TiltController.java` | 52 | Smoothed accelerometer parallax |
| `gestures/RadialController.java` | 28 | Opens the moon radial for dock pins |
| `gestures/NotificationShade.java` | 24 | Guarded hidden-API shade attempt (TODO: Phase 4 AccessibilityService) |
| `reactor/ReactorLayer.java` | 286 | WebView page lifecycle, ready timeout, failure fallback |
| `reactor/ReactorWeb.java` | 45 | Locked-down non-interactive WebView (file assets, no zoom) |
| `reactor/ReactorSurface.java` | 149 | Native/reactor crossfade, drawer state, screen receiver, erase reload |
| `reactor/ReactorBridge.java` | 28 | JS bridge: ready, fail, fps, log |
| `reactor/ReactorLog.java` | 61 | In-memory ring of the last 30 reactor messages + fps |
| `reactor/ReactorConfig.java` | 35 | Quality normalization and `file://` page URLs |
| `search/SearchRanking.java` | 22 | Substring filter and ranking rules |
| `search/AppLauncher.java` | 42 | Starts apps/searches, reports failures |
| `settings/SettingsSheet.java` | 179 | Look/layout toggles, reactor, hidden apps, privacy and crash entries |
| `settings/PrivacyScreen.java` | 176 | Live permission audit, data inventory, local erasure |
| `settings/CrashScreen.java` | 137 | Last stack trace plus reactor diagnostics, copy and clear |
| `sky/TimeRing.java` | 50 | Pure ring/arc/battery math |

Tests: `sky/TimeRingTest` (6), `search/SearchRankingTest` (5) and
`reactor/ReactorConfigTest` (5), run in CI with `testDebugUnitTest`.

### Reactor asset pipeline (Phase R1)

- `app/src/main/assets/reactor/base.html` is the verbatim CITADEL Reactor Stage v12
  source (252,699 bytes, SHA-256
  `3597f8828a99a5f2b3283c42c0373163d37c97f274f8e3786c8fb840d008d810`). Never edit it.
  `tools/make_reactor.py` refuses to run if the hash or any patch anchor changes.
- `tools/make_reactor.py` writes the committed `index.html` (UTF-8 with BOM) by exact
  string replacement: the head patch (local three.js, 30/45/60 fps rAF cap, DPR cap,
  error/console/fps telemetry, storage wipe flag), end-of-head CSS (hide the HUD panels
  and set `pointer-events: none`), and `launcher_bridge.js` before `</body>`.
- `three/` holds three.js r128 `build/three.min.js` plus the six `examples/js` add-ons
  used by the page, copied from `npm pack three@0.128.0`. `node_modules` and `.tgz`
  files are never committed.
- `launcher_bridge.js` waits for `window.stage` and three drawable frames, then calls
  `CitadelNative.ready`; it calls `fail` after 7 seconds. The native side times out at
  8 seconds and keeps the moon.
- `.gitattributes` pins the reactor tree to LF so Windows and CI generate identical
  bytes.
- To update the reactor: replace `base.html`, update `BASE_SHA256` and the anchors in
  `tools/make_reactor.py`, run `py tools/make_reactor.py`, and commit both files.

### Behaviour today

- Home: `TextClock` (HH:mm + date), moon, glass dock (max 5 pins). Swipe up opens drawer;
  swipe down attempts the notification shade (silent no-op on API 31+); long-press moon
  opens the radial app ring; long-press empty space opens settings.
- Reactor: by default the home background is a full-screen WebView rendering the bundled
  CITADEL reactor page above `BackgroundView`/`MoonView`. The native layers stay until the
  page reports ready, then crossfade. A failure or an 8 s silence keeps the moon and is
  logged under Settings → Last crash. Reactor quality is Lite (default, 30 fps, dpr 1.25),
  Balanced (45 fps, dpr 1.5) or Full (60 fps, no dpr cap); "Classic moon" disables the
  WebView.
- Drawer: full-screen overlay with search, "search the web" row, 4/5-column `GridView`,
  A–Z rail, long-press app sheet (shortcuts, pin/unpin, hide, app info, uninstall).
- Settings sheet: icon style, grid columns, background, reactor on/off and quality,
  Classic moon, tilt parallax, keyboard-on-open, hidden apps, wallpaper chooser,
  default-launcher shortcut, Privacy audit, Last crash.
- Learning data: launch counts in SQLite (`learning.db`), migrated once from the old
  `n<component>` SharedPreferences keys; pins/hidden/settings stay in `moonglass` prefs.
- Privacy: permissions read live from the manifest + `checkSelfPermission`; states the app
  has no INTERNET permission and no analytics; lists prefs, SQLite, crash file, reactor
  assets, the in-memory reactor log and WebView storage; offers local erasure of launch
  counts, sessions, the crash trace and reactor web storage.
- Crash: `MoonglassApp` records the last uncaught stack trace to `last-crash.txt`; Settings →
  Last crash shows it with copy/clear, plus reactor loaded/fps and the last 30 JS messages.
- Icons: styled icons live in a heap/8 `LruCache`; misses decode on one worker thread and
  refresh the grid when ready.
- Web search opens the user's browser via `ACTION_VIEW`; no network code in-app.

---

## 4. Baseline gap analysis (fix in phases, in this order unless told otherwise)

1. ~~**CI cannot run yet**~~ — resolved in Phase 1A: repo initialized, first build green.
2. ~~**targetSdk is 35**~~ — resolved: `targetSdk = 34`, `compileSdk = 36`. The app already
   opts into edge-to-edge via `setDecorFitsSystemWindows(false)` and applies insets manually,
   so no UI dependence on Android 15 edge-to-edge enforcement was found. Still needs a
   device pass on API 34/35/36.
3. ~~**Learning data was in SharedPreferences**~~ — resolved in Phase 1B: `data/LearningDb`
   (plain `SQLiteOpenHelper`) holds `launches(component, count)` and the future-facing
   `sessions(package, start_ms, duration_ms)` table. `data/LaunchStore` keeps reads in
   memory, writes on one background thread, and imports legacy `n<component>` prefs once in
   a transaction; keys are removed only after a successful import. Layout prefs stay in
   `moonglass`, and the Privacy screen names both stores and offers erasure.
4. ~~**No Privacy screen**~~ — resolved in Phase 1B: Settings → Privacy reads the manifest
   permission list and live grant state, states the no-INTERNET/no-analytics position, lists
   prefs/SQLite/crash storage, and erases local learning data plus the crash trace.
5. ~~**Flat package / 957-line activity**~~ — resolved in Phase 1B: classes live in `ui`,
   `data`, `search`, `sky`, `gestures`, `settings`; `MainActivity` is 400 lines (exactly the
   hard ceiling, so the next extraction is due) and the largest file.
6. ~~**Performance debt**~~ — resolved in Phase 1B: `GlyphRail` caches its 27 glyph strings,
   `GridAdapter` uses a ViewHolder, and icons live in a heap/8 `LruCache` with
   `onTrimMemory` handling and background decode for misses. No device frame-time
   measurement was possible from this environment.
7. **No real sky layer.** `sky/TimeRing` now owns the ring/arc/battery math and is unit
   tested, but `MoonView` is still a decorative static rock: no computed phase,
   illumination or age. Build that deterministic math before eclipse/meteor features.
8. **Accessibility / i18n debt.** Hardcoded strings, no `strings.xml`; grid cells now have
   content descriptions, but cells and rows still need a localization pass.
9. ~~**Notification shade gesture is dead**~~ — mitigated in Phase 1B: the reflection call
   is guarded to API < 31 and every failure is swallowed, so it is a silent no-op rather
   than a crash. **TODO (Phase 4): replace it with an AccessibilityService action, requested
   lazily with a one-line explanation.** The gesture remains until that lands.

10. ~~**CI robustness**~~ — resolved in Phase 1A: single `latest` release updated in place,
    Gradle cache, no `|| true` on the platform install, signature verification, and a
    stable download URL. Re-running a workflow reuses the run number, so the version stays
    the same and the asset is clobbered; acceptable for a direct-install build.
11. ~~**Release signing**~~ — resolved: JKS release key generated outside the repo, stored
    in Actions secrets, and verified with `apksigner` on every CI build. The debug key is
    only a local fallback when the signing environment is absent.
12. ~~**No reactor home layer**~~ — resolved in Phase R1: the bundled CITADEL page runs in a
    bottom WebView with a build-time patch pipeline, native fallback, lifecycle pauses and
    reactor diagnostics. The page is visual only (`pointer-events: none`); it cannot move
    apps or receive touches. Device WebGL performance and the fallback path still need a
    real install pass.

---

## 5. Phase protocol

Every phase follows this sequence:

1. **State the plan** in one short paragraph: goal, files to add/change, risks.
2. **Implement in small files** in the correct package. No drive-by rewrites.
3. **Build and test locally when possible** (`bash gradlew assembleDebug`); otherwise push
   early so CI is the compiler.
4. **Push, wait, read logs:**
   ```bash
   git add -A
   git commit -m "phase-N: <what changed>"
   git push origin main
   gh run list --limit 3
   gh run watch <run-id>
   gh run view <run-id> --log-failed
   ```
   Fix failures and repeat until green. Do not report success without a green run.
5. **If main goes red and two fix attempts fail**, revert to the last green commit and
   report honestly. Never leave `main` broken.
6. **Document:** add a short `CHANGELOG.md` entry (phase, date, what changed, what was
   verified, what was not) and update the "Known issues" list below.
7. **Privacy check:** if a permission or data store was added, the Privacy screen must
   already list it in the same phase. If not, the phase is incomplete.
8. **Performance check:** grep the diff for `new ` inside `onDraw`/`onBindViewHolder`/
   `getView`, and for prefs/database reads on the UI thread in scroll paths.

### Definition of done

- [ ] GitHub Actions green for the pushed commit; logs read.
- [ ] `CHANGELOG.md` entry written; known issues updated.
- [ ] No new dependency; no INTERNET permission; no analytics.
- [ ] New permissions are lazy, explained, and reflected in the Privacy screen.
- [ ] No allocation added to draw/bind paths.
- [ ] Files are in the right package and reasonably small.
- [ ] Untested device behaviour is called out explicitly.

---

## 6. Target architecture

```
com.moonglass.launcher
├── MainActivity.java          // coordinator: lifecycle, insets, home clock, sheet wiring
├── MoonglassApp.java          // installs the crash recorder before any activity
├── ui/                        // MoonView, BackgroundView, GlyphRail, Ui, Runes,
│                              // RuneDrawable, DrawerController, GridAdapter, Dock,
│                              // AppSheet, SheetHost, SheetUi
├── data/                      // AppInfo, AppRepository, IconCache, IconProvider,
│                              // IconStyler, Store, LearningDb, LaunchStore, CrashLog,
│                              // FirstRunPins
├── reactor/                   // ReactorLayer, ReactorWeb, ReactorSurface, ReactorBridge,
│                              // ReactorLog, ReactorConfig
├── search/                    // SearchRanking, AppLauncher
├── sky/                       // TimeRing (computed moon phase next)
├── gestures/                  // HomeLayer, PullDownLayout, TiltController,
│                              // RadialController, NotificationShade
└── settings/                  // SettingsSheet, PrivacyScreen, CrashScreen
```

Rules of thumb: target ≤300 lines per class, 400 is the hard ceiling; no package cycles;
UI code does not query SQLite directly; astronomy math is pure Java and unit-testable;
settings/permission logic does not live in `MainActivity`.

---

## 7. Design language (keep it consistent)

- Palette: lunar aqua `#8FF5E4`, amber `#FFC27A`, void `#05060B`, text `#E9ECF4`,
  dim `#99C9CCD6`. Glass = translucent white gradients with 1dp white strokes.
- Type: `sans-serif-thin` for large time/display, `sans-serif-light` for labels,
  `monospace` for instrumentation, metadata, and glyph captions. Letter-spaced caps for
  small headers.
- Materials: glass shell, moon rock, etched alien instrumentation. Avoid stock Material
  surfaces, bright primary colors, icon-grid density, and playful bounce.
- Motion: slow, breathing, orbital. Drawer 200–260 ms, sheets 140–220 ms, press scale 0.88.
  Haptics: `CLOCK_TICK` for scrub, `LONG_PRESS` for holds.
- Copy: lowercase, calm, technical. No exclamation marks, no growth/engagement language.

---

## 8. Do not

- Add the `INTERNET` permission, analytics, crash reporting, ads, or trackers.
- Add third-party or AndroidX dependencies without explicit approval.
- Hand-edit `app/src/main/assets/reactor/base.html` or the files under
  `assets/reactor/three/`; changes go through `tools/make_reactor.py`.
- Invent astronomical data, app statistics, or "AI" suggestions with no on-device basis.
- Move, promote, hide, or reorder the user's apps/dock/layout automatically.
- Allocate in `onDraw`, or do disk/database/prefs work in draw or bind paths.
- Ship a 1,000-line file or a flat package dump.
- Request a permission at startup, re-prompt after denial, or crash when a feature is denied.
- Leave `main` red, or claim a build is green without reading the Actions log.

---

## 9. Known issues (current, honest)

- **Verified by CI, not by device.** Phase R1 code run `49692070748` (commit `47885a3`) was
  green: `make_reactor --check` passed, `testDebugUnitTest` passed (16 tests), signed APK
  `1.0.14` (`versionCode 14`, `targetSdk 34`), certificate SHA-256
  `d6f0c63088f885b65c0784f933a9a92063977b360b005531ef657ffa0a163482`. Nothing has been
  installed or exercised on a device from this environment. A docs-only follow-up may
  publish a higher build number.
- Historical Phase 1B record: run `49686118106` (commit `1f19ff2`) was green with APK
  `1.0.11`; the docs follow-up (`a675a8c`) was green in run `49686358477` (`1.0.12`).
- The SQLite migration was built and reviewed but has not run on a device that actually
  holds old `n<component>` counts. The transaction-then-remove order is idempotent; this is
  untested against a real prefs file.
- Drawer smoothness with 300+ apps and the LRU cache under memory pressure were not measured
  (no device or profiler). Bind allocations are gone and icon memory is bounded, but "60fps"
  is not proven.
- `LaunchStore` opens `learning.db` and runs the one-time legacy import on the thread that
  first reads a count (usually the UI thread at startup). It is a single bounded operation,
  but its cost with real legacy counts is untested.
- An icon whose decode throws stays a placeholder for that process run; it is intentionally
  not retried, and there is no visual error state for it.
- Privacy screen grant states cannot distinguish "never requested" from "denied" for a
  normal permission, so it reports "not granted" instead of guessing.
- The crash screen shows the last uncaught trace only; it does not capture ANRs or native
  crashes. The handler has not been exercised by a real crash on a device.
- Notification shade is intentionally a silent no-op on API 31+. **TODO (Phase 4):**
  replace it with an AccessibilityService action, requested lazily with a one-line
  explanation.
- The `sessions` table exists but nothing writes session rows yet; it is schema for later
  phases.
- Local `assembleRelease` without signing env vars still falls back to the debug key.
- Moon is decorative: no computed phase/illumination. The reactor is the visual home layer
  when enabled; "Classic moon" falls back to the decorative `MoonView`.
- The reactor pipeline is verified only by unit tests, local builds and CI asset checks.
  WebGL creation, the 30/45/60 fps caps, DPR caps, pause/resume, the 8 s fallback, the
  storage wipe and the crossfade have not run on a device.
- The reactor log is an in-memory ring (last 30 lines). It is lost on process death and is
  cleared when the page reloads; it is not persisted with the crash trace.
- The reactor page writes save data to WebView storage. Privacy erases it with
  `WebStorage.deleteAllData()` and reloads the page with `wipe=1`; that path is untested on
  a device.
- The reactor page may log errors for optional network features (its vitals/websocket path)
  because the app deliberately has no INTERNET permission. Those errors stay in the local
  reactor log.
- The hide CSS targets the panel IDs present in Stage v12. If the upstream page adds new
  visible panels, `tools/make_reactor.py` must be updated before the next asset refresh.
- The reactor defaults to on, so a WebView renderer starts with the launcher. Startup cost,
  memory and battery use have not been measured.
- Hardcoded strings; no `strings.xml`; lint is non-blocking; grid cells have content
  descriptions, but rows still need a localization pass.
- No `gradlew.bat` for Windows local builds; local builds invoked the wrapper jar directly.
- The GitHub CLI displays the account as `bandarnapanda-blip` while the API login and the
  actual repo owner are `ri2ch`; the `origin` remote is correct.
- JUnit 4.13.2 is a test-only dependency and is not packaged in the APK.

---

## 10. Open blockers / decisions needed from the user

1. ~~**SQLite scope**~~ — decided and implemented in Phase 1B: SQLite for learning data
   (launch counts and future sessions), SharedPreferences only for layout toggles, both
   listed and erasable from Privacy.
2. **AndroidX**: still absent. Treat "no third-party libraries" as including AndroidX (so
   plain `SQLiteOpenHelper`, not Room) unless told otherwise. JUnit is test-only.
3. **Back up the release key** at `C:\Users\razer\moonglass-keystore\` (keystore +
   `credentials.txt`). GitHub secrets cannot be read back; if this folder and its passwords
   are lost, future updates to the installed app are impossible.
4. **Device pass wanted:** install the newest build from the `latest` release, confirm drawer
   scrolling, the migration keeps launch ordering, Privacy reads the live permission list,
   and a forced crash appears in Last crash with a working Copy button. Also confirm the
   reactor renders, reports fps in Last crash, pauses when the screen turns off, falls back
   to the moon when "Classic moon" is on, and that Privacy → erase reloads a fresh reactor.
