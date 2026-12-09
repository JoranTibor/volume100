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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
    /** Mixer levels shown in the list (stored ones, plus any moved during this visit). */
    private val appLevels = androidx.compose.runtime.mutableStateMapOf<String, Int>()
    private val appLabels = HashMap<String, String>()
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
        if (ok && action == VolumeService.ACTION_SLEEP_START) offerSleepTile()
    }

    /**
     * The first time you start the sleep timer, Android 13+ may ask once whether to add its tile to
     * quick settings (Google: offer a tile in context, not at first start). Never asked again.
     */
    private fun offerSleepTile() {
        if (prefs.sleepTileOffered || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        prefs.sleepTileOffered = true
        runCatching {
            getSystemService(android.app.StatusBarManager::class.java)?.requestAddTileService(
                android.content.ComponentName(this, app.volume100.service.SleepTileService::class.java),
                getString(R.string.sleep_title),
                android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_tile_sleep),
                mainExecutor,
            ) { }
        }
    }

    /**
     * The app's name as shown on the phone ("Spotify"), or its package name when Android does not let
     * us see the app. Visibility comes from the <queries> entry for launcher apps in the manifest.
     */
    private fun appLabel(packageName: String): String = appLabels.getOrPut(packageName) {
        try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
        } catch (e: android.content.pm.PackageManager.NameNotFoundException) {
            packageName
        }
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
            Volume100Theme {
                Surface(Modifier.fillMaxSize()) {
                    if (showKeysConsent.value) KeysConsentDialog(::onKeysConsent)
                    if (showDimConsent.value) DimConsentDialog(::onDimConsent)
                    state.value?.let { s ->
                        VolumeScreen(
                            s,
                            onPercent = engine::setPercent,
                            onStep = engine::step,
                            onQuietExtra = engine::setQuietExtra,
                            onCopy = { copyDiagnostics(s) },
                            tonePlaying = tonePlaying.value,
                            onToggleTone = ::toggleTone,
                            serviceOn = serviceOn.value,
                            onService = ::setService,
                            overlayOn = overlayOn.value,
                            onOverlay = ::setOverlay,
                            keepOn = dimKeepOn.value,
                            onKeepOn = ::setKeepOn,
                            keys = KeysUi(
                                wanted = keysWanted.value,
                                serviceEnabled = keysEnabled.value,
                                step = keyStep.value,
                                onWanted = ::setKeys,
                                onStep = { prefs.keyStep = it; keyStep.value = it },
                                openSettings = ::openAccessibilitySettings,
                            ),
                            onMode = engine::setMode,
                            mixer = MixerUi(
                                on = s.mixerOn,
                                serviceOn = serviceOn.value,
                                apps = (s.activeApps + appLevels.keys).distinct().map { pkg ->
                                    MixerApp(pkg, appLabel(pkg), appLevels[pkg] ?: prefs.appLevel(pkg), playing = pkg in s.activeApps)
                                },
                                onSwitch = engine::setMixer,
                                onLevel = { pkg, level -> appLevels[pkg] = level; engine.setAppLevel(pkg, level) },
                            ),
                            dim = DimmerUi(
                                on = dimOn.value,
                                level = dimLevel.value,
                                maxLevel = dimMax.value,
                                warm = warmLevel.value,
                                onSwitch = ::setDim,
                                onLevel = { prefs.dimLevel = it; dimLevel.value = it; dimmer.refresh() },
                                onWarm = { prefs.warmLevel = it; warmLevel.value = it; dimmer.refresh() },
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
                            prefs = prefs,
                            sleep = SleepUi(
                                endsAt = sleepAt.value,
                                minutes = sleepMinutes.value,
                                fadeSeconds = sleepFade.value,
                                onMinutes = {
                                    sleepMinutes.value = it
                                    // Keep a typed length right away (the widget and tile use it too).
                                    it.toIntOrNull()?.takeIf { m -> m > 0 }?.let { m -> prefs.sleepMinutes = m.coerceAtMost(24 * 60) }
                                },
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
        appLevels.clear()
        prefs.mixerApps().forEach { appLevels[it] = prefs.appLevel(it) }
        window.decorView.removeCallbacks(uiTick)
        uiTick.run()
        dimLevel.value = prefs.dimLevel
        warmLevel.value = prefs.warmLevel
        dimKeepOn.value = prefs.keepScreenOn
        // Keep the screen on lives in the service; start it if it is not running (e.g. after a reboot).
        if (prefs.keepScreenOn && !VolumeService.isRunning && Settings.canDrawOverlays(this)) {
            VolumeService.start(this, VolumeService.ACTION_KEEP_AWAKE)
        }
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

    /** Screen stays on while this is on, with or without the dimmer (JT's request, 9 Dec 2026). */
    private fun setKeepOn(on: Boolean) {
        prefs.keepScreenOn = on
        dimKeepOn.value = on
        if (on && !Settings.canDrawOverlays(this)) {
            Toast.makeText(this, R.string.overlay_permission_needed, Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return // refreshControls() starts it when we come back
        }
        if (on || VolumeService.isRunning) VolumeService.start(this, VolumeService.ACTION_KEEP_AWAKE)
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
        app.volume100.widget.SleepWidget.update(this) // timer length may have changed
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
    onQuietExtra: (Int) -> Unit,
    onCopy: () -> Unit,
    tonePlaying: Boolean,
    onToggleTone: () -> Unit,
    serviceOn: Boolean,
    onService: (Boolean) -> Unit,
    overlayOn: Boolean,
    onOverlay: (Boolean) -> Unit,
    keepOn: Boolean,
    onKeepOn: (Boolean) -> Unit,
    keys: KeysUi,
    onMode: (String) -> Unit,
    mixer: MixerUi,
    dim: DimmerUi,
    sleep: SleepUi,
    prefs: Prefs,
) {
    var statusLineOn by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(prefs.showStatusLine) }
    Column(
        Modifier
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Volume100",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp),
        )
        // Hero: the volume itself.
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
            colors = androidx.compose.material3.CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // Which output this volume belongs to: each one remembers its own percentage.
                Text(stringResource(R.string.media_volume) + " · " + outputLabel(s.curve), style = MaterialTheme.typography.titleSmall)
                Text("${s.percent}%", fontSize = 72.sp, style = MaterialTheme.typography.displayLarge)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StepButton("−", "−1%") { onStep(-1) }
                    // No "steps": with 99 steps Material draws 99 tick marks on the track. We round instead.
                    CleanSlider(
                        value = s.percent.toFloat(),
                        onValueChange = { onPercent(it.roundToInt()) },
                        valueRange = 0f..100f,
                        modifier = Modifier.weight(1f),
                    )
                    StepButton("+", "+1%") { onStep(+1) }
                }
                // How quiet 1% is on this output (Bluetooth speakers are often loud at their lowest step).
                Text(
                    stringResource(R.string.quiet_title, outputLabel(s.curve)),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Choices(
                    listOf("0" to R.string.quiet_normal, "12" to R.string.quiet_quieter, "24" to R.string.quiet_quietest),
                    s.quietExtraDb.toString(),
                ) { onQuietExtra(it.toInt()) }
                if (statusLineOn) StatusLine(overlayOn, dim, sleep, keys)
                androidx.compose.material3.FilledTonalButton(
                    onClick = onToggleTone,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp),
                ) {
                    Text((if (tonePlaying) "■  " else "♪  ") + stringResource(if (tonePlaying) R.string.tone_stop else R.string.tone_start))
                }
                if (s.effectName != null && !s.effectHasControl) {
                    Text(stringResource(R.string.effect_lost), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        SectionCard(
            symbol = "⊕",
            title = stringResource(R.string.controls_title),
            status = if (serviceOn) stringResource(R.string.status_on) else stringResource(R.string.status_off),
            active = serviceOn,
        ) {
            SettingSwitch(stringResource(R.string.service_switch), stringResource(R.string.service_switch_help), serviceOn, onService)
            HorizontalDivider()
            SettingSwitch(stringResource(R.string.overlay_switch), stringResource(R.string.overlay_switch_help), overlayOn, onOverlay)
            // Android Go phones do not allow floating windows at all: explain instead of a dead switch.
            val lowRam = androidx.compose.ui.platform.LocalContext.current
                .getSystemService(android.app.ActivityManager::class.java)?.isLowRamDevice == true
            if (lowRam) Text(stringResource(R.string.overlay_low_ram), color = MaterialTheme.colorScheme.error)
            HorizontalDivider()
            SettingSwitch(stringResource(R.string.dim_keep_on), stringResource(R.string.dim_keep_on_help), keepOn, onKeepOn)
            HorizontalDivider()
            HelpText(stringResource(R.string.tile_help))
        }
        BarOptionsCard(prefs) { statusLineOn = it }
        MixerCard(mixer)
        SleepCard(sleep)
        DimmerCard(dim)
        KeysCard(keys)
        SectionCard(symbol = "⋯", title = stringResource(R.string.advanced_title), startExpanded = false) {
            FieldLabel(stringResource(R.string.mode_title))
            ChoiceRow(stringResource(R.string.mode_global), stringResource(R.string.mode_global_help), s.mode == Prefs.MODE_GLOBAL) { onMode(Prefs.MODE_GLOBAL) }
            ChoiceRow(stringResource(R.string.mode_per_app), stringResource(R.string.mode_per_app_help), s.mode == Prefs.MODE_PER_APP) { onMode(Prefs.MODE_PER_APP) }
            HorizontalDivider()
            FieldLabel(stringResource(R.string.diagnostics))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                KeyValue("Phone", "${deviceName()} · Android ${Build.VERSION.RELEASE}")
                KeyValue("Output", DeviceCurveReader.typeName(s.curve.deviceType))
                KeyValue("Steps", "${s.curve.curve.maxIndex} · curve ${if (s.curve.fromDevice) "measured" else "estimated"}")
                KeyValue("Effect", "${s.effectName ?: "-"} · control ${if (s.effectHasControl) "yes" else "no"}")
                KeyValue("Now", "step ${s.target.systemIndex} · ${"%+.1f".format(s.target.gainDb)} dB")
            }
            OutlinedButton(onClick = onCopy) { Text(stringResource(R.string.copy_diagnostics)) }
        }
        SupportCard()
        // Version, licences and privacy in their own "About" card at the bottom (Android settings guidance).
        val context = androidx.compose.ui.platform.LocalContext.current
        SectionCard(symbol = "ⓘ", title = stringResource(R.string.about_title), startExpanded = false) {
            HelpText(stringResource(R.string.privacy_note))
            HelpText("Volume100 ${app.volume100.BuildConfigInfo.versionName(context)}")
            OutlinedButton(onClick = {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/JoranTibor/volume100/blob/main/NOTICE.md"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }) { Text(stringResource(R.string.about_licences)) }
        }
    }
}

/** "JBL Flip 5" when Android names the output, otherwise its kind ("Headphones"). */
@Composable
private fun outputLabel(c: DeviceCurveReader.Result): String {
    if (c.deviceName.isNotEmpty()) return c.deviceName
    return stringResource(
        when (c.deviceType) {
            android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> R.string.output_speaker
            android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET, android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> R.string.output_headphones
            android.media.AudioDeviceInfo.TYPE_USB_HEADSET, android.media.AudioDeviceInfo.TYPE_USB_DEVICE -> R.string.output_usb
            android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, android.media.AudioDeviceInfo.TYPE_BLE_HEADSET,
            android.media.AudioDeviceInfo.TYPE_BLE_SPEAKER -> R.string.output_bluetooth
            else -> R.string.output_other
        },
    )
}

/** "Motorola motorola edge 50 fusion" -> "motorola edge 50 fusion": no doubled brand name. */
private fun deviceName(): String =
    if (Build.MODEL.startsWith(Build.MANUFACTURER, ignoreCase = true)) Build.MODEL else "${Build.MANUFACTURER} ${Build.MODEL}"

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
    SectionCard(
        symbol = "±",
        title = stringResource(R.string.keys_title),
        status = if (k.wanted && k.serviceEnabled) stringResource(R.string.keys_status_on, k.step) else null,
        active = k.wanted && k.serviceEnabled,
        startExpanded = k.wanted,
    ) {
        // Prominent disclosure, required by Google Play for accessibility use outside disability apps:
        // always visible until the user has switched the feature on; after that it folds away.
        if (k.wanted && k.serviceEnabled) MoreInfo(stringResource(R.string.keys_disclosure))
        else HelpText(stringResource(R.string.keys_disclosure))
        SettingSwitch(stringResource(R.string.keys_switch), stringResource(R.string.keys_switch_help), k.wanted, k.onWanted)
        if (k.wanted) {
            FieldLabel(stringResource(R.string.keys_step))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(1, 2, 5).forEach { n ->
                    androidx.compose.material3.FilterChip(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                        selected = n == k.step,
                        onClick = { k.onStep(n) },
                        label = { Text("$n%", maxLines = 1, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (!k.serviceEnabled) {
                Text(stringResource(R.string.keys_not_enabled), color = MaterialTheme.colorScheme.error)
                HelpText(stringResource(R.string.keys_restricted_help))
                OutlinedButton(onClick = k.openSettings) { Text(stringResource(R.string.keys_open_settings)) }
            } else {
                HelpText(stringResource(R.string.keys_enabled))
            }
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
    val view = androidx.compose.ui.platform.LocalView.current
    val stepPrefs = androidx.compose.runtime.remember { Prefs(view.context) }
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
                    app.volume100.settings.StepHaptics.step(view, stepPrefs, 50) // same Off / Soft / Normal choice as the bar
                    val repeat = scope.launch {
                        kotlinx.coroutines.delay(app.volume100.core.HoldRepeat.FIRST_DELAY_MS)
                        var count = 0
                        while (true) {
                            current.value()
                            app.volume100.settings.StepHaptics.step(view, stepPrefs, 50) // same Off / Soft / Normal choice as the bar
                            kotlinx.coroutines.delay(app.volume100.core.HoldRepeat.delayMs(count++)) // faster the longer you hold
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

/** "Bubble · Dimmer 40% · Timer until 23:45 · Buttons 2%": what is on right now, under the volume. */
@Composable
private fun StatusLine(overlayOn: Boolean, dim: DimmerUi, sleep: SleepUi, keys: KeysUi) {
    val parts = buildList {
        if (overlayOn) add(stringResource(R.string.status_bubble))
        if (dim.on) add(stringResource(R.string.status_dimmer, dim.level.coerceAtMost(dim.maxLevel)))
        if (sleep.endsAt > 0L) add(stringResource(R.string.status_sleep, sleep.clock(sleep.endsAt)))
        if (keys.wanted && keys.serviceEnabled) add(stringResource(R.string.status_keys, keys.step))
    }
    if (parts.isNotEmpty()) {
        Text(parts.joinToString("  ·  "), style = MaterialTheme.typography.bodyMedium)
    }
}
