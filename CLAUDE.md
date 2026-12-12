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
- **Logo (final, user 2026-12-12): the user's own image `docs/design/logo-source.jpg`** (a green cookbook at an
  angle, fanned pages, cream fork and spoon, red bookmark on #1C1C1C; the user generated it themselves). Use the image
  itself, not a redraw. `tools/make_launcher_icon.py` keys out the background, scales the book by 0.76 into the
  66 dp safe circle and writes `res/mipmap-*/ic_launcher_foreground.png` + `ic_launcher_monochrome.png` (themed icons:
  one colour, parts at different alpha so the detail stays: cover/spine/ribbon 1.0, page lines 0.72, dark green hinge
  and board edge 0.42, pages 0.38, fork and spoon cut out; the user asked for the pages and the dark green line,
  2026-12-12, see `themed-icon-before-after.png`), `mipmap-anydpi-v26/ic_launcher.xml`, the background colour
  `#1C1C1C`, `docs/design/icon-256.png` (for stephenjoy98/apps) and `icon-preview.png`. Rerun it if the logo changes.
  The earlier drawn options (A, B, C, B2–B8: `logo-*.png/svg`, `logo*.py`) are kept in docs/design for reference only.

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
