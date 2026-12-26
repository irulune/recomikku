package eu.kanade.tachiyomi.ui.foryou

import android.webkit.CookieManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.presentation.core.components.material.Scaffold
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.Base64

private const val SITE = "https://getrecom.vercel.app"
private const val SUPABASE = "https://tctufwyzazypjzwwioip.supabase.co"

// Publishable key: safe to ship, row level security protects the data.
private const val KEY = "sb_publishable_69xpmH4jMupVhMQkKwVx3g_fji10dvZ"
private const val COOKIE = "sb-tctufwyzazypjzwwioip-auth-token"

// KMK -->
private const val OLD_SITE = "https://recom-psi.vercel.app"

/** Carries a sign-in from Recom's earlier address over to the current one, so moving doesn't sign anyone out. */
internal fun moveRecomSession() {
    val cookies = CookieManager.getInstance()
    fun session(site: String) = cookies.getCookie(site).orEmpty().split("; ").filter { it.startsWith(COOKIE) }

    val old = session(OLD_SITE)
    if (old.isEmpty()) return
    val moved = session(SITE).isNotEmpty()
    old.forEach {
        if (!moved) cookies.setCookie(SITE, "$it; Path=/; Max-Age=34560000; Secure; SameSite=Lax")
        cookies.setCookie(OLD_SITE, "${it.substringBefore('=')}=; Path=/; Max-Age=0")
    }
    cookies.flush()
}
// KMK <--

/** Keeps the session in the same cookie the website uses, so native and web sign-in are one session. */
object RecomAuth {
    private val mutex = Mutex()

    private fun read(): JsonObject? = runCatching {
        // KMK -->
        moveRecomSession()
        // KMK <--
        val jar = CookieManager.getInstance().getCookie(SITE).orEmpty().split("; ")
            .associate { it.substringBefore('=') to it.substringAfter('=') }
        val raw = jar[COOKIE]
            ?: generateSequence(0) { it + 1 }.map { jar["$COOKIE.$it"] }.takeWhile { it != null }.joinToString("")
        val text = if (raw.startsWith("base64-")) {
            String(Base64.getUrlDecoder().decode(raw.removePrefix("base64-")))
        } else {
            java.net.URLDecoder.decode(raw, "UTF-8")
        }
        Json.parseToJsonElement(text).jsonObject
    }.getOrNull()

    private fun write(session: String?) {
        val cookies = CookieManager.getInstance()
        val old = cookies.getCookie(SITE).orEmpty().split("; ").map { it.substringBefore('=') }
        old.filter { it.startsWith(COOKIE) }.forEach { cookies.setCookie(SITE, "$it=; Path=/; Max-Age=0") }
        if (session != null) {
            val value = "base64-" + Base64.getUrlEncoder().withoutPadding().encodeToString(session.toByteArray())
            val parts = value.chunked(3180)
            parts.forEachIndexed { i, part ->
                val name = if (parts.size == 1) COOKIE else "$COOKIE.$i"
                cookies.setCookie(SITE, "$name=$part; Path=/; Max-Age=34560000; Secure; SameSite=Lax")
            }
        }
        cookies.flush()
    }

    private fun call(
        path: String,
        body: JsonElement? = null,
        token: String? = null,
        delete: Boolean = false,
        prefer: String? = null,
    ): String {
        val request = Request.Builder().url(SUPABASE + path).header("apikey", KEY)
        token?.let { request.header("Authorization", "Bearer $it") }
        prefer?.let { request.header("Prefer", it) }
        if (delete) request.delete()
        body?.let { request.post(it.toString().toRequestBody("application/json".toMediaType())) }
        return Injekt.get<NetworkHelper>().client.newCall(request.build()).execute().use { response ->
            val text = response.body.string()
            check(response.isSuccessful) {
                val error = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
                (error?.get("msg") ?: error?.get("error_description"))?.jsonPrimitive?.content
                    ?: "HTTP ${response.code}"
            }
            text
        }
    }

    suspend fun signIn(email: String, password: String) = withIOContext {
        val body = buildJsonObject {
            put("email", email)
            put("password", password)
        }
        write(call("/auth/v1/token?grant_type=password", body))
    }

