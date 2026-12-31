# Omni Com texture generator: every texture the test content plugin ships, drawn as flat
# vector SVG in the simplified 2.5D style of the warehouse and arsenal references: solid
# colour blocks, few details, no gradients/filters/shadows, slightly oblique top-down view.
# Written to `web-client/textures-draft/<kind>/<name>.svg` (copied into
# `projects/oc/oc-plugin-test/src/main/resources/textures/`). Run from `web-client/`:
#   python textures-draft\_gen\gen.py
import math
import os


def svg(body, w=64, h=64, view_w=None, view_h=None):
    vw = w if view_w is None else view_w
    vh = h if view_h is None else view_h
    return ('<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {vw} {vh}">'
            .format(w=w, h=h, vw=vw, vh=vh)
            + body + '</svg>')


def w(name, folder, body, width=64, height=64, view_width=None, view_height=None):
    path = os.path.join('textures-draft', folder, name)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        f.write(svg(body, width, height, view_width, view_height))


T = 'tiles'
E = 'entities'
B = 'buildings'
I = 'items'
P = 'projectiles'

# ============================================================================
# Terrain tiles (7): simple flat seamless 64x64 surfaces, average colours kept close.
# ============================================================================

# ---- shared helpers (all `_t_` prefixed so they never collide with gen.py) ----

def _t_n(v):
    s = ('%.2f' % v).rstrip('0').rstrip('.')
    return '0' if s in ('', '-0') else s


def _t_patch(cx, cy, rx, ry, fill):
    """Flat ellipse; repeats across tile edges so the shape stays seamless when tiled."""
    out = []
    xs = [cx] + ([cx + 64] if cx - rx < 0 else []) + ([cx - 64] if cx + rx > 64 else [])
    ys = [cy] + ([cy + 64] if cy - ry < 0 else []) + ([cy - 64] if cy + ry > 64 else [])
    for x in xs:
        for y in ys:
            if x + rx <= 0 or x - rx >= 64 or y + ry <= 0 or y - ry >= 64:
                continue
            out.append('<ellipse cx="%s" cy="%s" rx="%s" ry="%s" fill="%s"/>' % (
                _t_n(x), _t_n(y), _t_n(rx), _t_n(ry), fill))
    return ''.join(out)


def _t_hband(y, thick, amp=0.0, cycles=1, phase=0.0, fill='#000', steps=24):
    """Horizontal wavy band (one full-period sine -> left/right edges match)."""
    top = []
    bottom = []
    for i in range(steps + 1):
        x = 64.0 * i / steps
        off = amp * math.sin(2 * math.pi * cycles * x / 64.0 + phase)
        top.append((x, y + off - thick / 2.0))
        bottom.append((x, y + off + thick / 2.0))
    pts = top + bottom[::-1]
    return '<polygon points="%s" fill="%s"/>' % (
        ' '.join(_t_n(px) + ',' + _t_n(py) for px, py in pts), fill)


def _t_vband(x, thick, amp=0.0, cycles=1, phase=0.0, fill='#000', steps=24):
    """Vertical wavy band (one full-period sine -> top/bottom edges match)."""
    left = []
    right = []
    for i in range(steps + 1):
        y = 64.0 * i / steps
        off = amp * math.sin(2 * math.pi * cycles * y / 64.0 + phase)
        left.append((x + off - thick / 2.0, y))
        right.append((x + off + thick / 2.0, y))
    pts = left + right[::-1]
    return '<polygon points="%s" fill="%s"/>' % (
        ' '.join(_t_n(px) + ',' + _t_n(py) for px, py in pts), fill)


def _t_tuft(x, y, s=1.0, color='#3a7830', width=2.0):
    """Three-blade flat grass tuft (hard strokes, round caps, no shading)."""
    d = 'M{x} {y} Q{a} {b} {c} {e} M{x} {y} Q{f} {g} {h} {i} M{x} {y} Q{j} {k} {l} {m}'.format(
        x=_t_n(x), y=_t_n(y),
        a=_t_n(x - 0.9 * s), b=_t_n(y - 2.6 * s), c=_t_n(x - 2.3 * s), e=_t_n(y - 5.2 * s),
        f=_t_n(x - 0.2 * s), g=_t_n(y - 3.0 * s), h=_t_n(x - 0.3 * s), i=_t_n(y - 6.4 * s),
        j=_t_n(x + 1.0 * s), k=_t_n(y - 2.6 * s), l=_t_n(x + 2.4 * s), m=_t_n(y - 5.0 * s))
    return '<path d="%s" stroke="%s" stroke-width="%s" stroke-linecap="round" fill="none"/>' % (
        d, color, _t_n(width))


def _t_tree(cx, cy, r, dark='#1a5422', mid='#2f8737', light='#49a14d', glint='#64b666'):
    """2.5D canopy: crown top face (mid green) with a flat dark underside rim directly
    below it, plus a lit upper-left clump and a small glint - no cast shadow."""
    parts = [
        '<ellipse cx="%s" cy="%s" rx="%s" ry="%s" fill="%s"/>' % (
            _t_n(cx + 0.8), _t_n(cy + 5.0), _t_n(r * 0.84), _t_n(r * 0.66), dark),
        '<ellipse cx="%s" cy="%s" rx="%s" ry="%s" fill="%s"/>' % (
            _t_n(cx - 0.6), _t_n(cy - 1.6), _t_n(r * 0.96), _t_n(r * 0.78), mid),
        '<ellipse cx="%s" cy="%s" rx="%s" ry="%s" fill="%s"/>' % (
            _t_n(cx - 0.38 * r), _t_n(cy - 0.44 * r), _t_n(0.40 * r), _t_n(0.34 * r), light),
        '<ellipse cx="%s" cy="%s" rx="%s" ry="%s" fill="%s"/>' % (
            _t_n(cx - 0.46 * r), _t_n(cy - 0.54 * r), _t_n(0.18 * r), _t_n(0.15 * r), glint),
    ]
    return ''.join(parts)


def _t_mound(cx, cy, rx, ry, side='#686d76', top='#969ca4', light='#b2b8bf'):
    """2.5D hill: lower dark flank, lighter top face, thin lit ridge along the upper-left."""
    parts = [
        '<ellipse cx="%s" cy="%s" rx="%s" ry="%s" fill="%s"/>' % (
            _t_n(cx + rx * 0.06), _t_n(cy + ry * 0.30), _t_n(rx * 0.92), _t_n(ry * 0.86), side),
        '<ellipse cx="%s" cy="%s" rx="%s" ry="%s" fill="%s"/>' % (
            _t_n(cx - rx * 0.06), _t_n(cy - ry * 0.16), _t_n(rx * 0.94), _t_n(ry * 0.78), top),
        '<ellipse cx="%s" cy="%s" rx="%s" ry="%s" fill="%s"/>' % (
            _t_n(cx - rx * 0.20), _t_n(cy - ry * 0.40), _t_n(rx * 0.48), _t_n(ry * 0.18), light),
    ]
    return ''.join(parts)


_t_ROCK_SHAPES = (
    # 0: blocky boulder - (outer dark silhouette, top face, lit facet) in unit coordinates
    (
        ((-0.96, 0.10), (-0.82, -0.50), (-0.38, -0.90), (0.26, -0.88), (0.76, -0.48),
         (0.94, 0.02), (0.86, 0.52), (0.48, 0.86), (-0.14, 0.94), (-0.64, 0.72), (-0.90, 0.42)),
        ((-0.84, 0.06), (-0.70, -0.46), (-0.32, -0.82), (0.22, -0.78), (0.64, -0.44),
         (0.66, 0.02), (0.44, 0.40), (0.06, 0.56), (-0.34, 0.56), (-0.66, 0.38)),
        ((-0.68, -0.36), (-0.32, -0.72), (0.10, -0.70), (0.20, -0.44), (-0.06, -0.24),
         (-0.46, -0.16), (-0.66, -0.20)),
    ),
    # 1: taller angular boulder
    (
        ((-0.74, 0.24), (-0.68, -0.44), (-0.24, -0.94), (0.32, -0.82), (0.78, -0.22),
         (0.86, 0.42), (0.50, 0.88), (-0.10, 0.92), (-0.58, 0.68)),
        ((-0.64, 0.18), (-0.58, -0.42), (-0.20, -0.84), (0.26, -0.72), (0.62, -0.20),
         (0.60, 0.28), (0.36, 0.60), (-0.04, 0.64), (-0.42, 0.48)),
        ((-0.52, -0.34), (-0.18, -0.74), (0.16, -0.66), (0.10, -0.34), (-0.28, -0.16),
         (-0.48, -0.14)),
    ),
)


def _t_rock(cx, cy, sx, sy, shape=0, dark='#4c5057', mid='#7b8089', light='#9aa0a8'):
    """2.5D faceted boulder: dark lower/right faces, mid top face, lit upper-left facet."""
    outer, top, hi = _t_ROCK_SHAPES[shape]

    def pts(poly):
        return ' '.join(_t_n(cx + px * sx) + ',' + _t_n(cy + py * sy) for px, py in poly)

    return ''.join([
        '<polygon points="%s" fill="%s"/>' % (pts(outer), dark),
        '<polygon points="%s" fill="%s"/>' % (pts(top), mid),
        '<polygon points="%s" fill="%s"/>' % (pts(hi), light),
    ])


def _t_pebble(cx, cy, rx, ry, base, top, glint=None):
    """Small flat stone: base ellipse + lighter top ellipse (+ optional tiny glint)."""
    parts = [
        '<ellipse cx="%s" cy="%s" rx="%s" ry="%s" fill="%s"/>' % (
            _t_n(cx), _t_n(cy + ry * 0.28), _t_n(rx), _t_n(ry * 0.86), base),
        '<ellipse cx="%s" cy="%s" rx="%s" ry="%s" fill="%s"/>' % (
            _t_n(cx - rx * 0.16), _t_n(cy - ry * 0.22), _t_n(rx * 0.72), _t_n(ry * 0.60), top),
    ]
    if glint:
        parts.append('<ellipse cx="%s" cy="%s" rx="%s" ry="%s" fill="%s"/>' % (
            _t_n(cx - rx * 0.36), _t_n(cy - ry * 0.42), _t_n(rx * 0.30), _t_n(ry * 0.22), glint))
    return ''.join(parts)


# ---- water: flat wave bands, a few light crests, nothing busy ----
w('water.svg', T,
  '<rect width="64" height="64" fill="#3b6ea5"/>'
  + _t_hband(11.5, 7.0, amp=2.4, fill='#4479b0')
  + _t_hband(40.5, 9.0, amp=2.4, phase=2.2, fill='#34649a')
  + _t_hband(27.0, 2.2, amp=2.4, phase=1.0, fill='#34649a')
  + '<g fill="none" stroke="#7fb0dc" stroke-width="2.4" stroke-linecap="round">'
  + '<path d="M7 13.4 Q10.5 10.8 14 13.4"/>'
  + '<path d="M35 14.8 Q38.5 12.2 42 14.8"/>'
  + '<path d="M17 40.6 Q20.5 38.0 24 40.6"/>'
  + '<path d="M48 43.0 Q51.5 40.4 55 43.0"/>'
  + '</g>'
  + '<g fill="#a3c8e6">'
  + '<ellipse cx="47" cy="10.0" rx="2.6" ry="0.9"/>'
  + '<ellipse cx="29" cy="39.6" rx="2.4" ry="0.9"/>'
  + '<ellipse cx="58" cy="43.8" rx="2.2" ry="0.8"/>'
  + '</g>'
  + '<g fill="#2f5d8f">'
  + '<circle cx="7" cy="54" r="1.4"/>'
  + '<circle cx="35" cy="55" r="1.3"/>'
  + '<circle cx="55" cy="56.5" r="1.2"/>'
  + '<circle cx="24" cy="24" r="1.3"/>'
  + '</g>')

