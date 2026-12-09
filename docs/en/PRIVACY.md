# Privacy guard

*[Nederlandse versie](../PRIVACY.md)*

Volume100 promises: no internet, nothing sent anywhere, only its own settings on the phone.
GitHub (the CI) checks this promise automatically on **every build**. If anything is added that was
not agreed, the build turns red and no APK is made.

## What the CI checks

| Check | List of what is allowed | What it stops |
|---|---|---|
| Permissions in the APK | [`.github/privacy/allowed-permissions.txt`](../../.github/privacy/allowed-permissions.txt) | internet, contacts, location, microphone... even when a library asks for it |
| Components other apps can start | [`.github/privacy/allowed-exported.txt`](../../.github/privacy/allowed-exported.txt) | a new "door" into the app that other apps can walk through |
| Accessibility service | in [the check script](../../.github/scripts/check_apk_privacy.py) | reading screen text, performing gestures, screenshots: only filtering keys is allowed |
| Libraries | [`.github/privacy/allowed-dependency-groups.txt`](../../.github/privacy/allowed-dependency-groups.txt) | analytics, advertising, third-party crash reporters |
| Google's emoji font | in the check script | the app asks nothing of Google Play services |
| Gradle and GitHub Actions | fixed versions (SHA, checksum) | build tools being swapped without anyone noticing |

**Adding a line to one of those lists is a privacy decision.** It only happens after discussing it
with the maintainer (JT), and the reason is written next to it.

## What is stored on the phone

Only the app's own settings (volume %, on/off switches, position of the floating button, step
size, dimmer and timer settings). With the **Mixer per app** also the package name (e.g.
`com.spotify.music`) of each app whose slider you move, with its level; slide back to 100% and it is
gone. Which apps are playing comes from the announcement those apps send to Android themselves; that
is not stored. Per audio output the last percentage is remembered, with the name Android gives that
output (e.g. "JBL Flip 5"); at most 20 devices. Not in a cloud backup and not copied to a new phone
([`data_extraction_rules.xml`](../../app/src/main/res/xml/data_extraction_rules.xml)).

## Keys (signing)

- **Test key**: signs the test versions (debug). It only exists on JT's computer and as a GitHub
  secret (`TEST_KEYSTORE_BASE64`, `TEST_KEYSTORE_PASSWORD`), never in the repo. Until 8 December
  2026 a public test key was in the repo (`app/debug.keystore`, password `android`); it is still in
  the old history, but no version that was handed out uses it any more, so nothing can be faked
  with it.
- **Upload key** (Play Store): comes after the Play verification, also only with JT and as a GitHub
  secret.
