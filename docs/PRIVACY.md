# Privacy-bewaking

*[English version](en/PRIVACY.md)*

Volume100 belooft: geen internet, niets wegsturen, alleen eigen instellingen op de telefoon.
Deze belofte wordt bij **elke build** automatisch gecontroleerd door GitHub (de CI). Als er
iets bijkomt dat niet is afgesproken, wordt de build rood en komt er geen APK.

## Wat de CI controleert

| Controle | Lijst met wat mag | Wat het tegenhoudt |
|---|---|---|
| Toestemmingen in de APK | [`.github/privacy/allowed-permissions.txt`](../.github/privacy/allowed-permissions.txt) | internet, contacten, locatie, microfoon... ook als een bibliotheek erom vraagt |
| Onderdelen die andere apps kunnen starten | [`.github/privacy/allowed-exported.txt`](../.github/privacy/allowed-exported.txt) | een nieuwe "deur" in de app waar andere apps doorheen kunnen |
| Toegankelijkheidsdienst | in [het controlescript](../.github/scripts/check_apk_privacy.py) | schermtekst lezen, gebaren uitvoeren, schermafbeeldingen: alleen toetsen filteren mag |
| Bibliotheken | [`.github/privacy/allowed-dependency-groups.txt`](../.github/privacy/allowed-dependency-groups.txt) | analytics, reclame, crashrapporteurs van andere makers |
| Emoji-lettertype van Google | in het controlescript | de app vraagt Google Play-diensten niets |
| Gradle en GitHub Actions | vaste versies (SHA, controlegetal) | ongemerkt verwisselde bouwgereedschappen |

**Een regel aan een van die lijsten toevoegen is een privacybesluit.** Dat gebeurt alleen na
overleg met JT, en de reden staat erbij.

## Wat er op de telefoon bewaard wordt

Alleen de instellingen van de app zelf (volume-%, aan/uit-schakelaars, plek van de zwevende knop,
stapgrootte, dimmer- en timerinstellingen). Met de **Mixer per app** ook de pakketnaam (bijv. `com.spotify.music`) van elke app
waarvan je de schuif verschuift, met die stand; schuif terug naar 100% en hij is weer weg. Welke apps
er spelen leest de app uit de aanmelding die die apps zelf naar Android sturen; dat wordt niet bewaard.
Per geluidsuitgang wordt het laatste percentage onthouden, met de naam die Android aan die uitgang
geeft (bijv. "JBL Flip 5"); hooguit 20 apparaten. Niet in een cloudback-up en niet meegekopieerd naar een nieuwe telefoon
([`data_extraction_rules.xml`](../app/src/main/res/xml/data_extraction_rules.xml)).

## Sleutels (ondertekening)

- **Testsleutel**: ondertekent de testversies (debug). Staat alleen op JT's pc en als GitHub-geheim
  (`TEST_KEYSTORE_BASE64`, `TEST_KEYSTORE_PASSWORD`), nooit in de repo. Tot 8 december 2026 stond er
  een openbare testsleutel in de repo (`app/debug.keystore`, wachtwoord `android`); die staat nog in
  de oude geschiedenis, maar geen enkele uitgedeelde versie gebruikt hem meer, dus er valt niets
  mee na te maken.
- **Uploadsleutel** (Play Store): komt na de Play-verificatie, ook alleen bij JT en als GitHub-geheim.
