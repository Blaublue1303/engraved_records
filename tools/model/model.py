# Baut alle Block- und Item-Modelle von Engraved Records als JSON (mit KI-Unterstuetzung, Claude von Anthropic).
# Aufruf: python3 model.py <ausgabeordner>     -> <ordner>/block/*.json, <ordner>/item/*.json
#
# Jeder Block besteht aus einem festen Teil (normales Blockmodell) und beweglichen Teilen
# (Plattenteller, Platte, Tonarm, Globus, Schneidkopf). Die beweglichen Teile sind eigene Modelle,
# die im Spiel ein BlockEntityRenderer dreht oder verschiebt. Das Item-Modell ist alles zusammen.
import json, math, os, sys

FACES = ('north', 'south', 'east', 'west', 'up', 'down')

def box(name, f, t, tex, uv=None, faces=FACES, rot=None):
    e = {"name": name, "from": [round(v, 4) for v in f], "to": [round(v, 4) for v in t], "faces": {}}
    for d in faces:
        tx = tex.get(d) if isinstance(tex, dict) else tex
        if tx is None: continue
        fc = {"texture": tx}
        if uv is not None:
            u = uv.get(d) if isinstance(uv, dict) else uv
            if u is not None: fc["uv"] = u
        e["faces"][d] = fc
    if rot: e["rotation"] = rot
    return e

FULL = [0, 0, 16, 16]

def disc_y(name, cx, cz, y0, y1, r, top, side, bottom=None):
    """Runde Scheibe (liegend): Deckflaeche mit runder Textur, Rand als Achteck"""
    els = [box(name, (cx - r, y0, cz - r), (cx + r, y1, cz + r), {'up': top, 'down': bottom or top},
               uv={'up': FULL, 'down': FULL}, faces=('up', 'down'))]
    # Rand als 16-Eck (Minecraft erlaubt nur Drehungen in 22,5-Grad-Schritten)
    a = r * 0.98; s = a * math.tan(math.radians(11.25))
    for ang in (0, 22.5, 45, -22.5):
        rot = {"angle": ang, "axis": "y", "origin": [cx, y0, cz]} if ang else None
        els.append(box(name + "_rim", (cx - a, y0, cz - s), (cx + a, y1, cz + s), side,
                       uv=[0, 0, 2 * s, y1 - y0], faces=('east', 'west'), rot=rot))
        els.append(box(name + "_rim", (cx - s, y0, cz - a), (cx + s, y1, cz + a), side,
                       uv=[0, 0, 2 * s, y1 - y0], faces=('north', 'south'), rot=rot))
    # Fuellflaechen knapp unter der Deckflaeche (und ueber der Unterseite): Die runde Textur ist
    # am Rand pixelig; wo sie durchsichtig ist, sieht man jetzt die Randfarbe statt durch die Scheibe.
    # Die acht Streifen haben denselben Grundriss wie die Randstuecke und ergeben zusammen genau das 16-Eck.
    k = 0
    for ang in (0, 22.5, 45, -22.5):
        rot = {"angle": ang, "axis": "y", "origin": [cx, y0, cz]} if ang else None
        for (hx, hz) in ((a, s), (s, a)):
            k += 1
            e = 0.01 * k
            els.append(box(name + "_fill", (cx - hx, y1 - e, cz - hz), (cx + hx, y1 - e, cz + hz), {'up': side},
                           uv=[0, 0, 2, 2], faces=('up',), rot=rot))
            els.append(box(name + "_fill", (cx - hx, y0 + e, cz - hz), (cx + hx, y0 + e, cz + hz), {'down': side},
                           uv=[0, 0, 2, 2], faces=('down',), rot=rot))
    return els

