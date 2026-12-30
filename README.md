# Engraved Records

Minecraft-Mod fuer **NeoForge 1.21.1**: Brenne deine eigene Musik auf Schallplatten.

> Diese Mod wurde mit KI-Unterstuetzung (Claude von Anthropic) erstellt.

## So funktioniert's

1. **Leere Schallplatte** craften (schwarzer Farbstoff um einen Eisenklumpen).
2. **Plattengraveur** craften und hinstellen, leere Platte hineinlegen (Rechtsklick mit der Platte).
3. Deine Musik als **MP3-Datei** in den Ordner `.minecraft/engraved_records/` legen
   (Knopf "Ordner oeffnen" im Graveur). OGG-Vorbis-Dateien gehen auch.
4. Mit leerer Hand auf den Graveur klicken, Datei auswaehlen, Titel eingeben, **Gravieren**.
5. Platte mit leerer Hand herausnehmen. Sie laeuft in jedem **normalen Plattenspieler**
   oder in der **Musikbox**.

### Musikbox
- Rechtsklick mit gravierter Platte: einlegen. Rechtsklick mit leerer Hand: herausnehmen.
- Schleichen + Rechtsklick: Modus wechseln
  - *Redstone – einmal*: Signal an → spielt einmal, Signal aus → stoppt
  - *Redstone – Schleife*: spielt in Schleife, solange ein Signal anliegt
  - *Immer*: spielt dauerhaft in Schleife
- Notenblock in der Hand + Schleichen + Rechtsklick: Lautstärke (10–100 %, Schritte von 10)
- Komparator: 15 waehrend sie spielt, 1 mit Platte, 0 ohne.
- Spieler, die spaeter dazukommen, hoeren dieselbe Stelle im Lied.

### Platten kopieren und faerben
- **Kopieren:** gravierte Platte + leere Platte ins Craftingfeld. Du bekommst eine Kopie, die Vorlage bleibt liegen.
- **Faerben:** gravierte Platte + Farbstoff faerbt das Etikett (am Item und auf der Platte im Block).
- **Verlorene Platte:** Admins holen sie mit `/engravedrecords give <id>` zurueck (IDs: `/engravedrecords tracks`).

### Automatisierung (Trichter und Item-Rohre)
- Musikbox / Themen-Musikbox: nehmen eine gravierte Platte an. Heraus geht sie erst, wenn sie im Modus
  *Redstone – einmal* zu Ende gespielt hat. Trichter oben + Trichter unten = automatischer Plattenwechsler.
- Graveur / Mikrofon: leere Platte hinein, gravierte heraus. Komparator: 1 = leer, 15 = graviert.

### Menues
- **Graveur:** Suche, Scrollen, **Probehoeren** (▶) vor dem Gravieren, Dateien einfach ins Fenster ziehen.
- **Themen-Musikbox:** Bereiche verschieben, an den Ecken vergroessern, mit dem Mausrad lauter/leiser, mit
  Rechtsklick loeschen; Knoepfe fuer den Modus und ein Regler fuer die Lautstaerke der Box.

### Themen-Musikbox
- Craften: Musikbox + leere Karte.
- Rechtsklick mit **ausgefuellter Karte**: Karte einlegen. Rechtsklick mit gravierter Platte: Platte einlegen.
- Rechtsklick mit leerer Hand: Menue mit der Karte. **Ziehen** mit der Maus zeichnet einen Bereich,
  **Klicken** waehlt einen Bereich aus (Lautstaerke einstellen oder loeschen). Bis zu 16 Bereiche.
- In einem Bereich hoert man die Musik ueberall gleich laut (nicht nur um den Block herum).
  Ueberlappen sich Bereiche, gilt der lauteste; am Rand wird es ueber 6 Bloecke weich leiser.
- Gleiche Modi wie die Musikbox (Redstone einmal / Schleife / immer). Schleichen + Rechtsklick: Platte heraus.
- Hinweis: Die Box muss beim Spieler geladen sein (Sichtweite), sonst hoert er sie nicht.

