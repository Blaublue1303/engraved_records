# Eingebetteter Code: JOrbis

Dieser Ordner enthaelt **JOrbis 0.0.17** von JCraft, Inc. (http://www.jcraft.com/jorbis/),
einen Ogg-Vorbis-Decoder in reinem Java. Quelle: `org.jcraft:jorbis:0.0.17` (Maven Central, sources-Jar).

Lizenz: **GNU Library General Public License, Version 2 oder spaeter** (LGPL), siehe die Kopfzeilen
der Dateien und https://www.gnu.org/licenses/old-licenses/lgpl-2.0.html.
Der Rest der Mod steht unter MIT.

Aenderungen gegenueber dem Original:
- Pakete umbenannt von `com.jcraft.jogg`/`com.jcraft.jorbis` nach
  `io.github.blaublue1303.engravedrecords.thirdparty.jogg`/`.jorbis`, damit es keinen Konflikt mit
  dem JOrbis gibt, das der Minecraft-Client selbst mitbringt (auf reinen Servern fehlt es).
- `VorbisFile.java` entfernt (nicht benoetigt).
