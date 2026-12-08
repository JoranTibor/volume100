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
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.semantics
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
    private val keysWanted = mutableStateOf(false)
    private val keysEnabled = mutableStateOf(false)
    private val keyStep = mutableStateOf(2)
    private val showKeysConsent = mutableStateOf(false)
    private val dimmer by lazy { (application as Volume100App).dimmer }
    private val dimOn = mutableStateOf(false)
    private val dimLevel = mutableStateOf(40)
    private val warmLevel = mutableStateOf(0)
    private val dimKeepOn = mutableStateOf(false)
    private val dimAdvanced = mutableStateOf(false)
    private val dimAdvancedActive = mutableStateOf(false)
    private val dimMax = mutableStateOf(80)
    private val showDimConsent = mutableStateOf(false)
    private val scheduleOn = mutableStateOf(false)
    private val scheduleStart = mutableStateOf(23 * 60)
    private val scheduleEnd = mutableStateOf(5 * 60)
    private val timerAt = mutableStateOf(0L)
    private val timerTurnsOn = mutableStateOf(false)
    private val timerMinutes = mutableStateOf("60")
    private val dimListener: () -> Unit = { refreshDimState() }
    private val sleepAt = mutableStateOf(0L)
    private val sleepMinutes = mutableStateOf("30")
    private val sleepFade = mutableStateOf(30)
    private val uiTick = object : Runnable {
        override fun run() {
            sleepAt.value = prefs.sleepAt
            refreshDimState()
            window.decorView.postDelayed(this, 5_000L)
        }
    }

    private fun sleepCommand(action: String, minutes: Int = 0) {
        val ok = try {
            startForegroundService(Intent(this, VolumeService::class.java).setAction(action).putExtra(VolumeService.EXTRA_MINUTES, minutes))
            true
        } catch (e: IllegalStateException) { false }
        if (!ok) Toast.makeText(this, R.string.service_refused, Toast.LENGTH_LONG).show()
        window.decorView.postDelayed({ sleepAt.value = prefs.sleepAt }, 300)
    }

    private fun refreshDimState() {
        dimOn.value = dimmer.isShowing
        dimAdvanced.value = prefs.dimAdvanced
        dimAdvancedActive.value = dimmer.advancedActive
        dimMax.value = dimmer.maxDimPercent
        scheduleOn.value = prefs.dimScheduleOn
        scheduleStart.value = prefs.dimScheduleStart
        scheduleEnd.value = prefs.dimScheduleEnd
        timerAt.value = prefs.dimTimerAt.let { if (it > System.currentTimeMillis()) it else 0L }
        timerTurnsOn.value = prefs.dimTimerTurnsOn
    }
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        engine.start()
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    if (showKeysConsent.value) KeysConsentDialog(::onKeysConsent)
                    if (showDimConsent.value) DimConsentDialog(::onDimConsent)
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
                            keys = KeysUi(
                                wanted = keysWanted.value,
                                serviceEnabled = keysEnabled.value,
                                step = keyStep.value,
                                onWanted = ::setKeys,
                                onStep = { prefs.keyStep = it; keyStep.value = it },
                                openSettings = ::openAccessibilitySettings,
                            ),
                            onMode = engine::setMode,
                            dim = DimmerUi(
                                on = dimOn.value,
                                level = dimLevel.value,
                                maxLevel = dimMax.value,
                                warm = warmLevel.value,
                                keepOn = dimKeepOn.value,
                                onSwitch = ::setDim,
                                onLevel = { prefs.dimLevel = it; dimLevel.value = it; dimmer.refresh() },
                                onWarm = { prefs.warmLevel = it; warmLevel.value = it; dimmer.refresh() },
                                onKeepOn = { prefs.dimKeepScreenOn = it; dimKeepOn.value = it; dimmer.refresh() },
                                openExtraDim = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    { openExtraDim() }
                                } else null,
                                advanced = dimAdvanced.value,
                                advancedActive = dimAdvancedActive.value,
                                onAdvanced = ::setDimAdvanced,
                                openAccessibility = ::openAccessibilitySettings,
                                scheduleOn = scheduleOn.value,
                                scheduleStart = scheduleStart.value,
                                scheduleEnd = scheduleEnd.value,
                                onSchedule = { prefs.dimScheduleOn = it; scheduleOn.value = it; dimTimersChanged() },
                                onPickStart = { pickTime(prefs.dimScheduleStart) { prefs.dimScheduleStart = it; dimTimersChanged() } },
                                onPickEnd = { pickTime(prefs.dimScheduleEnd) { prefs.dimScheduleEnd = it; dimTimersChanged() } },
                                timerAt = timerAt.value,
                                timerTurnsOn = timerTurnsOn.value,
                                timerMinutes = timerMinutes.value,
                                onTimerTurnsOn = { prefs.dimTimerTurnsOn = it; timerTurnsOn.value = it },
                                onTimerMinutes = { timerMinutes.value = it },
                                onTimerStart = ::startDimTimer,
                                onTimerStop = { prefs.dimTimerAt = 0L; dimTimersChanged() },
                                clock = { android.text.format.DateFormat.getTimeFormat(this@MainActivity).format(java.util.Date(it)) },
                            ),
                            sleep = SleepUi(
                                endsAt = sleepAt.value,
                                minutes = sleepMinutes.value,
                                fadeSeconds = sleepFade.value,
                                onMinutes = { sleepMinutes.value = it },
                                onFade = { prefs.sleepFadeSeconds = it; sleepFade.value = it },
                                onStart = {
                                    sleepMinutes.value.toIntOrNull()?.coerceIn(1, 24 * 60)?.let { sleepCommand(VolumeService.ACTION_SLEEP_START, it) }
                                },
                                onExtend = { sleepCommand(VolumeService.ACTION_SLEEP_EXTEND, it) },
                                onStop = { sleepCommand(VolumeService.ACTION_SLEEP_CANCEL) },
                                clock = { android.text.format.DateFormat.getTimeFormat(this@MainActivity).format(java.util.Date(it)) },
                            ),
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as Volume100App).uiVisible = true
        engine.start() // no-op when already running (e.g. by the service)
        engine.recheckDevice() // output may have changed (headphones) while we were away
        engine.addListener(listener)
        dimmer.addListener(dimListener)
        refreshControls()
    }

    /** Re-read switch states; the overlay permission may have been granted in Settings meanwhile. */
    private fun refreshControls() {
        serviceOn.value = prefs.serviceWanted && VolumeService.isRunning
        overlayOn.value = prefs.overlayWanted && Settings.canDrawOverlays(this)
        keysWanted.value = prefs.keysWanted
        keysEnabled.value = isKeyServiceEnabled()
        keyStep.value = prefs.keyStep
        refreshDimState()
        timerMinutes.value = prefs.dimTimerMinutes.toString()
        sleepMinutes.value = prefs.sleepMinutes.toString()
        sleepFade.value = prefs.sleepFadeSeconds
        window.decorView.removeCallbacks(uiTick)
        uiTick.run()
        dimLevel.value = prefs.dimLevel
        warmLevel.value = prefs.warmLevel
        dimKeepOn.value = prefs.dimKeepScreenOn
        // Came back from "Display over other apps" after switching the dimmer on.
        if (pendingDim && Settings.canDrawOverlays(this)) { pendingDim = false; setDim(true) }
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
            if (!VolumeService.start(this)) {
                Toast.makeText(this, R.string.service_refused, Toast.LENGTH_LONG).show()
                prefs.serviceWanted = false
                serviceOn.value = false
                return
            }
        } else {
            prefs.overlayWanted = false
            VolumeService.stop(this)
            // The app itself is still open: keep the engine running for the slider here.
            window.decorView.postDelayed({ engine.start() }, 500)
        }
        serviceOn.value = on
        overlayOn.value = prefs.overlayWanted
    }

    /**
     * Turning the buttons on first shows a separate disclosure that needs an explicit "Agree"
     * (Google Play policy for AccessibilityService). Only after that do we open Android's settings.
     */
    private fun setKeys(on: Boolean) {
        if (on) {
            showKeysConsent.value = true
            return
        }
        prefs.keysWanted = false
        keysWanted.value = false
    }

    private fun onKeysConsent(agreed: Boolean) {
        showKeysConsent.value = false
        if (!agreed) return
        prefs.keysWanted = true
        keysWanted.value = true
        if (!isKeyServiceEnabled()) openAccessibilitySettings()
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun isKeyServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val me = android.content.ComponentName(this, app.volume100.service.VolumeKeyService::class.java)
        return enabled.split(':').any { android.content.ComponentName.unflattenFromString(it) == me }
    }

    private var pendingDim = false

    /** The dimmer lives in the foreground service, so it keeps working in other apps. */
    private fun setDim(on: Boolean) {
        if (on && !Settings.canDrawOverlays(this)) {
            pendingDim = true
            Toast.makeText(this, R.string.dim_needs_overlay, Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        val ok = VolumeService.start(this, if (on) VolumeService.ACTION_DIM_ON else VolumeService.ACTION_DIM_OFF)
        if (!ok) Toast.makeText(this, R.string.service_refused, Toast.LENGTH_LONG).show()
        if (!on && !prefs.serviceWanted) window.decorView.postDelayed({ engine.start() }, 500)
    }

    /** Advanced dimming uses the accessibility service: first the Play-required disclosure + consent. */
    private fun setDimAdvanced(on: Boolean) {
        if (on) { showDimConsent.value = true; return }
        prefs.dimAdvanced = false
        dimmer.refresh()
        refreshDimState()
    }

    private fun onDimConsent(agreed: Boolean) {
        showDimConsent.value = false
        if (!agreed) return
        prefs.dimAdvanced = true
        dimmer.refresh()
        refreshDimState()
        if (!isKeyServiceEnabled()) openAccessibilitySettings()
    }

    /** Schedule or timer changed: the service checks them (and starts if it is needed for them). */
    private fun dimTimersChanged() {
        if (prefs.dimScheduleOn || prefs.dimTimerAt > 0L || VolumeService.isRunning) {
            if (!VolumeService.start(this, VolumeService.ACTION_DIM_SCHEDULE_CHANGED)) {
                Toast.makeText(this, R.string.service_refused, Toast.LENGTH_LONG).show()
            }
        }
        refreshDimState()
    }

    private fun startDimTimer() {
        val minutes = timerMinutes.value.toIntOrNull()?.coerceIn(1, 24 * 60) ?: return
        if (timerTurnsOn.value && !Settings.canDrawOverlays(this)) { setDim(true); return } // asks for the permission
        prefs.dimTimerMinutes = minutes
        prefs.dimTimerTurnsOn = timerTurnsOn.value
        prefs.dimTimerAt = System.currentTimeMillis() + minutes * 60_000L
        dimTimersChanged()
    }

    private fun pickTime(current: Int, onPicked: (Int) -> Unit) {
        android.app.TimePickerDialog(
            this,
            { _, h, m -> onPicked(h * 60 + m); refreshDimState() },
            current / 60, current % 60,
            android.text.format.DateFormat.is24HourFormat(this),
        ).show()
    }

    private fun openExtraDim() {
        runCatching { startActivity(Intent("android.settings.REDUCE_BRIGHT_COLORS_SETTINGS")) }
            .onFailure { openAccessibilitySettings() }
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
        (application as Volume100App).uiVisible = false
        if (VolumeService.isRunning) VolumeService.start(this, VolumeService.ACTION_REFRESH_OVERLAY) // bring the bubble back
        engine.removeListener(listener)
        dimmer.removeListener(dimListener)
        window.decorView.removeCallbacks(uiTick)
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
        val clip = ClipData.newPlainText("Volume100", diagnosticsText(s)).apply {
            // Android 13+: don't show the copied text in the clipboard preview.
            description.extras = android.os.PersistableBundle().apply {
                putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        clipboard.setPrimaryClip(clip)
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
    keys: KeysUi,
    onMode: (String) -> Unit,
    dim: DimmerUi,
    sleep: SleepUi,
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StepButton("−", "−1%") { onStep(-1) }
            // No "steps": with 99 steps Material draws 99 tick marks on the track. We round instead.
            Slider(
                value = s.percent.toFloat(),
                onValueChange = { onPercent(it.roundToInt()) },
                valueRange = 0f..100f,
                modifier = Modifier.weight(1f),
            )
            StepButton("+", "+1%") { onStep(+1) }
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
        KeysCard(keys)
        SleepCard(sleep)
        DimmerCard(dim)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.mode_title), style = MaterialTheme.typography.titleSmall)
                ChoiceRow(stringResource(R.string.mode_global), stringResource(R.string.mode_global_help), s.mode == Prefs.MODE_GLOBAL) { onMode(Prefs.MODE_GLOBAL) }
                ChoiceRow(stringResource(R.string.mode_per_app), stringResource(R.string.mode_per_app_help), s.mode == Prefs.MODE_PER_APP) { onMode(Prefs.MODE_PER_APP) }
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
        SupportCard()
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

/** Everything the "hardware buttons" card needs. */
data class KeysUi(
    val wanted: Boolean,
    val serviceEnabled: Boolean,
    val step: Int,
    val onWanted: (Boolean) -> Unit,
    val onStep: (Int) -> Unit,
    val openSettings: () -> Unit,
)

@Composable
private fun KeysCard(k: KeysUi) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.keys_title), style = MaterialTheme.typography.titleSmall)
            // Prominent disclosure, required by Google Play for accessibility use outside disability apps.
            Text(stringResource(R.string.keys_disclosure), style = MaterialTheme.typography.bodySmall)
            SwitchRow(stringResource(R.string.keys_switch), stringResource(R.string.keys_switch_help), k.wanted, k.onWanted)
            if (k.wanted) {
                Text(stringResource(R.string.keys_step))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(1, 2, 5).forEach { n ->
                        val m = Modifier.weight(1f)
                        if (n == k.step) Button(onClick = { k.onStep(n) }, modifier = m) { Text("$n%", maxLines = 1) }
                        else OutlinedButton(onClick = { k.onStep(n) }, modifier = m) { Text("$n%", maxLines = 1) }
                    }
                }
                if (!k.serviceEnabled) {
                    Text(stringResource(R.string.keys_not_enabled), color = MaterialTheme.colorScheme.error)
                    Text(stringResource(R.string.keys_restricted_help), style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = k.openSettings) { Text(stringResource(R.string.keys_open_settings)) }
                } else {
                    Text(stringResource(R.string.keys_enabled), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun ChoiceRow(title: String, help: String, selected: Boolean, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(help, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun DimConsentDialog(onResult: (Boolean) -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { onResult(false) },
        title = { Text(stringResource(R.string.dim_consent_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.dim_disclosure))
            }
        },
        confirmButton = { Button(onClick = { onResult(true) }) { Text(stringResource(R.string.keys_consent_agree)) } },
        dismissButton = { OutlinedButton(onClick = { onResult(false) }) { Text(stringResource(R.string.keys_consent_decline)) } },
    )
}

@Composable
private fun KeysConsentDialog(onResult: (Boolean) -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { onResult(false) },
        title = { Text(stringResource(R.string.keys_consent_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.keys_disclosure))
            }
        },
        confirmButton = { Button(onClick = { onResult(true) }) { Text(stringResource(R.string.keys_consent_agree)) } },
        dismissButton = { OutlinedButton(onClick = { onResult(false) }) { Text(stringResource(R.string.keys_consent_decline)) } },
    )
}

/** Round button with a centred, large symbol. Tap = one step; hold = keeps stepping until released. */
@Composable
private fun StepButton(symbol: String, description: String, onClick: () -> Unit) {
    val current = androidx.compose.runtime.rememberUpdatedState(onClick)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    androidx.compose.foundation.layout.Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(52.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .semantics { contentDescription = description; role = androidx.compose.ui.semantics.Role.Button }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    current.value()
                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    val repeat = scope.launch {
                        kotlinx.coroutines.delay(400)
                        while (true) {
                            current.value()
                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            kotlinx.coroutines.delay(90)
                        }
                    }
                    tryAwaitRelease()
                    repeat.cancel()
                })
            },
    ) {
        Text(
            symbol,
            fontSize = 26.sp,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}
