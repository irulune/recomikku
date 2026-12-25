package eu.kanade.tachiyomi.ui.foryou

import eu.kanade.tachiyomi.network.NetworkHelper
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
import tachiyomi.core.common.util.lang.withIOContext
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.ConcurrentHashMap

// KMK -->
internal data class TitleMeta(
    val synopsis: String? = null,
    val score: Int? = null,
    val origin: String? = null,
    val status: String? = null,
    val chapters: Int? = null,
    val genres: List<String> = emptyList(),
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

/** Lazy in-memory cache of AniList metadata to enrich the For You hero, detail sheet, and Discover split view. */
internal object RecomMetadata {
    private val cache = ConcurrentHashMap<Long, TitleMeta>()
    private val htmlTag = Regex("<[^>]+>")

    fun peek(id: Long): TitleMeta? = cache[id]

    suspend fun get(id: Long): TitleMeta? {
        cache[id]?.let { return it }
        return runCatching { fetch(id) }.getOrNull()?.also { cache[id] = it }
    }

    private suspend fun fetch(id: Long): TitleMeta = withIOContext {
        val query = "query(\$id:Int){Media(id:\$id,type:MANGA){" +
            "description(asHtml:false) averageScore countryOfOrigin status chapters genres}}"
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
            )
        }
    }
}
// KMK <--
