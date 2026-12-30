# Cookbook Recipes

An Android app for keeping your recipes: their pictures, author, dates and source. Share a link, a PDF, a photo or a
screenshot to it from any app and it reads the recipe for you, keeping the original. Back up to your Google account
with Firebase.

## Features

- Save recipes shared from any app: links to recipe sites, screenshots, photos, PDFs or text.
- Reads the recipe for you (the page's recipe data, or on-device text recognition) and lets you check it before
  saving; keeps the original page, PDF or pictures.
- Cook from it: scale the servings, tick off ingredients and steps, keep the screen on.
- Search, favourites and tags.
- Optional backup to your own Google account (Firebase), including pictures and originals.

- A different vibration for each kind of action (tap, choose, switch on or off, saved, warning, failed, import
  finished), from app-common's haptics engine, by Google's guides: ticking off ingredients builds up to the last one,
  the servings buttons tick like a dial, downloads and imports tick while they work. It follows your phone's touch
  feedback setting.
- Settings as rounded tiles, light and dark themes, colours from your wallpaper and Material expressive, the same
  look as the owner's other apps.
- Updates itself from GitHub releases (stable, new features only, or beta), with the new version's notes in a box that scrolls; About lists the owner's other apps.
- **Settings**: one short page of sections, each with a page of its own, in the same order in all my apps: your account
  (backup, sign out), Look and feel, Localization, Updates, About.
- **Localization**: how dates are written (2028-01-31, 31 Jan, 2028 and four more), the same in all my apps on the
  phone if you like.
- **Dock**: a floating dock at the bottom, the same in all my apps: Recipes · Settings.
- **Winter**: from December to February snow falls over the pages and settles on the cards, your recipe cards
  too, and slides off when you tilt the phone (Settings → Look and feel → Winter turns it off or on).

## Privacy

Your recipes stay on your phone. Things leave it only when:
- you share or paste a **link**: the page is downloaded from that site to read the recipe;
- you turn on **Backup**: recipes (and, if you choose, their pictures and originals) go to your own Google account's
  Firebase storage, readable only by you;
- the app **checks for updates** or lists **other apps** on About: it reads public files from GitHub.

With **Same in all my apps** on (Settings → Localization), the date format you chose can be read by other apps on this
phone, so my other apps can use the same one. That is all it shares: nothing about your recipes or your account.
Text in photos, screenshots and PDFs is read on the phone (ML Kit, on-device); nothing is sent for that.

## Install

Download `cookbook-recipes-X.Y.Z.apk` from [Releases](https://github.com/stephenjoy98/recipes/releases). Android 8.0
or later. Every change is in [CHANGELOG.md](CHANGELOG.md).

## Build

JDK 17 and the Android SDK (platform 36):

```sh
git clone --recurse-submodules https://github.com/stephenjoy98/recipes.git
./gradlew assembleDebug testDebugUnitTest
```

The look shared by the owner's apps (theme, settings tiles, About page, icons) comes from the
[app-common](https://github.com/stephenjoy98/app-common) submodule; after a plain clone run `git submodule update --init`.
Backup works only in builds with `app/google-services.json` (CI writes it from the `GOOGLE_SERVICES_JSON` secret);
without it the app builds and Backup says it isn't set up.

How the code fits together: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). How to change it:
[CONTRIBUTING.md](CONTRIBUTING.md). The approved design is in [`docs/design`](docs/design).

## Licence

Made by [@stephenjoy98](https://github.com/stephenjoy98). GNU GPL 3.0 or later (see LICENSE and NOTICE);
third-party parts in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
