# Ontwerp: basis van de volume-app

Datum: 8 december 2026. Werknaam: **Volume100** (pakket `app.volume100`, kan nog veranderen).

## Doel

Mediavolume van 0 tot 100% in stappen van 1%, volledig lokaal (geen INTERNET-permissie, geen
opslag behalve de eigen instellingen), te bedienen op het scherm voor mensen met kapotte knoppen,
en optioneel via de fysieke knoppen.

## Licentie: GPL-3.0-or-later

We kiezen GPL-3.0 of later, omdat we zo code uit **beide** bronnen mogen hergebruiken:

- 32steps is MIT. MIT-code mag in een GPL-project, zolang de MIT-tekst en copyright blijven staan
  (staat in `LICENSES/MIT-32steps.txt` en `NOTICE.md`).
- granular-volume is GPL-3.0. Die code mag alleen in een GPL-project.

Gevolg: iedereen mag onze app gebruiken, bestuderen en aanpassen, maar afgeleide versies moeten
ook open source blijven. Dat past bij een privacy-app. granular-volume vraagt bovendien dat
aangepaste versies een eigen naam en icoon krijgen; daarom heet onze app anders.

## Credits

Elke bron staat in `NOTICE.md` (tabel: bron, maker, licentie, wat we gebruiken, in welk bestand)
en in de kop van elk bestand dat code of een specifiek idee overneemt. Afspraak: wie code kopieert
of aanpast, voegt eerst die regel toe. Vóór de eerste release komt er ook een scherm
"Open-source licenties" in de app.

## Architectuur

```
volume-app/
├── core/   pure Kotlin, geen Android: de rekenkern (getest op elke computer)
│   ├── VolumeCurve      dB per systeemstap, gemeten of geschat
│   └── PercentMapper    0..100% → (systeemstap, demping in dB)
└── app/    Android-app (Kotlin + Jetpack Compose, minSdk 28, targetSdk 36)
    ├── audio/
    │   ├── AttenuationEffect        interface voor een demper op de totale uitvoer
    │   ├── DynamicsProcessingEffect hoofdmethode (vlakke gain, geen klankkleuring)
    │   ├── EqualizerEffect          terugval als DynamicsProcessing ontbreekt
    │   ├── DeviceCurveReader        leest de echte dB-curve van het toestel
    │   └── VolumeEngine             zet systeemstap + demping, volgt externe wijzigingen
    └── ui/MainActivity              schuif 0-100, ±1%-knoppen, toestelcheck
```

Waarom twee modules: de rekenkern is het hart van de app en moet kloppen op elk toestel. Zonder
Android-code kunnen we hem snel en automatisch testen (nu 8 tests, allemaal groen).

### Hoe 1% werkt

1. Lees per systeemstap hoe hard die is in dB (`AudioManager.getStreamVolumeDb`). Geeft het toestel
   onzin, dan schatten we de curve zoals 32steps (`20·log10(stap/max)`).
2. Verdeel 1..100% gelijk over de systeemstappen. Bij 15 stappen valt elke systeemstap precies op
   een percentage (20%, 40%, ...); daartussen interpoleren we in dB, wat voor het oor gelijkmatig
   klinkt.
3. Kies de systeemstap op of net boven het doel en demp het verschil digitaal.
4. Onder de laagste systeemstap (wat een gewone telefoon niet kan) blijven we op stap 1 en dempen
   verder, standaard tot 18 dB eronder. Zo is 1% echt zacht.

Voorbeeld met 15 geschatte stappen:

| Percentage | Systeemstap | Demping | Totaal t.o.v. 100% |
| --- | --- | --- | --- |
| 1% | 1 | -15,3 dB | -38,8 dB |
| 6% | 1 | -1,8 dB | -25,3 dB |
| 7% | 2 | -5,7 dB | -23,2 dB |
| 20% | 3 | 0 dB | -14,0 dB |
| 37% | 6 | -0,7 dB | -8,7 dB |
| 100% | 15 | 0 dB | 0 dB |

### Veiligheidsregels

- **Nooit harder dan nodig tijdens een stap.** Omhoog: eerst demping, dan systeemstap. Omlaag: eerst
  systeemstap, dan demping. Zo is het geluid tussendoor nooit harder dan begin of eind.
- **Begrensde sprong.** Boven de stille zone is de demping hooguit één systeemstap. Valt het effect
  weg, dan springt het volume maximaal zoveel als één knopdruk (regel uit granular-volume).
- **Controle over het effect.** Android geeft een effect aan de nieuwste eigenaar met de hoogste
  prioriteit. Neemt een andere app (bijv. Dolby/Moto Audio of een equalizer) het over, dan toont de
  app een waarschuwing.

### Privacy

- Geen INTERNET-permissie. Het manifest verwijdert die zelfs als een bibliotheek hem toevoegt, en de
  CI-build faalt als hij toch in de APK staat.
- `allowBackup=false`: instellingen gaan niet naar een cloudback-up.
- De toestelcheck wordt alleen naar het klembord gekopieerd als jij op de knop drukt.

## Fasen (uit het bouwplan)

| Fase | Wat | Status |
| --- | --- | --- |
| 0. Basis | Projectskelet, licentie, credits, CI | Klaar in dit ontwerp, Android-build nog niet gedraaid |
| 1. Volumemotor | Rekenkern + DynamicsProcessing + toestelcheck | Code staat, testen op de Motorola |
| 2. Schermbediening | Foreground service, zwevende schuif, snelmenu-tegel, meldingsknoppen, herstart na reboot (60 s, VolumeLockr) | Gepland |
| 3. Knoppen overnemen | AccessibilityService (32steps), stapgrootte 1/2/5% | Gepland |
| 4. Onboarding en privacy | Uitleg per permissie, "beperkte instellingen" op Android 13+ | Gepland |
| 5. Testen | Meer toestellen, Bluetooth, scherm uit | Gepland |
| 6. Uitbrengen | GitHub Releases, IzzyOnDroid/F-Droid, daarna Play | Gepland |

## Bekende beperkingen van fase 1

- De motor leeft zolang het app-proces leeft. Ruimt Android de app op, dan valt de demping weg (in
  de stille zone kan het dan tot ~18 dB harder worden). Fase 2 lost dit op met een foreground service.
- Wisselen tussen speaker en koptelefoon: de curve wordt opnieuw gelezen als je de app opent. Fase 2
  luistert hier automatisch naar.
- Alleen mediavolume. Bellen en systeemgeluiden vallen buiten de demping.
- Het Android-deel is nog niet gebouwd: in deze omgeving is de Android SDK niet te downloaden. De
  rekenkern is wel gebouwd en getest. De eerste CI-run of Android Studio controleert de rest.

## Testtoestel: Motorola Edge 50 Fusion

Zie `docs/TESTTOESTEL.md`.