def disc_z(name, cx, cy, z0, z1, r, face, side):
    """Runde Scheibe (stehend, fuer die Platten-Items)"""
    els = [box(name, (cx - r, cy - r, z0), (cx + r, cy + r, z1), {'north': face, 'south': face},
               uv={'north': [16, 0, 0, 16], 'south': FULL}, faces=('north', 'south'))]
    a = r * 0.96; s = a * math.tan(math.radians(22.5))
    for ang in (0, 45):
        rot = {"angle": ang, "axis": "z", "origin": [cx, cy, z0]} if ang else None
        els.append(box(name + "_rim", (cx - a, cy - s, z0), (cx + a, cy + s, z1), side,
                       uv=[0, 0, z1 - z0, 2 * s], faces=('east', 'west'), rot=rot))
        els.append(box(name + "_rim", (cx - s, cy - a, z0), (cx + s, cy + a, z1), side,
                       uv=[0, 0, 2 * s, z1 - z0], faces=('up', 'down'), rot=rot))
    return els

# ------------------------------------------------------------------ Grammophon-Gehaeuse (Musikbox + Themen-Box)
PLATTER_C = (8.5, 7.5)      # Mitte des Plattentellers (x, z)
PLATTER_R = 5.25
TONEARM_PIVOT = (14, 13.5)

def cabinet(front):
    els = []
    els.append(box("plinth", (0, 0, 0), (16, 1, 16),
                   {'north': '#trim', 'south': '#trim', 'east': '#trim', 'west': '#trim', 'down': '#wood', 'up': '#wood'},
                   uv={'north': [0, 12, 16, 13], 'south': [0, 12, 16, 13], 'east': [0, 12, 16, 13], 'west': [0, 12, 16, 13],
                       'up': FULL, 'down': FULL}))
    els.append(box("body", (1, 1, 1), (15, 7, 15),
                   {'north': front, 'south': '#side', 'east': '#side', 'west': '#side', 'down': '#wood'},
                   uv={'north': [1, 5, 15, 11], 'south': [1, 5, 15, 11], 'east': [1, 5, 15, 11], 'west': [1, 5, 15, 11],
                       'down': [1, 1, 15, 15]}, faces=('north', 'south', 'east', 'west', 'down')))
    # Front: Gitter bekommt die volle Textur auf eine eigene, minimal vorstehende Flaeche
    els.append(box("front_panel", (2, 1.5, 0.9), (14, 6.5, 1), {'north': front}, uv={'north': [2, 3.5, 14, 12.5]}, faces=('north',)))
    els.append(box("lid", (0.5, 7, 0.5), (15.5, 8, 15.5),
                   {'north': '#trim', 'south': '#trim', 'east': '#trim', 'west': '#trim', 'up': '#lid', 'down': '#wood'},
                   uv={'north': [0, 1, 16, 2], 'south': [0, 1, 16, 2], 'east': [0, 1, 16, 2], 'west': [0, 1, 16, 2],
                       'up': FULL, 'down': FULL}))
    # Fuesse
    for (x, z) in ((0.5, 0.5), (13.5, 0.5), (0.5, 13.5), (13.5, 13.5)):
        els.append(box("foot", (x, 0, z), (x + 2, 1.2, z + 2), '#brass', uv=[0, 0, 2, 2]))
    # Lager unter dem Teller
    cx, cz = PLATTER_C
    els.append(box("bearing", (cx - 1.5, 8, cz - 1.5), (cx + 1.5, 8.4, cz + 1.5), '#brass', uv=[0, 0, 3, 3]))
    return els

def tonearm_base():
    px, pz = TONEARM_PIVOT
    return [box("tonearm_post", (px - 1, 8, pz - 1), (px + 1, 10, pz + 1), '#brass', uv=[0, 0, 2, 2]),
            box("tonearm_cap", (px - 0.6, 10, pz - 0.6), (px + 0.6, 10.4, pz + 0.6), '#chrome', uv=[0, 0, 1, 1])]

