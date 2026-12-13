# Modell- und Textur-Werkzeuge

Mit diesen Skripten wurden alle Block- und Item-Modelle, Texturen und Vorschaubilder von
Engraved Records erzeugt (mit KI-Unterstützung, Claude von Anthropic). Python 3 mit Pillow und NumPy.

```
cd tools/model
python3 textures.py tex        # Texturen nach tex/block und tex/item
python3 model.py models        # Modelle nach models/block und models/item
python3 preview.py all         # Uebersicht preview.png
python3 gif.py                 # animierte Vorschau-GIFs
```

Danach `tex/*` nach `src/main/resources/assets/engravedrecords/textures/` und `models/*` nach
`.../models/` kopieren.

- `model.py`: jeder Block hat einen festen Teil (normales Blockmodell) und bewegliche Teile
  (`*_platter`, `record_disc`, `tonearm`, `globe`, `record_engraver_carriage`). Die beweglichen Teile
  zeichnen im Spiel die Renderer in `client/render/`. Die Positionen (Tellermitte, Tonarm-Drehpunkt usw.)
  muessen in Python und Java gleich sein.
- `render.py`: kleiner Software-Renderer fuer Blockmodelle (nur fuer Vorschaubilder).
- `preview.py`: setzt die Teile wie im Spiel zusammen und animiert sie.
