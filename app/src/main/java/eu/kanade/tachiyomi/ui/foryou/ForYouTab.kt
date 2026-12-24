package eu.kanade.tachiyomi.ui.foryou

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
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
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

private const val RECOM_URL = "https://recom-psi.vercel.app"
private const val FOR_YOU_URL = "$RECOM_URL/api/for-you"
private const val ANILIST_TRACKER = 2L

@Serializable
private data class Pick(val id: Long, val title: String, val cover: String)

@Serializable
private data class Shelf(val name: String, val items: List<Pick>)

@Serializable
private data class ForYou(
    val shelves: List<Shelf>,
    val signedIn: Boolean = false,
    val needsTaste: Boolean = false,
)

private val json = Json { ignoreUnknownKeys = true }

/** Sends only genres and AniList ids from the library, and hides titles already in it. */
private suspend fun loadPicks(): ForYou = withIOContext {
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
        val result = json.decodeFromString<ForYou>(response.body.string())
        result.copy(
            shelves = result.shelves.map { shelf ->
                shelf.copy(items = shelf.items.filter { it.title.lowercase() !in owned })
            },
        )
    }
}

data object ForYouTab : Tab {
    @Suppress("unused")
    private fun readResolve(): Any = ForYouTab

    private var cached: ForYou? = null

    override val options: TabOptions
        @Composable
        get() = TabOptions(
            index = 5u,
            title = stringResource(KMR.strings.for_you),
            icon = rememberVectorPainter(Icons.Outlined.AutoAwesome),
        )

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        var result by remember { mutableStateOf(cached) }
        var failed by remember { mutableStateOf(false) }
        var attempt by remember { mutableIntStateOf(0) }

        LaunchedEffect(attempt) {
            if (attempt == 0 && cached != null && !RecomSync.dirty) return@LaunchedEffect
            failed = false
            RecomSync.pushLibrary()
            RecomSync.dirty = false
            runCatching { loadPicks() }
                .onSuccess {
                    cached = it
                    result = it
                }
                .onFailure { failed = true }
        }

        val shelves = result?.shelves
        // Drop the cache so the tab reloads with the new session after leaving Recom.
        val openRecom = { path: String ->
            cached = null
            RecomSync.forgetSent()
            navigator.push(WebViewScreen(url = RECOM_URL + path, initialTitle = "Recom"))
        }
        val hero = shelves?.firstOrNull { it.items.isNotEmpty() }?.items?.first()

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = null,
                    scrollBehavior = scrollBehavior,
                    actions = {
                        IconButton(onClick = { attempt++ }) {
                            Icon(
                                Icons.Outlined.Refresh,
                                contentDescription = stringResource(KMR.strings.for_you_refresh),
                            )
                        }
                    },
                )
            },
        ) { padding ->
            LazyColumn(contentPadding = padding) {
                item {
                    Text(
                        stringResource(KMR.strings.for_you),
                        Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.headlineLarge,
                    )
                }
                result?.let { item { Account(it, openRecom) } }
                if (result?.signedIn == true) {
                    item {
                        Text(
                            stringResource(KMR.strings.for_you_synced),
                            Modifier.padding(horizontal = 20.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (failed) {
                    item { Text(stringResource(KMR.strings.for_you_load_error), Modifier.padding(20.dp)) }
                } else if (shelves == null) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (hero == null) {
                    item { Text(stringResource(KMR.strings.for_you_empty), Modifier.padding(20.dp)) }
                }
                if (hero != null) {
                    item { HeroPick(hero) { navigator.push(GlobalSearchScreen(hero.title, offerExtensions = true)) } }
                }
                items(shelves.orEmpty()) { shelf ->
                    val picks = shelf.items.filter { it.id != hero?.id }
                    if (picks.isEmpty()) return@items
                    Text(
                        shelf.name,
                        Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(picks, key = { it.id }) { pick ->
                            PickCard(pick) { navigator.push(GlobalSearchScreen(pick.title, offerExtensions = true)) }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun Account(result: ForYou, open: (String) -> Unit) {
    val links = when {
        !result.signedIn -> listOf(
            KMR.strings.for_you_sign_in to "/login",
            KMR.strings.for_you_create_account to "/signup",
        )
        result.needsTaste -> listOf(KMR.strings.for_you_taste_setup to "/onboarding")
        else -> listOf(
            KMR.strings.for_you_discover to "/discover",
            KMR.strings.for_you_library to "/library",
            KMR.strings.for_you_profile to "/profile",
        )
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(links) { (label, path) ->
            OutlinedButton(onClick = { open(path) }) { Text(stringResource(label)) }
        }
    }
}

@Composable
private fun HeroPick(pick: Pick, onClick: () -> Unit) {
    Box(
        Modifier
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .fillMaxWidth()
            .aspectRatio(4f / 5f)
            .shadow(
                elevation = 20.dp,
                shape = RoundedCornerShape(24.dp),
                ambientColor = MaterialTheme.colorScheme.primary,
                spotColor = MaterialTheme.colorScheme.primary,
            )
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = pick.cover,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.9f))),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
            Text(
                stringResource(KMR.strings.for_you_top_pick),
                color = Color.White.copy(alpha = 0.75f),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                pick.title,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.headlineMedium,
            )
        }
    }
}

@Composable
private fun PickCard(pick: Pick, onClick: () -> Unit) {
    Column(Modifier.width(148.dp).clickable(onClick = onClick)) {
        AsyncImage(
            model = pick.cover,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .shadow(
                    elevation = 10.dp,
                    shape = MaterialTheme.shapes.medium,
                    ambientColor = MaterialTheme.colorScheme.primary,
                    spotColor = MaterialTheme.colorScheme.primary,
                )
                .clip(MaterialTheme.shapes.medium),
        )
        Text(
            pick.title,
            Modifier.padding(top = 8.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
