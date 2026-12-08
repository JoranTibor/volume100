// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import app.volume100.core.DimSchedule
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
    val advanced: Boolean,
    val advancedActive: Boolean,
    val onAdvanced: (Boolean) -> Unit,
    val openAccessibility: () -> Unit,
    val scheduleOn: Boolean,
    val scheduleStart: Int,
    val scheduleEnd: Int,
    val onSchedule: (Boolean) -> Unit,
    val onPickStart: () -> Unit,
    val onPickEnd: () -> Unit,
    val timerAt: Long,
    val timerTurnsOn: Boolean,
    val timerMinutes: String,
    val onTimerTurnsOn: (Boolean) -> Unit,
    val onTimerMinutes: (String) -> Unit,
    val onTimerStart: () -> Unit,
    val onTimerStop: () -> Unit,
    val clock: (Long) -> String,
)

@Composable
private fun ToggleRow(title: String, help: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(help, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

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
            HorizontalDivider()
            ToggleRow(stringResource(R.string.dim_advanced), stringResource(R.string.dim_advanced_help), d.advanced, d.onAdvanced)
            if (d.advanced) {
                if (d.advancedActive) {
                    Text(stringResource(R.string.dim_advanced_active), style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(stringResource(R.string.dim_advanced_not_enabled), color = MaterialTheme.colorScheme.error)
                    Text(stringResource(R.string.keys_restricted_help), style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = d.openAccessibility) { Text(stringResource(R.string.keys_open_settings)) }
                }
            } else {
                Text(stringResource(R.string.dim_limit_help), style = MaterialTheme.typography.bodySmall)
                d.openExtraDim?.let { open -> OutlinedButton(onClick = open) { Text(stringResource(R.string.dim_open_extra_dim)) } }
            }
            HorizontalDivider()
            ToggleRow(stringResource(R.string.dim_schedule), stringResource(R.string.dim_schedule_help), d.scheduleOn, d.onSchedule)
            if (d.scheduleOn) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = d.onPickStart, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.dim_from, DimSchedule.hhmm(d.scheduleStart)), maxLines = 1)
                    }
                    OutlinedButton(onClick = d.onPickEnd, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.dim_to, DimSchedule.hhmm(d.scheduleEnd)), maxLines = 1)
                    }
                }
            }
            HorizontalDivider()
            Text(stringResource(R.string.dim_timer), style = MaterialTheme.typography.bodyLarge)
            if (d.timerAt > 0L) {
                Text(
                    stringResource(if (d.timerTurnsOn) R.string.dim_timer_on_at else R.string.dim_timer_off_at, d.clock(d.timerAt)),
                )
                OutlinedButton(onClick = d.onTimerStop) { Text(stringResource(R.string.dim_timer_stop)) }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(false to R.string.dim_timer_off_after, true to R.string.dim_timer_on_in).forEach { (on, res) ->
                        val m = Modifier.weight(1f)
                        if (d.timerTurnsOn == on) Button(onClick = { d.onTimerTurnsOn(on) }, modifier = m) { Text(stringResource(res), maxLines = 1) }
                        else OutlinedButton(onClick = { d.onTimerTurnsOn(on) }, modifier = m) { Text(stringResource(res), maxLines = 1) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = d.timerMinutes,
                        onValueChange = { v -> d.onTimerMinutes(v.filter { it.isDigit() }.take(4)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(110.dp),
                    )
                    Text(stringResource(R.string.dim_timer_minutes), modifier = Modifier.weight(1f))
                    Button(onClick = d.onTimerStart, enabled = (d.timerMinutes.toIntOrNull() ?: 0) > 0) {
                        Text(stringResource(R.string.dim_timer_start))
                    }
                }
            }
        }
    }
}
