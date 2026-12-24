package eu.kanade.tachiyomi.ui.foryou

import eu.kanade.domain.manga.interactor.UpdateManga
import eu.kanade.domain.source.service.SourcePreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import mihon.domain.manga.model.toDomainManga
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.source.service.SourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** Copies the Recom website library into the app library, using the installed sources. */
object RecomImport {
    data class Result(val added: Int, val missing: Int)

    private val mutex = Mutex()

    private fun key(title: String) = title.lowercase().filter { it.isLetterOrDigit() }

    /**
     * Returns null when signed out. Only exact title matches are added. A title is added once,
     * so removing it from the app keeps it removed unless [again] is set.
     */
    suspend fun run(again: Boolean = false): Result? = withIOContext {
        mutex.withLock {
            val cloud = RecomAuth.library() ?: return@withLock null
            val done = Injekt.get<PreferenceStore>().getStringSet("recom_imported_titles")
            val owned = Injekt.get<GetLibraryManga>().await().map { key(it.manga.title) }.toSet()
            val wanted = cloud.filter {
                val key = key(it.title)
                it.status != "dropped" && key.isNotEmpty() && key !in owned && (again || key !in done.get())
            }
            var added = 0
            wanted.forEach {
                if (add(it.title)) {
                    added++
                    done.set(done.get() + key(it.title))
                }
            }
            Result(added, wanted.size - added)
        }
    }

    /** Favorites the first exact match among the enabled sources. */
    private suspend fun add(title: String): Boolean {
        val preferences = Injekt.get<SourcePreferences>()
        val languages = preferences.enabledLanguages.get()
        val disabled = preferences.disabledSources.get()
        val sources = Injekt.get<SourceManager>().getVisibleSources()
            .filter { it.lang in languages && it.id.toString() !in disabled }
        for (source in sources) {
            try {
                val match = withTimeoutOrNull(15_000) {
                    source.getSearchManga(1, title, source.getFilterList()).mangas
                        .firstOrNull { key(it.title) == key(title) }
                } ?: continue
                val manga = Injekt.get<NetworkToLocalManga>()(match.toDomainManga(source.id))
                return Injekt.get<UpdateManga>().awaitUpdateFavorite(manga.id, true)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // A broken extension must not stop the others.
            }
        }
        return false
    }

    /** Runs once per app start, outliving the screen that asked for it. */
    fun start() {
        if (started) return
        started = true
        scope.launch {
            // Signed out: allow another try after sign-in.
            val result = runCatching { run() }.getOrNull()
            if (result == null) started = false
        }
    }

    private var started = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}
