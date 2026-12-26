package eu.kanade.tachiyomi.ui.foryou

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.abs

// KMK -->
/** The website's Discover deck: stacked swipe cards with drag stamps and a tablet split metadata panel. */
class RecomDiscoverScreen(private val picks: ArrayList<Pick>) : Screen() {
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { RecomDiscoverScreenModel() }
        val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
        val tablet = isTabletUi()
        var index by rememberSaveable { mutableIntStateOf(0) }
        var likedCount by rememberSaveable { mutableIntStateOf(0) }
        var savedCount by rememberSaveable { mutableIntStateOf(0) }
        var passedCount by rememberSaveable { mutableIntStateOf(0) }
        var lastAction by rememberSaveable { mutableStateOf<String?>(null) }
        var x by remember { mutableFloatStateOf(0f) }
        var y by remember { mutableFloatStateOf(0f) }
        val top = picks.getOrNull(index)
        val next = picks.getOrNull(index + 1)

        var meta by remember(top?.id) { mutableStateOf(top?.let { RecomMetadata.peek(it.id) }) }
        var metaLoading by remember(top?.id) { mutableStateOf(top != null && meta == null) }
        LaunchedEffect(top?.id) {
            if (top != null && meta == null) {
                metaLoading = true
                meta = RecomMetadata.get(top.id)
                metaLoading = false
            }
        }

        fun act(action: String) {
            val pick = picks.getOrNull(index) ?: return
            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
            when (action) {
                "like" -> likedCount++
                "save" -> savedCount++
                "pass" -> passedCount++
            }
            lastAction = action
            index++
            x = 0f
            y = 0f
            screenModel.swipe(pick.id, action)
        }

