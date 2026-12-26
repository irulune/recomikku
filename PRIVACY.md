# Privacy Policy

**Effective date:** December 25, 2026
**Last updated:** December 25, 2026
**Application:** Recomikku (`app.recomikku`, source at [`recomik/recomikku`](https://github.com/recomik/recomikku))

This Privacy Policy explains what information Recomikku collects, stores, transmits, and shares when you use the Android app and its optional Recom integration.

> **Important:** Recomikku is an open-source client. You can inspect all network calls directly in the source code. This document is provided for transparency and does not constitute legal advice.

---

## 1. Quick Summary

- **No ads, no data selling, no ad trackers.**
- **Official release builds disable Firebase Analytics & Crashlytics** (`.github/workflows/recomikku.yml` builds without `-Pinclude-telemetry`).
- **Your password is never stored on your device** — only session tokens/cookies from Supabase authentication.
- **Incognito reading is not synced** to Recom.
- **You control third-party extensions and trackers** — Recomikku ships with no manga content and no pre-installed content sources.

---

## 2. Information Stored Locally on Your Device

The following data is stored locally inside the app's private storage (SQLDelight database, SharedPreferences / DataStore, and cache) and stays on your device unless you choose to sync, back it up, or export it:

- Library entries, categories, custom metadata, tags, and chapter lists
- Reading history, read status, bookmarks, and last page read
- Downloaded chapters, cover cache, and app settings
- Tracker links (e.g., AniList, MyAnimeList, Kitsu, MangaUpdates) and OAuth tokens
- WebView data and Recom authentication session cookies (never your plaintext password)
- Sync metadata such as `recom_last_sync_at` and previously imported title keys (`recom_imported_titles`)
- Local 30-day caches for Explore genre cards, Explore results, and AniList title metadata (`recom_explore_genre_covers_v2`, `recom_explore_results_v2`, `recom_metadata_cache_v2`), cleared on pull-to-refresh (Explore) or when clearing app data

Clearing app data or uninstalling Recomikku permanently removes local data from your device.

---

## 3. Information Sent to Recom & Supabase

Recomikku connects to **Recom** (`https://getrecom.vercel.app`) and its authentication/database backend hosted on **Supabase** (`https://tctufwyzazypjzwwioip.supabase.co`).

### 3.1 When using the For you tab (signed out or signed in)
To generate recommendations, the app sends:
- **AniList IDs** of titles in your library (if linked via AniList tracking)
- **Genre tags** present in your library

### 3.2 When signed in to a Recom account
When you sign in or create an account in Recomikku:
- **Authentication:** Your email and password are sent over HTTPS directly to Supabase Auth (`https://tctufwyzazypjzwwioip.supabase.co/auth/v1/*`) to create or verify your account. Recomikku stores only the session cookie/token, not your password.
- **Automatic launch & update sync (library, history & updates):** At each app launch, when a library update finds new chapters, and when you tap **Sync library & history** on the native Profile screen, Recomikku pushes your non-incognito library titles (including favorited titles with 0 chapters read), reading history, and recently updated series (last 30 days) to `https://getrecom.vercel.app`, including:
  - Series title and AniList ID (if tracked)
  - Latest chapter number and completion status
  - Per-chapter progress (chapter number, finished flag, last page read)
- **Ratings & feedback:** When you rate a title (`1–10`) or interact with recommendation feedback, the title, AniList ID (if available), and rating/action are sent to Recom.
- **Native Profile screen:** Fetches your account email, username, taste preferences (`user_genres`, `user_art_preferences`, `user_tropes`, `user_preferences`), and cloud library status counts (`user_library`) from Supabase to display them inside the app.
- **Cloud library import:** Fetches your saved Recom cloud library titles to match against extensions you have installed locally.

Incognito reading sessions are excluded from reading sync.

Note: Recom and Supabase are operated as separate web services. Their hosting providers (Vercel and Supabase) may process standard technical metadata such as IP address, timestamps, and user-agent strings to operate, secure, and rate-limit the service.

---

## 4. Information Sent to AniList

Recomikku sends GraphQL requests to **AniList** (`https://graphql.anilist.co`) for:
- Popular/trending covers during onboarding and discovery
- In-app search and rich metadata (cover, banner, synopsis, genres, scores)
- Optional AniList account login and progress tracking (only if you sign in to AniList)

AniList processes this data under the [AniList Privacy Policy](https://anilist.co/terms).

---

## 5. Third-Party Extensions, Trackers & Services

If you install extensions, configure external trackers, enable WebDAV/sync, or open pages in the built-in WebView:

- **Extensions / Sources:** Network requests (such as IP address, headers, cookies, and search queries) are sent directly to the third-party sites accessed by extensions **you** choose to install. Recomikku does not operate or control those sites.
- **Trackers:** MyAnimeList, AniList, Kitsu, MangaUpdates, Bangumi, Shikimori, MangaDex, Kavita, Komga, and Suwayomi receive only the data you authorize when linking those accounts.
- **GitHub (App Updater):** When update checking is enabled (`-Penable-updater`), the app checks GitHub Releases (`https://api.github.com/repos/recomik/recomikku/releases`) for newer versions. GitHub may log standard request metadata (e.g., IP address and user-agent) under the [GitHub Privacy Statement](https://docs.github.com/en/site-policy/privacy-policies/github-privacy-statement).

---

## 6. Optional Telemetry

Upstream Komikku includes a `telemetry/` module for Firebase Analytics and Crashlytics behind the Gradle build flag `-Pinclude-telemetry`.

- **Official Recomikku CI releases** built by `.github/workflows/recomikku.yml` **do not** pass `-Pinclude-telemetry`, so Firebase telemetry is excluded from official APKs.
- If you install a third-party or custom build compiled with `-Pinclude-telemetry`, Firebase crash/analytics data may be collected according to Google's privacy policy.

---

## 7. Permissions Used

Recomikku requests only Android permissions required for reader, downloader, updater, and extension functionality:

- `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` — networking, sync, downloads, and sources
- `POST_NOTIFICATIONS` — download, update, and library update notifications
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` — reliable background downloads and scheduled library updates
- `REQUEST_INSTALL_PACKAGES`, `REQUEST_DELETE_PACKAGES`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION` — installing/updating app releases and user-chosen APK extensions (with user consent)

---

## 8. Data Retention, Access & Deletion

- **Local data:** You can export backups, clear history/cache, or delete all local data anytime via **Android Settings → Apps → Recomikku → Clear storage** or by uninstalling the app.
- **Signing out:** Signing out in the Profile screen removes the active session cookie from the app and stops future cloud sync from that device.
- **Cloud account / data deletion (GDPR / CCPA rights):** Depending on your jurisdiction, you may have rights to access, export, correct, or delete personal data associated with your Recom account. You can manage your account on [getrecom.vercel.app](https://getrecom.vercel.app) or submit a request via [GitHub Issues](https://github.com/recomik/recomikku/issues) (do not post passwords or private tokens publicly).

---

## 9. Children's Privacy

Recomikku is not intended for children under the age of 13 (or the minimum digital consent age in your country). We do not knowingly collect personal information from children. Because user-installed extensions may access mature content, parents and guardians are responsible for supervising device usage.

---

## 10. Security

All Recom, Supabase, AniList, and GitHub API connections use HTTPS/TLS. Passwords are not stored locally. However, no software or internet transmission can be guaranteed 100% secure. See [`SECURITY.md`](./SECURITY.md) for how to report vulnerabilities.

---

## 11. Changes to This Policy

We may update this Privacy Policy as features evolve. Material changes will be committed to this file with an updated **Last updated** date. Continued use of the app after changes constitutes acceptance of the revised policy.

---

## 12. Contact

For privacy questions or data requests regarding Recomikku, please open an issue at [`https://github.com/recomik/recomikku/issues`](https://github.com/recomik/recomikku/issues). Never include passwords, session cookies, or private personal data in public issues.
