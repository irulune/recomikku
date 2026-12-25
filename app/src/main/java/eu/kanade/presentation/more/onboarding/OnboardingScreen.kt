package eu.kanade.presentation.more.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.TabletAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.foryou.LoginScreen
import eu.kanade.tachiyomi.ui.foryou.RecomAuth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource

private const val TOTAL_STEPS = 7

private val questions = listOf(
    Triple(
        "Which genres do you reach for?",
        "Choose at least three so your picks hit right away.",
        listOf(
            "Action", "Adventure", "Comedy", "Drama", "Fantasy", "Horror", "Mystery",
            "Psychological", "Romance", "Sci-Fi", "Slice of Life", "Sports", "Supernatural", "Thriller",
        ),
    ),
    Triple(
        "Art you like looking at",
        "Optional — pick any styles you love.",
        listOf(
            "Clean and detailed",
            "Soft and delicate",
            "Dark and gritty",
            "Bold action lines",
            "Full-color webtoon",
            "Retro",
        ),
    ),
    Triple(
        "Tropes you never get tired of",
        "Optional — helps tune your Top 10.",
        listOf(
            "Isekai", "Reincarnation", "Time Manipulation", "Revenge", "Villainess", "School",
            "Dungeon", "Cultivation", "Found Family", "Post-Apocalyptic", "Super Power", "Martial Arts",
        ),
    ),
    Triple("What do you read?", "Leave empty to see manga, manhwa and manhua.", listOf("JP", "KR", "CN")),
)
private val originNames = mapOf("JP" to "Manga (Japan)", "KR" to "Manhwa (Korea)", "CN" to "Manhua (China)")

/** Springs content up into place, one item after another. */
@Composable
private fun Modifier.rise(index: Int): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 60L)
        progress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessLow))
    }
    return graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * 24.dp.toPx()
    }
}

