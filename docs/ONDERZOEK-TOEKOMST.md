# Onderzoek: blijft dit werken op nieuwe Android-versies?

8 december 2026.

## Kort antwoord

Het "verouderd"-bericht is minder dramatisch dan het klinkt. Google noemt het effect op **al het geluid
tegelijk** (sessie 0) al **sinds ongeveer 2011** verouderd, en het werkt nog steeds bij vrijwel alle
bekende apps (32steps, granular-volume, Wavelet, Precise Volume). Android 16 zet die oude waarschuwing
nu alleen in het logboek.

Toch is er reden om op te letten: gebruikers van equalizer-apps melden dat op **Android 17 op sommige
Pixels** het globale effect niets meer doet, terwijl het op andere toestellen met dezelfde versie wel
werkt. De oorzaak is niet bevestigd.

Daarom heeft de app nu **twee methodes** plus een veilige terugval.

## De opties die bestaan

| Methode | Hoe | Werkt met | Nadeel | Status in de app |
| --- | --- | --- | --- | --- |
| **1. Alles tegelijk** (sessie 0) | Eén DynamicsProcessing-effect op de totale uitvoer | Alle apps | Officieel "verouderd"; mogelijk problemen op sommige Android 17-toestellen | Standaard |
| **2. Per app** (officiële route) | Muziekapps melden hun geluidssessie aan (`ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION`); wij zetten op elke sessie een eigen effect | Apps die zich aanmelden: Spotify, Poweramp, de meeste muziekspelers | YouTube, Chrome en veel video-apps melden zich niet aan; sessies die al liepen voordat de dienst startte worden gemist | Nieuw, keuze in de app |
| **3. Sessies opzoeken via adb-recht** | Met het `DUMP`-recht (eenmalig via adb te geven) leest de app welke sessies spelen, ook van apps die zich niet aanmelden | Bijna alle apps, behalve YouTube | Gebruiker moet een adb-commando uitvoeren; niet geschikt voor gewone gebruikers | Idee voor later (Wavelet doet dit) |
| **4. Terugval: hele stappen** | Alleen de 15 systeemstappen | Altijd | Geen 1%-stappen meer | Gebeurt vanzelf als geen effect werkt |

Wat **niet** kan voor een gewone app (bekeken en afgevallen):
- Android's nieuwe apparaatvolume-API's (`setDeviceVolume`) zijn alleen voor systeem-apps.
- Geluid van andere apps opnemen en zachter afspelen (`AudioPlaybackCapture`) vraagt elke keer toestemming, veel apps blokkeren het, en het is slecht voor privacy.
- Meer systeemstappen instellen kan alleen met root.

## Advies

1. Laat **"Alles tegelijk"** de standaard: het werkt op jouw Motorola met Android 16, met alle apps.
2. Werkt het na een Android-update niet meer, kies dan in de app **"Per app"**. Voor muziek-apps blijven
   de fijne stappen dan werken.
3. Test elke nieuwe Android-versie met de testtoon (zie de testhandleiding). De stresstest via adb
   controleert dat de app goed rekent; of het effect echt hoorbaar werkt, kan alleen een oor (of een
   meting) vaststellen.

## Bronnen

- [Android-broncode AudioEffect: "session 0 is deprecated"](https://github.com/aosp-mirror/platform_frameworks_base/blob/master/media/java/android/media/audiofx/AudioEffect.java)
- [Esper: waarom equalizer-apps op Android inconsistent zijn](https://blog.esper.io/android-equalizer-apps-inconsistent/)
- [Equalizer314 issue 74: effecten werken niet op Android 17 (Pixel 10a)](https://github.com/bearinmindcat/Equalizer314/issues/74)
- [Equalizer314 issue 47: effect verliest controle bij app-wissel](https://github.com/bearinmindcat/Equalizer314/issues/47)
- [Stack Overflow-archief: voorkeursmanier voor een globaal effect](https://kiwix.lema.org/stackoverflow.com_en_all_2023-11/questions/9404776/preferred-way-to-attach-audioeffect-to-global-mix)
- 32steps `AudioSessionReceiver.kt` (MIT): voorbeeld van de per-app-route
