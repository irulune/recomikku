<div align="center">

<img width="140" src="./.github/readme-images/app-icon.png" alt="" />

# Recomikku

**Read your manga, and always know what to read next.**

[**Download for Android**](https://getrecom.vercel.app/download)

</div>

Recomikku is an unofficial fork of [Komikku](https://github.com/komikku-app/komikku) with recommendations from [Recom](https://getrecom.vercel.app) built in.

## What's different

- **For you first**: the app opens on a cinematic screen with a rotating billboard, a numbered top shelf and more picks based on your library and taste. Tap a title to preview it and find it on your sources.
- **Guided setup**: welcome, taste setup (genres, art styles, tropes), storage, permissions, and a dedicated **Sources & extensions** step with smooth animations.
- **Sources in Settings**: browse/extension management lives under **Settings → Browse** while **Explore** keeps search and discovery fast.
- **Native Profile & Recom account**: sign in or sign up in the app, view real account stats, taste chips, recently read titles, cloud library, and run manual full sync from the native Profile screen.
- **Automatic launch sync**: while signed in, Recomikku syncs your library (including unstarted favorites) and non-incognito reading history to Recom/Supabase at app launch, and imports exact-match cloud titles when installed sources match.
- **Tablet & reader polish**: floating rounded capsule navigation dock on tablets, width-aware `MangaHero` (`BoxWithConstraints`), wrapping `FlowRow` rating bar, skeleton loading, and a revamped reader overlay.
- **Recom look**: open-book icon, navy and gold dark theme, rounded covers, dynamic release changelogs, and a simpler four-tab layout (`For you`, `Library`, `Explore`, `More`).

Everything else comes from Komikku: sources through extensions, library categories, downloads, trackers, backups and a configurable reader. The app ships with no content and no pre-installed third-party extensions.

## Install

1. Get the APK from the [download page](https://getrecom.vercel.app/download) or [Releases](https://github.com/recomik/recomikku/releases/latest).
2. Open it and allow your browser to install apps.

Requires Android 8.0 or newer. If Android refuses to install an update over an older build, back up first (More, Data and storage), uninstall, install the new one and restore.

## Privacy

The For you tab sends your library's genres and AniList IDs to `getrecom.vercel.app`. While signed in, Recomikku automatically syncs your library titles (including unstarted favorites), non-incognito reading history, chapter progress, and ratings to your Recom account (hosted on Supabase), and stores only session cookies locally (never your password). The setup, search, and metadata views load covers and info from AniList. Official CI releases build **without** `-Pinclude-telemetry`. Full details: [`PRIVACY.md`](./PRIVACY.md).

## Build

```sh
./gradlew assemblePreview
```

APKs are written to `app/build/outputs/apk/preview/`. Every push to `master` publishes a release via `.github/workflows/recomikku.yml`.

## Legal & Documentation

- [`PRIVACY.md`](./PRIVACY.md) — Privacy Policy (data stored locally, Recom/Supabase sync, AniList, permissions)
- [`TERMS.md`](./TERMS.md) — Terms of Use
- [`LEGAL.md`](./LEGAL.md) — Legal Notice, no-content disclaimer, trademarks, warranties & liability limits
- [`DMCA.md`](./DMCA.md) — Copyright & DMCA Takedown Notice
- [`SECURITY.md`](./SECURITY.md) — Vulnerability disclosure policy
- [`THIRD_PARTY_NOTICES.md`](./THIRD_PARTY_NOTICES.md) — Open-source attributions & external service credits
- [`LICENSE`](./LICENSE) — Apache License, Version 2.0

## AI disclosure

**Q: Is there any AI involved?**

A: Yes, this project is vibe coded with myself reviewing all the code and type checks it, if you are considering not to install, contribute, or interact with this project. you are welcome. AI generated code does not always mean slop, it is efficiency.

## Credits and license

Built on [Komikku](https://github.com/komikku-app/komikku), [TachiyomiSY](https://github.com/jobobby04/TachiyomiSY) and [Mihon](https://github.com/mihonapp/mihon). Licensed under [Apache 2.0](./LICENSE). Not affiliated with those teams.
