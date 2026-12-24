package eu.kanade.presentation.more.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.tachiyomi.ui.foryou.LoginScreen
import eu.kanade.tachiyomi.ui.foryou.RecomAuth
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
            "Clean and detailed", "Soft and delicate", "Dark and gritty",
            "Bold action lines", "Full-color webtoon", "Retro",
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

/** Step 0 signs in, 1 to 4 ask about taste, 5 and 6 set up storage and permissions. */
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

    LaunchedEffect(Unit) { runCatching { covers = RecomAuth.popularCovers() } }
    // Runs again when the sign-in screen closes.
    LaunchedEffect(Unit) {
        if (step == 0) {
            runCatching { RecomAuth.tasteDone() }.getOrNull()?.let { done -> step = if (done) 5 else 1 }
        }
    }
    BackHandler(enabled = step > 0) { step-- }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyVerticalGrid(GridCells.Fixed(4), Modifier.fillMaxSize().alpha(0.18f), userScrollEnabled = false) {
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
            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                when (step) {
                    0 -> {
                        Text("recomikku", style = MaterialTheme.typography.displaySmall)
                        Text("Sign in to get picks and keep your library with you.")
                    }
                    in 1..4 -> {
                        val (title, hint, options) = questions[step - 1]
                        Text(title, style = MaterialTheme.typography.headlineMedium)
                        Text(hint)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            options.forEach { option ->
                                val on = option in picks[step - 1]
                                FilterChip(
                                    selected = on,
                                    onClick = {
                                        picks = picks.mapIndexed { i, set ->
                                            if (i != step - 1) set else if (on) set - option else set + option
                                        }
                                    },
                                    label = { Text(originNames[option] ?: option) },
                                )
                            }
                        }
                    }
                    5 -> storage.Content()
                    else -> permissions.Content()
                }
                if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
            }
            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy && when (step) {
                    1 -> picks[0].size >= 3
                    5 -> storage.isComplete
                    6 -> permissions.isComplete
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
                        6 -> onComplete()
                        else -> step++
                    }
                },
            ) {
                Text(if (step == 0) "Log in or sign up" else if (step == 6) "Finish" else "Next")
            }
            if (step == 0) {
                TextButton(onClick = { step = 5 }, modifier = Modifier.fillMaxWidth()) { Text("Skip for now") }
            }
        }
    }
}
