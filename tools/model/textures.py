# Erzeugt die Pixel-Art-Texturen der 3D-Modelle (mit KI-Unterstuetzung, Claude von Anthropic).
# Aufruf: python3 textures.py <ausgabeordner>   (legt block/ und item/ an)
import math, os, sys, random
import numpy as np
from PIL import Image

OUT = sys.argv[1] if len(sys.argv) > 1 else 'tex'
rng = random.Random(1303)

def hexc(h):
    h = h.lstrip('#'); return tuple(int(h[i:i+2], 16) for i in (0, 2, 4))

BRASS = [hexc(c) for c in ('5c3a12', '8a5a1e', 'c9932e', 'e0b050', 'f7dc86')]
WOOD = [hexc(c) for c in ('3a2414', '4a2f1b', '5a3a22', '6b4529', '7d5433')]
IRON = [hexc(c) for c in ('1f2024', '2a2c31', '3a3d44', '50545c', '6c717a')]
CHROME = [hexc(c) for c in ('3d4148', '6a707a', '9aa1ab', 'c9ced6', 'eef1f5')]

def img(w=16, h=16):
    return Image.new('RGBA', (w, h), (0, 0, 0, 0))

def put(im, x, y, c, a=255):
    if 0 <= x < im.width and 0 <= y < im.height:
        im.putpixel((x, y), tuple(int(v) for v in c[:3]) + (a,))

def save(im, *path):
    p = os.path.join(OUT, *path); os.makedirs(os.path.dirname(p), exist_ok=True); im.save(p)

def mcmeta(frametime, *path, interpolate=False):
    p = os.path.join(OUT, *path) + '.mcmeta'
    with open(p, 'w') as f:
        f.write('{ "animation": { "frametime": %d%s } }\n' % (frametime, ', "interpolate": true' if interpolate else ''))

# ------------------------------------------------------------------ Grundmaterialien
def wood():
    im = img()
    for y in range(16):
        plank = y // 4
        for x in range(16):
            k = 2 + (1 if (x * 3 + plank * 5 + rng.randint(0, 3)) % 7 == 0 else 0) - (1 if rng.random() < 0.12 else 0)
            if y % 4 == 3: k = 1
            if (x + plank * 6) % 16 == 0 and y % 4 != 3: k = 1
            put(im, x, y, WOOD[max(0, min(4, k))])
    return im

def brass(plain=False):
    im = img()
    for y in range(16):
        for x in range(16):
            k = 3 if (x + y) % 9 else 4
            if y in (0,): k = 4
            if y == 15 or x == 15: k = 2
            if not plain and rng.random() < 0.08: k = 2
            put(im, x, y, BRASS[k])
    return im

def brass_trim():
    """Messingleiste: Kanten dunkel, Mitte hell, kleine Nieten"""
    im = img()
    for y in range(16):
        for x in range(16):
            k = [1, 2, 3, 4, 4, 3, 3, 3, 3, 3, 3, 3, 2, 2, 1, 0][y]
            put(im, x, y, BRASS[k])
    for x in (1, 7, 13):
        put(im, x, 7, BRASS[4]); put(im, x + 1, 8, BRASS[1])
    return im

def iron(rivets=True):
    im = img()
    for y in range(16):
        for x in range(16):
            k = 2 + (1 if rng.random() < 0.15 else 0)
            if x == 0 or y == 0: k = 3
            if x == 15 or y == 15: k = 1
            put(im, x, y, IRON[k])
    if rivets:
        for (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
            put(im, x, y, IRON[4]); put(im, x + 1, y + 1, IRON[0])
    return im

def chrome():
    im = img()
    for y in range(16):
        for x in range(16):
            k = [2, 3, 4, 3, 2, 2, 1, 2, 3, 3, 2, 2, 1, 1, 2, 1][y]
            put(im, x, y, CHROME[k])
    return im

def framed(inner_fn, frame=BRASS):
    """Holzpaneel mit Messingrahmen und Ecknieten (Create-Gehaeuse-Stil)"""
    im = wood() if inner_fn is None else inner_fn()
    for i in range(16):
        for (x, y) in ((i, 0), (i, 15), (0, i), (15, i)):
            put(im, x, y, frame[2])
        put(im, i, 1, frame[1]); put(im, 1, i, frame[3]) if 0 < i < 15 else None
    for i in range(1, 15):
        put(im, i, 0, frame[3]); put(im, 0, i, frame[3]); put(im, 15, i, frame[1]); put(im, i, 15, frame[1])
    for (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14)):
        put(im, x, y, frame[4])
    return im

