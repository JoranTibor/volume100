<!-- SPDX-License-Identifier: GPL-3.0-or-later -->
# Volume100 testen: uitleg voor testers

Bedankt dat je wilt meetesten! Volume100 is een kleine Android-app met drie dingen:

- **Volume in stappen van 1%** (in plaats van de 15 grove stappen van je telefoon), ook met de
  echte volumeknoppen. Vasthouden = blijft doorgaan tot je loslaat.
- **Schermdimmer**: donkerder dan de laagste helderheid, met warm filter, schema (bijv. 23:00–05:00)
  en timer. Optioneel ook over de statusbalk.
- **Slaaptimer**: muziek of video stopt na een ingestelde tijd, eerst zachtjes uitfaden.

**Privacy:** de app heeft geen internettoegang, toont geen reclame en stuurt of bewaart niets over jou.

Werkt alleen op **Android 9 of nieuwer**. iPhone kan niet.

## 1. Installeren (5 minuten)

Had je al een oudere testversie van vóór 9 december 2026? Verwijder die dan eerst één keer
(app-icoon ingedrukt houden > **Verwijderen**). Daarna installeren nieuwe testversies gewoon over
elkaar heen.

1. Open op je telefoon deze link en download **Volume100-test.apk**:
   **https://github.com/JoranTibor/volume100/releases/latest/download/Volume100-test.apk**
   (alle versies en wat er nieuw is: https://github.com/JoranTibor/volume100/releases)
2. Tik op de download om hem te openen.
3. Android vraagt of je browser (of Bestanden) apps mag installeren. Tik op
   **Instellingen**, zet **Toestaan van deze bron** aan en ga terug.
4. Tik op **Installeren**. Krijg je een waarschuwing van Play Protect? Kies **Meer details** >
   **Toch installeren**. Dat komt doordat de app nog niet in de Play Store staat.
5. Tik op het **Volume100**-icoon. De eerste keer opent de app zelf. Later opent het icoon eerst een balk met volume en dimmer; tik nog eens op het icoon (of op ⚙ in de balk) voor alle instellingen.

## 2. Testen

Zet muziek of een video aan (of tik op **Testtoon starten** in de app).

| # | Probeer | Klopt het? |
| --- | --- | --- |
| 1 | Schuif het volume langzaam van 0 naar 100% | Elke stap een klein beetje harder, geen sprongen? |
| 2 | Tik een paar keer op − en + | Telkens 1% zachter of harder? |
| 3 | Zet **Actief op de achtergrond** aan en daarna **Zwevende knop** (sta "Weergeven boven andere apps" toe) | Er verschijnt een rond knopje met het percentage, ook in andere apps |
| 4 | Tik op het knopje | Er komt een schuif bovenin; hij verdwijnt als je ernaast of op het knopje tikt, of na 8 seconden |
| 5 | Veeg het knopje snel naar de zijkant | Er blijft een dun lipje over; tik erop om het terug te halen |
| 6 | Kaart **Schermdimmer**: zet **Scherm dimmen** aan en schuif met **Donkerder** en **Warm filter** | Scherm wordt donkerder / oranjer, en tikken blijft werken |
| 7 | (Optioneel) Kaart **Fysieke volumeknoppen**: lees de uitleg, kies **Akkoord** en zet "Volume100" aan bij Toegankelijkheid | De echte volumeknoppen gaan nu per 2%; vasthouden blijft doorgaan tot je loslaat |
| 8 | Ga naar je startscherm en tik op het **Volume100**-icoon | Er komt een balk bovenin met volume en dimmer (☾); de app zelf opent niet |
| 9 | Tik nog eens op het icoon, of op ⚙ in de balk | Nu opent de app met alle instellingen |
| 10 | Kaart **Slaaptimer**: muziek aan, vul 1 minuut in, **Start** | Na een halve minuut wordt het zachter, na 1 minuut pauzeert de muziek. Druk op play: het volume is weer normaal |
| 11 | Kaart **Schermdimmer** > **Timer**: **Uit na** 1 minuut, **Start** (dimmer aan) | Na 1 minuut gaat de dimmer vanzelf uit |
| 12 | (Optioneel) **Geavanceerd dimmen** aan, lees de uitleg, **Akkoord**, zet "Volume100" aan bij Toegankelijkheid | Ook de statusbalk en het meldingenmenu worden donker; tikken blijft werken |
| 13 | Kaart **Mixer per app**: zet **Mixer per app** aan (en **Actief op de achtergrond**), start muziek in je muziekapp | De app verschijnt in de lijst met "Speelt nu"; met zijn schuif wordt alleen die app zachter. Verschijnt hij niet? Meld welke app het is |
| 14 | Zet het volume op bijv. 12% via de luidspreker, sluit een koptelefoon of Bluetooth-apparaat aan, zet daar 37%, koppel los en weer aan | Bovenaan staat de naam van het apparaat; elk apparaat krijgt zijn eigen percentage terug |
| 15 | Zet **Beltoon en mediaknoppen in de balk** aan en open de balk | Extra regel met 🔔 en een schuif voor de beltoon, en knoppen ⏮ ⏯ ⏭ die je muziek bedienen |

Bij stap 7 of 12 grijs of "beperkte instelling"? Ga naar **Instellingen > Apps > Volume100**, tik op **⋮**
rechtsboven en kies **Beperkte instellingen toestaan**. Daarna lukt het wel.

## 3. Terugmelden

Stuur een berichtje aan degene die je de link gaf, of meld het op GitHub
(https://github.com/JoranTibor/volume100/issues, als je een account hebt), met:

- je telefoonmerk en model (bijvoorbeeld Samsung Galaxy A54);
- welke stappen goed gingen en wat raar deed, bijvoorbeeld: `1 goed, 3 goed, 6 knopje bleef hangen`;
- graag ook de tekst van **Toestelcheck kopiëren** (onderaan in de app, daarna plakken in je bericht).
  Daar staan alleen het telefoonmodel en geluidswaarden in, geen persoonlijke gegevens.

## Nieuwe testversie

Open dezelfde link opnieuw en installeer: je instellingen blijven bewaard.

## Weer verwijderen

Houd het app-icoon ingedrukt > **Verwijderen**. Heb je de volumeknoppen aangezet, dan gaat dat
vanzelf mee weg.
