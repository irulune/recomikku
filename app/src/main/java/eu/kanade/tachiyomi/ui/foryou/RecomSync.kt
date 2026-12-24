package eu.kanade.tachiyomi.ui.foryou

import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.source.model.SManga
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
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.track.interactor.GetTracks
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.ConcurrentHashMap

private const val SITE = "https://recom-psi.vercel.app"
private const val ANILIST = 2L

private data class Progress(
    val anilistId: Long?,
    val title: String,
    val chapter: Int,
    val done: Boolean,
    val chapters: List<ChapterState>,
)

private data class ChapterState(val number: Double, val finished: Boolean, val page: Long)

/** Sends reading progress to the signed-in Recom account. Does nothing when signed out. */
object RecomSync {
    /** Set when Recom has new progress, so the For you tab reloads its picks. */
    var dirty = false

    private val mutex = Mutex()
    private val sent: MutableSet<Progress> = ConcurrentHashMap.newKeySet()

    /** Call when the account may change, so the next push sends everything again. */
    fun forgetSent() = sent.clear()

    private fun signedIn() = Injekt.get<NetworkHelper>().cookieJar
        .get(SITE.toHttpUrl())
        .any { it.name.startsWith("sb-") && "auth-token" in it.name }

    /** [justRead] covers the chapter that may not be saved to the database yet. */
    suspend fun push(manga: Manga, justRead: Double? = null) = withIOContext {
        runCatching {
            if (signedIn()) send(listOfNotNull(progress(manga, justRead)))
        }
    }

    suspend fun pushLibrary() = withIOContext {
        runCatching {
            if (signedIn()) {
                val library = Injekt.get<GetLibraryManga>().await()
                send(library.mapNotNull { progress(it.manga, null) })
            }
        }
    }

    private suspend fun progress(manga: Manga, justRead: Double?): Progress? {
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
        if (read.isEmpty() && states.isEmpty()) return null
        val latest = read.maxOrNull() ?: 0.0
        val last = chapters.maxOfOrNull { it.chapterNumber } ?: latest
        val finished = manga.status == SManga.COMPLETED.toLong() ||
            manga.status == SManga.PUBLISHING_FINISHED.toLong()
        val anilistId = Injekt.get<GetTracks>().await()
            .firstOrNull { it.mangaId == manga.id && it.trackerId == ANILIST }
            ?.remoteId
        return Progress(anilistId, manga.title, latest.toInt().coerceAtLeast(0), finished && read.isNotEmpty() && latest >= last, states)
    }

    private suspend fun send(items: List<Progress>) = mutex.withLock {
        items.filter { it !in sent }.chunked(20).forEach { batch ->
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
    }
}
