package eu.kanade.tachiyomi.ui.foryou

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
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
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->
private const val EXPLORE_CACHE_TTL_MS = 30L * 24 * 60 * 60 * 1000L
private const val EXPLORE_COVERS_PREF = "recom_explore_genre_covers_v2"
private const val EXPLORE_RESULTS_PREF = "recom_explore_results_v2"
private const val EXPLORE_RESULTS_MAX_ENTRIES = 40

private val exploreJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class Found(val id: String, val title: String, val cover: String)

@Serializable
private data class CachedGenreCovers(
    val ts: Long,
    val items: Map<String, GenreCover>,
)

@Serializable
private data class CachedSearchPage(
    val ts: Long,
    val more: Boolean,
    val items: List<Found>,
)

private object ExploreCache {
    private var coversMem: CachedGenreCovers? = null
    private var resultsMem: MutableMap<String, CachedSearchPage>? = null

    private fun coversPref() = Injekt.get<PreferenceStore>().getString(EXPLORE_COVERS_PREF, "")
    private fun resultsPref() = Injekt.get<PreferenceStore>().getString(EXPLORE_RESULTS_PREF, "")

    fun key(
        text: String,
        genre: String?,
        origin: String?,
        status: String?,
        sort: String,
        page: Int,
    ): String = "${text.trim().lowercase()}|${genre.orEmpty()}|${origin.orEmpty()}|${status.orEmpty()}|$sort|$page"

    fun getCovers(): Map<String, GenreCover>? = synchronized(this) {
        if (coversMem == null) {
            val raw = runCatching { coversPref().get() }.getOrDefault("")
            if (raw.isNotBlank()) {
                coversMem = runCatching { exploreJson.decodeFromString<CachedGenreCovers>(raw) }.getOrNull()
            }
        }
        val cached = coversMem ?: return null
        if (cached.items.isEmpty() || System.currentTimeMillis() - cached.ts >= EXPLORE_CACHE_TTL_MS) {
            coversMem = null
            runCatching { coversPref().delete() }
            return null
        }
        cached.items
    }

    fun putCovers(items: Map<String, GenreCover>) = synchronized(this) {
        val entry = CachedGenreCovers(System.currentTimeMillis(), items)
        coversMem = entry
        runCatching { coversPref().set(exploreJson.encodeToString(entry)) }
    }

    private fun ensureResultsLoaded(): MutableMap<String, CachedSearchPage> {
        resultsMem?.let { return it }
        val raw = runCatching { resultsPref().get() }.getOrDefault("")
        val map = if (raw.isNotBlank()) {
            runCatching {
                exploreJson.decodeFromString<Map<String, CachedSearchPage>>(raw).toMutableMap()
            }.getOrDefault(mutableMapOf())
        } else {
            mutableMapOf()
        }
        resultsMem = map
        return map
    }

    fun getPage(key: String): Pair<List<Found>, Boolean>? = synchronized(this) {
        val map = ensureResultsLoaded()
        val entry = map[key] ?: return null
        if (System.currentTimeMillis() - entry.ts >= EXPLORE_CACHE_TTL_MS) {
            map.remove(key)
            runCatching { resultsPref().set(exploreJson.encodeToString(map.toMap())) }
            return null
        }
        entry.items to entry.more
    }

    fun putPage(key: String, items: List<Found>, more: Boolean) = synchronized(this) {
        val map = ensureResultsLoaded()
        val now = System.currentTimeMillis()
        map[key] = CachedSearchPage(now, more, items)
        val pruned = map.entries
            .filter { now - it.value.ts < EXPLORE_CACHE_TTL_MS }
            .sortedByDescending { it.value.ts }
            .take(EXPLORE_RESULTS_MAX_ENTRIES)
            .associate { it.key to it.value }
        resultsMem = pruned.toMutableMap()
        runCatching { resultsPref().set(exploreJson.encodeToString(pruned)) }
    }

