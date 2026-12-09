// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.volume100.R
import app.volume100.settings.Prefs

/**
 * Options for the slider bar and the floating button (from the layout research, 8 Dec 2026).
 * Each one can be switched on or off; changes apply the next time the bar or button appears.
 */
@Composable
fun BarOptionsCard(prefs: Prefs, onStatusLine: (Boolean) -> Unit) {
    var timeout by remember { mutableStateOf(prefs.barSystemTimeout) }
    var large by remember { mutableStateOf(prefs.largeTargets) }
    var longPress by remember { mutableStateOf(prefs.undockLongPress) }
    var haptics by remember { mutableStateOf(prefs.haptics) }
    var position by remember { mutableStateOf(prefs.barPosition) }
    var keyBar by remember { mutableStateOf(prefs.keyBarSide) }
    var mute by remember { mutableStateOf(prefs.tapToMute) }
    var statusLine by remember { mutableStateOf(prefs.showStatusLine) }
    var extras by remember { mutableStateOf(prefs.barExtras) }

    SectionCard(symbol = "▭", title = stringResource(R.string.bar_options_title), startExpanded = false) {
        FieldLabel(stringResource(R.string.bar_position))
        Choices(
            listOf(Prefs.BAR_TOP to R.string.bar_position_top, Prefs.BAR_BOTTOM to R.string.bar_position_bottom, Prefs.BAR_NEAR_BUBBLE to R.string.bar_position_bubble),
            position,
        ) { position = it; prefs.barPosition = it }
        HorizontalDivider()
        FieldLabel(stringResource(R.string.keybar_title))
        Choices(
            listOf(Prefs.KEYBAR_NORMAL to R.string.keybar_normal, Prefs.KEYBAR_RIGHT to R.string.keybar_right, Prefs.KEYBAR_LEFT to R.string.keybar_left),
            keyBar,
        ) { keyBar = it; prefs.keyBarSide = it }
        HelpText(stringResource(R.string.keybar_help))
        HorizontalDivider()
        FieldLabel(stringResource(R.string.haptics_title))
        Choices(
            listOf(Prefs.HAPTIC_OFF to R.string.haptics_off, Prefs.HAPTIC_SOFT to R.string.haptics_soft, Prefs.HAPTIC_NORMAL to R.string.haptics_normal),
            haptics,
        ) { haptics = it; prefs.haptics = it }
        HorizontalDivider()
        SettingSwitch(stringResource(R.string.bar_timeout), stringResource(R.string.bar_timeout_help), timeout) {
            timeout = it; prefs.barSystemTimeout = it
        }
        SettingSwitch(stringResource(R.string.large_targets), stringResource(R.string.large_targets_help), large) {
            large = it; prefs.largeTargets = it
        }
        SettingSwitch(stringResource(R.string.undock_long_press), stringResource(R.string.undock_long_press_help), longPress) {
            longPress = it; prefs.undockLongPress = it
        }
        SettingSwitch(stringResource(R.string.tap_to_mute), stringResource(R.string.tap_to_mute_help), mute) {
            mute = it; prefs.tapToMute = it
        }
        SettingSwitch(stringResource(R.string.status_line), stringResource(R.string.status_line_help), statusLine) {
            statusLine = it; prefs.showStatusLine = it; onStatusLine(it)
        }
        SettingSwitch(stringResource(R.string.bar_extras_switch), stringResource(R.string.bar_extras_help), extras) {
            extras = it; prefs.barExtras = it
        }
        HorizontalDivider()
        HelpText(stringResource(R.string.no_overlay_help))
    }
}

@Composable
internal fun Choices(options: List<Pair<String, Int>>, selected: String, onPick: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        options.forEach { (value, label) ->
            FilterChip(
                shape = RoundedCornerShape(50),
                selected = value == selected,
                onClick = { onPick(value) },
                label = { Text(stringResource(label), maxLines = 1, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
