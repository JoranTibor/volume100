<!-- SPDX-License-Identifier: GPL-3.0-or-later -->
# Wat is er nieuw

*[English version](en/CHANGELOG.md)*

De bovenste sectie komt automatisch in de notities van elke nieuwe testversie op GitHub. Zet een
nieuwe sectie ook in de Engelse versie ([en/CHANGELOG.md](en/CHANGELOG.md)); die komt er ook in.

## 12 december 2026 (widget rond of als tegel)

- Er zijn nu **twee slaaptimer-widgets** in de widgetlijst: **Slaaptimer · rond** en **Slaaptimer ·
  tegel**. Kies zelf welke je mooier vindt.
- De **ronde** widget past zich aan het vak aan (klein, middel, groot), zodat − en + nooit meer
  afgesneden worden. − en + zijn groter om op te tikken dan ze eruitzien.
- De **tegel** lijkt op de andere widgets op je startscherm: hij vult
  zijn hele vak, met de hoekradius van je telefoon. Bovenin staat **Slaaptimer** (of de eindtijd),
  in het midden de lengte of de aftelklok, onderaan **−**, **▶ / ■** en **+**.
- Alle knoppen zitten binnen de widget en zijn 44 tot 48 dp groot.
- Geeft je launcher een smal 2x2-vak (zoals Microsoft Launcher, ongeveer 105 dp), dan krijg je een
  smalle tegel: het midden is één grote knop ("75 min · ▶ Start"), met − en + eronder.
- De widget volgt nu het lichte of donkere thema van je telefoon.
- **Scherm aan houden** staat nu los van de dimmer, in de kaart **Bediening op het scherm**: het
  scherm blijft aan, ook als de dimmer uit staat (zoals afgesproken op 9 december).
- Hersteld: twee keer op het app-icoon tikken opent weer de instellingen. Sinds 8 december ving een
  onzichtbare laag onder de balk die tweede tik op. Opent het app-icoon de balk, dan sluit een tik
  ernaast de balk en gaat die tik gewoon door naar het startscherm.

## 10 december 2026, avond (sneller bij vasthouden)

- **Knop vasthouden gaat sneller**: hoe langer je een volumeknop vasthoudt, hoe sneller het volume
  verandert. De eerste stappen blijven rustig, zodat je nog precies kunt bijstellen. Met stap 2% ga
  je nu in ongeveer 2 seconden van 0 naar 100% (was ruim 3 s); met − / + op het scherm in bijna
  3 seconden (was ruim 9 s). Geldt voor de echte volumeknoppen, de zwevende balk en de app zelf.

## 10 december 2026 (ronde en compacte widget)

- De slaaptimer-widget past zich aan zijn formaat aan en lijnt altijd netjes uit (Android 12+):
  - **2x2: rond**, met een ring die leegloopt terwijl de tijd verstrijkt. Tik in het midden om te
    starten of te stoppen; − en + staan onderaan.
  - **1x1: kleine cirkel** met de minuten. Eén tik start of stopt.
  - **Eén rij hoog: balk** in drie breedtes. Smal: "78 min ▶"; normaal: − 78 min + ▶; breed met titel.
- Start en Stop zijn nu ronde knoppen (▶ / ■), dus er wordt niets meer afgesneden.

## 9 december 2026, middag (slaaptimer-widget vernieuwd)

- De **slaaptimer-widget** toont nu vóór het starten hoe lang de timer loopt ("30 min"). Met **−** en
  **+** kies je de lengte in stappen van 5 minuten; daarna **Start**.
- Loopt de timer, dan zie je een grote aftelklok met de eindtijd. **−** en **+** halen er 5 minuten af
  of tellen 5 minuten op; **Stop** zet hem uit.
- Nieuw ontwerp: standaard twee rijen (titel en status bovenaan, bediening eronder). Je kunt hem ook
  één rij hoog maken.
- Een lengte die je in de app typt, wordt meteen bewaard (ook zonder Start), dus de widget en de
  tegel gebruiken hem ook.

## 9 december 2026 (balk en knop naar keuze)

Nieuwe kaart **Balk en zwevende knop**. Alles is een instelling die je aan of uit zet:

- **Plek van de balk**: Boven, Onder of Bij knop (naast de zwevende knop, dichter bij je duim).
- **Balk na een volumeknop**: Normaal, of een rechtopstaande balk aan de rechter- of linkerrand,
  naast de knoppen, zoals die van Android zelf. **⋯** opent de hele balk.
- **Trillen per stap**: Uit, Zacht (heel zacht tikje per 1%, Android 14+) of Normaal. Bij 0% en
  100% voel je een duidelijker tik.