def horn():
    """Messingtrichter: senkrechtes Rohr, dann ein geschlossener Stufentrichter, der nach vorne oben zeigt.
    Jede Stufe ist ein Ring aus vier Platten; zwischen zwei Stufen schliesst ein flacher Kragen
    die Stufe, damit nirgends ein Spalt bleibt (bis 0.2.0 waren die Ringe offen)."""
    els = []
    ox, oy, oz = 4, 14, 13.5
    els.append(box("horn_neck", (ox - 1, 8, oz - 1), (ox + 1, 12, oz + 1), '#brass', uv=[0, 0, 2, 4]))
    els.append(box("horn_elbow", (ox - 1.5, 11.5, oz - 1.5), (ox + 1.5, 14.5, oz + 1.5), '#brass', uv=[0, 0, 3, 3]))
    rot = {"angle": -45, "axis": "x", "origin": [ox, oy, oz]}
    th = 0.5
    # (Beginn entlang der Trichterachse, halbe Innenweite); jede Stufe reicht bis zum Beginn der naechsten
    segs = [(0.0, 1.0), (2.0, 1.5), (3.5, 2.1), (4.8, 2.8), (5.9, 3.6)]
    mouth = 7.0
    o, i_ = '#brass', '#horn'
    def ring(name, y0, y1, hin, hout, inner_tex, faces_end):
        """vier Platten um die Achse; Innenweite hin, Aussenweite hout"""
        w = hout - hin
        out = []
        ends = {d: o for d in faces_end}
        uv_side = [0, 0, 2 * hout, y1 - y0]
        uv_end = [0, 0, 2 * hout, w]
        # West/Ost ueber die volle Tiefe, Nord/Sued dazwischen: die Ecken sind dicht
        out.append(box(name + "_w", (ox - hout, y0, oz - hout), (ox - hin, y1, oz + hout),
                       dict({'west': o, 'east': inner_tex, 'north': o, 'south': o}, **ends),
                       uv={'west': uv_side, 'east': uv_side, 'north': [0, 0, w, y1 - y0], 'south': [0, 0, w, y1 - y0],
                           'up': uv_end, 'down': uv_end}, rot=rot))
        out.append(box(name + "_e", (ox + hin, y0, oz - hout), (ox + hout, y1, oz + hout),
                       dict({'east': o, 'west': inner_tex, 'north': o, 'south': o}, **ends),
                       uv={'east': uv_side, 'west': uv_side, 'north': [0, 0, w, y1 - y0], 'south': [0, 0, w, y1 - y0],
                           'up': uv_end, 'down': uv_end}, rot=rot))
        out.append(box(name + "_n", (ox - hin, y0, oz - hout), (ox + hin, y1, oz - hin),
                       dict({'north': o, 'south': inner_tex}, **ends),
                       uv={'north': uv_side, 'south': uv_side, 'up': uv_end, 'down': uv_end}, rot=rot,
                       faces=('north', 'south', 'up', 'down')))
        out.append(box(name + "_s", (ox - hin, y0, oz + hin), (ox + hin, y1, oz + hout),
                       dict({'south': o, 'north': inner_tex}, **ends),
                       uv={'south': uv_side, 'north': uv_side, 'up': uv_end, 'down': uv_end}, rot=rot,
                       faces=('north', 'south', 'up', 'down')))
        return out
    for k, (t, h) in enumerate(segs):
        t_next = segs[k + 1][0] if k + 1 < len(segs) else mouth
        y0, y1 = oy + t, oy + t_next
        last = k + 1 == len(segs)
        if k == 0:
            els += ring("horn%d" % k, y0, y1, h, h + th, i_, ('down',) + (('up',) if last else ()))
        else:
            hp = segs[k - 1][1]
            # Kragen: schliesst die Stufe von der alten auf die neue Weite
            collar = ring("horn%d_collar" % k, y0, y0 + th, hp, h + th, i_, ('down', 'up'))
            for e in collar:
                e["faces"]["up"]["texture"] = i_      # Stufe innen: dunkle Trichterfarbe
            els += collar
            els += ring("horn%d" % k, y0 + th, y1, h, h + th, i_, ('up',) if last else ())
    # dunkler Boden im Trichter, damit er hohl aussieht
    els.append(box("horn_back", (ox - 1, oy + 0.4, oz - 1), (ox + 1, oy + 0.5, oz + 1), {'up': '#horn'},
                   uv=[0, 8, 2, 10], faces=('up',), rot=rot))
    return els

