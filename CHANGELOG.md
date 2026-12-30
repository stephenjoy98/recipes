# Changelog

Everything that changes in Cookbook Recipes, newest first. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow
[Semantic Versioning](https://semver.org/).

## [1.8.0] - 2026-12-30

### Added

- **Localization** in Settings: choose how dates are written (2028-01-31 to start with, or 31 Jan, 2028 and others). The
  recipe's dates follow: when it was published and when you saved it. "Same in all my apps" keeps the choice the same in
  my other apps on this phone.

### Changed

- **Stronger vibrations**, and you feel a sheet coming up from the bottom and every step of an update's download, with
  a buzz when it's ready or if it fails.
- **Swiping back** keeps the page solid under your finger and darkens the one behind; a tap right after counts at once.

## [1.7.3] - 2026-12-29

### Fixed

- A tap right after going back no longer presses something on the page you just left.
- The search box lets go when the keyboard is hidden, so the keyboard doesn't come back by itself.

### Changed

- The bottom bar's tabs get narrower on narrow screens so they always fit.

## [1.7.2] - 2026-12-28

### Changed

- **More of what happens can be felt**: a buzz when an update that downloaded by itself is ready, ticking a step off
  feels like a switch going on or off, and removing a picture from a recipe gives the "deleted" buzz.

## [1.7.1] - 2026-12-28

### Added

- **More to feel**: a click for each picture as you swipe through a recipe's, and when you choose which updates to get.

## [1.7.0] - 2026-12-28

### Changed

- **A new version's notes sit in a box of their own** on the Updates page and in the update card: a little lighter than the
  card, with headings and bullets, and a scrollbar when they're long.
- **Snow settles on your recipe cards** too, each its own drift, and it now follows the phone: tilt it and the snow drifts
  that way; past 60° part of it slides off the card and part falls.
- **Vibration, by Google's guides**: good news rises (saved, backed up), and nothing buzzes on phones that can only buzz.
  Ticking off ingredients clicks a little firmer each time, with a flourish when the last one is ticked. The servings
  buttons tick like a dial and knock at the end. Downloading an update ticks at each tenth, and reading a recipe ticks softly
  while it works.

## [1.6.2] - 2026-12-28

### Changed

- **Text boxes have a background** now, the same in all my apps.

## [1.6.1] - 2026-12-27

### Fixed

- **App icons in About are up to date**: when one of my apps gets a new icon, the list shows it the next time you open About. It
  could take a week.

## [1.6.0] - 2026-12-23

### Changed

- **The account page is the same in all my apps**: your picture, name and email at the top, then Backup, and Sign out on its own.
- **So is the Backup page.** Storage now has a bar for the whole phone, and counts all of the app: recipes, pictures, originals
  and its other files.
- The last backup says when in the same way everywhere: the time today, the day this week, the date before that.

### Removed

- The Vibration switch in Look and feel. Buttons and switches always give their buzz now, unless touch feedback is off in your
  phone's own settings.

## [1.5.0] - 2026-12-23

### Changed

- **Settings is one short page** of sections instead of a long list, in the same order in all my apps: your account first, then
  Look and feel, and Updates and About last.
- Tap Sign in with Google at the top of Settings to turn on the backup. Signed in, your picture and name are there, with
  Backup and Sign out behind them.

## [1.4.0] - 2026-12-22

### Added

- A winter theme: snow falls slowly in front of the pages and settles in a drift of its own on top of every card,
  chip and button. It's on by itself from December to February; Settings → Look → Winter turns it off or on.

### Changed

- A floating dock at the bottom, the same in all my apps: Recipes · Settings, with Recipes always on the left and Settings
  always on the right. Settings moved there from the profile menu, and Add recipe sits just above the dock.
- What's new after an update is short: each change in a few words, newest first; All the notes shows them in full.

## [1.3.0] - 2026-12-15

### Changed

- **Material 3 expressive everywhere**: single choices (Theme, Ingredients · Steps and the backup frequency) are connected button groups: separate
  buttons, the chosen one filled and fully round, corners that morph with a little bounce. Pages and other moving
  parts animate on Material 3 expressive springs, and colours fade without bouncing.
- **Predictive back, Material 3 expressive style**: swiping back from a page shrinks it, rounds its corners and leans
  it with your finger, with the page you're going back to already showing behind it. Let go and it finishes from
  there; change your mind and it springs back.
- **Stronger vibration**: every kind of haptic now plays at full strength; taps are a light click rather than a
  faint tick.

## [1.2.0] - 2026-12-15

### Added

- Vibration: every button, switch, tab and list row now buzzes, and each kind of action has its own feel: a light
  tick for a tap, a softer one for picking from a list, a click for switching on and a low tick for switching off,
  a double click when something worked (saved, set, restored), a rising buzz before something you can't undo, a
  double thud when something failed or was deleted, and a little rising flourish when a long job finishes.
  Saving a recipe and backups or restores click twice, a finished import ends with the flourish, favourites click on
  and tick off, Delete and Discard warn first and thud, and failures thud.
  Settings → Feel → Vibration turns it off (it also follows the phone's own touch feedback setting).

## [1.1.1] - 2026-12-13

### Changed

- The list of my other apps on the About page shows straight away, even offline on a new install. It now comes from
  the same shared library as the rest of the look.

## [1.1.0] - 2026-12-13

### Changed

- **Settings look like Gmail's**: every setting is its own rounded tile, grouped under small headings, the same in
  all my apps.
- **Filled icons** with rounded corners everywhere, instead of outlines, the same in all my apps. The favourite
  button shows an outlined heart until you tap it.
- Under the hood: the look all my apps share (theme, settings tiles, About page, icons) now comes from one shared
  library, app-common, so they stay alike.

## [1.0.0] - 2026-12-12

### Added

- **Recipes**: a searchable library of your recipes as cards with their cover picture, filtered by favourites and tags.
- **Save from any app**: share a link to a recipe site, screenshots or photos, a PDF, or some text to Cookbook
  Recipes. Links are read from the recipe data the page publishes (title, author, published date, pictures,
  servings, time, ingredients and steps), or from its text; pictures and PDFs are read with on-device text
  recognition.
- **Add recipe**: paste a link, pick photos or screenshots, take a photo, open a PDF, or type it in.
- **Review before saving**: every imported recipe opens prefilled so you can fix the title, pictures and cover,
  author, published date, servings, time, tags, source, ingredients, steps and notes.
- **Recipe page**: pictures, author and date, the source link, Ingredients and Steps, a servings stepper that scales
  the amounts, tick-off ingredients and steps, notes, keep the screen on, share as text, edit and delete.
- **Original**: the page as it was saved, the PDF, or the pictures, kept with each recipe.
- **Backup** to your own Google account with Firebase: back up now or automatically (every 6 or 12 hours, daily or
  weekly), pictures and originals included or not, only on Wi-Fi, and restore with a preview.
- Settings (theme, colours from your wallpaper, Material expressive), About with my other apps, and updates from
  GitHub releases (stable, new features only, or beta).
