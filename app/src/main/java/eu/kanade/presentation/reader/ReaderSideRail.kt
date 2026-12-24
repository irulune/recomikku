package eu.kanade.presentation.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->
private val railColor = Color(0xD9202428)

@Composable
fun ReaderChapterPill(
    label: String,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Surface(modifier, RoundedCornerShape(8.dp), color = railColor, contentColor = Color.White) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onPrevious?.invoke() }, enabled = onPrevious != null) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, stringResource(KMR.strings.reader_previous_chapter))
            }
            Text(label, Modifier.padding(horizontal = 4.dp))
            IconButton(onClick = { onNext?.invoke() }, enabled = onNext != null) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, stringResource(KMR.strings.reader_next_chapter))
            }
        }
    }
}

@Composable
fun ReaderSideRail(
    autoScrolling: Boolean,
    onHome: () -> Unit,
    onReadingMode: () -> Unit,
    onComments: (() -> Unit)?,
    onChapterList: () -> Unit,
    onFullscreen: () -> Unit,
    onAutoScroll: () -> Unit,
    onSettings: () -> Unit,
    onHelp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier, RoundedCornerShape(8.dp), color = railColor, contentColor = Color.White) {
        Column {
            RailButton(Icons.Outlined.Home, stringResource(KMR.strings.reader_home), onHome)
            RailButton(Icons.AutoMirrored.Outlined.MenuBook, stringResource(KMR.strings.reader_mode), onReadingMode)
            if (onComments != null) {
                RailButton(Icons.Outlined.ChatBubbleOutline, stringResource(KMR.strings.reader_comments), onComments)
            }
            RailButton(Icons.AutoMirrored.Outlined.FormatListBulleted, stringResource(KMR.strings.reader_chapters), onChapterList)
            RailButton(Icons.Outlined.Fullscreen, stringResource(KMR.strings.reader_fullscreen), onFullscreen)
            RailButton(
                if (autoScrolling) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                stringResource(KMR.strings.reader_autoscroll),
                onAutoScroll,
            )
            RailButton(Icons.Outlined.Settings, stringResource(KMR.strings.reader_settings), onSettings)
            RailButton(Icons.AutoMirrored.Outlined.HelpOutline, stringResource(KMR.strings.reader_help), onHelp)
        }
    }
}

@Composable
private fun RailButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, label) }
}
// KMK <--