def globe_stand():
    els = []
    gx, gy, gz = GLOBE_C
    els.append(box("globe_base", (gx - 2, 8, gz - 2), (gx + 2, 8.6, gz + 2), '#brass', uv=[0, 0, 4, 4]))
    els.append(box("globe_pole", (gx - 0.3, 8.6, gz - 0.3), (gx + 0.3, gy - 2.4, gz + 0.3), '#brass', uv=[0, 0, 1, 4]))
    # Meridian-Ring (Messing) in der Ebene x = gx
    R, w = 3.1, 0.5
    for ang in (0, 45, -45):
        rot = {"angle": ang, "axis": "x", "origin": [gx, gy, gz]} if ang else None
        els.append(box("meridian_top", (gx - w / 2, gy + R - w, gz - 1.3), (gx + w / 2, gy + R, gz + 1.3), '#brass',
                       uv=[0, 0, 1, 3], rot=rot))
        els.append(box("meridian_side", (gx - w / 2, gy - 1.3, gz - R), (gx + w / 2, gy + 1.3, gz - R + w), '#brass',
                       uv=[0, 0, 1, 3], rot=rot))
        els.append(box("meridian_side", (gx - w / 2, gy - 1.3, gz + R - w), (gx + w / 2, gy + 1.3, gz + R), '#brass',
                       uv=[0, 0, 1, 3], rot=rot))
    return els

GLOBE_C = (3.2, 14.6, 12.8)

def globe():
    gx, gy, gz = GLOBE_C
    els = []
    for ang in (0, 45):
        rot = {"angle": ang, "axis": "y", "origin": [gx, gy, gz]} if ang else None
        for (hx, hy, i) in ((2.3, 1.4, 0), (1.5, 2.3, 1)):
            e = 0.02 * i + 0.01 * (ang > 0)
            if ang: hx, hy = hx * 0.93, hy * 0.97
            els.append(box("globe", (gx - hx - e, gy - hy, gz - hx - e), (gx + hx + e, gy + hy, gz + hx + e), '#globe',
                           uv={'north': [0, 8 - hy * 3, 8, 8 + hy * 3], 'south': [8, 8 - hy * 3, 16, 8 + hy * 3],
                               'east': [4, 8 - hy * 3, 12, 8 + hy * 3], 'west': [12, 8 - hy * 3, 16, 8 + hy * 3],
                               'up': [4, 4, 8, 8], 'down': [8, 8, 12, 12]}, rot=rot))
    return els

def platter(tex_top):
    cx, cz = PLATTER_C
    els = disc_y("platter", cx, cz, 8.4, 9, PLATTER_R, tex_top, '#brass')
    els.append(box("spindle", (cx - 0.25, 9, cz - 0.25), (cx + 0.25, 10, cz + 0.25), '#chrome', uv=[0, 0, 1, 2]))
    return els

def tonearm():
    px, pz = TONEARM_PIVOT
    return [
        box("arm", (px - 0.25, 10.2, pz - 9), (px + 0.25, 10.6, pz + 0.5), '#chrome', uv=[0, 0, 1, 9]),
        box("weight", (px - 0.75, 9.9, pz + 0.5), (px + 0.75, 11, pz + 2), '#iron', uv=[0, 0, 2, 2]),
        box("headshell", (px - 0.75, 9.8, pz - 9.75), (px + 0.75, 10.6, pz - 8.25), '#iron', uv=[0, 0, 2, 2]),
        box("needle", (px - 0.1, 9.5, pz - 9.1), (px + 0.1, 9.8, pz - 8.9), '#chrome', uv=[0, 0, 1, 1]),
    ]

def record_disc():
    """Platte, die auf einem Teller liegt (Mitte 8/8, Hoehe 0..0.5, Radius 5); der Renderer setzt sie an die richtige Stelle"""
    return disc_y("record", 8, 8, 0, 0.5, 5, '#record', '#record_side')

# ------------------------------------------------------------------ Plattengraveur (Schneidmaschine)
ENG_PLATTER_C = (6.5, 7.5)

