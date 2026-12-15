# AGENTS.md — Moonglass

Standing contract for every session. Read this file completely before touching code.
Last project read: 2026-12-15.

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
| Tests | none |

### Repository / CI

- Repo: <https://github.com/ri2ch/moonglass> (public, branch `main`).
- `.github/workflows/build.yml`: on every push and manual dispatch, Ubuntu + Temurin 21
  with Gradle caching, installs `platforms;android-36` and `build-tools;36.0.0`, verifies
  the signing secrets, decodes `KEYSTORE_B64` into `$RUNNER_TEMP`, builds
  `assembleRelease` with `-PversionCode=<run_number>` and `-PversionName=1.0.<run_number>`,
  verifies the APK signature with `apksigner`, uploads an artifact, and updates the single
  release tagged `latest` in place.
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
- **No `INTERNET` permission** (verified).
- `<queries>` for launcher, dial, messaging, browser, image capture.
- `allowBackup="false"`; one `MainActivity` (`singleTask`, `stateNotNeeded`, portrait),
  exported, with `MAIN/LAUNCHER` and `MAIN/HOME` filters.
- Theme: translucent `Material.NoActionBar`, wallpaper shown, transparent system bars.

### Source map (all currently flat in `com.moonglass.launcher`)

| File | Lines | Role |
|---|---:|---|
| `MainActivity.java` | 957 | Builds home + drawer + sheets, app loading, search, dock, radial wiring, settings |
| `MoonView.java` | 362 | Procedural moon bitmap, glass shell, minute/hour ring, battery arc, radial overlay |
| `HomeLayer.java` | 144 | Swipe up = drawer, swipe down = shade, long-press moon = radial, long-press space = settings |
| `IconStyler.java` | 86 | Renders raw icons; three styles (original, moonstone, orb) |
| `PullDownLayout.java` | 77 | Drawer drag-down-to-dismiss |
| `GlyphRail.java` | 76 | A–Z rail with magnetic wave |
| `BackgroundView.java` | 68 | Cached starfield + nebulae bitmap, tilt drift, wallpaper mode |
| `Store.java` | 55 | SharedPreferences: pins, hidden, style, columns, wallpaper, tilt, keyboard, launch counts |
| `Runes.java` | 54 | Deterministic procedural glyph paths, cached |
| `Ui.java` | 41 | Palette, dp, glass/panel drawables, typefaces |
| `RuneDrawable.java` | 33 | Drawable wrapper for runes |
| `AppInfo.java` | 18 | App record (label, package, component, raw/styled bitmaps) |

### Behaviour today

- Home: `TextClock` (HH:mm + date), moon, glass dock (max 5 pins). Swipe up opens drawer;
  swipe down tries to open the notification shade; long-press moon opens radial app ring;
  long-press empty space opens settings.
- Drawer: full-screen overlay with search, "search the web" row, 4/5-column `GridView`,
  A–Z rail, long-press app sheet (shortcuts, pin/unpin, hide, app info, uninstall).
- Settings sheet: icon style, grid columns, background, tilt parallax, keyboard-on-open,
  hidden apps, wallpaper chooser, default-launcher shortcut.
- Learning data: launch counts in SharedPreferences (`n<component>`); pins/hidden/settings
  also in SharedPreferences (`moonglass`).
- Web search opens the user's browser via `ACTION_VIEW`; no network code in-app.

---

## 4. Baseline gap analysis (fix in phases, in this order unless told otherwise)

1. ~~**CI cannot run yet**~~ — resolved in Phase 1A: repo initialized, first build green.
2. ~~**targetSdk is 35**~~ — resolved: `targetSdk = 34`, `compileSdk = 36`. The app already
   opts into edge-to-edge via `setDecorFitsSystemWindows(false)` and applies insets manually,
   so no UI dependence on Android 15 edge-to-edge enforcement was found. Still needs a
   device pass on API 34/35/36.
3. **Learning data is in SharedPreferences, rule 4 requires SQLite.** Introduce
   `data/LearningDb` (`SQLiteOpenHelper`, plain Java) for launch counts and future
   learning signals. Simple UI preferences may remain in SharedPreferences; the Privacy
   screen must name both stores and offer erasure.
4. **No Privacy screen.** Add under `settings/`, listing every manifest permission with
   live grant state, the no-INTERNET statement, local data locations, and erase-data.
5. **Flat package / 957-line activity.** Split into `ui`, `data`, `search`, `sky`,
   `gestures`, `settings`; make `MainActivity` a thin coordinator.
