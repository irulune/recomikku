<div align="center">

<img width="140" src="./.github/readme-images/app-icon.png" alt="" />

# Recomikku

**Read your manga, and always know what to read next.**

[**Download for Android**](https://recom-psi.vercel.app/download)

</div>

Recomikku is an unofficial fork of [Komikku](https://github.com/komikku-app/komikku) with recommendations from [Recom](https://recom-psi.vercel.app) built in.

## What's different

- **For you tab**: a top pick and shelves based on your library. Tap a title to search your sources for it.
- **Recom account**: sign in from the For you tab (email or AniList) to get picks based on your Recom taste, and open Discover, Library and Profile without leaving the app.
- **Reading sync**: while signed in, finished chapters update your Recom library and shape your picks. AniList-tracked titles match reliably; others need an exact title match. A series is marked completed when the source says it has ended and you have read the last chapter. Incognito reading is not sent.
- **New default look**: rose accent, near-black dark theme, bold headings, rounder covers and a slimmer bottom bar.

Everything else comes from Komikku: sources through extensions, library categories, downloads, trackers, backups and a configurable reader. The app ships with no content.

## Install

1. Get the APK from the [download page](https://recom-psi.vercel.app/download) or [Releases](https://github.com/irulune/recomikku/releases/latest).
2. Open it and allow your browser to install apps.

Requires Android 8.0 or newer. If Android refuses to install an update over an older build, back up first (More, Data and storage), uninstall, install the new one and restore.

## Privacy

The For you tab sends your library's genres and AniList ids to recom-psi.vercel.app. While signed in, the titles you have read and your latest chapter are sent too. If you sign in, the app keeps your Recom session cookie, and your password is only entered on the Recom page.

## Build

```sh
./gradlew assemblePreview
```

APKs are written to `app/build/outputs/apk/preview/`. Every push to `master` publishes a release.

## Credits and license

Built on [Komikku](https://github.com/komikku-app/komikku), [TachiyomiSY](https://github.com/jobobby04/TachiyomiSY) and [Mihon](https://github.com/mihonapp/mihon). Licensed under [Apache 2.0](./LICENSE). Not affiliated with those teams.