def engraver_static():
    els = []
    els.append(box("base", (0, 0, 0), (16, 1, 16), '#machine', uv={d: ([0, 15, 16, 16] if d not in ('up', 'down') else FULL) for d in FACES}))
    els.append(box("body", (0.5, 1, 0.5), (15.5, 6, 15.5),
                   {'north': '#front', 'south': '#machine', 'east': '#machine', 'west': '#machine', 'up': '#top'},
                   uv={'north': [0.5, 5, 15.5, 16], 'south': [0.5, 5, 15.5, 10], 'east': [0.5, 5, 15.5, 10],
                       'west': [0.5, 5, 15.5, 10], 'up': [0.5, 0.5, 15.5, 15.5]},
                   faces=('north', 'south', 'east', 'west', 'up')))
    # Front-Schild (volle Texturflaeche)
    els.append(box("front_panel", (1.5, 1.5, 0.4), (14.5, 5.5, 0.5), {'north': '#front'}, uv={'north': [1.5, 4, 14.5, 14]}, faces=('north',)))
    # Fuehrungsschiene hinten
    els.append(box("rail", (1, 6, 13), (15, 7, 14.5), '#rail', uv=[0, 1, 14, 5]))
    for x in (0.5, 14.5):
        els.append(box("rail_end", (x, 6, 12.5), (x + 1, 7.6, 15), '#brass', uv=[0, 0, 2, 2]))
    # Drehknoepfe rechts vorne
    for (z, h) in ((2, 1.2), (4.5, 0.8)):
        els.append(box("knob", (12.6, 6, z), (14.4, 6 + h, z + 1.8), '#chrome', uv=[0, 0, 2, 2]))
        els.append(box("knob_mark", (13.35, 6 + h, z + 0.2), (13.65, 6.1 + h, z + 0.9), '#brass', uv=[0, 0, 1, 1]))
    cx, cz = ENG_PLATTER_C
    els.append(box("bearing", (cx - 1.5, 6, cz - 1.5), (cx + 1.5, 6.4, cz + 1.5), '#brass', uv=[0, 0, 3, 3]))
    return els

def engraver_platter():
    cx, cz = ENG_PLATTER_C
    els = disc_y("platter", cx, cz, 6.4, 7, PLATTER_R, '#platter', '#brass')
    els.append(box("spindle", (cx - 0.25, 7, cz - 0.25), (cx + 0.25, 8, cz + 0.25), '#chrome', uv=[0, 0, 1, 2]))
    return els

def carriage():
    """Schneidkopf auf Schlitten; im Modell bei x = 8, der Renderer verschiebt ihn entlang x"""
    cz = ENG_PLATTER_C[1]
    return [
        box("sled", (6.5, 6.5, 12.6), (9.5, 8.6, 14.9), '#cutter', uv=[0, 0, 3, 2]),
        box("arm", (7.5, 8.1, cz + 1), (8.5, 8.9, 12.6), '#cutter', uv=[0, 2, 4, 3]),
        box("head", (7, 7.6, cz - 1), (9, 9.6, cz + 1), '#brass', uv=[0, 0, 2, 2]),
        box("head_top", (7.4, 9.6, cz - 0.6), (8.6, 10.2, cz + 0.6), '#chrome', uv=[0, 0, 1, 1]),
        box("stylus", (7.85, 7.05, cz - 0.15), (8.15, 7.6, cz + 0.15), '#chrome', uv=[0, 0, 1, 1]),
    ]

# ------------------------------------------------------------------ Mikrofon
MIC_PLATTER_C = (5, 6.5)
MIC_PLATTER_R = 3.75

