package eu.kanade.tachiyomi.ui.foryou

import eu.kanade.tachiyomi.network.NetworkHelper
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.lang.withIOContext
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.ConcurrentHashMap

// KMK -->
private const val META_CACHE_PREF = "recom_metadata_cache_v2"
private const val META_CACHE_TTL_MS = 30L * 24 * 60 * 60 * 1000L
private const val META_CACHE_MAX_ENTRIES = 200

@Serializable
internal data class TitleMeta(
    val synopsis: String? = null,
    val score: Int? = null,
    val origin: String? = null,
    val status: String? = null,
    val chapters: Int? = null,
    val genres: List<String> = emptyList(),
    val extraLargeCover: String? = null,
    val banner: String? = null,
) {
    val originLabel: String?
        get() = when (origin) {
            "KR" -> "Manhwa"
            "JP" -> "Manga"
            "CN" -> "Manhua"
            else -> null
        }

    val statusLabel: String?
        get() = when (status) {
            "RELEASING" -> "Releasing"
            "FINISHED" -> "Finished"
            "HIATUS" -> "On hiatus"
            "NOT_YET_RELEASED" -> "Upcoming"
            "CANCELLED" -> "Cancelled"
            else -> null
        }
}

@Serializable
private data class CachedTitleMeta(
    val ts: Long,
    val meta: TitleMeta,
)

/** Persistent 30-day cache of AniList metadata to enrich the For You hero, detail sheet, and Discover cards. */
internal object RecomMetadata {
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = ConcurrentHashMap<Long, CachedTitleMeta>()
    private val htmlTag = Regex("<[^>]+>")

    @Volatile
    private var loaded = false

    private fun pref() = Injekt.get<PreferenceStore>().getString(META_CACHE_PREF, "")

    private fun ensureLoaded() {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val raw = runCatching { pref().get() }.getOrDefault("")
            if (raw.isNotBlank()) {
                val now = System.currentTimeMillis()
                runCatching {
                    json.decodeFromString<Map<Long, CachedTitleMeta>>(raw)
                }.getOrNull()?.forEach { (id, entry) ->
                    if (now - entry.ts < META_CACHE_TTL_MS) {
                        cache[id] = entry
                    }
                }
            }
            loaded = true
        }
    }

    private fun persist() {
        val now = System.currentTimeMillis()
        val pruned = cache.entries
            .filter { now - it.value.ts < META_CACHE_TTL_MS }
            .sortedByDescending { it.value.ts }
            .take(META_CACHE_MAX_ENTRIES)
            .associate { it.key to it.value }
        runCatching { pref().set(json.encodeToString(pruned)) }
    }

    fun clearCache() {
        synchronized(this) {
            cache.clear()
            loaded = true
            runCatching { pref().delete() }
        }
    }

    fun peek(id: Long): TitleMeta? {
        ensureLoaded()
        val entry = cache[id] ?: return null
        return if (System.currentTimeMillis() - entry.ts < META_CACHE_TTL_MS) {
            entry.meta
        } else {
            cache.remove(id)
            null
        }
    }

    suspend fun get(id: Long): TitleMeta? {
        peek(id)?.let { return it }
        return runCatching { fetch(id) }.getOrNull()?.also { meta ->
            cache[id] = CachedTitleMeta(System.currentTimeMillis(), meta)
            persist()
        }
    }

    private suspend fun fetch(id: Long): TitleMeta = withIOContext {
        val query = "query(\$id:Int){Media(id:\$id,type:MANGA){" +
            "description(asHtml:false) averageScore countryOfOrigin status chapters genres " +
            "bannerImage coverImage{extraLarge large}}}"
        val body = buildJsonObject {
            put("query", query)
            putJsonObject("variables") { put("id", id.toInt()) }
        }.toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder().url("https://graphql.anilist.co").post(body).build()
        Injekt.get<NetworkHelper>().client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code}" }
            val media = Json.parseToJsonElement(response.body.string())
                .jsonObject.getValue("data").jsonObject.getValue("Media").jsonObject
            val rawDesc = media["description"]?.jsonPrimitive?.content?.takeIf { it != "null" }
            val coverObj = media["coverImage"]?.jsonObject
            val xlCover = coverObj?.get("extraLarge")?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() }
                ?: coverObj?.get("large")?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() }
            val banner = media["bannerImage"]?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() }
            TitleMeta(
                synopsis = rawDesc
                    ?.replace(htmlTag, " ")
                    ?.replace("&quot;", "\"")
                    ?.replace("&#039;", "'")
                    ?.replace("&amp;", "&")
                    ?.replace(Regex("\\s+"), " ")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() },
                score = media["averageScore"]?.jsonPrimitive?.intOrNull,
                origin = media["countryOfOrigin"]?.jsonPrimitive?.content?.takeIf { it != "null" },
                status = media["status"]?.jsonPrimitive?.content?.takeIf { it != "null" },
                chapters = media["chapters"]?.jsonPrimitive?.intOrNull,
                genres = media["genres"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(),
                extraLargeCover = xlCover,
                banner = banner,
            )
        }
    }
}
// KMK <--
