# Ontwerp: basis van de volume-app

*[English version](en/DESIGN.md)*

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
volume100/
├── core/   pure Kotlin, geen Android: de rekenkern (getest op elke computer)
│   ├── VolumeCurve      dB per systeemstap, gemeten of geschat
│   ├── PercentMapper    0..100% → (systeemstap, demping in dB)
│   ├── DimFilter        donker + warm filter in één laag, onder de touch-limiet van Android
│   ├── DimSchedule      dimmerschema, ook over middernacht (23:00–05:00)
│   └── SleepFade        slaaptimer: uitfaden in stappen van 1%
└── app/    Android-app (Kotlin + Jetpack Compose, minSdk 28, targetSdk 36)
    ├── audio/
    │   ├── AttenuationEffect        interface voor een demper op de totale uitvoer
    │   ├── DynamicsProcessingEffect hoofdmethode (vlakke gain, geen klankkleuring)
    │   ├── EqualizerEffect          terugval als DynamicsProcessing ontbreekt
    │   ├── DeviceCurveReader        leest de echte dB-curve van het toestel
    │   ├── VolumeEngine             zet systeemstap + demping, volgt externe wijzigingen en uitgang
    │   └── TestTone                 constante testtoon
    ├── service/
    │   ├── VolumeService            houdt alles actief, melding met knoppen, dimmerschema en -timer
    │   ├── SleepTimer               slaaptimer: uitfaden, pauze-toets, volume terug; eigen melding
    │   ├── VolumeKeyService         toegankelijkheidsdienst: volumeknoppen + geavanceerd dimmen
    │   ├── VolumeTileService        snelmenu-tegel
    │   ├── SleepTileService         snelmenu-tegel slaaptimer (start met laatste lengte / stop)
    │   └── BootReceiver             start opnieuw na herstart of update
    ├── widget/SleepWidget           slaaptimer-widgets "rond" (SleepWidgetRound: cirkel 1x1, ring 2x2 klein/middel/groot via setViewLayoutWidth) en "tegel" (tegel 2x2 smal/breed, balk smal/normaal/breed; tegels en balken met de hoekradius van de telefoon, knoppen 44-48 dp, licht en donker thema); aftellen via Chronometer, ring/streep elke 30 s bijgewerkt terwijl de timer loopt
    ├── overlay/FloatingControl      zwevende knop + balk (volume, dimmer, ⚙) boven andere apps
    ├── overlay/VerticalSlider       rechtopstaande schuif voor de balk naast de volumeknoppen
    ├── overlay/ScreenDimmer         dimlaag: gewone overlay (max 80%) of via toegankelijkheid (95%)
    ├── settings/Prefs               de enige opgeslagen gegevens: eigen instellingen
    ├── settings/StepHaptics         trillen per 1%-stap (uit / zacht / normaal)
    ├── ui/QuickLaunchActivity       app-icoon: toont de balk, 2e tik opent de instellingen
    ├── ui/MainActivity              instellingen: volumekaart, bediening, knoppen, toestelcheck
    ├── ui/DimmerCard, SleepCard     kaarten voor de schermdimmer en de slaaptimer
    ├── ui/BarOptionsCard            instellingen voor balk en zwevende knop
    ├── ui/Style                     kleuren van de telefoon (Material You) en inklapbare kaarten
    └── ui/SupportCard               Ko-fi-kaart (alleen in de github-versie; leeg in de play-versie)
