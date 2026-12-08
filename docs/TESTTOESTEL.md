# Testtoestel: Motorola Edge 50 Fusion

| | |
| --- | --- |
| Uitgebracht met | Android 14 |
| Nu | Android 16 (stabiele update van Motorola sinds september 2025) |
| Mediastappen | Nog niet gemeten. Motorola gebruikt meestal de Android-standaard van 15; de toestelcheck in de app geeft het echte getal en de dB-curve. |
| Audio-extra's | Dolby Atmos / Moto Audio kan zelf een effect op de uitvoer zetten en zo ons effect overnemen. Let op de waarschuwing "Een andere app heeft het geluidseffect overgenomen". |

Bronnen: [tuttoandroid: Android 16 voor Edge 50 Fusion](https://www.tuttoandroid.net/news/2025/09/17/motorola-edge-60-pro-50-fusion-aggiornamento-android-16-novita-1118012/),
[Android Update Tracker](https://www.androidupdatetracker.com/p/motorola-edge-50-fusion).

## Testlijst fase 1

1. Installeer de debug-APK (uit GitHub Actions of Android Studio).
2. Open de app, druk op **Toestelcheck kopiëren** en plak de tekst in het project. Dan weten we het
   echte aantal stappen, of de curve gemeten is, en welk effect werkt.
3. Speel muziek af (Spotify/YouTube) via de **speaker**:
   - Ga met +1% van 0 naar 100%. Wordt het elke stap iets harder, zonder tikken of plotselinge sprongen?
   - Is 1% zachter dan de zachtste stand van de gewone volumeknoppen?
4. Herhaal met een **bedrade koptelefoon** en met **Bluetooth**. Open de app opnieuw na het wisselen.
5. Druk op de gewone volumeknoppen: volgt de app het nieuwe percentage?
6. Zet Dolby Atmos / Moto Audio aan en uit: blijft "Control: true" staan?

Noteer per test: werkt / werkt niet / opmerking.