        fun undo() {
            if (screenModel.undo()) {
                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                when (lastAction) {
                    "like" -> if (likedCount > 0) likedCount--
                    "save" -> if (savedCount > 0) savedCount--
                    "pass" -> if (passedCount > 0) passedCount--
                }
                lastAction = null
                index--
            }
        }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(KMR.strings.recom_discover),
                    navigateUp = navigator::pop,
                    actions = {
                        if (top != null) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.padding(end = 12.dp),
                            ) {
                                Text(
                                    text = "${index + 1} / ${picks.size}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                        }
                    },
                )
            },
        ) { padding ->
            if (top == null) {
                Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
                    RecomEmptyState(
                        icon = Icons.Outlined.Favorite,
                        title = stringResource(KMR.strings.recom_discover_done),
                        subtitle = stringResource(
                            KMR.strings.recom_discover_summary,
                            likedCount,
                            savedCount,
                            passedCount,
                        ),
                        actionLabel = stringResource(KMR.strings.recom_restart_deck),
                        onAction = {
                            index = 0
                            likedCount = 0
                            savedCount = 0
                            passedCount = 0
                            lastAction = null
                        },
                    )
                }
                return@Scaffold
            }

            val likeAlpha = (x / 200f).coerceIn(0f, 1f)
            val passAlpha = (-x / 200f).coerceIn(0f, 1f)
            val saveAlpha = ((-y - abs(x) * 0.4f) / 200f).coerceIn(0f, 1f)

            val deckContent: @Composable (Modifier) -> Unit = { deckMod ->
                Column(
                    modifier = deckMod,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = true)
                            .aspectRatio(2f / 3f, matchHeightConstraintsFirst = true),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (next != null) {
                            AsyncImage(
                                model = next.cover,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = 0.93f
                                        scaleY = 0.93f
                                        translationY = 26f
                                        alpha = 0.55f
                                    }
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationX = x
                                    translationY = y
                                    rotationZ = x / 32f
                                }
                                .clip(RoundedCornerShape(24.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
                                .pointerInput(top.id) {
                                    detectDragGestures(
                                        onDragEnd = {
                                            val limit = 85.dp.toPx()
                                            when {
                                                -y > limit && -y > abs(x) -> act("save")
                                                x > limit -> act("like")
                                                x < -limit -> act("pass")
                                                else -> {
                                                    x = 0f
                                                    y = 0f
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            x = 0f
                                            y = 0f
                                        },
                                    ) { change, drag ->
                                        change.consume()
                                        x += drag.x
                                        y += drag.y
                                    }
                                },
                        ) {
                            AsyncImage(
                                model = meta?.extraLargeCover ?: top.cover,
                                contentDescription = top.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
                            )
                            Box(
                                Modifier.matchParentSize().background(
                                    Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(0.9f)),
                                ),
                            )

                            // Live Drag Stamps
                            if (likeAlpha > 0.02f) {
                                Surface(
                                    color = Color.Transparent,
                                    border = BorderStroke(3.dp, Color(0xFF4ADE80)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(20.dp)
                                        .graphicsLayer {
                                            alpha = likeAlpha
                                            rotationZ = -12f
                                        },
                                ) {
                                    Text(
                                        stringResource(KMR.strings.recom_like).uppercase(),
                                        color = Color(0xFF4ADE80),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            if (passAlpha > 0.02f) {
                                Surface(
                                    color = Color.Transparent,
                                    border = BorderStroke(3.dp, Color(0xFFFF6B7A)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(20.dp)
                                        .graphicsLayer {
                                            alpha = passAlpha
                                            rotationZ = 12f
                                        },
                                ) {
                                    Text(
                                        stringResource(KMR.strings.recom_pass).uppercase(),
                                        color = Color(0xFFFF6B7A),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            if (saveAlpha > 0.02f) {
                                Surface(
                                    color = Color.Transparent,
                                    border = BorderStroke(3.dp, MaterialTheme.colorScheme.primary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 112.dp)
                                        .graphicsLayer { alpha = saveAlpha },
                                ) {
                                    Text(
                                        stringResource(KMR.strings.recom_save).uppercase(),
                                        color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    meta?.originLabel?.let {
                                        Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    }
                                    meta?.score?.let {
                                        Text("${it / 10.0}★", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(
                                    top.title,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Black,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        stringResource(KMR.strings.recom_swipe_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedIconButton(
                            onClick = { act("pass") },
                            modifier = Modifier.size(56.dp),
                            border = BorderStroke(2.dp, Color(0xFFFF6B7A).copy(alpha = 0.6f)),
                            colors = IconButtonDefaults.outlinedIconButtonColors(contentColor = Color(0xFFFF6B7A)),
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(KMR.strings.recom_pass))
                        }
                        FilledTonalIconButton(
                            onClick = ::undo,
                            enabled = screenModel.canUndo,
                            modifier = Modifier.size(46.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = stringResource(MR.strings.action_undo))
                        }
                        OutlinedIconButton(
                            onClick = { act("save") },
                            modifier = Modifier.size(56.dp),
                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                            colors = IconButtonDefaults.outlinedIconButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                        ) {
                            Icon(Icons.Outlined.BookmarkBorder, contentDescription = stringResource(KMR.strings.recom_save))
                        }
                        OutlinedIconButton(
                            onClick = { act("like") },
                            modifier = Modifier.size(56.dp),
                            border = BorderStroke(2.dp, Color(0xFF4ADE80).copy(alpha = 0.6f)),
                            colors = IconButtonDefaults.outlinedIconButtonColors(contentColor = Color(0xFF4ADE80)),
                        ) {
                            Icon(Icons.Outlined.Favorite, contentDescription = stringResource(KMR.strings.recom_like))
                        }
                    }

                    if (!tablet) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { navigator.push(GlobalSearchScreen(top.title, offerExtensions = true)) },
                            shape = CircleShape,
                        ) {
                            Text(stringResource(KMR.strings.for_you_find_sources))
                        }
                    }
                }
            }

            if (tablet) {
                Row(
                    Modifier.fillMaxSize().padding(padding).padding(horizontal = 32.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    deckContent(Modifier.weight(1f).fillMaxSize())
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(Modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                meta?.originLabel?.let {
                                    Text(
                                        it,
                                        color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                meta?.statusLabel?.let {
                                    Text("· $it", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                meta?.chapters?.let {
                                    Text("· ${stringResource(KMR.strings.recom_chapters_count, it)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                meta?.score?.let {
                                    Text("· ${it / 10.0}★", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(top.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                            if (metaLoading) {
                                val brush = rememberShimmerBrush()
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ShimmerBox(Modifier.fillMaxWidth().height(14.dp), RoundedCornerShape(6.dp), brush)
                                    ShimmerBox(Modifier.fillMaxWidth(0.92f).height(14.dp), RoundedCornerShape(6.dp), brush)
                                    ShimmerBox(Modifier.fillMaxWidth(0.70f).height(14.dp), RoundedCornerShape(6.dp), brush)
                                }
                            } else {
                                meta?.synopsis?.let { desc ->
                                    Text(
                                        desc,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                                        maxLines = 8,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (meta?.genres?.isNotEmpty() == true) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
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
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Button(
                                onClick = { navigator.push(GlobalSearchScreen(top.title, offerExtensions = true)) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                            ) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(KMR.strings.for_you_find_sources), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                deckContent(Modifier.fillMaxSize().padding(padding).padding(16.dp))
            }
        }
    }
}
// KMK <--