    /** Returns false when the email still has to be confirmed. */
    suspend fun signUp(username: String, email: String, password: String): Boolean = withIOContext {
        val free = call("/rest/v1/rpc/username_available", buildJsonObject { put("name", username) })
        check(free.trim() == "true") { "That username is taken or invalid" }
        val body = buildJsonObject {
            put("email", email)
            put("password", password)
            putJsonObject("data") { put("username", username) }
        }
        val result = call("/auth/v1/signup", body)
        val signedIn = "access_token" in Json.parseToJsonElement(result).jsonObject
        if (signedIn) write(result)
        signedIn
    }

    fun signOut() = write(null)

    private suspend fun token(): String? = mutex.withLock {
        val session = read() ?: return@withLock null
        val expires = session["expires_at"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0
        if (expires > System.currentTimeMillis() / 1000 + 60) {
            return@withLock session["access_token"]?.jsonPrimitive?.content
        }
        val refresh = session["refresh_token"]?.jsonPrimitive?.content ?: return@withLock null
        val next = call("/auth/v1/token?grant_type=refresh_token", buildJsonObject { put("refresh_token", refresh) })
        write(next)
        Json.parseToJsonElement(next).jsonObject["access_token"]?.jsonPrimitive?.content
    }

    /** Null when signed out, otherwise whether the taste setup is already done. */
    suspend fun tasteDone(): Boolean? = withIOContext {
        val token = token() ?: return@withIOContext null
        val rows = call("/rest/v1/user_preferences?select=onboarding_completed", token = token)
        Json.parseToJsonElement(rows).jsonArray.firstOrNull()
            ?.jsonObject?.get("onboarding_completed")?.jsonPrimitive?.content == "true"
    }

    /** Writes the same tables as the website's taste setup. */
    suspend fun saveTaste(genres: Set<String>, styles: Set<String>, tropes: Set<String>, origins: Set<String>) =
        withIOContext {
            val token = checkNotNull(token()) { "Sign in again" }
            val id = Json.parseToJsonElement(call("/auth/v1/user", token = token))
                .jsonObject.getValue("id").jsonPrimitive.content
            listOf(
                Triple("user_genres", "genre", genres),
                Triple("user_art_preferences", "style", styles),
                Triple("user_tropes", "trope", tropes),
            ).forEach { (table, column, values) ->
                call("/rest/v1/$table?user_id=eq.$id", token = token, delete = true)
                if (values.isNotEmpty()) {
                    val rows = buildJsonArray {
                        values.forEach {
                            addJsonObject {
                                put("user_id", id)
                                put(column, it)
                            }
                        }
                    }
                    call("/rest/v1/$table", rows, token)
                }
            }
            val old = Json.parseToJsonElement(call("/rest/v1/user_preferences?select=reading", token = token))
                .jsonArray.firstOrNull()?.jsonObject?.get("reading")?.jsonObject.orEmpty()
            val row = buildJsonObject {
                put("user_id", id)
                put("onboarding_completed", true)
                put("reading", JsonObject(old + ("origins" to buildJsonArray { origins.forEach { add(it) } })))
            }
            call("/rest/v1/user_preferences?on_conflict=user_id", row, token, prefer = "resolution=merge-duplicates")
            RecomSync.dirty = true
        }

    /** Popular covers for the onboarding backdrop. */
    suspend fun popularCovers(): List<String> = withIOContext {
        val query = "{Page(perPage:30){media(type:MANGA,sort:POPULARITY_DESC,isAdult:false){coverImage{extraLarge large}}}}"
        val request = Request.Builder().url("https://graphql.anilist.co")
            .post(buildJsonObject { put("query", query) }.toString().toRequestBody("application/json".toMediaType()))
            .build()
        Injekt.get<NetworkHelper>().client.newCall(request).execute().use { response ->
            Json.parseToJsonElement(response.body.string()).jsonObject.getValue("data")
                .jsonObject.getValue("Page").jsonObject.getValue("media").jsonArray
                .map {
                    val img = it.jsonObject.getValue("coverImage").jsonObject
                    img["extraLarge"]?.jsonPrimitive?.content?.takeIf { url -> url != "null" }
                        ?: img.getValue("large").jsonPrimitive.content
                }
        }
    }

    /** True if a Recom auth cookie is present in WebView CookieManager (even before OkHttp syncs). */
    fun hasSession(): Boolean = read() != null

    /** Null when signed out. */
    suspend fun library(): List<CloudTitle>? = withIOContext {
        val token = token() ?: return@withIOContext null
        val path = "/rest/v1/user_library?select=status,manga(title,metadata)&order=updated_at.desc&limit=1000"
        Json.parseToJsonElement(call(path, token = token)).jsonArray.map { row ->
            val manga = row.jsonObject.getValue("manga").jsonObject
            CloudTitle(
                title = manga.getValue("title").jsonPrimitive.content,
                cover = manga["metadata"]?.jsonObject?.get("cover")?.jsonPrimitive?.content.orEmpty(),
                status = row.jsonObject.getValue("status").jsonPrimitive.content,
            )
        }
    }

    /** Loads real profile details, tastes, and cloud library counts from Supabase. Null when signed out. */
    suspend fun profile(): ProfileData? = withIOContext {
        val token = token() ?: return@withIOContext null
        val user = Json.parseToJsonElement(call("/auth/v1/user", token = token)).jsonObject
        val email = user["email"]?.jsonPrimitive?.content?.takeIf { it != "null" }.orEmpty()
        val username = user["user_metadata"]?.jsonObject?.get("username")?.jsonPrimitive?.content
            ?.takeIf { it != "null" && it.isNotBlank() }
            ?: email.substringBefore('@').ifBlank { "Reader" }

        fun listCol(path: String, col: String): List<String> = runCatching {
            Json.parseToJsonElement(call(path, token = token)).jsonArray
                .mapNotNull { it.jsonObject[col]?.jsonPrimitive?.content?.takeIf { v -> v != "null" && v.isNotBlank() } }
        }.getOrDefault(emptyList())

        val genres = listCol("/rest/v1/user_genres?select=genre", "genre")
        val styles = listCol("/rest/v1/user_art_preferences?select=style", "style")
        val tropes = listCol("/rest/v1/user_tropes?select=trope", "trope")
        val origins = runCatching {
            val prefs = Json.parseToJsonElement(call("/rest/v1/user_preferences?select=reading", token = token))
                .jsonArray.firstOrNull()?.jsonObject?.get("reading")?.jsonObject
            prefs?.get("origins")?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
        }.getOrDefault(emptyList())
        val cloudCounts = runCatching {
            val rows = Json.parseToJsonElement(call("/rest/v1/user_library?select=status&limit=2000", token = token)).jsonArray
            rows.map { it.jsonObject.getValue("status").jsonPrimitive.content }.groupingBy { it }.eachCount()
        }.getOrDefault(emptyMap())

        ProfileData(
            username = username,
            email = email,
            genres = genres,
            styles = styles,
            tropes = tropes,
            origins = origins,
            cloudCounts = cloudCounts,
        )
    }
}

data class CloudTitle(val title: String, val cover: String, val status: String)

data class ProfileData(
    val username: String,
    val email: String,
    val genres: List<String>,
    val styles: List<String>,
    val tropes: List<String>,
    val origins: List<String>,
    val cloudCounts: Map<String, Int>,
) {
    val totalCloud: Int get() = cloudCounts.values.sum()
}

class LoginScreen(private val startOnSignUp: Boolean = false) : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        var create by remember { mutableStateOf(startOnSignUp) }
        var username by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var showPassword by remember { mutableStateOf(false) }
        var message by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(false) }

        fun changed() {
            RecomSync.forgetSent()
            RecomSync.dirty = true
        }

        fun submit() {
            if (busy || email.isBlank() || password.isEmpty()) return
            busy = true
            message = ""
            scope.launch {
                runCatching {
                    if (create) {
                        RecomAuth.signUp(username, email.trim(), password)
                    } else {
                        RecomAuth.signIn(email.trim(), password)
                        true
                    }
                }.onSuccess { signedIn ->
                    if (signedIn) {
                        changed()
                        navigator.pop()
                    } else {
                        message = "Check your email to confirm your account."
                    }
                }.onFailure { message = it.message ?: "Couldn’t sign in" }
                busy = false
            }
        }

        Scaffold(
            tabletMaxWidth = 520.dp,
            topBar = {
                AppBar(title = if (create) "Create account" else "Sign in", navigateUp = { navigator.pop() })
            },
        ) { padding ->
            androidx.compose.material3.Surface(
                modifier = Modifier
                    .padding(padding)
                    .padding(20.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                Column(
                    Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val field = Modifier.fillMaxWidth()
                    if (create) {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it.lowercase() },
                            modifier = field,
                            label = { Text("Username") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                imeAction = androidx.compose.ui.text.input.ImeAction.Next,
                            ),
                        )
                    }
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        modifier = field,
                        label = { Text("Email") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Email,
                            imeAction = androidx.compose.ui.text.input.ImeAction.Next,
                        ),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = field,
                        label = { Text("Password") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        visualTransformation = if (showPassword) {
                            androidx.compose.ui.text.input.VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            TextButton(onClick = { showPassword = !showPassword }) {
                                Text(if (showPassword) "Hide" else "Show")
                            }
                        },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
                            imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                        ),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { submit() }),
                    )
                    if (message.isNotEmpty()) {
                        Text(
                            message,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        )
                    }
                    Button(
                        enabled = !busy && email.isNotBlank() && password.isNotEmpty(),
                        modifier = field,
                        shape = RoundedCornerShape(14.dp),
                        onClick = ::submit,
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.padding(end = 8.dp).size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                        Text(
                            if (busy) {
                                "Please wait…"
                            } else if (create) {
                                "Create account"
                            } else {
                                "Sign in"
                            },
                        )
                    }
                    OutlinedButton(
                        modifier = field,
                        shape = RoundedCornerShape(14.dp),
                        onClick = {
                            changed()
                            navigator.replace(WebViewScreen(url = "$SITE/auth/anilist", initialTitle = "AniList"))
                        },
                    ) {
                        Text("Sign in with AniList")
                    }
                    TextButton(
                        onClick = {
                            create = !create
                            message = ""
                        },
                        modifier = field,
                    ) {
                        Text(if (create) "I already have an account" else "Create an account")
                    }
                }
            }
        }
    }
}

class CloudLibraryScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val tablet = isTabletUi()
        var titles by remember { mutableStateOf<List<CloudTitle>?>(null) }
        var message by remember { mutableStateOf<String?>(null) }
        var signedOut by remember { mutableStateOf(false) }
        var filter by remember { mutableStateOf<String?>(null) }
        var query by remember { mutableStateOf("") }
        var syncing by remember { mutableStateOf(false) }
        var refreshing by remember { mutableStateOf(false) }
        var synced by remember { mutableStateOf<String?>(null) }
        var reloadTick by remember { mutableStateOf(0) }

        LaunchedEffect(reloadTick) {
            if (reloadTick > 0) refreshing = true
            message = null
            runCatching { RecomAuth.library() }
                .onSuccess {
                    titles = it
                    signedOut = it == null
                }
                .onFailure { message = "Couldn’t load your library. Check your connection and try again." }
            refreshing = false
        }

        Scaffold(
            tabletMaxWidth = Dp.Unspecified,
            topBar = {
                AppBar(
                    title = "Cloud library",
                    navigateUp = { navigator.pop() },
                    actions = {
                        if (titles != null) {
                            TextButton(
                                enabled = !syncing,
                                onClick = {
                                    syncing = true
                                    scope.launch {
                                        synced = runCatching { RecomImport.run(again = true) }.getOrNull()
                                            ?.let {
                                                "Added ${it.added} to your library. " +
                                                    "${it.missing} not found in your sources."
                                            }
                                            ?: "Couldn’t sync. Try again."
                                        syncing = false
                                    }
                                },
                            ) { Text(if (syncing) "Syncing…" else "Sync to app") }
                            TextButton(
                                onClick = {
                                    RecomAuth.signOut()
                                    RecomSync.forgetSent()
                                    RecomSync.dirty = true
                                    navigator.pop()
                                },
                            ) { Text("Sign out") }
                        }
                    },
                )
            },
        ) { padding ->
            tachiyomi.presentation.core.components.material.PullRefresh(
                refreshing = refreshing,
                enabled = !refreshing && !signedOut,
                onRefresh = { reloadTick++ },
                indicatorPadding = padding,
            ) {
                Column(Modifier.padding(padding)) {
                    synced?.let {
                        androidx.compose.material3.Surface(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant,
                            ),
                        ) {
                            Text(
                                it,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    val list = titles
                    when {
                        signedOut -> RecomEmptyState(
                            icon = androidx.compose.material.icons.Icons.Outlined.AccountCircle,
                            title = "Sign in to Recom",
                            subtitle = tachiyomi.presentation.core.i18n.stringResource(
                                tachiyomi.i18n.kmk.KMR.strings.recom_cloud_sign_in_desc,
                            ),
                            actionLabel = "Sign in",
                            onAction = { navigator.replace(LoginScreen()) },
                            modifier = Modifier.padding(20.dp),
                        )
                        message != null -> RecomEmptyState(
                            icon = androidx.compose.material.icons.Icons.Outlined.WifiOff,
                            title = message.orEmpty(),
                            actionLabel = "Try again",
                            onAction = { reloadTick++ },
                            modifier = Modifier.padding(20.dp),
                        )
                        list == null -> PosterGridSkeleton(
                            columns = if (tablet) 5 else 3,
                            rows = 4,
                            modifier = Modifier.padding(16.dp),
                        )
                        else -> {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it.take(80) },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                placeholder = {
                                    Text(
                                        tachiyomi.presentation.core.i18n.stringResource(
                                            tachiyomi.i18n.kmk.KMR.strings.recom_cloud_search_hint,
                                        ),
                                    )
                                },
                                leadingIcon = {
                                    androidx.compose.material3.Icon(
                                        androidx.compose.material.icons.Icons.Outlined.Search,
                                        contentDescription = null,
                                    )
                                },
                                trailingIcon = {
                                    if (query.isNotEmpty()) {
                                        androidx.compose.material3.IconButton(onClick = { query = "" }) {
                                            androidx.compose.material3.Icon(
                                                androidx.compose.material.icons.Icons.Outlined.Close,
                                                contentDescription = null,
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = androidx.compose.foundation.shape.CircleShape,
                            )
                            val counts = remember(list) { list.groupingBy { it.status }.eachCount() }
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    null to "All (${list.size})",
                                    "reading" to "Reading (${counts["reading"] ?: 0})",
                                    "completed" to "Completed (${counts["completed"] ?: 0})",
                                    "plan_to_read" to "Plan (${counts["plan_to_read"] ?: 0})",
                                    "on_hold" to "On hold (${counts["on_hold"] ?: 0})",
                                    "dropped" to "Dropped (${counts["dropped"] ?: 0})",
                                ).forEach { (value, label) ->
                                    FilterChip(
                                        selected = filter == value,
                                        onClick = { filter = value },
                                        label = { Text(label) },
                                        shape = androidx.compose.foundation.shape.CircleShape,
                                    )
                                }
                            }
                            val shown = remember(list, filter, query) {
                                val needle = query.trim()
                                list.filter {
                                    (filter == null || it.status == filter) &&
                                        (needle.isEmpty() || it.title.contains(needle, ignoreCase = true))
                                }
                            }
                            if (shown.isEmpty()) {
                                RecomEmptyState(
                                    icon = androidx.compose.material.icons.Icons.Outlined.SearchOff,
                                    title = tachiyomi.presentation.core.i18n.stringResource(
                                        tachiyomi.i18n.kmk.KMR.strings.recom_cloud_empty,
                                    ),
                                    modifier = Modifier.padding(16.dp),
                                )
                            } else {
                                LazyVerticalGrid(
                                    GridCells.Adaptive(if (tablet) 142.dp else 104.dp),
                                    contentPadding = PaddingValues(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    items(shown) { item ->
                                        Column(
                                            Modifier.pressable {
                                                scope.launch {
                                                    val local = Injekt.get<GetLibraryManga>().await()
                                                        .firstOrNull { it.manga.title.equals(item.title, ignoreCase = true) }
                                                    navigator.push(
                                                        if (local != null) {
                                                            MangaScreen(local.manga.id)
                                                        } else {
                                                            GlobalSearchScreen(item.title, offerExtensions = true)
                                                        },
                                                    )
                                                }
                                            },
                                        ) {
                                            AsyncImage(
                                                model = item.cover,
                                                contentDescription = item.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(2f / 3f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(
                                                        androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant,
                                                    )
                                                    .border(
                                                        1.dp,
                                                        androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant,
                                                        RoundedCornerShape(14.dp),
                                                    ),
                                            )
                                            Text(
                                                item.title,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(top = 6.dp),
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
    }
}
