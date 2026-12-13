# CurseForge-Upload Engraved Records: Schritt für Schritt

## 1. Projekt anlegen (einmalig, nur du kannst das)

https://authors.curseforge.com → **Create Project** → Minecraft → Mods.

| Feld | Wert |
|---|---|
| Name | `Engraved Records` |
| Summary | `Burn your own MP3s onto vinyl records: engraver, redstone music box, area-based theme music box and a Simple Voice Chat microphone.` |
| Description | Inhalt von `curseforge/description.md` (Editor auf Markdown stellen) |
| Logo | `curseforge/logo.png` (400×400) |
| Main Category | **Cosmetic** (alternativ „Miscellaneous“) |
| Weitere Kategorien | Redstone, Utility & QoL, Server Utility nach Wunsch |
| License | MIT |
| KI-Hinweis | Steht oben in `description.md`. Falls CurseForge fragt, ob KI genutzt wurde: **Ja**. |
| Source URL | `https://github.com/Blaublue1303/engraved_records` |
| Issues URL | `https://github.com/Blaublue1303/engraved_records/issues` |

Bilder (Tab „Images“): alle Dateien aus `curseforge/screenshots/` und `curseforge/model-preview.png`.

## 2. Erste Datei hochladen

| Feld | Wert |
|---|---|
| Datei | `engraved-records-neoforge-1.21.1-0.1.0.jar` (aus `build/libs` bzw. dem GitHub-Build) |
| Display name | `Engraved Records 0.1.0 (NeoForge 1.21.1)` |
| Release Type | Release (oder Beta) |
| Game Version | 1.21.1, NeoForge, Java 21, Client + Server |
| Relations | Simple Voice Chat: **Optional Dependency** |
| Changelog | siehe `/mnt/project-files/curseforge-upload/UPLOAD-engraved-records-0.1.0.md` |

## 3. Spätere Versionen automatisch

1. Projekt-ID in `gradle.properties` bei `curseforge_project_id` eintragen.
2. Im Author-Portal unter **API Tokens** einen Token erzeugen.
3. Im GitHub-Repo unter Settings → Secrets and variables → Actions das Secret `CURSEFORGE_TOKEN` anlegen.
4. `mod_version` erhöhen, Abschnitt in `CHANGELOG.md` ergänzen, committen, Tag `v<Version>` pushen.
