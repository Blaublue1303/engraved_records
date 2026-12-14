# Changelog

## [0.1.0] - unveroeffentlicht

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
  Noten steigen auf. Platten sind als Items echte 3D-Scheiben, gravierte Platten glaenzen animiert.
