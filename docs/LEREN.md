# Leren hoe het werkt

Voor wie lang niet met git heeft gewerkt. Eerst de begrippen, dan hoe onze app werkt, en tot slot
een oefening waarin je zelf iets verandert en de app opnieuw laat bouwen.

## 1. Git in vijf begrippen

Git bestaat nog steeds en werkt in de kern hetzelfde als 15 jaar geleden. Wat vooral veranderd
is: bijna alles gebeurt nu via GitHub in de browser, en bouwen gaat automatisch.

| Begrip | Wat het is | Vergelijking |
| --- | --- | --- |
| **Repository (repo)** | Map met alle code plus de volledige geschiedenis van elke wijziging | Een projectmap met ingebouwde "versiegeschiedenis" |
| **Commit** | Eén opgeslagen wijziging, met een korte beschrijving en wie het deed | Een spelmoment waar je altijd naar terug kunt |
| **Push** | Je commits van je eigen computer naar GitHub sturen | Uploaden |
| **Branch** | Een zijspoor om iets uit te proberen zonder de hoofdversie (`main`) te raken | Een kopie van het document om in te kladden |
| **Pull request (PR)** | Voorstel om een branch in `main` op te nemen, met ruimte voor commentaar | "Wijzigingen bijhouden" in Word, ter goedkeuring |

