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
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.sleep_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.sleep_help), style = MaterialTheme.typography.bodySmall)
            if (s.endsAt > 0L) {
                Text(stringResource(R.string.sleep_notification_text, s.clock(s.endsAt)), style = MaterialTheme.typography.bodyLarge)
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(15, 30, 45, 60, 90).forEach { m ->
                        OutlinedButton(onClick = { s.onMinutes(m.toString()) }, modifier = Modifier.weight(1f)) {
                            Text("$m", maxLines = 1)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = s.minutes,
                        onValueChange = { v -> s.onMinutes(v.filter { it.isDigit() }.take(4)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(110.dp),
                    )
                    Text(stringResource(R.string.dim_timer_minutes), modifier = Modifier.weight(1f))
                    Button(onClick = s.onStart, enabled = (s.minutes.toIntOrNull() ?: 0) > 0) {
                        Text(stringResource(R.string.dim_timer_start))
                    }
                }
            }
            Text(stringResource(R.string.sleep_fade))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(0, 30, 60, 120).forEach { sec ->
                    val m = Modifier.weight(1f)
                    val label = if (sec == 0) stringResource(R.string.sleep_fade_none) else stringResource(R.string.sleep_fade_seconds, sec)
                    if (sec == s.fadeSeconds) Button(onClick = { s.onFade(sec) }, modifier = m) { Text(label, maxLines = 1) }
                    else OutlinedButton(onClick = { s.onFade(sec) }, modifier = m) { Text(label, maxLines = 1) }
                }
            }
        }
    }
}
