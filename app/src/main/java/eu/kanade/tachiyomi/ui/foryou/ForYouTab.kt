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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import coil3.compose.AsyncImage
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppTitle
import eu.kanade.presentation.components.UpdatesButton
import eu.kanade.presentation.util.Tab
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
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
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.text.DecimalFormat

private const val RECOM_URL = "https://getrecom.vercel.app"
private const val FOR_YOU_URL = "$RECOM_URL/api/for-you"
private const val ANILIST_TRACKER = 2L
private const val HERO_DURATION_MS = 6_500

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
private val chapterFormat = DecimalFormat("#.##")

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
        val tabNavigator = LocalTabNavigator.current
        val context = LocalContext.current
        val snackbar = remember { SnackbarHostState() }
        val tablet = isTabletUi()
        var result by remember { mutableStateOf(cached) }
        var loading by remember { mutableStateOf(false) }
        var failed by remember { mutableStateOf(false) }
        var attempt by remember { mutableIntStateOf(0) }
        var selected by remember { mutableStateOf<Pick?>(null) }
        var originFilter by remember { mutableStateOf<String?>(null) }

        val history by remember {
            Injekt.get<GetHistory>().subscribe(
                query = "",
                unfinishedManga = true,
                unfinishedChapter = null,
                nonLibraryEntries = false,
            )
        }.collectAsState(initial = emptyList())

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

        val allShelves = result?.shelves.orEmpty()
            .map { it.copy(items = it.items.distinctBy(Pick::id)) }
            .filter { it.items.isNotEmpty() }
        val allPicks = remember(allShelves) { allShelves.flatMap { it.items }.distinctBy(Pick::id) }

        val shelves = remember(allShelves, originFilter) {
            if (originFilter == null) {
                allShelves
            } else {
                allShelves.map { shelf ->
                    shelf.copy(
                        items = shelf.items.filter { pick ->
                            val meta = RecomMetadata.peek(pick.id)
                            meta == null || meta.origin == originFilter
                        },
                    )
                }.filter { it.items.isNotEmpty() }
            }
        }

        val listState = rememberLazyListState()
        val solid by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 || result == null } }

        Scaffold(
            tabletMaxWidth = Dp.Unspecified,
            topBar = {
                val background = MaterialTheme.colorScheme.background
                AppBar(
                    titleContent = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!tablet) {
                                Image(
                                    painter = painterResource(R.drawable.ic_launcher_foreground),
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)),
                                )
                            }
                            AppTitle()
                        }
                    },
                    modifier = if (solid) {
                        Modifier
                    } else {
                        Modifier.background(Brush.verticalGradient(listOf(background.copy(alpha = 0.88f), Color.Transparent)))
                    },
                    backgroundColor = if (solid) background else Color.Transparent,
                    actions = {
                        // KMK -->
                        FilledTonalButton(
                            onClick = { navigator.push(RecomDiscoverScreen(ArrayList(allPicks))) },
                            enabled = allPicks.isNotEmpty(),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        ) { Text(stringResource(KMR.strings.recom_discover), style = MaterialTheme.typography.labelLarge) }
                        UpdatesButton()
                        IconButton(onClick = { openRecom("/profile") }) {
                            Icon(Icons.Outlined.AccountCircle, stringResource(KMR.strings.for_you_profile))
                        }
                        // KMK <--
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
                        1 -> Box(
                            Modifier.fillMaxSize().padding(padding).padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            RecomEmptyState(
                                icon = Icons.Outlined.WifiOff,
                                title = stringResource(KMR.strings.for_you_load_error),
                                actionLabel = stringResource(KMR.strings.for_you_retry),
                                onAction = { attempt++ },
                            )
                        }
                        else -> LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 16.dp),
                        ) {
                            if (allShelves.isEmpty()) {
                                item {
                                    Text(
                                        stringResource(KMR.strings.for_you_empty),
                                        Modifier.padding(padding).padding(20.dp),
                                    )
                                }
                            } else {
                                item(key = "billboard") {
                                    val heroHeight = Modifier.fillParentMaxHeight(if (tablet) 0.56f else 0.64f)
                                    Billboard(
                                        picks = allShelves.first().items.take(5),
                                        paused = selected != null,
                                        modifier = heroHeight,
                                        onSelect = { selected = it },
                                        onFindSources = {
                                            navigator.push(GlobalSearchScreen(it.title, offerExtensions = true))
                                        },
                                    )
                                }
                                item(key = "origin_pills") {
                                    OriginFilterRow(
                                        selected = originFilter,
                                        onSelect = { originFilter = it },
                                    )
                                }
                            }

                            // KMK -->
                            if (history.isNotEmpty()) {
                                item(key = "continue_reading") {
                                    ContinueReadingRow(
                                        items = history.take(12),
                                        onResume = { item ->
                                            context.startActivity(
                                                ReaderActivity.newIntent(context, item.mangaId, item.chapterId),
                                            )
                                        },
                                        onOpenLibrary = { tabNavigator.current = LibraryTab },
                                    )
                                }
                            }
                            // KMK <--

                            result?.takeIf { !it.signedIn || it.needsTaste }?.let {
                                item(key = "account") { Account(it, openRecom) }
                            }

                            itemsIndexed(shelves, key = { index, shelf -> "$index-${shelf.name}" }) { index, shelf ->
                                val title = if (index == 0) stringResource(KMR.strings.recom_top_ten) else shelf.name
                                ShelfRow(
                                    title = title,
                                    items = shelf.items,
                                    ranked = index == 0,
                                    modifier = Modifier.animateItem(),
                                    onSelect = { selected = it },
                                )
                            }
                            item { Spacer(Modifier.height(24.dp)) }
                        }
                    }
                }
            }
        }

        selected?.let { pick ->
            TitleDetailOverlay(
                pick = pick,
                similar = allPicks.filter { it.id != pick.id }.take(4),
                onDismiss = { selected = null },
                onSelectSimilar = { selected = it },
                onFindSources = {
                    selected = null
                    navigator.push(GlobalSearchScreen(pick.title, offerExtensions = true))
                },
                onOpenManga = { mangaId ->
                    selected = null
                    navigator.push(MangaScreen(mangaId))
                },
            )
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
private fun Billboard(
    picks: List<Pick>,
    paused: Boolean,
    modifier: Modifier,
    onSelect: (Pick) -> Unit,
    onFindSources: (Pick) -> Unit,
) {
    val pager = rememberPagerState { picks.size }
    val motion = rememberMotion()
    val tablet = isTabletUi()
    val progress = remember { Animatable(0f) }

    LaunchedEffect(pager.settledPage, paused, picks.size) {
        progress.snapTo(0f)
        if (!paused && picks.size > 1) {
            if (motion) {
                progress.animateTo(1f, tween(HERO_DURATION_MS, easing = LinearEasing))
            } else {
                delay(HERO_DURATION_MS.toLong())
            }
            if (!pager.isScrollInProgress) {
                pager.animateScrollToPage((pager.currentPage + 1) % picks.size, animationSpec = tween(700))
            }
        }
    }

    val zoom = remember { Animatable(1f) }
    LaunchedEffect(pager.settledPage) {
        zoom.snapTo(1f)
        if (motion) zoom.animateTo(1.07f, tween(HERO_DURATION_MS + 300, easing = LinearEasing))
    }

    val background = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Box(modifier) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
            val pick = picks[page]
            var meta by remember(pick.id) { mutableStateOf(RecomMetadata.peek(pick.id)) }
            LaunchedEffect(pick.id) {
                if (meta == null) meta = RecomMetadata.get(pick.id)
            }

            Box(Modifier.fillMaxSize().clipToBounds().pressable { onSelect(pick) }) {
                Cover(
                    pick,
                    Modifier.matchParentSize().graphicsLayer {
                        alpha = if (tablet) 0.42f else 1f
                        val s = if (page == pager.settledPage) zoom.value else 1f
                        scaleX = s
                        scaleY = s
                    },
                )
                Box(
                    Modifier.matchParentSize().background(
                        if (tablet) {
                            Brush.horizontalGradient(
                                0.0f to background.copy(alpha = 0.96f),
                                0.45f to background.copy(alpha = 0.72f),
                                1.0f to Color.Transparent,
                            )
                        } else {
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.35f),
                                0.35f to Color.Transparent,
                                0.60f to background.copy(alpha = 0.78f),
                                1.0f to background,
                            )
                        },
                    ),
                )
                if (tablet) {
                    Box(
                        Modifier.matchParentSize().background(
                            Brush.verticalGradient(0.55f to Color.Transparent, 1.0f to background),
                        ),
                    )
                    Cover(
                        pick,
                        Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 48.dp, top = 28.dp)
                            .fillMaxHeight(0.76f)
                            .aspectRatio(2f / 3f, matchHeightConstraintsFirst = true)
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(20.dp)),
                    )
                }

                Column(
                    modifier = Modifier
                        .align(if (tablet) Alignment.BottomStart else Alignment.BottomCenter)
                        .fillMaxWidth(if (tablet) 0.56f else 1f)
                        .padding(horizontal = if (tablet) 32.dp else 20.dp, vertical = 28.dp),
                    horizontalAlignment = if (tablet) Alignment.Start else Alignment.CenterHorizontally,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 8.dp),
                    ) {
                        Surface(color = primary, shape = CircleShape) {
                            Text(
                                text = stringResource(KMR.strings.for_you_top_pick),
                                color = onPrimary,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                        meta?.originLabel?.let {
                            Text(it, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelLarge)
                        }
                        meta?.score?.let { score ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Icon(
                                    Icons.Outlined.Star,
                                    contentDescription = null,
                                    tint = primary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "${score / 10.0}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    Text(
                        pick.title,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = if (tablet) TextAlign.Start else TextAlign.Center,
                        style = if (tablet) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                    )

                    meta?.synopsis?.let { desc ->
                        Text(
                            text = desc,
                            color = Color.White.copy(alpha = 0.80f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = if (tablet) TextAlign.Start else TextAlign.Center,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }

                    Row(
                        modifier = Modifier.padding(top = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = { onFindSources(pick) },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(KMR.strings.for_you_find_sources), fontWeight = FontWeight.Bold)
                        }
                        FilledTonalButton(
                            onClick = { onSelect(pick) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color.White.copy(alpha = 0.16f),
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(KMR.strings.recom_details), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Progress dots
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(picks.size) { index ->
                val active = index == pager.currentPage
                val width by animateDpAsState(if (active) 26.dp else 7.dp, label = "dot")
                Box(
                    Modifier
                        .size(width, 5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.28f)),
                ) {
                    if (active) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(if (motion) progress.value else 1f)
                                .clip(CircleShape)
                                .background(primary),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OriginFilterRow(selected: String?, onSelect: (String?) -> Unit) {
    val options = listOf(
        null to KMR.strings.recom_origin_all,
        "KR" to KMR.strings.recom_origin_manhwa,
        "JP" to KMR.strings.recom_origin_manga,
        "CN" to KMR.strings.recom_origin_manhua,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (code, labelRes) ->
            FilterChip(
                selected = selected == code,
                onClick = { onSelect(code) },
                label = { Text(stringResource(labelRes)) },
                shape = CircleShape,
            )
        }
    }
}

@Composable
private fun ContinueReadingRow(
    items: List<HistoryWithRelations>,
    onResume: (HistoryWithRelations) -> Unit,
    onOpenLibrary: () -> Unit,
) {
    val tablet = isTabletUi()
    val cardWidth = if (tablet) 224.dp else 192.dp
    Column(Modifier.padding(top = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(KMR.strings.recom_continue_reading),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            TextButton(onClick = onOpenLibrary) {
                Text(stringResource(KMR.strings.for_you_library))
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { it.id }) { item ->
                val pct = if (item.totalCountCalculated > 0) {
                    (item.readCountCalculated.toFloat() / item.totalCountCalculated.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.width(cardWidth).pressable { onResume(item) },
                ) {
                    Column {
                        Box(Modifier.fillMaxWidth().height(98.dp)) {
                            AsyncImage(
                                model = item.coverData,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
                            )
                            Box(
                                Modifier.matchParentSize().background(
                                    Brush.verticalGradient(0.25f to Color.Transparent, 1f to Color.Black.copy(0.78f)),
                                ),
                            )
                            if (item.chapterNumber >= 0 && item.totalCountCalculated > 0) {
                                Text(
                                    text = stringResource(
                                        KMR.strings.recom_ch_progress,
                                        chapterFormat.format(item.chapterNumber),
                                        item.totalCountCalculated.toInt(),
                                    ),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).size(30.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.PlayArrow,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(5.dp),
                                )
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(3.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                            Box(
                                Modifier.fillMaxHeight().fillMaxWidth(pct)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                        Text(
                            text = item.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShelfRow(
    title: String,
    items: List<Pick>,
    ranked: Boolean,
    modifier: Modifier,
    onSelect: (Pick) -> Unit,
) {
    val list = rememberLazyListState()
    val tablet = isTabletUi()
    val coverWidth = if (tablet) 142.dp else 112.dp
    Column(modifier) {
        Text(
            title,
            Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
        )
        LazyRow(
            state = list,
            flingBehavior = rememberSnapFlingBehavior(list),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(if (ranked) 8.dp else 12.dp),
        ) {
            itemsIndexed(if (ranked) items.take(10) else items, key = { _, it -> it.id }) { index, pick ->
                if (ranked) {
                    RankedPosterItem(
                        rank = index + 1,
                        pick = pick,
                        coverWidth = coverWidth,
                        onClick = { onSelect(pick) },
                    )
                } else {
                    Column(Modifier.width(coverWidth).pressable { onSelect(pick) }) {
                        Cover(
                            pick,
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                        )
                        Text(
                            pick.title,
                            Modifier.padding(top = 6.dp),
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

/** Netflix-inspired overlapped hollow metallic rank numeral tucked behind the cover poster. */
@Composable
private fun RankedPosterItem(
    rank: Int,
    pick: Pick,
    coverWidth: Dp,
    onClick: () -> Unit,
) {
    val numeralSize = if (isTabletUi()) 104.sp else 88.sp
    val strokeColor = MaterialTheme.colorScheme.primary
    val fillColor = MaterialTheme.colorScheme.background.copy(alpha = 0.90f)
    val xOverlap = if (rank >= 10) (-22).dp else (-18).dp

    Box(
        modifier = Modifier
            .pressable(onClick)
            .padding(end = 6.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        // Back layer: fill + stroke numeral
        Box(modifier = Modifier.zIndex(0f).padding(bottom = 26.dp)) {
            Text(
                text = "$rank",
                fontSize = numeralSize,
                fontWeight = FontWeight.Black,
                color = fillColor,
                lineHeight = numeralSize,
            )
            Text(
                text = "$rank",
                fontSize = numeralSize,
                fontWeight = FontWeight.Black,
                color = strokeColor,
                lineHeight = numeralSize,
                style = TextStyle(
                    drawStyle = Stroke(miter = 6f, width = 7f, join = StrokeJoin.Round),
                ),
            )
        }

        // Front layer: rounded poster tucked slightly over the numeral
        Column(
            modifier = Modifier
                .zIndex(1f)
                .padding(start = if (rank >= 10) 68.dp else 44.dp)
                .offset(x = xOverlap)
                .width(coverWidth),
        ) {
            Cover(
                pick,
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
            )
            Text(
                pick.title,
                Modifier.padding(top = 6.dp),
                minLines = 1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TitleDetailOverlay(
    pick: Pick,
    similar: List<Pick>,
    onDismiss: () -> Unit,
    onSelectSimilar: (Pick) -> Unit,
    onFindSources: () -> Unit,
    onOpenManga: (Long) -> Unit,
) {
    val tablet = isTabletUi()
    var meta by remember(pick.id) { mutableStateOf(RecomMetadata.peek(pick.id)) }
    var localManga by remember(pick.id) { mutableStateOf<Manga?>(null) }

    LaunchedEffect(pick.id) {
        if (meta == null) meta = RecomMetadata.get(pick.id)
        localManga = Injekt.get<GetLibraryManga>().await()
            .firstOrNull { it.manga.title.equals(pick.title, ignoreCase = true) }?.manga
    }

    val bodyContent: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            // Backdrop banner
            Box(Modifier.fillMaxWidth().height(176.dp)) {
                Cover(pick, Modifier.fillMaxSize())
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.25f),
                            1f to MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    ),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .background(Color.Black.copy(alpha = 0.52f), CircleShape),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, tint = Color.White)
                }
            }

            Column(Modifier.padding(horizontal = 20.dp).offset(y = (-36).dp)) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Cover(
                        pick,
                        Modifier
                            .width(96.dp)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(14.dp))
                            .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                    )
                    Column(Modifier.weight(1f).padding(bottom = 4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            meta?.originLabel?.let {
                                Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                            meta?.statusLabel?.let {
                                Text("· $it", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            meta?.score?.let {
                                Text("· ${it / 10.0}★", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            pick.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        meta?.chapters?.let { ch ->
                            Text(
                                stringResource(KMR.strings.recom_chapters_count, ch),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onFindSources,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(KMR.strings.for_you_find_sources), fontWeight = FontWeight.Bold)
                    }
                    localManga?.let { manga ->
                        OutlinedButton(
                            onClick = { onOpenManga(manga.id) },
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(stringResource(KMR.strings.recom_open_in_library))
                        }
                    }
                }

                meta?.synopsis?.let { desc ->
                    Text(
                        desc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                        modifier = Modifier.padding(top = 14.dp),
                    )
                }

                if (meta?.genres?.isNotEmpty() == true) {
                    FlowRow(
                        modifier = Modifier.padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        meta!!.genres.take(6).forEach { g ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Text(
                                    g,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }

                localManga?.let { manga ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                    ) {
                        RecomRating(manga)
                    }
                }

                if (similar.isNotEmpty()) {
                    Text(
                        stringResource(KMR.strings.recom_more_like_this),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 18.dp, bottom = 10.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        similar.forEach { sim ->
                            Column(Modifier.weight(1f).pressable { onSelectSimilar(sim) }) {
                                Cover(
                                    sim,
                                    Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(10.dp)),
                                )
                                Text(
                                    sim.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (tablet) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.widthIn(max = 660.dp).heightIn(max = 620.dp).padding(24.dp),
            ) {
                bodyContent()
            }
        }
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            dragHandle = null,
        ) {
            bodyContent()
        }
    }
}

@Composable
private fun Skeleton(modifier: Modifier) {
    val brush = rememberShimmerBrush()
    val tablet = isTabletUi()
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Hero billboard skeleton
        val ratio = if (tablet) 2.2f else 0.86f
        ShimmerBox(
            modifier = Modifier.fillMaxWidth().aspectRatio(ratio),
            shape = RoundedCornerShape(24.dp),
            brush = brush,
        )
        // Origin pills skeleton
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(4) {
                ShimmerBox(
                    modifier = Modifier.size(width = if (it == 0) 56.dp else 78.dp, height = 32.dp),
                    shape = CircleShape,
                    brush = brush,
                )
            }
        }
        // Continue reading rail skeleton
        ShimmerBox(modifier = Modifier.size(168.dp, 20.dp), shape = RoundedCornerShape(8.dp), brush = brush)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(if (tablet) 4 else 2) {
                ShimmerBox(
                    modifier = Modifier.weight(1f).height(112.dp),
                    shape = RoundedCornerShape(16.dp),
                    brush = brush,
                )
            }
        }
        // Top 10 shelf skeleton
        ShimmerBox(modifier = Modifier.size(192.dp, 20.dp), shape = RoundedCornerShape(8.dp), brush = brush)
        PosterGridSkeleton(columns = if (tablet) 5 else 3, rows = 1)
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
        else -> emptyList()
    }
    if (links.isEmpty()) return
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(links) { (label, path) ->
                FilledTonalButton(onClick = { open(path) }, shape = CircleShape) { Text(stringResource(label)) }
            }
        }
    }
}