def cabinet_side():
    return framed(None)

def cabinet_front():
    """Gehaeusefront mit Lautsprechergitter (Messingstaebe vor dunklem Stoff)"""
    im = framed(None)
    for y in range(3, 13):
        for x in range(3, 13):
            put(im, x, y, (40, 22, 14))
            if x % 2 == 1: put(im, x, y, BRASS[2] if y not in (3, 12) else BRASS[1])
    for i in range(2, 14):
        put(im, i, 2, BRASS[3]); put(im, i, 13, BRASS[1]); put(im, 2, i, BRASS[3]); put(im, 13, i, BRASS[1])
    return im

def theme_front():
    """Themen-Box: Front mit kleiner Landkarte unter Glas"""
    im = framed(None)
    m = globe(16)
    for y in range(3, 13):
        for x in range(3, 13):
            c = m.getpixel((x, y))
            put(im, x, y, tuple(int(v * 0.85) for v in c[:3]))
    for i in range(2, 14):
        put(im, i, 2, BRASS[3]); put(im, i, 13, BRASS[1]); put(im, 2, i, BRASS[3]); put(im, 13, i, BRASS[1])
    for (x, y) in ((5, 6), (9, 9), (10, 4)):
        put(im, x, y, (220, 40, 40))   # Bereichsmarker
    return im

def lid():
    """Gehaeusedeckel: Holz mit Messingkante"""
    im = wood()
    for i in range(16):
        for (x, y) in ((i, 0), (0, i)): put(im, x, y, BRASS[3])
        for (x, y) in ((i, 15), (15, i)): put(im, x, y, BRASS[1])
    return im

def horn_inner():
    im = img()
    for y in range(16):
        for x in range(16):
            k = 1 if y < 8 else 0
            put(im, x, y, BRASS[k] if (x + y) % 5 else BRASS[k + 1])
    return im

# ------------------------------------------------------------------ Scheiben
def circle_tex(n, fn):
    im = img(n, n)
    c = (n - 1) / 2
    for y in range(n):
        for x in range(n):
            dx, dy = x - c, y - c
            r = math.hypot(dx, dy) / (n / 2)
            if r > 1.0: continue
            col = fn(r, math.atan2(dy, dx), x, y)
            if col: put(im, x, y, col)
    return im

def platter(felt):
    dark = tuple(int(v * 0.7) for v in felt)
    def f(r, a, x, y):
        if r > 0.9: return BRASS[3] if a < 0 else BRASS[2]
        if r > 0.84: return BRASS[1]
        if r < 0.1: return CHROME[3]
        return felt if (int(r * 18) % 3) else dark
    return circle_tex(64, f)

def record(label, shine_angle=None, n=32, blank=False):
    base = (60, 60, 68) if blank else (22, 22, 26)
    groove = (74, 74, 84) if blank else (40, 40, 48)
    def f(r, a, x, y):
        if r > 0.94: return (10, 10, 12)
        if r < 0.07: return (6, 6, 6)
        if label and r < 0.34:
            if r > 0.30: return tuple(int(v * 0.7) for v in label)
            # Etikett mit Halbmond-Muster, damit man das Drehen sieht
            return tuple(int(v * (1.15 if a > 1.2 else 0.95)) for v in label) if r > 0.16 or a < -1 else (245, 235, 200)
        if not label and r < 0.22: return groove
        c = groove if int(r * 26) % 2 == 0 else base
        if shine_angle is not None:
            d = abs((a - shine_angle + math.pi) % (2 * math.pi) - math.pi)
            if d < 0.22: c = tuple(min(255, v + 90 * (1 - d / 0.22)) for v in c)
        return c
    return circle_tex(n, f)

def record_side():
    im = img()
    for y in range(16):
        for x in range(16): put(im, x, y, (16, 16, 20) if y % 2 else (30, 30, 36))
    return im

def blank_side():
    im = img()
    for y in range(16):
        for x in range(16): put(im, x, y, (55, 55, 62) if y % 2 else (80, 80, 90))
    return im

GOLD = (214, 170, 60)

