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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.foryou.LoginScreen
import eu.kanade.tachiyomi.ui.foryou.RecomAuth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val questions = listOf(
    Triple(
        "Which genres do you reach for?",
        "Choose at least three.",
        listOf(
            "Action", "Adventure", "Comedy", "Drama", "Fantasy", "Horror", "Mystery",
            "Psychological", "Romance", "Sci-Fi", "Slice of Life", "Sports", "Supernatural", "Thriller",
        ),
    ),
    Triple(
        "Art you like looking at",
        "Optional.",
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
        "Optional.",
        listOf(
            "Isekai", "Reincarnation", "Time Manipulation", "Revenge", "Villainess", "School",
            "Dungeon", "Cultivation", "Found Family", "Post-Apocalyptic", "Super Power", "Martial Arts",
        ),
    ),
    Triple("What do you read?", "Leave empty for all of them.", listOf("JP", "KR", "CN")),
)
private val originNames = mapOf("JP" to "Manga (Japan)", "KR" to "Manhwa (Korea)", "CN" to "Manhua (China)")

/** Springs content up into place, one item after another. */
@Composable
private fun Modifier.rise(index: Int): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 70L)
        progress.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow))
    }
    return graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * 28.dp.toPx()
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
    var step by rememberSaveable { mutableIntStateOf(0) }
    var covers by remember { mutableStateOf(emptyList<String>()) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var picks by remember { mutableStateOf(List(questions.size) { emptySet<String>() }) }
    val storage = remember { StorageStep() }
    val permissions = remember { PermissionStep() }
    // KMK -->
    val sources = remember { SourcesStep() }
    // KMK <--

    LaunchedEffect(Unit) { runCatching { covers = RecomAuth.popularCovers() } }
    // Runs again when the sign-in screen closes.
    LaunchedEffect(Unit) {
        if (step == 0) {
            runCatching { RecomAuth.tasteDone() }.getOrNull()?.let { done -> step = if (done) 5 else 1 }
        }
    }
    BackHandler(enabled = step > 0) { step-- }

    val haptics = LocalHapticFeedback.current
    val backdropAlpha by animateFloatAsState(if (covers.isEmpty()) 0f else 0.18f, tween(900), label = "backdropAlpha")
    val drift by rememberInfiniteTransition(label = "backdrop").animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(18_000), RepeatMode.Reverse),
        label = "drift",
    )
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (pressed) 0.96f else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyVerticalGrid(
            if (isTabletUi()) GridCells.Adaptive(140.dp) else GridCells.Fixed(4),
            Modifier.fillMaxSize().graphicsLayer {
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
        Column(
            Modifier.align(Alignment.TopCenter).widthIn(max = 560.dp).fillMaxSize().safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val direction = if (targetState > initialState) 1 else -1
                    val slide = spring(
                        dampingRatio = 0.9f,
                        stiffness = Spring.StiffnessMediumLow,
                        visibilityThreshold = IntOffset.VisibilityThreshold,
                    )
                    val enter = slideInHorizontally(slide) { direction * it / 3 } + fadeIn(tween(250, 60))
                    val exit = slideOutHorizontally(slide) { -direction * it / 4 } + fadeOut(tween(150))
                    enter togetherWith exit
                },
                label = "onboardingStep",
            ) { page ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                ) {
                    when (page) {
                        0 -> {
                            Image(
                                painterResource(R.drawable.ic_launcher_foreground),
                                contentDescription = null,
                                modifier = Modifier.size(128.dp).rise(0),
                            )
                            Text("recomikku", Modifier.rise(1), style = MaterialTheme.typography.displaySmall)
                            Text("Sign in to get picks and keep your library with you.", Modifier.rise(2))
                        }
                        in 1..4 -> {
                            val (title, hint, options) = questions[page - 1]
                            Text(title, Modifier.rise(0), style = MaterialTheme.typography.headlineMedium)
                            Text(hint, Modifier.rise(1))
                            FlowRow(Modifier.rise(2), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                options.forEach { option ->
                                    val on = option in picks[page - 1]
                                    FilterChip(
                                        selected = on,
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
                                        label = { Text(originNames[option] ?: option) },
                                    )
                                }
                            }
                        }
                        5 -> storage.Content()
                        6 -> permissions.Content()
                        // KMK -->
                        else -> sources.Content()
                        // KMK <--
                    }
                }
            }
            if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
            if (step > 0) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                ) {
                    repeat(7) { index ->
                        val current = index == step - 1
                        val width by animateDpAsState(
                            if (current) 22.dp else 8.dp,
                            spring(dampingRatio = 0.7f),
                            label = "dot",
                        )
                        val color = MaterialTheme.colorScheme.primary.copy(alpha = if (current) 1f else 0.3f)
                        Box(Modifier.width(width).height(8.dp).background(color, CircleShape))
                    }
                }
            }
            Button(
                modifier = Modifier.fillMaxWidth().graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                },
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
                Text(
                    if (step == 0) {
                        "Log in or sign up"
                    } else if (step == 7) {
                        "Finish"
                    } else {
                        "Next"
                    },
                )
            }
            if (step == 0) {
                TextButton(onClick = { step = 5 }, modifier = Modifier.fillMaxWidth()) { Text("Skip for now") }
            }
        }
    }
}
