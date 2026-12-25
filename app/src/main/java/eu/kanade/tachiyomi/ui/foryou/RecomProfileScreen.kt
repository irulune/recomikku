package eu.kanade.tachiyomi.ui.foryou

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.HistoryPage
import eu.kanade.presentation.components.UpdatesPage
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.text.DateFormat
import java.util.Date

private const val RECOM_WEB_URL = "https://getrecom.vercel.app"

// KMK -->
/** Native Recom profile screen with live stats, Supabase sync, taste profile, and recent history. */
class RecomProfileScreen : Screen {
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val tablet = isTabletUi()

        var profile by remember { mutableStateOf<ProfileData?>(null) }
        var loading by remember { mutableStateOf(true) }
        var signedOut by remember { mutableStateOf(false) }
        var syncing by remember { mutableStateOf(false) }
        var syncBanner by remember { mutableStateOf<String?>(null) }
        var lastSync by remember { mutableStateOf(RecomSync.lastSyncAt()) }
        var localCount by remember { mutableIntStateOf(0) }
        var chaptersRead by remember { mutableIntStateOf(0) }
        var reloadTick by remember { mutableIntStateOf(0) }

        val history by remember {
            Injekt.get<GetHistory>().subscribe(
                query = "",
                unfinishedManga = null,
                unfinishedChapter = null,
                nonLibraryEntries = null,
            )
        }.collectAsState(initial = emptyList())

        LaunchedEffect(reloadTick) {
            loading = true
            val lib = runCatching { Injekt.get<GetLibraryManga>().await() }.getOrDefault(emptyList())
            localCount = lib.size
            chaptersRead = lib.sumOf { it.readCount.toInt() }
            val loaded = runCatching { RecomAuth.profile() }.getOrNull()
            profile = loaded
            signedOut = loaded == null
            lastSync = RecomSync.lastSyncAt()
            loading = false
        }

        fun runFullSync() {
            if (syncing) return
            syncing = true
            syncBanner = null
            scope.launch {
                val pushed = runCatching { RecomSync.forceSyncAll() }.getOrNull()
                val imported = runCatching { RecomImport.run(again = true) }.getOrNull()
                lastSync = RecomSync.lastSyncAt()
                syncBanner = if (pushed != null) {
                    context.stringResource(
                        KMR.strings.recom_profile_synced_ok,
                        pushed,
                        imported?.added ?: 0,
                    )
                } else {
                    context.stringResource(KMR.strings.recom_profile_sync_failed)
                }
                syncing = false
                reloadTick++
            }
        }