# ------------------------------------------------------------------ Globus
def globe(n=16):
    im = img(n, n)
    ocean = [hexc('1d4e7a'), hexc('2a6a9e'), hexc('3b82b8')]
    land = [hexc('3f7a2c'), hexc('5c9a3a'), hexc('b8a165')]
    rr = random.Random(7)
    blobs = [(rr.random() * n, rr.random() * n, rr.uniform(1.5, 3.5)) for _ in range(7)]
    for y in range(n):
        for x in range(n):
            v = sum(max(0, s - math.hypot(((x - bx + n / 2) % n) - n / 2, y - by)) for bx, by, s in blobs)
            if v > 0.6:
                c = land[2] if v > 2.6 else land[1] if v > 1.3 else land[0]
            else:
                c = ocean[(x + y * 3) % 3 if rr.random() < 0.3 else 1]
            if y in (0, n - 1): c = (230, 240, 245)
            put(im, x, y, c)
    return im

# ------------------------------------------------------------------ Graveur
def engraver_front():
    im = iron(rivets=True)
    # Messing-Typenschild
    for x in range(3, 13):
        for y in range(3, 6): put(im, x, y, BRASS[3] if y == 3 else BRASS[2])
    for x in (4, 6, 7, 9, 11): put(im, x, 4, BRASS[0])
    # Rundinstrument
    for y in range(7, 14):
        for x in range(2, 9):
            d = math.hypot(x - 5, y - 10)
            if d < 3.4: put(im, x, y, CHROME[1] if d > 2.6 else (235, 228, 205))
    for i in range(3): put(im, 5 + i // 2, 10 - i, (180, 30, 30))
    # Knoepfe und Lampe
    put(im, 11, 9, (200, 40, 40)); put(im, 12, 9, (150, 20, 20))
    for (x, y) in ((10, 12), (12, 12)):
        put(im, x, y, CHROME[3]); put(im, x + 1, y, CHROME[1])
    return im

def engraver_top():
    im = iron(rivets=False)
    for y in range(16):
        for x in range(16):
            if (x + y) % 4 == 0: put(im, x, y, IRON[3])
    return im

def rail():
    im = img()
    for y in range(16):
        for x in range(16):
            put(im, x, y, CHROME[[1, 3, 4, 3, 2, 2, 1, 1, 2, 3, 2, 1, 1, 2, 1, 0][y]])
    return im

def cutter():
    im = img()
    for y in range(16):
        for x in range(16):
            put(im, x, y, IRON[3] if (x + y) % 6 else IRON[4])
    for x in range(16): put(im, x, 0, BRASS[3])
    return im

# ------------------------------------------------------------------ Mikrofon
def mic_grille():
    im = img()
    for y in range(16):
        for x in range(16):
            c = CHROME[3] if (x % 2 == 0 or y % 2 == 0) else CHROME[0]
            if y in (0, 15): c = CHROME[4]
            put(im, x, y, c)
    return im

def mic_console_front():
    im = framed(lambda: iron(rivets=False), frame=CHROME)
    # VU-Meter
    for y in range(3, 9):
        for x in range(3, 13): put(im, x, y, (236, 220, 170) if y > 3 else CHROME[1])
    for x in range(9, 12): put(im, x, 4, (190, 40, 40))
    for i in range(4): put(im, 6 + i, 8 - i, (30, 30, 30))
    for (x, y) in ((4, 11), (8, 11), (12, 11)):
        put(im, x, y, CHROME[4]); put(im, x, y + 1, CHROME[1]); put(im, x - 1, y + 1, CHROME[2])
    return im

def lamp(on, frames=1):
    """'Aufnahme'-Lampe; an = pulsierend (animiert)"""
    out = img(16, 16 * frames)
    for f in range(frames):
        k = 0.55 + 0.45 * math.cos(f / frames * 2 * math.pi) if on else 0
        for y in range(16):
            for x in range(16):
                base = (70, 14, 14)
                hi = (255, 70, 60)
                c = tuple(int(base[i] + (hi[i] - base[i]) * k) for i in range(3))
                if (x + y) % 5 == 0: c = tuple(min(255, v + 30) for v in c)
                if x in (0, 15) or y in (0, 15): c = CHROME[1]
                put(out, x, y + f * 16, c)
    return out

def item_disc(label, blank=False):
    """Platte als flaches 16x16-Item, im Stil der Vanilla-Schallplatten (eigene Zeichnung)"""
    im = img()
    body = (72, 72, 80) if blank else (28, 28, 32)
    groove = (90, 90, 100) if blank else (44, 44, 50)
    rim = (36, 36, 42) if blank else (12, 12, 14)
    shine = (150, 150, 162) if blank else (96, 96, 108)
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            r = math.hypot(dx, dy)
            if r > 7.3: continue
            if r > 6.4: c = rim
            elif r < 0.8: c = None          # Loch in der Mitte
            elif label and r < 2.9: c = label if (dx + dy) < 1 else tuple(int(v * 0.78) for v in label)
            elif not label and r < 2.2: c = groove
            else: c = groove if 4.2 < r < 5.0 else body
            # Glanzstreifen oben links und unten rechts
            if c and 3.2 < r < 6.2 and abs(dx - dy) < 0.8 and c not in (rim,):
                c = shine
            if c: put(im, x, y, c)
    return im

def shine_frames(label, n=16, size=32, blank=False):
    out = img(size, size * n)
    for i in range(n):
        out.paste(record(label, shine_angle=-math.pi + i / n * 2 * math.pi, n=size, blank=blank), (0, i * size))
    return out

if __name__ == '__main__':
    B = 'block'
    save(wood(), B, 'cabinet_wood.png')
    save(cabinet_side(), B, 'cabinet_side.png')
    save(cabinet_front(), B, 'cabinet_front.png')
    save(theme_front(), B, 'theme_front.png')
    save(lid(), B, 'cabinet_lid.png')
    save(brass(), B, 'brass.png')
    save(brass_trim(), B, 'brass_trim.png')
    save(horn_inner(), B, 'horn_inner.png')
    save(platter(hexc('7a1e22')), B, 'platter_red.png')
    save(platter(hexc('1f5a3e')), B, 'platter_green.png')
    save(record(GOLD, n=64), B, 'record_top.png')
    # Graustufen-Etikett zum Faerben (RecordColors / Parts)
    top = record(GOLD, n=64).convert('RGBA')
    label = Image.new('RGBA', top.size, (0, 0, 0, 0))
    for y in range(64):
        for x in range(64):
            r = math.hypot(x - 31.5, y - 31.5) / 32
            p = top.getpixel((x, y))
            if p[3] and r < 0.34 and p[:3] == (245, 235, 200):
                label.putpixel((x, y), (255, 255, 255, 255))
            elif p[3] and 0.07 <= r < 0.34:
                g = min(255, round(p[0] / GOLD[0] * 255 / 1.15))
                label.putpixel((x, y), (g, g, g, 255))
    save(label, B, 'record_label.png')
    save(record_side(), B, 'record_side.png')
    save(record(None, n=64, blank=True), B, 'record_blank_top.png')
    save(blank_side(), B, 'record_blank_side.png')
    save(globe(), B, 'globe.png')
    save(iron(), B, 'machine_side.png')
    save(engraver_front(), B, 'engraver_front.png')
    save(engraver_top(), B, 'engraver_top.png')
    save(rail(), B, 'rail.png')
    save(cutter(), B, 'cutter.png')
    save(chrome(), B, 'chrome.png')
    save(mic_grille(), B, 'mic_grille.png')
    save(mic_console_front(), B, 'mic_console_front.png')
    save(lamp(False), B, 'lamp_off.png')
    save(lamp(True, 12), B, 'lamp_on.png'); mcmeta(2, B, 'lamp_on.png', interpolate=True)
    I = 'item'
    save(item_disc(GOLD), I, 'engraved_record.png')
    # Etikett als eigene Graustufen-Ebene, damit man es faerben kann (RecordColors)
    disc_img = item_disc(GOLD).convert('RGBA')
    label = Image.new('RGBA', disc_img.size, (0, 0, 0, 0))
    for y in range(disc_img.height):
        for x in range(disc_img.width):
            c = disc_img.getpixel((x, y))[:3]
            if c == (214, 170, 60):
                label.putpixel((x, y), (255, 255, 255, 255))
            elif c == (166, 132, 46):
                label.putpixel((x, y), (198, 198, 198, 255))
    save(label, I, 'engraved_record_label.png')
    save(item_disc(None, blank=True), I, 'blank_record.png')
