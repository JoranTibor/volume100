// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.volume100.R
import app.volume100.Volume100App
import app.volume100.audio.DeviceCurveReader
import app.volume100.audio.EngineState
import app.volume100.audio.TestTone
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private val engine by lazy { (application as Volume100App).engine }
    private val state = mutableStateOf<EngineState?>(null)
    private val listener: (EngineState) -> Unit = { state.value = it }
    private val tone = TestTone()
    private val tonePlaying = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        engine.start()
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    state.value?.let { s ->
                        VolumeScreen(
                            s,
                            onPercent = engine::setPercent,
                            onStep = engine::step,
                            onCopy = { copyDiagnostics(s) },
                            tonePlaying = tonePlaying.value,
                            onToggleTone = ::toggleTone,
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        engine.recheckDevice() // output may have changed (headphones) while we were away
        engine.addListener(listener)
    }

    override fun onStop() {
        engine.removeListener(listener)
        tone.stop() // never leave the test tone running in the background
        tonePlaying.value = false
        super.onStop()
        // The engine keeps running while the process lives. Phase 2 moves it into a foreground
        // service so the effect survives when Android reclaims the app.
    }

    private fun toggleTone() {
        if (tone.isPlaying) tone.stop() else tone.start()
        tonePlaying.value = tone.isPlaying
    }

    private fun copyDiagnostics(s: EngineState) {
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText("Volume100", diagnosticsText(s)))
        Toast.makeText(this, R.string.copied, Toast.LENGTH_LONG).show()
    }

    private fun diagnosticsText(s: EngineState): String {
        val am = getSystemService(AudioManager::class.java)
        val c = s.curve
        return buildString {
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Media steps: min ${am.getStreamMinVolume(AudioManager.STREAM_MUSIC)}, max ${c.curve.maxIndex}")
            appendLine("Output: ${DeviceCurveReader.typeName(c.deviceType)}")
            appendLine("Curve: ${if (c.fromDevice) "measured by Android" else "estimated (device gave no dB values)"}")
            appendLine("Effect: ${s.effectName ?: "none"}, control: ${s.effectHasControl}")
            appendLine("Now: ${s.percent}% = step ${s.target.systemIndex} + ${"%.1f".format(s.target.gainDb)} dB")
            appendLine("Step dB (relative to max):")
            c.curve.asList().forEachIndexed { i, db ->
                val raw = c.rawDb.getOrNull(i)
                appendLine("  $i: ${if (i == 0) "mute" else "%.1f".format(db)}  (raw ${raw?.let { "%.1f".format(it) }})")
            }
        }
    }
}

@Composable
private fun VolumeScreen(
    s: EngineState,
    onPercent: (Int) -> Unit,
    onStep: (Int) -> Unit,
    onCopy: () -> Unit,
    tonePlaying: Boolean,
    onToggleTone: () -> Unit,
) {
    Column(
        Modifier
            .safeDrawingPadding()
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.media_volume), style = MaterialTheme.typography.titleMedium)
        Text("${s.percent}%", fontSize = 64.sp)
        Slider(
            value = s.percent.toFloat(),
            onValueChange = { onPercent(it.roundToInt()) },
            valueRange = 0f..100f,
            steps = 99,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { onStep(-1) }) { Text(stringResource(R.string.step_down)) }
            Button(onClick = { onStep(+1) }) { Text(stringResource(R.string.step_up)) }
        }
        OutlinedButton(onClick = onToggleTone) {
            Text(stringResource(if (tonePlaying) R.string.tone_stop else R.string.tone_start))
        }
        if (s.effectName != null && !s.effectHasControl) {
            Text(stringResource(R.string.effect_lost), color = MaterialTheme.colorScheme.error)
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.diagnostics), style = MaterialTheme.typography.titleSmall)
                Text(
                    "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}\n" +
                        "Output: ${DeviceCurveReader.typeName(s.curve.deviceType)}\n" +
                        "Steps: ${s.curve.curve.maxIndex} · Curve: ${if (s.curve.fromDevice) "measured" else "estimated"}\n" +
                        "Effect: ${s.effectName ?: "-"} · Control: ${s.effectHasControl}\n" +
                        "Now: step ${s.target.systemIndex} ${"%+.1f".format(s.target.gainDb)} dB",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                )
                OutlinedButton(onClick = onCopy) { Text(stringResource(R.string.copy_diagnostics)) }
            }
        }
        Text(stringResource(R.string.privacy_note), style = MaterialTheme.typography.bodySmall)
    }
}
