# Op weg naar de Play Store

Stand: 8 december 2026. Dit is wat nodig is, wat al geregeld is, en wat alleen JT kan doen.

## Wat de app al goed doet voor Play

| Onderdeel | Play-regel | Hoe wij het doen |
| --- | --- | --- |
| Knoppen overnemen + geavanceerd dimmen (AccessibilityService) | Geen toegankelijkheids-app? Dan een **aparte melding in de app** die uitlegt welke gegevens, waarvoor, met een **actieve "Akkoord"**, vóór je naar de instellingen gaat. Plus een **declaratie** in de Play Console met een **video** van die stappen | Aparte melding met "Akkoord" / "Niet nu" verschijnt bij het aanzetten; pas na Akkoord openen de instellingen. De dienst ziet alleen de 2 volumeknoppen (geen scherminhoud) en staat standaard uit. Geavanceerd dimmen heeft een eigen melding met "Akkoord"; de dienst tekent dan alleen de dimlaag (TYPE_ACCESSIBILITY_OVERLAY, geen extra rechten). In de declaratie beide doelen noemen en in de video beide stappen tonen |
| Zwevende knop (`SYSTEM_ALERT_WINDOW`) | Gebruiker geeft zelf toestemming | Uitleg + doorverwijzing naar de instelling |
| Achtergronddienst (`specialUse`) | Declaratie in de Play Console met uitleg en video | Beschrijving staat al in het manifest |
| Privacy | Datablad (Data safety) en privacyverklaring op een openbare webpagina | App verzamelt en verstuurt niets, geen internetrecht. Datablad: "geen gegevens verzameld of gedeeld" |
| Donaties | Play weigert links naar donaties die geen goed doel zijn | Aparte "play"-versie zonder Ko-fi-link (thread Ko-fi) |
| Testhaak voor adb | Mag niet in de winkelversie | Zit alleen in debug-builds (`app/src/debug`) |
| Doel-API | Play eist targetSdk 36 sinds 31 augustus 2026 | targetSdk 36 |

## Wat er nog moet gebeuren (door Claude)

1. **Release-build**: de workflow [`release.yml`](../.github/workflows/release.yml) maakt het
   Android App Bundle (`.aab`) al. Nog nodig: de **uploadsleutel** maken en als GitHub-geheim
   (secret) opslaan, nooit in de repo.
2. **Play-variant**: klaar. Flavors `github` (met Ko-fi) en `play` (zonder donatielink).
3. **Privacyverklaring** als openbare pagina. De repo is sinds 8 december openbaar, dus dit kan via
   GitHub Pages of als openbaar bestand in de repo (basis: [PRIVACY.md](PRIVACY.md)).
4. **Winkelvermelding**: titel, korte en lange beschrijving (NL + EN), schermafbeeldingen, icoon
   (eigen icoon, niet dat van Quiet Dial).
5. **Video's** voor de declaraties: de stappen naar "Akkoord" en de knoppen in actie. Op te nemen
   via adb (`screenrecord`) op de Motorola.

## Wat alleen JT kan doen

1. **Google Play-ontwikkelaarsaccount** op [play.google.com/console](https://play.google.com/console):
   aangemaakt; de identiteitsverificatie liep nog op 8 december 2026.
2. **12 testers voor 14 dagen**: nieuwe persoonlijke accounts moeten eerst een gesloten test draaien
   met minstens 12 mensen die de app 14 dagen achter elkaar geïnstalleerd hebben. Pas daarna mag
   de app openbaar. (Bron: [Google Play Console Help](https://support.google.com/googleplay/android-developer/answer/14151465))
3. Claude **toegang geven** tot het account (Play Console > Gebruikers en rechten), of zelf de
   eerste upload doen met Claude's stap-voor-stap-uitleg.
4. Beslissen over de **naam** in de winkel (nu werknaam "Volume100").

## Risico's

- Play kan de knopovername toch afwijzen. Dan brengen we de Play-versie uit zonder die functie
  (zwevende knop, melding en tegel blijven werken) en houden de knopovername in de GitHub-versie.
- Het globale geluidseffect kan op toekomstige Android-versies wegvallen; zie
  [ONDERZOEK-TOEKOMST.md](ONDERZOEK-TOEKOMST.md).

Bronnen: [Play-beleid AccessibilityService](https://support.google.com/googleplay/android-developer/answer/10964491),
[testvereisten nieuwe accounts](https://support.google.com/googleplay/android-developer/answer/14151465).
