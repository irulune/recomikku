package eu.kanade.tachiyomi.ui.foryou

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.presentation.components.AppBar
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.presentation.core.components.material.Scaffold
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

private data class Found(val id: String, val title: String, val cover: String)

private val genres = listOf(
    "Action", "Adventure", "Comedy", "Drama", "Fantasy", "Horror", "Mystery",
    "Psychological", "Romance", "Sci-Fi", "Slice of Life", "Sports", "Supernatural", "Thriller",
).map { it to it }
private val origins = listOf("JP" to "Manga", "KR" to "Manhwa", "CN" to "Manhua")
private val statuses = listOf("RELEASING" to "Releasing", "FINISHED" to "Finished", "HIATUS" to "On hiatus")
private val sorts = listOf(
    "TRENDING_DESC" to "Trending",
    "POPULARITY_DESC" to "Most popular",
    "SCORE_DESC" to "Top rated",
    "START_DATE_DESC" to "Newest",
)

private suspend fun search(
    text: String,
    genre: String?,
    origin: String?,
    status: String?,
    sort: String,
    page: Int,
): Pair<List<Found>, Boolean> = withIOContext {
    val query = "query(\$p:Int,\$s:String,\$g:String,\$c:CountryCode,\$st:MediaStatus,\$o:[MediaSort])" +
        "{Page(page:\$p,perPage:24){pageInfo{hasNextPage}media(type:MANGA,isAdult:false,search:\$s," +
        "genre:\$g,countryOfOrigin:\$c,status:\$st,sort:\$o){id title{english romaji}coverImage{large}}}}"
    val body = buildJsonObject {
        put("query", query)
        putJsonObject("variables") {
            put("p", page)
            if (text.isNotBlank()) put("s", text.trim())
            genre?.let { put("g", it) }
            origin?.let { put("c", it) }
            status?.let { put("st", it) }
            put("o", if (text.isBlank()) sort else "SEARCH_MATCH")
        }
    }.toString().toRequestBody("application/json".toMediaType())
    val request = Request.Builder().url("https://graphql.anilist.co").post(body).build()
    Injekt.get<NetworkHelper>().client.newCall(request).execute().use { response ->
        check(response.isSuccessful) { "HTTP ${response.code}" }
        val result = Json.parseToJsonElement(response.body.string())
            .jsonObject.getValue("data").jsonObject.getValue("Page").jsonObject
        val items = result.getValue("media").jsonArray.map {
            val media = it.jsonObject
            val title = media.getValue("title").jsonObject
            Found(
                id = media.getValue("id").jsonPrimitive.content,
                title = title["english"]?.jsonPrimitive?.content?.takeIf { name -> name != "null" }
                    ?: title.getValue("romaji").jsonPrimitive.content,
                cover = media.getValue("coverImage").jsonObject.getValue("large").jsonPrimitive.content,
            )
        }
        val more = result.getValue("pageInfo").jsonObject.getValue("hasNextPage").jsonPrimitive.content == "true"
        items to more
    }
}

/** The website's Explore search, built natively. */
class RecomSearchScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        var text by rememberSaveable { mutableStateOf("") }
        var genre by rememberSaveable { mutableStateOf<String?>(null) }
        var origin by rememberSaveable { mutableStateOf<String?>(null) }
        var status by rememberSaveable { mutableStateOf<String?>(null) }
        var sort by rememberSaveable { mutableStateOf<String?>("TRENDING_DESC") }
        var page by remember { mutableIntStateOf(1) }
        var results by remember { mutableStateOf(emptyList<Found>()) }
        var more by remember { mutableStateOf(false) }
        var loading by remember { mutableStateOf(true) }
        var failed by remember { mutableStateOf(false) }

        LaunchedEffect(text, genre, origin, status, sort, page) {
            loading = true
            failed = false
            delay(350)
            runCatching { search(text, genre, origin, status, sort ?: "TRENDING_DESC", page) }
                .onSuccess { (items, next) ->
                    results = if (page == 1) items else (results + items).distinctBy(Found::id)
                    more = next
                }
                .onFailure { failed = true }
            loading = false
        }

        Scaffold(
            topBar = { AppBar(title = "Explore", navigateUp = { navigator.pop() }) },
        ) { padding ->
            LazyVerticalGrid(
                GridCells.Adaptive(104.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + 16.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        OutlinedTextField(
                            value = text,
                            onValueChange = {
                                text = it.take(80)
                                page = 1
                            },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Search titles") },
                            singleLine = true,
                            shape = CircleShape,
                        )
                        Chips(genres, genre) {
                            genre = it
                            page = 1
                        }
                        Chips(origins, origin) {
                            origin = it
                            page = 1
                        }
                        Chips(statuses, status) {
                            status = it
                            page = 1
                        }
                        Chips(sorts, sort) {
                            sort = it
                            page = 1
                        }
                    }
                }
                items(results, key = { it.id }) { item ->
                    Column(
                        Modifier.clickable {
                            scope.launch {
                                val local = Injekt.get<GetLibraryManga>().await()
                                    .firstOrNull { it.manga.title.equals(item.title, ignoreCase = true) }
                                navigator.push(
                                    if (local != null) {
                                        MangaScreen(local.manga.id)
                                    } else {
                                        GlobalSearchScreen(item.title, offerExtensions = true)
                                    },
                                )
                            }
                        },
                    ) {
                        AsyncImage(
                            model = item.cover,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp)),
                        )
                        Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    when {
                        loading -> CircularProgressIndicator()
                        failed -> Text("Search failed. Change the search or try again shortly.")
                        results.isEmpty() -> Text("No titles match.")
                        more -> TextButton(onClick = { page++ }) { Text("Load more") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Chips(options: List<Pair<String, String>>, selected: String?, onSelect: (String?) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = selected == value,
                onClick = { onSelect(if (selected == value) null else value) },
                label = { Text(label) },
            )
        }
    }
}