Wat er tot nu toe in onze repo gebeurde, zie je onder
[Commits](https://github.com/JoranTibor/volume100/commits/main). Klik er een aan: groen is
toegevoegd, rood is weggehaald.

### Nieuw sinds 15 jaar geleden

- **De hoofdtak heet `main`**, vroeger meestal `master`.
- **GitHub Actions**: GitHub voert bij elke push automatisch een lijstje opdrachten uit. Bij ons:
  tests draaien, de APK bouwen en controleren dat de app geen internetrecht heeft. Het lijstje staat
  in [`.github/workflows/android-ci.yml`](../.github/workflows/android-ci.yml).
- **Kotlin** heeft Java grotendeels vervangen voor Android-apps, en **Jetpack Compose** de oude
  XML-schermen.
- **Gradle** is het bouwprogramma. `./gradlew` is een klein script dat zelf de juiste Gradle-versie
  downloadt, zodat iedereen precies hetzelfde bouwt.

### Als je ooit zelf op je computer wilt werken

```
git clone https://github.com/JoranTibor/volume100   # repo downloaden (eenmalig)
git pull                                            # nieuwste wijzigingen ophalen
git status                                          # wat heb ik veranderd?
git add -A                                          # alle wijzigingen klaarzetten
git commit -m "Korte beschrijving"                  # opslaan als commit
git push                                            # naar GitHub sturen
```

Voor Android-werk op je computer installeer je **Android Studio**. Die opent de map en kan de app
direct op een aangesloten telefoon zetten. Dat is niet nodig zolang GitHub voor ons bouwt.

## 2. De reis van code naar telefoon

```
 code aanpassen ──► commit ──► push naar GitHub
                                    │
                                    ▼
                    GitHub Actions start vanzelf (± 3 min)
                      1. rekenkern testen (23 tests)
                      2. APK bouwen
                      3. controleren: geen internetrecht
                                    │
                      groen vinkje ─┴─ rood kruis = iets mislukt,
                                    │  klik erop voor de foutmelding
                                    ▼
                   APK downloaden ──► op telefoon installeren ──► testen
```

## 3. Hoe de app 1%-stappen maakt

Android kent voor muziek maar ongeveer 15 volumestanden. Een app mag alleen tussen die standen
kiezen, niet ertussenin. De truc (bedacht door 32steps en granular-volume, die we crediten):

1. **Kies de systeemstand op of net boven wat je wilt.**
2. **Maak het verschil zachter met een digitaal effect** (`DynamicsProcessing`), dat Android op al
   het geluid van de telefoon laat toepassen.

Jouw Motorola, met de waarden uit jouw toestelcheck:

| Je kiest | Systeemstand | Digitaal effect | Hoe hard t.o.v. 100% |
| --- | --- | --- | --- |
| 100% | 15 | 0 dB | 0 dB |
| 50% | 8 | −1,9 dB | −27,4 dB |
| 37% | 6 | −1,9 dB | −34,6 dB |
| 20% | 3 | 0 dB | −46,3 dB |
| 7% | 2 | −5,5 dB | −57,7 dB |
| 1% | 1 | −4,9 dB | −62,9 dB |

**Decibel (dB)** is de maat voor hardheid. Elke 6 dB minder is ongeveer half zo veel geluidsdruk;
10 dB minder klinkt ongeveer half zo hard. Elke 1% is op jouw telefoon 0,45 tot 0,9 dB: net
hoorbaar, en overal ongeveer even groot. 1% ligt bijna 5 dB onder de zachtste gewone stand.

**Waarom de volgorde telt:** zet je eerst de systeemstand hoger en pas daarna het effect zachter,
dan hoor je heel even een piekje. Daarom: omhoog eerst het effect, omlaag eerst de systeemstand.

**Waarom de toestelcheck:** elke telefoon heeft andere standen. Android kan per stand zeggen hoeveel
dB die is (`getStreamVolumeDb`). Dat meten we, in plaats van te gokken.

## 4. Waar staat wat in de code

| Bestand | Wat het doet |
| --- | --- |
| [`core/.../PercentMapper.kt`](../core/src/main/kotlin/app/volume100/core/PercentMapper.kt) | De rekenkern: percentage → systeemstand + dB. Bovenstaande tabel komt hieruit |
| [`core/.../VolumeCurve.kt`](../core/src/main/kotlin/app/volume100/core/VolumeCurve.kt) | Hoe hard elke systeemstand is |
| [`core/src/test/...`](../core/src/test/kotlin/app/volume100/core/) | De 23 tests van de rekenkern (ook met de echte Motorola-meting), bijv. "elk percentage is harder dan het vorige" |
| [`app/.../audio/VolumeEngine.kt`](../app/src/main/java/app/volume100/audio/VolumeEngine.kt) | Zet stand en effect, en volgt de gewone knoppen |
| [`app/.../audio/DynamicsProcessingEffect.kt`](../app/src/main/java/app/volume100/audio/DynamicsProcessingEffect.kt) | Het digitale volume-effect |
| [`app/.../ui/MainActivity.kt`](../app/src/main/java/app/volume100/ui/MainActivity.kt) | Het instellingenscherm: volume, kaarten, toestelcheck (dimmer en slaaptimer in `DimmerCard.kt` en `SleepCard.kt`) |
| [`app/src/main/AndroidManifest.xml`](../app/src/main/AndroidManifest.xml) | Welke rechten de app vraagt (en dat INTERNET verboden is) |
| [`NOTICE.md`](../NOTICE.md) | Wie we crediten en waarvoor |

Bovenaan elk codebestand staat een `SPDX`-regel (de licentie) en, waar nodig, van wie we het idee
of de code hebben.

## 5. Oefening: zelf iets veranderen

Je verandert de tekst van een knop, direct in de browser, en kijkt hoe GitHub de app opnieuw bouwt.

1. Open [`app/src/main/res/values-nl/strings.xml`](../app/src/main/res/values-nl/strings.xml) op GitHub.
2. Klik rechtsboven op het **potlood** (Edit this file).
3. Verander `Testtoon afspelen` in bijvoorbeeld `Piep aan`.
4. Klik **Commit changes...**. Laat "Commit directly to the main branch" aan en klik nogmaals
   **Commit changes**. Je hebt nu een commit gemaakt én gepusht.
5. Ga naar [Actions](https://github.com/JoranTibor/volume100/actions). Je ziet je commit staan, met
   een geel bolletje (bezig). Klik erop en kijk mee hoe de stappen een voor een groen worden.
6. Na het groene vinkje: download de APK zoals in de testhandleiding (stap 1, via Actions) en
   installeer hem. De knop heet nu anders (op een telefoon in het Nederlands).

Gaat er iets mis, dan is dat niet erg: elke commit kan teruggedraaid worden. Vraag het gewoon in het
project.

**Extra oefening:** maak in stap 3 per ongeluk een fout, bijvoorbeeld haal `</string>` weg. De build
wordt dan rood. Klik op de rode stap en zoek de regel met `error`. Zo lees je een foutmelding.
Herstel het daarna op dezelfde manier.

## 6. Feedback en het dagrapport

- **Issues** zijn de meldingen op GitHub (tabblad *Issues*). Testers kiezen via
  [New issue](https://github.com/JoranTibor/volume100/issues/new/choose) een formulier: *Testverslag*,
  *Fout melden* of *Idee of wens*. Elke nieuwe melding krijgt het label `nieuw` (= nog niet bekeken).
  Let op: issues zijn openbaar.
- **Dagrapport:** elke ochtend rond 09:00 zet een *workflow* (een klein programma dat GitHub zelf
  draait, net als de build) een rapport als reactie onder het issue
  [Dagrapport Volume100](https://github.com/JoranTibor/volume100/issues?q=label%3Adagrapport). Je krijgt
  daar een melding van in de GitHub-app of per mail. Erin: wat er veranderd is, nieuwe feedback en
  hoeveel keer elke testversie gedownload is. Zelf starten: [Actions](https://github.com/JoranTibor/volume100/actions)
  > **Dagrapport** > **Run workflow**.
- De code staat in `.github/workflows/dagrapport.yml` en `.github/scripts/dagrapport.py`. Hij leest
  alleen de repo en schrijft alleen die ene reactie; er gaat niets buiten GitHub.
