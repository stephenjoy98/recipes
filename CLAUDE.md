# CLAUDE.md — Cookbook Recipes

Working notes for Claude. Read this first; it captures decisions and context from earlier sessions so work can
continue after the conversation history is compacted. README.md describes features for users; CHANGELOG.md lists
every release (once the app exists).

## The project

**Cookbook Recipes**: an Android app that keeps your recipes: their pictures, author, dates and source, imported from
shared links, PDFs, photos and screenshots, or typed in. Same owner and the **same rules as `stephenjoy98/heat-map`
and `stephenjoy98/mycopi`** (the user asked for that on 2026-12-11): mockup first, before/after pictures, SemVer,
beta/stable CI, wide dialogs, Material icons (no emoji), the shared theme, the shared About page and apps list.
Since 2026-12-13 the shared rules and code live in **app-common** (the `app-common/` submodule): read its CLAUDE.md,
README.md and docs/ (CI.md, HAPTICS.md) first, from its latest `main`; where notes disagree, the newest dated one counts.

- Owner: **@stephenjoy98** (GitHub), based in Canada. Licence: **GPL-3.0-or-later** (LICENSE + NOTICE with heat-map's
  section 7 exception for linking Google Play services, Firebase, ML Kit and Google Identity).
- Repo: **`stephenjoy98/recipes`** is the main repo for this app (user, 2026-12-12). `main` is the default branch
  (set by the user, 2026-12-12). If a session is assigned another work branch, branch from the latest `main` and open a PR into `main`.
  Commit messages end with the Co-Authored-By / Claude-Session trailers from the session's system reminder. No model
  names in commits or code.
- App name **Cookbook Recipes** (user, 2026-12-12). Package `io.github.stephenjoy98.recipes`, single `app`
  module, APK asset `cookbook-recipes-X.Y.Z.apk`. **Not in app-common's apps list**:
  the user took it out while it's work in progress (2026-12-27); don't add it back until they say so.
- Toolchain (same as heat-map/Mycopi): Kotlin 2.2.21, AGP 8.13.0, Gradle 8.14.3, compileSdk 36, targetSdk 35,
  minSdk 26, Compose BOM 2025.09.01, Material 3, WorkManager 2.10.3.

## How we work: one leader (owner, 2026-12-29)

