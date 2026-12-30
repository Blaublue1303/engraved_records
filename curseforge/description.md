# Engraved Records

> **AI disclosure:** This mod was created with the help of AI (Claude by Anthropic). The code, 3D models, textures, logo and this description were generated with AI assistance and reviewed and published by Blaublue1303.

**Burn your own music onto vinyl records. Play it in a jukebox, a redstone music box, a theme music box that fills whole areas of your map, or record your own voice with a microphone.**

![Engraved Records](https://raw.githubusercontent.com/Blaublue1303/engraved_records/main/curseforge/model-preview.png)

## Features

- **Looks like vanilla.** Records are flat items like the vanilla music discs, and everything sits right next to the music discs in the creative menu (Tools & Utilities).
- **Blank Record + Record Engraver.** Put your own **MP3** files (OGG and 16-bit WAV work too) into `.minecraft/engraved_records/`, open the engraver, pick a file, give it a title and press *Engrave*.
- **Works in the vanilla Jukebox**, including hoppers and comparators.
- **Music Box** (a gramophone with a brass horn) with three modes: *Redstone, once*, *Redstone, loop* and *Always loop*. Players who join later hear the same spot in the song.
- **Copy your records.** Engraved record + blank record = a copy; the original stays in the crafting grid.
- **Coloured labels.** Craft a record with any dye to tell your songs apart; the colour also shows on the record inside the blocks.
- **Lost a record?** Admins can get a stored song back with `/engravedrecords give`.
- **Automation.** Hoppers and item pipes work with all blocks. A hopper above and below a music box makes an automatic record changer ("Redstone, once" mode).
- **Menus in walnut and brass.** Listen to a song before engraving it, drag files into the window, move and resize the areas on the map.
- **Theme Music Box.** Insert a filled map and **draw areas on it** (up to 16). Inside an area the music is equally loud everywhere, each area has its own volume, and the sound fades out smoothly over 6 blocks at the edge. Perfect for town, base or boss-room themes.
- **Microphone** (optional, needs [Simple Voice Chat](https://www.curseforge.com/minecraft/mc-mods/simple-voice-chat)). Put a blank record in, right-click and sing, talk or play music over voice chat. Right-click again and the recording is engraved onto the record (up to 5 minutes, configurable, full 48 kHz quality).
- **Animated 3D models.** Spinning platters, a tone arm that moves inwards during the song, rising notes, a turning globe on the theme box, a moving cutting head on the engraver and a pulsing recording light on the microphone. No extra library needed.
- **Even loudness.** Quiet songs are automatically raised (up to 4×) without clipping, so every record plays at a good volume. Files up to 32 MB (a 5-minute song in the best MP3 quality fits easily).
- **Multiplayer ready.** Songs are stored on the server and sent automatically to every player who has the mod.

![Music Box animation](https://raw.githubusercontent.com/Blaublue1303/engraved_records/main/curseforge/music-box-animation.gif)

## Safe uploads

Every uploaded file is **fully checked on the server**: tags and embedded pictures are removed, **every single audio frame is decoded**, and foreign data inside the file leads to rejection. Only a freshly rebuilt, clean file is stored. Server owners can set the max file size, max song length, total storage, upload cooldown and "operators only" in `serverconfig/engravedrecords-server.toml`.

## Recipes

| Item | Recipe |
|---|---|
| Blank Record | 4 black dye around an iron nugget |
| Record Engraver | iron ingot, amethyst shard, iron ingot / plank, note block, plank / 3 planks |
| Music Box | plank, redstone, plank / plank, jukebox, plank / plank, note block, plank |
| Theme Music Box | Music Box + Map (shapeless) |
| Microphone | 3 iron bars / iron ingot, note block, iron ingot / plank, redstone, plank |

## Requirements

- Minecraft 1.21.1, any NeoForge 21.1 version
- [Simple Voice Chat](https://www.curseforge.com/minecraft/mc-mods/simple-voice-chat) (optional, only for the microphone)

Install on **both client and server**.

---

## Deutsch

> **KI-Hinweis:** Diese Mod wurde mit KI-Unterstützung (Claude von Anthropic) erstellt: Code, 3D-Modelle, Texturen, Logo und Beschreibung.

Brenne deine eigene Musik auf Schallplatten: MP3-Dateien in `.minecraft/engraved_records/` legen, im **Plattengraveur** auf eine leere Platte gravieren und im normalen Plattenspieler, in der **Musikbox** (Redstone einmal, Redstone Schleife, immer) oder in der **Themen-Musikbox** abspielen. Bei der Themen-Musikbox zeichnest du Bereiche auf einer Karte ein, in denen die Musik überall gleich laut ist. Mit dem **Mikrofon** (braucht Simple Voice Chat) nimmst du dich selbst auf. Alle Blöcke sind animierte 3D-Modelle. Der Server prüft jede Datei komplett und verteilt die Lieder an alle Spieler.

## Links

- Source code and issues: https://github.com/Blaublue1303/engraved_records
- License: MIT. Embedded decoders JOrbis (JCraft) and JLayer (JavaZOOM) are LGPL.
- Made with AI assistance (Claude by Anthropic).