def mic_static(recording):
    els = []
    els.append(box("console", (1, 0, 1), (15, 4, 15),
                   {'north': '#console_front', 'south': '#machine', 'east': '#machine', 'west': '#machine', 'up': '#top', 'down': '#machine'},
                   uv={'north': [1, 6, 15, 10], 'south': [1, 6, 15, 10], 'east': [1, 6, 15, 10], 'west': [1, 6, 15, 10],
                       'up': [1, 1, 15, 15], 'down': [1, 1, 15, 15]}))
    els.append(box("console_panel", (1.5, 0.5, 0.9), (14.5, 3.5, 1), {'north': '#console_front'}, uv={'north': [1.5, 3, 14.5, 13]}, faces=('north',)))
    lamp = '#lamp_on' if recording else '#lamp_off'
    els.append(box("lamp", (11.5, 4, 1.5), (14.5, 5.4, 3), lamp, uv=[2, 2, 14, 14]))
    els.append(box("lamp_hood", (11.3, 5.4, 1.3), (14.7, 5.7, 3.2), '#chrome', uv=[0, 0, 3, 2]))
    # Stativ
    els.append(box("stand_base", (9.5, 4, 9.5), (13.5, 4.5, 13.5), '#chrome', uv=[0, 0, 4, 4]))
    els.append(box("pole", (11.25, 4.5, 11.25), (11.75, 10, 11.75), '#chrome', uv=[0, 0, 1, 6]))
    els.append(box("yoke", (8.5, 9.5, 11.1), (14.5, 10, 11.9), '#chrome', uv=[0, 0, 6, 1]))
    for x in (8.5, 14):
        els.append(box("yoke_arm", (x, 10, 11.1), (x + 0.5, 14.5, 11.9), '#chrome', uv=[0, 0, 1, 4]))
    # Kapsel (Pillenform, Gitter mit Chromband)
    els.append(box("capsule", (9.6, 10.4, 10.1), (13.4, 17.6, 12.9), '#grille', uv=[0, 0, 8, 14]))
    els.append(box("capsule_mid", (9.1, 11.4, 10.3), (13.9, 16.6, 12.7), '#grille', uv=[0, 2, 10, 12]))
    els.append(box("capsule_band", (8.95, 13.4, 9.95), (14.05, 14.6, 13.05), '#chrome', uv=[0, 4, 16, 6]))
    els.append(box("capsule_top", (10.4, 17.6, 10.8), (12.6, 18, 12.2), '#chrome', uv=[0, 0, 2, 2]))
    cx, cz = MIC_PLATTER_C
    els.append(box("bearing", (cx - 1, 4, cz - 1), (cx + 1, 4.3, cz + 1), '#brass', uv=[0, 0, 2, 2]))
    return els

def mic_platter():
    cx, cz = MIC_PLATTER_C
    els = disc_y("platter", cx, cz, 4.3, 4.8, MIC_PLATTER_R, '#platter', '#brass')
    els.append(box("spindle", (cx - 0.25, 4.8, cz - 0.25), (cx + 0.25, 5.6, cz + 0.25), '#chrome', uv=[0, 0, 1, 2]))
    return els

# ------------------------------------------------------------------ Platten als Items
def record_item(face, side, label):
    els = disc_z("disc", 8, 8, 7.5, 8.5, 7.6, face, side)
    # erhabenes Etikett in der Mitte
    els += [box("label", (6.2, 6.2, 7.25), (9.8, 9.8, 8.75), {'north': label, 'south': label},
                uv={'north': [10.6, 5.4, 5.4, 10.6], 'south': [5.4, 5.4, 10.6, 10.6]}, faces=('north', 'south'))]
    return els

# ------------------------------------------------------------------ Texturen
T = lambda n: "engravedrecords:block/" + n
GRAMO_TEX = {"particle": T("cabinet_side"), "wood": T("cabinet_wood"), "side": T("cabinet_side"), "front": T("cabinet_front"),
             "lid": T("cabinet_lid"), "trim": T("brass_trim"), "brass": T("brass"), "chrome": T("chrome"), "horn": T("horn_inner"),
             "iron": T("machine_side"), "platter": T("platter_red")}
THEME_TEX = dict(GRAMO_TEX, front=T("theme_front"), platter=T("platter_green"), globe=T("globe"))
ENG_TEX = {"particle": T("machine_side"), "machine": T("machine_side"), "front": T("engraver_front"), "top": T("engraver_top"),
           "rail": T("rail"), "brass": T("brass"), "chrome": T("chrome"), "cutter": T("cutter"), "platter": T("platter_red")}
MIC_TEX = {"particle": T("machine_side"), "machine": T("machine_side"), "console_front": T("mic_console_front"),
           "top": T("engraver_top"), "lamp_off": T("lamp_off"), "lamp_on": T("lamp_on"), "chrome": T("chrome"),
           "grille": T("mic_grille"), "brass": T("brass"), "platter": T("platter_red")}
REC_TEX = {"particle": T("record_side"), "record": T("record_top"), "record_side": T("record_side")}

