package eu.kanade.tachiyomi.ui.foryou

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.abs

// KMK -->
/** The website's Discover deck: right likes, left passes, up saves, tap opens search. */
class RecomDiscoverScreen(private val picks: ArrayList<Pick>) : Screen() {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { RecomDiscoverScreenModel() }
        var index by rememberSaveable { mutableIntStateOf(0) }
        var x by remember { mutableFloatStateOf(0f) }
        var y by remember { mutableFloatStateOf(0f) }
        val top = picks.getOrNull(index)

        fun act(action: String) {
            val pick = picks.getOrNull(index) ?: return
            index++
            x = 0f
            y = 0f
            screenModel.swipe(pick.id, action)
        }

        fun undo() {
            if (screenModel.undo()) index--
        }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(KMR.strings.recom_discover),
                    navigateUp = navigator::pop,
                    actions = {
                        TextButton(onClick = ::undo, enabled = screenModel.canUndo) {
                            Text(stringResource(MR.strings.action_undo))
                        }
                    },
                )
            },
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (top == null) {
                    Text(stringResource(KMR.strings.recom_discover_done))
                    return@Column
                }
                Box(Modifier.weight(1f).aspectRatio(2f / 3f, matchHeightConstraintsFirst = true)) {
                    AsyncImage(
                        model = top.cover,
                        contentDescription = top.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationX = x
                                translationY = y
                                rotationZ = x / 40f
                            }
                            .clip(RoundedCornerShape(16.dp))
                            .pointerInput(top.id) {
                                detectDragGestures(
                                    onDragEnd = {
                                        val limit = 80.dp.toPx()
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
                    )
                }
                Text(top.title)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { act("pass") }) { Text(stringResource(KMR.strings.recom_pass)) }
                    OutlinedButton(onClick = { act("save") }) { Text(stringResource(KMR.strings.recom_save)) }
                    OutlinedButton(onClick = { navigator.push(GlobalSearchScreen(top.title)) }) {
                        Text(stringResource(KMR.strings.recom_details))
                    }
                    Button(onClick = { act("like") }) { Text(stringResource(KMR.strings.recom_like)) }
                }
            }
        }
    }
}
// KMK <--
