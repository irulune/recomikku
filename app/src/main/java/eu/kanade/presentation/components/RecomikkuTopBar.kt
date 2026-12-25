package eu.kanade.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.tachiyomi.ui.history.HistoryTab
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

const val APP_TITLE = "recomikku"

/** Updates and History are no longer bottom tabs, so they open as screens. */
class UpdatesPage : Screen {
    @Composable
    override fun Content() = UpdatesTab.Content()
}

class HistoryPage : Screen {
    @Composable
    override fun Content() = HistoryTab.Content()
}

@Composable
fun AppTitle() {
    Text(
        APP_TITLE,
        maxLines = 1,
        style = MaterialTheme.typography.headlineMedium.copy(
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.5).sp,
        ),
    )
}

@Composable
fun UpdatesButton() {
    val navigator = LocalNavigator.currentOrThrow
    IconButton(onClick = { navigator.push(HistoryPage()) }) {
        Icon(Icons.Outlined.History, contentDescription = stringResource(MR.strings.history))
    }
    IconButton(onClick = { navigator.push(UpdatesPage()) }) {
        Icon(Icons.Outlined.NewReleases, contentDescription = stringResource(MR.strings.label_recent_updates))
    }
}
