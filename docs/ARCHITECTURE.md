# How Cookbook Recipes fits together

A single Android module (`app`), package `io.github.stephenjoy98.recipes`, in Kotlin with Jetpack Compose and
Material 3. No dependency injection, no navigation library, no database: a small page stack, singletons (`object`s)
holding state as `StateFlow`s, and one folder of JSON and files per recipe.

```
app/src/main/java/io/github/stephenjoy98/recipes/
├── RecipesApp.kt        Application: starts prefs, the store and background jobs
├── store/               Recipe (data + JSON), RecipeStore (folders on disk), Quantities, Pictures
├── imports/             Importer (links, pictures, PDFs, text), WebRecipe (JSON-LD), HtmlText, RecipeText
├── cloud/               Optional Firebase backup: FirebaseGate, Account, Backup, SyncWorker
├── data/                Prefs (settings) and the changelog parser
├── update/              Self-update from GitHub releases
└── ui/                  Screens; Theme.kt feeds the prefs to app-common's AppTheme; Common.kt only RecipeImage and ReadingDialog

app-common/              Git submodule (https://github.com/stephenjoy98/app-common), Gradle module :common:
                         theme, settings tiles, About parts, apps list, every ic_* icon, shared by all the apps
```

## Pages

`ui/MainActivity.kt` keeps a stack of `Page` keys (a sealed interface: Recipe, Edit, Original, Settings, Backup,
About, Changelog, Features, Updates) in `rememberSaveable`. `open(page)` pushes, back pops (predictive back). To add
a screen: add a `Page`, give it a key in `Page.key()` / `Page.fromKey`, and draw it in the `when` in `MainActivity`.

## Shared code (app-common)

The theme (`AppTheme`, `LocalExpressive`, `spatialSpring`), settings tiles (`SettingsGroup`, `SettingRow`,
`NewBadge`), About parts (`AboutCard`, `LinkRow`, `FeaturesCard`, `CreditsCard`, `MadeWith`), the apps list and
`SwipeSnackbarHost` come from app-common, package `io.github.stephenjoy98.common`. Its icons merge into this app's
`R.drawable` because `android.nonTransitiveRClass=false`. Change them there (see its README), then update the
submodule here.

Haptics: app-common's `haptics` package. Buttons use `onClick = tapped { … }` (TAP; `tapped(Haptic.SELECT)` for chips
and radio rows; `tapped(Haptic.WARNING)` for what opens Delete, `tapped(Haptic.REJECT)` for Delete and Discard),
`TipIconButton(…, kind = …)` (favourite: ON/OFF), tick boxes `switched { … }`, outcomes `Haptics.play(…)` (save and
backup/restore CONFIRM, failures REJECT, an import that finished reading DONE). `SettingRow` and the About parts buzz
by themselves. There's no switch: it follows the phone's touch feedback setting. Since 1.7.0, by app-common's
`docs/HAPTICS.md`: the servings buttons play `STEP` (`EDGE` at their ends), ticking an ingredient `Haptics.toward(done,
of)` (DONE for the last), unticking `OFF`; `ProgressHaptics` beside the update download bars and `IndeterminateHaptics`
in `ReadingDialog`.

## Saving a recipe

1. A share intent (`ACTION_SEND` / `SEND_MULTIPLE`: text, images, PDF) or the Add sheet becomes an `ImportRequest`.
2. `Importer` turns it into a draft: `fromLink` downloads the page (browser user agent), keeps `page.html` as the
   original and up to 3 pictures, and reads schema.org `Recipe` JSON-LD (`WebRecipe`) or else the page text
   (`HtmlText` → `RecipeText`); `fromImages` runs ML Kit text recognition on the phone; `fromPdf` renders up to 12
   pages with `PdfRenderer` and reads them the same way; `fromText` splits by headings.
