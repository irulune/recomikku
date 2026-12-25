package eu.kanade.tachiyomi.ui.foryou

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import cafe.adriel.voyager.navigator.tab.TabOptions
import eu.kanade.presentation.util.Tab
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->
/** Top-level Explore tab (replaces Browse in the main nav after moving Sources to Settings). */
data object ExploreTab : Tab {
    @Suppress("unused")
    private fun readResolve(): Any = ExploreTab

    override val options: TabOptions
        @Composable
        get() = TabOptions(
            index = 3u,
            title = stringResource(KMR.strings.recom_explore),
            icon = rememberVectorPainter(Icons.Outlined.Search),
        )

    @Composable
    override fun Content() {
        RecomSearchContent(navigateUp = null)
    }
}
// KMK <--
