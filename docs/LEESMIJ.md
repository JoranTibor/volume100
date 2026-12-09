# Volume100 (werknaam)

*[English](../README.md) · Nederlands*

Mediavolume van 0 tot 100% in stappen van 1% op Android, helemaal op je telefoon: geen
internettoegang, geen accounts, geen tracking. Voor mensen bij wie de zachtste stand nog te hard is,
die fijnere stappen willen, of bij wie de volumeknoppen kapot zijn.

**Stand:** testversies beschikbaar (nog niet in de Play Store). Werkt op Android 9 of nieuwer.
Getest op een Motorola Edge 50 Fusion met Android 16.

**Download de nieuwste testversie:**
[Volume100-test.apk](https://github.com/JoranTibor/volume100/releases/latest/download/Volume100-test.apk)
· [alle versies](https://github.com/JoranTibor/volume100/releases)
· [installeren en testen](TESTERS.md)
· [wat is er nieuw](WIJZIGINGEN.md)

## Functies

**Uiterlijk**
- Gebruikt de kleuren van je telefoon (Material You, Android 12+). Inklapbare kaarten met de status
  in de kop; de schuifbalk past bij de app.

**Volume**
- Mediavolume 0-100% in stappen van 1%, ook onder de zachtste stand van de telefoon; per apparaat
  kan de onderkant nog zachter (Normaal / Zachter / Zachtst), bijvoorbeeld voor een Bluetooth-box.
- Tik op het app-icoon: er verschijnt een schuifbalk boven elke app. Tik nog eens op het icoon (of op
  ⚙ in de balk) voor alle instellingen.
- Zwevende knop boven andere apps; veeg hem naar de schermrand om hem weg te stoppen als dun lipje,
  of sleep hem naar het ✕ om hem te sluiten.
- Optioneel: de echte volumeknoppen veranderen het volume per 1, 2 of 5%. Houd een knop (of − / +
  op het scherm) vast en het volume blijft bewegen, steeds sneller, tot je loslaat.
- Melding met −1% / +1%, een snelmenu-tegel, blijft werken na herstarten.
- "Per app"-modus als reserve voor toekomstige Android-versies.
- Elke uitgang (luidspreker, koptelefoon, elk Bluetooth-apparaat) onthoudt zijn eigen percentage;
  de volumekaart toont voor welke uitgang het geldt.
- Optioneel: beltoon-schuif (bellen/trillen) en vorige / afspelen-pauze / volgende in de balk.
- Zelf te kiezen: plek van de balk (boven, onder, bij de knop), na een volumeknop rechtop aan de
  rand, trillen per stap (uit, zacht,
  normaal), sluittijd volgens Android, grote knoppen, lipje losmaken met lang indrukken, tik op het
  percentage om te dempen. Werkt met TalkBack.
- Alles werkt ook zonder zwevende knop: via de melding, de snelmenu-tegels en het app-icoon.

**Mixer per app** (optioneel)
- Een schuif per app bovenop het hoofdvolume, onthouden per app. Een app kan alleen zachter, nooit
  harder. Werkt voor apps die hun geluid bij Android aanmelden (de meeste muziekspelers; YouTube niet).

**Schermdimmer**
- Donkerder dan de laagste helderheid, in elke app, met optioneel warm filter (minder blauw licht).
  Tikken blijft werken.
- "Scherm aan houden" als losse instelling, met of zonder dimmer.
- Geavanceerd dimmen (optioneel): dimt ook de statusbalk en meldingen, tot 95% donkerder.
- Schema (bijvoorbeeld 23:00-05:00) en een timer ("uit na 78 minuten" of "aan over 10 minuten").
- Maanknop en dimmerschuif in de schuifbalk.

**Slaaptimer**
- Stopt muziek, podcasts en video's na een ingestelde tijd. Eerst wordt het volume in stappen van 1%
  zachter, dan pauzeert het afspelen en gaat het volume terug naar waar het was.
- Melding met +5 min, +15 min en Stop, en een eigen snelmenu-tegel.
- Widget op het startscherm: toont de lengte vóór het starten, − / + om die te kiezen, een aftelklok
  met eindtijd terwijl hij loopt, en Stop.

**Privacy**
- Geen internettoegang, geen accounts, geen reclame, geen tracking. Instellingen blijven op de
  telefoon en gaan niet mee in een back-up. De CI controleert dat bij elke build
  ([details](PRIVACY.md)).
- De optionele toegankelijkheidsdienst leest alleen de twee volumeknoppen en tekent de dimlaag; hij
  kan je scherm niet lezen.

## Hoe het werkt

Android laat apps alleen hele stappen kiezen (meestal 15). Volume100 kiest de stap op of net boven
de hardheid die je wilt en maakt de rest zachter met een digitaal effect (`DynamicsProcessing` op
het totale geluid, `Equalizer` als reserve). Onder de zachtste stap gaat het gewoon door met
dempen, zodat 1% echt zacht is. Hoe hard elke stap is, leest de app waar mogelijk van de telefoon
zelf (`AudioManager.getStreamVolumeDb`).

De schermdimmer is een laag waar tikken doorheen gaan. Android laat tikken alleen door lagen die
hooguit 80% dekkend zijn, dus daar stopt gewoon dimmen; geavanceerd dimmen wordt getekend door de
toegankelijkheidsdienst, die Android wel vertrouwt. Schema en timers hebben geen wekker-recht nodig:
de achtergronddienst van de app controleert ze zolang hij draait.

Meer uitleg: [ontwerp](ONTWERP.md), [testhandleiding testtoestel](TESTTOESTEL.md),
[uitleg voor testers](TESTERS.md), [leren hoe het werkt (git en de app)](LEREN.md),
[privacy](PRIVACY.md), [op weg naar de Play Store](PLAY-STORE.md),
[blijft het werken op nieuwe Android-versies](ONDERZOEK-TOEKOMST.md),
[wat is er nieuw](WIJZIGINGEN.md).

## Bouwen

```
./gradlew :core:test                # rekenkern, draait op elke computer
./gradlew :app:assembleGithubDebug  # heeft de Android SDK nodig (Android Studio)
./gradlew :app:bundlePlayRelease    # Google Play-versie (zonder donatielink)
```

## Steunen (vrijwillig)

Volume100 is gratis en blijft gratis: nooit reclame, en er worden geen gegevens verzameld of
verkocht. Wil je bedanken, dan kan dat via [Ko-fi](https://ko-fi.com/jorantibor). Dat is altijd
vrijwillig: doneren geeft niets extra, iedereen krijgt dezelfde app. De knop "Doneren via Ko-fi"
in de app opent alleen deze pagina in je browser; de app zelf heeft geen internettoegang. De Google
Play-versie heeft geen donatieknop (Play staat donaties alleen toe via de eigen betaalmodule), zie
de build flavor `play`.

## Credits

Gebouwd op [32steps](https://github.com/nulldio/32steps) van nulldio (MIT) en
[granular-volume / Quiet Dial](https://github.com/Rzuss/granular-volume) van Rzuss (GPL-3.0).
Ideeën voor de dimmer uit [Red Moon](https://github.com/LibreShift/red-moon) (GPL-3.0) en
[MidnightBeam](https://github.com/MadeinTaly/midnightbeam) (MIT), voor de slaaptimer uit
[SleepTimer](https://github.com/SimonMarquis/SleepTimer) van Simon Marquis (Apache-2.0) en
[Sleep Timer](https://github.com/Xitee1/sleep-timer) van Xitee (GPL-3.0).
Volledige lijst in [NOTICE.md](../NOTICE.md).

## Licentie

GPL-3.0-or-later, zie [LICENSE](../LICENSE).
