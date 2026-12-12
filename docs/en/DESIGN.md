# Design: how the volume app is built

*[Nederlandse versie](../ONTWERP.md)*

Date: 8 December 2026. Working name: **Volume100** (package `app.volume100`, may still change).

## Goal

Media volume from 0 to 100 % in 1 % steps, fully local (no INTERNET permission, nothing stored
except the app's own settings), usable on screen for people with broken buttons, and optionally
with the hardware buttons.

## License: GPL-3.0-or-later

We chose GPL-3.0 or later because that lets us reuse code from **both** sources:

- 32steps is MIT. MIT code may be used in a GPL project, as long as the MIT text and copyright are
  kept (see `LICENSES/MIT-32steps.txt` and `NOTICE.md`).
- granular-volume is GPL-3.0. Its code may only be used in a GPL project.

Result: everyone may use, study and change our app, but derived versions must stay open source as
well. That fits a privacy app. granular-volume also asks that modified versions get their own name
and icon; that is why our app has a different name.

## Credits

Every source is listed in `NOTICE.md` (table: source, author, license, what we use, in which file)
and in the header of every file that takes code or a specific idea from it. Rule: whoever copies or
adapts code adds that line first. Before the first release there will also be an "Open-source
licenses" screen in the app.

## Architecture

```
volume100/
├── core/   pure Kotlin, no Android: the calculation core (tested on any computer)
│   ├── VolumeCurve      dB per system step, measured or estimated
│   ├── PercentMapper    0..100 % → (system step, attenuation in dB)
│   ├── DimFilter        dark + warm filter in one layer, below Android's touch limit
│   ├── DimSchedule      dimmer schedule, also across midnight (23:00-05:00)
│   └── SleepFade        sleep timer: fade out in 1 % steps
└── app/    Android app (Kotlin + Jetpack Compose, minSdk 28, targetSdk 36)
    ├── audio/
    │   ├── AttenuationEffect        interface for an attenuator on the total output
    │   ├── DynamicsProcessingEffect main method (flat gain, no tone colouring)
    │   ├── EqualizerEffect          fallback when DynamicsProcessing is missing
    │   ├── DeviceCurveReader        reads the phone's real dB curve
    │   ├── VolumeEngine             sets system step + attenuation, follows outside changes and output
    │   └── TestTone                 constant test tone
    ├── service/
    │   ├── VolumeService            keeps everything running, notification with buttons, dimmer schedule and timer
    │   ├── SleepTimer               sleep timer: fade out, pause key, volume back; own notification
    │   ├── VolumeKeyService         accessibility service: volume buttons + advanced dimming
    │   ├── VolumeTileService        quick settings tile
    │   ├── SleepTileService         sleep-timer tile (start with last length / stop)
    │   └── BootReceiver             restarts after a reboot or update
    ├── widget/SleepWidget           sleep-timer widgets "round" (SleepWidgetRound: circle 1x1, ring 2x2 small/medium/large via setViewLayoutWidth) and "tile" (tile 2x2 narrow/wide, bar narrow/normal/wide; tiles and bars use the phone's corner radius, 44-48 dp buttons, light and dark theme); Chronometer countdown, ring/bar redrawn every 30 s while running
    ├── overlay/FloatingControl      floating button + bar (volume, dimmer, ⚙) over other apps
    ├── overlay/VerticalSlider       upright slider for the bar next to the volume buttons
    ├── overlay/ScreenDimmer         dimming layer: normal overlay (max 80 %) or via accessibility (95 %)
    ├── settings/Prefs               the only stored data: the app's own settings
    ├── settings/StepHaptics         vibration per 1 % step (off / soft / normal)
    ├── ui/QuickLaunchActivity       app icon: shows the bar, a 2nd tap opens the settings
    ├── ui/MainActivity              settings: volume card, controls, buttons, device check
    ├── ui/DimmerCard, SleepCard     cards for the screen dimmer and the sleep timer
    ├── ui/BarOptionsCard            settings for the bar and the floating button
    ├── ui/Style                     the phone's colours (Material You) and foldable cards
    └── ui/SupportCard               Ko-fi card (github version only; empty in the play version)
```

Why two modules: the calculation core is the heart of the app and must be right on every phone.
Without Android code we can test it quickly and automatically (23 tests now, including the real
Motorola measurement, all green).

### How 1 % works

1. Read how loud each system step is in dB (`AudioManager.getStreamVolumeDb`). If the phone returns
   nonsense, we estimate the curve like 32steps does (`20·log10(step/max)`).
2. Spread 1..100 % evenly over the system steps. With 15 steps every system step lands exactly on a
   percentage (20 %, 40 %, ...); in between we interpolate in dB, which sounds even to the ear.
3. Pick the system step at or just above the target and attenuate the difference digitally.
4. Below the lowest system step (which a normal phone cannot do) we stay on step 1 and keep
   attenuating, by default by exactly one step size (the gap between step 1 and 2). That way every
   1 % is the same size everywhere, also at the bottom. A deeper "extra quiet" zone could become a
   setting later.

Measured on the Motorola Edge 50 Fusion (15 steps, just over 58 dB range, each 1 % is 0.45-0.9 dB):

| Percentage | System step | Attenuation | Total vs. 100 % |
| --- | --- | --- | --- |
| 1 % | 1 | -4.9 dB | -62.9 dB |
| 6 % | 1 | -0.6 dB | -58.6 dB |
| 7 % | 2 | -5.5 dB | -57.7 dB |
| 20 % | 3 | 0 dB | -46.3 dB |
| 37 % | 6 | -1.9 dB | -34.6 dB |
| 50 % | 8 | -1.9 dB | -27.4 dB |
| 100 % | 15 | 0 dB | 0 dB |

### Safety rules

- **Never louder than needed during a step.** Up: attenuation first, then the system step. Down:
  system step first, then attenuation. So the sound in between is never louder than at the start or
  the end.
- **Limited jump.** Above the quiet zone the attenuation is at most one system step. If the effect
  drops out, the volume jumps by at most one button press (rule from granular-volume).
- **Control over the effect.** Android gives an effect to the newest owner with the highest
  priority. If another app (for example Dolby/Moto Audio or an equalizer) takes it over, the app
  shows a warning.

### Controls: platform rules (research 8 Dec 2026)

Each point is a setting in the card **Bar and floating button**; the default is in brackets.

- **Close time** (on): the bar follows `AccessibilityManager.getRecommendedTimeoutMillis`, so
  Android's "Time to take action" setting, with 8 s as the minimum.
- **Touch sizes** (on): − and + are 48 dp (Android minimum). The handle is 48 dp wide to touch but
  draws only 14 dp; `systemGestureExclusionRects` stops the Back gesture from taking it over.
  Option: free the handle only with a long press.
- **Vibration** (soft): `SEGMENT_FREQUENT_TICK` on Android 14+ (meant by Google for "individual
  percentages"), else `CLOCK_TICK`; `CONFIRM` at 0 % and 100 %.
- **Position** (top): top, bottom (96 dp above the bottom edge, clear of the home swipe) or next to
  the bubble. After a volume button it can also be an upright bar at the right or left edge (like
  Android 16), with its own `VerticalSlider` and a Back-gesture exclusion on the slider.
- **Mute**: tap the percentage, like the speaker icon in Android 15/16.
- **Tiles**: at most two (Volume and Sleep timer), as Google advises; the sleep-timer tile is only
  offered once someone uses the sleep timer (`requestAddTileService`, once).
- **TalkBack**: the bubble has accessibility actions, because dragging must never be the only way.
- **Without a floating window**: banks and Android settings hide floating windows, and Android Go
  does not allow them. So everything also works from the notification, tiles, widget and app icon.
- **No Live Update**: the notification does not ask to be promoted to a "Live Update"; Google does
  not allow that for quick access to app features.

### Privacy

- No INTERNET permission. The manifest even removes it if a library adds it, and the CI build fails
  if it still ends up in the APK. See [PRIVACY.md](PRIVACY.md).
- `allowBackup=false`: settings do not go into a cloud backup.
- The device check is only copied to the clipboard when you press the button.

### Donations (always optional)

- Never ads, never selling data. Donating via Ko-fi (ko-fi.com/jorantibor) is optional and unlocks
  nothing: everyone gets the same app.
- The button opens Ko-fi in the user's browser. The app itself gets no internet access.
- There are two versions ("build flavors") that only differ in this:
  - **github**: for GitHub, F-Droid and test builds. Has the donation card (`app/src/github`).
  - **play**: for the Google Play Store. Has **no** donation link (`app/src/play`), because Google
    Play only allows donations through Google's own billing or to recognised charities. The CI
    checks on every build that the Play version does not contain "ko-fi".
- To build for the Play Store: `./gradlew :app:bundlePlayRelease`.

## Phases (from the build plan)

| Phase | What | Status |
| --- | --- | --- |
| 0. Base | Project skeleton, license, credits, CI with privacy checks | Done; GitHub Actions builds and checks every push |
| 1. Volume engine | Calculation core + DynamicsProcessing + device check | Works on the Motorola (8 Dec), tuned to the measured curve |
| 2. On-screen control | Foreground service, floating button with slider, quick settings tile, notification buttons, restart after reboot (60 s, VolumeLockr) and after update, automatically following headphones/Bluetooth | Built 8 Dec, tested on the Motorola |
| 3. Button takeover | AccessibilityService (32steps), step size 1/2/5 %, hold = keep going, faster and faster (HoldRepeat) | Built 8 Dec |
| 3b. Dimmer | Screen dimmer, warm filter, advanced dimming, schedule, timer | Built and tested 8 Dec |
| 3c. Sleep timer | Fade out, pause, volume back, +5/+15/Stop | Built 8 Dec |
| 4. Onboarding and privacy | Explanation per permission, "restricted settings" on Android 13+ | Planned |
| 5. Testing | More phones, Bluetooth, screen off | Planned |
| 6. Release | GitHub Releases (test versions since 8 Dec), IzzyOnDroid/F-Droid, then Play | In progress |

## Known limitations

- Without "Run in the background" the engine only lives while the app is open. With the service on
  it keeps running. When you turn it off the volume never jumps up (except in the quiet zone below
  step 1).
- Media volume only. Calls and system sounds are not attenuated.
- The normal dimmer stops at 80 % and leaves the status bar alone (Android rule for overlays from
  other apps). Advanced dimming goes further, but needs the accessibility service.
- An app cannot keep its floating button out of screenshots (FLAG_SECURE turns it into a black
  block). Swipe the button to the edge for a clean screenshot.
- Schedule and timers run without the alarm permission: they are checked while the service runs
  (every 30 s and when the screen turns on). With the screen off a switch moment may come a little
  later.
- Android builds only run in GitHub Actions (the cloud environment cannot load the Android SDK).

## Test phone: Motorola Edge 50 Fusion

See `docs/TESTTOESTEL.md` (Dutch).
