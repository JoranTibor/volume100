# Testhandleiding: Motorola Edge 50 Fusion

Deze handleiding neemt je stap voor stap mee: de app op je telefoon krijgen, testen, en
terugmelden wat je zag. Je hebt geen programmeerkennis nodig. Reken op ongeveer 30 minuten.

## Het testtoestel

| | |
| --- | --- |
| Uitgebracht met | Android 14 |
| Nu | Android 16 (Motorola-update sinds september 2025) |
| Mediastappen | 15 (min 0), gemeten 8 december 2026 |
| Curve | Door Android gemeten: stap 1 = -58 dB, daarna 3,5-5,8 dB per stap (gemeten via Bluetooth A2DP) |
| Effect | DynamicsProcessing, controle: ja. Alle tests geslaagd |
| Let op | Dolby Atmos / Moto Audio kan ons geluidseffect overnemen (zie test 6). |

---

## Deel 1: de app op je telefoon zetten

### Stap 1. APK downloaden

Een **APK** is het installatiebestand van een Android-app, zoals een `.exe` op Windows.

De makkelijkste weg: open op de telefoon
**https://github.com/JoranTibor/volume100/releases/latest/download/Volume100-test.apk**.
Dat is altijd de nieuwste testversie. Ga dan direct door naar stap 3.

Een build die (nog) geen testversie is, haal je zo op je computer:

