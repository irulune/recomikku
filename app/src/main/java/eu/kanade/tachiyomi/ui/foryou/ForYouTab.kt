package eu.kanade.tachiyomi.ui.foryou

import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.TabOptions
import coil3.compose.AsyncImage
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppTitle
import eu.kanade.presentation.components.UpdatesButton
import eu.kanade.presentation.util.Tab
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.putJsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

private const val RECOM_URL = "https://recom-psi.vercel.app"
private const val FOR_YOU_URL = "$RECOM_URL/api/for-you"
private const val ANILIST_TRACKER = 2L

@Serializable
data class Pick(val id: Long, val title: String, val cover: String) : java.io.Serializable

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

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val snackbar = remember { SnackbarHostState() }
        var result by remember { mutableStateOf(cached) }
        var loading by remember { mutableStateOf(false) }
        var failed by remember { mutableStateOf(false) }
        var attempt by remember { mutableIntStateOf(0) }
        var selected by remember { mutableStateOf<Pick?>(null) }

        // Releases the splash screen now that this is the first tab.
        LaunchedEffect(Unit) { (context as? MainActivity)?.ready = true }
        LaunchedEffect(Unit) { RecomImport.start() }

        LaunchedEffect(attempt) {
            if (attempt == 0 && cached != null && !RecomSync.dirty) return@LaunchedEffect
            failed = false
            loading = true
            RecomSync.pushLibrary()
            RecomSync.dirty = false
            runCatching { loadPicks() }
                .onSuccess {
                    cached = it
                    result = it
                    loading = false
                    if (attempt > 0) snackbar.showSnackbar(context.stringResource(KMR.strings.for_you_updated))
                }
                .onFailure {
                    failed = true
                    loading = false
                    if (result != null) snackbar.showSnackbar(context.stringResource(KMR.strings.for_you_load_error))
                }
        }

        // Drop the cache so the tab reloads with the new session after leaving Recom.
        val openRecom = { path: String ->
            cached = null
            RecomSync.forgetSent()
            if (path == "/login" || path == "/signup") {
                navigator.push(LoginScreen(path == "/signup"))
            } else {
                navigator.push(WebViewScreen(url = RECOM_URL + path, initialTitle = "Recom"))
            }
        }
        val shelves = result?.shelves.orEmpty()
            .map { it.copy(items = it.items.distinctBy(Pick::id)) }
            .filter { it.items.isNotEmpty() }

        val listState = rememberLazyListState()
        val solid by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 || result == null } }

        Scaffold(
            tabletMaxWidth = Dp.Unspecified,
            topBar = {
                val background = MaterialTheme.colorScheme.background
                AppBar(
                    titleContent = { AppTitle() },
                    modifier = if (solid) {
                        Modifier
                    } else {
                        Modifier.background(Brush.verticalGradient(listOf(background, Color.Transparent)))
                    },
                    backgroundColor = if (solid) background else Color.Transparent,
                    actions = {
                        // KMK -->
                        FilledTonalButton(
                            onClick = {
                                val picks = ArrayList(shelves.flatMap { it.items }.distinctBy(Pick::id))
                                navigator.push(RecomDiscoverScreen(picks))
                            },
                            enabled = shelves.isNotEmpty(),
                            shape = CircleShape,
                        ) { Text(stringResource(KMR.strings.recom_discover)) }
                        // KMK <--
                        IconButton(onClick = { openRecom("/profile") }) {
                            Icon(Icons.Outlined.AccountCircle, stringResource(KMR.strings.for_you_profile))
                        }
                        IconButton(onClick = { navigator.push(RecomSearchScreen()) }) {
                            Icon(Icons.Outlined.Search, stringResource(MR.strings.action_search))
                        }
                        UpdatesButton()
                    },
                )
            },
            snackbarHost = { SnackbarHost(snackbar) },
        ) { padding ->
            val state = when {
                result != null -> 2
                failed -> 1
                else -> 0
            }
            PullRefresh(
                refreshing = loading && result != null,
                enabled = !loading,
                onRefresh = { attempt++ },
                indicatorPadding = padding,
            ) {
                Crossfade(state, animationSpec = tween(350), label = "forYou") { current ->
                    when (current) {
                        0 -> Skeleton(Modifier.padding(padding))
                        1 -> Column(
                            Modifier.fillMaxSize().padding(padding).padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(stringResource(KMR.strings.for_you_load_error), textAlign = TextAlign.Center)
                            Button(onClick = { attempt++ }, modifier = Modifier.padding(top = 16.dp)) {
                                Text(stringResource(KMR.strings.for_you_retry))
                            }
                        }
                        else -> LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(bottom = padding.calculateBottomPadding()),
                        ) {
                            if (shelves.isEmpty()) {
                                item { Text(stringResource(KMR.strings.for_you_empty), Modifier.padding(padding).padding(20.dp)) }
                            } else {
                                item {
                                    val height = Modifier.fillParentMaxHeight(if (isTabletUi()) 0.65f else 0.75f)
                                    Billboard(shelves.first().items.take(5), selected != null, height) { selected = it }
                                }
                            }
                            result?.takeIf { !it.signedIn || it.needsTaste }?.let { item { Account(it, openRecom) } }
                            itemsIndexed(shelves, key = { index, shelf -> "$index-${shelf.name}" }) { index, shelf ->
                                ShelfRow(shelf, ranked = index == 0, Modifier.animateItem()) { selected = it }
                            }
                            item { Spacer(Modifier.height(24.dp)) }
                        }
                    }
                }
            }
        }

        selected?.let { pick ->
            ModalBottomSheet(onDismissRequest = { selected = null }) {
                Row(Modifier.padding(horizontal = 20.dp)) {
                    Cover(pick, Modifier.width(112.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp)))
                    Text(pick.title, Modifier.padding(start = 16.dp), style = MaterialTheme.typography.titleLarge)
                }
                Button(
                    onClick = {
                        selected = null
                        navigator.push(GlobalSearchScreen(pick.title, offerExtensions = true))
                    },
                    modifier = Modifier.fillMaxWidth().padding(20.dp).height(52.dp),
                ) {
                    Text(stringResource(KMR.strings.for_you_find_sources))
                }
            }
        }
    }
}