6. **Performance debt** (rule 7): `GlyphRail.onDraw` allocates a `String` per letter;
   `GridAdapter` does `findViewById` on every bind; icon cache is unbounded and can reach
   ~78 MB at 3× density for 300 apps (~138 MB at 4×). Add ViewHolder, cached label strings,
   and an LRU/downsample icon cache sized to the display.
7. **No real sky layer.** `MoonView` is a decorative static rock; the time ring is real,
   but there is no computed moon phase. Build `sky/` from deterministic math (phase,
   illumination, age) before adding eclipse/meteor features. Omit what cannot be computed.
8. **Accessibility / i18n debt.** Hardcoded strings, no `strings.xml`, grid cells lack
   content descriptions. Fix as UI is touched; do not regress.
9. **Notification shade gesture is likely dead.** `expandNotificationsPanel` via reflection
   is blocked on modern Android. Either replace it with a supported affordance or remove
   the gesture; never leave a silent no-op.
10. ~~**CI robustness**~~ — resolved in Phase 1A: single `latest` release updated in place,
    Gradle cache, no `|| true` on the platform install, signature verification, and a
    stable download URL. Re-running a workflow reuses the run number, so the version stays
    the same and the asset is clobbered; acceptable for a direct-install build.
11. ~~**Release signing**~~ — resolved: JKS release key generated outside the repo, stored
    in Actions secrets, and verified with `apksigner` on every CI build. The debug key is
    only a local fallback when the signing environment is absent.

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
├── MainActivity.java          // thin coordinator: lifecycle, insets, wiring only
├── ui/                        // MoonView, BackgroundView, GlyphRail, Ui, RuneDrawable,
│                              // IconStyler, dock, drawer view, sheets' visual pieces
├── data/                      // AppInfo, AppRepository, LearningDb (SQLite), Prefs
├── search/                    // SearchEngine (filter + ranking), WebSearch
├── sky/                       // MoonPhase, TimeRing, deterministic astronomy only
├── gestures/                  // HomeLayer, PullDownLayout, RadialController
└── settings/                  // SettingsSheet, PrivacyScreen, PermissionGate
```

Rules of thumb: no class over ~300 lines; no package cycles; UI code does not query
SQLite directly; astronomy math is pure Java and unit-testable; settings/permission logic
does not live in `MainActivity`.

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
- Invent astronomical data, app statistics, or "AI" suggestions with no on-device basis.
- Move, promote, hide, or reorder the user's apps/dock/layout automatically.
- Allocate in `onDraw`, or do disk/database/prefs work in draw or bind paths.
- Ship a 1,000-line file or a flat package dump.
- Request a permission at startup, re-prompt after denial, or crash when a feature is denied.
- Leave `main` red, or claim a build is green without reading the Actions log.

---

## 9. Known issues (current, honest)

- **Verified by CI.** The pre-signing run (`49673661797`) was green in 1m14s, and the
  signing/stable-release run (`49674466932`) was green in 1m29s with `apksigner` confirming
  the release certificate. Nothing has been installed on a device from this environment.
- Local `assembleRelease` without the signing env vars still falls back to the debug key.
  That is intentional for quick local installs but must never be distributed.
- Learning data (launch counts) is in SharedPreferences, not SQLite.
- No Privacy screen; permission inventory is not surfaced in-app.
- `MainActivity` is 957 lines and every class is in one flat package.
- `GlyphRail.onDraw` allocates `String` objects each frame; `GridAdapter` calls
  `findViewById` per bind.
- Icon cache is unbounded: `raw` + `styled` ARGB_8888 at 60dp per app. With 300 apps this
  is roughly 78 MB at 3× density and ~138 MB at 4× — OOM risk on low-RAM devices.
- Moon is decorative: no computed phase/illumination, same texture at all times.
- Notification-shade swipe uses a blocked hidden API and likely does nothing on modern Android.
- No tests; lint is non-blocking; strings are hardcoded; grid lacks content descriptions.
- No `gradlew.bat` for Windows local builds; CI has Gradle caching but local builds do not.
- The GitHub CLI displays the account as `bandarnapanda-blip` while the API login and the
  actual repo owner are `ri2ch`; the `origin` remote is correct.

---

## 10. Open blockers / decisions needed from the user

1. **SQLite scope**: propose SQLite for learning data (launch counts and future signals),
   SharedPreferences only for simple UI toggles, both listed and erasable from Privacy.
2. **AndroidX**: currently absent. Treat "no third-party libraries" as including AndroidX
   (so plain `SQLiteOpenHelper`, not Room) unless told otherwise.
3. **Back up the release key** at `C:\Users\razer\moonglass-keystore\` (keystore +
   `credentials.txt`). GitHub secrets cannot be read back; if this folder and its passwords
   are lost, future updates to the installed app are impossible.