1. Open [Actions van volume100](https://github.com/JoranTibor/volume100/actions) en log in als dat gevraagd wordt.
2. Klik op de bovenste regel met een **groen vinkje**. Dat is de nieuwste geslaagde build.
3. Scrol naar **Artifacts** onderaan en klik op **volume100-debug-apk**. Je krijgt een zip-bestand.
4. Pak de zip uit. Daarin zit `app-github-debug.apk`.

> Een rood kruisje betekent dat die build mislukt is. Neem dan de bovenste regel mét groen vinkje.

### Stap 2. APK naar de telefoon (alleen bij een build van je computer)

Kies wat het makkelijkst is:

- **USB-kabel:** sluit de telefoon aan, kies op de telefoon "Bestandsoverdracht" en sleep
  `app-github-debug.apk` naar de map **Download**.
- **Google Drive / e-mail aan jezelf:** zet het bestand erin en open het op de telefoon.

### Stap 3. Installeren

1. Tik op de download (of open de app **Bestanden** en tik op het APK-bestand).
2. Android zegt dat installeren uit deze bron niet is toegestaan. Tik op **Instellingen** en zet
   **Toestaan van deze bron** aan. Ga terug.
3. Tik op **Installeren**.
4. Krijg je een melding van **Play Protect** ("onbekende app")? Kies **Meer details** en dan
   **Toch installeren**. Dat komt omdat de app niet uit de Play Store komt.

Een **nieuwere versie** installeer je op dezelfde manier: hij komt gewoon over de oude heen.
(Lukt dat niet en zegt Android "app niet geïnstalleerd", verwijder de oude dan eerst. Dat geldt
alleen voor versies van vóór de nieuwe testsleutel van 8 december.)

---

## Deel 2: testen

### Voorbereiding

- Zet het volume met de gewone knoppen op ongeveer de helft.
- Open **Volume100**. Bovenaan zie je een groot percentage, een schuif, knoppen **−** en **+**
  (elk 1%) en een knop **Testtoon afspelen**. Daaronder staan kaarten die je met één tik open- en
  dichtklapt. De toestelcheck staat onderaan in de kaart **Geavanceerd en toestelcheck**.
- Opent het app-icoon alleen een balk bovenin? Tik dan nog een keer op het icoon (of op ⚙ in de
  balk) voor de app zelf.
- Gebruik voor de luistertests de **testtoon**: een rustige pieptoon die altijd even hard is. Muziek
  wordt vanzelf harder en zachter, dan hoor je de verschillen slecht.

### Wat je op het scherm ziet (toestelcheck)

| Regel | Betekenis | Goed als |
| --- | --- | --- |
| `Phone` | Telefoonmodel en Android-versie | |
| `Output` | Waar het geluid nu heen gaat (speaker, koptelefoon, Bluetooth) | Wisselt mee als je iets aansluit |
| `Steps: 15 · curve measured` | Aantal volumestappen van Android voor media, en of de telefoon zelf vertelt hoe hard elke stap is | Een getal (meestal 15) en `measured`. `estimated` is ook bruikbaar, maar minder precies |
| `Effect: DynamicsProcessing · control yes` | Het digitale volume-effect, en of ons effect de controle heeft | `DynamicsProcessing` is het beste, `Equalizer` is de reserve; `control yes` |
| `Now: step 8 · -0.6 dB` | Huidige systeemstap plus extra demping | Wisselt mee met de schuif |

### De tests

Noteer per test **Goed**, **Fout** of **Twijfel**, met een korte opmerking.

| # | Test | Hoe | Wat je verwacht |
| --- | --- | --- | --- |
| 1 | Toestelcheck | Tik op **Toestelcheck kopiëren** en plak de tekst in een notitie | Lange tekst met toestel, stappen en een lijst dB-waarden |
| 2 | Testtoon | Tik **Testtoon afspelen** | Rustige pieptoon. Stoppen werkt, en de toon stopt als je de app verlaat |
| 3 | Elke stap iets harder (speaker) | Testtoon aan, zet de schuif op 0%, druk 20 keer op **+**, daarna door tot 100% (de schuif mag ook) | Bij elke druk een héél klein beetje harder. Geen tik, plop of plotselinge sprong |
| 4 | Zachter dan normaal kan | Zet met de gewone knoppen het volume op de laagste stand (net niet uit) en luister. Ga dan in de app naar **1%** | 1% is duidelijk zachter dan de laagste gewone stand |
| 5 | App volgt de knoppen | App open, druk op de gewone volumeknop omhoog | Percentage in de app springt mee (bijv. naar 13%, 20%, 26% ...) |
| 6 | Effect blijft de baas | Zet in Instellingen > Geluid **Dolby Atmos** (of Moto Audio) aan en weer uit. Ga terug naar de app | `control yes`, geen rode waarschuwing. Zie je die toch, noteer het: dat is nuttige informatie |
| 7 | Koptelefoon met draad / USB-C | Sluit aan, open de app opnieuw, herhaal test 3 en 4 | Zelfde gedrag. `Curve` kan andere waarden tonen, dat is normaal |
| 8 | Bluetooth | Verbind een Bluetooth-oortje, open de app opnieuw, herhaal test 3 | Werkt het, of springt het volume per stap? Bij Bluetooth is dit een bekend zwak punt |
| 9 | Echte muziek | Speel iets af in Spotify of YouTube, regel het volume in de app | Fijne stappen ook bij muziek |
| 10 | App weg, volume? | Zet de app op 3%, veeg hem weg uit "recente apps", wacht 1 minuut | Het geluid kan harder worden. Dat is een bekende beperking van deze versie (fase 2 lost het op). Noteer hoeveel |

### Tests fase 2 (bediening op het scherm)

Zet onder **Bediening op het scherm** eerst **Actief op de achtergrond** aan. Android vraagt
of de app meldingen mag sturen: kies **Toestaan**.

| # | Test | Hoe | Wat je verwacht |
| --- | --- | --- | --- |
| 11 | Melding | Veeg omlaag | Melding "Media 37%" met knoppen **−1%** en **+1%**. De knoppen werken ook terwijl je in een andere app zit |
| 12 | Zwevende knop | Zet **Zwevende knop** aan. Android opent "Weergeven boven andere apps": zet Volume100 aan en ga terug | Ronde knop met het percentage, ook boven YouTube/Spotify |
| 13 | Knop bedienen | Tik op de ronde knop | Schuif met − en + verschijnt; vasthouden op − of + blijft doorstappen; de schuif verdwijnt bij een tik ernaast, een tik op de ronde knop of na 8 seconden |
| 14 | Knop verplaatsen | Sleep de ronde knop | Hij blijft waar je hem loslaat, ook na het herstarten van de app |
| 15 | Snelmenu-tegel | Veeg 2x omlaag, potlood, sleep **Volume** naar je tegels. Tik erop | Tegel toont het percentage; tikken opent de schuif bovenin |
| 16 | Achtergrond | Zet 3%, veeg de app weg uit "recente apps", wacht 1 minuut | Blijft 3%. (In fase 1 kon het hier harder worden) |
| 17 | Herstarten | Zet 10%, herstart de telefoon, speel na 2 minuten de testtoon | Melding is terug en het volume is weer 10% (de app wacht 1 minuut tot het geluid van de telefoon klaar is) |
| 18 | Koptelefoon wisselen | Testtoon aan, steek een koptelefoon in of verbind Bluetooth | Percentage springt naar het volume van dat apparaat, zonder de app te openen |
| 19 | Uitzetten | Zet **Actief op de achtergrond** uit | Melding en knop weg; het geluid wordt niet harder dan het was |

### Tests schermdimmer en screenshots

| # | Test | Hoe | Verwacht |
| --- | --- | --- | --- |
| 20 | Dimmer aan | Kaart **Schermdimmer**: zet **Scherm dimmen** aan | Het hele scherm wordt donkerder, ook in andere apps; tikken en vegen werkt gewoon |
| 21 | Sterkte | Schuif **Donkerder** van 0 naar het einde (rond 80%) | Gaat soepel; ook op het einde blijft tikken werken |
| 22 | Warm filter | Schuif **Warm filter** omhoog | Scherm wordt oranjer (minder blauw); dimmen blijft gelijk |
| 23 | Maanknop | Open de schuif via de zwevende knop, tik op ☾ | Dimmer gaat aan/uit; de maan kleurt oranje als hij aan staat |
| 24 | Melding | Trek het meldingenmenu omlaag | Melding zegt "Scherm gedimd ..%" en heeft de knop **Dimmer uit** |
| 25 | Scherm aan | Zet **Scherm aan houden** aan (kaart Bediening, dimmer uit) en leg de telefoon 3 minuten weg | Scherm blijft aan |
| 26 | Screenshot | Veeg de zwevende knop naar de rand en maak een screenshot | Alleen het dunne lipje staat op de screenshot. (Android laat apps hun knop niet uit screenshots weglaten; "beveiligd" maakte er een zwart vlak van) |
| 27 | App-icoon | Tik op het Volume100-icoon op je startscherm | De balk verschijnt bovenin (volume + dimmer), de app zelf opent niet |
| 28 | Nog eens tikken | Tik nog een keer op het icoon terwijl de balk open is, of tik op ⚙ in de balk | De app met alle instellingen opent |
| 29 | Dimmer in de balk | Schuif de onderste schuif in de balk | Dimmer gaat aan en wordt donkerder; ☾ wordt oranje |
| 30 | Geavanceerd dimmen | Kaart Schermdimmer: zet **Geavanceerd dimmen** aan, lees de uitleg, **Akkoord** | Statusbalk en meldingen worden ook gedimd; schuif gaat tot 95% |
| 31 | Schema | Zet **Op vaste tijden** aan, kies Van = over 2 minuten, Tot = over 4 minuten | Dimmer gaat vanzelf aan en weer uit |
| 32 | Timer | Timer: **Uit na**, 2 minuten, **Start** (dimmer aan) | Melding toont "uit om ..", na 2 minuten gaat de dimmer uit |
| 33 | Slaaptimer | Muziek aan (Spotify/YouTube). Kaart **Slaaptimer**: zet het getal op 1, uitfaden 30 s, **Start** | Melding "Slaaptimer: 1 min" met +5 / +15 / Stop. Na 30 s wordt het geluid in kleine stapjes zachter, na 1 min pauzeert de muziek |
| 34 | Volume terug | Druk daarna weer op play | Muziek speelt op het volume van vóór de timer (niet stil) |
| 35 | Verlengen | Start opnieuw 1 minuut, tik tijdens het uitfaden op **+5 min** in de melding | Volume springt meteen terug, eindtijd 5 minuten later |
| 36 | Knop vasthouden | Houd de echte volume-omhoog-knop 2 seconden vast (knoppen aan, stap 2%). Daarna hetzelfde met − en + in de app | Volume blijft stijgen, eerst rustig en dan steeds sneller (0 → 100% in ongeveer 2 s met de knop, bijna 3 s met + in de app), en stopt meteen bij loslaten

### Terugmelden

Plak in het project:

1. De tekst van **Toestelcheck kopiëren** (test 1). Die bevat geen persoonlijke gegevens, alleen het
   telefoonmodel en de audiowaarden.
2. Je lijstje, bijvoorbeeld: `3 Goed, 4 Goed (veel zachter), 6 Fout: rode melding na Dolby aan`.

### Wat de verschillende "fouten" ons vertellen

| Je merkt | Waarschijnlijke oorzaak | Wat we dan doen |
| --- | --- | --- |
| Om de paar stappen een sprongetje | De gemeten curve klopt niet precies | Curve bijstellen met jouw toestelcheck |
| Tikje bij sommige stappen | Systeemstap en effect wisselen niet tegelijk | Overgang vloeiender maken (32steps gebruikt een korte "ramp") |
| Rode melding "andere app heeft het effect" | Dolby/Moto Audio pakt de controle | Detecteren en uitleg in de app tonen |
| Bij Bluetooth alleen grove stappen | Het oortje regelt zelf het volume ("absolute volume") | Bekende beperking; granular-volume heeft hier een aparte aanpak voor |
