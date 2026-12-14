# Changelog

## [Unreleased]

- Works with every NeoForge version for Minecraft 1.21.1 (before: 21.1.219 or newer). CI also builds and tests against the oldest one.
- English mod description in the mod list and English config comments (German kept alongside).
- CurseForge uploads are published as "Release".

## [0.1.0] - 2026-12-13

Erste Version. Erstellt mit KI-Unterstuetzung (Claude von Anthropic).

- Leere Schallplatte, gravierte Schallplatte
- Plattengraveur: eigene MP3-Dateien (oder OGG) aus `.minecraft/engraved_records/` auf eine Platte brennen
- Gravierte Platten laufen im normalen Plattenspieler (inkl. Trichter, Komparator)
- Musikbox mit drei Modi: Redstone einmal, Redstone Schleife, immer Schleife
- Themen-Musikbox: Bereiche auf einer Karte einzeichnen, Lautstaerke pro Bereich, ueberall im Bereich hoerbar
- Mikrofon: per Simple Voice Chat (optional) etwas aufnehmen und direkt auf eine Platte gravieren
- WAV-Dateien (16 Bit) werden auch unterstuetzt
- Server prueft jede Datei komplett (jedes Audio-Paket wird dekodiert), entfernt Metadaten und
  baut eine saubere Datei; Limits fuer Groesse, Laenge, Gesamtspeicher und Wartezeit einstellbar
- Lieder werden auf dem Server gespeichert und automatisch an alle Spieler mit der Mod verteilt
- Alle Bloecke als animierte 3D-Modelle: Musikbox als Grammophon mit Messingtrichter, Themen-Musikbox
  mit drehendem Globus, Plattengraveur als Schneidmaschine mit fahrendem Schneidkopf, Mikrofon-Pult mit
  pulsierender Aufnahmelampe. Plattenteller drehen sich, der Tonarm wandert waehrend des Lieds nach innen,
  Noten steigen auf. Runde Teile sind 16-eckig und hoeher aufgeloest (glatter).
- Platten sehen als Items aus wie die Vanilla-Schallplatten; alle Items stehen im Kreativmenue
  direkt hinter den Vanilla-Schallplatten (Werkzeuge & Hilfsmittel)
- Lautstaerke wird angeglichen: leise Lieder bis 4-fach lauter, ohne Uebersteuern
- Mikrofon: bis 5 Minuten, volle Qualitaet (48 kHz), Aufnahme wird automatisch normalisiert
- Maximale Dateigroesse 32 MB (vorher 8 MB)
