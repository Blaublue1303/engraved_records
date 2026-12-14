"""Erzeugt die 16x16-Texturen und das Logo von Engraved Records (Pixel-Art per Code).
Aufruf: python3 tools/make_textures.py  (braucht Pillow)"""
import math, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources')
TEX = os.path.join(ROOT, 'assets', 'engravedrecords', 'textures')
random.seed(1303)

def save(img, *path):
    # Block- und Item-Texturen kommen seit den 3D-Modellen aus tools/model/textures.py.
    # Dieses Skript erzeugt nur noch das Logo.
    return
    p = os.path.join(TEX, *path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    img.save(p)

def disc(label, base=(28, 28, 32), groove=(52, 52, 60), shine=(110, 110, 125)):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            r = math.hypot(dx, dy)
            if r > 7.6:
                continue
            c = base
            if r > 7.0:
                c = (14, 14, 16)
            elif label and r < 2.4:
                c = label if r > 0.8 else (10, 10, 10)
            elif not label and r < 1.0:
                c = (10, 10, 10)
            elif int(r * 1.6) % 2 == 0:
                c = groove
            ang = math.atan2(dy, dx)
            if 2.5 < r < 6.8 and -2.6 < ang < -2.0:
                c = shine
            img.putpixel((x, y), c + (255,))
    return img

save(disc(None, base=(70, 70, 78), groove=(85, 85, 94), shine=(150, 150, 165)), 'item', 'blank_record.png')
save(disc((214, 170, 60)), 'item', 'engraved_record.png')

def wood(dark=False):
    img = Image.new('RGBA', (16, 16))
    base = (92, 62, 38) if dark else (150, 108, 64)
    for y in range(16):
        for x in range(16):
            n = random.randint(-8, 8) + (6 if (y % 4 == 0) else 0) * -1
            img.putpixel((x, y), tuple(max(0, min(255, c + n)) for c in base) + (255,))
    return img

BRASS = (196, 150, 64)
BRASS_D = (140, 100, 40)

def frame(img, color=BRASS, dark=BRASS_D):
    for i in range(16):
        for (x, y) in ((i, 0), (i, 15), (0, i), (15, i)):
            img.putpixel((x, y), (color if (x + y) % 5 else dark) + (255,))
    return img

# Graveur
side = frame(wood())
save(side, 'block', 'record_engraver_side.png')
front = frame(wood())
for y in range(4, 10):
    for x in range(3, 13):
        front.putpixel((x, y), (30, 50, 40, 255) if (x + y) % 3 else (60, 110, 80, 255))
for x in range(4, 12, 2):
    front.putpixel((x, 12), (200, 40, 40, 255) if x == 4 else (BRASS + (255,)))
save(front, 'block', 'record_engraver_front.png')

def platter(img, with_disc, label=(214, 170, 60)):
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            if r < 6.6:
                if with_disc:
                    c = label if r < 1.8 else ((20, 20, 24) if int(r * 1.6) % 2 else (45, 45, 52))
                else:
                    c = (60, 60, 66) if r > 1.2 else (180, 180, 190)
                img.putpixel((x, y), c + (255,))
    # Gravurnadel (Arm aus Messing)
    for i in range(6):
        img.putpixel((13 - i // 2, 2 + i), BRASS + (255,))
    img.putpixel((11, 8), (230, 230, 240, 255))
    return img

save(platter(frame(wood()), False), 'block', 'record_engraver_top.png')
save(platter(frame(wood()), True, label=(90, 90, 100)), 'block', 'record_engraver_top_loaded.png')

# Musikbox
ms = frame(wood(dark=True))
for y in range(3, 13):
    for x in range(3, 13):
        ms.putpixel((x, y), (20, 18, 16, 255) if (x % 2 == 0 and y % 2 == 0) else (60, 42, 28, 255))
save(ms, 'block', 'music_box_side.png')
mt = frame(wood(dark=True))
save(mt, 'block', 'music_box_top.png')
save(platter(frame(wood(dark=True)), True), 'block', 'music_box_top_loaded.png')

# Themen-Musikbox: Lautsprecher + Karte
def map_overlay(img):
    for y in range(3, 13):
        for x in range(3, 13):
            c = (214, 196, 150) if (x * 7 + y * 3) % 5 else (120, 160, 90)
            if x in (3, 12) or y in (3, 12):
                c = (150, 120, 70)
            img.putpixel((x, y), c + (255,))
    return img
ts = frame(wood(dark=True))
for y in range(3, 13):
    for x in range(3, 13):
        ts.putpixel((x, y), (20, 18, 16, 255) if (x % 2 == 0 and y % 2 == 0) else (60, 42, 28, 255))
for x in range(2, 14):
    ts.putpixel((x, 1), (214, 196, 150, 255))
    ts.putpixel((x, 14), (214, 196, 150, 255))
save(ts, 'block', 'theme_music_box_side.png')
save(map_overlay(frame(wood(dark=True))), 'block', 'theme_music_box_top.png')
tt = map_overlay(frame(wood(dark=True)))
for y in range(16):
    for x in range(16):
        r = math.hypot(x - 7.5, y - 7.5)
        if r < 4.2:
            tt.putpixel((x, y), ((214, 170, 60) if r < 1.4 else ((20, 20, 24) if int(r * 1.6) % 2 else (45, 45, 52))) + (255,))
save(tt, 'block', 'theme_music_box_top_loaded.png')

# Mikrofon: Metallgehaeuse, Gitter mit Mikrofonkapsel, rote REC-Lampe
def metal():
    img = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            n = random.randint(-6, 6)
            img.putpixel((x, y), (88 + n, 90 + n, 96 + n, 255))
    return img
STEEL = (150, 152, 160)
STEEL_D = (70, 72, 78)
save(frame(metal(), STEEL, STEEL_D), 'block', 'microphone_side.png')
def mic_front(lamp):
    img = frame(metal(), STEEL, STEEL_D)
    for y in range(2, 12):
        for x in range(4, 12):
            r = math.hypot(x - 7.5, y - 6.5)
            if r < 4.3:
                img.putpixel((x, y), ((40, 40, 44) if (x + y) % 2 else (125, 128, 136)) + (255,))
    for y in range(11, 14):
        img.putpixel((7, y), STEEL_D + (255,))
        img.putpixel((8, y), STEEL_D + (255,))
    for (x, y) in ((2, 13), (3, 13), (2, 12), (3, 12)):
        img.putpixel((x, y), (255, 60, 50, 255) if lamp else (90, 30, 30, 255))
    return img
save(mic_front(False), 'block', 'microphone_front.png')
save(mic_front(True), 'block', 'microphone_front_recording.png')
save(platter(frame(metal(), STEEL, STEEL_D), False), 'block', 'microphone_top.png')
save(platter(frame(metal(), STEEL, STEEL_D), True, label=(90, 90, 100)), 'block', 'microphone_top_loaded.png')

# Logo 128x128: grosse Platte
logo = Image.new('RGBA', (128, 128), (0, 0, 0, 0))
for y in range(128):
    for x in range(128):
        r = math.hypot(x - 63.5, y - 63.5)
        if r > 62:
            continue
        if r < 18:
            c = (214, 170, 60) if r > 4 else (10, 10, 10)
        elif int(r / 2.5) % 2:
            c = (26, 26, 30)
        else:
            c = (44, 44, 52)
        ang = math.atan2(y - 63.5, x - 63.5)
        if 22 < r < 58 and -2.5 < ang < -2.1:
            c = tuple(min(255, v + 70) for v in c)
        logo.putpixel((x, y), c + (255,))
logo.save(os.path.join(ROOT, 'logo.png'))
print('ok')
