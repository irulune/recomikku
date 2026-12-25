package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tachiyomi.presentation.core.components.FastScrollLazyVerticalGrid
import tachiyomi.presentation.core.util.plus

@Composable
internal fun LazyLibraryGrid(
    modifier: Modifier = Modifier,
    columns: Int,
    contentPadding: PaddingValues,
    content: LazyGridScope.() -> Unit,
) {
    // KMK -->
    // Rounder covers and selection outline, in the library only
    MaterialTheme(
        shapes = MaterialTheme.shapes.copy(
            extraSmall = RoundedCornerShape(12.dp),
            small = RoundedCornerShape(16.dp),
        ),
    ) {
        // KMK <--
        FastScrollLazyVerticalGrid(
            columns = if (columns == 0) GridCells.Adaptive(128.dp) else GridCells.Fixed(columns),
            modifier = modifier,
            // KMK -->
            // 12dp here plus each item's 4dp makes a 16dp screen margin
            contentPadding = contentPadding + PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            // KMK <--
            // KMK -->
            verticalArrangement = Arrangement.spacedBy(8.dp),
            // KMK <--
            horizontalArrangement = Arrangement.spacedBy(CommonMangaItemDefaults.GridHorizontalSpacer),
            content = content,
        )
    }
}

// KMK -->
internal fun LazyGridScope.headerItem(header: (@Composable () -> Unit)?) {
    if (header != null) {
        item(key = "library_header", span = { GridItemSpan(maxLineSpan) }) {
            Box(Modifier.padding(4.dp)) { header() }
        }
    }
}
// KMK <--

internal fun LazyGridScope.globalSearchItem(
    searchQuery: String?,
    onGlobalSearchClicked: () -> Unit,
) {
    if (!searchQuery.isNullOrEmpty()) {
        item(
            span = { GridItemSpan(maxLineSpan) },
            contentType = { "library_global_search_item" },
        ) {
            GlobalSearchItem(
                searchQuery = searchQuery,
                onClick = onGlobalSearchClicked,
            )
        }
    }
}