@Composable
private fun rememberMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
}

/** Springs down while held and ticks on tap. */
@Composable
private fun Modifier.pressable(onClick: () -> Unit): Modifier {
    val view = LocalView.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.95f else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "press",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.clickable(interactionSource = source, indication = null) {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        onClick()
    }
}

@Composable
private fun Cover(pick: Pick, modifier: Modifier) {
    AsyncImage(
        model = pick.cover,
        contentDescription = pick.title,
        contentScale = ContentScale.Crop,
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

@Composable
private fun Billboard(picks: List<Pick>, paused: Boolean, modifier: Modifier, onSelect: (Pick) -> Unit) {
    val pager = rememberPagerState { picks.size }
    val motion = rememberMotion()
    LaunchedEffect(pager.settledPage, paused, picks.size) {
        if (motion && !paused && picks.size > 1) {
            delay(6_000)
            if (!pager.isScrollInProgress) {
                pager.animateScrollToPage((pager.currentPage + 1) % picks.size, animationSpec = tween(700))
            }
        }
    }
    val zoom = remember { Animatable(1f) }
    LaunchedEffect(pager.settledPage) {
        zoom.snapTo(1f)
        if (motion) zoom.animateTo(1.08f, tween(6_500, easing = LinearEasing))
    }
    val tablet = isTabletUi()
    HorizontalPager(pager, modifier) { page ->
        val pick = picks[page]
        Box(Modifier.fillMaxSize().clipToBounds().pressable { onSelect(pick) }) {
            Cover(
                pick,
                Modifier.matchParentSize().graphicsLayer {
                    alpha = if (tablet) 0.35f else 1f
                    val s = if (page == pager.settledPage) zoom.value else 1f
                    scaleX = s
                    scaleY = s
                },
            )
            Box(
                Modifier.matchParentSize()
                    .background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(0.92f))),
            )
            if (tablet) {
                Cover(
                    pick,
                    Modifier.align(Alignment.CenterEnd).padding(end = 48.dp).fillMaxHeight(0.75f)
                        .aspectRatio(2f / 3f, matchHeightConstraintsFirst = true).clip(RoundedCornerShape(20.dp)),
                )
            }
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth(if (tablet) 0.5f else 1f).padding(20.dp)) {
                Text(
                    stringResource(KMR.strings.for_you_top_pick),
                    color = MaterialTheme.colorScheme.primary,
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
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.Center) {
        repeat(picks.size) { index ->
            val width by animateDpAsState(if (index == pager.currentPage) 20.dp else 6.dp, label = "dot")
            Box(
                Modifier.padding(horizontal = 3.dp).size(width, 6.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(if (index == pager.currentPage) 1f else 0.35f)),
            )
        }
    }
}

@Composable
private fun ShelfRow(shelf: Shelf, ranked: Boolean, modifier: Modifier, onSelect: (Pick) -> Unit) {
    val list = rememberLazyListState()
    Column(modifier) {
        Text(
            shelf.name,
            Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 12.dp),
            style = MaterialTheme.typography.titleLarge,
        )
        LazyRow(
            state = list,
            flingBehavior = rememberSnapFlingBehavior(list),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            itemsIndexed(if (ranked) shelf.items.take(10) else shelf.items, key = { _, it -> it.id }) { index, pick ->
                Row(verticalAlignment = Alignment.Bottom) {
                    if (ranked) {
                        Text(
                            "${index + 1}",
                            fontSize = 80.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Column(Modifier.width(if (isTabletUi()) 160.dp else 118.dp).pressable { onSelect(pick) }) {
                        Cover(pick, Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp)))
                        Text(
                            pick.title,
                            Modifier.padding(top = 8.dp),
                            minLines = 2,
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

@Composable
private fun Skeleton(modifier: Modifier) {
    val motion = rememberMotion()
    val shift by rememberInfiniteTransition(label = "shimmer").animateFloat(
        0f,
        if (motion) 2000f else 0f,
        infiniteRepeatable(tween(1300, easing = LinearEasing)),
        label = "shift",
    )
    val base = MaterialTheme.colorScheme.surfaceContainer
    val brush = Brush.linearGradient(
        listOf(base, MaterialTheme.colorScheme.surfaceContainerHighest, base),
        start = Offset(shift - 600f, 0f),
        end = Offset(shift, 300f),
    )
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        val ratio = if (isTabletUi()) 2f else 4f / 5f
        Box(Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(24.dp)).background(brush))
        Box(Modifier.padding(top = 36.dp).size(180.dp, 22.dp).clip(RoundedCornerShape(8.dp)).background(brush))
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            repeat(if (isTabletUi()) 6 else 3) {
                Box(Modifier.weight(1f).aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp)).background(brush))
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
    Column(Modifier.padding(bottom = 8.dp)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(links) { (label, path) ->
                FilledTonalButton(onClick = { open(path) }) { Text(stringResource(label)) }
            }
        }
    }
}
