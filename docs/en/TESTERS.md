<!-- SPDX-License-Identifier: GPL-3.0-or-later -->
# Testing Volume100: guide for testers

*[Nederlandse versie](../TESTERS.md)*

Thanks for helping to test! Volume100 is a small Android app that does three things:

- **Volume in 1 % steps** (instead of your phone's 15 coarse steps), also with the real volume
  buttons. Hold a button and the volume keeps moving until you let go.
- **Screen dimmer**: darker than the lowest brightness, with a warm filter, a schedule (for example
  23:00-05:00) and a timer. Optionally also over the status bar.
- **Sleep timer**: music or video stops after a set time, fading out gently first.

**Privacy:** the app has no internet access, shows no ads and does not send or store anything about
you.

Works only on **Android 9 or newer**. iPhone is not possible.

The app follows your phone's language: English, or Dutch on a Dutch phone. The names below are the
English ones.

## 1. Install (5 minutes)

Did you have an older test version from before 9 December 2026? Uninstall it once first (press and
hold the app icon > **Uninstall**). After that, new test versions simply install over the old one.

1. Open this link on your phone and download **Volume100-test.apk**:
   **https://github.com/JoranTibor/volume100/releases/latest/download/Volume100-test.apk**
   (all versions and what's new: https://github.com/JoranTibor/volume100/releases)
2. Tap the download to open it.
3. Android asks whether your browser (or Files) may install apps. Tap **Settings**, turn on
   **Allow from this source** and go back.
4. Tap **Install**. Do you get a Play Protect warning? Choose **More details** > **Install anyway**.
   That happens because the app is not in the Play Store yet.
5. Tap the **Volume100** icon. The first time, the app itself opens. Later the icon first opens a
   bar with volume and dimmer; tap the icon again (or ⚙ on the bar) for all settings.

## 2. Test

Start some music or a video (or tap **Play test tone** in the app).
The app is made of cards that you fold open and closed with one tap.

| # | Try | Does it work? |
| --- | --- | --- |
| 1 | Slowly slide the volume from 0 to 100 % | Each step a little louder, no jumps? |
| 2 | Tap − and + a few times | Each time 1 % quieter or louder? |
| 3 | Card **Controls on screen**: turn on **Run in the background**, then **Floating button** (allow "Display over other apps") | A round button with the percentage appears, also in other apps |
| 4 | Tap the round button | A slider appears at the top; it goes away when you tap next to it or on the round button, or after 8 seconds |
| 5 | Quickly swipe the round button to the side of the screen. Then drag it onto the ✕ at the bottom | A thin handle stays; tap it for the bar, pull it away from the edge to bring the button back. On the ✕ the button disappears completely (turn it on again in the app) |
| 6 | Card **Screen dimmer**: turn on **Dim the screen** and move **Darker** and **Warm filter** | The screen gets darker / more orange, and tapping still works |
| 7 | (Optional) Card **Volume buttons**: read the explanation, turn on **Fine steps with volume buttons**, choose **Agree** and turn on "Volume100" under Accessibility | The real volume buttons now move in 2 % steps (can be set to 1 or 5 %); holding keeps going until you let go |
| 8 | Go to your home screen and tap the **Volume100** icon | A bar appears at the top with volume and dimmer (☾); the app itself does not open |
| 9 | Tap the icon again, or ⚙ on the bar | Now the app opens with all settings |
| 10 | Card **Sleep timer**: music on, enter 1 minute (fade out: 30 s), **Start** | After half a minute it gets quieter, after 1 minute the music pauses. Press play: the volume is back to normal |
| 11 | Card **Screen dimmer** > **Timer**: **Off after** 1 minute, **Start** (dimmer on) | After 1 minute the dimmer turns off by itself |
| 12 | (Optional) **Advanced dimming** on, read the explanation, **Agree**, turn on "Volume100" under Accessibility | The status bar and notification shade get dark too; tapping still works |
| 13 | Press and hold the home screen > **Widgets** > **Volume100** > **Sleep timer** and place it. Tap **+** and **−** a few times, then **Start** | Before starting you see the length (e.g. "30 min"), changing by 5 minutes; after **Start** the widget counts down and shows the end time; **−** / **+** take 5 minutes off or add 5; **Stop** turns it off |
| 14 | Card **Bar and floating button**: under **Where the bar appears** choose **Bottom**, then **At button**, and tap the round button each time | The bar is at the bottom, then next to the round button |
| 15 | Same card: set **Vibrate per step** to **Soft** and slide slowly | A very soft tick at every 1 %; a clearer tick at 0 % and 100 % |
| 16 | Open the bar and tap the percentage, then tap it again | First 🔇 and silent, then the old volume back |
| 17 | Pull down quick settings, tap the pencil and drag **Sleep timer** in. Tap it | The sleep timer starts with your last length and the tile shows the end time; another tap stops it |
| 18 | (With Volume buttons on) Card **Bar and floating button** > **Bar after a volume button**: **Right edge**. Press a volume button | An upright bar next to the buttons; sliding works, **⋯** shows the full bar |
| 19 | Card **Mixer per app**: switch on **Mixer per app** (and **Run in the background**), start music in your music app | The app appears in the list with "Playing now"; its slider turns only that app down. Does it not appear? Report which app it is |
| 20 | Set the volume to e.g. 12% on the speaker, connect headphones or a Bluetooth device, set 37% there, disconnect and reconnect | The top shows the device name; each device gets its own percentage back |
| 21 | Card **Bar and floating button**: switch on **Ringer and media buttons in the bar** and open the bar | An extra row with 🔔 and a ringer slider, and ⏮ ⏯ ⏭ buttons that control your music |
| 22 | Hold **+** in the app (or a volume button, with Volume buttons on) for 3 seconds, then **−** | The volume moves slowly at first, then faster and faster; a short press is still exactly 1 step |
| 23 | Tap the **Volume100** icon (the bar appears) and tap the same icon again right away | The app opens with all settings. Tapping anywhere else next to the bar only closes the bar |
| 24 | Card **Controls on screen**: switch on **Keep the screen on** (dimmer off) and leave the phone longer than your screen timeout | The screen stays on. Switch it off again: the screen times out as usual |
| 25 | Connect your Bluetooth speaker, set the volume to 1% and pick **Quietest** under the slider | 1% gets clearly quieter; from the phone's lowest step up everything sounds as before |

Greyed out or "restricted setting" at step 7 or 12? Go to **Settings > Apps > Volume100**, tap **⋮**
at the top right and choose **Allow restricted settings**. Then it works.

## 3. Report back

Send a message to whoever gave you the link, or report it on GitHub if you have an account:
https://github.com/JoranTibor/volume100/issues/new/choose and pick **Test report**. That form asks
for exactly the items below. Note: what you post there is public. Please include:

- your phone brand and model (for example Samsung Galaxy A54);
- which steps went well and what behaved oddly, for example: `1 ok, 3 ok, 6 button got stuck`;
- if you can, the text from **Copy device check** (at the bottom of the app, in the card
  **Advanced and device check**; then paste it into your message). It only contains the phone
  model and sound values, no personal data.

## New test version

Open the same link again and install: your settings are kept.

## Uninstall

Press and hold the app icon > **Uninstall**. If you turned on the volume buttons, that goes away
with it.
