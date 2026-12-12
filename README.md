# Engraved Records

Minecraft-Mod fuer **NeoForge 1.21.1**: Brenne deine eigene Musik auf Schallplatten.

> Diese Mod wurde mit KI-Unterstuetzung (Claude von Anthropic) erstellt.

## So funktioniert's

1. **Leere Schallplatte** craften (schwarzer Farbstoff um einen Eisenklumpen).
2. **Plattengraveur** craften und hinstellen, leere Platte hineinlegen (Rechtsklick mit der Platte).
3. Deine Musik als **OGG-Datei** in den Ordner `.minecraft/engraved_records/` legen
   (Knopf "Ordner oeffnen" im Graveur). MP3 & Co. vorher umwandeln, z. B. mit Audacity
   (Exportieren → OGG Vorbis).
4. Mit leerer Hand auf den Graveur klicken, Datei auswaehlen, Titel eingeben, **Gravieren**.
5. Platte mit leerer Hand herausnehmen. Sie laeuft in jedem **normalen Plattenspieler**
   oder in der **Musikbox**.

### Musikbox
- Rechtsklick mit gravierter Platte: einlegen. Rechtsklick mit leerer Hand: herausnehmen.
- Schleichen + Rechtsklick: Modus wechseln
  - *Redstone – einmal*: Signal an → spielt einmal, Signal aus → stoppt
  - *Redstone – Schleife*: spielt in Schleife, solange ein Signal anliegt
  - *Immer*: spielt dauerhaft in Schleife
- Komparator: 15 waehrend sie spielt, 1 mit Platte, 0 ohne.
- Spieler, die spaeter dazukommen, hoeren dieselbe Stelle im Lied.

## Server und Sicherheit

- Die Mod muss auf **Server und Client** installiert sein. Jeder Spieler mit der Mod hoert die Lieder.
- Hochgeladene Dateien werden auf dem Server **komplett geprueft**: Es muss eine Ogg-Datei mit genau
  einem Vorbis-Tonstream sein, jede Seite wird per Pruefsumme kontrolliert und **jedes Audio-Paket
  wird dekodiert**. Zusaetzliche Daten, Bilder, Metadaten oder weitere Streams fuehren zur Ablehnung
  bzw. werden entfernt: gespeichert wird eine **neu aufgebaute, saubere Datei**.
- Gespeichert wird im Weltordner unter `engravedrecords/<sha256>.ogg`. Clients pruefen beim Download
  die Pruefsumme und speichern die Lieder in `.minecraft/engravedrecords_cache/`.
- Einstellungen in `world/serverconfig/engravedrecords-server.toml`:
  max. Dateigroesse (8 MB), max. Laenge (600 s), Gesamtspeicher (1024 MB),
  Wartezeit zwischen Uploads (10 s), Upload nur fuer Admins (aus), Sendegeschwindigkeit.

## Bauen

```
./gradlew build
```
Das Jar liegt danach in `build/libs/`. GitHub Actions baut bei jedem Push automatisch
(`.github/workflows/build.yml`) und fuehrt die Tests aus.

Veroeffentlichen: Version in `gradle.properties` und `CHANGELOG.md` eintragen, Tag `v0.1.0` pushen
→ `.github/workflows/release.yml` (braucht Secret `CURSEFORGE_TOKEN` und `curseforge_project_id`).

## Lizenz

MIT, siehe `LICENSE`. Der eingebettete Ogg-Vorbis-Decoder JOrbis (JCraft) steht unter der LGPL,
siehe `src/main/java/io/github/blaublue1303/engravedrecords/thirdparty/README.md`.
