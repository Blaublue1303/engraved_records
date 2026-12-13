# Vorschaubilder und GIFs der Modelle (Software-Renderer, nur fuer Bilder ausserhalb des Spiels)
import json, math, sys
from PIL import Image
from render import *
import model as M

def load(kind, name):
    return json.load(open('models/%s/%s.json' % (kind, name)))

def faces_of(kind, name, xf=None):
    return elements_world(load(kind, name), xf)

def scene(block, t, active=True, loaded=True):
    """Alle Flaechen eines Blocks zum Zeitpunkt t (Sekunden), wie im Spiel animiert"""
    F = []
    spin = -t * 200 if active else 0          # Grad, Teller dreht im Uhrzeigersinn
    if block in ('music_box', 'theme_music_box'):
        cx, cz = M.PLATTER_C
        F += faces_of('block', block)
        F += faces_of('block', block + '_platter', rot_about('y', spin, (cx, 0, cz)))
        if loaded:
            F += faces_of('block', 'record_disc', translate(cx - 8, 9, cz - 8, rot_about('y', spin, (cx, 0, cz))))
        px, pz = M.TONEARM_PIVOT
        arm = 16 + 6 * (t % 6) / 6 if active else -6
        F += faces_of('block', 'tonearm', rot_about('y', arm, (px, 0, pz)))
        if block == 'theme_music_box':
            gx, gy, gz = M.GLOBE_C
            F += faces_of('block', 'globe', rot_about('y', -t * 60 if active else 0, (gx, 0, gz)))
    elif block == 'record_engraver':
        cx, cz = M.ENG_PLATTER_C
        F += faces_of('block', block)
        F += faces_of('block', block + '_platter', rot_about('y', spin * 1.5, (cx, 0, cz)))
        if loaded:
            F += faces_of('block', 'record_disc', translate(cx - 8, 7, cz - 8, rot_about('y', spin * 1.5, (cx, 0, cz))))
        x = 11.2 - 3.0 * ((t / 4) % 1) if active else 13.5
        F += faces_of('block', block + '_carriage', translate(x - 8, 0, 0))
    elif block == 'microphone':
        cx, cz = M.MIC_PLATTER_C
        F += faces_of('block', 'microphone_recording' if active else 'microphone')
        F += faces_of('block', 'microphone_platter', rot_about('y', spin, (cx, 0, cz)))
        if loaded:
            s = M.MIC_PLATTER_R / 5.25
            def sc(P, N, s=s):
                P = (P - [8, 0, 8]) * [s, 1, s] + [cx, 4.8, cz]
                return P, N
            F += faces_of('block', 'record_disc', lambda P, N: rot_about('y', spin, (cx, 0, cz))(*sc(P, N)))
    else:
        F += faces_of('item', block)
    return F

def render(block, t=0, active=True, size=512, yaw=200, pitch=28, ss=2, scale=None, loaded=True, cy=None):
    W = size * ss
    c = Canvas(W, W)
    sc = (scale or 0.042) * W
    draw(c, scene(block, t, active, loaded), W / 2, cy * ss if cy else W * 0.58, sc, yaw=yaw, pitch=pitch)
    return to_image(c, ss)

if __name__ == '__main__':
    what = sys.argv[1] if len(sys.argv) > 1 else 'all'
    blocks = ['music_box', 'theme_music_box', 'record_engraver', 'microphone']
    if what == 'all':
        sheet = Image.new('RGBA', (512 * 3, 512 * 2), (30, 28, 40, 255))
        for k, b in enumerate(blocks):
            sheet.alpha_composite(render(b, t=0.3), ((k % 3) * 512, (k // 3) * 512))
        for k, b in enumerate(['blank_record', 'engraved_record']):
            sheet.alpha_composite(render(b, yaw=200, pitch=20, size=256), (3 * 512 // 1 - 512 + (k % 2) * 256, 512 + 128))
        sheet.save('preview.png')
    elif what == 'one':
        render(sys.argv[2], t=float(sys.argv[3]) if len(sys.argv) > 3 else 0.3, yaw=float(sys.argv[4]) if len(sys.argv) > 4 else 200).save('one.png')
