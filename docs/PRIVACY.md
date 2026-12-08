# Privacy-bewaking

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
stapgrootte). Niet in een cloudback-up en niet meegekopieerd naar een nieuwe telefoon
([`data_extraction_rules.xml`](../app/src/main/res/xml/data_extraction_rules.xml)).

## Nog te doen vóór de repo openbaar wordt

De testsleutel `app/debug.keystore` staat in de repo (wachtwoord `android`). Wie hem heeft, kan
een APK maken die Android als update van Volume100 ziet. Vóór de eerste openbare release komt er
een eigen releasesleutel die alleen bij JT staat en nooit in de repo.
