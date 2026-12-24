package eu.kanade.tachiyomi.ui.foryou

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.TabOptions
import coil3.compose.AsyncImage
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.presentation.core.components.material.Scaffold
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

private const val FOR_YOU_URL = "https://recom-psi.vercel.app/api/for-you"
private const val ANILIST_TRACKER = 2L

@Serializable
private data class Pick(val id: Long, val title: String, val cover: String)

@Serializable
private data class Shelf(val name: String, val items: List<Pick>)

@Serializable
private data class ForYou(val shelves: List<Shelf>)

private val json = Json { ignoreUnknownKeys = true }

/** Sends only genres and AniList ids from the library, and hides titles already in it. */
private suspend fun loadPicks(): List<Shelf> = withIOContext {
    val library = Injekt.get<GetLibraryManga>().await()
    val ids = Injekt.get<GetTracks>().await().filter { it.trackerId == ANILIST_TRACKER }.map { it.remoteId }
    val body = buildJsonObject {
        putJsonArray("ids") { ids.forEach { add(it) } }
        putJsonArray("genres") { library.flatMap { it.manga.genre.orEmpty() }.forEach { add(it) } }
    }.toString().toRequestBody("application/json".toMediaType())
    val request = Request.Builder().url(FOR_YOU_URL).post(body).build()
    val owned = library.map { it.manga.title.lowercase() }.toSet()
    Injekt.get<NetworkHelper>().client.newCall(request).execute().use { response ->
        check(response.isSuccessful) { "HTTP ${response.code}" }
        json.decodeFromString<ForYou>(response.body.string()).shelves
            .map { shelf -> shelf.copy(items = shelf.items.filter { it.title.lowercase() !in owned }) }
    }
}

data object ForYouTab : Tab {
    @Suppress("unused")
    private fun readResolve(): Any = ForYouTab

    private var cached: List<Shelf>? = null

    override val options: TabOptions
        @Composable
        get() = TabOptions(
            index = 5u,
            title = "For you",
            icon = rememberVectorPainter(Icons.Outlined.AutoAwesome),
        )

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        var shelves by remember { mutableStateOf(cached) }
        var failed by remember { mutableStateOf(false) }
        var attempt by remember { mutableIntStateOf(0) }

        LaunchedEffect(attempt) {
            if (attempt == 0 && cached != null) return@LaunchedEffect
            failed = false
            runCatching { loadPicks() }
                .onSuccess {
                    cached = it
                    shelves = it
                }
                .onFailure { failed = true }
        }

        Scaffold(
            topBar = { scrollBehavior -> AppBar(title = "For you", scrollBehavior = scrollBehavior) },
        ) { padding ->
            LazyColumn(contentPadding = padding) {
                item {
                    TextButton(onClick = { attempt++ }, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text("Refresh picks")
                    }
                }
                if (failed) {
                    item { Text("Couldn’t load picks. Check your connection and refresh.", Modifier.padding(16.dp)) }
                } else if (shelves == null) {
                    item { CircularProgressIndicator(Modifier.padding(16.dp)) }
                }
                items(shelves.orEmpty()) { shelf ->
                    Text(shelf.name, Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(shelf.items, key = { it.id }) { pick ->
                            Column(
                                Modifier
                                    .width(120.dp)
                                    .clickable { navigator.push(GlobalSearchScreen(pick.title)) },
                            ) {
                                AsyncImage(
                                    model = pick.cover,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(2f / 3f)
                                        .clip(MaterialTheme.shapes.medium),
                                )
                                Text(
                                    pick.title,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