# ---- sand: two big dune patches, three ripple strokes, four pebbles ----
w('sand.svg', T,
  '<rect width="64" height="64" fill="#d8c690"/>'
  + _t_patch(-4, 21, 18, 10, '#dfcd9b')
  + _t_patch(34, 10, 12, 6, '#dfcd9b')
  + _t_patch(48, 62, 15, 9, '#cdb880')
  + _t_patch(12, 47, 9, 5, '#cdb880')
  + '<g fill="none" stroke="#c2ad74" stroke-width="2.2" stroke-linecap="round">'
  + '<path d="M6 33 Q12 30 18 33"/>'
  + '<path d="M40 28 Q46 25 52 28"/>'
  + '<path d="M27 51 Q33 48 39 51"/>'
  + '</g>'
  + '<g fill="none" stroke="#eddfb4" stroke-width="1.8" stroke-linecap="round">'
  + '<path d="M44 34 Q49 31.5 54 34"/>'
  + '<path d="M44 55 Q49 52.5 54 55"/>'
  + '</g>'
  + _t_pebble(24, 22, 2.8, 1.8, '#b9a46b', '#eddfb4')
  + _t_pebble(56, 40, 2.4, 1.6, '#b9a46b', '#eddfb4')
  + _t_pebble(8, 43, 2.6, 1.7, '#b9a46b', '#eddfb4')
  + _t_pebble(38, 58, 2.2, 1.5, '#b9a46b', '#eddfb4'))

# ---- grass: two light + two dark lawn patches, four tufts, two flowers ----
w('grass.svg', T,
  '<rect width="64" height="64" fill="#5a9e4b"/>'
  + _t_patch(-3, 16, 17, 10, '#64ab58')
  + _t_patch(45, 54, 14, 7.5, '#64ab58')
  + _t_patch(39, 33, 21, 10, '#4f9142')
  + _t_patch(11.5, 49, 11, 6, '#4f9142')
  + _t_tuft(17, 29, 1.0, '#3a7830', 2.2)
  + _t_tuft(48, 15, 0.95, '#3a7830', 2.2)
  + _t_tuft(53, 40, 1.0, '#3a7830', 2.2)
  + _t_tuft(28, 54, 0.95, '#3a7830', 2.2)
  + '<circle cx="37" cy="20" r="2.5" fill="#f2d95c"/>'
  + '<circle cx="37" cy="20" r="0.95" fill="#f3eed8"/>'
  + '<circle cx="8" cy="41" r="2.0" fill="#f3eed8"/>'
  + '<circle cx="8" cy="41" r="0.85" fill="#f2d95c"/>'
  + '<g fill="#64ab58">'
  + '<circle cx="43" cy="45" r="1.4"/>'
  + '<circle cx="25" cy="9" r="1.3"/>'
  + '<circle cx="60" cy="29" r="1.2"/>'
  + '</g>')

# ---- forest: six 2.5D canopies (wrapped copies keep the tile seamless) ----
w('forest.svg', T,
  '<rect width="64" height="64" fill="#256e2b"/>'
  + _t_tree(14, 13, 12)
  + _t_tree(47, 11, 10)
  + _t_tree(33, 37, 13)
  + _t_tree(60, 35, 9) + _t_tree(-4, 35, 9)
  + _t_tree(11, 54, 10) + _t_tree(11, -10, 10)
  + _t_tree(47, 58, 8) + _t_tree(47, -6, 8))

# ---- hill: two rolling 2.5D ridges (lit crest + top face + dark lower face), two
#      small knolls, three tufts and a few stones ----
w('hill.svg', T,
  '<rect width="64" height="64" fill="#858a93"/>'
  + _t_hband(14.0, 7.0, amp=2.4, phase=0.0, fill='#969ca4')
  + _t_hband(11.2, 1.6, amp=2.4, phase=0.0, fill='#b2b8bf')
  + _t_hband(18.8, 3.0, amp=2.4, phase=0.0, fill='#686d76')
  + _t_hband(48.0, 7.0, amp=2.8, phase=2.4, fill='#969ca4')
  + _t_hband(45.2, 1.6, amp=2.8, phase=2.4, fill='#b2b8bf')
  + _t_hband(52.8, 3.0, amp=2.8, phase=2.4, fill='#686d76')
  + _t_mound(36, 32, 13, 6.5)
  + _t_mound(8, 37, 6.5, 4.0)
  + _t_tuft(56, 36, 0.9, '#78866c', 2.2)
  + _t_tuft(49, 24, 0.9, '#78866c', 2.2)
  + '<g fill="#6f747d">'
  + '<circle cx="22" cy="36" r="1.5"/>'
  + '<circle cx="6" cy="8" r="1.4"/>'
  + '<circle cx="58" cy="60" r="1.3"/>'
  + '</g>')

# ---- rock: three faceted 2.5D boulders, three pebbles, two thin cracks ----
w('rock.svg', T,
  '<rect width="64" height="64" fill="#666a72"/>'
  + _t_rock(19, 23, 13.5, 13, 0)
  + _t_rock(46, 42, 12.5, 13.5, 1)
  + _t_rock(53, 13, 8.2, 8.2, 0)
  + _t_pebble(11, 52, 3.4, 2.2, '#4c5057', '#7b8089', '#9aa0a8')
  + _t_pebble(36, 60, 2.8, 1.9, '#4c5057', '#7b8089', '#9aa0a8')
  + _t_pebble(59, 31, 3.0, 2.0, '#4c5057', '#7b8089', '#9aa0a8')
  + '<g fill="none" stroke="#3e4248" stroke-width="1.2" stroke-linecap="round">'
  + '<path d="M17 22 L20 27 L18 32"/>'
  + '<path d="M44 39 L47 44 L45 49"/>'
  + '</g>')

# ---- road: flat shoulders, two wavy wheel ruts with track lines, a few stones ----
w('road.svg', T,
  '<rect width="64" height="64" fill="#8b6f47"/>'
  + '<rect x="0" y="0" width="4" height="64" fill="#816540"/>'
  + '<rect x="60" y="0" width="4" height="64" fill="#816540"/>'
  + _t_vband(20, 7.0, amp=2.0, fill='#7a5f3b')
  + _t_vband(44, 7.0, amp=2.0, fill='#7a5f3b')
  + _t_vband(20, 2.2, amp=2.0, fill='#6c5332')
  + _t_vband(44, 2.2, amp=2.0, fill='#6c5332')
  + _t_pebble(30, 12, 3.2, 2.2, '#9f865d', '#bba27a')
  + _t_pebble(53, 23, 2.6, 1.8, '#9f865d', '#bba27a')
  + _t_pebble(9, 30, 2.8, 1.9, '#9f865d', '#bba27a')
  + _t_pebble(54, 49, 3.0, 2.0, '#9f865d', '#bba27a')
  + _t_pebble(31, 56, 2.4, 1.6, '#9f865d', '#bba27a')
  + '<g fill="#6c5332">'
  + '<circle cx="37" cy="27" r="1.3"/>'
  + '<circle cx="27" cy="42" r="1.2"/>'
  + '<circle cx="49" cy="35" r="1.2"/>'
  + '</g>')

# ============================================================================
# Units (10): simplified 3/4 top-down bodies, rotation=0 faces up, no front faces,
# no shadows; the humanoid/creature bodies are read from above (head/shoulder tops).
# ============================================================================

def _u_wrench(tx, ty, deg, line, grip):
    """One flat open-end wrench, pointing up in local space, hung on a small rotated group."""
    return (
        '<g transform="translate({x},{y}) rotate({d})">'
        '<rect x="-2.6" y="-4" width="5.2" height="14" rx="1.4" fill="#c9ced4" stroke="{line}" stroke-width="1.6"/>'
        '<path d="M-5.2 -13 H-2 V-9 H2 V-13 H5.2 V-4.6 H-5.2 Z" fill="#c9ced4" stroke="{line}" stroke-width="1.6" stroke-linejoin="round"/>'
        '<rect x="-2.6" y="-5.6" width="5.2" height="2.8" fill="{grip}"/>'
        '</g>'
    ).format(x=tx, y=ty, d=deg, line=line, grip=grip)


# ---------------------------------------------------------------- player
# Seen from above: wide blue shoulders/back behind + below, big yellow helmet on top (dark
# gold brim, flat pale ridge, blue visor strip along the front edge), yellow band across the
# back, and the right arm reaching forward-right with the wrench pointing up. No face, no
# left arm, no legs.
w('player.svg', E, (
    '<rect x="10" y="30" width="44" height="22" rx="11" fill="#2c528c" stroke="#1b2531" stroke-width="2.2"/>'
    '<rect x="12" y="30" width="40" height="15" rx="8" fill="#3f6fb5"/>'
    '<rect x="18" y="40" width="28" height="4.5" rx="2" fill="#e8c14a"/>'
    '<rect x="14" y="30" width="36" height="9" rx="4.5" fill="#d3a833" stroke="#1b2531" stroke-width="2.2"/>'
    '<rect x="18" y="9" width="28" height="27" rx="12" fill="#e8c14a" stroke="#1b2531" stroke-width="2.2"/>'
    '<rect x="30" y="11" width="4" height="12" rx="2" fill="#f4c542"/>'
    '<rect x="21" y="31.5" width="22" height="5.5" rx="2.7" fill="#223f6b"/>'
    '<rect x="44" y="28" width="11" height="16" rx="5.5" fill="#3f6fb5" stroke="#1b2531" stroke-width="2.2"/>'
    + _u_wrench(47, 27, 14, '#1b2531', '#e8c14a') +
    '<circle cx="46" cy="31.5" r="4.8" fill="#e8c14a" stroke="#1b2531" stroke-width="2"/>'
))

# ---------------------------------------------------------------- creative-player
# Same top-down player body/helmet/wrench; creative mode adds a gold crown (purple gem), a
# purple right arm + purple wrench grip, and a gold four-point star badge on the blue back
# (replacing the player's yellow back band). Blue/gold base kept, distinct at 36px.
w('creative-player.svg', E, (
    '<rect x="10" y="30" width="44" height="22" rx="11" fill="#2c528c" stroke="#1b2531" stroke-width="2.2"/>'
    '<rect x="12" y="30" width="40" height="15" rx="8" fill="#3f6fb5"/>'
    '<polygon points="32,37 33.46,40.54 37,42 33.46,43.46 32,47 30.54,43.46 27,42 30.54,40.54" fill="#ffd54a" stroke="#1b2531" stroke-width="1.8" stroke-linejoin="round"/>'
    '<rect x="14" y="30" width="36" height="9" rx="4.5" fill="#d3a833" stroke="#1b2531" stroke-width="2.2"/>'
    '<rect x="18" y="9" width="28" height="27" rx="12" fill="#e8c14a" stroke="#1b2531" stroke-width="2.2"/>'
    '<rect x="30" y="11" width="4" height="12" rx="2" fill="#f4c542"/>'
    '<rect x="21" y="31.5" width="22" height="5.5" rx="2.7" fill="#223f6b"/>'
    '<polygon points="23,14 23,8 27.5,11 32,6 36.5,11 41,8 41,14" fill="#ffd54a" stroke="#1b2531" stroke-width="1.8" stroke-linejoin="round"/>'
    '<circle cx="32" cy="11" r="1.7" fill="#7a5cc4"/>'
    '<rect x="44" y="28" width="11" height="16" rx="5.5" fill="#7a5cc4" stroke="#1b2531" stroke-width="2.2"/>'
    + _u_wrench(47, 27, 14, '#1b2531', '#7a5cc4') +
    '<circle cx="46" cy="31.5" r="4.8" fill="#e8c14a" stroke="#1b2531" stroke-width="2"/>'
))

