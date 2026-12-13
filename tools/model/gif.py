# Animierte Vorschau-GIFs aller Bloecke (Zeit t in Sekunden, 20 Bilder pro Sekunde wie im Spiel)
import sys
from PIL import Image
from preview import render

def gif(block, out, seconds=3.6, size=400, yaw=200, fps=15, turn=0):
    frames = []
    n = int(seconds * fps)
    for i in range(n):
        t = i / fps
        bg = Image.new('RGBA', (size, size), (30, 28, 40, 255))
        bg.alpha_composite(render(block, t=t, size=size, yaw=yaw + turn * i / n, scale=0.036, cy=size * 0.6))
        frames.append(bg.convert('RGB').convert('P', palette=Image.ADAPTIVE, colors=255))
    frames[0].save(out, save_all=True, append_images=frames[1:], duration=int(1000 / fps), loop=0, optimize=True)

if __name__ == '__main__':
    for b in ('music_box', 'theme_music_box', 'record_engraver', 'microphone'):
        gif(b, 'anim_%s.gif' % b, turn=60)
        print(b)
