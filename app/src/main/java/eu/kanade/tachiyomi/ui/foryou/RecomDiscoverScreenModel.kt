package eu.kanade.tachiyomi.ui.foryou

// KMK -->
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import cafe.adriel.voyager.core.model.ScreenModel
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.i18n.kmk.KMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Holds the latest swipe back so it can be undone, as Recom has no way to take one back. It is sent on the next swipe,
 * when the deck is closed or when the app goes to the background.
 */
class RecomDiscoverScreenModel :
    ScreenModel,
    DefaultLifecycleObserver {
    private var pending by mutableStateOf<Pair<Long, String>?>(null)

    val canUndo get() = pending != null

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    fun swipe(anilistId: Long, action: String) {
        send()
        pending = anilistId to action
    }

    fun undo(): Boolean {
        if (pending == null) return false
        pending = null
        return true
    }

    private fun send() {
        val (anilistId, action) = pending ?: return
        pending = null
        // Deliberately outlives the screen: this also runs as the deck is closing
        launchIO {
            if (!RecomSync.swipe(anilistId, action)) {
                withUIContext { Injekt.get<Application>().toast(KMR.strings.recom_not_saved) }
            }
        }
    }

    override fun onStop(owner: LifecycleOwner) = send()

    override fun onDispose() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(this)
        send()
    }
}
// KMK <--