BLOCK_DISPLAY_TALL = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, -1.5, 0], "scale": [0.5, 0.5, 0.5]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, -1, 0], "scale": [0.45, 0.45, 0.45]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
}
RECORD_DISPLAY = {
    "gui": {"rotation": [15, -25, 0], "translation": [0, 0, 0], "scale": [0.95, 0.95, 0.95]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.55, 0.55, 0.55]},
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "fixed": {"rotation": [0, 180, 0], "scale": [1, 1, 1]},
}

def model(els, tex, display=None, parent="minecraft:block/block"):
    m = {"parent": parent, "render_type": "minecraft:cutout", "textures": tex, "elements": els}
    if display: m["display"] = display
    return m

def all_models():
    b, i = {}, {}
    # Musikbox (Grammophon)
    b["music_box"] = model(cabinet('#front') + tonearm_base() + horn(), GRAMO_TEX)
    b["music_box_platter"] = model(platter('#platter'), GRAMO_TEX)
    b["tonearm"] = model(tonearm(), GRAMO_TEX)
    b["record_disc"] = model(record_disc(), REC_TEX)
    # gefaerbtes Etikett: zusaetzliche, einfaerbbare Flaeche knapp ueber der Platte
    label = {"name": "record_label", "from": [3, 0.51, 3], "to": [13, 0.51, 13],
             "faces": {"up": {"texture": "#label", "uv": [0, 0, 16, 16], "tintindex": 0}}}
    b["record_disc_dyed"] = model(record_disc() + [label], dict(REC_TEX, label=T("record_label")))
    b["record_disc_blank"] = model(record_disc(), {"particle": T("record_blank_side"), "record": T("record_blank_top"),
                                                   "record_side": T("record_blank_side")})
    i["music_box"] = model(cabinet('#front') + tonearm_base() + horn() + platter('#platter') + tonearm(), GRAMO_TEX, BLOCK_DISPLAY_TALL)
    # Themen-Musikbox (Grammophon mit Globus)
    b["theme_music_box"] = model(cabinet('#front') + tonearm_base() + globe_stand(), THEME_TEX)
    b["theme_music_box_platter"] = model(platter('#platter'), THEME_TEX)
    b["globe"] = model(globe(), THEME_TEX)
    i["theme_music_box"] = model(cabinet('#front') + tonearm_base() + globe_stand() + platter('#platter') + tonearm() + globe(),
                                 THEME_TEX, BLOCK_DISPLAY_TALL)
    # Plattengraveur
    b["record_engraver"] = model(engraver_static(), ENG_TEX)
    b["record_engraver_platter"] = model(engraver_platter(), ENG_TEX)
    b["record_engraver_carriage"] = model(carriage(), ENG_TEX)
    car = [dict(e, **{"from": [e["from"][0] + 5.5] + e["from"][1:], "to": [e["to"][0] + 5.5] + e["to"][1:]}) for e in carriage()]
    i["record_engraver"] = model(engraver_static() + engraver_platter() + car, ENG_TEX)
    # Mikrofon
    b["microphone"] = model(mic_static(False), MIC_TEX)
    b["microphone_recording"] = model(mic_static(True), MIC_TEX)
    b["microphone_platter"] = model(mic_platter(), MIC_TEX)
    i["microphone"] = model(mic_static(False) + mic_platter(), MIC_TEX, BLOCK_DISPLAY_TALL)
    # Platten
    I = lambda n: "engravedrecords:item/" + n
    # Platten als flache Items wie die Vanilla-Schallplatten (liegen in der Hand wie diese)
    i["blank_record"] = {"parent": "minecraft:item/generated", "textures": {"layer0": I("blank_record")}}
    i["engraved_record"] = {"parent": "minecraft:item/generated", "textures": {"layer0": I("engraved_record")}}
    return b, i

if __name__ == '__main__':
    out = sys.argv[1]
    b, i = all_models()
    for kind, d in (("block", b), ("item", i)):
        os.makedirs(os.path.join(out, kind), exist_ok=True)
        for n, m in d.items():
            with open(os.path.join(out, kind, n + ".json"), "w") as f:
                json.dump(m, f, indent=1)
    print(len(b), "Blockmodelle,", len(i), "Itemmodelle")
