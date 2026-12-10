"""Verifica el contraste WCAG de los pares de color semánticos en ambos temas.
Uso: python3 scripts/verificar-contraste.py [ruta de _tokens.scss]  (sale con 1 si algún par no cumple)"""
import pathlib, re, sys
ruta = sys.argv[1] if len(sys.argv) > 1 else pathlib.Path(__file__).resolve().parent.parent / 'src/styles/_tokens.scss'
src = open(ruta).read()
def bloque(nombre_regex):
    m = re.search(nombre_regex + r'\s*\{(.*?)\n\}', src, re.S | re.M); return dict(re.findall(r'--([\w-]+):\s*([^;]+);', m.group(1)))
claro = bloque(r'^:root'); oscuro = {**claro, **bloque(r'@mixin tema-oscuro')}
def resolver(t, v):
    while v.startswith('var('): v = t[v[6:-1]]
    return v
def lum(h):
    h = h.lstrip('#'); r,g,b = (int(h[i:i+2],16)/255 for i in (0,2,4))
    f = lambda c: c/12.92 if c <= 0.03928 else ((c+0.055)/1.055)**2.4
    return 0.2126*f(r)+0.7152*f(g)+0.0722*f(b)
def mezclar(rgba, fondo):  # rgb(r g b / a) sobre un fondo hex
    r,g,b,a = map(float, re.findall(r'[\d.]+', rgba)); fh = fondo.lstrip('#')
    return '#' + ''.join('%02x' % round(c*a + int(fh[i:i+2],16)*(1-a)) for c,i in zip((r,g,b),(0,2,4)))
def ratio(a, b): la, lb = sorted((lum(a), lum(b)), reverse=True); return (la+0.05)/(lb+0.05)
pares = [  # (texto, fondo, mínimo)
  ('texto','fondo',4.5), ('texto','superficie',4.5), ('texto-suave','superficie',4.5), ('texto-suave','fondo',4.5),
  ('texto-tenue','superficie',4.5), ('texto-tenue','superficie-sutil',4.5), ('accion-texto','accion',4.5), ('accion-texto','accion-hover',4.5),
  ('enlace','superficie',4.5), ('accion-suave-texto','accion-suave',4.5),
  ('exito-texto','exito-suave',4.5), ('aviso-texto','aviso-suave',4.5), ('peligro-texto','peligro-suave',4.5), ('info-texto','info-suave',4.5),
  ('peligro','superficie',4.5), ('exito','superficie',4.5),
  ('borde-fuerte','superficie',1.4), ('foco','superficie',3), ('foco','fondo',3),
]
fallos = 0
for nombre, t in (('claro', claro), ('oscuro', oscuro)):
    print(f'── {nombre}')
    for a, b, minimo in pares:
        fb = resolver(t, t[b]); fa = resolver(t, t[a])
        if fb.startswith('rgb'): fb = mezclar(fb, resolver(t, t['superficie']))
        if fa.startswith('rgb'): fa = mezclar(fa, fb)
        r = ratio(fa, fb); ok = r >= minimo; fallos += not ok
        print(f"  {'✔' if ok else '✘'} {a:20} sobre {b:18} {r:5.2f}:1 (mín {minimo})")
sys.exit(1 if fallos else 0)
