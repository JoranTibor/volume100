// SPDX-License-Identifier: GPL-3.0-or-later
//
// Mixer per app: one slider per app on top of the main volume. Our own design; the idea comes from a
// tester's request (the old Windows Phone volume panel) and Samsung SoundAssistant. No code from either.

package app.volume100.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.volume100.R
import kotlin.math.roundToInt

/** One row of the mixer: an app that plays now or whose level the user changed earlier. */
data class MixerApp(val packageName: String, val label: String, val level: Int, val playing: Boolean)

/** Everything the mixer card needs. */
data class MixerUi(
    val on: Boolean,
    val serviceOn: Boolean,
    val apps: List<MixerApp>,
    val onSwitch: (Boolean) -> Unit,
    val onLevel: (packageName: String, level: Int) -> Unit,
)

@Composable
fun MixerCard(m: MixerUi) {
    val playing = m.apps.count { it.playing }
    SectionCard(
        symbol = "≡",
        title = stringResource(R.string.mixer_title),
        status = if (m.on) stringResource(R.string.mixer_status_on, playing) else null,
        active = m.on,
        startExpanded = m.on,
    ) {
        SettingSwitch(stringResource(R.string.mixer_switch), stringResource(R.string.mixer_switch_help), m.on, m.onSwitch)
        if (m.on) {
            if (!m.serviceOn) Text(stringResource(R.string.mixer_needs_service), color = MaterialTheme.colorScheme.error)
            if (m.apps.isEmpty()) HelpText(stringResource(R.string.mixer_empty))
            m.apps.forEach { app ->
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(app.label, style = MaterialTheme.typography.bodyLarge)
                            HelpText(stringResource(if (app.playing) R.string.mixer_app_playing else R.string.mixer_app_silent))
                        }
                        Text(
                            if (app.level == 0) stringResource(R.string.mixer_mute) else "${app.level}%",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    CleanSlider(
                        value = app.level.toFloat(),
                        onValueChange = { m.onLevel(app.packageName, it.roundToInt()) },
                        valueRange = 0f..100f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        MoreInfo(stringResource(R.string.mixer_help))
        FieldLabel(stringResource(R.string.together_title))
        MoreInfo(stringResource(R.string.together_help))
    }
}
