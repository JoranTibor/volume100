<!-- SPDX-License-Identifier: GPL-3.0-or-later -->
# What's new

*[Nederlandse versie](../WIJZIGINGEN.md)*

The top section is added automatically to the notes of every new test version on GitHub, below the
Dutch one. Keep both files in step.

## 12 December 2026 (widget round or as a tile)

- There are now **two sleep-timer widgets** in the widget list: **Sleep timer · round** and **Sleep
  timer · tile**. Pick the one you like.
- The **round** widget adapts to its cell (small, medium, large), so − and + are never cut off
  again. − and + are bigger to tap than they look.
- The **tile** looks like the other widgets on your home screen: it fills
  its whole cell, with your phone's corner radius. At the top it says **Sleep timer** (or the end
  time), in the middle the length or the countdown, at the bottom **−**, **▶ / ■** and **+**.
- All buttons sit inside the widget and are 44 to 48 dp.
- If your launcher gives a narrow 2x2 cell (like Microsoft Launcher, about 105 dp), you get a narrow
  tile: the middle is one big button ("75 min · ▶ Start"), with − and + below it.
- The widget now follows your phone's light or dark theme.
- **Keep the screen on** no longer depends on the dimmer; it is in the on-screen controls card and
  keeps the screen on with or without the dimmer.
- Fixed: tapping the app icon twice opens the settings again. Since 8 December an invisible layer
  under the bar caught that second tap. When the app icon opens the bar, a tap next to it closes the
  bar and still reaches the home screen.

## 10 December 2026, evening (faster when held)

- **Holding a button is faster**: the longer you hold a volume button, the faster the volume
  changes. The first steps stay calm, so you can still make small corrections. With 2 % steps you
  now go from 0 to 100 % in about 2 seconds (was over 3 s); with − / + on screen in under
  3 seconds (was over 9 s). This works for the real volume buttons, the floating bar and the app.

## 10 December 2026 (round and compact widget)

- The sleep-timer widget adapts to its size and always lines up neatly (Android 12+):
  - **2x2: round**, with a ring that empties as time passes. Tap the centre to start or stop;
    − and + are at the bottom.
  - **1x1: small circle** with the minutes. One tap starts or stops.
  - **One row high: bar** in three widths. Narrow: "78 min ▶"; normal: − 78 min + ▶; wide with title.
- Start and Stop are round buttons now (▶ / ■), so nothing gets cut off any more.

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
