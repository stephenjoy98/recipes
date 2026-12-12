# CLAUDE.md — Cookbook Recipes

Working notes for Claude. Read this first; it captures decisions and context from earlier sessions so work can
continue after the conversation history is compacted. README.md describes features for users; CHANGELOG.md lists
every release (once the app exists).

## The project

**Cookbook Recipes**: an Android app that keeps your recipes: their pictures, author, dates and source, imported from
shared links, PDFs, photos and screenshots, or typed in. Same owner and the **same rules as `stephenjoy98/heat-map`
and `stephenjoy98/mycopi`** (the user asked for that on 2026-12-11): mockup first, before/after pictures, SemVer,
beta/stable CI, wide dialogs, Material icons (no emoji), the shared theme, the shared About page and apps list.
Read heat-map's CLAUDE.md ("Workflow rules", "About page", "Same theme in every app", "How to work in this
environment", "Versioning", "User preferences and style") and Mycopi's for the details; copy code from them.

- Owner: **@stephenjoy98** (GitHub), based in Canada. Licence: **GPL-3.0-or-later** (LICENSE + NOTICE with heat-map's
  section 7 exception for linking Google Play services, Firebase, ML Kit and Google Identity).
- Repo: **`stephenjoy98/recipes`** is the main repo for this app (user, 2026-12-12). `main` is meant to be the default
  branch. If a session is assigned another work branch, branch from the latest `main` and open a PR into `main`.
  Commit messages end with the Co-Authored-By / Claude-Session trailers from the session's system reminder. No model
  names in commits or code.
- App name **Cookbook Recipes** (user, 2026-12-12). Planned package `io.github.stephenjoy98.recipes`, single `app`
  module, APK asset `cookbook-recipes-X.Y.Z.apk`. Add it to `stephenjoy98/apps` (`apps.json` + `icons/<id>.png`).
- Toolchain (same as heat-map/Mycopi): Kotlin 2.2.21, AGP 8.13.0, Gradle 8.14.3, compileSdk 36, targetSdk 35,
  minSdk 26, Compose BOM 2025.09.01, Material 3, WorkManager 2.10.3.

## Design status

- `docs/design/cookbook-recipes-1.0-mockup.png` (drawn by `docs/design/mock.py`, Pillow + cairosvg + npm
  `@material-design-icons/svg`): Recipes library (search, chips, 2-column cards, profile button, "Add recipe" FAB),
  Add sheet (Paste a link / Photos or screenshots / Take a photo / PDF / Type it in), review screen after an import
  ("New recipe", prefilled, Save), recipe page (hero picture, author · date, source link, chips, Ingredients/Steps
  tabs, servings stepper, tick-off ingredients, "Original"), Backup page. **Waiting for the user's approval.**
- Logo: three options in `docs/design/logo-options.png` / `logo-option-{A,B,C}.svg` (`logo.py`), 108 dp adaptive
  canvas, background #1E1F20 like the other apps, content inside the 66 dp safe circle: A open cookbook with steam
  and ribbon, B red cookbook cover with fork and spoon, C "C" monogram on a tomato. User preferred B's style (2026-12-12); six B variations in `logo-b-variations.png` (`logo_b.py`, `logo-option-B*.svg`): B original, B2 cream label + page edges, B3 teal + whisk, B4 amber + chef's hat, B5 green + steaming pot, B6 two cookbooks, B7 green cover + cream fork and spoon (centred on the cover right of the spine, user 2026-12-12; before/after `logo-b7-centred.png`) + red ribbon (`logo-b7.png`). **B8** (`logo-b8.png`, `logo_b8.py`, `logo-option-B8.svg`): the user's own reference image `logo-reference.jpg` (2026-12-12) redrawn as a vector: green book at an angle, rounded spine, fanned cream pages, cream fork and symmetrical oval spoon, red bookmark; drawn in 1024 units, scaled 0.76 into the safe circle. **Likely the final logo; waiting for the user's yes.** Then make
  `ic_launcher_foreground`/`_monochrome` vectors from the SVG and the 256 px apps.json icon (safe zone crop).

## Planned architecture (1.0)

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
