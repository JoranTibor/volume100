# Volume100 (working name)

Media volume from 0 to 100 % in 1 % steps on Android, fully on your phone: no internet
permission, no accounts, no tracking. Made for people whose lowest volume is too loud, who want
finer steps, or whose volume buttons are broken.

**Status:** phase 1 of 6 (volume engine + device check). Not yet released.

## How it works

Android only lets apps choose whole hardware steps (usually 15). Volume100 picks the hardware
step at or just above the loudness you ask for and lowers the rest with a digital gain
(`DynamicsProcessing` on the global output, `Equalizer` as fallback). Below the lowest hardware
step it keeps attenuating, so 1 % is truly quiet. The loudness curve is read from the phone itself
(`AudioManager.getStreamVolumeDb`) where possible.

Details (Dutch): [design](docs/ONTWERP.md), [testing guide](docs/TESTTOESTEL.md), [learn how it works](docs/LEREN.md).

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
Full list in [NOTICE.md](NOTICE.md).

## License

GPL-3.0-or-later, see [LICENSE](LICENSE).
