<!-- SPDX-License-Identifier: GPL-3.0-or-later -->
# What's new

*[Nederlandse versie](../WIJZIGINGEN.md)*

The top section is added automatically to the notes of every new test version on GitHub, below the
Dutch one. Keep both files in step.

## 9 December 2026, evening (mixer per app and ideas from Windows Phone)

- **Mixer per app** (optional, off by default): a slider per app on top of the main volume. For
  example, turn a game down while your music stays at the same volume. An app can only be made
  quieter, never louder, and keeps its level next time.
- Works for apps that announce their audio to Android (most music players; not YouTube).
- Explanation **Two apps at the same time**: why most apps pause when another starts, and what does work.
- **Volume per device**: speaker, headphones and every Bluetooth device remember their own
  percentage. The top now shows which device the volume is for (e.g. "Media volume · JBL Flip 5").
- **Speeds up while held**: hold a volume button (or − / + on screen) and the volume moves slowly
  at first, then faster and faster. 0 to 100% now takes about 4.5 seconds instead of 9; a short
  hold stays precise.
- **App icon**: with the bar open, tapping the Volume100 icon again now opens the app itself.
  Before, that tap only closed the bar. Tapping anywhere else next to the bar closes it as before.
- **Keep the screen on** is now its own setting in the card **Controls on screen**: the screen does not switch off
  by itself, also without the dimmer.
- **Lowest volume** per device: Normal, Quieter or Quietest. 1% can then go even quieter, handy
  for a Bluetooth speaker that is still loud at its lowest step. Above the phone's lowest step
  nothing changes.
- **Ringer and media buttons in the bar** (optional, card **Bar and floating button**): a ringer
  slider with a ring/vibrate button, and previous, play/pause and next.

## 9 December 2026, afternoon (sleep-timer widget renewed)

- The **sleep-timer widget** now shows how long the timer will run before you start it ("30 min").
  Use **−** and **+** to choose the length in 5-minute steps, then **Start**.
- While it runs you see a large countdown with the end time. **−** and **+** take 5 minutes off or
  add 5; **Stop** turns it off.
- New design: two rows by default (title and status on top, controls below). You can also make it
  one row high.
- A length you type in the app is kept right away (also without Start), so the widget and the
  tile use it too.

## 9 December 2026 (bar and button your way)

New card **Bar and floating button**. Everything is a setting you can turn on or off:

- **Where the bar appears**: Top, Bottom or At button (next to the floating button, closer to
  your thumb).
- **Bar after a volume button**: Normal, or an upright bar at the right or left edge, next to
  the buttons, like Android's own. **⋯** opens the full bar.
- **Vibrate per step**: Off, Soft (a very soft tick per 1 %, Android 14+) or Normal. At 0 % and
  100 % you feel a clearer tick.
- **Close time from Android**: the bar stays open as long as you set in Android under
  Accessibility > **Time to take action** (never shorter than 8 seconds).
- **Large buttons**: − and + are 48 dp, and the handle at the edge is easier to hit (it still looks
  thin). The handle no longer clashes with the Back gesture.
- **Long press to free the handle**: useful with gesture navigation.
- **Tap the percentage to mute**; another tap brings the old volume back.
- **Show what is on**: one line at the top, for example "Floating button · Dimmer 60 % · Timer until 23:45".
- **Sleep-timer tile** in quick settings: starts with your last length or stops the timer. The app
  offers it once when you first use the sleep timer (Android 13+).
- **Sleep-timer widget** for your home screen: tap **Start** and the sleep timer runs with the
  length you chose last. Then it shows a countdown and when media stops, with **+5 min** and
  **Stop**. Tap the rest of the widget to open the app.
- TalkBack: the floating button now has actions (Open bar, To the edge, Remove).
- Version and licences have their own card **About Volume100**.

## 8 December 2026, evening (new layout)

- **New look**: the app uses your phone's colours (Android 12+). At the top a large volume card;
  below it cards that fold open and closed with one tap, with their status in the header (for
  example "On · 60% darker").
- **Bar** (app icon or floating button): all buttons in one style, volume and dimmer rows neatly
  below each other, less see-through, thicker sliders, and it stays for 8 seconds.
- Clearer headings, space between text and switches, fade-out as Off / 30 s / 1 min / 2 min, long
  explanations behind "More info", device check as a tidy list.
- The bar now also closes when the screen turns off; after unlocking, the app icon opens the bar
  again.
- Tap next to the bar and it disappears at once; that tap does not open the app underneath.
- The floating button stays visible while the bar is open; tap it to close the bar.
- Screenshot with power + volume down: the bar only appears afterwards, so it is no longer in the
  picture.
- Floating button gone completely: drag it onto the ✕ at the bottom of the screen. Turn it on again
  in the app.
- The notification no longer has a "Slider" button (it did not work from the lock screen).
- Tapping the edge handle opens the bar and the handle stays at the edge.
- The bar never appears on the lock screen, so it can never get in the way of unlocking.

## 8 December 2026 (test versions 5 and 6)

- **Sleep timer**: music, podcasts and videos stop after a set time. First the volume goes down in
  1% steps, then playback pauses and the volume goes back. In the notification: +5 min, +15 min and
  Stop.
- **Screen dimmer**: darker than the lowest brightness, with a warm filter and "keep the screen on".
  - **Advanced dimming** (optional): also the status bar and notifications, up to 95% darker.
  - **Schedule** (for example 23:00-05:00) and **timer** ("off after 78 minutes" or "on in 10
    minutes").
- **The app icon opens a bar** with volume and dimmer over any app. Tap again (or ⚙) to open all
  settings.
- **Hold a button**: with the real volume buttons and with − / + the volume keeps moving until you
  let go.
- Floating button: panel less see-through, the round button disappears while the panel is open
  (changed again in the evening version: it now stays visible).
- New test key: if you had a version from before 9 December, uninstall the app once.

## Earlier on 8 December 2026

- Volume 0-100% in 1% steps, floating button (can be swiped to the screen edge), quick settings
  tile, notification with −1% / +1%, taking over the volume buttons (1/2/5%), "per app" mode.
