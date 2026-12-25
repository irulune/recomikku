package eu.kanade.presentation.theme

import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.runtime.staticCompositionLocalOf

/** True while the Glasmio interface is switched on and this Android version can run it. */
val LocalGlasmio = staticCompositionLocalOf { false }

@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
fun supportsGlasmio(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
