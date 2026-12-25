package eu.kanade.tachiyomi.ui.foryou

import android.webkit.CookieManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
        val query = "{Page(perPage:30){media(type:MANGA,sort:POPULARITY_DESC,isAdult:false){coverImage{large}}}}"
        val request = Request.Builder().url("https://graphql.anilist.co")
            .post(buildJsonObject { put("query", query) }.toString().toRequestBody("application/json".toMediaType()))
            .build()
        Injekt.get<NetworkHelper>().client.newCall(request).execute().use { response ->
            Json.parseToJsonElement(response.body.string()).jsonObject.getValue("data")
                .jsonObject.getValue("Page").jsonObject.getValue("media").jsonArray
                .map { it.jsonObject.getValue("coverImage").jsonObject.getValue("large").jsonPrimitive.content }
        }
    }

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
}

data class CloudTitle(val title: String, val cover: String, val status: String)

class LoginScreen(private val startOnSignUp: Boolean = false) : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        var create by remember { mutableStateOf(startOnSignUp) }
        var username by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var message by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(false) }

        fun changed() {
            RecomSync.forgetSent()
            RecomSync.dirty = true
        }

        Scaffold(
            tabletMaxWidth = 480.dp,
            topBar = {
                AppBar(title = if (create) "Create account" else "Sign in", navigateUp = { navigator.pop() })
            },
        ) { padding ->
            Column(Modifier.padding(padding).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val field = Modifier.fillMaxWidth()
                if (create) {
                    OutlinedTextField(username, { username = it.lowercase() }, field, label = { Text("Username") })
                }
                OutlinedTextField(email, { email = it }, field, label = { Text("Email") }, singleLine = true)
                OutlinedTextField(
                    password,
                    { password = it },
                    field,
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
                if (message.isNotEmpty()) Text(message)
                Button(
                    enabled = !busy && email.isNotBlank() && password.isNotEmpty(),
                    modifier = field,
                    onClick = {
                        busy = true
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
                    },
                ) {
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
                    onClick = {
                        changed()
                        navigator.replace(WebViewScreen(url = "$SITE/auth/anilist", initialTitle = "AniList"))
                    },
                ) {
                    Text("Sign in with AniList")
                }
                TextButton(onClick = { create = !create }) {
                    Text(if (create) "I already have an account" else "Create an account")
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
        var titles by remember { mutableStateOf<List<CloudTitle>?>(null) }
        var message by remember { mutableStateOf<String?>(null) }
        var signedOut by remember { mutableStateOf(false) }
        var filter by remember { mutableStateOf<String?>(null) }
        var syncing by remember { mutableStateOf(false) }
        var synced by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(Unit) {
            runCatching { RecomAuth.library() }
                .onSuccess {
                    titles = it
                    signedOut = it == null
                }
                .onFailure { message = "Couldn’t load your library. Go back and try again." }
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
            Column(Modifier.padding(padding)) {
                synced?.let { Text(it, Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) }
                val list = titles
                when {
                    signedOut -> Button(onClick = { navigator.replace(LoginScreen()) }, Modifier.padding(20.dp)) {
                        Text("Sign in")
                    }
                    message != null -> Text(message.orEmpty(), Modifier.padding(20.dp))
                    list == null -> CircularProgressIndicator(Modifier.padding(32.dp))
                    else -> {
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                null to "All",
                                "reading" to "Reading",
                                "completed" to "Completed",
                                "plan_to_read" to "Plan to read",
                                "on_hold" to "On hold",
                                "dropped" to "Dropped",
                            ).forEach { (value, label) ->
                                FilterChip(filter == value, { filter = value }, { Text(label) })
                            }
                        }
                        val shown = list.filter { filter == null || it.status == filter }
                        if (shown.isEmpty()) Text("Nothing here yet.", Modifier.padding(20.dp))
                        LazyVerticalGrid(
                            GridCells.Adaptive(if (isTabletUi()) 150.dp else 104.dp),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(shown) { item ->
                                Column(
                                    Modifier.clickable {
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
                                        modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                                            .clip(RoundedCornerShape(14.dp)),
                                    )
                                    Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