# ---------------------------------------------------------------- builder-unit
# Orange overalls (dark near/back face, yellow high-vis band across the back), white hard
# hat on top (orange roof band + dark visor strip along the front edge), orange arm reaching
# forward-right, brown glove and the wrench pointing up. No face, no left arm, no legs.
w('builder-unit.svg', E, (
    '<rect x="10" y="30" width="44" height="22" rx="11" fill="#c97522" stroke="#2a211a" stroke-width="2.2"/>'
    '<rect x="12" y="30" width="40" height="15" rx="8" fill="#e08a2e"/>'
    '<rect x="18" y="40" width="28" height="4.5" rx="2" fill="#e8c14a"/>'
    '<rect x="14" y="30" width="36" height="9" rx="4.5" fill="#d8d2c4" stroke="#2a211a" stroke-width="2.2"/>'
    '<rect x="18" y="9" width="28" height="27" rx="12" fill="#f2efe7" stroke="#2a211a" stroke-width="2.2"/>'
    '<rect x="21" y="13.5" width="22" height="5" rx="2.5" fill="#e08a2e"/>'
    '<rect x="21" y="31.5" width="22" height="5.5" rx="2.7" fill="#2a211a"/>'
    '<rect x="44" y="28" width="11" height="16" rx="5.5" fill="#e08a2e" stroke="#2a211a" stroke-width="2.2"/>'
    + _u_wrench(47, 27, 14, '#2a211a', '#e8c14a') +
    '<circle cx="46" cy="31.5" r="4.8" fill="#6b4f32" stroke="#2a211a" stroke-width="2"/>'
))

# ---------------------------------------------------------------- soldier
# Olive uniform (dark near/back face, yellow rank bar on the back), dark-green helmet on top
# (flat dark ridge + dark visor strip), green arm reaching forward-right, dark glove and the
# rifle pointing up (wood stock, dark receiver/barrel, flat grey top strip, muzzle brake).
# No face, no left arm, no legs.
w('soldier.svg', E, (
    '<rect x="10" y="30" width="44" height="22" rx="11" fill="#43512f" stroke="#1b2119" stroke-width="2.2"/>'
    '<rect x="12" y="30" width="40" height="15" rx="8" fill="#5d6b43"/>'
    '<rect x="25" y="40.5" width="14" height="4" rx="2" fill="#e8c14a"/>'
    '<rect x="14" y="30" width="36" height="9" rx="4.5" fill="#2f3a26" stroke="#1b2119" stroke-width="2.2"/>'
    '<rect x="18" y="9" width="28" height="27" rx="12" fill="#3a472c" stroke="#1b2119" stroke-width="2.2"/>'
    '<rect x="30" y="11" width="4" height="12" rx="2" fill="#2f3a26"/>'
    '<rect x="21" y="31.5" width="22" height="5.5" rx="2.7" fill="#1b2119"/>'
    '<rect x="44" y="28" width="11" height="16" rx="5.5" fill="#5d6b43" stroke="#1b2119" stroke-width="2.2"/>'
    '<g transform="translate(45.5,31) rotate(12)">'
    '<rect x="-3.6" y="4" width="7.2" height="14" rx="2" fill="#6b4f32" stroke="#1b2119" stroke-width="1.6"/>'
    '<rect x="-3.6" y="-5" width="7.2" height="10" fill="#2a2e33" stroke="#1b2119" stroke-width="1.6"/>'
    '<rect x="-2" y="-14" width="4" height="11" fill="#2a2e33" stroke="#1b2119" stroke-width="1.4"/>'
    '<rect x="-0.8" y="-13" width="1.6" height="8" fill="#555c63"/>'
    '<rect x="-2.6" y="-18" width="5.2" height="3.5" rx="1" fill="#2a2e33" stroke="#1b2119" stroke-width="1.4"/>'
    '</g>'
    '<circle cx="46" cy="33.5" r="4.8" fill="#2f3a26" stroke="#1b2119" stroke-width="2"/>'
))

# ---------------------------------------------------------------- base-truck
# Top-down 3/4 truck facing up: blue-grey cab ROOF in front (yellow roof beacon, yellow/black
# hazard bar, dark near face) + wooden cargo bed behind (planks, X crate, olive tarp roll,
# dark near side) + four dark wheels. No windshield-as-a-face, no mirrors, no headlights.
w('base-truck.svg', E, (
    '<rect x="8" y="14" width="7" height="12" rx="3" fill="#263a4c" stroke="#1b2531" stroke-width="2.2"/>'
    '<rect x="49" y="14" width="7" height="12" rx="3" fill="#263a4c" stroke="#1b2531" stroke-width="2.2"/>'
    '<rect x="8" y="38" width="7" height="12" rx="3" fill="#263a4c" stroke="#1b2531" stroke-width="2.2"/>'
    '<rect x="49" y="38" width="7" height="12" rx="3" fill="#263a4c" stroke="#1b2531" stroke-width="2.2"/>'
    '<rect x="15" y="27" width="34" height="30" rx="4" fill="#6b4a26" stroke="#1b2531" stroke-width="2.2"/>'
    '<rect x="17" y="29" width="30" height="21" fill="#c9a05e"/>'
    '<path d="M17 36.3 H47 M17 43.3 H47" stroke="#8a6a34" stroke-width="2"/>'
    '<rect x="17" y="50" width="30" height="5" fill="#8a6a34"/>'
    '<rect x="19" y="31" width="13" height="13" rx="1" fill="#c9a05e" stroke="#1b2531" stroke-width="1.8"/>'
    '<path d="M19.8 31.8 L31.2 43.2 M31.2 31.8 L19.8 43.2" stroke="#8a6a34" stroke-width="2"/>'
    '<rect x="35" y="35" width="11" height="8" rx="4" fill="#77865a" stroke="#1b2531" stroke-width="1.8"/>'
    '<rect x="38.5" y="35" width="3" height="8" fill="#56643e"/>'
    '<rect x="15" y="7" width="34" height="24" rx="6" fill="#3f5f7a" stroke="#1b2531" stroke-width="2.2"/>'
    '<rect x="15" y="7" width="34" height="18" rx="6" fill="#5a7d9a"/>'
    '<rect x="29" y="9.5" width="6" height="5" rx="2" fill="#e8c14a" stroke="#1b2531" stroke-width="1.6"/>'
    '<rect x="18" y="18" width="28" height="5" rx="1.5" fill="#e8c14a" stroke="#1b2531" stroke-width="1.6"/>'
    '<path d="M23 23 l3.6 -5 M30 23 l3.6 -5 M37 23 l3.6 -5 M44 23 l3.6 -5" stroke="#1b2531" stroke-width="2.4" fill="none"/>'
))

# ---------------------------------------------------------------- tank-hull
# Olive hull (light front glacis + yellow headlights, dark rear deck with vents) on dark
# tracks with flat tread bars; a dark mounting ring at (32,32) that tank-turret sits on.
w('tank-hull.svg', E, (
    '<rect x="9" y="12" width="9" height="40" rx="4.5" fill="#2c312a" stroke="#1c221c" stroke-width="2.2"/>'
    '<rect x="46" y="12" width="9" height="40" rx="4.5" fill="#2c312a" stroke="#1c221c" stroke-width="2.2"/>'
    '<g fill="#454c3f">'
    '<rect x="11" y="16" width="5.5" height="3.8" rx="1"/><rect x="11" y="24" width="5.5" height="3.8" rx="1"/>'
    '<rect x="11" y="32" width="5.5" height="3.8" rx="1"/><rect x="11" y="40" width="5.5" height="3.8" rx="1"/>'
    '<rect x="11" y="48" width="5.5" height="3.8" rx="1"/>'
    '<rect x="47.5" y="16" width="5.5" height="3.8" rx="1"/><rect x="47.5" y="24" width="5.5" height="3.8" rx="1"/>'
    '<rect x="47.5" y="32" width="5.5" height="3.8" rx="1"/><rect x="47.5" y="40" width="5.5" height="3.8" rx="1"/>'
    '<rect x="47.5" y="48" width="5.5" height="3.8" rx="1"/>'
    '</g>'
    '<rect x="16" y="10" width="32" height="44" rx="6" fill="#6b7a4a" stroke="#1c221c" stroke-width="2.2"/>'
    '<rect x="18" y="11" width="28" height="9" rx="3" fill="#7d8c5a"/>'
    '<rect x="18.5" y="12" width="4" height="3.5" rx="1" fill="#e8c14a" stroke="#1c221c" stroke-width="1.2"/>'
    '<rect x="41.5" y="12" width="4" height="3.5" rx="1" fill="#e8c14a" stroke="#1c221c" stroke-width="1.2"/>'
    '<circle cx="32" cy="32" r="15" fill="#4d5836" stroke="#1c221c" stroke-width="2.2"/>'
    '<rect x="22" y="49" width="20" height="4.5" rx="1.5" fill="#3a4229"/>'
    '<g fill="#2c312a">'
    '<rect x="25" y="50.2" width="3" height="2.2"/><rect x="30.5" y="50.2" width="3" height="2.2"/>'
    '<rect x="36" y="50.2" width="3" height="2.2"/>'
    '</g>'
))

# ---------------------------------------------------------------- tank-turret
# Military-green turret around the (32,32) pivot: flat lighter top face, dark rim, hatch,
# yellow rear marking; barrel points straight up (muzzle brake with dark slots). Drawn to
# sit on tank-hull's r=15 ring at the same 64x64 scale.
w('tank-turret.svg', E, (
    '<rect x="28.5" y="9" width="7" height="21" fill="#4d5836" stroke="#1c221c" stroke-width="2.2"/>'
    '<rect x="29.8" y="10" width="3.4" height="19" fill="#6b7a4a"/>'
    '<rect x="25.5" y="3" width="13" height="9" rx="2" fill="#3f4a2f" stroke="#1c221c" stroke-width="2.2"/>'
    '<rect x="28.5" y="5" width="2.4" height="5" fill="#1c221c"/>'
    '<rect x="33.1" y="5" width="2.4" height="5" fill="#1c221c"/>'
    '<circle cx="32" cy="32" r="12" fill="#4d5836" stroke="#1c221c" stroke-width="2.2"/>'
    '<circle cx="32" cy="30.2" r="10.2" fill="#6b7a4a"/>'
    '<rect x="25" y="27" width="14" height="8" rx="3" fill="#3f4a2f" stroke="#1c221c" stroke-width="1.8"/>'
    '<rect x="28" y="40" width="8" height="4" rx="1" fill="#e8c14a" stroke="#1c221c" stroke-width="1.4"/>'
))