/** Step 0 signs in, 1 to 4 ask about taste, 5 to 7 set up storage, permissions, and sources/extensions. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    onRestoreBackup: () -> Unit,
) {
    val navigator = LocalNavigator.currentOrThrow
    val scope = rememberCoroutineScope()
    val tablet = isTabletUi()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var covers by remember { mutableStateOf(emptyList<String>()) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var picks by remember { mutableStateOf(List(questions.size) { emptySet<String>() }) }
    val storage = remember { StorageStep() }
    val permissions = remember { PermissionStep() }
    val sources = remember { SourcesStep() }

    LaunchedEffect(Unit) { runCatching { covers = RecomAuth.popularCovers() } }
    // Runs again when the sign-in screen closes.
    LaunchedEffect(Unit) {
        if (step == 0) {
            runCatching { RecomAuth.tasteDone() }.getOrNull()?.let { done -> step = if (done) 5 else 1 }
        }
    }
    BackHandler(enabled = step > 0) { step-- }

    val haptics = LocalHapticFeedback.current
    val backdropAlpha by animateFloatAsState(if (covers.isEmpty()) 0f else 0.24f, tween(900), label = "backdropAlpha")
    val drift by rememberInfiniteTransition(label = "backdrop").animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(20_000), RepeatMode.Reverse),
        label = "drift",
    )
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (pressed) 0.97f else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )

    val background = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary

    Box(Modifier.fillMaxSize().background(background)) {
        // Drifting cover mosaic
        LazyVerticalGrid(
            columns = if (tablet) GridCells.Adaptive(136.dp) else GridCells.Fixed(4),
            modifier = Modifier.fillMaxSize().graphicsLayer {
                alpha = backdropAlpha
                scaleX = drift
                scaleY = drift
            },
            userScrollEnabled = false,
        ) {
            items(covers) {
                AsyncImage(
                    model = it,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.aspectRatio(2f / 3f),
                )
            }
        }

        // Cinematic gradient vignette for crisp legibility
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.0f to background.copy(alpha = 0.88f),
                    0.35f to background.copy(alpha = 0.62f),
                    0.75f to background.copy(alpha = 0.92f),
                    1.0f to background,
                ),
            ),
        )

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = if (tablet) 620.dp else 560.dp)
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = if (tablet) 28.dp else 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top bar: back button + step badge + skip/restore
            if (step > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = { step-- }) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(KMR.strings.recom_onboarding_back),
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Text(
                            text = stringResource(KMR.strings.recom_onboarding_step_of, step, TOTAL_STEPS),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = primary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                    Spacer(Modifier.size(48.dp))
                }
            }

            // Frosted step card
            Surface(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (step == 0) 0.72f else 0.92f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
            ) {
                AnimatedContent(
                    targetState = step,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        val direction = if (targetState > initialState) 1 else -1
                        val slide = spring(
                            dampingRatio = 0.9f,
                            stiffness = Spring.StiffnessMediumLow,
                            visibilityThreshold = IntOffset.VisibilityThreshold,
                        )
                        val enter = slideInHorizontally(slide) { direction * it / 3 } + fadeIn(tween(240, 50))
                        val exit = slideOutHorizontally(slide) { -direction * it / 4 } + fadeOut(tween(140))
                        enter togetherWith exit
                    },
                    label = "onboardingStep",
                ) { page ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(
                            14.dp,
                            if (page == 0 || page in 1..4) Alignment.CenterVertically else Alignment.Top,
                        ),
                        horizontalAlignment = if (page == 0) Alignment.CenterHorizontally else Alignment.Start,
                    ) {
                        when (page) {
                            0 -> {
                                Surface(
                                    shape = RoundedCornerShape(28.dp),
                                    color = primary.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, primary.copy(alpha = 0.35f)),
                                    modifier = Modifier.rise(0),
                                ) {
                                    Image(
                                        painterResource(R.drawable.ic_launcher_foreground),
                                        contentDescription = null,
                                        modifier = Modifier.size(104.dp).padding(8.dp),
                                    )
                                }
                                Text(
                                    "recomikku",
                                    modifier = Modifier.rise(1),
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = (-1).sp,
                                    ),
                                )
                                Text(
                                    stringResource(KMR.strings.recom_onboarding_tagline),
                                    modifier = Modifier.rise(2),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(4.dp))
                                Column(
                                    modifier = Modifier.fillMaxWidth().rise(3),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    PerkRow(Icons.Outlined.AutoAwesome, stringResource(KMR.strings.recom_onboarding_perk_picks))
                                    PerkRow(Icons.Outlined.CloudSync, stringResource(KMR.strings.recom_onboarding_perk_sync))
                                    PerkRow(Icons.Outlined.TabletAndroid, stringResource(KMR.strings.recom_onboarding_perk_tablet))
                                }
                            }
                            in 1..4 -> {
                                val (title, hint, options) = questions[page - 1]
                                val selectedSet = picks[page - 1]
                                Surface(
                                    shape = CircleShape,
                                    color = if (page == 1 && selectedSet.size >= 3) {
                                        primary.copy(alpha = 0.18f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    modifier = Modifier.rise(0),
                                ) {
                                    Text(
                                        text = if (page == 1) {
                                            stringResource(KMR.strings.recom_onboarding_pick_at_least, selectedSet.size, 3)
                                        } else {
                                            stringResource(KMR.strings.recom_onboarding_selected_count, selectedSet.size)
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = if (page == 1 && selectedSet.size >= 3) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    )
                                }
                                Text(
                                    title,
                                    modifier = Modifier.rise(1),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Black,
                                )
                                Text(
                                    hint,
                                    modifier = Modifier.rise(2),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                FlowRow(
                                    modifier = Modifier.rise(3),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    options.forEach { option ->
                                        val on = option in selectedSet
                                        FilterChip(
                                            selected = on,
                                            shape = CircleShape,
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = primary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                            ),
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                picks = picks.mapIndexed { i, set ->
                                                    if (i != page - 1) {
                                                        set
                                                    } else if (on) {
                                                        set - option
                                                    } else {
                                                        set + option
                                                    }
                                                }
                                            },
                                            label = {
                                                Text(
                                                    originNames[option] ?: option,
                                                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                            5 -> storage.Content()
                            6 -> permissions.Content()
                            else -> sources.Content()
                        }
                    }
                }
            }

            if (message.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            // Progress dots
            if (step > 0) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                ) {
                    repeat(TOTAL_STEPS) { index ->
                        val current = index == step - 1
                        val done = index < step - 1
                        val width by animateDpAsState(
                            if (current) 24.dp else 8.dp,
                            spring(dampingRatio = 0.7f),
                            label = "dot",
                        )
                        val color = when {
                            current -> primary
                            done -> primary.copy(alpha = 0.55f)
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                        Box(Modifier.width(width).height(7.dp).clip(CircleShape).background(color))
                    }
                }
            }

            // Primary CTA + Welcome secondary actions
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    },
                shape = RoundedCornerShape(16.dp),
                interactionSource = interaction,
                enabled = !busy && when (step) {
                    1 -> picks[0].size >= 3
                    5 -> storage.isComplete
                    6 -> permissions.isComplete
                    7 -> sources.isComplete
                    else -> true
                },
                onClick = {
                    message = ""
                    when (step) {
                        0 -> navigator.push(LoginScreen())
                        4 -> {
                            busy = true
                            scope.launch {
                                runCatching { RecomAuth.saveTaste(picks[0], picks[1], picks[2], picks[3]) }
                                    .onSuccess { step = 5 }
                                    .onFailure { message = "Couldn’t save your taste. Try again." }
                                busy = false
                            }
                        }
                        7 -> onComplete()
                        else -> step++
                    }
                },
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(end = 10.dp).size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                Text(
                    text = when {
                        busy -> "Saving…"
                        step == 0 -> "Log in or sign up"
                        step == TOTAL_STEPS -> "Finish"
                        else -> "Next"
                    },
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            if (step == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onRestoreBackup,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(46.dp),
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(KMR.strings.recom_onboarding_restore), maxLines = 1)
                    }
                    TextButton(
                        onClick = { step = 5 },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(46.dp),
                    ) {
                        Text("Skip for now", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PerkRow(icon: ImageVector, text: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
