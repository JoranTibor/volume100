# Credits and notices

Volume100 (working name) is free software under the GNU General Public License v3.0 or later
(see `LICENSE`). It is built on the work of other open-source authors. We credit every source we
learn from or take code from, here and in the header of each file that uses it.

**Rule for contributors:** when you copy or adapt code, or take over a specific idea, add the
source to the table below and put a credit line in the file header (project, author, license,
link, original file). Keep the original copyright and license notices.

## Code and ideas we use

| Source | Author | License | What we use | Where |
| --- | --- | --- | --- | --- |
| [32steps](https://github.com/nulldio/32steps) | nulldio ("32steps") | MIT | Overlay window setup (application overlay, not focusable, SeekBar with haptic ticks, auto-hide); quick settings tile structure; Equalizer fallback (same level on every band, clamped); engine structure with system index + effect gain; ContentObserver on `Settings.System` to follow outside volume changes; maximum effect priority; synthetic `20·log10(i/max)` curve; idea of "hardware step at or above + negative gain" | `app/.../audio/EqualizerEffect.kt`, `app/.../audio/VolumeEngine.kt`, `app/.../audio/DynamicsProcessingEffect.kt`, `app/.../overlay/FloatingControl.kt`, `app/.../service/VolumeKeyService.kt`, `app/.../service/VolumeService.kt`, `app/.../service/VolumeTileService.kt`, `core/.../VolumeCurve.kt`, `core/.../PercentMapper.kt` |
| [granular-volume / Quiet Dial](https://github.com/Rzuss/granular-volume) | Rzuss (Granular Volume) | GPL-3.0 (version 3 only) | Effect strategy interface with control tracking; DynamicsProcessing as a pure gain block on the global session; reading the real curve with `AudioManager.getStreamVolumeDb`; quiet zone below the lowest hardware step; safety rule that the digital gain never exceeds one hardware gap (and stopping never makes it louder); foreground service of type specialUse; boot/update receiver that only restarts when the user had it on and never crashes on a refused start | `app/.../audio/AttenuationEffect.kt`, `app/.../audio/DynamicsProcessingEffect.kt`, `app/.../audio/DeviceCurveReader.kt`, `app/.../service/VolumeService.kt`, `app/.../service/BootReceiver.kt`, `core/.../VolumeCurve.kt`, `core/.../PercentMapper.kt` |
| [VolumeLockr](https://github.com/xunnv/VolumeLockr) | xunnv | GPL-3.0 | Idea: start the engine about 60 s after boot because the audio system is still starting | `app/.../service/VolumeService.kt` |
| [DhwaniControl](https://f-droid.org/packages/io.github.rajnishkmehta.dhwanicontrol/) | rajnishkmehta | Apache-2.0 | Idea: quick settings tile and floating button for broken buttons (edge swipe still planned) | `app/.../service/VolumeTileService.kt`, `app/.../overlay/FloatingControl.kt` |
| [Red Moon](https://github.com/LibreShift/red-moon) | LibreShift contributors (based on Shades, MIT) | GPL-3.0-or-later | Idea: dim below the lowest brightness with a see-through overlay, with an optional warm (red) filter. No code copied | `core/.../DimFilter.kt`, `app/.../overlay/ScreenDimmer.kt` |
| [MidnightBeam](https://github.com/MadeinTaly/midnightbeam) | MadeinTaly | MIT | Idea: click-through dimming overlay with live strength and colour temperature, and an optional accessibility overlay to dim above the status bar. No code copied | `app/.../overlay/ScreenDimmer.kt` |
| [SleepTimer](https://github.com/SimonMarquis/SleepTimer) | Simon Marquis | Apache-2.0 | Approach of the sleep timer: lower the media volume step by step, send a "pause" media key, put the volume back; extend/cancel from the notification; a quick settings tile for the timer. No code copied | `core/.../SleepFade.kt`, `app/.../service/SleepTimer.kt`, `app/.../service/SleepTileService.kt` |
| [Sleep Timer](https://github.com/Xitee1/sleep-timer) | Xitee | GPL-3.0-or-later | Idea: adjustable fade-out length, showing the exact end time, a widget that starts the timer with one tap, and a tile that starts with the last length used. No code copied | `app/.../service/SleepTimer.kt`, `app/.../widget/SleepWidget.kt`, `app/.../service/SleepTileService.kt` |

Both granular-volume and this project are GPL version 3, so its code may be reused here.
granular-volume says "GPL v3.0" without "or any later version", so the three files that adapt its
code (`AttenuationEffect.kt`, `DynamicsProcessingEffect.kt`, `BootReceiver.kt`) are marked
`GPL-3.0-only`. The rest of our own code stays `GPL-3.0-or-later`. In practice the app as a whole
is distributed under GPL version 3. Files that only take an idea (not code) keep
`GPL-3.0-or-later`, because ideas are not covered by copyright.

32steps is MIT, which is compatible with the GPL; its license text is kept in
`LICENSES/MIT-32steps.txt` as the MIT license requires. The other sources whose ideas we credit
(VolumeLockr, DhwaniControl, Red Moon, MidnightBeam, SleepTimer, Sleep Timer) are credited as a
courtesy: no code was copied from them.

The screen dimmer and sleep timer are our own design. Features were compared with dimmer and sleep-timer apps in the Play Store,
but no name, text, artwork or code from closed-source apps is used.

This app uses its own name and icon, not the names "Quiet Dial", "Granular Volume" or "32steps" or
their artwork, so nobody mistakes it for those apps. The same goes for the dimmer and sleep-timer
apps we compared with.

## Libraries

AndroidX and Jetpack Compose (Apache-2.0), Kotlin standard library and kotlinx (Apache-2.0),
JSpecify annotations (Apache-2.0), Guava `listenablefuture` (Apache-2.0). CI only allows libraries
from these publishers (`.github/privacy/allowed-dependency-groups.txt`). All are compatible with the
GPL version 3.
Before the first release, an in-app "Open-source licenses" screen will list these and the
sources above.

---

## MIT license of 32steps

```
MIT License

Copyright (c) 2026 32steps

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```
