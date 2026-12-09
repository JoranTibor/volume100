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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.volume100.R

/** Everything the sleep timer card needs. */
data class SleepUi(
    val endsAt: Long,
    val minutes: String,
    val fadeSeconds: Int,
    val onMinutes: (String) -> Unit,
    val onFade: (Int) -> Unit,
    val onStart: () -> Unit,
    val onExtend: (Int) -> Unit,
    val onStop: () -> Unit,
    val clock: (Long) -> String,
)

@Composable
fun SleepCard(s: SleepUi) {
    val running = s.endsAt > 0L
    SectionCard(
        symbol = "zᶻ",
        title = stringResource(R.string.sleep_title),
        status = if (running) stringResource(R.string.sleep_notification_text, s.clock(s.endsAt))
        else stringResource(R.string.sleep_status_off, s.minutes),
        active = running,
    ) {
        run {
            MoreInfo(stringResource(R.string.sleep_help))
            if (running) {
                Text(
                    stringResource(R.string.sleep_notification_text, s.clock(s.endsAt)),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { s.onExtend(5) }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.sleep_plus, 5), maxLines = 1)
                    }
                    OutlinedButton(onClick = { s.onExtend(15) }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.sleep_plus, 15), maxLines = 1)
                    }
                    Button(onClick = s.onStop, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.sleep_stop), maxLines = 1) }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(15, 30, 45, 60, 90).forEach { m ->
                        androidx.compose.material3.FilterChip(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                            selected = s.minutes == m.toString(),
                            onClick = { s.onMinutes(m.toString()) },
                            label = { Text("$m", maxLines = 1, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                MinutesRow(s.minutes, s.onMinutes, stringResource(R.string.dim_timer_minutes), stringResource(R.string.dim_timer_start), s.onStart)
            }
            FieldLabel(stringResource(R.string.sleep_fade))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(0, 30, 60, 120).forEach { sec ->
                    val label = when {
                        sec == 0 -> stringResource(R.string.sleep_fade_none)
                        sec % 60 == 0 -> stringResource(R.string.sleep_fade_minutes, sec / 60)
                        else -> stringResource(R.string.sleep_fade_seconds, sec)
                    }
                    androidx.compose.material3.FilterChip(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                        selected = sec == s.fadeSeconds,
                        onClick = { s.onFade(sec) },
                        label = { Text(label, maxLines = 1, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
