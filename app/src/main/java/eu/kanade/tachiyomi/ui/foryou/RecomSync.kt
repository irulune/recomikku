package eu.kanade.tachiyomi.ui.foryou

import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.domain.updates.interactor.GetUpdates
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.ConcurrentHashMap

private const val SITE = "https://getrecom.vercel.app"
private const val ANILIST = 2L
private const val LAST_SYNC_PREF = "recom_last_sync_at"

private data class Progress(
    val anilistId: Long?,
    val title: String,
    val chapter: Int,
    val done: Boolean,
    val chapters: List<ChapterState>,
)

private data class ChapterState(val number: Double, val finished: Boolean, val page: Long)

/** Sends library & reading history progress to the signed-in Recom account. Does nothing when signed out. */
object RecomSync {
    /** Set when Recom has new progress, so the For you tab reloads its picks. */
    var dirty = false

    private val mutex = Mutex()
    private val sent: MutableSet<Progress> = ConcurrentHashMap.newKeySet()
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var launched = false

    /** Call when the account may change, so the next push sends everything again. */
    fun forgetSent() = sent.clear()

    fun lastSyncAt(): Long = Injekt.get<PreferenceStore>().getLong(LAST_SYNC_PREF, 0L).get()

    private fun markSynced() {
        Injekt.get<PreferenceStore>().getLong(LAST_SYNC_PREF, 0L).set(System.currentTimeMillis())
    }

    fun isSignedIn(): Boolean = signedIn()

    private fun signedIn(): Boolean {
        // KMK -->
        moveRecomSession()
        if (RecomAuth.hasSession()) return true
        // KMK <--
        return Injekt.get<NetworkHelper>().cookieJar
            .get(SITE.toHttpUrl())
            .any { it.name.startsWith("sb-") && "auth-token" in it.name }
    }

    /** Runs once per app launch: pushes full library + reading history + updates, and imports any cloud titles. */
    fun launchSync() {
        if (launched) return
        launched = true
        appScope.launch {
            if (!signedIn()) {
                launched = false
                return@launch
            }
            runCatching { pushLibrary(includeAll = true) }
            runCatching { RecomImport.start() }
        }
    }

    /** [justRead] covers the chapter that may not be saved to the database yet. */
    suspend fun push(manga: Manga, justRead: Double? = null) = withIOContext {
        runCatching {
            if (signedIn()) send(listOfNotNull(progress(manga, justRead, allowEmpty = false)))
        }
    }

    /** Automatically syncs manga that received new chapter updates during a library update. */
    suspend fun pushUpdates(mangas: List<Manga>) = withIOContext {
        if (mangas.isEmpty() || !signedIn()) return@withIOContext
        runCatching {
            val items = mangas.distinctBy { it.id }.mapNotNull { progress(it, justRead = null, allowEmpty = true) }
            send(items)
        }
    }

