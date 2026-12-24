package eu.kanade.presentation.manga.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import eu.kanade.tachiyomi.ui.foryou.RecomRating
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->
/** Streaming-style header: full-width artwork, title, one primary action and a rating. */
@Composable
fun MangaHero(
    manga: Manga,
    sourceName: String,
    reading: Boolean,
    onPlay: () -> Unit,
    onCoverClick: () -> Unit,
    onTitleClick: () -> Unit,
    onSourceClick: () -> Unit,
) {
    Column {
        Box(Modifier.fillMaxWidth().height(440.dp).clickable(onClick = onCoverClick)) {
            AsyncImage(
                model = manga,
                contentDescription = manga.title,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.matchParentSize(),
            )
            val background = MaterialTheme.colorScheme.background
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(0f to Color.Transparent, 0.45f to Color.Transparent, 1f to background),
                ),
            )
            Column(
                Modifier.align(Alignment.BottomStart).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    manga.title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(onClick = onTitleClick),
                )
                Text(
                    listOfNotNull(manga.author, manga.genre?.take(3)?.joinToString(" • ")).joinToString("  |  "),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                )
                Text(sourceName, style = MaterialTheme.typography.labelMedium, modifier = Modifier.clickable(onClick = onSourceClick))
            }
        }
        Button(
            onClick = onPlay,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Text(stringResource(if (reading) MR.strings.action_resume else MR.strings.action_start))
        }
        RecomRating(manga)
    }
}
// KMK <--