### Mikrofon (braucht Simple Voice Chat)
- Craften: 3 Eisengitter oben, Eisen + Notenblock + Eisen, Bretter + Redstone + Bretter.
- Leere Platte reinlegen, mit leerer Hand rechtsklicken: Die Aufnahme laeuft (rote Lampe).
- Jetzt ueber [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat) sprechen, singen
  oder Musik machen. Die anderen hoeren dich dabei ganz normal.
- Nochmal rechtsklicken: Die Aufnahme wird geprueft und auf die Platte graviert ("Aufnahme von <Name>").
  Stille am Anfang und Ende wird abgeschnitten. Hoechstens 5 Minuten (einstellbar), gespeichert in voller Qualitaet (48 kHz) und automatisch auf gute Lautstaerke angehoben.
- Ohne Simple Voice Chat funktioniert der Rest der Mod ganz normal, nur das Mikrofon sagt dann Bescheid.

## Modelle und Animationen

Alle Bloecke sind 3D-Modelle mit Animationen (gebaut per Skript in `tools/model/`, siehe dort):

- **Musikbox**: Grammophon mit Messingtrichter. Beim Abspielen dreht sich die Platte, der Tonarm
  schwenkt auf die Platte und wandert im Lauf des Lieds nach innen, aus dem Trichter steigen Noten auf.
- **Themen-Musikbox**: Grammophon mit Weltkugel, die sich beim Abspielen mitdreht.
- **Plattengraveur**: Schneidmaschine. Beim Gravieren dreht sich die Platte schnell und der
  Schneidkopf faehrt ueber die Platte.
- **Mikrofon**: Studio-Mikrofon auf einem Pult. Beim Aufnehmen pulsiert die rote Lampe und die Platte dreht sich.
- **Platten**: echte 3D-Scheiben mit erhabenem Etikett, gravierte Platten glaenzen animiert.

Die beweglichen Teile zeichnet ein BlockEntityRenderer (keine zusaetzliche Bibliothek noetig).

## Server und Sicherheit

- Die Mod muss auf **Server und Client** installiert sein. Jeder Spieler mit der Mod hoert die Lieder.
- Hochgeladene Dateien werden auf dem Server **komplett geprueft**:
  - **MP3**: Tags (ID3, APE, eingebettete Bilder) werden entfernt, der Rest muss aus lueckenlosen
    MPEG-Layer-III-Frames bestehen, und **jeder Frame wird dekodiert**.
  - **OGG**: genau ein Vorbis-Tonstream, jede Seite per Pruefsumme kontrolliert, **jedes Audio-Paket
    wird dekodiert**.
  - Fremde Daten mitten in der Datei fuehren zur Ablehnung. Gespeichert wird eine **neu aufgebaute,
    saubere Datei**, die nur die gepruefen Audiodaten enthaelt.
- Gespeichert wird im Weltordner unter `engravedrecords/<sha256>.ogg` (der Name ist auch bei MP3 so,
  das Format wird am Inhalt erkannt). Clients pruefen beim Download
  die Pruefsumme und speichern die Lieder in `.minecraft/engravedrecords_cache/`.
- Einstellungen in `world/serverconfig/engravedrecords-server.toml`:
  max. Dateigroesse (32 MB), max. Laenge (600 s), Gesamtspeicher (1024 MB),
  Wartezeit zwischen Uploads (10 s), Upload nur fuer Admins (aus), Sendegeschwindigkeit.

## Bauen

```
./gradlew build
```
Das Jar liegt danach in `build/libs/`. GitHub Actions baut bei jedem Push automatisch
(`.github/workflows/build.yml`) und fuehrt die Tests aus.

Veroeffentlichen: Version in `gradle.properties` und `CHANGELOG.md` eintragen und nach `main` mergen.
`.github/workflows/release.yml` legt Tag und GitHub-Release an. Der CurseForge-Upload laeuft zentral ueber das Repo
`curseforge_upload`.

## Lizenz

MIT, siehe `LICENSE`. Die eingebetteten Decoder JOrbis (OGG, JCraft) und JLayer (MP3, JavaZOOM) stehen unter der LGPL,
siehe `src/main/java/io/github/blaublue1303/engravedrecords/thirdparty/README.md`.

## CurseForge

Beschreibung, Logo, Screenshots und Upload-Anleitung liegen in `curseforge/`.
