package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** Colors for the default theme: neutral surfaces with a rose accent, so covers stand out. */
internal object TachiyomiColorScheme : BaseColorScheme() {

    override val darkScheme = darkColorScheme(
        primary = Color(0xFFFF5C77),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFF8C1D33),
        onPrimaryContainer = Color(0xFFFFD9DE),
        inversePrimary = Color(0xFFD81B47),
        secondary = Color(0xFFFF5C77), // Unread badge
        onSecondary = Color(0xFFFFFFFF), // Unread badge text
        secondaryContainer = Color(0xFF3D1B23), // Navigation bar selector pill & pro
        onSecondaryContainer = Color(0xFFFFD9DE), // Navigation bar selector icon
        tertiary = Color(0xFF7ADC77), // Downloaded badge
        onTertiary = Color(0xFF003909), // Downloaded badge text
        tertiaryContainer = Color(0xFF005312),
        onTertiaryContainer = Color(0xFF95F990),
        background = Color(0xFF0B0B0D),
        onBackground = Color(0xFFF5F5F7),
        surface = Color(0xFF0B0B0D),
        onSurface = Color(0xFFF5F5F7),
        surfaceVariant = Color(0xFF1C1C1F), // Navigation bar background (ThemePrefWidget)
        onSurfaceVariant = Color(0xFFB4B4BB),
        surfaceTint = Color(0xFFFF5C77),
        inverseSurface = Color(0xFFF5F5F7),
        inverseOnSurface = Color(0xFF0B0B0D),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF85858D),
        outlineVariant = Color(0xFF2E2E33),
        surfaceContainerLowest = Color(0xFF0E0E10),
        surfaceContainerLow = Color(0xFF121214),
        surfaceContainer = Color(0xFF161619), // Navigation bar background
        surfaceContainerHigh = Color(0xFF202024),
        surfaceContainerHighest = Color(0xFF29292E),
    )

    override val lightScheme = lightColorScheme(
        primary = Color(0xFFD81B47),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFD9DE),
        onPrimaryContainer = Color(0xFF40000F),
        inversePrimary = Color(0xFFFF8A9C),
        secondary = Color(0xFFD81B47), // Unread badge
        onSecondary = Color(0xFFFFFFFF), // Unread badge text
        secondaryContainer = Color(0xFFFFE1E5), // Navigation bar selector pill & progress indicator (remaining)
        onSecondaryContainer = Color(0xFF40000F), // Navigation bar selector icon
        tertiary = Color(0xFF006E1B), // Downloaded badge
        onTertiary = Color(0xFFFFFFFF), // Downloaded badge text
        tertiaryContainer = Color(0xFF95F990),
        onTertiaryContainer = Color(0xFF002203),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF111113),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF111113),
        surfaceVariant = Color(0xFFF2F2F5), // Navigation bar background (ThemePrefWidget)
        onSurfaceVariant = Color(0xFF55555C),
        surfaceTint = Color(0xFFD81B47),
        inverseSurface = Color(0xFF2C2C30),
        inverseOnSurface = Color(0xFFF5F5F7),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        outline = Color(0xFF75757D),
        outlineVariant = Color(0xFFDDDDE2),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF8F8FA),
        surfaceContainer = Color(0xFFF4F4F6), // Navigation bar background
        surfaceContainerHigh = Color(0xFFEEEEF1),
        surfaceContainerHighest = Color(0xFFE8E8EC),
    )
}
