// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.volume100.R
import kotlin.math.roundToInt

/** Everything the screen dimmer card needs. */
data class DimmerUi(
    val on: Boolean,
    val level: Int,
    val maxLevel: Int,
    val warm: Int,
    val keepOn: Boolean,
    val onSwitch: (Boolean) -> Unit,
    val onLevel: (Int) -> Unit,
    val onWarm: (Int) -> Unit,
    val onKeepOn: (Boolean) -> Unit,
    val openExtraDim: (() -> Unit)?,
)

@Composable
fun DimmerCard(d: DimmerUi) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.dim_title), style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.dim_switch), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.dim_switch_help), style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = d.on, onCheckedChange = d.onSwitch)
            }
            Text(stringResource(R.string.dim_level, d.level.coerceAtMost(d.maxLevel)))
            Slider(
                value = d.level.coerceAtMost(d.maxLevel).toFloat(),
                onValueChange = { d.onLevel(it.roundToInt()) },
                valueRange = 0f..d.maxLevel.toFloat(),
            )
            Text(stringResource(R.string.warm_level, d.warm))
            Slider(
                value = d.warm.toFloat(),
                onValueChange = { d.onWarm(it.roundToInt()) },
                valueRange = 0f..100f,
            )
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.dim_keep_on), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.dim_keep_on_help), style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = d.keepOn, onCheckedChange = d.onKeepOn)
            }
            Text(stringResource(R.string.dim_limit_help), style = MaterialTheme.typography.bodySmall)
            d.openExtraDim?.let { open -> OutlinedButton(onClick = open) { Text(stringResource(R.string.dim_open_extra_dim)) } }
        }
    }
}
