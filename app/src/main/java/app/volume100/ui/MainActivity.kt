// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Switch
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.Alignment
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
import app.volume100.service.VolumeService
import app.volume100.settings.Prefs
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private val engine by lazy { (application as Volume100App).engine }
    private val state = mutableStateOf<EngineState?>(null)
    private val listener: (EngineState) -> Unit = { state.value = it }
    private val tone = TestTone()
    private val tonePlaying = mutableStateOf(false)
    private val prefs by lazy { Prefs(this) }
    private val serviceOn = mutableStateOf(false)
    private val overlayOn = mutableStateOf(false)
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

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
                            serviceOn = serviceOn.value,
                            onService = ::setService,
                            overlayOn = overlayOn.value,
                            onOverlay = ::setOverlay,
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        engine.start() // no-op when already running (e.g. by the service)
        engine.recheckDevice() // output may have changed (headphones) while we were away
        engine.addListener(listener)
        refreshControls()
    }

    /** Re-read switch states; the overlay permission may have been granted in Settings meanwhile. */
    private fun refreshControls() {
        serviceOn.value = prefs.serviceWanted && VolumeService.isRunning
        overlayOn.value = prefs.overlayWanted && Settings.canDrawOverlays(this)
        if (serviceOn.value) VolumeService.start(this, VolumeService.ACTION_REFRESH_OVERLAY)
    }

    private fun setService(on: Boolean) {
        prefs.serviceWanted = on
        if (on) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
            VolumeService.start(this)
        } else {
            prefs.overlayWanted = false
            VolumeService.stop(this)
            // The app itself is still open: keep the engine running for the slider here.
            window.decorView.postDelayed({ engine.start() }, 500)
        }
        serviceOn.value = on
        overlayOn.value = prefs.overlayWanted
    }

    private fun setOverlay(on: Boolean) {
        prefs.overlayWanted = on
        if (on && !Settings.canDrawOverlays(this)) {
            Toast.makeText(this, R.string.overlay_permission_needed, Toast.LENGTH_LONG).show()
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")),
            )
            return // refreshControls() runs when we come back
        }
        if (on && !prefs.serviceWanted) setService(true)
        VolumeService.start(this, VolumeService.ACTION_REFRESH_OVERLAY)
        overlayOn.value = on
    }

    override fun onStop() {
        engine.removeListener(listener)
        tone.stop() // never leave the test tone running in the background
        tonePlaying.value = false
        super.onStop()
        // Without the service the engine keeps running only while the process lives.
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
            appendLine("Volume100 ${app.volume100.BuildConfigInfo.versionName(this@MainActivity)}")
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
    serviceOn: Boolean,
    onService: (Boolean) -> Unit,
    overlayOn: Boolean,
    onOverlay: (Boolean) -> Unit,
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
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.controls_title), style = MaterialTheme.typography.titleSmall)
                SwitchRow(stringResource(R.string.service_switch), stringResource(R.string.service_switch_help), serviceOn, onService)
                HorizontalDivider()
                SwitchRow(stringResource(R.string.overlay_switch), stringResource(R.string.overlay_switch_help), overlayOn, onOverlay)
                HorizontalDivider()
                Text(stringResource(R.string.tile_help), style = MaterialTheme.typography.bodySmall)
            }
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
        Text("Volume100 ${app.volume100.BuildConfigInfo.versionName(androidx.compose.ui.platform.LocalContext.current)}", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SwitchRow(title: String, help: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(help, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