- **Sluittijd van Android**: de balk blijft open zo lang als je bij Android hebt ingesteld onder
  Toegankelijkheid > **Tijd om actie te ondernemen** (nooit korter dan 8 seconden).
- **Grote knoppen**: − en + zijn 48 dp, en het lipje aan de rand is makkelijker te raken (het blijft
  dun ogen). Het lipje botst niet meer met het Terug-gebaar.
- **Lipje losmaken met lang indrukken**: handig als je met gebaren navigeert.
- **Tik op het percentage om te dempen**; nog een tik zet het oude volume terug.
- **Laten zien wat aanstaat**: één regel bovenaan, bijvoorbeeld "Zwevende knop · Dimmer 60% · Timer tot 23:45".
- **Slaaptimer-tegel** in het snelmenu: start met je laatste lengte of stopt de timer. De app biedt
  hem één keer aan als je de slaaptimer voor het eerst gebruikt (Android 13+).
- **Slaaptimer-widget** voor je startscherm: tik **Start** en de slaaptimer loopt met de lengte
  die je het laatst koos. Daarna zie je een aftelklok en hoe laat de media stopt, met **+5 min** en
  **Stop**. Tik op de rest van de widget om de app te openen.
- TalkBack: de zwevende knop heeft nu acties (Balk openen, Naar de rand, Verwijderen).
- Versie en licenties staan in een eigen kaart **Over Volume100**.

## 8 december 2026, avond (nieuwe layout)

- **Nieuw uiterlijk**: de app gebruikt de kleuren van je telefoon (Android 12+). Bovenaan een
  grote volumekaart; daaronder kaarten die je met één tik in- en uitklapt, met de status in de kop
  (bijv. "Aan · 60% donkerder").
- **Balk** (app-icoon of zwevende knop): alle knoppen in één stijl, volume- en dimmerregel netjes
  onder elkaar, minder doorzichtig, dikkere schuifbalken en blijft 8 seconden staan.
- Duidelijkere koppen, ruimte tussen tekst en schakelaars, uitfaden als Uit / 30 s / 1 min / 2 min,
  lange uitleg achter "Meer uitleg", toestelcheck als nette lijst.
- De balk sluit nu ook als het scherm uitgaat; na ontgrendelen opent het app-icoon dan weer de balk.
- Tik naast de balk en hij verdwijnt meteen; die tik opent niet de app eronder.
- De zwevende knop blijft zichtbaar als de balk open is; tik erop om de balk te sluiten.
- Screenshot met aan/uit + volume omlaag: de balk verschijnt pas daarna, dus niet meer op de foto.
- Zwevende knop helemaal weg: sleep hem naar het ✕ onderaan het scherm. Weer aanzetten kan in de app.
- De melding heeft geen knop "Schuif" meer (die werkte niet vanaf het vergrendelscherm).
- Tik je op het lipje aan de rand, dan opent de balk en blijft het lipje aan de rand.
- De balk verschijnt nooit op het vergrendelscherm, zodat hij ontgrendelen niet in de weg kan zitten.

## 8 december 2026 (testversie 5 en 6)

- **Slaaptimer**: muziek, podcasts en video's stoppen na een ingestelde tijd. Eerst wordt het
  volume in stapjes van 1% zachter, dan pauzeert het afspelen en gaat het volume terug. In de
  melding: +5 min, +15 min en Stop.
- **Schermdimmer**: donkerder dan de laagste helderheid, met warm filter en "scherm aan houden".
  - **Geavanceerd dimmen** (optioneel): ook de statusbalk en meldingen, tot 95% donkerder.
  - **Schema** (bijv. 23:00–05:00) en **timer** ("uit na 78 minuten" of "aan over 10 minuten").
- **App-icoon opent een balk** met volume en dimmer boven elke app. Nog eens tikken (of ⚙) opent
  alle instellingen.
- **Knop vasthouden**: met de echte volumeknoppen en met − / + gaat het volume door tot je loslaat.
- Zwevende knop: paneel minder doorzichtig, het bolletje verdwijnt zolang het paneel open is
  ('s avonds weer veranderd: het blijft nu zichtbaar).
- Nieuwe testsleutel: wie een versie van vóór 9 december had, moet de app één keer verwijderen.

## Eerder op 8 december 2026

- Volume 0–100% in stappen van 1%, zwevende knop (naar de rand te vegen), snelmenu-tegel,
  melding met −1% / +1%, volumeknoppen overnemen (1/2/5%), "per app"-modus.
