# Known issues

Problems found in Komikku's code that are known but not fixed yet, usually because they are rare, minor or need a bigger change than the work that found them. Each entry says where the problem is, how to hit it, what a fix looks like, and whether upstream (mihon / TachiyomiSY) has fixed it.

When you fix an entry, delete it in the same commit. When you find a problem you won't fix now, add it here instead of leaving it in a review or a commit message. Keep each entry self-contained: name files and functions rather than line numbers, which go stale. Entries are grouped by area (downloads, WebView, Cloudflare): add a new one next to the entries it relates to, the same file or class first, and only at the end when it relates to none.

Severity: **race** = only under a thread-timing window, **minor** = small user impact, **leak** = resources kept longer than needed, **performance** = slow or unresponsive under load, **convention** = breaks a rule in `AGENTS.md` without a user-visible bug.

---

## Sync can take an entry's library state from a stale time after migration 49

- **Severity:** minor (needs conflicting changes made on two devices before they updated, with one of them not synced before then)
- **Where:** `data/src/main/sqldelight/tachiyomi/migrations/49.sqm`, and the merge in `mergeMangaLists` in `app/src/main/java/eu/kanade/tachiyomi/data/sync/service/SyncService.kt`, which takes the library state from the side with the newer `favoriteModifiedAt`.
- **What happens:** migration 49 can't recover every real library time from the stored data, so the first sync after updating can settle three cases the wrong way:
  - **Migrated entries:** migration 49 replaces the refresh-stamped times of library entries with their `date_added`, but `MigrateMangaUseCase` keeps the old entry's `dateAdded` when migrating with replace. So the new entry's time is the date it was first added on the old source, not the migration time, and a removal made on the other device in between wins and drops the entry from this device's library once that removal has reached the sync file (migration 49 clears one that hasn't, see the next case).
  - **Removals made before updating:** migration 49 clears the time on every entry outside the library, since before migration 48 opening a page stamped one there too, and those stamps can't be told apart from removals. Sync doesn't send an entry without a time, so a removal not synced before updating comes back from a device that still has the entry in its library. This also clears the real times of removals made since migration 48 on v1.14.2 and preview builds, and stops syncing the reading progress of entries outside the library until they're added or removed again.
  - **Page opens already synced:** the clear only reaches this device's database. The sync file keeps every entry a past sync wrote to it, stale times included, and the merge keeps entries that only the file has, so a page-open stamp that a sync uploaded before updating, or that a device not updated yet still sends, can still be newer than this device's add time (from `date_added`, see migrated entries) and drop the entry from its library. With sync running on app start or library update, most stamps made before updating are already in the file.
- **How to hit it:**
  - Migrated entries: on device 1, migrate an entry to X with replace and don't sync. On device 2, remove X after its original add date but before the migration, and sync. Update device 1 and sync: X leaves its library.
  - Removals: on device 1, remove X and don't sync, while device 2 still has X in its library. Update both and sync: X is back in device 1's library.
  - Page opens: on device 1, add X and don't sync. On device 2, still on v1.14.1, open X's page without adding it, then sync (or sync later from v1.14.2, which no longer stamps opens but still sends the old stamp). Update device 1 and sync: X leaves its library.
- **Fix:** none from stored data, which doesn't record the migration time or tell a page open from a removal, and the sync file doesn't record which build wrote a time either. Only times stamped before migration 49 runs on every syncing device are affected: since then the trigger stamps the time of each add and removal, a migration included.
- **Upstream:** not applicable; `favorite_modified_at` sync is Komikku's.
