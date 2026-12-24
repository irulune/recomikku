package eu.kanade.tachiyomi.ui.foryou

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.launch
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->
/** 1 to 10, shared with the rating on the Recom website. Tapping the current score clears it. */
@Composable
fun RecomRating(manga: Manga) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rating by remember(manga.id) { mutableIntStateOf(0) }
    LaunchedEffect(manga.id) { rating = RecomSync.rating(manga) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(stringResource(KMR.strings.recom_rate), style = MaterialTheme.typography.titleSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..10).forEach { score ->
                FilterChip(
                    selected = rating == score,
                    onClick = {
                        val before = rating
                        rating = if (before == score) 0 else score
                        scope.launch {
                            if (!RecomSync.rate(manga, rating)) {
                                rating = before
                                context.toast(KMR.strings.recom_not_saved)
                            }
                        }
                    },
                    label = { Text("$score") },
                )
            }
        }
    }
}
// KMK <--