3. The draft (`Drafts`) opens `EditScreen` for review. Nothing is saved until the person taps Save.
4. `RecipeStore` writes `filesDir/recipes/<id>/recipe.json` (atomically) and its pictures/originals under `files/`;
   pictures are re-encoded to ≤ 1600 px JPEG with EXIF rotation (`Pictures`).

## Adding a feature

1. Code it (mockup approved first for UI).
2. Add a line to `FEATURES` in `ui/AboutScreen.kt`, a CHANGELOG entry with a version bump, README.
3. New settings go in a `SettingsGroup` tile (`tile(highlight = true)` + `SettingRow(new = true)` while it is new).
4. Add smoke-test taps in `tools/emulator-smoke.sh`.

## Storage

- `filesDir/recipes/<id>/`: `recipe.json` + `files/` (pictures, originals).
- SharedPreferences `recipes`: theme, wallpaper colours, expressive, backup choices and times, deletions waiting
  for the backup, update channel.
- Firestore (only with Backup on): `users/{uid}/recipes/{id}` = `{j: recipe JSON, u: updatedAt}` and
  `users/{uid}/files/{id}__{name}__{n}` chunks ≤ 900 KB. Rules in `firestore.rules` (owner only).

## Background jobs (WorkManager)

- `backup` (periodic, 6 h to weekly, Wi-Fi only if chosen) and `backup-now` (`cloud/SyncWorker`).
- `update-check` (every 6 h) and `update-check-now` on app open (`update/UpdateWorker`).

## Tests and checks

- `app/src/test/.../ParsersTest.kt`: JSON-LD, page text, OCR text, quantities, entities.
- `./gradlew assembleDebug testDebugUnitTest` locally; CI builds debug + release, runs the tests and an emulator
  smoke test (`tools/emulator-smoke.sh`) whose screenshots go to the `ci-screenshots` branch.

## Dock, What's new and winter (1.4.0)

The first page and Settings share app-common's `AppDock` (home tab on the left, Settings on the right, as in every
app), drawn by `MainActivity` over the page stack; pages leave `LocalDockInset` free at the bottom. What's new after
an update is app-common's short `WhatsNewSheet`, reading the bundled CHANGELOG.md with app-common's `Changelog`.
The winter theme is app-common's `winter` package: `ProvideSnow` in the theme, `Snowfall()` over the app and
the Winter switch in Settings → Look and feel; `RecipeCard` carries its own `snowCap` (seeded by the recipe's id).
A new version's notes (Updates page and update sheet) are app-common's `UpdateNotes` (1.7.0).

Since 1.8.0 Settings has app-common's Localization page (`LocalizationScreen` in `ui/SettingsScreen.kt`, `LocalizationTiles`):
`Localization.init` in `RecipesApp`, `SharedSettings.pull` in `MainActivity.onStart`, `SharedSettingsProvider` in the manifest.
Every full date shown goes through `Dates.show` (`formatPublished` in `ui/EditScreen.kt`); what's stored stays ISO. Every bottom
sheet is app-common's `AppSheet`, and the update download's feel is `DownloadHaptics` (page and sheet).

Since 1.7.3 the small building blocks (`MaterialIcon`, `TipIconButton`, `BackButton`, `PageScaffold`, `WideAlertDialog`,
`SectionHeader`, `EmptyState`) are app-common's `ui/Basics.kt`; `ui/Common.kt` keeps only this app's `RecipeImage` and
`ReadingDialog`.

## Settings as a tree

The first page is app-common's `SettingsTree`, which decides the order in every app. All of it is in `ui/SettingsScreen.kt`:
`SettingsScreen`: the account (app-common's `SignInRow` or `SignedInRow`; `AccountScreen` and `BackupScreen` are its `AccountPage` and `BackupPage`), Look and
feel (`LookScreen`), Updates, About. A new setting goes on the page it belongs to, or a new `section(…)` with its own `Page` in `MainActivity`; never as a tile on the first page.
