<div align="center">

<img width="140" src="./.github/readme-images/app-icon.png" alt="" />

# Recomikku

**Read your manga, and always know what to read next.**

[**Download for Android**](https://getrecom.vercel.app/download)

</div>

Recomikku is an unofficial fork of [Komikku](https://github.com/komikku-app/komikku) with recommendations from [Recom](https://getrecom.vercel.app) built in.

## What's different

- **For you first**: the app opens on a cinematic screen with a rotating billboard, a numbered top shelf and more picks based on your library and taste. Tap a title to preview it and find it on your sources.
- **Guided setup**: sign in or skip, pick the genres, art styles and tropes you like, then choose storage and permissions, with smooth spring animations.
- **Recom account**: sign in or sign up with email in the app, or use AniList. Your cloud library and profile come with you.
- **Website library in the app**: while signed in, titles from your Recom library are added to the app library when an installed source has an exact title match. Use Sync to app in Cloud library to run it again.
- **Tablet layouts**: pages are centered or widened to suit large screens.
- **Explore**: search built into the app.
- **Reading sync**: while signed in, finished chapters update your Recom library and shape your picks. AniList-tracked titles match reliably; others need an exact title match. A series is marked completed when the source says it has ended and you have read the last chapter. Incognito reading is not sent.
- **Recom look**: a new open-book icon, navy and gold dark theme, rounded covers and a simpler four-tab layout.

Everything else comes from Komikku: sources through extensions, library categories, downloads, trackers, backups and a configurable reader. The app ships with no content.

## Install

1. Get the APK from the [download page](https://getrecom.vercel.app/download) or [Releases](https://github.com/irulune/recomikku/releases/latest).
2. Open it and allow your browser to install apps.

Requires Android 8.0 or newer. If Android refuses to install an update over an older build, back up first (More, Data and storage), uninstall, install the new one and restore.

## Privacy

The For you tab sends your library's genres and AniList ids to recom-psi.vercel.app (Recom's earlier address). While signed in, the titles you have read and your latest chapter are sent too. If you sign in with email, the app sends your email and password to Recom's sign-in service (hosted on Supabase) and keeps the session cookie, not your password. The setup screen loads popular covers from AniList.

## Build

```sh
./gradlew assemblePreview
```

APKs are written to `app/build/outputs/apk/preview/`. Every push to `master` publishes a release.

## AI disclosure

**Q: Is there any AI involved?**

A: Yes, this project is vibe coded with myself reviewing all the code and type checks it, if you are considering not to install, contribute, or interact with this project. you are welcome. AI generated code does not always mean slop, it is efficiency.

## Credits and license

Built on [Komikku](https://github.com/komikku-app/komikku), [TachiyomiSY](https://github.com/jobobby04/TachiyomiSY) and [Mihon](https://github.com/mihonapp/mihon). Licensed under [Apache 2.0](./LICENSE). Not affiliated with those teams.
