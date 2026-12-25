package eu.kanade.tachiyomi.ui.foryou

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.isTabletUi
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
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

private data class Found(val id: String, val title: String, val cover: String)

private val genres = listOf(
    "Action", "Adventure", "Comedy", "Drama", "Fantasy", "Horror", "Mystery",
    "Psychological", "Romance", "Sci-Fi", "Slice of Life", "Sports", "Supernatural", "Thriller",
)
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

// KMK -->
private data class GenreCover(val cover: String, val color: Int)

private const val DEFAULT_TINT = 0xFF8F86D8.toInt()
private var cachedCovers = emptyMap<String, GenreCover>()

/** The most popular cover of each genre, all different, in one request like the website. */
private suspend fun genreCovers(): Map<String, GenreCover> = withIOContext {
    val query = genres.withIndex().joinToString(prefix = "{", separator = "", postfix = "}") { (i, genre) ->
        "g$i:Page(perPage:8){media(type:MANGA,isAdult:false,genre:\"$genre\",sort:POPULARITY_DESC)" +
            "{id coverImage{large color}}}"
    }
    val body = buildJsonObject { put("query", query) }.toString().toRequestBody("application/json".toMediaType())
    val request = Request.Builder().url("https://graphql.anilist.co").post(body).build()
    Injekt.get<NetworkHelper>().client.newCall(request).execute().use { response ->
        check(response.isSuccessful) { "HTTP ${response.code}" }
        val data = Json.parseToJsonElement(response.body.string()).jsonObject.getValue("data").jsonObject
        val used = mutableSetOf<String>()
        buildMap {
            genres.forEachIndexed { i, genre ->
                val media = data.getValue("g$i").jsonObject.getValue("media").jsonArray.map { it.jsonObject }
                val pick = media.firstOrNull { it.getValue("id").jsonPrimitive.content !in used }
                    ?: media.firstOrNull()
                    ?: return@forEachIndexed
                used += pick.getValue("id").jsonPrimitive.content
                val image = pick.getValue("coverImage").jsonObject
                val color = runCatching { image.getValue("color").jsonPrimitive.content.toColorInt() }
                put(genre, GenreCover(image.getValue("large").jsonPrimitive.content, color.getOrDefault(DEFAULT_TINT)))
            }
        }
    }
}

@Composable
private fun GenreCard(genre: String, cover: GenreCover?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    val background = MaterialTheme.colorScheme.background
    Box(
        modifier
            .height(112.dp)
            .clip(shape)
            .background(Color(cover?.color ?: DEFAULT_TINT).copy(alpha = 0.25f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        if (cover != null) {
            AsyncImage(
                model = cover.cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.35f,
                modifier = Modifier.matchParentSize(),
            )
        }
        Box(
            Modifier.matchParentSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, background.copy(alpha = 0.9f)))),
        )
        Text(
            genre,
            Modifier.align(Alignment.BottomStart).padding(16.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}
// KMK <--

/** The website's Explore search, built natively. */
class RecomSearchScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        RecomSearchContent(navigateUp = { navigator.pop() })
    }
}

@Composable
internal fun RecomSearchContent(navigateUp: (() -> Unit)?) {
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
    // KMK -->
    var covers by remember { mutableStateOf(cachedCovers) }
    val gridState = rememberLazyGridState()
    val browsing = text.isBlank() && genre == null && origin == null && status == null &&
        (sort == null || sort == "TRENDING_DESC")
    val columns = if (isTabletUi()) 4 else 2

    LaunchedEffect(Unit) {
        if (covers.isEmpty()) {
            // The cards still work without art, so a failure is silent
            runCatching { genreCovers() }.onSuccess {
                cachedCovers = it
                covers = it
            }
        }
    }

    fun showGenre(next: String?) {
        genre = next
        page = 1
        results = emptyList()
        loading = true
        scope.launch { gridState.scrollToItem(0) }
    }

    BackHandler(enabled = genre != null) { showGenre(null) }
    // KMK <--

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
        topBar = { AppBar(title = stringResource(KMR.strings.recom_explore), navigateUp = navigateUp) },
    ) { padding ->
            LazyVerticalGrid(
                GridCells.Adaptive(104.dp),
                state = gridState,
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
                // KMK -->
                if (browsing) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            stringResource(KMR.strings.recom_browse_genre),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    items(
                        genres.chunked(columns),
                        key = { it.first() },
                        span = { GridItemSpan(maxLineSpan) },
                    ) { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { name ->
                                GenreCard(name, covers[name], { showGenre(name) }, Modifier.weight(1f))
                            }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            genre ?: stringResource(
                                if (browsing) KMR.strings.recom_trending else KMR.strings.recom_results,
                            ),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        if (!browsing) {
                            TextButton(
                                onClick = {
                                    text = ""
                                    origin = null
                                    status = null
                                    sort = "TRENDING_DESC"
                                    showGenre(null)
                                },
                            ) { Text(stringResource(KMR.strings.recom_all_genres)) }
                        }
                    }
                }
                // KMK <--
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