# ---------------------------------------------------------------- zombie
# Seen from above: grey-green head top (light top face, dark rim), two arms with clawed
# hands reaching forward at the sides, and a dark ragged shirt back with a torn skin patch.
# Only two tiny red eye glints on the head's FRONT edge (no sockets, no mouth, no teeth).
# No face, no legs.
w('zombie.svg', E, (
    '<rect x="10" y="18" width="10" height="24" rx="5" fill="#66755a" stroke="#22291f" stroke-width="2.2"/>'
    '<rect x="44" y="20" width="10" height="23" rx="5" fill="#66755a" stroke="#22291f" stroke-width="2.2"/>'
    '<polygon points="16,31 48,31 48,48 45,54 41,49 38,55 34,50 31,53 27,49 23,53 19,49 16,52" fill="#4b5345" stroke="#22291f" stroke-width="2.2" stroke-linejoin="round"/>'
    '<rect x="28" y="39" width="8" height="7" rx="2" fill="#8a9a78"/>'
    '<rect x="18" y="10" width="28" height="28" rx="13" fill="#66755a" stroke="#22291f" stroke-width="2.2"/>'
    '<rect x="20" y="10" width="24" height="22" rx="11" fill="#8a9a78"/>'
    '<rect x="13.8" y="9.5" width="2.8" height="5" rx="1.2" fill="#8a9a78" stroke="#22291f" stroke-width="1.6"/>'
    '<rect x="17.2" y="9" width="2.8" height="5" rx="1.2" fill="#8a9a78" stroke="#22291f" stroke-width="1.6"/>'
    '<rect x="44.3" y="12" width="2.8" height="5" rx="1.2" fill="#8a9a78" stroke="#22291f" stroke-width="1.6"/>'
    '<rect x="47.7" y="12.5" width="2.8" height="5" rx="1.2" fill="#8a9a78" stroke="#22291f" stroke-width="1.6"/>'
    '<circle cx="17" cy="16.5" r="5.2" fill="#8a9a78" stroke="#22291f" stroke-width="2.2"/>'
    '<circle cx="47.5" cy="18.5" r="5.2" fill="#8a9a78" stroke="#22291f" stroke-width="2.2"/>'
    '<circle cx="28.5" cy="15.5" r="1.5" fill="#e0503a"/>'
    '<circle cx="35.5" cy="15.5" r="1.5" fill="#e0503a"/>'
))

# ---------------------------------------------------------------- demon
# Seen from above: deep-red head top with two bone horns pointing forward/up, two clawed
# hands reaching forward at the sides, a lava diamond on the back, and only two tiny yellow
# eye glints on the head's FRONT edge (no mouth, no teeth, no sockets). No face, no legs.
w('demon.svg', E, (
    '<path d="M26 21 Q20 18 20.5 10" fill="none" stroke="#2a1111" stroke-width="9" stroke-linecap="round"/>'
    '<path d="M38 21 Q44 18 43.5 10" fill="none" stroke="#2a1111" stroke-width="9" stroke-linecap="round"/>'
    '<path d="M26 21 Q20 18 20.5 10" fill="none" stroke="#e0cf9f" stroke-width="5.5" stroke-linecap="round"/>'
    '<path d="M38 21 Q44 18 43.5 10" fill="none" stroke="#e0cf9f" stroke-width="5.5" stroke-linecap="round"/>'
    '<rect x="8" y="20" width="11" height="23" rx="5.5" fill="#a82424" stroke="#2a1111" stroke-width="2.2"/>'
    '<rect x="45" y="23" width="11" height="22" rx="5.5" fill="#a82424" stroke="#2a1111" stroke-width="2.2"/>'
    '<rect x="12" y="31" width="40" height="23" rx="11" fill="#6a1616" stroke="#2a1111" stroke-width="2.2"/>'
    '<rect x="14" y="31" width="36" height="16" rx="9" fill="#a82424"/>'
    '<polygon points="32,37.5 37,43 32,48.5 27,43" fill="#ff8a30" stroke="#2a1111" stroke-width="1.8" stroke-linejoin="round"/>'
    '<polygon points="32,40.2 34.6,43 32,45.8 29.4,43" fill="#ffd27a"/>'
    '<rect x="18" y="10" width="28" height="28" rx="13" fill="#6a1616" stroke="#2a1111" stroke-width="2.2"/>'
    '<rect x="20" y="10" width="24" height="22" rx="11" fill="#a82424"/>'
    '<polygon points="9.8,19.5 11.6,12.5 13.8,19.5" fill="#e0cf9f" stroke="#2a1111" stroke-width="1.6" stroke-linejoin="round"/>'
    '<polygon points="14.2,19.5 16.2,13 18.4,19.5" fill="#e0cf9f" stroke="#2a1111" stroke-width="1.6" stroke-linejoin="round"/>'
    '<polygon points="45.8,22.5 47.6,15.5 49.8,22.5" fill="#e0cf9f" stroke="#2a1111" stroke-width="1.6" stroke-linejoin="round"/>'
    '<polygon points="50.2,22.5 52.2,16 54.4,22.5" fill="#e0cf9f" stroke="#2a1111" stroke-width="1.6" stroke-linejoin="round"/>'
    '<circle cx="14.5" cy="18.5" r="5.2" fill="#a82424" stroke="#2a1111" stroke-width="2.2"/>'
    '<circle cx="50.5" cy="21.5" r="5.2" fill="#a82424" stroke="#2a1111" stroke-width="2.2"/>'
    '<polygon points="25.3,12.6 28.5,13.3 28.1,15 25.7,14.4" fill="#ffd27a"/>'
    '<polygon points="38.7,12.6 35.5,13.3 35.9,15 38.3,14.4" fill="#ffd27a"/>'
))

# ---------------------------------------------------------------- hellhound
# Seen from above, nose forward: pointed ears, long grey-purple snout with a dark nose at
# its tip, only two tiny yellow eye glints beside the snout base (no fangs, no mouth, no
# face), a lighter back with an orange fire crack and shoulder spikes, four legs with dark
# paws, and a flat orange/yellow flame tail.
w('hellhound.svg', E, (
    '<rect x="10" y="17" width="11" height="17" rx="5" fill="#4a3a5a" stroke="#1c1626" stroke-width="2.2"/>'
    '<rect x="43" y="17" width="11" height="17" rx="5" fill="#4a3a5a" stroke="#1c1626" stroke-width="2.2"/>'
    '<rect x="10" y="35" width="11" height="16" rx="5" fill="#4a3a5a" stroke="#1c1626" stroke-width="2.2"/>'
    '<rect x="43" y="35" width="11" height="16" rx="5" fill="#4a3a5a" stroke="#1c1626" stroke-width="2.2"/>'
    '<rect x="9" y="16" width="13" height="7" rx="3.5" fill="#2e2238" stroke="#1c1626" stroke-width="2.2"/>'
    '<rect x="42" y="16" width="13" height="7" rx="3.5" fill="#2e2238" stroke="#1c1626" stroke-width="2.2"/>'
    '<rect x="9" y="45" width="13" height="6.5" rx="3.2" fill="#2e2238" stroke="#1c1626" stroke-width="2.2"/>'
    '<rect x="42" y="45" width="13" height="6.5" rx="3.2" fill="#2e2238" stroke="#1c1626" stroke-width="2.2"/>'
    '<rect x="30" y="43" width="4" height="11" rx="2" fill="#3a2a4a" stroke="#1c1626" stroke-width="2"/>'
    '<path d="M32 48 C26 51 24 56 26.5 60 C29 57.5 30 56.5 32 54.5 C34 56.5 35 57.5 37.5 60 C40 56 38 51 32 48 Z" fill="#ff8a30" stroke="#1c1626" stroke-width="1.8" stroke-linejoin="round"/>'
    '<path d="M32 51.5 C29 54 28.5 57 32 59 C35.5 57 35 54 32 51.5 Z" fill="#ffd27a"/>'
    '<rect x="22" y="20" width="20" height="28" rx="9" fill="#3a2a4a" stroke="#1c1626" stroke-width="2.2"/>'
    '<rect x="23" y="20" width="18" height="23" rx="8" fill="#5a4870"/>'
    '<path d="M30.5 30 L33.5 34 L30.5 37.5 L33.5 41.5 L31 45" fill="none" stroke="#ff8a30" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/>'
    '<polygon points="22.5,27 15,25 22.5,33" fill="#6d5a86" stroke="#1c1626" stroke-width="2" stroke-linejoin="round"/>'
    '<polygon points="41.5,27 49,25 41.5,33" fill="#6d5a86" stroke="#1c1626" stroke-width="2" stroke-linejoin="round"/>'
    '<polygon points="22,13 20,6 29,10" fill="#4a3a5a" stroke="#1c1626" stroke-width="2.2" stroke-linejoin="round"/>'
    '<polygon points="42,13 44,6 35,10" fill="#4a3a5a" stroke="#1c1626" stroke-width="2.2" stroke-linejoin="round"/>'
    '<rect x="20" y="8" width="24" height="20" rx="8" fill="#3a2a4a" stroke="#1c1626" stroke-width="2.2"/>'
    '<rect x="21" y="9" width="22" height="16" rx="7" fill="#5a4870"/>'
    '<rect x="28.5" y="3" width="7" height="13" rx="3.5" fill="#6d5a86" stroke="#1c1626" stroke-width="2"/>'
    '<rect x="30.5" y="3.2" width="3" height="2.6" rx="1.2" fill="#1c1626"/>'
    '<circle cx="25" cy="13.5" r="1.6" fill="#ffd27a"/>'
    '<circle cx="39" cy="13.5" r="1.6" fill="#ffd27a"/>'
))

# ============================================================================
# World objects (11): four old buildings, shells / laser / portal / pipe and the two items.
# ============================================================================

# Everything below is self-contained: `_w_` helpers + w(...) calls only, meant to be pasted
# after the shared header of textures-draft/_gen/gen.py (math/os/svg/w/B/I/P already defined).


def _w_ingot(x, y):
    """A single 3/4 iron ingot: light top face, front face, darker right side. 20x12."""
    return (
        '<polygon points="{x},{y1} {x2},{y0} {x3},{y1} {x4},{y2}" fill="#c9ced4"/>'
        '<polygon points="{x},{y1} {x4},{y2} {x4},{y3} {x},{y4}" fill="#8a8f98"/>'
        '<polygon points="{x4},{y2} {x3},{y1} {x3},{y3} {x4},{y3}" fill="#6b7480"/>'
    ).format(
        x=x, x2=x + 8, x3=x + 20, x4=x + 12.5,
        y0=y, y1=y + 3, y2=y + 6.5, y3=y + 12.5, y4=y + 9,
    )