        val lastSyncText = remember(lastSync) {
            if (lastSync > 0L) {
                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(lastSync))
            } else {
                null
            }
        }

        Scaffold(
            tabletMaxWidth = if (tablet) 920.dp else Dp.Unspecified,
            topBar = {
                AppBar(
                    title = stringResource(KMR.strings.recom_profile_title),
                    navigateUp = { navigator.pop() },
                    actions = {
                        if (!signedOut && profile != null) {
                            TextButton(
                                onClick = {
                                    RecomAuth.signOut()
                                    RecomSync.forgetSent()
                                    RecomSync.dirty = true
                                    reloadTick++
                                },
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(KMR.strings.recom_profile_sign_out))
                            }
                        }
                    },
                )
            },
        ) { padding ->
            PullRefresh(
                refreshing = loading && profile != null,
                enabled = !loading && !syncing,
                onRefresh = { reloadTick++ },
                indicatorPadding = padding,
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = if (tablet) 24.dp else 16.dp,
                        end = if (tablet) 24.dp else 16.dp,
                        top = padding.calculateTopPadding() + 8.dp,
                        bottom = padding.calculateBottomPadding() + 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when {
                        loading && profile == null -> {
                            item {
                                val brush = rememberShimmerBrush()
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    ShimmerBox(Modifier.fillMaxWidth().height(116.dp), RoundedCornerShape(24.dp), brush)
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        repeat(4) {
                                            ShimmerBox(
                                                Modifier.weight(1f).height(76.dp),
                                                RoundedCornerShape(18.dp),
                                                brush,
                                            )
                                        }
                                    }
                                    ShimmerBox(Modifier.fillMaxWidth().height(120.dp), RoundedCornerShape(20.dp), brush)
                                }
                            }
                        }
                        signedOut -> {
                            item {
                                RecomEmptyState(
                                    icon = Icons.Outlined.AccountCircle,
                                    title = stringResource(KMR.strings.for_you_sign_in),
                                    subtitle = stringResource(KMR.strings.recom_profile_signed_out_desc),
                                    actionLabel = stringResource(KMR.strings.for_you_sign_in),
                                    onAction = { navigator.push(LoginScreen(startOnSignUp = false)) },
                                )
                            }
                            item {
                                OutlinedButton(
                                    onClick = { navigator.push(LoginScreen(startOnSignUp = true)) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) {
                                    Text(stringResource(KMR.strings.for_you_create_account), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        profile != null -> {
                            val p = profile!!
                            item {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                                        MaterialTheme.colorScheme.surfaceContainer,
                                                    ),
                                                ),
                                            )
                                            .padding(20.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(60.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = p.username.take(2).uppercase(),
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.Black,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                )
                                            }
                                        }
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                text = p.username,
                                                style = MaterialTheme.typography.headlineSmall,
                                                fontWeight = FontWeight.Black,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (p.email.isNotBlank()) {
                                                Text(
                                                    text = p.email,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(
                                                    Icons.Outlined.CloudSync,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Text(
                                                    text = if (lastSyncText != null) {
                                                        stringResource(KMR.strings.recom_profile_last_sync, lastSyncText)
                                                    } else {
                                                        stringResource(KMR.strings.recom_profile_never_synced)
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            syncBanner?.let { banner ->
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = banner,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                            }

                            // 4-Stat Grid
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    StatTile(stringResource(KMR.strings.recom_profile_stat_local), localCount, Modifier.weight(1f))
                                    StatTile(stringResource(KMR.strings.recom_profile_stat_cloud), p.totalCloud, Modifier.weight(1f))
                                    StatTile(stringResource(KMR.strings.recom_profile_stat_chapters), chaptersRead, Modifier.weight(1f))
                                    StatTile(stringResource(KMR.strings.recom_profile_stat_history), history.size, Modifier.weight(1f))
                                }
                            }

                            // Sync CTA + Quick Actions
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Button(
                                        onClick = ::runFullSync,
                                        enabled = !syncing,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).height(50.dp),
                                    ) {
                                        if (syncing) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                            )
                                        } else {
                                            Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            stringResource(
                                                if (syncing) KMR.strings.recom_profile_syncing else KMR.strings.recom_profile_sync_now,
                                            ),
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = { navigator.push(CloudLibraryScreen()) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.height(50.dp),
                                    ) {
                                        Icon(Icons.Outlined.CloudQueue, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(KMR.strings.for_you_library), fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            // Taste Profile Card
                            item {
                                val tags = (p.genres + p.styles + p.tropes + p.origins).distinct()
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Icon(
                                                    Icons.Outlined.AutoAwesome,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Text(
                                                    stringResource(KMR.strings.recom_profile_your_taste),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                )
                                            }
                                            TextButton(
                                                onClick = {
                                                    navigator.push(
                                                        WebViewScreen(
                                                            url = "$RECOM_WEB_URL/onboarding",
                                                            initialTitle = "Recom",
                                                        ),
                                                    )
                                                },
                                            ) {
                                                Text(stringResource(KMR.strings.recom_profile_edit_taste))
                                            }
                                        }
                                        if (tags.isEmpty()) {
                                            Text(
                                                stringResource(KMR.strings.recom_profile_no_taste),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        } else {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                tags.take(18).forEach { tag ->
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                    ) {
                                                        Text(
                                                            text = tag,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Recently Read rail (local history)
                    if (history.isNotEmpty()) {
                        item {
                            Text(
                                stringResource(KMR.strings.recom_profile_recent),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(history.take(10), key = { it.id }) { row ->
                                    Column(
                                        modifier = Modifier
                                            .width(104.dp)
                                            .pressable {
                                                context.startActivity(
                                                    ReaderActivity.newIntent(context, row.mangaId, row.chapterId),
                                                )
                                            },
                                    ) {
                                        AsyncImage(
                                            model = row.coverData,
                                            contentDescription = row.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(2f / 3f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outlineVariant,
                                                    RoundedCornerShape(14.dp),
                                                ),
                                        )
                                        Text(
                                            row.title,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(top = 5.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Shortcut tiles
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ProfileShortcutRow(Icons.Outlined.History, stringResource(MR.strings.history)) {
                                navigator.push(HistoryPage())
                            }
                            ProfileShortcutRow(Icons.Outlined.NewReleases, stringResource(MR.strings.label_recent_updates)) {
                                navigator.push(UpdatesPage())
                            }
                            ProfileShortcutRow(Icons.Outlined.Settings, stringResource(MR.strings.label_settings)) {
                                navigator.push(SettingsScreen())
                            }
                            ProfileShortcutRow(Icons.Outlined.OpenInBrowser, stringResource(KMR.strings.recom_profile_open_web)) {
                                navigator.push(WebViewScreen(url = "$RECOM_WEB_URL/profile", initialTitle = "Recom"))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "$value",
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProfileShortcutRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().pressable(onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}
// KMK <--