    /**
     * Pushes all library titles, reading history entries, and recent updates to Recom/Supabase.
     * Returns the count of items pushed, or null if signed out.
     */
    suspend fun pushLibrary(includeAll: Boolean = true): Int? = withIOContext {
        if (!signedIn()) return@withIOContext null
        runCatching {
            val library = Injekt.get<GetLibraryManga>().await().map { it.manga }
            val historyRows = Injekt.get<GetHistory>().subscribe(
                query = "",
                unfinishedManga = null,
                unfinishedChapter = null,
                nonLibraryEntries = null,
            ).firstOrNull().orEmpty()
            val getUpdates = Injekt.get<GetUpdates>()
            val after = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000L)
            val updateIds = (
                getUpdates.await(read = false, after = after) +
                    getUpdates.await(read = true, after = after)
                ).map { it.mangaId }
            val getManga = Injekt.get<GetManga>()
            val extraMangas = (historyRows.map { it.mangaId } + updateIds)
                .distinct()
                .mapNotNull { id -> getManga.await(id) }

            val allMangas = (library + extraMangas).distinctBy { it.id }
            val items = allMangas.mapNotNull { progress(it, justRead = null, allowEmpty = includeAll) }
            send(items)
            if (items.isNotEmpty()) markSynced()
            items.size
        }.getOrNull()
    }

    /** Clears local dedupe cache and forces a full library + history + updates upload immediately. */
    suspend fun forceSyncAll(): Int? = withIOContext {
        forgetSent()
        pushLibrary(includeAll = true)
    }

    // KMK -->
    private suspend fun anilistId(manga: Manga) = Injekt.get<GetTracks>().await()
        .firstOrNull { it.mangaId == manga.id && it.trackerId == ANILIST }
        ?.remoteId

    private fun post(path: String, body: String) =
        Request.Builder().url("$SITE$path").header("X-Recomikku", "1")
            .post(body.toRequestBody("application/json".toMediaType())).build()

    /** 0 when unrated, signed out or unreachable. */
    suspend fun rating(manga: Manga): Int = withIOContext {
        runCatching {
            if (!signedIn()) return@runCatching 0
            val url = "$SITE/api/rate".toHttpUrl().newBuilder().addQueryParameter("title", manga.title)
            anilistId(manga)?.let { url.addQueryParameter("anilistId", it.toString()) }
            Injekt.get<NetworkHelper>().client.newCall(Request.Builder().url(url.build()).build()).execute().use {
                Json.parseToJsonElement(it.body.string()).jsonObject.getValue("rating").jsonPrimitive.content.toInt()
            }
        }.getOrDefault(0)
    }

    suspend fun rate(manga: Manga, rating: Int): Boolean = withIOContext {
        runCatching {
            if (!signedIn()) return@runCatching false
            val body = buildJsonObject {
                anilistId(manga)?.let { put("anilistId", it) }
                put("title", manga.title)
                put("rating", rating)
            }.toString()
            Injekt.get<NetworkHelper>().client.newCall(post("/api/rate", body)).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    /** [action] is like, pass or save. */
    suspend fun swipe(anilistId: Long, action: String): Boolean = withIOContext {
        runCatching {
            if (!signedIn()) return@runCatching false
            val body = buildJsonObject {
                put("anilistId", anilistId)
                put("action", action)
            }.toString()
            Injekt.get<NetworkHelper>().client.newCall(post("/api/swipe", body)).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }
    // KMK <--

    private suspend fun progress(manga: Manga, justRead: Double?, allowEmpty: Boolean): Progress? {
        val chapters = Injekt.get<GetChaptersByMangaId>().await(manga.id)
        val read = chapters.filter { it.read }.map { it.chapterNumber } + listOfNotNull(justRead)
        val states = chapters
            .filter { it.chapterNumber >= 0 }
            .groupBy { it.chapterNumber }
            .mapNotNull { (number, copies) ->
                val finished = number == justRead || copies.any { it.read }
                val page = copies.maxOf { it.lastPageRead }
                if (finished || page > 0) ChapterState(number, finished, if (finished) 0 else page + 1) else null
            }
        if (!allowEmpty && read.isEmpty() && states.isEmpty()) return null
        val latest = read.maxOrNull() ?: 0.0
        val last = chapters.maxOfOrNull { it.chapterNumber } ?: latest
        val finished = manga.status == SManga.COMPLETED.toLong() ||
            manga.status == SManga.PUBLISHING_FINISHED.toLong()
        val anilistId = Injekt.get<GetTracks>().await()
            .firstOrNull { it.mangaId == manga.id && it.trackerId == ANILIST }
            ?.remoteId
        return Progress(
            anilistId,
            manga.title,
            latest.toInt().coerceAtLeast(0),
            finished && read.isNotEmpty() && latest >= last,
            states,
        )
    }

    private suspend fun send(items: List<Progress>) = mutex.withLock {
        val pending = items.filter { it !in sent }
        if (pending.isEmpty()) return@withLock
        pending.chunked(20).forEach { batch ->
            val body = buildJsonObject {
                putJsonArray("items") {
                    batch.forEach { item ->
                        addJsonObject {
                            item.anilistId?.let { put("anilistId", it) }
                            put("title", item.title)
                            put("chapter", item.chapter)
                            put("done", item.done)
                            putJsonArray("chapters") {
                                item.chapters.forEach {
                                    addJsonObject {
                                        put("number", it.number)
                                        put("finished", it.finished)
                                        put("page", it.page)
                                    }
                                }
                            }
                        }
                    }
                }
            }.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder().url("$SITE/api/sync").header("X-Recomikku", "1").post(body).build()
            Injekt.get<NetworkHelper>().client.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code}" }
                val handled = Json.parseToJsonElement(response.body.string())
                    .jsonObject.getValue("handled").jsonArray
                    .map { it.jsonPrimitive.content }
                    .toSet()
                sent.addAll(batch.filter { it.title in handled })
                dirty = true
            }
        }
        markSynced()
    }
}