# ---------------------------------------------------------------------------
# iron-mine 64x64 (1x1, full bleed): hillside rock face with timber-framed tunnel,
# rails + ore cart coming out of it, two ore piles. Earth browns from warehouse.
# ---------------------------------------------------------------------------
w('iron-mine.svg', B,
  '<rect width="64" height="64" fill="#8a6d4f"/>'
  '<rect x="0" y="0" width="64" height="4" fill="#75593c"/>'
  '<rect x="0" y="60" width="64" height="4" fill="#75593c"/>'
  '<rect x="0" y="0" width="4" height="64" fill="#75593c"/>'
  '<rect x="60" y="0" width="4" height="64" fill="#75593c"/>'
  # packed-dirt path leading out of the tunnel to the near edge
  '<rect x="23" y="38" width="18" height="22" fill="#7d6347"/>'
  # hillside: lit top face + dark front face
  '<rect x="6" y="6" width="52" height="16" fill="#6a5137"/>'
  '<polygon points="8,9 13,7 19,8.5 19,12 14,13.5 8,13" fill="#7d6347"/>'
  '<polygon points="43,9.5 48,8 55,9.5 55,13.5 50,14.5 43,13.5" fill="#7d6347"/>'
  '<rect x="6" y="22" width="52" height="16" fill="#4e4034"/>'
  # tunnel mouth (dark arch) + timber lintel + posts
  '<circle cx="32" cy="33" r="7" fill="#241c17"/>'
  '<rect x="25" y="33" width="14" height="5" fill="#241c17"/>'
  '<rect x="18" y="22" width="28" height="5" fill="#c29a5c"/>'
  '<rect x="19" y="27" width="5" height="11" fill="#a07a46"/>'
  '<rect x="40" y="27" width="5" height="11" fill="#a07a46"/>'
  # lantern inside the tunnel
  '<circle cx="32" cy="29.5" r="2" fill="#2f343c"/>'
  '<circle cx="32" cy="29.5" r="1.2" fill="#e8c14a"/>'
  # sleeper track running from the tunnel towards the viewer
  '<rect x="26" y="39" width="13" height="2" fill="#5f482f"/>'
  '<rect x="26" y="44" width="13" height="2" fill="#5f482f"/>'
  '<rect x="26" y="49" width="13" height="2" fill="#5f482f"/>'
  '<rect x="26" y="55" width="13" height="2" fill="#5f482f"/>'
  '<rect x="28" y="38" width="2.5" height="22" fill="#a3a8b0"/>'
  '<rect x="33.5" y="38" width="2.5" height="22" fill="#a3a8b0"/>'
  # ore cart: top rim + dark interior with ore lumps, front face, wheels
  '<rect x="24" y="49" width="16" height="6" fill="#6b7480"/>'
  '<rect x="25.5" y="50" width="13" height="4" fill="#3f4650"/>'
  '<polygon points="27,52 28.5,49.5 32,48.4 35.5,49.6 37,52" fill="#8a8f98"/>'
  '<polygon points="29.5,49.8 32,48.9 34.5,50 32,51" fill="#c9ced4"/>'
  '<rect x="24" y="55" width="16" height="5" fill="#4a525d"/>'
  '<rect x="24" y="55" width="16" height="1.5" fill="#5f666e"/>'
  '<circle cx="28" cy="60" r="2.4" fill="#2f343c"/>'
  '<circle cx="36" cy="60" r="2.4" fill="#2f343c"/>'
  '<circle cx="28" cy="60" r="1" fill="#8a8f98"/>'
  '<circle cx="36" cy="60" r="1" fill="#8a8f98"/>'
  # ore pile (left): big rock + small rock, each with a flat top facet
  '<polygon points="6,59 8,53 12,50 17,52 20,57 19,60 8,60" fill="#8a8f98"/>'
  '<polygon points="9,54 12,51 16,52.5 14,55 10,55.5" fill="#c9ced4"/>'
  '<polygon points="16,60 17,56 21,57 22,60" fill="#6b7480"/>'
  '<polygon points="18,57 20,57.5 20,59 18.5,59" fill="#a3a8b0"/>'
  # ore pile (right)
  '<polygon points="43,59 45,54 49,51 54,53 57,58 56,60 45,60" fill="#8a8f98"/>'
  '<polygon points="46,55 49,52 53,53.5 51,56 47,56.5" fill="#c9ced4"/>'
  '<polygon points="52,60 54,56 58,57 59,60" fill="#6b7480"/>'
  '<polygon points="55,57.5 57,58 57,59 55.5,59" fill="#a3a8b0"/>',
  64, 64)

# ---------------------------------------------------------------------------
# smelter 128x128 (2x2, full bleed): dark brick furnace with a flat fire mouth,
# chimney on the upper right, hazard band, three iron ingots in front.
# ---------------------------------------------------------------------------
w('smelter.svg', B,
  '<rect width="128" height="128" fill="#3a302c"/>'
  '<rect x="0" y="0" width="128" height="8" fill="#2a211d"/>'
  '<rect x="0" y="120" width="128" height="8" fill="#2a211d"/>'
  '<rect x="0" y="0" width="8" height="128" fill="#2a211d"/>'
  '<rect x="120" y="0" width="8" height="128" fill="#2a211d"/>'
  # furnace top face (lit) + hatch + a few brick seams
  '<rect x="12" y="24" width="72" height="22" fill="#7a4a38"/>'
  '<rect x="22" y="28" width="18" height="10" rx="2" fill="#4e2e26"/>'
  '<rect x="25" y="30" width="12" height="6" rx="1" fill="#6a4033"/>'
  '<rect x="48" y="29" width="14" height="2" fill="#6a4033"/>'
  '<rect x="48" y="38" width="10" height="2" fill="#6a4033"/>'
  # furnace front face (darker) + a few brick blocks
  '<rect x="12" y="46" width="72" height="50" fill="#5a352b"/>'
  '<rect x="12" y="46" width="72" height="3" fill="#6e4234"/>'
  '<rect x="16" y="64" width="10" height="6" fill="#6a4033"/>'
  '<rect x="70" y="60" width="10" height="6" fill="#6a4033"/>'
  '<rect x="72" y="72" width="8" height="5" fill="#4e2e26"/>'
  # hazard band along the base of the front face
  '<rect x="12" y="86" width="72" height="8" fill="#2f343c"/>'
  '<path d="M14 94 l5 -8 h5 l-5 8 z M24 94 l5 -8 h5 l-5 8 z M34 94 l5 -8 h5 l-5 8 z M44 94 l5 -8 h5 l-5 8 z M54 94 l5 -8 h5 l-5 8 z M64 94 l5 -8 h5 l-5 8 z M74 94 l5 -8 h5 l-5 8 z" fill="#e8c14a"/>'
  # fire mouth: dark arch + flat three-tone flame
  '<path d="M32 86 V70 A16 16 0 0 1 64 70 V86 Z" fill="#241c17"/>'
  '<path d="M36 86 V74 Q36 66 42 66 Q43 60 48 58 Q53 60 54 66 Q60 66 60 74 V86 Z" fill="#ff7a29"/>'
  '<path d="M41 86 V77 Q41 71 45 71 Q46 65 48 64 Q50 65 51 71 Q55 71 55 77 V86 Z" fill="#ffb03a"/>'
  '<path d="M45 86 V81 Q45 78 48 77 Q51 78 51 81 V86 Z" fill="#ffd27a"/>'
  # chimney standing on the top face: side face + highlight strip + top rim/hole
  '<rect x="66" y="8" width="16" height="34" fill="#6a5a52"/>'
  '<rect x="66" y="8" width="4" height="34" fill="#8a7a66"/>'
  '<rect x="78" y="8" width="4" height="34" fill="#4a3a35"/>'
  '<rect x="66" y="22" width="16" height="3" fill="#4a3a35"/>'
  '<rect x="63" y="37" width="22" height="6" rx="2" fill="#5a463c"/>'
  '<rect x="64" y="6" width="20" height="5" rx="2" fill="#4a3a35"/>'
  '<ellipse cx="74" cy="6.5" rx="7" ry="2" fill="#241c17"/>'
  # coal heap in the left foreground
  '<polygon points="13,117 15,109 19,107 24,109 27,113 26,118 18,119" fill="#2a211d"/>'
  '<polygon points="17,110 20,108.5 23,110 21,112.5 17,113" fill="#5a463c"/>'
  '<polygon points="27,118 29,113 33,114 35,117 33,119 28,119" fill="#2a211d"/>'
  '<polygon points="30,114.5 33,115.5 32,117.5 30,117.5" fill="#5a463c"/>'
  # three iron ingots stacked in the right foreground
  + _w_ingot(78, 106) + _w_ingot(99, 106) + _w_ingot(89, 99),
  128, 128)

# ---------------------------------------------------------------------------
# turret-post-base 64x64 (1x1, full bleed): square platform seen from above-front,
# hazard stripes on the far edge and the front face, corner bolts, central mount
# ring that peeks out around the rotating turret layer.
# ---------------------------------------------------------------------------
w('turret-post-base.svg', B,
  '<rect width="64" height="64" fill="#3f4650"/>'
  '<rect x="0" y="0" width="64" height="4" fill="#2f343c"/>'
  '<rect x="0" y="60" width="64" height="4" fill="#2f343c"/>'
  '<rect x="0" y="0" width="4" height="64" fill="#2f343c"/>'
  '<rect x="60" y="0" width="4" height="64" fill="#2f343c"/>'
  # platform top face + hazard band along its far edge
  '<rect x="4" y="4" width="56" height="46" fill="#6b7480"/>'
  '<rect x="4" y="4" width="56" height="8" fill="#2f343c"/>'
  '<path d="M6 12 l5 -8 h5 l-5 8 z M17 12 l5 -8 h5 l-5 8 z M28 12 l5 -8 h5 l-5 8 z M39 12 l5 -8 h5 l-5 8 z M50 12 l5 -8 h5 l-5 8 z" fill="#e8c14a"/>'
  # corner bolts on the platform
  '<circle cx="10" cy="18" r="2.6" fill="#2f343c"/>'
  '<circle cx="10" cy="18" r="1.5" fill="#c9ced4"/>'
  '<circle cx="54" cy="18" r="2.6" fill="#2f343c"/>'
  '<circle cx="54" cy="18" r="1.5" fill="#c9ced4"/>'
  '<circle cx="10" cy="42" r="2.6" fill="#2f343c"/>'
  '<circle cx="10" cy="42" r="1.5" fill="#c9ced4"/>'
  '<circle cx="54" cy="42" r="2.6" fill="#2f343c"/>'
  '<circle cx="54" cy="42" r="1.5" fill="#c9ced4"/>'
  # central mounting ring (turret layer covers its middle)
  '<circle cx="32" cy="32" r="18.5" fill="#2f343c"/>'
  '<circle cx="32" cy="32" r="17" fill="#8a8f98"/>'
  '<circle cx="32" cy="32" r="16" fill="#4a525d"/>'
  '<circle cx="32" cy="32" r="15" fill="#2f343c"/>'
  '<circle cx="32" cy="14.8" r="1.4" fill="#e8c14a"/>'
  '<circle cx="32" cy="49.2" r="1.4" fill="#e8c14a"/>'
  '<circle cx="14.8" cy="32" r="1.4" fill="#e8c14a"/>'
  '<circle cx="49.2" cy="32" r="1.4" fill="#e8c14a"/>'
  # front face: bevel + hazard stripes
  '<rect x="4" y="50" width="56" height="10" fill="#3f4650"/>'
  '<rect x="4" y="50" width="56" height="2" fill="#55606a"/>'
  '<rect x="4" y="52" width="56" height="8" fill="#2f343c"/>'
  '<path d="M7 60 l4 -8 h5 l-4 8 z M18 60 l4 -8 h5 l-4 8 z M29 60 l4 -8 h5 l-4 8 z M40 60 l4 -8 h5 l-4 8 z M51 60 l4 -8 h5 l-4 8 z" fill="#e8c14a"/>',
  64, 64)

# ---------------------------------------------------------------------------
# turret-post-turret 64x64 (transparent, barrel pointing up, rotates around (32,32)):
# flattened circular dome + mantlet + thick barrel with muzzle brake, yellow band and
# yellow rear marking; orange indicator dot.
# ---------------------------------------------------------------------------
w('turret-post-turret.svg', B,
  # barrel: side/under tone, lit left strip, shaded right strip, yellow band
  '<rect x="27" y="9" width="10" height="24" fill="#6b7480"/>'
  '<rect x="28" y="11" width="3.5" height="22" fill="#8a8f98"/>'
  '<rect x="35" y="11" width="2" height="22" fill="#4a525d"/>'
  '<rect x="27" y="18" width="10" height="4" fill="#e8c14a"/>'
  '<rect x="28" y="18" width="3.5" height="4" fill="#f2d470"/>'
  '<rect x="35" y="18" width="2" height="4" fill="#c9a53a"/>'
  # muzzle brake + dark slots + muzzle opening
  '<rect x="24.5" y="4" width="15" height="9" rx="2" fill="#4a525d"/>'
  '<rect x="26" y="5.4" width="12" height="2.2" fill="#8a8f98"/>'
  '<rect x="28" y="7.8" width="2.6" height="4" fill="#2f343c"/>'
  '<rect x="31" y="7.8" width="2.6" height="4" fill="#2f343c"/>'
  '<rect x="34" y="7.8" width="2.6" height="4" fill="#2f343c"/>'
  '<ellipse cx="32" cy="4.4" rx="5.4" ry="1.6" fill="#1c2229"/>'
  # dome: side ring + lit top face
  '<circle cx="32" cy="32" r="15" fill="#3f4650"/>'
  '<circle cx="32" cy="32" r="14" fill="#6b7480"/>'
  '<circle cx="32" cy="32" r="12.5" fill="#77808a"/>'
  # hatch cover on the right half of the dome
  '<circle cx="34" cy="36" r="4.4" fill="#3f4650"/>'
  '<circle cx="34" cy="36" r="2.4" fill="#77808a"/>'
  # mantlet over the dome where the barrel emerges (top lip + front face + 2 rivets)
  '<rect x="25" y="22" width="14" height="10" rx="2" fill="#3f4650"/>'
  '<rect x="26.5" y="23.5" width="11" height="3" fill="#6b7480"/>'
  '<circle cx="28" cy="30" r="1" fill="#8a8f98"/>'
  '<circle cx="36" cy="30" r="1" fill="#8a8f98"/>'
  # yellow rear plate
  '<rect x="26" y="42" width="12" height="5" rx="2.5" fill="#2f343c"/>'
  '<rect x="28.5" y="43.5" width="7" height="2" fill="#e8c14a"/>'
  # orange indicator on the left flank
  '<circle cx="21" cy="34" r="2.4" fill="#2f343c"/>'
  '<circle cx="21" cy="34" r="1.4" fill="#e08a2e"/>',
  64, 64)

