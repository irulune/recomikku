package eu.kanade.presentation.components

import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import eu.kanade.presentation.theme.LocalGlasmio
import eu.kanade.presentation.theme.supportsGlasmio
import io.github.neoruaa.glasmio.ui.GlasmioSwitch

/** Glasmio's switch when that interface is on, else the Material one. */
@Composable
fun AppSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // A display-only switch stays Material, so taps still reach the row behind it
    if (supportsGlasmio() && LocalGlasmio.current && onCheckedChange != null) {
        GlasmioSwitch(checked = checked, onCheckedChange = onCheckedChange, modifier = modifier, enabled = enabled)
    } else {
        Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = modifier, enabled = enabled)
    }
}
