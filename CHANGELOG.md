# Changelog

## [0.6.0]

Made with the help of AI (Claude by Anthropic).

**New menus** in walnut and brass, using the textures of the mod's blocks (resource packs change both together).

Record engraver:
- Songs as record sleeves with search, mouse wheel and scrollbar.
- A turntable that spins, with the cutting arm following the upload.
- **Listen** to a file before engraving it.
- **Drag and drop** MP3, OGG or WAV files into the window to add them.

Theme music box:
- Larger map. Areas can be **moved**, **resized** at the corners, changed with the **mouse wheel** and deleted with right-click or Delete.
- Coloured chips to pick an area, a tooltip with its size and volume.
- Mode switch with three buttons and a slider for the volume of the box.
- Spinning record with the title, a level meter showing how loud you hear it, and a pulsing marker while the box plays.

## [0.5.0]

Made with the help of AI (Claude by Anthropic).

- A dyed label is now visible on the record inside the music box, theme music box, record engraver and microphone, not only on the item.
- The crafting recipes now unlock in the recipe book (they did not appear there before).
- New admin command `/engravedrecords give <id> [player]`: makes a new record of a stored song, for example when the only one was lost.
- Putting a record into a music box shows "Now Playing" with its title when it starts.

## [0.4.0]

Made with the help of AI (Claude by Anthropic).

**Copy records**
- Engraved record + blank record in a crafting grid gives a copy. The original stays in the grid (like copying a written book). Title, author, custom name and label colour are copied.

**Coloured labels**
- Craft an engraved record with any dye to colour its label, so you can tell your records apart (on the item; the disc spinning inside a block keeps the gold label). Several dyes mix like on leather armour.

**Automation**
- Hoppers, and other mods' item pipes that use the standard NeoForge item interface, work with all four blocks.
- Music box and theme music box: an engraved record can be inserted. It can only be taken out again after it has played through once in "Redstone, once" mode. A hopper above and one below make an automatic record changer. In the loop modes the record stays in.
- Record engraver and microphone: blank records go in, engraved records come out. Comparator output: 1 with a blank record, 15 with an engraved one.
- Note: a hopper that already sits below one of these blocks now takes finished records out.

## [0.3.0]

Made with the help of AI (Claude by Anthropic).

**Music box volume**
- Music box and theme music box have a volume from 10 % to 100 % in steps of 10 %. New boxes start at 100 %.
- Change it: hold a note block, sneak and right-click the box. The new value appears above the hotbar. Each click goes one step up; after 100 % it starts again at 10 %.
- The value is saved with the box and sent to every player. Changes apply while a song is playing.
- The theme music box multiplies the volume of its areas by this value (area volume × box volume).
- Sneak + right-click with an empty hand still changes the mode, and with a record inside it still ejects it. Sneak + right-click with a note block in hand now sets the volume, not the mode or eject.

## [0.2.1]

Made with the help of AI (Claude by Anthropic).

**Models without gaps**
- Music box: the brass horn is rebuilt as a closed, stepped funnel. Before, its rings were open and you could look through the gaps between them.
- Turntables and records (music box, theme music box, record engraver, microphone): the round top and bottom no longer show small holes at the pixelated edge, where you could see through the disc.
- The item models of the music box, theme music box, record engraver and microphone use the same fixed parts.
- No gameplay changes; positions and animations are the same as in 0.2.0.

## [0.2.0]

Made with the help of AI (Claude by Anthropic).

- Works with every NeoForge version for Minecraft 1.21.1 (before: 21.1.219 or newer). CI also builds and tests against the oldest one.
- English mod description in the mod list and English config comments (German kept alongside).
- CurseForge uploads are published as "Release".

**Server performance**
- Songs are read from disk in a background thread before they are sent, not on the server's main thread (no more lag spikes with big files).
- Less bandwidth by default: 2 pieces of 30 KB per tick and player (about 1.2 MB/s, before 4.8 MB/s) and a new total limit for all players together, `sendChunksPerTickTotal` (default 8). Players take turns.
- At most `maxConcurrentUploads` (default 2) uploads at the same time, because each upload reserves its full size in memory.

**Storage**
- New admin commands: `/engravedrecords tracks` lists all stored songs with title, uploader and size; `/engravedrecords delete <id>` deletes one (click an entry in the list).
- Optional storage limit per player, `maxStorageMegabytesPerPlayer` (default 0 = off, operators are exempt).
- The client cache `.minecraft/engravedrecords_cache` is limited to 512 MB by default (client config `maxCacheMegabytes`). The songs not played for the longest time are deleted first and downloaded again when needed.

**Compatibility and small things**
- Engraved records are in the item tag `c:music_discs`, so other mods (shelves, sorters, disc holders) treat them as music discs.
- The engraver hint mentions all supported formats (MP3, OGG, WAV).
- Microphone recordings are titled in the language of the recording player ("Recording by …" / "Aufnahme von …") instead of always German. The config value `recordingTitle` still overrides it.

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