# ---------------------------------------------------------------------------
# cannon-shell 4x8 display (viewBox 16x32; the client draws projectile textures at their
# natural pixel size scaled by the camera zoom, so the display size lives here).
# Transparent, tip up: flat 3-tone shell.
# ---------------------------------------------------------------------------
w('cannon-shell.svg', P,
  '<polygon points="4,12 5.5,7 8,2 10.5,7 12,12" fill="#a8aeb6"/>'
  '<polygon points="4,12 5.5,7 8,2 8,12" fill="#c6cbd1"/>'
  '<polygon points="8,2 10.5,7 12,12 8,12" fill="#878d95"/>'
  '<rect x="4" y="12" width="8" height="12" fill="#98a0a8"/>'
  '<rect x="4" y="12" width="2" height="12" fill="#c2c8ce"/>'
  '<rect x="10" y="12" width="2" height="12" fill="#737a82"/>'
  '<rect x="4" y="17" width="8" height="3" fill="#bd8444"/>'
  '<rect x="4" y="17" width="2" height="3" fill="#d9a45e"/>'
  '<rect x="10" y="17" width="2" height="3" fill="#96683a"/>'
  '<rect x="4" y="24" width="8" height="6" fill="#565b62"/>'
  '<rect x="4" y="24" width="8" height="1.5" fill="#7d848c"/>'
  '<rect x="5" y="29" width="6" height="1.5" fill="#3f4348"/>',
  4, 8, 16, 32)

# ---------------------------------------------------------------------------
# tank-shell 5x9 display (viewBox 20x36), transparent, tip up: thicker olive shell with dark
# band + brass band.
# ---------------------------------------------------------------------------
w('tank-shell.svg', P,
  '<polygon points="5,13 6.5,7 10,1.5 13.5,7 15,13" fill="#87925e"/>'
  '<polygon points="5,13 6.5,7 10,1.5 10,13" fill="#a3ad78"/>'
  '<polygon points="10,1.5 13.5,7 15,13 10,13" fill="#6f7a4c"/>'
  '<rect x="5" y="13" width="10" height="8" fill="#6b7a4a"/>'
  '<rect x="5" y="13" width="2.5" height="8" fill="#8b9a62"/>'
  '<rect x="12.5" y="13" width="2.5" height="8" fill="#566139"/>'
  '<rect x="5" y="21" width="10" height="3" fill="#474d38"/>'
  '<rect x="5" y="24" width="10" height="3.5" fill="#b5854a"/>'
  '<rect x="5" y="24" width="2" height="3.5" fill="#d3a566"/>'
  '<rect x="12.5" y="24" width="2.5" height="3.5" fill="#8a6336"/>'
  '<rect x="5" y="27.5" width="10" height="6.5" fill="#3d4331"/>'
  '<rect x="5" y="27.5" width="10" height="1.5" fill="#666d50"/>'
  '<rect x="6" y="34" width="8" height="1.5" fill="#292d20"/>',
  5, 9, 20, 36)

# ---------------------------------------------------------------------------
# sidearm-shell 3x7 display (viewBox 12x28), transparent, tip up: the player marksman shell. Slender
# blue-grey steel body (lit left, shaded right), a bright yellow player band, a
# dark finned tail -- a slim blue/yellow read against cannon-shell.
# ---------------------------------------------------------------------------
w('sidearm-shell.svg', P,
  # tip (y=1..9): flat 3-tone ogive
  '<polygon points="3,9 4.2,6 6,1 7.8,6 9,9" fill="#8796ab"/>'
  '<polygon points="3,9 4.2,6 6,1 6,9" fill="#b3c0d2"/>'
  '<polygon points="6,1 7.8,6 9,9 6,9" fill="#5d6b80"/>'
  # body (y=9..18)
  '<rect x="3" y="9" width="6" height="9" fill="#8796ab"/>'
  '<rect x="3" y="9" width="1.8" height="9" fill="#b3c0d2"/>'
  '<rect x="7.2" y="9" width="1.8" height="9" fill="#5d6b80"/>'
  # dark ring (y=18..19.5)
  '<rect x="3" y="18" width="6" height="1.5" fill="#2f3a4a"/>'
  '<rect x="3" y="18" width="1.8" height="1.5" fill="#4d5b70"/>'
  '<rect x="7.2" y="18" width="1.8" height="1.5" fill="#1b2531"/>'
  # yellow band (y=19.5..23)
  '<rect x="3" y="19.5" width="6" height="3.5" fill="#e8c14a"/>'
  '<rect x="3" y="19.5" width="1.8" height="3.5" fill="#f4d472"/>'
  '<rect x="7.2" y="19.5" width="1.8" height="3.5" fill="#c29b32"/>'
  # dark tail (y=23..27)
  '<rect x="3" y="23" width="6" height="4" fill="#2f3a4a"/>'
  '<rect x="3" y="23" width="6" height="1.2" fill="#4d5b70"/>'
  '<rect x="3.6" y="26.2" width="4.8" height="0.8" fill="#1b2531"/>'
  # fins
  '<polygon points="3,23.8 1.3,26.8 3,27" fill="#4d5b70"/>'
  '<polygon points="9,23.8 10.7,26.8 9,27" fill="#1b2531"/>',
  3, 7, 12, 28)

# ---------------------------------------------------------------------------
# claw-swipe 8x8 display (viewBox 32x32), transparent, tips up: the zombie rake. Three left-hooked
# bone talons (cream lit left, tan shaded right, grey-green roots) rise from a
# torn grey-green swipe arc whose ragged drips trail back (down).
# ---------------------------------------------------------------------------
w('claw-swipe.svg', P,
  # torn swipe arc under the talon roots + three ragged drips
  '<path d="M4.4,25.2 C7.6,31.0 24.8,31.2 28.8,24.2 C24.2,29.2 8.8,28.8 4.4,25.2 Z" fill="#66755a"/>'
  '<path d="M4.4,25.2 C7.6,31.0 24.8,31.2 28.8,24.2 C24.2,29.2 8.8,28.8 4.4,25.2 Z" fill="none" stroke="#22291f" stroke-width="1.2" stroke-linejoin="round" stroke-linecap="round"/>'
  '<polygon points="8.0,28.7 8.8,30.9 9.7,29.0" fill="#66755a" stroke="#22291f" stroke-width="1.1" stroke-linejoin="round"/>'
  '<polygon points="14.9,29.8 15.5,30.9 16.4,29.9" fill="#66755a" stroke="#22291f" stroke-width="1.1" stroke-linejoin="round"/>'
  '<polygon points="20.6,28.9 21.4,30.7 22.2,28.4" fill="#66755a" stroke="#22291f" stroke-width="1.1" stroke-linejoin="round"/>'
  # left talon: shaded half, lit half, grey-green root halves, outline
  '<path d="M 4.6,3.8 C 6.9,11.3 10,19.6 10.5,26.6 L 7.9,27.1 C 8.6,18.1 4.7,12.8 4.6,3.8 Z" fill="#d2c08c"/>'
  '<path d="M 5.3,27.6 C 2.8,18.6 4,10.8 4.6,3.8 C 4.7,12.8 8.6,18.1 7.9,27.1 Z" fill="#f4e8c8"/>'
  '<path d="M 7.9,27.1 C 8.02,25.57 8.01,24.15 7.9,22.79 L 10.04,22.93 C 10.25,24.18 10.41,25.41 10.5,26.6 L 7.9,27.1 Z" fill="#66755a"/>'
  '<path d="M 5.3,27.6 C 4.88,26.07 4.56,24.57 4.32,23.11 L 7.9,22.79 C 8.01,24.15 8.02,25.57 7.9,27.1 Z" fill="#8a9a78"/>'
  '<path d="M 5.3,27.6 C 2.8,18.6 4,10.8 4.6,3.8 C 6.9,11.3 10,19.6 10.5,26.6 Z" fill="none" stroke="#22291f" stroke-width="1.3" stroke-linejoin="round" stroke-linecap="round"/>'
  # middle talon (tallest)
  '<path d="M 12.9,2.2 C 15.5,9.7 18.8,20.2 19,27.2 L 16.4,27.7 C 17.1,18.7 13,11.2 12.9,2.2 Z" fill="#d2c08c"/>'
  '<path d="M 13.8,28.2 C 11.6,19.2 12,9.2 12.9,2.2 C 13,11.2 17.1,18.7 16.4,27.7 Z" fill="#f4e8c8"/>'
  '<path d="M 16.4,27.7 C 16.51,26.26 16.5,24.86 16.4,23.48 L 18.68,23.6 C 18.86,24.87 18.97,26.08 19,27.2 L 16.4,27.7 Z" fill="#66755a"/>'
  '<path d="M 13.8,28.2 C 13.45,26.76 13.16,25.29 12.94,23.82 L 16.4,23.48 C 16.5,24.86 16.51,26.26 16.4,27.7 Z" fill="#8a9a78"/>'
  '<path d="M 13.8,28.2 C 11.6,19.2 12,9.2 12.9,2.2 C 15.5,9.7 18.8,20.2 19,27.2 Z" fill="none" stroke="#22291f" stroke-width="1.3" stroke-linejoin="round" stroke-linecap="round"/>'
  # right talon
  '<path d="M 21.6,4.4 C 24.5,11.9 27.6,19.2 27.5,26.2 L 24.9,26.7 C 25.6,17.7 21.7,13.4 21.6,4.4 Z" fill="#d2c08c"/>'
  '<path d="M 22.3,27.2 C 20.4,18.2 20.4,11.4 21.6,4.4 C 21.7,13.4 25.6,17.7 24.9,26.7 Z" fill="#f4e8c8"/>'
  '<path d="M 24.9,26.7 C 25.03,25.08 25,23.61 24.88,22.24 L 27.26,22.39 C 27.43,23.67 27.52,24.94 27.5,26.2 L 24.9,26.7 Z" fill="#66755a"/>'
  '<path d="M 22.3,27.2 C 21.96,25.58 21.68,24.03 21.45,22.54 L 24.88,22.24 C 25,23.61 25.03,25.08 24.9,26.7 Z" fill="#8a9a78"/>'
  '<path d="M 22.3,27.2 C 20.4,18.2 20.4,11.4 21.6,4.4 C 24.5,11.9 27.6,19.2 27.5,26.2 Z" fill="none" stroke="#22291f" stroke-width="1.3" stroke-linejoin="round" stroke-linecap="round"/>',
  8, 8, 32, 32)

