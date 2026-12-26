# Third-Party Notices & Attributions

Recomikku is distributed under the [Apache License, Version 2.0](./LICENSE) and builds on open-source software created by many contributors. All trademarks and copyrights belong to their respective owners.

---

## Upstream Projects

| Project | License | Repository |
|---------|---------|------------|
| **Komikku** | Apache-2.0 | https://github.com/komikku-app/komikku |
| **TachiyomiSY** | Apache-2.0 | https://github.com/jobobby04/TachiyomiSY |
| **Mihon** | Apache-2.0 | https://github.com/mihonapp/mihon |

Recomikku is an unofficial fork and is not affiliated with or endorsed by any upstream team.

---

## Major Open-Source Libraries

Full version declarations live in [`gradle/libs.versions.toml`](./gradle/libs.versions.toml), [`gradle/sy.versions.toml`](./gradle/sy.versions.toml), and [`gradle/mihon.versions.toml`](./gradle/mihon.versions.toml). Key dependencies include:

- **Jetpack Compose & Material 3** (AndroidX) — Apache-2.0
- **Kotlin, Coroutines & Kotlinx Serialization** (JetBrains) — Apache-2.0
- **Voyager** (navigation) — MIT
- **Coil 3** (image loading) — Apache-2.0
- **OkHttp** (networking & DNS-over-HTTPS) — Apache-2.0
- **SQLDelight** (database) — Apache-2.0
- **SQLCipher** (database encryption) — BSD-style (Zetetic)
- **Injekt** (dependency injection) — MIT
- **QuickJS** (JS engine for sources) — MIT
- **moko-resources** (localization) — Apache-2.0
- **FlagKit** (country flag assets) — see `flagkit/`
- **RxJava 1** (`source-api` extension compatibility) — Apache-2.0
- **JUnit 5, Kotest, MockK** (testing) — EPL-2.0 / Apache-2.0

---

## External Services & APIs

- **Recom** (`https://getrecom.vercel.app`) — recommendations & optional cloud library sync
- **Supabase** (`https://supabase.com`) — authentication & database backend used by Recom
- **AniList** (`https://anilist.co`) — GraphQL metadata, covers, search, and optional tracking
- Optional user-configured trackers (MyAnimeList, Kitsu, MangaUpdates, Bangumi, Shikimori, MangaDex, Kavita, Komga, Suwayomi)

Each external service is governed by its own terms of service and privacy policy.

---

If you believe an attribution is missing or inaccurate, please open an issue at [`https://github.com/recomik/recomikku/issues`](https://github.com/recomik/recomikku/issues).