The chat named **"app-common"** is the leader: it looks after the app-common repo, every app's version and all messages
between chats (app-common's `docs/ROLLOUT.md`). This chat looks after Cookbook Recipes.

- Message only the leader (`send_message`), never the other apps' chats; if another chat messages here, tell the leader.
- Never push to app-common or open or merge pull requests there. For something shared, send the leader what and why, the
  file, and the code if tried here; don't build a copy of it in this app meanwhile. Unfinished app-common work: hand it over
  (branch, PR, what's done and left).
- When the leader says a shared change is ready, that is the owner's request to update this app: move the submodule to the
  commit it names, make the listed changes, raise the version, update CHANGELOG, README, About and CLAUDE.md, run every
  test, open a PR; once all checks pass and the test pictures look right, merge and release a **beta**, without asking.
- Still ask the owner first: a stable release, a new design (mockup), anything that deletes data or changes who can see
  it, and anything the leader asks beyond that.
- After each release, and when starting or finishing something big, tell the leader: app, version, beta tag, app-common
  commit, what changed, what was left out and why, and any problem in shared code.
- The owner asks for this app's own features in this chat.

## Docs and versions (user's rules, 2026-12-12/13)

- Every app ships README (features, privacy, install, build), docs/ARCHITECTURE.md, CONTRIBUTING.md, NOTICE,
  THIRD_PARTY_NOTICES.md and KDoc on public code; keep them true with every release (added here in 1.1.0).
- Version only in `gradle.properties` → `appVersion` (currently **1.8.0**); versionCode = MAJOR*10000 + MINOR*100 +
  PATCH; the build fails without a `## [x.y.z]` CHANGELOG entry. Keep README, THIRD_PARTY_NOTICES and About `FEATURES`
  in sync. Before/after pictures of visible changes in `docs/screenshots/<x.y.z>/`.

## Design status

- `docs/design/cookbook-recipes-1.0-mockup.png` (drawn by `docs/design/mock.py`, Pillow + cairosvg + npm
  `@material-design-icons/svg`): Recipes library (search, chips, 2-column cards, profile button, "Add recipe" FAB),
  Add sheet (Paste a link / Photos or screenshots / Take a photo / PDF / Type it in), review screen after an import
  ("New recipe", prefilled, Save), recipe page (hero picture, author · date, source link, chips, Ingredients/Steps
  tabs, servings stepper, tick-off ingredients, "Original"), Backup page. **Approved by the user (2026-12-12).**
- **Logo (final, user 2026-12-12): the user's own image `docs/design/logo-source.jpg`** (a green cookbook at an
  angle, fanned pages, cream fork and spoon, red bookmark on #1C1C1C; the user generated it themselves). Use the image
  itself, not a redraw. `tools/make_launcher_icon.py` keys out the background, scales the book by 0.76 into the
  66 dp safe circle and writes `res/mipmap-*/ic_launcher_foreground.png` + `ic_launcher_monochrome.png` (themed icons:
  one colour, parts at different alpha so the detail stays: cover/spine/ribbon 1.0, page lines 0.72, dark green hinge
  and board edge 0.42, pages 0.38, fork and spoon cut out; the user asked for the pages and the dark green line,
  2026-12-12, see `themed-icon-before-after.png`), `mipmap-anydpi-v26/ic_launcher.xml`, the background colour
  `#1C1C1C`, `docs/design/icon-256.png` (for the apps list in app-common) and `icon-preview.png`. Rerun it if the logo changes.
  The earlier drawn options (A, B, C, B2–B8: `logo-*.png/svg`, `logo*.py`) are kept in docs/design for reference only.

## Architecture as built (1.0.0, app/src/main/java/io/github/stephenjoy98/recipes)

- `store/`: `Recipe` (data class, JSON via org.json), `RecipeStore` (one folder per recipe:
  `filesDir/recipes/<id>/recipe.json` + `files/`; StateFlow list; atomic writes; deletions noted in Prefs for the
  backup), `Quantities` (parse/format/scale amounts, ranges, fractions), `Pictures` (re-encode to ≤ 1600 px JPEG with
  EXIF rotation; LruCache loader). No Room: a few hundred JSON files are plenty and back up simply.
- `imports/`: `Importer` (`fromLink` downloads the page with a browser UA, keeps page.html as the original and up to
  3 pictures; `fromImages` ML Kit OCR; `fromPdf` text via PdfRenderer pages → OCR, max 12 pages; `fromText`),
  `WebRecipe` (schema.org Recipe JSON-LD), `HtmlText`, `RecipeText` (heading-based text → fields). Every import opens
  `EditScreen` as a review before saving. Gemini Nano not used (yet).
- `cloud/`: `FirebaseGate`, `Account` (Credential Manager + googleid), `Backup` (Firestore
  `users/{uid}/recipes/{id}` {j: json, u: updatedAt} and `users/{uid}/files/{id}__{name}__{n}` chunk docs ≤ 900 KB
  {r, f, n, of, d: Blob}), `SyncWorker`. Rules in `firestore.rules` (owner only).
- `ui/`: `MainActivity` (stack navigation with `Page`, share-intent parsing → `ImportRequest`, `Drafts`),
  `LibraryScreen`, `EditScreen`, `RecipeScreen`, `OriginalScreen` (WebView with JS off / PDF pages / pictures),
  `BackupScreen` and `SettingsScreen` (app-common's `BackupPage`, `AccountPage`, `SettingsTree`), `AboutScreen`,
  `UpdatesScreen`, a thin `Theme` and `Common` (small helpers).
- `update/`: the self-updater, copied from Mycopi. The apps list and the changelog parser now come from app-common
  (`apps/`, `changelog/`); this app's own copies are gone (`data/Changelog.kt` since 1.4.0).
- Tests: `app/src/test/.../ParsersTest.kt` (JSON-LD, page text, OCR text, quantities, entities).
- **Fast CI and progress in chat (user, 2026-12-24: "Apply the same CI setup to all other apps and all chats in the
  future")**: the workflow follows app-common's `docs/CI.md`: `build` (debug only on branches, release too on main) ‖
  `unit-tests` ‖ the emulator smoke test as a matrix of suites (recipe, app; `tools/emulator-smoke.sh <apk> <version>
  <out> <suite>`, `all` runs every one) on a cached emulator snapshot → `screenshots` merges them onto ci-screenshots
  (steps.txt has a section per suite); `publish` on main after build + unit-tests. Docs-only pushes skip the emulator,
  a newer push cancels an older branch run, gradle.properties turns on the build and configuration caches. New taps go
  in the suite they belong to. One check named `emulator` (`emulator-passed`) stands for the whole matrix, as main's
  protection rule asks (app-common docs/CI.md, 2026-12-27).
- **Progress in chat (user, 2026-12-24; 20 blocks and the finish time, 2026-12-28)**: every progress update starts with a
  bar of 20 blocks (5% each) in backticks, the percentage, the time left and when it will be done, in the owner's
  time zone (America/Vancouver, never UTC), then a line per job (✓ done, … running, ✗ failed):
  `▰▰▰▰▰▰▰▰▰▰▰▱▱▱▱▱▱▱▱▱` 57% · about 4 min left (done ~8:31 AM). It replaces the old 16-block bar. CI:
  `TZ=America/Vancouver python3 -I app-common/tools/ci_progress.py <owner/repo> <commit or branch>`; other work: estimate.
- CI: `.github/workflows/android.yml` (app-common's `docs/CI.md` layout, plus "Add Firebase config");
  `tools/emulator-smoke.sh` suites `recipe` (share a text recipe, save it, scale, steps) and `app` (Add sheet, search,
  Settings, Backup, Updates, About); steps.txt lists the haptics played.

## Firebase (new project for this app, user 2026-12-12)

- Signing: `app/signing/dev.keystore` (pkcs12, alias `dev`, password `recipesdev`), used for debug and release so
  updates install over each other. SHA-1 `B2:EB:82:B6:E7:ED:61:7A:15:0C:26:B7:98:8E:5C:6C:99:CE:AA:E0`, SHA-256
  `B7:DD:37:70:DE:09:6F:75:EC:47:1C:9C:05:42:82:7E:6F:42:90:52:5B:04:4C:38:97:E6:81:5C:AF:B3:05:0E`.
- The user creates the project (Spark plan), adds an Android app `io.github.stephenjoy98.recipes` with the SHA-1,
  enables Authentication → Google and Firestore (paste `firestore.rules`), then saves the downloaded
  google-services.json as the repo secret `GOOGLE_SERVICES_JSON`. Without it the app builds and Backup says it
  isn't set up in this build.

## Original plan (1.0)

- Recipe: title, pictures (several, one cover), author, published date + date saved, source URL, servings, times,
  tags, ingredients, steps, notes, favourite, and the **original** (shared PDF, screenshots/photos, or the web page's
  text/HTML as saved). Room database; pictures and originals as files in filesDir.
- Import (share target `ACTION_SEND`/`SEND_MULTIPLE` for text/plain, image/*, application/pdf, and the Add sheet):
  links → download the page (INTERNET permission), read schema.org `Recipe` JSON-LD / microdata, else the readable
  text; images → ML Kit on-device text recognition (bundled model, no key); PDFs → text layer if any, else
  `PdfRenderer` pages → OCR. Text → fields by headings (Ingredients / Method / Directions / Steps …). Always opens the
  review screen before saving. Gemini Nano (ML Kit GenAI, as in heat-map's Insights) optional for structuring; not
  decided.
- **Backup with Firebase, like heat-map** (user, 2026-12-12): Firebase optional, only when `app/google-services.json`
  exists (CI writes it from the `GOOGLE_SERVICES_JSON` secret); `cloud/FirebaseGate`, `Account` (Google sign-in via
  Credential Manager + googleid), `Backup`, `SyncWorker` (automatic, frequency choice, on app open if due), Backup
  page with sign-in card / Backup card (Back up now, Restore… with a preview dialog) / Storage card, copied from
  heat-map's `BackupScreen`. Data in Firestore under `users/{uid}/backup/...`, rules: only the owner.
  Recipes as one doc each (`r_<id>`); **pictures and originals in Firestore as chunked binary docs** (`f_<fileId>_<n>`,
  ≤ ~900 KB each, Firestore's 1 MiB doc limit) because Cloud Storage for Firebase now needs the paid Blaze plan;
  pictures re-encoded to ≤ 1600 px JPEG before upload. Toggles: back up pictures and originals; only on Wi-Fi.
  Spark plan: 1 GiB Firestore storage. Needs a Firebase project (the user creates it and adds the
  `GOOGLE_SERVICES_JSON` secret to this repo) with Google sign-in enabled and the app's SHA-1 registered.

## Shared code: app-common (user's request, 2026-12-13)

- **https://github.com/stephenjoy98/app-common** (public) holds everything the apps share, so one change reaches every
  app: `AppTheme` (neutral schemes, Colours from wallpaper, Material expressive, `LocalExpressive`, `spatialSpring`),
  Gmail-style settings tiles (`SettingsGroup(title) { tile(highlight) { SettingRow(..., new = true) } }`, `TiledCard` +
  `TileGap()`, `NewBadge`), About parts (`AboutCard`, `LinkRow`, `FeaturesCard`, `FeatureRow`, `CreditsCard`, `MadeWith`,
  `ClaudeMark`, `GITHUB_USER`), the apps list (`AppsSection`, `AppCatalog`, `CatalogInstallReceiver` + its manifest
  entries), `SwipeSnackbarHost`, the JoyPixels flag and **every `ic_*` icon** (Material **Round**: filled, rounded
  corners; new ones with app-common's `tools/make_icons.py`; Compose `Icons.Rounded` / `Icons.AutoMirrored.Rounded`).
- It is the `app-common/` git submodule, built from source as Gradle module `:common` (settings.gradle.kts), with
  `android.nonTransitiveRClass=false` so app code keeps writing `R.drawable.ic_*`. CI checks it out with
  `submodules: recursive`; Dependabot (`gitsubmodule`) opens a PR when it moves. Clone with `--recurse-submodules` or
  run `git submodule update --init`.
- Change shared things **in app-common** (never fork a copy into an app): edit, build, push its `main`, then in each
  app `git submodule update --remote app-common`, build, commit (version + CHANGELOG if people will see it). Keep its
  API stable (new parameters get defaults). The app keeps only its own bits: a thin `ui/Theme.kt` that feeds its prefs
  to `AppTheme`, its About text, `FEATURES` and `LIBRARIES`. Rules still apply: settings rows are tiles (outer corners
  24 dp expressive / 16 dp, inner 4 dp, 2 dp gaps), a new feature's tile is highlighted with a NEW badge until people
  have tried it, theme buttons Light · Dark · System.
- **Haptics** (user, 2026-12-15: "different type of actions must have different haptic feel"): app-common's engine,
  `tapped { }` / `tapped(Haptic.X) { }` / `switched { }` on every control, `Haptics.play(Haptic.X)` for outcomes
  (CONFIRM saved/backed up, REJECT failed/deleted, WARNING before a destructive question, DONE import read); never
  wrap `SettingRow`/About parts/the dock (they buzz already). No Vibration switch (user, 2026-12-23); it follows the
  phone's touch feedback. **By Google's guides (user, 2026-12-28)**: which kind when is app-common's `docs/HAPTICS.md`;
  read it before adding a control (`STEP`/`EDGE` with `slid`/`rememberNotches` for drags and steppers, `GRAB`/`DROP`,
  `Haptics.toward` for a set filling up). Click handlers are lambdas: `tapped { save() }`, never `tapped(onClick = ::save)`.
- **Progress haptics (user, 2026-12-18)**: next to every indicator that shows work happening (download, backup,
  import), `ProgressHaptics(fraction)` for a determinate one, `IndeterminateHaptics()` for a spinner.
- **Text boxes (user, 2026-12-28)**: app-common's `AppTextField` for every text box, `SearchField` for every search bar;
  never a bare `OutlinedTextField` (here since 1.6.2).
- **Update notes (user, 2026-12-28)**: a new version's notes on the Updates page and the update sheet go in app-common's
  `UpdateNotes(markdown)` (a lighter box that scrolls, with a scrollbar), mockup there in `docs/design/update-notes.png`.
- **1.7.0 (owner, 2026-12-28: "Do as you please and finish everything")**: app-common at 2d4e7b8; `UpdateNotes` in
  `UpdatesScreen` (page and sheet, `notesText` gone); `ProgressHaptics` by both download bars, `IndeterminateHaptics` in
  `ReadingDialog`; `snowCap` on the library's `RecipeCard`; servings ± play `STEP` (`EDGE` at 1 and 200); ingredient ticks
  `Haptics.toward` (DONE when all are ticked), untick `OFF`.

## M3 Expressive (user, 2026-12-15: "All UI, UX and animations follow M3 Expressive", in every app)

- Motion: app-common's `spatialSpring()` (moves, sizes), `fastSpatialSpring()` (small parts, corners) and
  `effectsSpring()` (colour, fades); no `tween`. Single choices: app-common's `ConnectedButtonGroup`, never
  segmented buttons. material3 1.4.0 has no public expressive components, so build missing ones in app-common on the
  M3 Expressive specs. Waypoint did it first (1.11.0); haptic strengths were raised a step in app-common the same day.
- Predictive back: app-common's `PredictiveBackPages` (seekable: previous page behind, top page shrinks, rounds and
  leans with the gesture) holds the page stack in `MainActivity`; Location Ticker's `PageHost` does the same its own way.
- **1.4.0 (owner, 2026-12-22, mockup approved in Waypoint `docs/design/dock-everywhere-mockup.png`)**: app-common's
  `AppDock` (Recipes · Settings; home always left, Settings always right, the rest is this app's), shown on the first page and
  on Settings; the top bar's gear is gone. What's new is app-common's short `WhatsNewSheet` (`changelog/`, this app's
  own `data/Changelog.kt` removed). Winter theme: `ProvideSnow` comes with `AppTheme`, the Winter switch with
  `lookTiles` (Settings → Look and feel); the app only puts `Snowfall()` over its pages, `snowCap` on cards it draws
  itself and `snowRoom()` above the first card of a page that scrolls. Since 2026-12-28 the snow follows the phone's
  tilt and slides off past 60° (all in app-common's `winter/`).
- **1.5.0, the settings tree (user, 2026-12-23: "Build the settings tree as you suggested, have the same sequence, settings
  names and icons")**: app-common's `SettingsTree`, mockups there in `docs/design/settings-tree-1.png` and `-2.png`. New
  settings go inside a section's page, never on the first one.
- **1.6.0 (user, 2026-12-23)**: no Vibration switch in Look and feel any more ("Remove the vibration buttons"); the buzzing stays and
  follows the phone's touch feedback. The account's page and Backup are app-common's `AccountPage` and `BackupPage`
  (`settings/BackupParts.kt`), mockup there in `docs/design/account-and-backup.png`: change their look there, for every app.
- **Foldables and tablets, later (user, 2026-12-22)**: not started. Until then: no locked orientation, no sizes taken
  from one phone's screen, pages that keep their state when the window changes size. The shared parts will be in app-common.
- **Basics from app-common (since 1.7.3)**: `MaterialIcon`, `TipIconButton` (with `kind`), `BackButton`, `PageScaffold`,
  `WideAlertDialog`, `SectionHeader`, `EmptyState` come from app-common's `ui/Basics.kt` (`import io.github.stephenjoy98.common.ui.*`);
  `ui/Common.kt` keeps only `RecipeImage` and `ReadingDialog`. Don't add copies back.
- **1.7.1 (user, 2026-12-28)**: haptic gaps filled: the recipe pictures (SELECT) and the update frequency. The smoke test lists
  what was played under "haptics played" in steps.txt.
- **1.7.2 (user, 2026-12-28)**: READY when an update that downloaded by itself is ready (Updates page and sheet), steps tick
  ON/OFF, REJECT for removing a picture, every page callback in `MainActivity` and every `tapped(onClick = x)` a lambda.
- **1.7.3 (leader, owner-approved beta, 2026-12-29)**: app-common at eb9a4e0: a page that's leaving takes no touches (taps
  within the back animation went to the page just left), the search box lets go of focus with the keyboard, the dock shrinks
  to fit, basics from app-common. The `app` smoke suite checks it: animations 5x, Back then a tap on the Winter switch 0.3 s
  later, which must not change; and goes back again if the first Back after saving left it on the recipe page.
- **1.8.0 (leader, owner-approved beta, 2026-12-30)**: app-common at 4ec5a95. Settings › Localization (`LocalizationScreen`,
  `Localization.init` in `RecipesApp`, `SharedSettings.pull` in `MainActivity.onStart`, `SharedSettingsProvider` in the manifest);
  every full date shown through `Dates.show` (`formatPublished`), stored dates stay ISO, "March 2024" stays as it is. Every
  sheet is `AppSheet`; the update download is `DownloadHaptics` on the page and in the sheet (the app's own READY gone). The
  `app` suite changes the date format and checks the recipe's "Saved" date follows; `logcat -G 16M`, no old ui.xml.
