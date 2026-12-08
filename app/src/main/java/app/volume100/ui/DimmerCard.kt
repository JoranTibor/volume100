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
fun DimmerCard(d: DimmerUi) {
    val status = when {
        d.on -> stringResource(R.string.dim_status_on, d.level.coerceAtMost(d.maxLevel))
        d.scheduleOn -> stringResource(R.string.dim_status_schedule, DimSchedule.hhmm(d.scheduleStart), DimSchedule.hhmm(d.scheduleEnd))
        else -> null
    }
    SectionCard(symbol = "☾", title = stringResource(R.string.dim_title), status = status, active = d.on) {
        run {
            SettingSwitch(stringResource(R.string.dim_switch), stringResource(R.string.dim_switch_help), d.on, d.onSwitch)
            FieldLabel(stringResource(R.string.dim_level, d.level.coerceAtMost(d.maxLevel)))
            CleanSlider(
                value = d.level.coerceAtMost(d.maxLevel).toFloat(),
                onValueChange = { d.onLevel(it.roundToInt()) },
                valueRange = 0f..d.maxLevel.toFloat(),
            )
            FieldLabel(stringResource(R.string.warm_level, d.warm))
            CleanSlider(
                value = d.warm.toFloat(),
                onValueChange = { d.onWarm(it.roundToInt()) },
                valueRange = 0f..100f,
            )
            HorizontalDivider()
            SettingSwitch(stringResource(R.string.dim_keep_on), stringResource(R.string.dim_keep_on_help), d.keepOn, d.onKeepOn)
            HorizontalDivider()
            SettingSwitch(stringResource(R.string.dim_advanced), stringResource(R.string.dim_advanced_help), d.advanced, d.onAdvanced)
            if (d.advanced) {
                if (d.advancedActive) {
                    HelpText(stringResource(R.string.dim_advanced_active))
                } else {
                    Text(stringResource(R.string.dim_advanced_not_enabled), color = MaterialTheme.colorScheme.error)
                    HelpText(stringResource(R.string.keys_restricted_help))
                    OutlinedButton(onClick = d.openAccessibility) { Text(stringResource(R.string.keys_open_settings)) }
                }
            } else {
                HelpText(stringResource(R.string.dim_limit_help))
                d.openExtraDim?.let { open -> OutlinedButton(onClick = open) { Text(stringResource(R.string.dim_open_extra_dim)) } }
            }
            HorizontalDivider()
            SettingSwitch(stringResource(R.string.dim_schedule), stringResource(R.string.dim_schedule_help), d.scheduleOn, d.onSchedule)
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(false to R.string.dim_timer_off_after, true to R.string.dim_timer_on_in).forEach { (on, res) ->
                        androidx.compose.material3.FilterChip(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                            selected = d.timerTurnsOn == on,
                            onClick = { d.onTimerTurnsOn(on) },
                            label = { Text(stringResource(res), maxLines = 1, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                MinutesRow(d.timerMinutes, d.onTimerMinutes, stringResource(R.string.dim_timer_minutes), stringResource(R.string.dim_timer_start), d.onTimerStart)
            }
        }
    }
}