    fun clearAll() = synchronized(this) {
        coversMem = null
        resultsMem = mutableMapOf()
        runCatching {
            coversPref().delete()
            resultsPref().delete()
        }
    }
}
// KMK <--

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
        "genre:\$g,countryOfOrigin:\$c,status:\$st,sort:\$o){id title{english romaji}coverImage{extraLarge large}}}}"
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
            val img = media.getValue("coverImage").jsonObject
            Found(
                id = media.getValue("id").jsonPrimitive.content,
                title = title["english"]?.jsonPrimitive?.content?.takeIf { name -> name != "null" }
                    ?: title.getValue("romaji").jsonPrimitive.content,
                cover = img["extraLarge"]?.jsonPrimitive?.content?.takeIf { url -> url != "null" }
                    ?: img.getValue("large").jsonPrimitive.content,
            )
        }
        val more = result.getValue("pageInfo").jsonObject.getValue("hasNextPage").jsonPrimitive.content == "true"
        items to more
    }
}

// KMK -->
@Serializable
private data class GenreCover(val cover: String, val color: Int)

private const val DEFAULT_TINT = 0xFF8F86D8.toInt()

/** The most popular cover of each genre, all different, in one request like the website. */
private suspend fun genreCovers(): Map<String, GenreCover> = withIOContext {
    val query = genres.withIndex().joinToString(prefix = "{", separator = "", postfix = "}") { (i, genre) ->
        "g$i:Page(perPage:8){media(type:MANGA,isAdult:false,genre:\"$genre\",sort:POPULARITY_DESC)" +
            "{id bannerImage coverImage{extraLarge large color}}}"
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
                val banner = pick["bannerImage"]?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() }
                val coverUrl = banner
                    ?: image["extraLarge"]?.jsonPrimitive?.content?.takeIf { it != "null" }
                    ?: image.getValue("large").jsonPrimitive.content
                put(genre, GenreCover(coverUrl, color.getOrDefault(DEFAULT_TINT)))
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
            .height(104.dp)
            .clip(shape)
            .background(Color(cover?.color ?: DEFAULT_TINT).copy(alpha = 0.25f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .pressable(onClick),
    ) {
        if (cover != null) {
            AsyncImage(
                model = cover.cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.42f,
                modifier = Modifier.matchParentSize(),
            )
        }
        Box(
            Modifier.matchParentSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, background.copy(alpha = 0.90f)))),
        )
        Text(
            genre,
            Modifier.align(Alignment.BottomStart).padding(14.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}
// KMK <--

/** The website's Explore search, built natively with shimmer loading, auto-pagination, and tablet layout. */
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
    val keyboard = LocalSoftwareKeyboardController.current
    val tablet = isTabletUi()

    var text by rememberSaveable { mutableStateOf("") }
    var genre by rememberSaveable { mutableStateOf<String?>(null) }
    var origin by rememberSaveable { mutableStateOf<String?>(null) }
    var status by rememberSaveable { mutableStateOf<String?>(null) }
    var sort by rememberSaveable { mutableStateOf<String?>("TRENDING_DESC") }
    var page by remember { mutableIntStateOf(1) }
    var retryTick by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf(emptyList<Found>()) }
    var more by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    // KMK -->
    var covers by remember { mutableStateOf(ExploreCache.getCovers().orEmpty()) }
    var coversRefreshTick by remember { mutableIntStateOf(0) }
    var forceReload by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    val browsing = text.isBlank() && genre == null && origin == null && status == null &&
        (sort == null || sort == "TRENDING_DESC")
    val genreColumns = if (tablet) 4 else 2
    val skeletonColumns = if (tablet) 5 else 3

    LaunchedEffect(coversRefreshTick) {
        val cached = if (coversRefreshTick == 0) ExploreCache.getCovers() else null
        if (cached != null) {
            covers = cached
        } else {
            runCatching { genreCovers() }.onSuccess { fresh ->
                ExploreCache.putCovers(fresh)
                covers = fresh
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

    fun clearAll() {
        text = ""
        origin = null
        status = null
        sort = "TRENDING_DESC"
        showGenre(null)
    }

    BackHandler(enabled = genre != null) { showGenre(null) }
    // KMK <--

    LaunchedEffect(text, genre, origin, status, sort, page, retryTick) {
        val effectiveSort = sort ?: "TRENDING_DESC"
        val cacheKey = ExploreCache.key(text, genre, origin, status, effectiveSort, page)
        val shouldBypass = forceReload
        if (shouldBypass) forceReload = false

        val cached = if (!shouldBypass) ExploreCache.getPage(cacheKey) else null
        if (cached != null) {
            val (items, next) = cached
            results = if (page == 1) items else (results + items).distinctBy(Found::id)
            more = next
            failed = false
            loading = false
            return@LaunchedEffect
        }

        loading = true
        failed = false
        if (page == 1 && retryTick == 0 && !shouldBypass) delay(300)
        runCatching { search(text, genre, origin, status, effectiveSort, page) }
            .onSuccess { (items, next) ->
                ExploreCache.putPage(cacheKey, items, next)
                results = if (page == 1) items else (results + items).distinctBy(Found::id)
                more = next
            }
            .onFailure { failed = true }
        loading = false
    }

    // Infinite scroll auto-pagination when user nears the bottom of the grid
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = gridState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 6 && more && !loading && !failed
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) page++
    }

    Scaffold(
        topBar = { AppBar(title = stringResource(KMR.strings.recom_explore), navigateUp = navigateUp) },
    ) { padding ->
        PullRefresh(
            refreshing = loading && results.isNotEmpty() && page == 1,
            enabled = !loading,
            onRefresh = {
                ExploreCache.clearAll()
                forceReload = true
                coversRefreshTick++
                page = 1
                retryTick++
            },
            indicatorPadding = padding,
        ) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(if (tablet) 142.dp else 104.dp),
                state = gridState,
                contentPadding = PaddingValues(
                    start = if (tablet) 24.dp else 16.dp,
                    end = if (tablet) 24.dp else 16.dp,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 20.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = text,
                            onValueChange = {
                                text = it.take(80)
                                page = 1
                                results = emptyList()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Search manga, manhwa, genres...") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = {
                                if (text.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            text = ""
                                            page = 1
                                            results = emptyList()
                                        },
                                    ) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = stringResource(KMR.strings.recom_clear_search),
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = CircleShape,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                        )
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ChipsInline(origins, origin) {
                                origin = it
                                page = 1
                                results = emptyList()
                            }
                            ChipsInline(statuses, status) {
                                status = it
                                page = 1
                                results = emptyList()
                            }
                        }
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ChipsInline(sorts, sort) {
                                sort = it
                                page = 1
                                results = emptyList()
                            }
                        }
                    }
                }

                // KMK -->
                if (browsing) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            stringResource(KMR.strings.recom_browse_genre),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    items(
                        genres.chunked(genreColumns),
                        key = { "genre-row-${it.first()}" },
                        span = { GridItemSpan(maxLineSpan) },
                    ) { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { name ->
                                GenreCard(name, covers[name], { showGenre(name) }, Modifier.weight(1f))
                            }
                            repeat(genreColumns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        Text(
                            genre ?: stringResource(
                                if (browsing) KMR.strings.recom_trending else KMR.strings.recom_results,
                            ),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        if (results.isNotEmpty() && !browsing) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.padding(end = 6.dp),
                            ) {
                                Text(
                                    "${results.size}${if (more) "+" else ""}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        if (!browsing) {
                            TextButton(onClick = ::clearAll) {
                                Text(stringResource(KMR.strings.recom_all_genres))
                            }
                        }
                    }
                }
                // KMK <--

                if (loading && results.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        PosterGridSkeleton(columns = skeletonColumns, rows = 3)
                    }
                } else {
                    items(results, key = { it.id }) { item ->
                        Column(
                            Modifier.pressable {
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
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                            )
                            Text(
                                item.title,
                                maxLines = 2,
                                minLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    when {
                        loading && results.isNotEmpty() -> Box(
                            Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) { CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp) }
                        failed -> RecomEmptyState(
                            icon = Icons.Outlined.WifiOff,
                            title = stringResource(KMR.strings.recom_search_failed),
                            actionLabel = stringResource(KMR.strings.for_you_retry),
                            onAction = { retryTick++ },
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                        !loading && results.isEmpty() -> RecomEmptyState(
                            icon = Icons.Outlined.SearchOff,
                            title = stringResource(KMR.strings.recom_no_matches),
                            actionLabel = if (!browsing) stringResource(KMR.strings.recom_all_genres) else null,
                            onAction = if (!browsing) ::clearAll else null,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                        more && !loading -> Box(
                            Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            OutlinedButton(onClick = { page++ }, shape = CircleShape) {
                                Text(stringResource(KMR.strings.recom_load_more))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChipsInline(options: List<Pair<String, String>>, selected: String?, onSelect: (String?) -> Unit) {
    options.forEach { (value, label) ->
        FilterChip(
            selected = selected == value,
            onClick = { onSelect(if (selected == value) null else value) },
            label = { Text(label) },
            shape = CircleShape,
        )
    }
}