# ---------------------------------------------------------------------------
# hellfire 6x7 display (viewBox 24x28), transparent, front up: the demon fireball. Round red-orange
# head with deep-red rim (bottom-right) and orange/yellow core layers, plus a
# short three-tongue flame tail trailing back (down). No glow or blur.
# ---------------------------------------------------------------------------
w('hellfire.svg', P,
  # deep-red under-tail (offset down-right -> flat dark rim)
  '<path d="M7.6,15.8 C7.4,19.8 9.0,22.5 10.0,24.9 C10.5,26.1 11.2,26.9 12.4,27.1 C13.8,26.9 14.4,26.0 14.8,24.9 C15.8,22.5 17.6,20.1 17.4,15.8 Z" fill="#6a1616"/>'
  '<path d="M4.6,14.5 C3.6,17.7 4.2,20.9 5.8,23.1 C6.2,23.8 6.8,24.2 7.4,24.3 C7.2,22.1 8.2,19.3 9.4,16.9 Z" fill="#6a1616"/>'
  '<path d="M19.6,14.5 C20.6,17.7 20.0,20.9 18.4,23.1 C18.0,23.8 17.4,24.2 16.8,24.3 C17.0,22.1 16.0,19.3 14.8,16.9 Z" fill="#6a1616"/>'
  # red main tail (three tongues)
  '<path d="M8.4,15.3 C8.2,19.3 9.8,22.1 10.6,24.5 C11.0,25.7 11.5,26.5 12.3,26.7 C13.2,26.5 13.8,25.6 14.2,24.5 C15.0,22.1 16.6,19.7 16.4,15.3 Z" fill="#a82424"/>'
  '<path d="M5.2,14.1 C4.0,17.3 4.6,20.5 6.2,22.9 C6.5,23.5 7.0,23.9 7.5,24.0 C7.4,21.7 8.4,18.9 9.8,16.3 Z" fill="#a82424"/>'
  '<path d="M19.0,14.1 C20.2,17.3 19.6,20.5 18.0,22.9 C17.7,23.5 17.2,23.9 16.7,24.0 C16.8,21.7 15.8,18.9 14.4,16.3 Z" fill="#a82424"/>'
  # orange inner flame
  '<path d="M9.8,16.3 C9.8,19.3 11.0,21.9 11.6,23.9 C11.8,24.7 12.0,25.1 12.4,25.2 C12.9,25.1 13.2,24.5 13.4,23.9 C14.0,21.9 15.0,19.5 15.0,16.3 Z" fill="#ff8a30"/>'
  # head: deep-red rim, red outer, orange mid, yellow core (shifted up-left = lit)
  '<circle cx="12.5" cy="11.7" r="8.7" fill="#6a1616"/>'
  '<circle cx="12" cy="11" r="8.5" fill="#a82424"/>'
  '<ellipse cx="11.1" cy="10.1" rx="6.3" ry="6.0" fill="#ff8a30"/>'
  '<ellipse cx="10.1" cy="9.1" rx="3.6" ry="3.4" fill="#ffd27a"/>',
  6, 7, 24, 28)

# ---------------------------------------------------------------------------
# laser-defense 64x64 (transparent): low ring emplacement, visible front rim for the
# 3/4 read, four yellow-dotted mounting lugs, flat red lens stack.
# ---------------------------------------------------------------------------
w('laser-defense.svg', P,
  # base: lower rim (front thickness) then ring faces
  '<circle cx="32" cy="35" r="24" fill="#2f343c"/>'
  '<circle cx="32" cy="32" r="24" fill="#4a525d"/>'
  '<circle cx="32" cy="32" r="21" fill="#6b7480"/>'
  '<circle cx="32" cy="32" r="17" fill="#3f4650"/>'
  '<circle cx="32" cy="32" r="13" fill="#8f2a2d"/>'
  '<circle cx="32" cy="32" r="10.5" fill="#d63a3a"/>'
  '<circle cx="32" cy="32" r="5.5" fill="#ff5555"/>'
  '<circle cx="32" cy="32" r="2.5" fill="#ffb0b0"/>'
  # four mounting lugs with yellow dots
  '<rect x="28" y="2" width="8" height="10" rx="2" fill="#4a525d"/>'
  '<rect x="28" y="52" width="8" height="10" rx="2" fill="#4a525d"/>'
  '<rect x="2" y="28" width="10" height="8" rx="2" fill="#4a525d"/>'
  '<rect x="52" y="28" width="10" height="8" rx="2" fill="#4a525d"/>'
  '<circle cx="32" cy="5" r="1.7" fill="#e8c14a"/>'
  '<circle cx="32" cy="59" r="1.7" fill="#e8c14a"/>'
  '<circle cx="5" cy="32" r="1.7" fill="#e8c14a"/>'
  '<circle cx="59" cy="32" r="1.7" fill="#e8c14a"/>',
  64, 64)

# ---------------------------------------------------------------------------
# gate-portal 96x96 (transparent): flat concentric portal rings, 3/4 ellipse with a
# visible dark front rim, four two-tone blue gems and four energy dots.
# ---------------------------------------------------------------------------
w('gate-portal.svg', P,
  '<ellipse cx="48" cy="50" rx="43" ry="40" fill="#2f343c"/>'
  '<ellipse cx="48" cy="46" rx="43" ry="40" fill="#4a525d"/>'
  '<ellipse cx="48" cy="46" rx="39" ry="36" fill="#6b7480"/>'
  '<ellipse cx="48" cy="46" rx="34" ry="31" fill="#3f4650"/>'
  '<ellipse cx="48" cy="46" rx="29" ry="26" fill="#246a96"/>'
  '<ellipse cx="48" cy="46" rx="23" ry="20.5" fill="#2f7fae"/>'
  '<ellipse cx="48" cy="46" rx="16" ry="14" fill="#4ea3d4"/>'
  '<ellipse cx="48" cy="46" rx="9" ry="8" fill="#8fd1f5"/>'
  '<ellipse cx="48" cy="46" rx="4" ry="3.5" fill="#dff4ff"/>'
  # four gems at the cardinal points (outer tone + inner tone)
  '<polygon points="48,6 52.5,11 48,16 43.5,11" fill="#2f7fae"/>'
  '<polygon points="48,8.5 50.5,11 48,13.5 45.5,11" fill="#8fd1f5"/>'
  '<polygon points="48,76 52.5,81 48,86 43.5,81" fill="#2f7fae"/>'
  '<polygon points="48,78.5 50.5,81 48,83.5 45.5,81" fill="#8fd1f5"/>'
  '<polygon points="5,46 10,41.5 15,46 10,50.5" fill="#2f7fae"/>'
  '<polygon points="7.5,46 10,43.5 12.5,46 10,48.5" fill="#8fd1f5"/>'
  '<polygon points="81,46 86,41.5 91,46 86,50.5" fill="#2f7fae"/>'
  '<polygon points="83.5,46 86,43.5 88.5,46 86,48.5" fill="#8fd1f5"/>'
  # four energy dots on the mid ring
  '<circle cx="64" cy="60" r="1.8" fill="#b4e3ff"/>'
  '<circle cx="32" cy="60" r="1.8" fill="#b4e3ff"/>'
  '<circle cx="64" cy="32" r="1.8" fill="#b4e3ff"/>'
  '<circle cx="32" cy="32" r="1.8" fill="#b4e3ff"/>',
  96, 96)

# ---------------------------------------------------------------------------
# iron-pipe 32x64 (transparent): flanged pipe segment standing upright; top flange has
# a visible oval face + dark bore, bottom flange has a lit lip; yellow flow marking.
# ---------------------------------------------------------------------------
w('iron-pipe.svg', P,
  # pipe body
  '<rect x="9" y="14" width="14" height="36" fill="#6b7480"/>'
  '<rect x="10.5" y="16" width="4" height="32" fill="#8a8f98"/>'
  '<rect x="19" y="16" width="3" height="32" fill="#4a525d"/>'
  # yellow band with dark flow arrow
  '<rect x="9" y="27" width="14" height="7" fill="#e8c14a"/>'
  '<rect x="10.5" y="27" width="3.5" height="7" fill="#f2d470"/>'
  '<rect x="19" y="27" width="3" height="7" fill="#c9a53a"/>'
  '<path d="M12 29.5 L16 33 L20 29.5" stroke="#2f343c" stroke-width="2.4" fill="none"/>'
  # top flange: side band + oval face + bore + bolts
  '<rect x="4" y="8" width="24" height="9" rx="3" fill="#4a525d"/>'
  '<ellipse cx="16" cy="8" rx="12" ry="4.5" fill="#6b7480"/>'
  '<ellipse cx="16" cy="8" rx="6.5" ry="2.3" fill="#2a2e33"/>'
  '<circle cx="8" cy="13.5" r="1.6" fill="#c9ced4"/>'
  '<circle cx="24" cy="13.5" r="1.6" fill="#c9ced4"/>'
  # bottom flange: side band + lit lip + bolts
  '<rect x="4" y="47" width="24" height="9" rx="3" fill="#4a525d"/>'
  '<ellipse cx="16" cy="47" rx="12" ry="4" fill="#6b7480"/>'
  '<circle cx="8" cy="53" r="1.6" fill="#c9ced4"/>'
  '<circle cx="24" cy="53" r="1.6" fill="#c9ced4"/>',
  32, 64)

# ---------------------------------------------------------------------------
# iron-ore 32x32 (transparent): chunky 3/4 ore rock (lit top face, dark front face,
# a couple of flat facets), two small chunks and a few ore spots.
# ---------------------------------------------------------------------------
w('iron-ore.svg', I,
  '<polygon points="5,19 7,12 12,6 21,4 27,9 29,17 26,25 19,28 10,27 6,25" fill="#555a61"/>'
  '<polygon points="7,12 12,6 21,4 27,9 28,15 24,19 11,19 8,16" fill="#8a8f98"/>'
  '<polygon points="12,7 20,5 23,8 17,12 11,12" fill="#a3a8b0"/>'
  '<polygon points="13,8 19,6 21,8 16,11 12.5,10.5" fill="#c9ced4"/>'
  '<polygon points="24,11 27,10 28,15 24,19 21,15" fill="#6b7480"/>'
  '<circle cx="14.5" cy="16" r="1.2" fill="#5f666e"/>'
  '<circle cx="21" cy="13.5" r="1" fill="#c9ced4"/>'
  '<circle cx="11.5" cy="22.5" r="1.2" fill="#3f4349"/>'
  '<circle cx="20.5" cy="23.5" r="1.1" fill="#3f4349"/>'
  # small chunks at the lower corners
  '<polygon points="3,24 5,21.5 8,22.5 8.5,26 5.5,27" fill="#6b7480"/>'
  '<polygon points="5,22 7.5,23 6.5,24.5 4.5,23.5" fill="#a3a8b0"/>'
  '<polygon points="25,25 27.5,21.5 30,23 30,26.5 27,28" fill="#6b7480"/>'
  '<polygon points="27.5,22.5 29.5,23.5 28,25 26.5,24" fill="#a3a8b0"/>',
  32, 32)

# ---------------------------------------------------------------------------
# iron-ingot 32x32 (transparent): one 3/4 ingot, light top parallelogram + front face +
# darker right side, a top highlight and a small stamped mark on the front.
# ---------------------------------------------------------------------------
w('iron-ingot.svg', I,
  # sloped bar: light top, front trapezoid, darker right end
  '<polygon points="9,11 13,6 25,6 21,11" fill="#c9ced4"/>'
  '<polygon points="9,11 21,11 23,22 6,22" fill="#8a8f98"/>'
  '<polygon points="21,11 25,6 26,17 23,22" fill="#6b7480"/>'
  # light strip along the back edge of the top, stamped mark on the front
  '<polygon points="13.4,6 24.6,6 23.8,7.2 12.8,7.2" fill="#e4e8ec"/>'
  '<polygon points="11.6,14.6 17,14.6 17.5,17.2 11.3,17.2" fill="#5f666e"/>'
  '<polygon points="12.4,15.5 16.2,15.5 16.4,16.4 12.3,16.4" fill="#a3a8b0"/>',
  32, 32)

