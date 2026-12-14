# Kleiner Software-Renderer fuer Minecraft-Blockmodelle (orthografisch, Z-Buffer)
import json, math, numpy as np
from PIL import Image
TEXDIR = {'engravedrecords:block/': 'tex/block/', 'engravedrecords:item/': 'tex/item/'}
_cache = {}
def tex(name):
    if name in _cache: return _cache[name]
    for p, d in TEXDIR.items():
        if name.startswith(p):
            im = Image.open(d + name[len(p):] + '.png').convert('RGBA')
            a = np.asarray(im).astype(np.float32)[:im.width]   # erstes Animationsframe
            _cache[name] = a; return a
    raise KeyError(name)

def rotm(axis, deg):
    a = math.radians(deg); c, s = math.cos(a), math.sin(a)
    if axis == 'x': return np.array([[1,0,0],[0,c,-s],[0,s,c]])
    if axis == 'y': return np.array([[c,0,s],[0,1,0],[-s,0,c]])
    return np.array([[c,-s,0],[s,c,0],[0,0,1]])

def face_corners(f, t, d):
    x0,y0,z0 = f; x1,y1,z1 = t
    if d=='north': P=[(x1,y1,z0),(x0,y1,z0),(x0,y0,z0),(x1,y0,z0)]; N=(0,0,-1)
    if d=='south': P=[(x0,y1,z1),(x1,y1,z1),(x1,y0,z1),(x0,y0,z1)]; N=(0,0,1)
    if d=='east':  P=[(x1,y1,z1),(x1,y1,z0),(x1,y0,z0),(x1,y0,z1)]; N=(1,0,0)
    if d=='west':  P=[(x0,y1,z0),(x0,y1,z1),(x0,y0,z1),(x0,y0,z0)]; N=(-1,0,0)
    if d=='up':    P=[(x0,y1,z0),(x1,y1,z0),(x1,y1,z1),(x0,y1,z1)]; N=(0,1,0)
    if d=='down':  P=[(x0,y0,z1),(x1,y0,z1),(x1,y0,z0),(x0,y0,z0)]; N=(0,-1,0)
    return np.array(P,float), np.array(N,float)

def auto_uv(f,t,d):
    x0,y0,z0 = f; x1,y1,z1 = t
    return {'north':[16-x1,16-y1,16-x0,16-y0],'south':[x0,16-y1,x1,16-y0],'east':[16-z1,16-y1,16-z0,16-y0],
            'west':[z0,16-y1,z1,16-y0],'up':[x0,z0,x1,z1],'down':[x0,16-z1,x1,16-z0]}[d]

class Canvas:
    def __init__(s, w, h, bg=(0,0,0,0)):
        s.w, s.h = w, h
        s.col = np.zeros((h,w,4),np.float32); s.col[:] = bg
        s.z = np.full((h,w), -1e9, np.float32)
    def tri(s, P, UV, T, shade):
        (x0,y0,z0),(x1,y1,z1),(x2,y2,z2) = P
        minx, maxx = int(max(0,math.floor(min(x0,x1,x2)))), int(min(s.w-1,math.ceil(max(x0,x1,x2))))
        miny, maxy = int(max(0,math.floor(min(y0,y1,y2)))), int(min(s.h-1,math.ceil(max(y0,y1,y2))))
        if minx>maxx or miny>maxy: return
        den = (y1-y2)*(x0-x2)+(x2-x1)*(y0-y2)
        if abs(den) < 1e-9: return
        X, Y = np.meshgrid(np.arange(minx,maxx+1)+.5, np.arange(miny,maxy+1)+.5)
        a = ((y1-y2)*(X-x2)+(x2-x1)*(Y-y2))/den
        b = ((y2-y0)*(X-x2)+(x0-x2)*(Y-y2))/den
        c = 1-a-b
        m = (a>=-1e-6)&(b>=-1e-6)&(c>=-1e-6)
        if not m.any(): return
        Z = a*z0+b*z1+c*z2
        u = a*UV[0][0]+b*UV[1][0]+c*UV[2][0]; v = a*UV[0][1]+b*UV[1][1]+c*UV[2][1]
        th, tw = T.shape[:2]
        ui = np.clip((u/16*tw).astype(int), 0, tw-1); vi = np.clip((v/16*th).astype(int), 0, th-1)
        texel = T[vi, ui]
        m &= texel[...,3] > 25
        sub = s.z[miny:maxy+1, minx:maxx+1]
        m &= Z > sub
        cs = s.col[miny:maxy+1, minx:maxx+1]
        out = texel.copy(); out[...,:3] *= shade; out[...,3] = 255
        cs[m] = out[m]; sub[m] = Z[m]

def elements_world(model, xform=None):
    """liefert (Ecken, uv, Textur, Normale) pro Flaeche in Blockkoordinaten"""
    faces = []
    texmap = model['textures']
    ss = model.get('_scale')
    def resolve(t):
        while t.startswith('#'): t = texmap[t[1:]]
        return t
    for e in model['elements']:
        f, t = e['from'], e['to']
        for d, fc in e['faces'].items():
            P, N = face_corners(f, t, d)
            uv = fc.get('uv', auto_uv(f, t, d))
            r = e.get('rotation')
            if r:
                R = rotm(r['axis'], r['angle']); o = np.array(r['origin'], float)
                P = (P-o) @ R.T + o; N = R @ N
            if xform: P, N = xform(P, N)
            UV = [(uv[0],uv[1]),(uv[2],uv[1]),(uv[2],uv[3]),(uv[0],uv[3])]
            faces.append((P, UV, tex(resolve(fc['texture'])), N))
    return faces

def shade_of(N):
    x,y,z = N/np.linalg.norm(N)
    return min(1.0, x*x*0.6 + y*y*((3+y)/4) + z*z*0.8)

def draw(canvas, faces, cx, cy, scale, yaw=225, pitch=30):
    R = rotm('x', pitch) @ rotm('y', yaw)
    for P, UV, T, N in faces:
        Q = (P - 8) @ R.T
        Nv = R @ N
        if Nv[2] <= 1e-6: continue          # Rueckseite
        S = [(cx + q[0]*scale, cy - q[1]*scale, q[2]) for q in Q]
        sh = shade_of(N)
        canvas.tri([S[0],S[1],S[2]], [UV[0],UV[1],UV[2]], T, sh)
        canvas.tri([S[0],S[2],S[3]], [UV[0],UV[2],UV[3]], T, sh)

def rot_about(axis, angle, origin, then=None):
    R = rotm(axis, angle); o = np.array(origin, float)
    def f(P, N):
        P, N = (P-o) @ R.T + o, R @ N
        return then(P, N) if then else (P, N)
    return f

def translate(dx, dy, dz, then=None):
    d = np.array([dx, dy, dz], float)
    def f(P, N):
        P = P + d
        return then(P, N) if then else (P, N)
    return f

def drum_xform(angle):
    R = rotm('x', angle); o = np.array([8,12,8.])
    return lambda P, N: ((P-o) @ R.T + o, R @ N)

def to_image(c, ss=1):
    im = Image.fromarray(np.clip(c.col,0,255).astype(np.uint8), 'RGBA')
    if ss > 1: im = im.resize((c.w//ss, c.h//ss), Image.LANCZOS)
    return im