```

Waarom twee modules: de rekenkern is het hart van de app en moet kloppen op elk toestel. Zonder
Android-code kunnen we hem snel en automatisch testen (nu 23 tests, waaronder de echte Motorola-meting, allemaal groen).

### Hoe 1% werkt

1. Lees per systeemstap hoe hard die is in dB (`AudioManager.getStreamVolumeDb`). Geeft het toestel
   onzin, dan schatten we de curve zoals 32steps (`20·log10(stap/max)`).
2. Verdeel 1..100% gelijk over de systeemstappen. Bij 15 stappen valt elke systeemstap precies op
   een percentage (20%, 40%, ...); daartussen interpoleren we in dB, wat voor het oor gelijkmatig
   klinkt.
3. Kies de systeemstap op of net boven het doel en demp het verschil digitaal.
4. Onder de laagste systeemstap (wat een gewone telefoon niet kan) blijven we op stap 1 en dempen
   verder, standaard met precies één stapgrootte (de afstand tussen stap 1 en 2). Zo is elke 1%
   overal even groot, ook onderaan. Een diepere "extra stille" zone kan later als instelling.

Gemeten op de Motorola Edge 50 Fusion (15 stappen, ruim 58 dB bereik, elke 1% is 0,45-0,9 dB):

| Percentage | Systeemstap | Demping | Totaal t.o.v. 100% |
| --- | --- | --- | --- |
| 1% | 1 | -4,9 dB | -62,9 dB |
| 6% | 1 | -0,6 dB | -58,6 dB |
| 7% | 2 | -5,5 dB | -57,7 dB |
| 20% | 3 | 0 dB | -46,3 dB |
| 37% | 6 | -1,9 dB | -34,6 dB |
| 50% | 8 | -1,9 dB | -27,4 dB |
| 100% | 15 | 0 dB | 0 dB |

### Veiligheidsregels

- **Nooit harder dan nodig tijdens een stap.** Omhoog: eerst demping, dan systeemstap. Omlaag: eerst
  systeemstap, dan demping. Zo is het geluid tussendoor nooit harder dan begin of eind.
- **Begrensde sprong.** Boven de stille zone is de demping hooguit één systeemstap. Valt het effect
  weg, dan springt het volume maximaal zoveel als één knopdruk (regel uit granular-volume).
- **Controle over het effect.** Android geeft een effect aan de nieuwste eigenaar met de hoogste
  prioriteit. Neemt een andere app (bijv. Dolby/Moto Audio of een equalizer) het over, dan toont de
  app een waarschuwing.

### Bediening: platformregels (onderzoek 8 dec 2026)

Elk punt is een instelling in de kaart **Balk en zwevende knop**; de standaard staat tussen haakjes.

- **Sluittijd** (aan): de balk volgt `AccessibilityManager.getRecommendedTimeoutMillis`, dus de
  Android-instelling "Tijd om actie te ondernemen", met 8 s als minimum.
- **Aanraakmaten** (aan): − en + zijn 48 dp (Android-minimum). Het lipje is 48 dp breed om aan te
  raken maar tekent maar 14 dp; `systemGestureExclusionRects` voorkomt dat het Terug-gebaar het
  overneemt. Optie: lipje alleen losmaken met lang indrukken.
- **Trillen** (zacht): `SEGMENT_FREQUENT_TICK` op Android 14+ (door Google bedoeld voor "individuele
  percentages"), anders `CLOCK_TICK`; `CONFIRM` bij 0% en 100%.
- **Plek** (boven): boven, onder (96 dp boven de onderrand, buiten de home-veeg) of naast de bubbel.
  Na een volumeknop kan het ook een rechtopstaande balk aan de rechter- of linkerrand zijn (zoals
  Android 16), met een eigen `VerticalSlider` en een Terug-gebaar-uitzondering op de schuif.
- **Dempen**: tik op het percentage, zoals het luidsprekericoon in Android 15/16.
- **Tegels**: maximaal twee (Volume en Slaaptimer), zoals Google aanraadt; de slaaptimer-tegel
  wordt pas aangeboden als iemand de slaaptimer gebruikt (`requestAddTileService`, één keer).
- **TalkBack**: de bubbel heeft voorleesacties, want slepen mag nooit de enige manier zijn.
- **Zonder zwevend venster**: banken en Android-instellingen verbergen zwevende vensters, en Android
  Go staat ze niet toe. Daarom werkt alles ook via melding, tegels, widget en app-icoon.
- **Geen Live Update**: de melding vraagt geen promotie naar "Live Update"; Google staat dat niet
  toe voor snelle toegang tot app-functies.

### Privacy

- Geen INTERNET-permissie. Het manifest verwijdert die zelfs als een bibliotheek hem toevoegt, en de
  CI-build faalt als hij toch in de APK staat.
- `allowBackup=false`: instellingen gaan niet naar een cloudback-up.
- De toestelcheck wordt alleen naar het klembord gekopieerd als jij op de knop drukt.

### Doneren (altijd vrijwillig)

- Nooit reclame, nooit gegevens verkopen. Doneren via Ko-fi (ko-fi.com/jorantibor) is vrijwillig
  en geeft niets extra: iedereen krijgt dezelfde app.
- De knop opent Ko-fi in de browser van de gebruiker. De app zelf krijgt geen internettoegang.
- Er zijn twee versies ("build flavors") die alleen hierin verschillen:
  - **github**: voor GitHub, F-Droid en testbuilds. Heeft de donatiekaart (`app/src/github`).
  - **play**: voor de Google Play Store. Heeft géén donatielink (`app/src/play`), want Google Play
    staat donaties alleen toe via de eigen betaalmodule van Google of aan erkende goede doelen.
    De CI controleert bij elke build dat er in de Play-versie geen "ko-fi" staat.
- Voor de Play Store bouw je: `./gradlew :app:bundlePlayRelease`.

## Fasen (uit het bouwplan)

| Fase | Wat | Status |
| --- | --- | --- |
| 0. Basis | Projectskelet, licentie, credits, CI met privacycontroles | Klaar; GitHub Actions bouwt en controleert elke push |
| 1. Volumemotor | Rekenkern + DynamicsProcessing + toestelcheck | Werkt op de Motorola (8 dec), afgestemd op de gemeten curve |
| 2. Schermbediening | Foreground service, zwevende knop met schuif, snelmenu-tegel, meldingsknoppen, herstart na reboot (60 s, VolumeLockr) en na update, automatisch volgen van koptelefoon/Bluetooth | Gebouwd 8 dec, getest op de Motorola |
| 3. Knoppen overnemen | AccessibilityService (32steps), stapgrootte 1/2/5%, vasthouden = doorgaan, steeds sneller (HoldRepeat) | Gebouwd 8 dec |
| 3b. Dimmer | Schermdimmer, warm filter, geavanceerd dimmen, schema, timer | Gebouwd en getest 8 dec |
| 3c. Slaaptimer | Uitfaden, pauzeren, volume terug, +5/+15/Stop | Gebouwd 8 dec |
| 4. Onboarding en privacy | Uitleg per permissie, "beperkte instellingen" op Android 13+ | Gepland |
| 5. Testen | Meer toestellen, Bluetooth, scherm uit | Gepland |
| 6. Uitbrengen | GitHub Releases (testversies sinds 8 dec), IzzyOnDroid/F-Droid, daarna Play | Bezig |

## Bekende beperkingen

- Zonder "Actief op de achtergrond" leeft de motor alleen zolang de app open is. Met de dienst aan blijft hij
  actief. Bij uitzetten springt het volume nooit omhoog (behalve in de stille zone onder stap 1).
- Alleen mediavolume. Bellen en systeemgeluiden vallen buiten de demping.
- De gewone dimmer stopt bij 80% en laat de statusbalk vrij (Android-regel voor overlays van
  andere apps). Geavanceerd dimmen gaat verder, maar heeft de toegankelijkheidsdienst nodig.
- Een app kan zijn zwevende knop niet uit screenshots weglaten (FLAG_SECURE maakt er een zwart
  vlak van). Veeg de knop naar de rand voor een schone screenshot.
- Schema en timers draaien zonder wekker-permissie: ze worden gecontroleerd zolang de dienst
  draait (elke 30 s en bij scherm aan). Met het scherm uit kan een schakelmoment iets later vallen.
- Android-builds draaien alleen in GitHub Actions (de cloudomgeving kan de Android SDK niet laden).

## Testtoestel: Motorola Edge 50 Fusion

Zie `docs/TESTTOESTEL.md`.
