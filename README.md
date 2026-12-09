# Volume100 (working name)

*English · [Nederlands](docs/LEESMIJ.md)*

Media volume from 0 to 100 % in 1 % steps on Android, fully on your phone: no internet
permission, no accounts, no tracking. Made for people whose lowest volume is too loud, who want
finer steps, or whose volume buttons are broken.

**Status:** test versions available (not yet in the Play Store). Needs Android 9 or newer. Tested
on a Motorola Edge 50 Fusion with Android 16.

**Download the newest test version:**
[Volume100-test.apk](https://github.com/JoranTibor/volume100/releases/latest/download/Volume100-test.apk)
· [all versions](https://github.com/JoranTibor/volume100/releases)
· [how to install and test](docs/en/TESTERS.md)
· [what's new](docs/en/CHANGELOG.md)

## Features

**Look**
- Uses your phone's own colours (Material You, Android 12+). Foldable sections with their status
  in the header; the slider bar matches the app.

**Volume**
- Media volume 0-100 % in 1 % steps, also below the phone's lowest step; per device you can make
  the bottom of the scale quieter still (Normal / Quieter / Quietest), e.g. for a Bluetooth speaker.
- Tap the app icon: a slider bar appears over any app. Tap the icon again (or ⚙ on the bar) for
  all settings.
- Floating button over other apps; swipe it to the screen edge to tuck it away into a thin handle, or drag it onto the ✕ to close it.
- Optional: the hardware volume buttons move the volume in 1, 2 or 5 % steps. Hold a button (or
  − / + on screen) and the volume keeps moving, faster and faster, until you let go.
- Notification with −1 % / +1 %, a quick settings tile, keeps working after a restart.
- "Per app" mode as a fallback for future Android versions.
- Each output (speaker, headphones, every Bluetooth device) remembers its own exact percentage;
  the volume card shows which output it is for.
- Optional: ringer slider (ring/vibrate) and previous / play-pause / next on the slider bar.
- Your choice: where the bar appears (top, bottom, by the button), upright at the edge after a
  volume button, vibration per step (off, soft,
  normal), close time from Android, large buttons, long press to free the handle, tap the
  percentage to mute. Works with TalkBack.
- Everything also works without the floating button: from the notification, the quick settings
  tiles and the app icon.

**Mixer per app** (optional)
- A slider per app on top of the main volume, remembered per app. An app can only be made quieter,
  never louder. Works for apps that announce their audio to Android (most music players; not YouTube).

**Screen dimmer**
- Darker than the lowest brightness, in every app, with an optional warm (less blue light) filter.
  Taps keep working.
- "Keep the screen on" as its own setting, with or without the dimmer.
- Advanced dimming (optional): also dims the status bar and notifications, up to 95 % darker.
- Schedule (for example 23:00-05:00) and a timer ("off after 78 minutes" or "on in 10 minutes").
- Moon button and dimmer slider on the slider bar.

**Sleep timer**
- Stops music, podcasts and videos after a set time. The volume fades out in 1 % steps first,
  then playback pauses and the volume goes back to where it was.
- Notification with +5 min, +15 min and Stop, and its own quick settings tile.
- Home-screen widget: shows the length before you start, − / + to change it, a countdown with the
  end time while running, and Stop.

**Privacy**
- No internet permission, no accounts, no ads, no tracking. Settings stay on the phone and are not
  backed up. CI checks every build for this ([details](docs/en/PRIVACY.md)).
- The optional accessibility service only reads the two volume buttons and draws the dimming
  layer; it cannot read the screen.

## How it works

Android only lets apps choose whole hardware steps (usually 15). Volume100 picks the hardware
step at or just above the loudness you ask for and lowers the rest with a digital gain
(`DynamicsProcessing` on the global output, `Equalizer` as fallback). Below the lowest hardware
step it keeps attenuating, so 1 % is truly quiet. The loudness curve is read from the phone itself
(`AudioManager.getStreamVolumeDb`) where possible.

The screen dimmer is a click-through overlay. Android only lets taps through overlays that are at
most 80 % opaque, so normal dimming stops there; advanced dimming is drawn by the accessibility
service, which Android trusts. The schedule and timers need no alarm permission: the app's
foreground service checks them while it runs.

More details: [design](docs/en/DESIGN.md), [guide for testers](docs/en/TESTERS.md),
[privacy](docs/en/PRIVACY.md), [what's new](docs/en/CHANGELOG.md).
Only in Dutch, for the maintainer: [test guide for the test phone](docs/TESTTOESTEL.md),
[learning git and how the app works](docs/LEREN.md), [Play Store plan](docs/PLAY-STORE.md),
[will it keep working on new Android versions](docs/ONDERZOEK-TOEKOMST.md).

## Build

```
./gradlew :core:test          # percent math, runs on any computer
./gradlew :app:assembleGithubDebug  # needs the Android SDK (Android Studio)
./gradlew :app:bundlePlayRelease    # Google Play version (no donation link)
```

## Support (optional)

Volume100 is free and stays free: no ads, ever, and no data is collected or sold. If you want to
say thanks, you can donate via [Ko-fi](https://ko-fi.com/jorantibor). This is always optional:
donating unlocks nothing, everyone gets the same app. The in-app "Donate via Ko-fi" button only
opens this page in your browser; the app itself has no internet access. The Google Play version
has no donation button (Play only allows donations through its own billing), see the `play`
build flavor.

## Credits

Built on [32steps](https://github.com/nulldio/32steps) by nulldio (MIT) and
[granular-volume / Quiet Dial](https://github.com/Rzuss/granular-volume) by Rzuss (GPL-3.0).
Ideas for the dimmer from [Red Moon](https://github.com/LibreShift/red-moon) (GPL-3.0) and
[MidnightBeam](https://github.com/MadeinTaly/midnightbeam) (MIT), for the sleep timer from
[SleepTimer](https://github.com/SimonMarquis/SleepTimer) by Simon Marquis (Apache-2.0) and
[Sleep Timer](https://github.com/Xitee1/sleep-timer) by Xitee (GPL-3.0).
Full list in [NOTICE.md](NOTICE.md).

## License

GPL-3.0-or-later, see [LICENSE](LICENSE).
