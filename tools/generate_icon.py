# Generates the ErdibanApp launcher icon (vector layers, PNG mipmaps, F-Droid icon).
# Run from the repository root: python3 tools/generate_icon.py  (needs rsvg-convert)
import os, subprocess
R='app/src'
TEAL, ORANGE, WHITE = '#0F766E', '#E8891C', '#FFFFFF'
BG = {'main': '#F4EFE6', 'dev': '#DCE8E6'}
# Geometry in the 108x108 adaptive-icon space (safe zone: circle r=33 at 54,54)
LEFT  = 'M51,24 A30,30 0 0,0 51,84 Z'
RIGHT = 'M57,24 A30,30 0 0,1 57,84 Z'
EURO_C = 'M64.07,45.57 A11,11 0 1,0 64.07,62.43'
BAR1, BAR2 = 'M41,50.5 L57,50.5', 'M41,57.5 L57,57.5'
RING_L = 'M51,26 A28,28 0 0,0 51,82'
RING_R = 'M57,26 A28,28 0 0,1 57,82'

def vec(body):
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<!-- ErdibanApp launcher icon (108dp adaptive icon layer) -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="108dp"\n    android:height="108dp"\n'
            '    android:viewportWidth="108"\n    android:viewportHeight="108">\n' + body + '</vector>\n')
def fill(d, c): return f'    <path\n        android:fillColor="{c}"\n        android:pathData="{d}" />\n'
def stroke(d, c, w, cap='butt'):
    return (f'    <path\n        android:fillColor="#00000000"\n        android:strokeColor="{c}"\n'
            f'        android:strokeWidth="{w}"\n        android:strokeLineCap="{cap}"\n        android:pathData="{d}" />\n')
euro = stroke(EURO_C, WHITE, 4) + stroke(BAR1, WHITE, 3) + stroke(BAR2, WHITE, 3)
S = 0.75
def grp(body):
    return (f'    <group\n        android:pivotX="54"\n        android:pivotY="54"\n'
            f'        android:scaleX="{S}"\n        android:scaleY="{S}">\n'
            + body.replace('\n    ', '\n        ').replace('    <path', '        <path', 1) + '    </group>\n')
fg = vec(grp(fill(LEFT, TEAL) + fill(RIGHT, ORANGE) + euro))
mono = vec(grp(stroke(RING_L, '#FF000000', 4) + stroke(RING_R, '#FF000000', 4) +
           stroke(EURO_C, '#FF000000', 4) + stroke(BAR1, '#FF000000', 3) + stroke(BAR2, '#FF000000', 3)))
def bg(c): return vec(fill('M0,0 L108,0 L108,108 L0,108 Z', c))

def svg(bgc, view, shape):
    x, y, w = view
    clip = (f'<rect x="{x}" y="{y}" width="{w}" height="{w}" rx="{w*0.22:.2f}"/>' if shape == 'square'
            else f'<circle cx="54" cy="54" r="{w/2}"/>')
    sw = lambda d, width: f'<path d="{d}" fill="none" stroke="{WHITE}" stroke-width="{width}"/>'
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{x} {y} {w} {w}">'
            f'<defs><clipPath id="c">{clip}</clipPath></defs><g clip-path="url(#c)">'
            f'<rect x="0" y="0" width="108" height="108" fill="{bgc}"/>'
            f'<g transform="translate(54 54) scale({S}) translate(-54 -54)">'
            f'<path d="{LEFT}" fill="{TEAL}"/><path d="{RIGHT}" fill="{ORANGE}"/>'
            + sw(EURO_C, 4) + sw(BAR1, 3) + sw(BAR2, 3) + '</g></g></svg>')

def png(svgtext, out, size):
    tmp = '/tmp/erdibanapp_icon.svg'; open(tmp, 'w').write(svgtext)
    subprocess.run(['rsvg-convert', '-w', str(size), '-h', str(size), '-o', out, tmp], check=True)

for flavor in ('main', 'dev'):
    d = f'{R}/{flavor}/res'
    for old in ('drawable-v24/ic_launcher_background.xml',):
        p = f'{d}/{old}'
        if os.path.exists(p): os.remove(p)
    if os.path.isdir(f'{d}/drawable-v24') and not os.listdir(f'{d}/drawable-v24'): os.rmdir(f'{d}/drawable-v24')
    open(f'{d}/drawable/ic_launcher_background.xml', 'w').write(bg(BG[flavor]))
    open(f'{d}/drawable/ic_launcher_foreground.xml', 'w').write(fg)
    open(f'{d}/drawable/ic_launcher_monochrome.xml', 'w').write(mono)
    for name in ('ic_launcher', 'ic_launcher_round'):
        p = f'{d}/mipmap-anydpi-v26/{name}.xml'
        s = open(p).read().replace('<monochrome android:drawable="@drawable/ic_launcher_foreground"/>',
                                   '<monochrome android:drawable="@drawable/ic_launcher_monochrome"/>')
        open(p, 'w').write(s)
    for dens, px in (('mdpi', 48), ('hdpi', 72), ('xhdpi', 96), ('xxhdpi', 144), ('xxxhdpi', 192)):
        png(svg(BG[flavor], (18, 18, 72), 'square'), f'{d}/mipmap-{dens}/ic_launcher.png', px)
        png(svg(BG[flavor], (18, 18, 72), 'round'), f'{d}/mipmap-{dens}/ic_launcher_round.png', px)

import glob
for f in glob.glob('fastlane/metadata/android/*/images/icon.png'):
    png(svg(BG['main'], (18, 18, 72), 'square'), f, 512)