# ============================================================================
# Reference pair (unchanged): warehouse + arsenal.
# ============================================================================

w('warehouse.svg', B,
  '<rect width="128" height="128" fill="#8a6d4f"/>'
  '<rect x="0" y="0" width="128" height="10" fill="#75593c"/>'
  '<rect x="0" y="118" width="128" height="10" fill="#75593c"/>'
  '<rect x="0" y="0" width="10" height="128" fill="#75593c"/>'
  '<rect x="118" y="0" width="10" height="128" fill="#75593c"/>'
  '<rect x="48" y="10" width="32" height="108" fill="#7d6347"/>'
  '<rect x="48" y="10" width="2" height="108" fill="#6a5137"/>'
  '<rect x="78" y="10" width="2" height="108" fill="#6a5137"/>'
  '<path d="M64 22 V110" stroke="#c2b088" stroke-width="2" stroke-dasharray="6 6"/>'
  '<rect x="46" y="0" width="36" height="12" fill="#5f482f"/>'
  '<rect x="46" y="0" width="15" height="12" fill="#978a6a"/>'
  '<rect x="67" y="0" width="15" height="12" fill="#a89878"/>'
  '<circle cx="51" cy="6" r="1.5" fill="#75593c"/>'
  '<circle cx="77" cy="6" r="1.5" fill="#75593c"/>'
  '<rect x="46" y="12" width="36" height="5" fill="#c2b088"/>'
  '<path d="M46 17 l5 -5 h4 l-5 5 z M55 17 l5 -5 h4 l-5 5 z M64 17 l5 -5 h4 l-5 5 z M73 17 l5 -5 h4 l-5 5 z" fill="#75593c"/>'
  '<rect x="46" y="116" width="36" height="12" fill="#5f482f"/>'
  '<rect x="46" y="116" width="15" height="12" fill="#978a6a"/>'
  '<rect x="67" y="116" width="15" height="12" fill="#a89878"/>'
  '<circle cx="51" cy="122" r="1.5" fill="#75593c"/>'
  '<circle cx="77" cy="122" r="1.5" fill="#75593c"/>'
  '<rect x="46" y="111" width="36" height="5" fill="#c2b088"/>'
  '<path d="M46 116 l5 -5 h4 l-5 5 z M55 116 l5 -5 h4 l-5 5 z M64 116 l5 -5 h4 l-5 5 z M73 116 l5 -5 h4 l-5 5 z" fill="#75593c"/>'
  '<rect x="14" y="18" width="32" height="28" fill="#6a5137"/>'
  '<rect x="16" y="20" width="14" height="12" fill="#a89878"/>'
  '<rect x="18" y="22" width="10" height="8" fill="#c2b088"/>'
  '<rect x="32" y="20" width="12" height="12" fill="#978a6a"/>'
  '<rect x="16" y="34" width="17" height="10" fill="#978a6a"/>'
  '<rect x="35" y="34" width="9" height="10" fill="#a89878"/>'
  '<rect x="14" y="52" width="32" height="28" fill="#6a5137"/>'
  '<rect x="16" y="54" width="18" height="24" fill="#978a6a"/>'
  '<rect x="18" y="56" width="14" height="20" fill="#a89878"/>'
  '<path d="M27 54 V78 M16 66 H34" stroke="#75593c" stroke-width="2"/>'
  '<rect x="36" y="54" width="8" height="12" fill="#c2b088"/>'
  '<rect x="36" y="68" width="8" height="10" fill="#a89878"/>'
  '<rect x="14" y="86" width="32" height="26" fill="#6a5137"/>'
  '<rect x="16" y="88" width="13" height="22" fill="#a89878"/>'
  '<rect x="18" y="90" width="9" height="18" fill="#c2b088"/>'
  '<rect x="31" y="88" width="13" height="11" fill="#978a6a"/>'
  '<rect x="31" y="101" width="13" height="9" fill="#a89878"/>'
  '<rect x="82" y="18" width="32" height="28" fill="#6a5137"/>'
  '<rect x="84" y="20" width="12" height="12" fill="#978a6a"/>'
  '<rect x="86" y="22" width="8" height="8" fill="#a89878"/>'
  '<rect x="98" y="20" width="14" height="12" fill="#a89878"/>'
  '<rect x="100" y="22" width="10" height="8" fill="#c2b088"/>'
  '<rect x="84" y="34" width="28" height="10" fill="#a89878"/>'
  '<rect x="82" y="52" width="32" height="28" fill="#6a5137"/>'
  '<circle cx="90" cy="60" r="6" fill="#978a6a"/>'
  '<circle cx="90" cy="60" r="2.5" fill="#c2b088"/>'
  '<circle cx="104" cy="60" r="6" fill="#a89878"/>'
  '<circle cx="104" cy="60" r="2.5" fill="#c2b088"/>'
  '<rect x="84" y="69" width="28" height="9" fill="#978a6a"/>'
  '<rect x="82" y="86" width="32" height="26" fill="#6a5137"/>'
  '<rect x="84" y="88" width="13" height="22" fill="#978a6a"/>'
  '<rect x="86" y="90" width="9" height="18" fill="#a89878"/>'
  '<rect x="99" y="88" width="13" height="10" fill="#c2b088"/>'
  '<rect x="101" y="90" width="9" height="6" fill="#a89878"/>'
  '<rect x="99" y="100" width="13" height="10" fill="#a89878"/>'
  '<rect x="101" y="102" width="9" height="6" fill="#c2b088"/>', 128, 128)

w('arsenal.svg', B,
  '<rect width="128" height="128" fill="#3f4650"/>'
  '<rect x="0" y="0" width="128" height="8" fill="#2f343c"/>'
  '<rect x="0" y="120" width="128" height="8" fill="#2f343c"/>'
  '<rect x="0" y="0" width="8" height="128" fill="#2f343c"/>'
  '<rect x="120" y="0" width="8" height="128" fill="#2f343c"/>'
  '<rect x="12" y="10" width="104" height="5" fill="#2f343c"/>'
  '<path d="M16 15 l5 -5 h4 l-5 5 z M28 15 l5 -5 h4 l-5 5 z M40 15 l5 -5 h4 l-5 5 z M52 15 l5 -5 h4 l-5 5 z M64 15 l5 -5 h4 l-5 5 z M76 15 l5 -5 h4 l-5 5 z M88 15 l5 -5 h4 l-5 5 z M100 15 l5 -5 h4 l-5 5 z" fill="#e8c14a"/>'
  '<rect x="14" y="20" width="64" height="8" fill="#6b7480"/>'
  '<rect x="14" y="20" width="64" height="2" fill="#8a8f98"/>'
  '<rect x="14" y="20" width="8" height="8" fill="#e8c14a"/>'
  '<rect x="70" y="20" width="8" height="8" fill="#e8c14a"/>'
  '<rect x="24" y="18" width="12" height="12" rx="2" fill="#2f343c"/>'
  '<circle cx="30" cy="24" r="2" fill="#e08a2e"/>'
  '<path d="M30 30 V38" stroke="#8a8f98" stroke-width="2"/>'
  '<circle cx="30" cy="49" r="8" fill="#77865a"/>'
  '<circle cx="30" cy="49" r="3" fill="#6b7a4a"/>'
  '<rect x="38" y="47" width="14" height="4" rx="2" fill="#6b7480"/>'
  '<path d="M30 38 q0 6 6 6 q4 0 4 -4" stroke="#e8c14a" stroke-width="2.5" fill="none"/>'
  '<polygon points="112.0,29.6 115.7,30.1 115.7,35.9 112.0,36.4 111.2,38.4 113.4,41.4 109.4,45.4 106.4,43.2 104.4,44.0 103.9,47.7 98.1,47.7 97.6,44.0 95.6,43.2 92.6,45.4 88.6,41.4 90.8,38.4 90.0,36.4 86.3,35.9 86.3,30.1 90.0,29.6 90.8,27.6 88.6,24.6 92.6,20.6 95.6,22.8 97.6,22.0 98.1,18.3 103.9,18.3 104.4,22.0 106.4,22.8 109.4,20.6 113.4,24.6 111.2,27.6" fill="#6b7480"/>'
  '<circle cx="101" cy="33" r="8" fill="#3f4650"/>'
  '<circle cx="101" cy="33" r="4.5" fill="#8a8f98"/>'
  '<circle cx="101" cy="33" r="2" fill="#2f343c"/>'
  '<rect x="12" y="58" width="104" height="30" rx="3" fill="#2f343c"/>'
  '<rect x="15" y="61" width="98" height="24" fill="#4a525d"/>'
  '<rect x="15" y="58" width="98" height="2" fill="#e8c14a"/>'
  '<rect x="15" y="86" width="98" height="2" fill="#e8c14a"/>'
  '<g fill="#8a8f98">'
  '<circle cx="20" cy="64" r="3"/><circle cx="42" cy="64" r="3"/><circle cx="64" cy="64" r="3"/><circle cx="86" cy="64" r="3"/><circle cx="108" cy="64" r="3"/>'
  '<circle cx="20" cy="82" r="3"/><circle cx="42" cy="82" r="3"/><circle cx="64" cy="82" r="3"/><circle cx="86" cy="82" r="3"/><circle cx="108" cy="82" r="3"/></g>'
  '<rect x="46" y="63" width="42" height="7" rx="3" fill="#2f343c"/>'
  '<rect x="46" y="78" width="42" height="7" rx="3" fill="#2f343c"/>'
  '<path d="M48 66.5 H86 M48 81.5 H86" stroke="#59616c" stroke-width="2" stroke-dasharray="4 3"/>'
  '<rect x="48" y="67" width="38" height="14" rx="3" fill="#6b7a4a"/>'
  '<circle cx="64" cy="74" r="8" fill="#77865a"/>'
  '<rect x="70" y="71.5" width="24" height="5" rx="2" fill="#6b7480"/>'
  '<rect x="90" y="70.5" width="6" height="7" rx="2" fill="#8a8f98"/>'
  '<circle cx="49" cy="70" r="1.5" fill="#e08a2e"/>'
  '<rect x="14" y="96" width="24" height="16" rx="2" fill="#2f343c"/>'
  '<g fill="#6b7480">'
  '<rect x="17" y="99" width="18" height="2.5" rx="1"/>'
  '<rect x="17" y="103" width="18" height="2.5" rx="1"/>'
  '<rect x="17" y="107" width="18" height="2.5" rx="1"/></g>'
  '<rect x="82" y="96" width="16" height="16" rx="2" fill="#6b7a4a"/>'
  '<rect x="84" y="98" width="12" height="12" fill="#77865a"/>'
  '<rect x="84" y="103" width="12" height="2" fill="#e8c14a"/>'
  '<rect x="101" y="98" width="13" height="14" rx="2" fill="#77865a"/>'
  '<circle cx="86" cy="93" r="2" fill="#e08a2e"/>'
  '<circle cx="92" cy="93" r="2" fill="#e08a2e"/>'
  '<circle cx="98" cy="93" r="2" fill="#e08a2e"/>'
  '<path d="M46 104 V96 H54 M74 104 V96 H66 M46 102 V110 H54 M74 102 V110 H66" stroke="#e8c14a" stroke-width="2" fill="none"/>', 128, 128)

print('generated 33 textures')
