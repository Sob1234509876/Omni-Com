# Omni Com texture generator: every texture the test content plugin ships, drawn as flat
# top-down SVG and written to `web-client/textures-draft/<kind>/<name>.svg` (copied into
# `projects/oc/oc-plugin-test/src/main/resources/textures/`). Run from `web-client/`:
#   python textures-draft\_gen\gen.py
import math
import os


def svg(body, w=64, h=64):
    return ('<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">'.format(w=w, h=h)
            + body + '</svg>')


def w(name, folder, body, width=64, height=64):
    path = os.path.join('textures-draft', folder, name)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        f.write(svg(body, width, height))


T = 'tiles'

w('water.svg', T,
  '<rect width="64" height="64" fill="#3b6ea5"/>'
  '<path d="M0 5 Q8 0 16 5 T32 5 T48 5 T64 5 V11 Q56 16 48 11 T32 11 T16 11 T0 11 Z" fill="#3e72a9"/>'
  '<path d="M0 48 Q8 43 16 48 T32 48 T48 48 T64 48 V55 Q56 60 48 55 T32 55 T16 55 T0 55 Z" fill="#37689e"/>'
  '<path d="M0 22 Q8 17 16 22 T32 22 T48 22 T64 22" stroke="#2c5888" stroke-width="3" fill="none"/>'
  '<path d="M0 41 Q8 36 16 41 T32 41 T48 41 T64 41" stroke="#2c5888" stroke-width="3" fill="none"/>'
  '<path d="M4 17 Q8 14.2 12 17 M36 17 Q40 14.2 44 17" stroke="#6ea3d3" stroke-width="2" fill="none" stroke-linecap="round"/>'
  '<path d="M36 36 Q40 33.2 44 36 M56 36 Q60 33.2 64 36" stroke="#6ea3d3" stroke-width="2" fill="none" stroke-linecap="round"/>'
  '<path d="M8 55 Q12 52.2 16 55 M40 55 Q44 52.2 48 55" stroke="#6ea3d3" stroke-width="2" fill="none" stroke-linecap="round"/>'
  '<path d="M22 32 Q28 28.5 34 32" stroke="#6799c9" stroke-width="2" fill="none" stroke-linecap="round"/>'
  '<path d="M2 31 Q6 28.5 10 31" stroke="#6799c9" stroke-width="1.8" fill="none" stroke-linecap="round"/>'
  '<ellipse cx="10" cy="19.8" rx="3.8" ry="1.3" fill="#92bde1"/>'
  '<ellipse cx="42" cy="19.8" rx="3.8" ry="1.3" fill="#92bde1"/>'
  '<ellipse cx="26" cy="38.8" rx="4.2" ry="1.3" fill="#92bde1"/>'
  '<ellipse cx="58" cy="38.8" rx="3.4" ry="1.3" fill="#92bde1"/>'
  '<ellipse cx="14" cy="58.8" rx="3.2" ry="1.1" fill="#92bde1"/>'
  '<g fill="#b6d5ee">'
  '<circle cx="8.4" cy="18.6" r="1.1"/><circle cx="41" cy="18.6" r="1.1"/><circle cx="25" cy="37.6" r="1.1"/>'
  '<circle cx="57" cy="37.6" r="1"/><circle cx="13" cy="57.6" r="0.9"/><circle cx="52" cy="9" r="1.1"/>'
  '<circle cx="20" cy="30" r="0.9"/></g>')

w('sand.svg', T,
  '<rect width="64" height="64" fill="#d8c690"/>'
  '<path d="M0 11 Q10 6 20 11 T40 11 T64 9 V0 H0 Z" fill="#dfcd9b"/>'
  '<path d="M0 50 Q12 45 24 50 T48 50 T64 48 V64 H0 Z" fill="#d0bc85"/>'
  '<path d="M4 22 Q12 18 20 22 T36 22" stroke="#c8b47b" stroke-width="2" fill="none" stroke-linecap="round"/>'
  '<path d="M44 27 Q52 23 60 27" stroke="#c8b47b" stroke-width="2" fill="none" stroke-linecap="round"/>'
  '<path d="M8 40 Q16 36 24 40 T40 40" stroke="#c9b57c" stroke-width="2" fill="none" stroke-linecap="round"/>'
  '<path d="M46 44 Q54 40 62 44" stroke="#c9b57c" stroke-width="2" fill="none" stroke-linecap="round"/>'
  '<path d="M6 24 Q12 21 18 24" stroke="#ebdcae" stroke-width="1.4" fill="none" stroke-linecap="round"/>'
  '<path d="M46 29 Q52 26 58 29" stroke="#ebdcae" stroke-width="1.4" fill="none" stroke-linecap="round"/>'
  '<path d="M10 42 Q16 39 22 42" stroke="#ebdcae" stroke-width="1.4" fill="none" stroke-linecap="round"/>'
  '<path d="M48 46 Q54 43 60 46" stroke="#ebdcae" stroke-width="1.4" fill="none" stroke-linecap="round"/>'
  '<g fill="#c4af77">'
  '<circle cx="8" cy="14" r="1.6"/><circle cx="28" cy="8" r="1.4"/><circle cx="46" cy="12" r="1.5"/>'
  '<circle cx="58" cy="18" r="1.3"/><circle cx="18" cy="31" r="1.4"/><circle cx="34" cy="30" r="1.5"/>'
  '<circle cx="52" cy="36" r="1.4"/><circle cx="12" cy="52" r="1.6"/><circle cx="40" cy="56" r="1.5"/>'
  '<circle cx="58" cy="57" r="1.4"/><circle cx="30" cy="48" r="1.2"/><circle cx="48" cy="20" r="1.2"/></g>'
  '<g fill="#ecdcae">'
  '<circle cx="16" cy="8" r="1.2"/><circle cx="38" cy="16" r="1.2"/><circle cx="56" cy="34" r="1.1"/>'
  '<circle cx="6" cy="44" r="1.2"/><circle cx="26" cy="58" r="1.2"/><circle cx="50" cy="52" r="1.2"/>'
  '<circle cx="22" cy="24" r="1"/><circle cx="42" cy="40" r="1"/></g>'
  '<ellipse cx="50" cy="13" rx="2.4" ry="1.6" fill="#b8a36a"/>'
  '<ellipse cx="49.4" cy="12.4" rx="1.3" ry="0.7" fill="#e4d4a6"/>'
  '<ellipse cx="14" cy="44" rx="2.2" ry="1.5" fill="#b8a36a"/>'
  '<ellipse cx="13.4" cy="43.4" rx="1.1" ry="0.6" fill="#e4d4a6"/>'
  '<ellipse cx="56" cy="50" rx="1.8" ry="1.2" fill="#bda970"/>'
  '<ellipse cx="27" cy="18" rx="1.7" ry="1.1" fill="#bda970"/>'
  '<circle cx="35" cy="38" r="1.2" fill="#b8a36a"/>')

w('grass.svg', T,
  '<rect width="64" height="64" fill="#5a9e4b"/>'
  '<path d="M2 18 Q8 6 22 5 T44 10 Q50 14 44 18 T24 21 Q10 22 2 18 Z" fill="#65ab58"/>'
  '<path d="M30 30 Q40 22 54 26 T64 38 Q62 48 48 48 T32 42 Q26 36 30 30 Z" fill="#529545"/>'
  '<ellipse cx="12" cy="52" rx="14" ry="8" fill="#529545"/>'
  '<ellipse cx="52" cy="56" rx="11" ry="6" fill="#65ab58"/>'
  '<g fill="none" stroke="#3d7d33" stroke-width="1.8" stroke-linecap="round">'
  '<path d="M7 19 Q6 14 4 11 M10 19 Q10 13 9 9 M13 19 Q14 13 15 10 M16 19 Q18 15 20 13"/>'
  '<path d="M31 47 Q30 42 28 39 M34 47 Q34 41 33 37 M37 47 Q38 41 39 38 M40 47 Q42 43 44 41"/>'
  '<path d="M49 13 Q48 8 46 5 M52 13 Q52 7 51 3 M55 13 Q56 7 57 4 M58 13 Q60 9 62 7"/>'
  '<path d="M19 39 Q18 34 16 31 M22 39 Q22 33 21 29 M25 39 Q26 33 27 30 M28 39 Q30 35 32 33"/>'
  '<path d="M53 45 Q52 40 50 37 M56 45 Q56 39 55 35 M59 45 Q60 39 61 36 M62 45 Q63 41 64 40"/>'
  '<path d="M8 59 Q7 54 5 51 M11 59 Q11 53 10 49 M14 59 Q15 53 16 50 M17 59 Q19 55 21 53"/></g>'
  '<g fill="none" stroke="#8bc873" stroke-width="1.5" stroke-linecap="round">'
  '<path d="M11 18 Q11 13 12 10 M35 46 Q35 41 36 38 M53 12 Q53 7 54 4"/>'
  '<path d="M23 38 Q23 33 24 30 M57 44 Q57 39 58 36 M12 58 Q12 53 13 50"/></g>'
  '<g fill="#4a8a3e">'
  '<circle cx="28" cy="20" r="1.3"/><circle cx="48" cy="34" r="1.2"/><circle cx="6" cy="34" r="1.3"/>'
  '<circle cx="38" cy="58" r="1.3"/><circle cx="60" cy="20" r="1.2"/></g>'
  '<g fill="#7ab968">'
  '<circle cx="18" cy="8" r="1.2"/><circle cx="42" cy="30" r="1.2"/><circle cx="4" cy="46" r="1.2"/>'
  '<circle cx="50" cy="60" r="1.2"/><circle cx="30" cy="50" r="1.1"/></g>'
  '<circle cx="35" cy="17" r="1.9" fill="#f0dc66"/><circle cx="35" cy="17" r="0.85" fill="#fff3a8"/>'
  '<circle cx="45" cy="54" r="1.8" fill="#f0dc66"/><circle cx="45" cy="54" r="0.8" fill="#fff3a8"/>'
  '<circle cx="20" cy="28" r="1.4" fill="#eee9cf"/><circle cx="20" cy="28" r="0.6" fill="#fffdf0"/>')


_TREE_TONES = (
    ('#1a5621', '#256e2b', '#2f7f34', '#419845', '#66b864'),
    ('#1b5822', '#28742e', '#338438', '#47a04a', '#6cbe6a'),
    ('#195421', '#236b29', '#2c7b31', '#3d9342', '#62b462'),
)


def _tree(cx, cy, r, tone=0):
    shade, body, clump, light, glint = _TREE_TONES[tone]
    parts = ['<circle cx="{x}" cy="{y}" r="{r}" fill="{c}"/>'.format(
        c=shade,
        x=round(cx + r * 0.18, 1), y=round(cy + r * 0.22, 1), r=r)]
    for ang in (20, 140, 260):
        a = math.radians(ang)
        parts.append('<circle cx="{x}" cy="{y}" r="{r}" fill="{c}"/>'.format(
            c=body,
            x=round(cx + math.cos(a) * r * 0.84, 1),
            y=round(cy + math.sin(a) * r * 0.84, 1),
            r=round(r * 0.32, 1)))
    parts.append('<circle cx="{cx}" cy="{cy}" r="{r}" fill="{c}"/>'.format(cx=cx, cy=cy, r=r, c=body))
    # leaf clumps: three overlapping crowns on the lit (upper-left) side
    for dx, dy, k in ((-0.36, -0.30, 0.38), (0.04, -0.44, 0.32), (-0.46, 0.04, 0.30)):
        parts.append('<circle cx="{x}" cy="{y}" r="{r}" fill="{c}"/>'.format(
            c=clump,
            x=round(cx + r * dx, 1), y=round(cy + r * dy, 1), r=round(r * k, 1)))
    for dx, dy, k in ((-0.40, -0.34, 0.19), (-0.02, -0.46, 0.15), (-0.47, -0.04, 0.13)):
        parts.append('<circle cx="{x}" cy="{y}" r="{r}" fill="{c}"/>'.format(
            c=light,
            x=round(cx + r * dx, 1), y=round(cy + r * dy, 1), r=round(r * k, 1)))
    for dx, dy, k in ((-0.44, -0.40, 0.085), (-0.10, -0.50, 0.07)):
        parts.append('<circle cx="{x}" cy="{y}" r="{r}" fill="{c}"/>'.format(
            c=glint,
            x=round(cx + r * dx, 1), y=round(cy + r * dy, 1), r=round(r * k, 1)))
    return ''.join(parts)


_trees = [(45, 10, 10, 1), (14, 13, 12, 0), (29, 15, 7, 2), (56, 27, 9, 0),
          (29, 34, 14, 1), (9, 50, 10.5, 2), (52, 49, 12, 0), (29, 56, 8, 1)]

w('forest.svg', T,
  '<rect width="64" height="64" fill="#2e7d32"/>'
  '<circle cx="7" cy="36" r="3.3" fill="#1d5e24"/><circle cx="6.2" cy="35.2" r="1.9" fill="#348737"/>'
  '<circle cx="33.5" cy="5" r="2.7" fill="#1d5e24"/><circle cx="32.8" cy="4.3" r="1.5" fill="#348737"/>'
  '<circle cx="22" cy="50" r="2.6" fill="#1d5e24"/><circle cx="21.4" cy="49.3" r="1.4" fill="#348737"/>'
  '<g fill="#59b25a"><circle cx="4" cy="29" r="1.1"/><circle cx="31" cy="2" r="1.1"/><circle cx="61" cy="36" r="1"/></g>'
  + ''.join(_tree(*t) for t in _trees))

w('hill.svg', T,
  '<rect width="64" height="64" fill="#8a8f98"/>'
  '<path d="M0 0 H64 V10 Q48 15 32 10 T0 10 Z" fill="#9499a2"/>'
  '<path d="M0 50 Q16 45 32 50 T64 50 V64 H0 Z" fill="#7f848d"/>'
  '<path d="M0 11 Q8 6 16 11 T32 11 T48 11 T64 11" stroke="#a8adb5" stroke-width="1.6" fill="none"/>'
  '<path d="M0 13.5 Q8 8.5 16 13.5 T32 13.5 T48 13.5 T64 13.5" stroke="#777c85" stroke-width="2.4" fill="none"/>'
  '<path d="M0 27 Q8 22 16 27 T32 27 T48 27 T64 27" stroke="#a3a8b0" stroke-width="1.6" fill="none"/>'
  '<path d="M0 29.5 Q8 24.5 16 29.5 T32 29.5 T48 29.5 T64 29.5" stroke="#787d86" stroke-width="2.4" fill="none"/>'
  '<path d="M0 43 Q8 38 16 43 T32 43 T48 43 T64 43" stroke="#9fa4ac" stroke-width="1.6" fill="none"/>'
  '<path d="M0 45.5 Q8 40.5 16 45.5 T32 45.5 T48 45.5 T64 45.5" stroke="#747982" stroke-width="2.8" fill="none"/>'
  '<path d="M0 57 Q8 53 16 57 T32 57 T48 57 T64 57" stroke="#9ba0a8" stroke-width="1.5" fill="none"/>'
  '<path d="M0 59.5 Q8 55.5 16 59.5 T32 59.5 T48 59.5 T64 59.5" stroke="#727780" stroke-width="2.2" fill="none"/>'
  '<polygon points="41,28 45,19 52,17 58,22 57,30 50,34 43,33" fill="#6f747d"/>'
  '<polygon points="45,19 52,17 58,22 55,24 48,23 44,24" fill="#9aa0a8"/>'
  '<polygon points="47,20 52,18.5 55,21 49,22" fill="#b3b8bf"/>'
  '<polygon points="58,22 57,30 50,34 53,27" fill="#7c818a"/>'
  '<path d="M50 25 L53 29 L52 33" stroke="#5e636b" stroke-width="1.3" fill="none"/>'
  '<polygon points="8,57 11,49 18,47 24,51 23,59 15,61" fill="#6e737c"/>'
  '<polygon points="11,49 18,47 24,51 20,53 13,53" fill="#989da6"/>'
  '<polygon points="13,50 18,48.5 21,50.5 15,52" fill="#b0b5bd"/>'
  '<polygon points="24,51 23,59 15,61 19,55" fill="#787d86"/>'
  '<path d="M15 54 L19 57 L18 60" stroke="#5e636b" stroke-width="1.2" fill="none"/>'
  '<g fill="none" stroke="#7c8a70" stroke-width="1.6" stroke-linecap="round">'
  '<path d="M4 24 Q3 20 2 18 M7 24 Q7 19 8 16 M10 24 Q12 20 13 18"/>'
  '<path d="M54 42 Q53 38 52 36 M57 42 Q57 37 58 34 M60 42 Q62 38 63 36"/>'
  '<path d="M33 54 Q32 50 31 48 M36 54 Q36 49 37 46 M39 54 Q41 50 42 48"/></g>'
  '<g fill="none" stroke="#a6b196" stroke-width="1.3" stroke-linecap="round">'
  '<path d="M8 23 Q8 19 9 16 M58 41 Q58 37 59 34 M37 53 Q37 49 38 46"/></g>'
  '<g fill="#737881">'
  '<circle cx="28" cy="18" r="1.6"/><circle cx="50" cy="40" r="1.5"/><circle cx="16" cy="61" r="1.4"/>'
  '<circle cx="40" cy="11" r="1.3"/><circle cx="6" cy="40" r="1.5"/><circle cx="36" cy="36" r="1.4"/></g>'
  '<g fill="#a0a5ad">'
  '<circle cx="33" cy="42" r="1.3"/><circle cx="20" cy="32" r="1.2"/><circle cx="56" cy="10" r="1.2"/>'
  '<circle cx="30" cy="8" r="1.1"/><circle cx="61" cy="52" r="1.2"/></g>')

w('rock.svg', T,
  '<rect width="64" height="64" fill="#6b6f76"/>'
  '<ellipse cx="22" cy="16" rx="16" ry="8" fill="#70747c"/>'
  '<ellipse cx="48" cy="56" rx="14" ry="7" fill="#666a71"/>'
  '<polygon points="3,54 7,42 15,29 28,31 40,44 37,57 21,61 7,59" fill="#555960"/>'
  '<polygon points="7,42 15,29 28,31 24,42 13,45" fill="#7d828c"/>'
  '<polygon points="15,29 24,30 21,36 13,37" fill="#9aa0a8"/>'
  '<polygon points="24,42 28,31 40,44 35,52 27,49" fill="#6c7179"/>'
  '<polygon points="40,44 37,57 21,61 22,52 35,52" fill="#5c6068"/>'
  '<path d="M19 40 L23 47 L20 54" stroke="#3f4349" stroke-width="1.4" fill="none"/>'
  '<path d="M30 36 L33 42 L31 47" stroke="#3f4349" stroke-width="1.2" fill="none"/>'
  '<polygon points="35,22 44,10 58,12 62,25 57,38 46,43 38,35" fill="#575b63"/>'
  '<polygon points="44,10 58,12 56,20 47,22 39,19" fill="#898e96"/>'
  '<polygon points="45,11 54,12 52,17 46,18" fill="#a7acb4"/>'
  '<polygon points="58,12 62,25 57,38 51,33 56,20" fill="#686d75"/>'
  '<polygon points="51,33 57,38 46,43 38,35 47,34" fill="#5e626a"/>'
  '<path d="M48 21 L51 27 L49 32" stroke="#3f4349" stroke-width="1.2" fill="none"/>'
  '<polygon points="49,54 53,47 59,47 62,52 59,59 51,61" fill="#5c6068"/>'
  '<polygon points="53,47 59,47 61,51 54,52" fill="#868b93"/>'
  '<polygon points="54,48 58,48 59,50 55,51" fill="#a4a9b0"/>'
  '<polygon points="62,52 59,59 51,61 53,55" fill="#555960"/>'
  '<polygon points="5,20 8,13 14,12 17,17 14,23 8,25" fill="#60646c"/>'
  '<polygon points="8,13 14,12 15,16 10,17" fill="#8c9199"/>'
  '<polygon points="9,13.5 13,13 13.5,15 10,16" fill="#a4a9b0"/>'
  '<polygon points="15,16 17,17 14,23 11,21" fill="#565a62"/>'
  '<path d="M30 5 L32 9 L30 12" stroke="#5b5f67" stroke-width="1.2" fill="none"/>'
  '<path d="M44 47 L47 51" stroke="#5b5f67" stroke-width="1.2" fill="none"/>'
  '<path d="M2 45 L5 47" stroke="#5b5f67" stroke-width="1.2" fill="none"/>'
  '<g fill="#555960">'
  '<circle cx="24" cy="14" r="1.8"/><circle cx="34" cy="60" r="1.6"/><circle cx="46" cy="58" r="1.4"/>'
  '<circle cx="8" cy="36" r="1.5"/><circle cx="31" cy="20" r="1.2"/><circle cx="58" cy="6" r="1.4"/></g>'
  '<g fill="#8a8f98">'
  '<circle cx="26" cy="15.5" r="1.1"/><circle cx="36" cy="61" r="0.9"/><circle cx="47" cy="59.5" r="0.8"/>'
  '<circle cx="9" cy="37" r="0.9"/><circle cx="23" cy="11" r="1.2"/><circle cx="41" cy="8" r="1.1"/></g>')

w('road.svg', T,
  '<rect width="64" height="64" fill="#8b6f47"/>'
  '<rect x="0" y="0" width="4" height="64" fill="#806540"/>'
  '<rect x="60" y="0" width="4" height="64" fill="#806540"/>'
  '<rect x="4" y="0" width="1.5" height="64" fill="#9a8058"/>'
  '<rect x="58.5" y="0" width="1.5" height="64" fill="#745b39"/>'
  '<ellipse cx="32" cy="14" rx="20" ry="7" fill="#92764e"/>'
  '<ellipse cx="18" cy="46" rx="14" ry="8" fill="#846941"/>'
  '<ellipse cx="52" cy="58" rx="10" ry="4" fill="#93774f"/>'
  '<ellipse cx="32" cy="10" rx="7" ry="3" fill="#7a5f3c"/>'
  '<ellipse cx="50" cy="58" rx="6" ry="2.5" fill="#7a5f3c"/>'
  '<path d="M21 0 V64" stroke="#7a5f3c" stroke-width="6.5" stroke-dasharray="12 4" fill="none"/>'
  '<path d="M21 0 V64" stroke="#644e30" stroke-width="2.4" stroke-dasharray="12 4" fill="none"/>'
  '<path d="M17.3 0 V64" stroke="#9d8259" stroke-width="1.2" stroke-dasharray="12 4" fill="none"/>'
  '<path d="M43 0 V64" stroke="#7a5f3c" stroke-width="6.5" stroke-dasharray="12 4" fill="none"/>'
  '<path d="M43 0 V64" stroke="#644e30" stroke-width="2.4" stroke-dasharray="12 4" fill="none"/>'
  '<path d="M39.3 0 V64" stroke="#9d8259" stroke-width="1.2" stroke-dasharray="12 4" fill="none"/>'
  '<path d="M30 22 L34 27 L32 33" stroke="#6b5334" stroke-width="1.2" fill="none"/>'
  '<path d="M36 46 L32 50 L33 55" stroke="#6b5334" stroke-width="1.2" fill="none"/>'
  '<g fill="#a0875d">'
  '<circle cx="31" cy="34" r="1.9"/><circle cx="34" cy="35" r="1.2"/><circle cx="7" cy="40" r="2"/>'
  '<circle cx="56" cy="24" r="2.2"/><circle cx="55" cy="46" r="1.6"/><circle cx="11" cy="18" r="1.6"/>'
  '<circle cx="52" cy="8" r="1.5"/><circle cx="33" cy="56" r="1.5"/><circle cx="18" cy="14" r="1.2"/>'
  '<circle cx="24" cy="48" r="1.3"/><circle cx="46" cy="16" r="1.2"/></g>'
  '<g fill="#b39a72">'
  '<circle cx="34" cy="35.8" r="0.9"/><circle cx="58" cy="25" r="1.1"/><circle cx="53" cy="10" r="0.9"/>'
  '<circle cx="10" cy="41" r="0.9"/><circle cx="35" cy="57" r="0.8"/><circle cx="12" cy="19" r="0.8"/></g>'
  '<g fill="#6b5334">'
  '<circle cx="30" cy="36" r="1.1"/><circle cx="54" cy="25" r="0.9"/><circle cx="9" cy="42" r="0.9"/>'
  '<circle cx="55" cy="47" r="0.9"/><circle cx="34" cy="58" r="0.9"/><circle cx="27" cy="44" r="0.9"/>'
  '<circle cx="50" cy="38" r="0.8"/></g>'
  '<polygon points="6,8 9,6 11,9 8,11" fill="#a0875d"/>'
  '<polygon points="53,42 56,40 58,43 55,45" fill="#9c825e"/>'
  '<polygon points="14,54 17,52 19,55 16,57" fill="#9c825e"/>')

I = 'items'

w('iron-ore.svg', I,
  '<polygon points="5,20 7,11 12,6 21,5 27,10 29,17 26,24 19,28 10,27 6,25" fill="#555960"/>'
  '<polygon points="7,11 12,6 21,5 24,9 17,14 10,16 7,15" fill="#878c94"/>'
  '<polygon points="12,6 21,5 23,8 16,11 11,10" fill="#9fa4ac"/>'
  '<polygon points="24,9 27,10 29,17 25,20 21,15" fill="#747981"/>'
  '<polygon points="5,20 10,16 17,14 21,15 25,20 26,24 19,28 10,27 6,25" fill="#5c6068"/>'
  '<path d="M5 20 L10 16 L17 14 L21 15 L25 20" stroke="#44484f" stroke-width="1.2" fill="none"/>'
  '<polygon points="10,13 14,10 19,12 20,16 17,20 12,19 9,16" fill="#b9bfc7"/>'
  '<polygon points="11,13 14,11 17,12 15,14 12,15" fill="#e4e8ec"/>'
  '<polygon points="16,18 19,15 19,17 17,20 14,20" fill="#9aa2ac"/>'
  '<polygon points="21,13 25,12 27,15 26,19 23,21 20,18" fill="#c9ced4"/>'
  '<polygon points="22,14 25,13 26,15 23,16" fill="#f5f7f9"/>'
  '<polygon points="23,19 26,17 25,20 23,21" fill="#9aa2ac"/>'
  '<polygon points="14,22 18,20 22,22 22,25 19,27 15,26 13,24" fill="#b2b8c0"/>'
  '<polygon points="15,22.5 18,21 20,22 17,23.5" fill="#e8ecf0"/>'
  '<polygon points="19,25 21,24 21,25 19,27 16,26" fill="#9299a2"/>'
  '<polygon points="7,20 10,19 11,22 9,24 7,23" fill="#b9bfc7"/>'
  '<polygon points="8,20.5 9.5,20 10,21.5 8.5,22" fill="#e4e8ec"/>'
  '<polygon points="24,9 27,10 27,12 25,12 23,11" fill="#b9bfc7"/>'
  '<polygon points="25,9.6 26.5,10.2 26,11.2 24.6,10.8" fill="#e4e8ec"/>'
  '<g fill="#dfe3e8">'
  '<circle cx="11" cy="8" r="1.1"/><circle cx="22" cy="6" r="0.9"/><circle cx="26" cy="22" r="0.9"/>'
  '<circle cx="14" cy="25" r="0.8"/><circle cx="7" cy="17" r="0.8"/></g>'
  '<g fill="#3f4349">'
  '<circle cx="12" cy="18" r="0.9"/><circle cx="21" cy="22" r="0.8"/><circle cx="8" cy="25" r="0.8"/></g>', 32, 32)

w('iron-ingot.svg', I,
  '<g transform="translate(0 2)">'
  '<polygon points="9,12 13,6 25,6 21,12" fill="#b9c1cb"/>'
  '<polygon points="9,12 13,6 10,16 6,22" fill="#a8b0ba"/>'
  '<polygon points="21,12 25,6 26,16 22,22" fill="#636c76"/>'
  '<polygon points="9,12 21,12 22,22 6,22" fill="#7f8892"/>'
  '<polygon points="14,7.2 23.8,7.2 22.4,9.2 12.8,9.2" fill="#dde3e9"/>'
  '<polygon points="14.6,7.7 19.8,7.7 17.4,9 13.6,9" fill="#f2f5f7"/>'
  '<path d="M13 6 L25 6" stroke="#eef2f5" stroke-width="1" fill="none"/>'
  '<path d="M9 12 L13 6" stroke="#d5dbe1" stroke-width="1.2" fill="none"/>'
  '<path d="M6 22 L10 16" stroke="#8f97a1" stroke-width="1.2" fill="none"/>'
  '<polygon points="9,12 21,12 21.3,14.2 8.7,14.2" fill="#929ba5"/>'
  '<polygon points="7.2,19 21.6,19 22,22 6,22" fill="#68717b"/>'
  '<polygon points="10.8,14.2 13.2,14.2 11.4,19 8.6,19" fill="#a8b1bb"/>'
  '<rect x="14.8" y="15.2" width="4.6" height="2.2" fill="#59626c"/>'
  '<rect x="14.8" y="17.5" width="4.6" height="0.7" fill="#98a1ab"/>'
  '<path d="M21 12 L25 6" stroke="#b3bbc4" stroke-width="1.2" fill="none"/>'
  '<polygon points="21.8,18.4 25.4,12.4 26,16 22,22" fill="#555e68"/>'
  '<path d="M6 22 L22 22 L26 16" stroke="#4e565f" stroke-width="1" fill="none"/>'
  '</g>', 32, 32)

P = 'projectiles'

w('cannon-shell.svg', P,
  '<path d="M4 11 Q4.5 5 8 2 Q11.5 5 12 11 Z" fill="#a8aeb6"/>'
  '<path d="M4 11 Q4.5 5 8 2 L8 11 Z" fill="#c6cbd1"/>'
  '<path d="M8 2 Q11.5 5 12 11 L8 11 Z" fill="#878d95"/>'
  '<path d="M5.2 10.4 Q5.7 6.4 7.6 3.9" stroke="#eef1f4" stroke-width="0.9" fill="none" stroke-linecap="round"/>'
  '<circle cx="7.4" cy="4.2" r="0.8" fill="#ffffff"/>'
  '<rect x="4" y="11" width="8" height="13" fill="#98a0a8"/>'
  '<rect x="5" y="11" width="1.8" height="13" fill="#c2c8ce"/>'
  '<rect x="10" y="11" width="2" height="13" fill="#737a82"/>'
  '<rect x="4" y="14" width="8" height="1" fill="#868d95"/>'
  '<rect x="4" y="21.5" width="8" height="1" fill="#868d95"/>'
  '<rect x="4" y="18" width="8" height="3" fill="#bd8444"/>'
  '<rect x="5" y="18" width="1.8" height="3" fill="#d9a45e"/>'
  '<rect x="10" y="18" width="2" height="3" fill="#96683a"/>'
  '<rect x="4" y="24" width="8" height="5" fill="#565b62"/>'
  '<rect x="4" y="24" width="8" height="1.1" fill="#7d848c"/>'
  '<rect x="5" y="25" width="1.6" height="2.4" fill="#6f757d"/>'
  '<rect x="4" y="27.8" width="8" height="1.2" fill="#44484e"/>'
  '<rect x="5.2" y="29" width="5.6" height="1" rx="0.5" fill="#3f4348"/>', 16, 32)

w('tank-shell.svg', P,
  '<path d="M5 12 Q5.5 5 10 1.5 Q14.5 5 15 12 Z" fill="#87925e"/>'
  '<path d="M5 12 Q5.5 5 10 1.5 L10 12 Z" fill="#a3ad78"/>'
  '<path d="M10 1.5 Q14.5 5 15 12 L10 12 Z" fill="#6f7a4c"/>'
  '<path d="M6.6 11.4 Q7.1 6.6 9.4 3.4" stroke="#d8dfb6" stroke-width="1" fill="none" stroke-linecap="round"/>'
  '<circle cx="9.4" cy="3.8" r="0.9" fill="#f2f5de"/>'
  '<rect x="5" y="12" width="10" height="8.5" fill="#6b7a4a"/>'
  '<rect x="6.3" y="12" width="2.2" height="8.5" fill="#8b9a62"/>'
  '<rect x="12.5" y="12" width="2.5" height="8.5" fill="#566139"/>'
  '<rect x="7" y="12" width="0.9" height="8.5" fill="#a3b078"/>'
  '<rect x="5" y="20.5" width="10" height="2.7" fill="#474d38"/>'
  '<rect x="5" y="20.5" width="10" height="0.9" fill="#697053"/>'
  '<rect x="5" y="23.6" width="10" height="3" fill="#b5854a"/>'
  '<rect x="6.3" y="23.6" width="2" height="3" fill="#d3a566"/>'
  '<rect x="12.5" y="23.6" width="2.5" height="3" fill="#8a6336"/>'
  '<rect x="5" y="27" width="10" height="7.5" fill="#3d4331"/>'
  '<rect x="5" y="27" width="10" height="1.2" fill="#666d50"/>'
  '<rect x="6.3" y="28.2" width="1.8" height="4.6" fill="#565d42"/>'
  '<rect x="5" y="32.4" width="10" height="1.4" fill="#2e3325"/>'
  '<rect x="6" y="34.1" width="8" height="1.2" rx="0.6" fill="#292d20"/>', 20, 36)


def _rot_group(content, angle, cx=32, cy=32):
    return '<g transform="rotate({a} {cx} {cy})">{c}</g>'.format(a=angle, cx=cx, cy=cy, c=content)


_laser_lug = (
    '<rect x="27.5" y="1" width="9" height="10" rx="2" fill="#4a525d"/>'
    '<rect x="28.7" y="2" width="2.2" height="7.5" rx="1" fill="#6b7480"/>'
    '<circle cx="32" cy="5" r="1.7" fill="#23272d"/>'
    '<circle cx="32" cy="5" r="0.75" fill="#7d8691"/>'
)
_laser_clamp = (
    '<polygon points="29,11.5 35,11.5 34.2,18 29.8,18" fill="#4a525d"/>'
    '<polygon points="29,11.5 31,11.5 31,18 29.8,18" fill="#6b7480"/>'
    '<polygon points="33.2,11.5 35,11.5 34.2,18 33.2,18" fill="#3a4049"/>'
    '<rect x="30.2" y="18" width="3.6" height="2.2" fill="#ff5555"/>'
    '<rect x="31" y="18" width="1.6" height="0.9" fill="#ffb0b0"/>'
)
_cardinals = (0, 90, 180, 270)
_diagonals = (45, 135, 225, 315)

w('laser-defense.svg', P,
  ''.join(_rot_group(_laser_lug, a) for a in _cardinals)
  + '<circle cx="32" cy="32" r="26" fill="#2f343c"/>'
  + '<circle cx="32" cy="32" r="24.8" fill="#3f4650"/>'
  + '<path d="M9.8 23.9 A23.6 23.6 0 0 1 43.8 11.6" stroke="#6b7480" stroke-width="2" fill="none" stroke-linecap="round"/>'
  + '<path d="M54.8 38.1 A23.6 23.6 0 0 1 27.9 55.2" stroke="#23272d" stroke-width="2.2" fill="none" stroke-linecap="round"/>'
  + ''.join(_rot_group(
      '<circle cx="32" cy="10.5" r="2" fill="#2a2f37"/>'
      '<circle cx="32" cy="10.5" r="1.1" fill="#6b7480"/>'
      '<circle cx="31.6" cy="10.1" r="0.45" fill="#c2c9d0"/>', a) for a in _diagonals)
  + '<circle cx="32" cy="32" r="19.8" fill="#2e333c"/>'
  + '<circle cx="32" cy="32" r="18.8" fill="none" stroke="#3a4049" stroke-width="1"/>'
  + ''.join(_rot_group(
      '<circle cx="32" cy="15.5" r="2.5" fill="#23272d"/>'
      '<circle cx="32" cy="15.5" r="1.4" fill="#ff5a5a"/>'
      '<circle cx="31.6" cy="15.1" r="0.6" fill="#ffd0d0"/>', a) for a in _diagonals)
  + '<circle cx="32" cy="32" r="14.5" fill="#3a4049"/>'
  + '<circle cx="32" cy="32" r="13.6" fill="none" stroke="#59626e" stroke-width="1.4"/>'
  + '<path d="M20.7 26.7 A12.5 12.5 0 0 1 37.3 20.7" stroke="#6b7480" stroke-width="1.5" fill="none" stroke-linecap="round"/>'
  + ''.join(_rot_group(_laser_clamp, a) for a in _cardinals)
  + '<circle cx="32" cy="32" r="10" fill="#8f2a2d"/>'
  + '<circle cx="32" cy="32" r="8.4" fill="#d63a3a"/>'
  + '<circle cx="32" cy="32" r="6.6" fill="#ff4c4c"/>'
  + '<circle cx="32" cy="32" r="4.4" fill="#ff8585"/>'
  + '<circle cx="32" cy="32" r="2.4" fill="#ffd4d4"/>'
  + '<circle cx="32" cy="32" r="1" fill="#ffffff"/>'
  + '<circle cx="29.4" cy="28.8" r="1.1" fill="#ffc9c9"/>', 64, 64)


def _portal_arm(angle):
    return ('<g transform="rotate({a} 48 48)">'
            '<path d="M38.4 21.7 A28 28 0 0 1 72.2 34" stroke="#2f7fae" stroke-width="5" fill="none" stroke-linecap="round"/>'
            '<path d="M44.9 26.2 A22 22 0 0 1 68.9 41.2" stroke="#4ea3d4" stroke-width="4.6" fill="none" stroke-linecap="round"/>'
            '<path d="M49.1 32 A16 16 0 0 1 63.9 46.3" stroke="#7cc7f0" stroke-width="4.2" fill="none" stroke-linecap="round"/>'
            '<path d="M50.8 38.4 A10 10 0 0 1 57.9 49.1" stroke="#b4e3ff" stroke-width="3.6" fill="none" stroke-linecap="round"/>'
            '</g>').format(a=angle)


_portal_joints = ''.join(
    _rot_group('<path d="M48 4.6 V12.6"/>', a, 48, 48) for a in range(15, 360, 30))
_portal_bolts = ''.join(
    _rot_group('<circle cx="48" cy="8.5" r="1.5" fill="#24272c"/>'
               '<circle cx="47.6" cy="8.1" r="0.7" fill="#a2a9b2"/>', a, 48, 48)
    for a in [22.5 + 45 * k for k in range(8)])
_portal_gems = ''.join(
    _rot_group('<circle cx="48" cy="9.5" r="4.3" fill="#24272c"/>'
               '<polygon points="48,6.2 51.2,9.5 48,12.8 44.8,9.5" fill="#3f8fc4"/>'
               '<polygon points="48,7.4 50,9.5 48,11.4 46,9.5" fill="#8fd1f5"/>'
               '<circle cx="48" cy="9.5" r="0.9" fill="#e8f7ff"/>', a, 48, 48)
    for a in _cardinals)
_portal_sparks = ''.join(
    _rot_group('<circle cx="70.7" cy="37.4" r="1.8" fill="#dff4ff"/>'
               '<circle cx="66.2" cy="40.6" r="1" fill="#9fdcfa"/>', a, 48, 48)
    for a in _cardinals)

w('gate-portal.svg', P,
  '<circle cx="48" cy="48" r="45" fill="#2f3339"/>'
  '<circle cx="48" cy="48" r="43.5" fill="#565c65"/>'
  '<circle cx="48" cy="48" r="41.8" fill="none" stroke="#474d56" stroke-width="1.4"/>'
  '<g stroke="#33373d" stroke-width="2.2" stroke-linecap="round">' + _portal_joints + '</g>'
  '<path d="M4.7 40.4 A44 44 0 0 1 70 9.9" stroke="#8a919a" stroke-width="2" fill="none" stroke-linecap="round"/>'
  '<path d="M91.3 55.6 A44 44 0 0 1 26 86.1" stroke="#23262b" stroke-width="2.6" fill="none" stroke-linecap="round"/>'
  + _portal_gems + _portal_bolts
  + '<circle cx="48" cy="48" r="35.5" fill="#2a2e34"/>'
  + '<circle cx="48" cy="48" r="34" fill="#0e2337"/>'
  + '<circle cx="48" cy="48" r="32.5" fill="#12314b"/>'
  + '<circle cx="48" cy="48" r="29.5" fill="none" stroke="#246a96" stroke-width="2.4"/>'
  + ''.join(_portal_arm(a) for a in _cardinals)
  + '<circle cx="48" cy="48" r="8.6" fill="#7ecdf7"/>'
  + '<circle cx="48" cy="48" r="6.4" fill="#b8e8ff"/>'
  + '<circle cx="48" cy="48" r="4" fill="#f4fcff"/>'
  + '<circle cx="48" cy="48" r="1.9" fill="#ffffff"/>'
  + _portal_sparks
  + '<circle cx="48" cy="48" r="33.6" fill="none" stroke="#3a8fc0" stroke-width="1.6"/>', 96, 96)

w('iron-pipe.svg', P,
  '<rect x="9" y="4" width="14" height="56" fill="#828a94"/>'
  '<rect x="20" y="4" width="3" height="56" fill="#626970"/>'
  '<rect x="22" y="4" width="1" height="56" fill="#535a61"/>'
  '<rect x="10.4" y="4" width="3.2" height="56" fill="#a6aeb8"/>'
  '<rect x="11.6" y="4" width="1.3" height="56" fill="#c8cfd7"/>'
  '<rect x="9" y="20.2" width="14" height="2" fill="#737b84"/>'
  '<rect x="9" y="20.2" width="14" height="0.7" fill="#959da7"/>'
  '<rect x="9" y="49.2" width="14" height="2" fill="#737b84"/>'
  '<rect x="9" y="49.2" width="14" height="0.7" fill="#959da7"/>'
  '<rect x="9" y="12.4" width="14" height="4.4" fill="#b08a3c"/>'
  '<rect x="9" y="12.4" width="14" height="1" fill="#d6b45e"/>'
  '<rect x="9" y="15.8" width="14" height="1" fill="#876a2c"/>'
  '<rect x="10.4" y="13.4" width="3.2" height="2.4" fill="#cba54e"/>'
  '<rect x="4" y="1" width="24" height="8.5" rx="2" fill="#5a6068"/>'
  '<rect x="5" y="2" width="22" height="1.6" rx="0.8" fill="#7a828c"/>'
  '<rect x="5" y="7.4" width="22" height="1.5" rx="0.75" fill="#43484e"/>'
  '<circle cx="6.4" cy="5" r="2" fill="#2c3036"/><circle cx="6.4" cy="5" r="1.2" fill="#98a0aa"/><circle cx="6.2" cy="4.7" r="0.55" fill="#d0d6dc"/>'
  '<circle cx="25.6" cy="5" r="2" fill="#2c3036"/><circle cx="25.6" cy="5" r="1.2" fill="#98a0aa"/><circle cx="25.4" cy="4.7" r="0.55" fill="#d0d6dc"/>'
  '<ellipse cx="16" cy="5" rx="7.4" ry="2.6" fill="#2a2e33"/>'
  '<ellipse cx="16" cy="5.5" rx="6.2" ry="1.8" fill="#15181c"/>'
  '<path d="M8.7 5 A7.4 2.6 0 0 1 23.3 5" stroke="#9aa2ac" stroke-width="0.9" fill="none"/>'
  '<rect x="4" y="27" width="24" height="9" rx="2" fill="#5a6068"/>'
  '<rect x="5" y="28" width="22" height="1.6" rx="0.8" fill="#7a828c"/>'
  '<rect x="5" y="34.4" width="22" height="1.4" rx="0.7" fill="#43484e"/>'
  '<rect x="9.5" y="29.6" width="13" height="4.8" rx="1" fill="#666d76"/>'
  '<rect x="9.5" y="29.6" width="13" height="1.1" rx="0.55" fill="#8a929c"/>'
  '<rect x="9.5" y="33.2" width="13" height="1.2" rx="0.6" fill="#50565d"/>'
  '<circle cx="6.4" cy="31.5" r="2.2" fill="#2c3036"/><circle cx="6.4" cy="31.5" r="1.35" fill="#98a0aa"/><circle cx="6.2" cy="31.2" r="0.6" fill="#d0d6dc"/>'
  '<circle cx="25.6" cy="31.5" r="2.2" fill="#2c3036"/><circle cx="25.6" cy="31.5" r="1.35" fill="#98a0aa"/><circle cx="25.4" cy="31.2" r="0.6" fill="#d0d6dc"/>'
  '<circle cx="12" cy="32" r="1.2" fill="#3a3f45"/><circle cx="12" cy="32" r="0.65" fill="#a2aab4"/>'
  '<circle cx="20" cy="32" r="1.2" fill="#3a3f45"/><circle cx="20" cy="32" r="0.65" fill="#a2aab4"/>'
  '<rect x="4" y="55" width="24" height="8.5" rx="2" fill="#5a6068"/>'
  '<rect x="5" y="56" width="22" height="1.6" rx="0.8" fill="#7a828c"/>'
  '<rect x="5" y="61.4" width="22" height="1.5" rx="0.75" fill="#43484e"/>'
  '<circle cx="6.4" cy="59" r="2" fill="#2c3036"/><circle cx="6.4" cy="59" r="1.2" fill="#98a0aa"/><circle cx="6.2" cy="58.7" r="0.55" fill="#d0d6dc"/>'
  '<circle cx="25.6" cy="59" r="2" fill="#2c3036"/><circle cx="25.6" cy="59" r="1.2" fill="#98a0aa"/><circle cx="25.4" cy="58.7" r="0.55" fill="#d0d6dc"/>'
  '<rect x="9.5" y="57.2" width="13" height="4.4" rx="1" fill="#666d76"/>'
  '<rect x="9.5" y="57.2" width="13" height="1" rx="0.5" fill="#8a929c"/>', 32, 64)

E = 'entities'
B = 'buildings'

# ============================================================================
# 单位：正上方俯视人形 / 车辆，rotation=0 时朝上；透明底。
# 人形（player/builder-unit/soldier）：躯干是一个居中 (32,32) 的圆，小一圈的头盔圆叠在上面，
# 朝向正前方的工具/武器伸出圆外表示朝向；深色墨线 (#1c2229) 勾边，草地上也能读出来。
# ============================================================================

# 玩家（兼工程师/战士）：正上方俯视的圆形蓝甲躯干 + 圆形黄色头盔（前灯）+ 双手握持的黄握把扳手，朝上。
w('player.svg', E,
  # 圆形躯干（从头顶看下去，肩膀/躯干是一个圆，直径约 40）+ 深色勾边
  '<circle cx="32" cy="32" r="19.5" fill="#3f6fb5" stroke="#1c2229" stroke-width="2.2"/>'
  # 圆身顶部高光弧与右后侧阴影弧
  '<path d="M24.1 15.1 A18.6 18.6 0 0 1 39.9 15.1" fill="none" stroke="#6d9bd8" stroke-width="2.2" stroke-linecap="round"/>'
  '<path d="M47.2 40.8 A17.5 17.5 0 0 1 36.5 48.9" fill="none" stroke="#2f5a94" stroke-width="3" stroke-linecap="round"/>'
  # 左右肩甲弧（墨线打底 + 蓝甲 + 外侧黄色肩章）
  '<path d="M16 23.8 A18 18 0 0 0 16 40.2" fill="none" stroke="#1c2229" stroke-width="7.2" stroke-linecap="round"/>'
  '<path d="M48 23.8 A18 18 0 0 1 48 40.2" fill="none" stroke="#1c2229" stroke-width="7.2" stroke-linecap="round"/>'
  '<path d="M16 23.8 A18 18 0 0 0 16 40.2" fill="none" stroke="#4f80c6" stroke-width="4.6" stroke-linecap="round"/>'
  '<path d="M48 23.8 A18 18 0 0 1 48 40.2" fill="none" stroke="#4f80c6" stroke-width="4.6" stroke-linecap="round"/>'
  '<path d="M15.1 27.5 A17.5 17.5 0 0 0 15.1 36.5" fill="none" stroke="#e8c14a" stroke-width="3.6" stroke-linecap="round"/>'
  '<path d="M48.9 27.5 A17.5 17.5 0 0 1 48.9 36.5" fill="none" stroke="#e8c14a" stroke-width="3.6" stroke-linecap="round"/>'
  # 背部小包（在圆身靠后处，黄条识别）
  '<rect x="26" y="44.5" width="12" height="6" rx="2.2" fill="#2c528c" stroke="#1c2229" stroke-width="1.5"/>'
  '<rect x="28" y="46.2" width="8" height="2.2" rx="1.1" fill="#e8c14a"/>'
  # 黄色头盔圆（叠在躯干圆上、略靠前；中心脊线 + 前灯 = 朝上）
  '<circle cx="32" cy="29" r="12.6" fill="#d9ad34" stroke="#1c2229" stroke-width="2.2"/>'
  '<circle cx="32" cy="28.3" r="9.6" fill="#f4c542"/>'
  '<path d="M25.6 25.6 A7.8 7.8 0 0 1 31.4 20.9" fill="none" stroke="#f9e08a" stroke-width="2.2" stroke-linecap="round"/>'
  '<rect x="30.6" y="19.6" width="2.8" height="17.6" rx="1.4" fill="#f9e08a"/>'
  '<rect x="28.8" y="16.4" width="6.4" height="4" rx="2" fill="#3f4650" stroke="#1c2229" stroke-width="1.1"/>'
  '<circle cx="32" cy="18.4" r="1.9" fill="#fff6ce" stroke="#1c2229" stroke-width="1"/>'
  '<circle cx="31.3" cy="17.7" r="0.6" fill="#ffffff"/>'
  # 扳手（黄握把）在右前方、略向内倾、朝正前方伸出圆外
  '<g transform="translate(46,22) rotate(-10)" stroke="#1c2229" stroke-width="1.3">'
  '<rect x="-1.8" y="-12" width="3.6" height="14.5" rx="1.6" fill="#c9ced4"/>'
  '<path d="M-4 -16.8 H-1.4 V-13.6 H1.4 V-16.8 H4 V-9.6 H-4 Z" fill="#d5dae0"/>'
  '<rect x="-1.8" y="-5.2" width="3.6" height="3.6" fill="#e8c14a"/>'
  '<path d="M-0.7 -11.6 V-9.2" stroke="#8a949e" stroke-width="1"/>'
  '</g>'
  # 两只小圆手都在右前方握工具：左手托扳手前段、右手握住握把（不与头盔对称成“耳朵”）
  '<circle cx="44.5" cy="13.5" r="3" fill="#2f5a94" stroke="#1c2229" stroke-width="1.6"/>'
  '<circle cx="43.6" cy="12.6" r="1.1" fill="#4f80c6"/>'
  '<circle cx="46" cy="22.5" r="3.4" fill="#2f5a94" stroke="#1c2229" stroke-width="1.6"/>'
  '<circle cx="45" cy="21.4" r="1.2" fill="#4f80c6"/>')


# 基地卡车：蓝灰车头（挡风玻璃/车顶警灯）+ 木色货斗（木箱、帆布卷、蓝桶、警示条）。
w('base-truck.svg', E,
  # 轮胎（三轴）
  '<rect x="6" y="8" width="8" height="13" rx="3" fill="#24282d" stroke="#14181c" stroke-width="1.5"/>'
  '<rect x="50" y="8" width="8" height="13" rx="3" fill="#24282d" stroke="#14181c" stroke-width="1.5"/>'
  '<rect x="6" y="24" width="8" height="12" rx="3" fill="#24282d" stroke="#14181c" stroke-width="1.5"/>'
  '<rect x="50" y="24" width="8" height="12" rx="3" fill="#24282d" stroke="#14181c" stroke-width="1.5"/>'
  '<rect x="6" y="40" width="8" height="16" rx="3" fill="#24282d" stroke="#14181c" stroke-width="1.5"/>'
  '<rect x="50" y="40" width="8" height="16" rx="3" fill="#24282d" stroke="#14181c" stroke-width="1.5"/>'
  '<g fill="#3f464e">'
  '<rect x="8" y="10" width="5" height="2"/><rect x="8" y="14" width="5" height="2"/><rect x="8" y="18" width="5" height="2"/>'
  '<rect x="52" y="10" width="5" height="2"/><rect x="52" y="14" width="5" height="2"/><rect x="52" y="18" width="5" height="2"/>'
  '<rect x="8" y="26" width="5" height="2"/><rect x="8" y="30" width="5" height="2"/><rect x="8" y="34" width="5" height="2"/>'
  '<rect x="52" y="26" width="5" height="2"/><rect x="52" y="30" width="5" height="2"/><rect x="52" y="34" width="5" height="2"/>'
  '<rect x="8" y="42" width="5" height="2"/><rect x="8" y="46" width="5" height="2"/><rect x="8" y="50" width="5" height="2"/><rect x="8" y="54" width="5" height="2"/>'
  '<rect x="52" y="42" width="5" height="2"/><rect x="52" y="46" width="5" height="2"/><rect x="52" y="50" width="5" height="2"/><rect x="52" y="54" width="5" height="2"/>'
  '</g>'
  '<circle cx="9.6" cy="13.5" r="2.2" fill="#8a949e" stroke="#14181c" stroke-width="0.9"/>'
  '<circle cx="53.6" cy="13.5" r="2.2" fill="#8a949e" stroke="#14181c" stroke-width="0.9"/>'
  '<circle cx="9.6" cy="29" r="2.2" fill="#8a949e" stroke="#14181c" stroke-width="0.9"/>'
  '<circle cx="53.6" cy="29" r="2.2" fill="#8a949e" stroke="#14181c" stroke-width="0.9"/>'
  '<circle cx="9.6" cy="47" r="2.2" fill="#8a949e" stroke="#14181c" stroke-width="0.9"/>'
  '<circle cx="53.6" cy="47" r="2.2" fill="#8a949e" stroke="#14181c" stroke-width="0.9"/>'
  # 前保险杠
  '<rect x="15" y="3" width="34" height="4" rx="2" fill="#2f3a44" stroke="#14181c" stroke-width="1.2"/>'
  '<rect x="17" y="3.6" width="30" height="1.2" rx="0.6" fill="#4a5663"/>'
  # 蓝灰车头
  '<rect x="12" y="5" width="40" height="23" rx="7" fill="#5a7d9a" stroke="#1d2733" stroke-width="1.5"/>'
  # 挡风玻璃
  '<rect x="16" y="8.5" width="32" height="7" rx="2" fill="#bcd8e8" stroke="#1d2733" stroke-width="1.3"/>'
  '<path d="M19 10 H27 L25 14 H18 Z" fill="#e4f1f9"/>'
  '<path d="M36 10 H43 L42.5 13 H35.5 Z" fill="#e4f1f9"/>'
  '<path d="M20 12.8 L24 11.2" stroke="#8fb4c9" stroke-width="1.2" fill="none"/>'
  # 后视镜
  '<rect x="8.8" y="9.4" width="4.2" height="3.4" rx="1.2" fill="#2f3a44" stroke="#14181c" stroke-width="0.9"/>'
  '<rect x="51" y="9.4" width="4.2" height="3.4" rx="1.2" fill="#2f3a44" stroke="#14181c" stroke-width="0.9"/>'
  # 车顶与双警灯
  '<rect x="15" y="16" width="34" height="10" rx="3" fill="#4f7190" stroke="#1d2733" stroke-width="1.3"/>'
  '<rect x="23" y="17" width="18" height="4.6" rx="2.2" fill="#2f3a44"/>'
  '<rect x="25.4" y="18" width="5" height="2.6" rx="1" fill="#f7d76d"/>'
  '<rect x="33.6" y="18" width="5" height="2.6" rx="1" fill="#f7d76d"/>'
  # 木色货斗
  '<rect x="12" y="30.5" width="40" height="29.5" rx="4" fill="#b98a4a" stroke="#1d2733" stroke-width="1.5"/>'
  '<rect x="14.5" y="33" width="35" height="25" rx="2" fill="#c9a05e" stroke="#8a6a34" stroke-width="1.2"/>'
  '<path d="M22 34 V58 M29 34 V58 M36 34 V58 M43 34 V58" stroke="#a37a3a" stroke-width="1.4" fill="none"/>'
  # 货斗两侧木栏与尾门
  '<rect x="12" y="30.5" width="3.4" height="29.5" rx="1.6" fill="#a3753c" stroke="#1d2733" stroke-width="1.2"/>'
  '<rect x="48.6" y="30.5" width="3.4" height="29.5" rx="1.6" fill="#a3753c" stroke="#1d2733" stroke-width="1.2"/>'
  '<rect x="13" y="57" width="38" height="3.2" fill="#9a6f3a" stroke="#1d2733" stroke-width="1.1"/>'
  '<rect x="15" y="58" width="34" height="1.3" fill="#6b7480"/>'
  '<circle cx="18.4" cy="58.4" r="1.4" fill="#c9ced4" stroke="#14181c" stroke-width="0.7"/>'
  '<circle cx="45.6" cy="58.4" r="1.4" fill="#c9ced4" stroke="#14181c" stroke-width="0.7"/>'
  # 货斗前缘黄黑警示条（与仓库/军械库同一套黄）
  '<rect x="12" y="27" width="40" height="4.6" fill="#e8c14a" stroke="#1d2733" stroke-width="1.2"/>'
  '<path d="M14 31.6 l4 -4.6 h4 l-4 4.6 z M21.5 31.6 l4 -4.6 h4 l-4 4.6 z M29 31.6 l4 -4.6 h4 l-4 4.6 z M36.5 31.6 l4 -4.6 h4 l-4 4.6 z M44 31.6 l4 -4.6 h4 l-4 4.6 z" fill="#2f3a44"/>'
  # 货物：大木箱
  '<rect x="16" y="34" width="13" height="12" rx="1.5" fill="#d2a964" stroke="#6b4a26" stroke-width="1.2"/>'
  '<rect x="17" y="35" width="11" height="2" rx="1" fill="#e4c07c"/>'
  '<path d="M17 35 L28 45 M28 35 L17 45" stroke="#a37a3a" stroke-width="1.6" fill="none"/>'
  '<rect x="18.4" y="39.6" width="4" height="2.2" rx="0.6" fill="#e8c14a"/>'
  # 小木箱
  '<rect x="31" y="34" width="10" height="9" rx="1.5" fill="#c9a05e" stroke="#6b4a26" stroke-width="1.2"/>'
  '<rect x="32" y="35" width="8" height="1.8" rx="0.8" fill="#e4c07c"/>'
  '<rect x="35" y="34" width="1.6" height="9" fill="#8a6a34"/>'
  # 帆布卷（货物）
  '<rect x="31" y="46" width="17" height="10" rx="4.5" fill="#8a9464" stroke="#1d2733" stroke-width="1.3"/>'
  '<rect x="33" y="47.6" width="13" height="2" rx="1" fill="#a3ad7c"/>'
  '<rect x="36" y="46" width="2" height="10" fill="#4a4f36"/>'
  '<rect x="42" y="46" width="2" height="10" fill="#4a4f36"/>'
  # 蓝桶（油/水）
  '<circle cx="23.5" cy="52" r="5" fill="#4a7bc0" stroke="#1d2733" stroke-width="1.3"/>'
  '<circle cx="23.5" cy="52" r="3.2" fill="none" stroke="#2f5a94" stroke-width="1.5"/>'
  '<circle cx="23.5" cy="52" r="1.2" fill="#6d9bd8"/>'
  '<path d="M19.6 50.2 A4.6 4.6 0 0 1 22 48.2" stroke="#8fb6e0" stroke-width="1.4" fill="none"/>')

# 工程单位：正上方俯视的圆形橙色工装躯干 + 白色安全帽（橙带）+ 双手握持的大扳手，朝上。
w('builder-unit.svg', E,
  # 圆形躯干（俯视肩膀/躯干是一个圆）+ 深色勾边
  '<circle cx="32" cy="32" r="19.5" fill="#e08a2e" stroke="#1c2229" stroke-width="2.2"/>'
  # 顶部高光弧与右后侧阴影弧
  '<path d="M24.1 15.1 A18.6 18.6 0 0 1 39.9 15.1" fill="none" stroke="#f2a94f" stroke-width="2.2" stroke-linecap="round"/>'
  '<path d="M47.2 40.8 A17.5 17.5 0 0 1 36.5 48.9" fill="none" stroke="#c97522" stroke-width="3" stroke-linecap="round"/>'
  # 左右肩甲弧（墨线打底 + 橙甲 + 外侧黄色反光肩章）
  '<path d="M16 23.8 A18 18 0 0 0 16 40.2" fill="none" stroke="#1c2229" stroke-width="7.2" stroke-linecap="round"/>'
  '<path d="M48 23.8 A18 18 0 0 1 48 40.2" fill="none" stroke="#1c2229" stroke-width="7.2" stroke-linecap="round"/>'
  '<path d="M16 23.8 A18 18 0 0 0 16 40.2" fill="none" stroke="#ee9a3f" stroke-width="4.6" stroke-linecap="round"/>'
  '<path d="M48 23.8 A18 18 0 0 1 48 40.2" fill="none" stroke="#ee9a3f" stroke-width="4.6" stroke-linecap="round"/>'
  '<path d="M15.1 27.5 A17.5 17.5 0 0 0 15.1 36.5" fill="none" stroke="#f7d76d" stroke-width="3.6" stroke-linecap="round"/>'
  '<path d="M48.9 27.5 A17.5 17.5 0 0 1 48.9 36.5" fill="none" stroke="#f7d76d" stroke-width="3.6" stroke-linecap="round"/>'
  # 背部工具包（棕）+ 反光条 + 钢扣
  '<rect x="25" y="44.3" width="14" height="6.5" rx="2.2" fill="#5a4530" stroke="#1c2229" stroke-width="1.5"/>'
  '<rect x="27" y="45.8" width="10" height="1.8" rx="0.9" fill="#f7d76d"/>'
  '<rect x="30.4" y="48" width="3.2" height="2.2" rx="0.8" fill="#c9ced4" stroke="#1c2229" stroke-width="0.6"/>'
  # 白色安全帽圆（盔檐/盔顶/橙色前带/中心脊线 = 朝上）
  '<circle cx="32" cy="29" r="12.6" fill="#cfc9bb" stroke="#1c2229" stroke-width="2.2"/>'
  '<circle cx="32" cy="28.3" r="9.8" fill="#f2efe7"/>'
  '<path d="M25.6 25.6 A7.8 7.8 0 0 1 31.4 20.9" fill="none" stroke="#fbf9f3" stroke-width="2.2" stroke-linecap="round"/>'
  '<path d="M24.6 23.4 Q32 17.2 39.4 23.4" fill="none" stroke="#e08a2e" stroke-width="3" stroke-linecap="round"/>'
  '<rect x="30.5" y="19" width="3" height="18.4" rx="1.5" fill="#fbf9f3"/>'
  # 大开口扳手（黄握把）在右前方、略向内倾、朝正前方伸出圆外
  '<g transform="translate(46,22) rotate(-10)" stroke="#1c2229" stroke-width="1.3">'
  '<rect x="-2.2" y="-12" width="4.4" height="14.5" rx="2" fill="#c9ced4"/>'
  '<path d="M-4.8 -16.2 H-1.6 V-12.8 H1.6 V-16.2 H4.8 V-8.6 H-4.8 Z" fill="#d5dae0"/>'
  '<rect x="-2.2" y="-5.4" width="4.4" height="3.8" fill="#e8c14a"/>'
  '<path d="M-0.9 -11.4 V-8.8" stroke="#8a949e" stroke-width="1"/>'
  '</g>'
  # 两只小圆手都在右前方握工具：左手托扳手前段、右手握住握把
  '<circle cx="44.5" cy="13.6" r="3.1" fill="#6b4f32" stroke="#1c2229" stroke-width="1.6"/>'
  '<circle cx="43.5" cy="12.6" r="1.1" fill="#8a6a3c"/>'
  '<circle cx="46" cy="22.6" r="3.5" fill="#6b4f32" stroke="#1c2229" stroke-width="1.6"/>'
  '<circle cx="45" cy="21.5" r="1.2" fill="#8a6a3c"/>')


# 士兵：正上方俯视的圆形军绿躯干 + 深绿头盔（盔带/迷彩/前挂座）+ 前伸步枪，朝上。
w('soldier.svg', E,
  # 圆形躯干（俯视肩膀/躯干是一个圆）+ 深色勾边
  '<circle cx="32" cy="32" r="19.5" fill="#4a5d3a" stroke="#1c2229" stroke-width="2.2"/>'
  # 顶部高光弧与右后侧阴影弧
  '<path d="M24.1 15.1 A18.6 18.6 0 0 1 39.9 15.1" fill="none" stroke="#63784a" stroke-width="2.2" stroke-linecap="round"/>'
  '<path d="M47.2 40.8 A17.5 17.5 0 0 1 36.5 48.9" fill="none" stroke="#34452a" stroke-width="3" stroke-linecap="round"/>'
  # 左右肩甲弧（墨线打底 + 军绿 + 外侧浅绿肩章）
  '<path d="M16 23.8 A18 18 0 0 0 16 40.2" fill="none" stroke="#1c2229" stroke-width="7.2" stroke-linecap="round"/>'
  '<path d="M48 23.8 A18 18 0 0 1 48 40.2" fill="none" stroke="#1c2229" stroke-width="7.2" stroke-linecap="round"/>'
  '<path d="M16 23.8 A18 18 0 0 0 16 40.2" fill="none" stroke="#5a6b45" stroke-width="4.6" stroke-linecap="round"/>'
  '<path d="M48 23.8 A18 18 0 0 1 48 40.2" fill="none" stroke="#5a6b45" stroke-width="4.6" stroke-linecap="round"/>'
  '<path d="M15.1 27.5 A17.5 17.5 0 0 0 15.1 36.5" fill="none" stroke="#74855c" stroke-width="3.6" stroke-linecap="round"/>'
  '<path d="M48.9 27.5 A17.5 17.5 0 0 1 48.9 36.5" fill="none" stroke="#74855c" stroke-width="3.6" stroke-linecap="round"/>'
  # 背部弹药包 + 两个小包 + 军阶黄条
  '<rect x="25" y="44.3" width="14" height="6.5" rx="2.2" fill="#34452a" stroke="#1c2229" stroke-width="1.5"/>'
  '<rect x="27.2" y="45.8" width="3.4" height="3" rx="1" fill="#566b42"/>'
  '<rect x="33.4" y="45.8" width="3.4" height="3" rx="1" fill="#566b42"/>'
  '<rect x="29.6" y="49.2" width="4.8" height="1.5" rx="0.75" fill="#e8c14a"/>'
  # 深绿头盔圆（盔檐/盔顶/前盔带/迷彩/前挂座 = 朝上）
  '<circle cx="32" cy="29" r="12.6" fill="#3f4f31" stroke="#1c2229" stroke-width="2.2"/>'
  '<circle cx="32" cy="28.3" r="9.8" fill="#566b45"/>'
  '<path d="M25.6 25.6 A7.8 7.8 0 0 1 31.4 20.9" fill="none" stroke="#7a8c5f" stroke-width="2.2" stroke-linecap="round"/>'
  '<ellipse cx="36.6" cy="25.8" rx="2.8" ry="1.8" fill="#4a5d3a"/>'
  '<ellipse cx="27.4" cy="31.8" rx="2.6" ry="1.7" fill="#4a5d3a"/>'
  '<ellipse cx="35" cy="33.6" rx="2.2" ry="1.4" fill="#4a5d3a"/>'
  '<path d="M24.4 23.6 Q32 17.4 39.6 23.6" fill="none" stroke="#2f3a26" stroke-width="2.6" stroke-linecap="round"/>'
  '<rect x="30.8" y="19.4" width="2.4" height="17.6" rx="1.2" fill="#3f4f31"/>'
  '<rect x="30" y="17.2" width="4" height="3.2" rx="1.2" fill="#2f3527" stroke="#1c2229" stroke-width="1"/>'
  '<rect x="30.8" y="17.8" width="2.4" height="1.4" rx="0.7" fill="#6b7a55"/>'
  # 步枪：制退器朝正前方 → 枪管 → 木护木 → 机匣 → 弹匣/木枪托（位于右前方、伸出圆外）
  '<rect x="40.2" y="5.2" width="7.6" height="4.8" rx="1.2" fill="#26292c" stroke="#14181c" stroke-width="1.2"/>'
  '<rect x="41.3" y="5.9" width="5.4" height="1.2" rx="0.6" fill="#4a5058"/>'
  '<rect x="41.9" y="7.6" width="1.5" height="2.2" fill="#0f1114"/>'
  '<rect x="44.7" y="7.6" width="1.5" height="2.2" fill="#0f1114"/>'
  '<rect x="42.2" y="9.5" width="3.6" height="11" fill="#33373c" stroke="#14181c" stroke-width="1.2"/>'
  '<rect x="42.8" y="10.2" width="1.1" height="9.6" fill="#5a6068"/>'
  '<rect x="40.4" y="15" width="7.2" height="11" rx="2.2" fill="#5a4632" stroke="#1c2229" stroke-width="1.3"/>'
  '<rect x="41.5" y="16" width="1.8" height="9" rx="0.9" fill="#7a5f42"/>'
  '<rect x="44.6" y="15.5" width="1.8" height="10" fill="#3a2f22"/>'
  '<rect x="40.6" y="25" width="7.6" height="7" rx="1.5" fill="#33373c" stroke="#14181c" stroke-width="1.3"/>'
  '<rect x="42.6" y="26.5" width="3.6" height="2.2" rx="0.8" fill="#5a6068"/>'
  '<rect x="41" y="31.4" width="3.8" height="5.8" rx="1" fill="#26292c" stroke="#14181c" stroke-width="1.1"/>'
  '<polygon points="43,31.8 48,31.8 49.2,38 45.6,40.6 41.8,38.6 42,34" fill="#6b4f32" stroke="#1c2229" stroke-width="1.3"/>'
  '<path d="M44.4 33.4 L46.6 39.4" stroke="#8a6a46" stroke-width="1.4" fill="none"/>'
  '<polygon points="45.6,40.6 49.2,38 50.2,39.8 46.6,42.4" fill="#2f2a24" stroke="#14181c" stroke-width="1"/>'
  # 两只小手圆点：左手托护木、右手握机匣（都在右前方握枪）
  '<circle cx="42.6" cy="19.8" r="3.8" fill="#2f3a2a" stroke="#1c2229" stroke-width="1.6"/>'
  '<circle cx="41.7" cy="18.9" r="1.2" fill="#4a5d3a"/>'
  '<circle cx="46" cy="28.4" r="4" fill="#2f3a2a" stroke="#1c2229" stroke-width="1.6"/>'
  '<circle cx="45" cy="27.4" r="1.3" fill="#4a5d3a"/>')


# 坦克车体层：履带+翼子板+车体+炮塔座圈+发动机格栅，不含炮塔，车头朝上。
w('tank-hull.svg', E,
  # 左右履带
  '<rect x="4" y="5" width="10" height="54" rx="4.5" fill="#2c312a" stroke="#161a16" stroke-width="1.6"/>'
  '<rect x="50" y="5" width="10" height="54" rx="4.5" fill="#2c312a" stroke="#161a16" stroke-width="1.6"/>'
  # 履带板
  '<g fill="#454c3f">'
  '<rect x="5.4" y="8.5" width="7.2" height="3.4" rx="1"/><rect x="5.4" y="15.5" width="7.2" height="3.4" rx="1"/>'
  '<rect x="5.4" y="22.5" width="7.2" height="3.4" rx="1"/><rect x="5.4" y="29.5" width="7.2" height="3.4" rx="1"/>'
  '<rect x="5.4" y="36.5" width="7.2" height="3.4" rx="1"/><rect x="5.4" y="43.5" width="7.2" height="3.4" rx="1"/>'
  '<rect x="5.4" y="50.5" width="7.2" height="3.4" rx="1"/>'
  '<rect x="51.4" y="8.5" width="7.2" height="3.4" rx="1"/><rect x="51.4" y="15.5" width="7.2" height="3.4" rx="1"/>'
  '<rect x="51.4" y="22.5" width="7.2" height="3.4" rx="1"/><rect x="51.4" y="29.5" width="7.2" height="3.4" rx="1"/>'
  '<rect x="51.4" y="36.5" width="7.2" height="3.4" rx="1"/><rect x="51.4" y="43.5" width="7.2" height="3.4" rx="1"/>'
  '<rect x="51.4" y="50.5" width="7.2" height="3.4" rx="1"/>'
  '</g>'
  # 翼子板
  '<rect x="13" y="8" width="7" height="49" rx="2.5" fill="#7d8c5a" stroke="#1c2229" stroke-width="1.4"/>'
  '<rect x="44" y="8" width="7" height="49" rx="2.5" fill="#7d8c5a" stroke="#1c2229" stroke-width="1.4"/>'
  '<g fill="#56643e">'
  '<circle cx="15.4" cy="14" r="1.1"/><circle cx="15.4" cy="22" r="1.1"/><circle cx="15.4" cy="30" r="1.1"/>'
  '<circle cx="15.4" cy="38" r="1.1"/><circle cx="15.4" cy="46" r="1.1"/>'
  '<circle cx="48.6" cy="14" r="1.1"/><circle cx="48.6" cy="22" r="1.1"/><circle cx="48.6" cy="30" r="1.1"/>'
  '<circle cx="48.6" cy="38" r="1.1"/><circle cx="48.6" cy="46" r="1.1"/>'
  '</g>'
  # 车体（前窄后宽，车头略收短，让炮管明显伸出车体前缘）
  '<polygon points="22,6 42,6 46,13 46,60 18,60 18,13" fill="#6b7a4a" stroke="#1c2229" stroke-width="1.6"/>'
  # 前首上装甲
  '<polygon points="22,6 42,6 45,11.5 19,11.5" fill="#7d8c5a"/>'
  '<path d="M23.5 7.6 H40.5" stroke="#9aa878" stroke-width="1.4" stroke-linecap="round"/>'
  '<path d="M19 11.5 H45" stroke="#4d5836" stroke-width="1.2"/>'
  # 车灯与拖钩
  '<circle cx="23.4" cy="9.6" r="1.7" fill="#f7e9a8" stroke="#3a4229" stroke-width="1"/>'
  '<circle cx="40.6" cy="9.6" r="1.7" fill="#f7e9a8" stroke="#3a4229" stroke-width="1"/>'
  '<rect x="20.6" y="12" width="3" height="2.2" rx="0.8" fill="#3f4a2f"/>'
  '<rect x="40.4" y="12" width="3" height="2.2" rx="0.8" fill="#3f4a2f"/>'
  # 中部甲板与后部动力舱
  '<rect x="20" y="13.5" width="24" height="30" rx="2" fill="#73824f"/>'
  '<rect x="19.5" y="44" width="25" height="14.5" rx="2" fill="#5d6b40"/>'
  # 发动机格栅
  '<rect x="23" y="47" width="18" height="8" rx="1.5" fill="#3a4229" stroke="#1c2229" stroke-width="1.2"/>'
  '<g fill="#6b7a4a">'
  '<rect x="24.2" y="48.3" width="15.6" height="1.2"/><rect x="24.2" y="50.1" width="15.6" height="1.2"/>'
  '<rect x="24.2" y="51.9" width="15.6" height="1.2"/><rect x="24.2" y="53.7" width="15.6" height="1.2"/>'
  '</g>'
  # 炮塔座圈（炮塔层盖在上面，仅露一圈）
  '<circle cx="32" cy="32" r="16.2" fill="#56643e" stroke="#1c2229" stroke-width="1.5"/>'
  '<circle cx="32" cy="32" r="14.2" fill="#4a5535"/>'
  '<g fill="#7d8c5a"><circle cx="32" cy="16.6" r="1.1"/><circle cx="32" cy="47.4" r="1.1"/><circle cx="16.6" cy="32" r="1.1"/><circle cx="47.4" cy="32" r="1.1"/></g>'
  # 左翼子板：黄黑警戒牌；右翼子板：双黄条
  '<rect x="14" y="13" width="4.2" height="7" rx="1" fill="#e8c14a" stroke="#1c2229" stroke-width="0.9"/>'
  '<rect x="14.2" y="14.2" width="3.8" height="1.8" fill="#3a4229"/>'
  '<rect x="14.2" y="17" width="3.8" height="1.8" fill="#3a4229"/>'
  '<rect x="46.4" y="14" width="4" height="1.8" rx="0.6" fill="#e8c14a"/>'
  '<rect x="46.4" y="17.2" width="4" height="1.8" rx="0.6" fill="#e8c14a"/>'
  # 左翼子板后部油桶、右翼子板后部帆布卷
  '<rect x="14.2" y="40" width="4.6" height="8.4" rx="1.6" fill="#4a5535" stroke="#1c2229" stroke-width="1"/>'
  '<rect x="15.6" y="38.6" width="1.8" height="2" rx="0.6" fill="#33372f"/>'
  '<rect x="14.7" y="41.2" width="1.2" height="5.6" rx="0.6" fill="#6b7a4a"/>'
  '<rect x="46.2" y="40" width="4.6" height="11" rx="2.3" fill="#8a9464" stroke="#1c2229" stroke-width="1"/>'
  '<rect x="46.2" y="43" width="4.6" height="1.4" fill="#4a4f36"/>'
  '<rect x="46.2" y="47" width="4.6" height="1.4" fill="#4a4f36"/>'
  '<rect x="47" y="41.2" width="1.2" height="8.4" rx="0.6" fill="#a3ad7c"/>'
  # 尾部排气与尾板
  '<rect x="19.6" y="55" width="2.8" height="4.6" rx="1" fill="#33372f" stroke="#1c2229" stroke-width="0.9"/>'
  '<rect x="41.6" y="55" width="2.8" height="4.6" rx="1" fill="#33372f" stroke="#1c2229" stroke-width="0.9"/>'
  '<rect x="20" y="58.4" width="24" height="1.8" fill="#3f4a2f"/>')

# 坦克炮塔层：透明底，绕 (32,32) 旋转；炮管朝上，军绿 dome+舱盖+观瞄口+后部储物箱+天线。
w('tank-turret.svg', E,
  # 炮管（加长，合成时明显伸出车体前缘；整层最大半径 < 32，任意角度不裁切）
  '<rect x="28" y="6" width="8" height="21" fill="#4d5836" stroke="#1c2229" stroke-width="1.5"/>'
  '<rect x="29.4" y="7" width="2.4" height="19" fill="#6b7a4a"/>'
  '<rect x="34.2" y="7" width="1.4" height="19" fill="#3a4229"/>'
  # 炮口制退器（朝上）
  '<rect x="25" y="2" width="14" height="9.5" rx="2" fill="#3f4a2f" stroke="#1c2229" stroke-width="1.5"/>'
  '<rect x="26.6" y="3.1" width="10.8" height="2" rx="1" fill="#56643e"/>'
  '<rect x="27.4" y="5.6" width="2.2" height="4" rx="0.8" fill="#1c201a"/>'
  '<rect x="30.9" y="5.6" width="2.2" height="4" rx="0.8" fill="#1c201a"/>'
  '<rect x="34.4" y="5.6" width="2.2" height="4" rx="0.8" fill="#1c201a"/>'
  '<ellipse cx="32" cy="2.4" rx="3.6" ry="1.5" fill="#141812"/>'
  # 后部储物箱（配重）
  '<rect x="26" y="44" width="12" height="6" rx="2" fill="#4d5836" stroke="#1c2229" stroke-width="1.3"/>'
  '<rect x="28.4" y="44.6" width="1.4" height="4.8" fill="#3a4229"/>'
  '<rect x="34.2" y="44.6" width="1.4" height="4.8" fill="#3a4229"/>'
  '<rect x="29.6" y="46.3" width="4.8" height="1.6" rx="0.8" fill="#e8c14a"/>'
  # 炮塔 dome（中心即旋转中心 32,32）
  '<circle cx="32" cy="32" r="15" fill="#6b7a4a" stroke="#1c2229" stroke-width="1.7"/>'
  '<circle cx="30.6" cy="30.4" r="11.8" fill="#7d8c5a"/>'
  '<path d="M21.6 26.5 A12 12 0 0 1 31.5 19.2" stroke="#9aa878" stroke-width="2" stroke-linecap="round" fill="none"/>'
  '<path d="M42.6 39.5 A12 12 0 0 1 34 45.8" stroke="#56643e" stroke-width="2" stroke-linecap="round" fill="none"/>'
  # 炮座防盾
  '<rect x="23" y="22" width="18" height="9.5" rx="3" fill="#5d6b40" stroke="#1c2229" stroke-width="1.5"/>'
  '<rect x="25" y="23.4" width="14" height="2" rx="1" fill="#7d8c5a"/>'
  '<circle cx="25.6" cy="29.2" r="1.2" fill="#3a4229"/>'
  '<circle cx="38.4" cy="29.2" r="1.2" fill="#3a4229"/>'
  # 舱盖
  '<circle cx="35.2" cy="32.6" r="5.6" fill="#56643e" stroke="#1c2229" stroke-width="1.4"/>'
  '<circle cx="35.2" cy="32.6" r="3.5" fill="#6b7a4a"/>'
  '<circle cx="34.2" cy="31.6" r="1.3" fill="#9aa878"/>'
  '<rect x="34" y="31.2" width="5" height="1.8" rx="0.9" fill="#3a4229" transform="rotate(20 36.5 32.1)"/>'
  # 观瞄口
  '<rect x="21.8" y="34.2" width="4.2" height="2.4" rx="1.2" fill="#2f332c"/>'
  '<rect x="41" y="34.2" width="4.2" height="2.4" rx="1.2" fill="#2f332c"/>'
  # 天线
  '<path d="M43 40 L46 36" stroke="#1c2229" stroke-width="2.6" stroke-linecap="round"/>'
  '<path d="M43 40 L46 36" stroke="#3f4a2f" stroke-width="1.2" stroke-linecap="round"/>'
  '<circle cx="46.4" cy="35.4" r="1.8" fill="#2f332c"/>')

# ============================================================================
# 敌对单位（undead）：同样正上方俯视、朝上（-y）、透明底，沿用深色墨线勾边。
# 俯视语言与 player/builder-unit/soldier 一致：只画头顶、肩背、前伸的肢体与俯视可见的
# 角/肩刺/背脊/尾，不画正面五官与嘴；仅用极小红色眼芒（≤1.5pt）和朝向暗示前向。
# 僵尸＝佝偻灰绿圆身 + 圆头顶（乱发/烂斑）+ 前伸骨爪 + 破布/缝合伤口；
# 恶魔＝深红宽厚圆身 + 暗红肩甲/肩刺 + 圆头顶（苍白弯角 + 熔岩裂纹）+ 巨拳 + 背部炉火纹；
# 地狱犬＝暗紫四足：朝上的头/长吻 + 宽肩长身 + 四条外张的腿与骨爪 + 脊刺 + 火焰尾尖。
# ============================================================================

# 夜间僵尸：正上方俯视的佝偻灰绿圆身 + 圆头顶（乱发/烂斑/前缘红眼微光）+ 前伸骨爪 + 背部破布与缝合伤口，朝上。
w('zombie.svg', E,
  # 佝偻的圆肩/躯干（肩比头宽、重心后移、左右略不对称）+ 深色勾边
  '<ellipse cx="32" cy="36" rx="19.5" ry="17" fill="#5a6a4e" stroke="#1c2229" stroke-width="2.2"/>'
  # 双肩圆包（前倾肩头、略不对称，更佝偻；略亮）
  '<circle cx="15.4" cy="28.8" r="8" fill="#63745a" stroke="#1c2229" stroke-width="2.2"/>'
  '<circle cx="48.8" cy="29.8" r="7.4" fill="#63745a" stroke="#1c2229" stroke-width="2.2"/>'
  # 躯干高光弧（左前）与右后侧阴影弧
  '<path d="M20.6 23.6 A16.5 16.5 0 0 1 35.6 19.4" fill="none" stroke="#7d8d6c" stroke-width="2.2" stroke-linecap="round"/>'
  '<path d="M49.2 41.6 A17 17 0 0 1 39.2 50.6" fill="none" stroke="#3f4a36" stroke-width="3" stroke-linecap="round"/>'
  # 肩头高光
  '<path d="M11.2 26.6 A7 7 0 0 1 15.8 22.2" fill="none" stroke="#869873" stroke-width="1.8" stroke-linecap="round"/>'
  '<path d="M44.8 23.8 A6.4 6.4 0 0 1 48.8 27.6" fill="none" stroke="#869873" stroke-width="1.8" stroke-linecap="round"/>'
  # 背部破布：撕裂的暗色布带，下摆参差
  '<path d="M20.4 42.4 Q32 39.6 43.6 42.4 L45.4 47.2 L42.4 46.6 L43.8 52.6 L39.8 47.8 L38.0 54.2 L34.6 48.8 L32.0 55.4 L29.4 48.8 L26.0 54.2 L24.2 47.8 L20.2 52.6 L21.6 46.6 L18.6 47.2 Z" fill="#3b4533" stroke="#1c2229" stroke-width="1.4" stroke-linejoin="round"/>'
  # 破布补丁与线头（不规则的旧布补丁，露出一点灰绿烂皮）
  '<polygon points="27.2,44.4 32.8,43.6 35.4,45.2 34.2,47.6 29.0,47.8 26.8,46.2" fill="#58634a" stroke="#1c2229" stroke-width="0.9" stroke-linejoin="round"/>'
  '<path d="M29.4 44.4 V47.4 M32.6 44.0 V47.4" stroke="#8a9474" stroke-width="0.9" fill="none"/>'
  '<path d="M24.4 49.6 L26.2 51.2 M27.4 50.8 L29.2 52.4 M36.8 50.2 L38.6 51.8" stroke="#8a9474" stroke-width="1" fill="none" stroke-linecap="round"/>'
  # 背部腐斑与一道缝合伤口
  '<ellipse cx="23.2" cy="40.2" rx="2.8" ry="2" fill="#48553e"/>'
  '<circle cx="22.4" cy="39.4" r="0.9" fill="#8a9672"/>'
  '<path d="M37.4 35.2 Q40.2 36.6 42.6 35.6" fill="none" stroke="#6e2a26" stroke-width="2.4" stroke-linecap="round"/>'
  '<path d="M38.6 34.0 L38.0 36.4 M40.4 34.6 L39.8 37.0 M42.2 34.8 L41.8 36.8" stroke="#d9cdb2" stroke-width="1" fill="none" stroke-linecap="round"/>'
  # 圆头顶（前探、压在肩前；只画头顶，不画正脸）+ 深色勾边
  '<circle cx="32" cy="23.6" r="11.4" fill="#7a8a66" stroke="#1c2229" stroke-width="2.2"/>'
  # 头顶高光（左前）
  '<path d="M24.0 20.4 A9.2 9.2 0 0 1 31.2 15.0" fill="none" stroke="#9aa883" stroke-width="2.2" stroke-linecap="round"/>'
  # 后脑乱发：盖住头顶后半的深绿发盖，前缘参差
  '<path d="M21.8 26.8 Q22.6 33.4 32 34.8 Q41.4 33.4 42.2 26.8 Q39.4 30.4 36.4 30.2 Q34.4 32.6 32.0 32.4 Q29.6 32.6 27.6 30.2 Q24.6 30.4 21.8 26.8 Z" fill="#3f4a36" stroke="#1c2229" stroke-width="1.4" stroke-linejoin="round"/>'
  '<ellipse cx="26.2" cy="31.0" rx="3.0" ry="1.7" fill="#4a563e"/>'
  '<ellipse cx="32.2" cy="33.2" rx="3.4" ry="1.7" fill="#4a563e"/>'
  '<ellipse cx="38.2" cy="31.2" rx="2.8" ry="1.6" fill="#4a563e"/>'
  '<ellipse cx="23.8" cy="23.6" rx="2.4" ry="3.2" fill="#4a563e" transform="rotate(-18 23.8 23.6)"/>'
  '<ellipse cx="40.4" cy="24.8" rx="2.2" ry="2.9" fill="#4a563e" transform="rotate(18 40.4 24.8)"/>'
  '<path d="M23.0 21.6 q2.2 -1.8 4.6 -1.4 M41.0 22.6 q-1.8 -1.8 -4.0 -2.2" stroke="#3a4532" stroke-width="1.6" fill="none" stroke-linecap="round"/>'
  '<path d="M24.4 32.6 q0.8 2.2 2.6 3.2 M32.0 34.6 q1.2 1.4 2.8 1.8 M39.8 32.4 q-0.8 2.2 -2.6 3.2" stroke="#3a4532" stroke-width="1.7" fill="none" stroke-linecap="round"/>'
  # 头顶烂斑（秃斑 + 苍白腐肉 + 几根稀疏发丝）
  '<ellipse cx="37.0" cy="20.0" rx="3.2" ry="2.2" fill="#58694f"/>'
  '<ellipse cx="36.4" cy="19.4" rx="1.5" ry="1.0" fill="#98a67f"/>'
  '<path d="M33.8 22.2 q1.6 -1.0 3.4 -0.4" stroke="#3a4532" stroke-width="1" fill="none" stroke-linecap="round"/>'
  '<path d="M38.6 22.2 l0.8 2.4" stroke="#7a2a24" stroke-width="1.4" fill="none" stroke-linecap="round"/>'
  # 前缘两点极小红色眼芒（≤1.5pt，只暗示朝向不是脸）
  '<circle cx="28.6" cy="15.0" r="1.9" fill="#3f4a36" opacity="0.35"/>'
  '<circle cx="35.4" cy="15.0" r="1.9" fill="#3f4a36" opacity="0.35"/>'
  '<circle cx="28.6" cy="15.0" r="1.15" fill="#ff3b2f"/>'
  '<circle cx="35.4" cy="15.0" r="0.95" fill="#ff3b2f"/>'
  '<circle cx="28.2" cy="14.6" r="0.4" fill="#ffd9b8"/>'
  '<circle cx="35.1" cy="14.6" r="0.35" fill="#ffd9b8"/>'
  # 双臂从肩头朝前（上）伸出（左高右低，佝偻拖步）+ 墨线
  '<path d="M18.2 26.6 L14.8 16.4" fill="none" stroke="#1c2229" stroke-width="8.2" stroke-linecap="round"/>'
  '<path d="M45.8 27.0 L48.8 18.4" fill="none" stroke="#1c2229" stroke-width="8.2" stroke-linecap="round"/>'
  '<path d="M18.2 26.6 L14.8 16.4" fill="none" stroke="#63745a" stroke-width="5" stroke-linecap="round"/>'
  '<path d="M45.8 27.0 L48.8 18.4" fill="none" stroke="#63745a" stroke-width="5" stroke-linecap="round"/>'
  '<path d="M17.2 24.4 L15.4 18.0" fill="none" stroke="#869873" stroke-width="1.4" stroke-linecap="round"/>'
  '<path d="M46.8 25.0 L48.4 19.6" fill="none" stroke="#869873" stroke-width="1.4" stroke-linecap="round"/>'
  # 三根苍白骨爪朝前/朝上（先画爪、再叠手背，爪根被手背压住）
  '<g fill="#e2dac0" stroke="#1c2229" stroke-width="1.1" stroke-linejoin="round">'
  '<polygon points="12.0,15.8 13.8,13.0 11.8,10.0"/>'
  '<polygon points="14.0,14.0 15.6,8.8 16.8,13.6"/>'
  '<polygon points="16.8,13.6 19.0,9.8 18.6,15.8"/>'
  '<polygon points="52.2,17.4 50.4,14.6 52.8,11.6"/>'
  '<polygon points="50.4,16.0 48.8,10.8 47.4,15.6"/>'
  '<polygon points="47.6,15.6 45.4,11.8 45.8,17.8"/>'
  '</g>'
  # 爪手（灰绿手背 + 高光）
  '<circle cx="14.8" cy="15.2" r="4.5" fill="#7a8a66" stroke="#1c2229" stroke-width="1.8"/>'
  '<circle cx="49.2" cy="16.8" r="4.5" fill="#7a8a66" stroke="#1c2229" stroke-width="1.8"/>'
  '<path d="M12.4 13.2 A3.6 3.6 0 0 1 15.2 11.4" fill="none" stroke="#9aa883" stroke-width="1.4" stroke-linecap="round"/>'
  '<path d="M46.8 14.8 A3.6 3.6 0 0 1 49.6 13.0" fill="none" stroke="#9aa883" stroke-width="1.4" stroke-linecap="round"/>')

# 恶魔：正上方俯视的深红重型圆身 + 宽厚暗红肩甲/肩刺 + 圆头顶（苍白弯角 + 熔岩裂纹）+ 前握巨拳，朝上。
w('demon.svg', E,
  # 宽厚圆身（比人形更宽更重）+ 深色勾边
  '<ellipse cx="32" cy="36" rx="20.6" ry="18" fill="#8a2020" stroke="#1c2229" stroke-width="2.4"/>'
  # 左上高光弧 / 右下阴影弧
  '<path d="M20.4 23.4 A18.6 19 0 0 1 36.2 18.6" fill="none" stroke="#b02828" stroke-width="2.6" stroke-linecap="round"/>'
  '<path d="M50.4 42.2 A19 19 0 0 1 40.2 51.4" fill="none" stroke="#6a1818" stroke-width="3.2" stroke-linecap="round"/>'
  # 背部暗红甲片（带铆钉与炉火纹）
  '<path d="M21.6 45.4 Q32 41.8 42.4 45.4 L45.2 51.4 Q32 57.2 18.8 51.4 Z" fill="#6a1818" stroke="#1c2229" stroke-width="1.9" stroke-linejoin="round"/>'
  '<path d="M23.8 46.4 Q32 43.8 40.2 46.4" fill="none" stroke="#b02828" stroke-width="1.6" stroke-linecap="round"/>'
  '<circle cx="21.4" cy="49.6" r="1.4" fill="#d04040" stroke="#1c2229" stroke-width="0.7"/>'
  '<circle cx="42.6" cy="49.6" r="1.4" fill="#d04040" stroke="#1c2229" stroke-width="0.7"/>'
  '<circle cx="32" cy="54.0" r="1.4" fill="#d04040" stroke="#1c2229" stroke-width="0.7"/>'
  # 背部炉火纹（橙色外焰 + 黄色内焰 + 火星）
  '<path d="M32 45.8 Q36.2 49.4 33.4 52.2 L32.4 53.4 L31.4 52.2 Q28.6 49.4 32 45.8 Z" fill="#ff8a30" stroke="#5a1212" stroke-width="1.1" stroke-linejoin="round"/>'
  '<path d="M32 48.2 Q34.2 50.2 32.8 51.8 L32.4 52.6 L31.8 51.8 Q30.6 50.2 32 48.2 Z" fill="#ffd27a"/>'
  '<circle cx="27.6" cy="48.4" r="1.1" fill="#ff9a3d"/>'
  '<circle cx="36.8" cy="47.6" r="1" fill="#ff9a3d"/>'
  # 躯干两侧的熔岩裂纹（暗红沟槽 + 橙黄岩浆），俯视可见的“背纹”识别
  '<path d="M22.2 35.4 L25.4 37.6 L23.8 40.8 L27.0 43.0 M24.0 38.4 L26.6 39.2" fill="none" stroke="#5a1212" stroke-width="3" stroke-linecap="round"/>'
  '<path d="M22.2 35.4 L25.4 37.6 L23.8 40.8 L27.0 43.0 M24.0 38.4 L26.6 39.2" fill="none" stroke="#ff9a3d" stroke-width="1.4" stroke-linecap="round"/>'
  '<path d="M41.8 35.4 L38.6 37.6 L40.2 40.8 L37.0 43.0 M40.0 38.4 L37.4 39.2" fill="none" stroke="#5a1212" stroke-width="3" stroke-linecap="round"/>'
  '<path d="M41.8 35.4 L38.6 37.6 L40.2 40.8 L37.0 43.0 M40.0 38.4 L37.4 39.2" fill="none" stroke="#ff9a3d" stroke-width="1.4" stroke-linecap="round"/>'
  '<circle cx="25.0" cy="45.6" r="1" fill="#ffd27a"/>'
  '<circle cx="39.0" cy="45.6" r="0.9" fill="#ffd27a"/>'
  # 左右宽厚肩甲（暗红底 + 亮红甲面 + 熔金镶边）
  '<circle cx="13.8" cy="28.6" r="9.2" fill="#6a1818" stroke="#1c2229" stroke-width="2.4"/>'
  '<circle cx="50.2" cy="28.6" r="9.2" fill="#6a1818" stroke="#1c2229" stroke-width="2.4"/>'
  '<circle cx="13.2" cy="27.8" r="6.2" fill="#b02828"/>'
  '<circle cx="50.8" cy="27.8" r="6.2" fill="#b02828"/>'
  '<path d="M9.4 24.6 A5 5 0 0 1 13.2 22.4" fill="none" stroke="#d04040" stroke-width="1.8" stroke-linecap="round"/>'
  '<path d="M54.6 24.6 A5 5 0 0 1 50.8 22.4" fill="none" stroke="#d04040" stroke-width="1.8" stroke-linecap="round"/>'
  '<path d="M6.4 26.6 A8.8 8.8 0 0 1 12.2 20.0" fill="none" stroke="#ff9a3d" stroke-width="2" stroke-linecap="round"/>'
  '<path d="M57.6 26.6 A8.8 8.8 0 0 0 51.8 20.0" fill="none" stroke="#ff9a3d" stroke-width="2" stroke-linecap="round"/>'
  # 肩甲铆钉
  '<circle cx="11.2" cy="32.8" r="1.2" fill="#3a1212"/><circle cx="52.8" cy="32.8" r="1.2" fill="#3a1212"/>'
  # 肩刺（从肩甲后外侧向外支出，俯视可见的骨刺；避开前方巨拳）
  '<polygon points="8.0,33.6 11.6,35.4 5.8,37.4" fill="#e0cf9f" stroke="#1c2229" stroke-width="1.5" stroke-linejoin="round"/>'
  '<polygon points="56.0,33.6 52.4,35.4 58.2,37.4" fill="#e0cf9f" stroke="#1c2229" stroke-width="1.5" stroke-linejoin="round"/>'
  # 双臂与巨拳（在肩甲前方，朝上抬起）
  '<path d="M14.4 30.2 L10.8 24.6" fill="none" stroke="#1c2229" stroke-width="8.6" stroke-linecap="round"/>'
  '<path d="M49.6 30.2 L53.2 24.6" fill="none" stroke="#1c2229" stroke-width="8.6" stroke-linecap="round"/>'
  '<path d="M14.4 30.2 L10.8 24.6" fill="none" stroke="#8a2020" stroke-width="5.6" stroke-linecap="round"/>'
  '<path d="M49.6 30.2 L53.2 24.6" fill="none" stroke="#8a2020" stroke-width="5.6" stroke-linecap="round"/>'
  # 指节骨爪（先画小尖、再叠圆拳，爪根被拳面压住）
  '<g fill="#e0cf9f" stroke="#1c2229" stroke-width="1.1" stroke-linejoin="round">'
  '<polygon points="7.2,20.6 8.0,16.8 10.2,19.2"/>'
  '<polygon points="9.8,19.2 11.0,15.8 12.8,18.6"/>'
  '<polygon points="12.6,19.6 14.6,17.0 15.2,20.4"/>'
  '<polygon points="56.8,20.6 56.0,16.8 53.8,19.2"/>'
  '<polygon points="54.2,19.2 53.0,15.8 51.2,18.6"/>'
  '<polygon points="51.4,19.6 49.4,17.0 48.8,20.4"/>'
  '</g>'
  # 圆拳（暗红 + 亮红拳面 + 高光）
  '<circle cx="10.6" cy="23.4" r="5.6" fill="#6a1818" stroke="#1c2229" stroke-width="2.2"/>'
  '<circle cx="53.4" cy="23.4" r="5.6" fill="#6a1818" stroke="#1c2229" stroke-width="2.2"/>'
  '<circle cx="10.0" cy="22.8" r="3.6" fill="#b02828"/>'
  '<circle cx="54.0" cy="22.8" r="3.6" fill="#b02828"/>'
  '<path d="M7.8 21.4 A3 3 0 0 1 10.4 20.2" fill="none" stroke="#d04040" stroke-width="1.4" stroke-linecap="round"/>'
  '<path d="M56.2 21.4 A3 3 0 0 1 53.6 20.2" fill="none" stroke="#d04040" stroke-width="1.4" stroke-linecap="round"/>'
  # 双角（苍白弯角，从头顶两侧向上/前弯出，角尖在半径 30 内）
  '<path d="M25.2 18 C20.4 16.4 17.2 13.6 16.2 9.6 C15.9 8.2 16.2 6.8 17.2 6 C18 7.6 19 9.2 20.2 10.8 C22.6 13.6 25.4 14.8 28.2 15.2 Z" fill="#e0cf9f" stroke="#1c2229" stroke-width="1.8" stroke-linejoin="round"/>'
  '<path d="M38.8 18 C43.6 16.4 46.8 13.6 47.8 9.6 C48.1 8.2 47.8 6.8 46.8 6 C46 7.6 45 9.2 43.8 10.8 C41.4 13.6 38.6 14.8 35.8 15.2 Z" fill="#e0cf9f" stroke="#1c2229" stroke-width="1.8" stroke-linejoin="round"/>'
  # 角上纹路与高光
  '<path d="M20.4 10.4 Q22.4 12.8 24.6 15.6" fill="none" stroke="#b9a374" stroke-width="1.2" stroke-linecap="round"/>'
  '<path d="M43.6 10.4 Q41.6 12.8 39.4 15.6" fill="none" stroke="#b9a374" stroke-width="1.2" stroke-linecap="round"/>'
  '<path d="M18.4 9.0 Q17.6 7.8 17.9 6.8" fill="none" stroke="#f4e8c4" stroke-width="1.2" stroke-linecap="round"/>'
  '<path d="M45.6 9.0 Q46.4 7.8 46.1 6.8" fill="none" stroke="#f4e8c4" stroke-width="1.2" stroke-linecap="round"/>'
  # 圆头顶（略前压；只画头顶，不画正脸）+ 深色勾边 + 高光/阴影
  '<circle cx="32" cy="23.6" r="10.4" fill="#b02828" stroke="#1c2229" stroke-width="2.2"/>'
  '<path d="M24.8 19.6 A8.8 8.8 0 0 1 31.6 14.8" fill="none" stroke="#d04040" stroke-width="2.2" stroke-linecap="round"/>'
  '<path d="M41.8 29.6 A9.8 9.8 0 0 1 33.6 34.0" fill="none" stroke="#8a2020" stroke-width="2.6" stroke-linecap="round"/>'
  # 角根暗影（让双角从头顶两侧长出）
  '<path d="M24.0 19.8 Q26.0 17.4 28.2 16.4 M40.0 19.8 Q38.0 17.4 35.8 16.4" fill="none" stroke="#6a1818" stroke-width="2.4" stroke-linecap="round"/>'
  # 头顶熔岩裂纹（黄色岩浆 + 暗红沟槽 + 熔核，俯视识别）
  '<path d="M32 15.8 L32 20.2 L28.4 23.2 M32 20.2 L35.6 23.2 M32 20.2 L32 27.0" fill="none" stroke="#5a1212" stroke-width="3.6" stroke-linecap="round" stroke-linejoin="round"/>'
  '<path d="M32 15.8 L32 20.2 L28.4 23.2 M32 20.2 L35.6 23.2 M32 20.2 L32 27.0" fill="none" stroke="#ffb03a" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>'
  '<circle cx="32" cy="20.2" r="2.0" fill="#ffe08a"/>'
  '<circle cx="32" cy="20.2" r="0.9" fill="#fff6cf"/>'
  '<circle cx="29.8" cy="16.6" r="0.8" fill="#ffd27a"/>'
  '<circle cx="34.4" cy="16.8" r="0.7" fill="#ffd27a"/>')

# 地狱犬：正上方俯视的暗紫四足猎犬：细长犬身 + 朝上的小头/长吻 + 四条贴身短腿与骨爪 + 背脊骨板 + 火焰尾尖。
# 头在正上方、吻部朝上；四条短腿贴在肩/臀两侧（前爪朝前、后爪朝后）；尾巴从臀后拖出。
# 不画正面大脸，只在头前侧点两粒极小橙色眼芒。
w('hellhound.svg', E,
  # 尾巴（从臀后拖出、末端一簇火焰；火焰尾尖是识别点）
  '<path d="M32 53.2 Q32 58.4 36.2 59.8" fill="none" stroke="#1c1626" stroke-width="6.4" stroke-linecap="round"/>'
  '<path d="M32 53.2 Q32 58.4 36.2 59.8" fill="none" stroke="#4a3a5a" stroke-width="3.6" stroke-linecap="round"/>'
  '<path d="M37.8 57.8 Q38.4 54.6 41.2 53.8 Q40.4 55.6 42.0 56.2 Q43.6 56.8 43.4 58.4 Q42.8 60.0 40.6 60.6 Q38.4 61.0 37.4 59.8 Q36.8 58.8 37.8 57.8 Z" fill="#ff8a30" stroke="#1c1626" stroke-width="1.4" stroke-linejoin="round"/>'
  '<path d="M38.8 58.0 Q39.4 56.4 40.8 56.0 Q40.6 57.4 41.8 57.8 Q42.2 59.0 40.8 59.9 Q39.4 60.3 38.8 59.3 Q38.6 58.6 38.8 58.0 Z" fill="#ffd27a"/>'
  '<circle cx="40.0" cy="58.6" r="0.85" fill="#fff3c8"/>'
  # 四条短腿（先画腿、再让躯干压住腿根）：前腿在肩侧朝前下，后腿在臀侧朝后下，腿短而贴身
  '<path d="M24.6 30.0 L19.8 29.2" fill="none" stroke="#1c1626" stroke-width="7.6" stroke-linecap="round"/>'
  '<path d="M39.4 30.0 L44.2 29.2" fill="none" stroke="#1c1626" stroke-width="7.6" stroke-linecap="round"/>'
  '<path d="M24.0 46.0 L19.8 49.4" fill="none" stroke="#1c1626" stroke-width="7.6" stroke-linecap="round"/>'
  '<path d="M40.0 46.0 L44.2 49.4" fill="none" stroke="#1c1626" stroke-width="7.6" stroke-linecap="round"/>'
  '<path d="M24.6 30.0 L19.8 29.2" fill="none" stroke="#4a3a5a" stroke-width="4.8" stroke-linecap="round"/>'
  '<path d="M39.4 30.0 L44.2 29.2" fill="none" stroke="#4a3a5a" stroke-width="4.8" stroke-linecap="round"/>'
  '<path d="M24.0 46.0 L19.8 49.4" fill="none" stroke="#4a3a5a" stroke-width="4.8" stroke-linecap="round"/>'
  '<path d="M40.0 46.0 L44.2 49.4" fill="none" stroke="#4a3a5a" stroke-width="4.8" stroke-linecap="round"/>'
  # 腿上的亮面
  '<path d="M23.6 29.4 L20.4 29.0" fill="none" stroke="#6d5a86" stroke-width="1.4" stroke-linecap="round"/>'
  '<path d="M40.4 29.4 L43.6 29.0" fill="none" stroke="#6d5a86" stroke-width="1.4" stroke-linecap="round"/>'
  '<path d="M23.4 46.2 L20.4 48.8" fill="none" stroke="#6d5a86" stroke-width="1.4" stroke-linecap="round"/>'
  '<path d="M40.6 46.2 L43.6 48.8" fill="none" stroke="#6d5a86" stroke-width="1.4" stroke-linecap="round"/>'
  # 四只小骨爪（先画爪、再叠圆掌压住爪根；前爪朝前、后爪朝后）
  '<g transform="rotate(-30 18.2 28.8)"><g fill="#e2d4b4" stroke="#1c1626" stroke-width="1" stroke-linejoin="round">'
  '<polygon points="15.8,28.2 17.2,26.8 16.0,23.8"/>'
  '<polygon points="17.6,28.0 18.8,28.0 18.2,23.2"/>'
  '<polygon points="19.2,28.2 20.4,26.8 20.6,23.8"/>'
  '</g></g>'
  '<g transform="rotate(30 45.8 28.8)"><g fill="#e2d4b4" stroke="#1c1626" stroke-width="1" stroke-linejoin="round">'
  '<polygon points="43.4,28.2 44.8,26.8 43.6,23.8"/>'
  '<polygon points="45.2,28.0 46.4,28.0 45.8,23.2"/>'
  '<polygon points="46.8,28.2 48.0,26.8 48.2,23.8"/>'
  '</g></g>'
  '<g transform="rotate(-140 18.8 50.4)"><g fill="#e2d4b4" stroke="#1c1626" stroke-width="1" stroke-linejoin="round">'
  '<polygon points="16.4,49.8 17.8,48.4 16.6,45.4"/>'
  '<polygon points="18.2,49.6 19.4,49.6 18.8,44.8"/>'
  '<polygon points="19.8,49.8 21.0,48.4 21.2,45.4"/>'
  '</g></g>'
  '<g transform="rotate(140 45.2 50.4)"><g fill="#e2d4b4" stroke="#1c1626" stroke-width="1" stroke-linejoin="round">'
  '<polygon points="42.8,49.8 44.2,48.4 43.0,45.4"/>'
  '<polygon points="44.6,49.6 45.8,49.6 45.2,44.8"/>'
  '<polygon points="46.2,49.8 47.4,48.4 47.6,45.4"/>'
  '</g></g>'
  # 圆掌（压住爪根 + 高光）
  '<circle cx="18.2" cy="28.8" r="3.6" fill="#5a4870" stroke="#1c1626" stroke-width="1.9"/>'
  '<circle cx="45.8" cy="28.8" r="3.6" fill="#5a4870" stroke="#1c1626" stroke-width="1.9"/>'
  '<circle cx="18.8" cy="50.4" r="3.6" fill="#5a4870" stroke="#1c1626" stroke-width="1.9"/>'
  '<circle cx="45.2" cy="50.4" r="3.6" fill="#5a4870" stroke="#1c1626" stroke-width="1.9"/>'
  '<path d="M16.0 27.6 A2.8 2.8 0 0 1 18.2 26.2" fill="none" stroke="#7a6694" stroke-width="1.3" stroke-linecap="round"/>'
  '<path d="M48.0 27.6 A2.8 2.8 0 0 0 45.8 26.2" fill="none" stroke="#7a6694" stroke-width="1.3" stroke-linecap="round"/>'
  '<path d="M16.6 49.2 A2.8 2.8 0 0 1 18.8 47.8" fill="none" stroke="#7a6694" stroke-width="1.3" stroke-linecap="round"/>'
  '<path d="M47.4 49.2 A2.8 2.8 0 0 0 45.2 47.8" fill="none" stroke="#7a6694" stroke-width="1.3" stroke-linecap="round"/>'
  # 躯干：细长俯视犬身（宽肩、收腰、宽臀）+ 深色勾边
  '<path d="M32 19.6 C37.4 19.6 42.2 22.6 42.8 28.0 C43.2 32.2 40.6 34.0 40.6 37.6 C40.6 41.2 43.4 43.4 42.8 47.4 C42.0 53.0 38.2 56.2 32 56.2 C25.8 56.2 22.0 53.0 21.2 47.4 C20.6 43.4 23.4 41.2 23.4 37.6 C23.4 34.0 20.8 32.2 21.2 28.0 C21.8 22.6 26.6 19.6 32 19.6 Z" fill="#4a3a5a" stroke="#1c1626" stroke-width="2.4" stroke-linejoin="round"/>'
  # 背部高光/阴影弧
  '<path d="M23.4 25.6 A12.6 12.6 0 0 1 31.0 20.2" fill="none" stroke="#6d5a86" stroke-width="2.2" stroke-linecap="round"/>'
  '<path d="M42.4 46.8 A11 11 0 0 1 37.4 53.6" fill="none" stroke="#3a2a4a" stroke-width="2.8" stroke-linecap="round"/>'
  '<path d="M26.6 21.8 A12 12 0 0 1 23.2 27.4" fill="none" stroke="#5a4870" stroke-width="1.8" stroke-linecap="round"/>'
  # 背脊暗色骨板（三节沿脊柱排列，俯视可见的脊刺；亮面小菱形）
  '<g fill="#3a2a4a" stroke="#1c1626" stroke-width="1.3" stroke-linejoin="round">'
  '<polygon points="32,28.2 34.6,31.8 32,35.4 29.4,31.8"/>'
  '<polygon points="32,36.2 34.8,40.0 32,43.8 29.2,40.0"/>'
  '<polygon points="32,44.6 34.4,48.2 32,51.8 29.6,48.2"/>'
  '</g>'
  '<g fill="#5a4870">'
  '<polygon points="32,30.2 33.2,31.9 32,33.6 30.8,31.9"/>'
  '<polygon points="32,38.2 33.4,40.0 32,41.8 30.6,40.0"/>'
  '<polygon points="32,46.6 33.0,48.3 32,50.0 31.0,48.3"/>'
  '</g>'
  # 肩部余烬纹（橙色小火舌，呼应火焰尾与橙眼芒）
  '<path d="M22.8 33.8 Q21.4 31.6 22.8 29.6 Q22.8 31.6 24.2 32.4 Q24.6 31.0 25.6 30.2 Q25.4 33.2 24.0 34.8 Z" fill="#ff8a30" stroke="#1c1626" stroke-width="0.9" stroke-linejoin="round"/>'
  '<path d="M41.2 33.8 Q42.6 31.6 41.2 29.6 Q41.2 31.6 39.8 32.4 Q39.4 31.0 38.4 30.2 Q38.6 33.2 40.0 34.8 Z" fill="#ff8a30" stroke="#1c1626" stroke-width="0.9" stroke-linejoin="round"/>'
  # 颈后铆钉项圈（在头后、肩前，压住头与身的接缝）
  '<path d="M24.2 21.8 Q32 26.2 39.8 21.8" fill="none" stroke="#1c1626" stroke-width="5.4" stroke-linecap="round"/>'
  '<path d="M24.2 21.8 Q32 26.2 39.8 21.8" fill="none" stroke="#3a2a4a" stroke-width="3.2" stroke-linecap="round"/>'
  '<circle cx="27.4" cy="23.8" r="1.1" fill="#ffb03a" stroke="#1c1626" stroke-width="0.6"/>'
  '<circle cx="32" cy="25.4" r="1.2" fill="#ffb03a" stroke="#1c1626" stroke-width="0.6"/>'
  '<circle cx="36.6" cy="23.8" r="1.1" fill="#ffb03a" stroke="#1c1626" stroke-width="0.6"/>'
  # 尖耳（先画耳、再画头，耳根被头压住；略向后掠）
  '<path d="M27.8 11.8 L24.6 6.2 L29.8 9.0 Z" fill="#3a2a4a" stroke="#1c1626" stroke-width="1.8" stroke-linejoin="round"/>'
  '<path d="M36.2 11.8 L39.4 6.2 L34.2 9.0 Z" fill="#3a2a4a" stroke="#1c1626" stroke-width="1.8" stroke-linejoin="round"/>'
  '<path d="M27.4 10.8 L25.6 8.0 L28.2 9.2 Z" fill="#6d5a86"/>'
  '<path d="M36.6 10.8 L38.4 8.0 L35.8 9.2 Z" fill="#6d5a86"/>'
  # 小圆头顶（只画头顶，不画正脸）+ 高光/阴影
  '<circle cx="32" cy="13.8" r="5.6" fill="#5a4870" stroke="#1c1626" stroke-width="2.1"/>'
  '<path d="M27.8 12.0 A4.8 4.8 0 0 1 31.0 9.0" fill="none" stroke="#7a6694" stroke-width="1.6" stroke-linecap="round"/>'
  '<path d="M37.2 17.6 A4.8 4.8 0 0 1 33.4 19.2" fill="none" stroke="#4a3a5a" stroke-width="1.9" stroke-linecap="round"/>'
  # 长吻（朝上，明显的犬科吻部）+ 高光 + 鼻头（不画嘴/牙）
  '<ellipse cx="32" cy="8.6" rx="3.6" ry="5.4" fill="#5a4870" stroke="#1c1626" stroke-width="2"/>'
  '<path d="M29.8 7.0 A2.8 2.8 0 0 1 31.4 5.2" fill="none" stroke="#7a6694" stroke-width="1.3" stroke-linecap="round"/>'
  '<ellipse cx="32" cy="5.0" rx="1.7" ry="1.5" fill="#1c1626"/>'
  '<circle cx="31.4" cy="4.5" r="0.45" fill="#6d5a86"/>'
  # 头前侧两粒极小橙色眼芒（只暗示朝向，不是正面大眼）
  '<circle cx="27.6" cy="11.6" r="1.5" fill="#ff6a2a" opacity="0.28"/>'
  '<circle cx="36.4" cy="11.6" r="1.5" fill="#ff6a2a" opacity="0.28"/>'
  '<circle cx="27.6" cy="11.6" r="0.95" fill="#ffb03a"/>'
  '<circle cx="36.4" cy="11.6" r="0.95" fill="#ffb03a"/>'
  '<circle cx="27.3" cy="11.2" r="0.35" fill="#fff3c8"/>'
  '<circle cx="36.1" cy="11.2" r="0.35" fill="#fff3c8"/>')
# ============================================================================
# 旧建筑重绘：iron-mine / smelter / turret-post-base / turret-post-turret
# 全铺建筑保持满幅不透明底；turret-post-turret 透明底、绕 (32,32)。
# ============================================================================

# 铁矿（1×1）：矿洞岩体+木支架+矿车轨+矿车+矿石堆+挂灯，土褐色系。
w('iron-mine.svg', B,
  # 土褐地表与边框
  '<rect width="64" height="64" fill="#6a5a4a"/>'
  '<rect x="0" y="0" width="64" height="5" fill="#4e4136"/>'
  '<rect x="0" y="59" width="64" height="5" fill="#4e4136"/>'
  '<rect x="0" y="0" width="5" height="64" fill="#4e4136"/>'
  '<rect x="59" y="0" width="5" height="64" fill="#4e4136"/>'
  '<path d="M5 5 H59 V59 H5 Z" fill="none" stroke="#3e332b" stroke-width="1"/>'
  '<circle cx="3.4" cy="3.4" r="1.5" fill="#8a7a66"/><circle cx="60.6" cy="3.4" r="1.5" fill="#8a7a66"/>'
  '<circle cx="3.4" cy="60.6" r="1.5" fill="#8a7a66"/><circle cx="60.6" cy="60.6" r="1.5" fill="#8a7a66"/>'
  # 地面碎屑
  '<circle cx="10" cy="31" r="1.7" fill="#5e4f40"/><circle cx="57" cy="42" r="1.5" fill="#5e4f40"/>'
  '<circle cx="7" cy="44" r="1.3" fill="#5e4f40"/><circle cx="57" cy="34" r="1.8" fill="#5e4f40"/>'
  '<circle cx="11" cy="40" r="1.2" fill="#75634f"/><circle cx="59" cy="49" r="1.1" fill="#75634f"/>'
  # 矿洞岩体
  '<polygon points="8,48 8,28 13,15 23,7 41,7 51,15 56,28 56,48" fill="#5a4a3c" stroke="#3a2e26" stroke-width="1.4"/>'
  '<polygon points="13,15 23,7 26,14 17,23" fill="#6b5a48"/>'
  '<polygon points="51,15 41,7 38,14 47,23" fill="#63523f"/>'
  '<polygon points="23,7 41,7 36,13 28,13" fill="#75634f"/>'
  '<polygon points="8,48 9,38 17,43 20,48" fill="#4e4034"/>'
  '<polygon points="56,48 55,38 47,43 44,48" fill="#4e4034"/>'
  '<path d="M18 15 l3 4 M46 15 l-3 4 M13 26 l4 2 M51 26 l-4 2" stroke="#3a2e26" stroke-width="1.2" fill="none"/>'
  # 矿洞口（两层深度）
  '<path d="M20 44 V25 Q20 17 32 15 Q44 17 44 25 V44 Z" fill="#17120f"/>'
  '<path d="M24 44 V27 Q24 21 32 19.5 Q40 21 40 27 V44 Z" fill="#241c17"/>'
  '<path d="M27.5 44 V29 Q27.5 24.4 32 23 Q36.5 24.4 36.5 29 V44 Z" fill="#100d0b"/>'
  # 木支架：立柱+横梁+斜撑
  '<rect x="16" y="16" width="6" height="29" fill="#8a6a3c" stroke="#4a3820" stroke-width="1"/>'
  '<rect x="42" y="16" width="6" height="29" fill="#8a6a3c" stroke="#4a3820" stroke-width="1"/>'
  '<rect x="16.8" y="17" width="1.6" height="27" fill="#b08a52"/>'
  '<rect x="42.8" y="17" width="1.6" height="27" fill="#b08a52"/>'
  '<rect x="19.4" y="17" width="2" height="27" fill="#6e5330"/>'
  '<rect x="45.4" y="17" width="2" height="27" fill="#6e5330"/>'
  '<rect x="13" y="11" width="38" height="7" rx="1" fill="#a07a46" stroke="#4a3820" stroke-width="1"/>'
  '<rect x="14" y="11.5" width="36" height="1.8" fill="#c29a5c"/>'
  '<rect x="14" y="16" width="36" height="1.6" fill="#7a5a32"/>'
  '<circle cx="17" cy="14.5" r="1.6" fill="#4a3820"/><circle cx="47" cy="14.5" r="1.6" fill="#4a3820"/>'
  '<circle cx="17" cy="14.5" r="0.7" fill="#8a6a3c"/><circle cx="47" cy="14.5" r="0.7" fill="#8a6a3c"/>'
  '<path d="M22 20 L27 27" stroke="#4a3820" stroke-width="4" stroke-linecap="round"/>'
  '<path d="M22 20 L27 27" stroke="#8a6a3c" stroke-width="2.4" stroke-linecap="round"/>'
  '<path d="M42 20 L37 27" stroke="#4a3820" stroke-width="4" stroke-linecap="round"/>'
  '<path d="M42 20 L37 27" stroke="#8a6a3c" stroke-width="2.4" stroke-linecap="round"/>'
  # 挂在右柱的矿灯
  '<path d="M48 18 H53" stroke="#2a2e33" stroke-width="1.6" stroke-linecap="round"/>'
  '<rect x="50" y="18" width="4.4" height="5.6" rx="1.2" fill="#3f322a" stroke="#1c2229" stroke-width="0.9"/>'
  '<circle cx="52.2" cy="21" r="1.5" fill="#ffd27a"/><circle cx="52.2" cy="21" r="0.7" fill="#fff3cf"/>'
  # 轨道碎石床+枕木+铁轨（铁轨伸出下边框）
  '<polygon points="19,46 45,46 49,60 15,60" fill="#5a4b3d"/>'
  '<g fill="#7a5a32" stroke="#4a3820" stroke-width="0.8">'
  '<rect x="22" y="46.4" width="20" height="2.8" rx="0.8"/>'
  '<rect x="20.5" y="51.2" width="23" height="2.8" rx="0.8"/>'
  '<rect x="19" y="56" width="26" height="2.8" rx="0.8"/>'
  '</g>'
  '<rect x="27" y="42" width="2.8" height="19" fill="#9aa2ac" stroke="#3a3f45" stroke-width="0.8"/>'
  '<rect x="34.2" y="42" width="2.8" height="19" fill="#9aa2ac" stroke="#3a3f45" stroke-width="0.8"/>'
  '<rect x="27.5" y="43" width="1.1" height="17" fill="#d5dae0"/>'
  '<rect x="34.7" y="43" width="1.1" height="17" fill="#d5dae0"/>'
  # 矿车（车斗+矿石+轮子+牵引杆）
  '<rect x="23" y="43" width="18" height="11.5" rx="1.8" fill="#3f4650" stroke="#1c2229" stroke-width="1.4"/>'
  '<rect x="24" y="43.4" width="16" height="2.2" rx="1" fill="#6b7480"/>'
  '<rect x="24.6" y="45.6" width="14.8" height="7.8" rx="1" fill="#24282d"/>'
  '<polygon points="27,47 29,44.8 33,44.2 36,45.4 38,47.6 37,50.4 33,52 29,51.4 26.4,49.6" fill="#6b6f76"/>'
  '<polygon points="29,44.8 33,44.2 34,46.4 30.6,47.4" fill="#9aa2ac"/>'
  '<circle cx="34.4" cy="48.8" r="2" fill="#555a61"/>'
  '<ellipse cx="31.4" cy="46.2" rx="2.2" ry="1.2" fill="#c9ced4" transform="rotate(-18 31.4 46.2)"/>'
  '<ellipse cx="36.2" cy="47.2" rx="1.6" ry="0.9" fill="#c9ced4" transform="rotate(24 36.2 47.2)"/>'
  '<ellipse cx="29.2" cy="49.6" rx="1.5" ry="0.9" fill="#c9ced4" transform="rotate(-30 29.2 49.6)"/>'
  '<circle cx="25.2" cy="52.8" r="1" fill="#8a8f98"/><circle cx="38.8" cy="52.8" r="1" fill="#8a8f98"/>'
  '<circle cx="25.2" cy="55.4" r="2.3" fill="#24282d" stroke="#14181c" stroke-width="1"/>'
  '<circle cx="38.8" cy="55.4" r="2.3" fill="#24282d" stroke="#14181c" stroke-width="1"/>'
  '<circle cx="25.2" cy="55.4" r="0.9" fill="#8a949e"/><circle cx="38.8" cy="55.4" r="0.9" fill="#8a949e"/>'
  '<path d="M41 51 L46 53.4" stroke="#1c2229" stroke-width="2.6" stroke-linecap="round"/>'
  '<path d="M41 51 L46 53.4" stroke="#5a6068" stroke-width="1.2" stroke-linecap="round"/>'
  # 左下矿石堆
  '<polygon points="5,59 4,53 7,48 12,46 16,50 17,55 15,59" fill="#555a61" stroke="#2a2e33" stroke-width="1"/>'
  '<polygon points="7,48 12,46 11,51 6,52" fill="#8a8f98"/>'
  '<polygon points="12,46 16,50 15,53 11,51" fill="#6b6f76"/>'
  '<rect x="8" y="49" width="3.6" height="1.7" rx="0.5" fill="#c9ced4" transform="rotate(18 9.8 49.8)"/>'
  '<rect x="12.4" y="51" width="3" height="1.4" rx="0.4" fill="#c9ced4" transform="rotate(-20 13.9 51.7)"/>'
  '<polygon points="8,46 8,42 11,40 14,42 14,46 11,47" fill="#6b6f76" stroke="#2a2e33" stroke-width="1"/>'
  '<polygon points="8,42 11,40 12,43 9,44" fill="#9aa2ac"/>'
  '<rect x="10.4" y="42.2" width="2.4" height="1.2" rx="0.4" fill="#c9ced4"/>'
  # 右下矿石堆
  '<polygon points="47,59 46,53 49,48 54,46 58,49 60,54 59,59" fill="#555a61" stroke="#2a2e33" stroke-width="1"/>'
  '<polygon points="49,48 54,46 53,51 48,52" fill="#8a8f98"/>'
  '<polygon points="54,46 58,49 57,53 53,51" fill="#6b6f76"/>'
  '<rect x="50.4" y="48.4" width="3.6" height="1.7" rx="0.5" fill="#c9ced4" transform="rotate(22 52.2 49.2)"/>'
  '<rect x="54" y="50.6" width="2.8" height="1.4" rx="0.4" fill="#c9ced4" transform="rotate(-18 55.4 51.3)"/>'
  # 散落矿石
  '<circle cx="9" cy="26" r="2.6" fill="#6b6f76" stroke="#2a2e33" stroke-width="0.9"/>'
  '<circle cx="8.4" cy="25.2" r="1" fill="#c9ced4"/>'
  '<circle cx="57" cy="24" r="2.4" fill="#6b6f76" stroke="#2a2e33" stroke-width="0.9"/>'
  '<circle cx="56.4" cy="23.2" r="0.9" fill="#c9ced4"/>'
  '<circle cx="8" cy="33" r="2" fill="#6b6f76" stroke="#2a2e33" stroke-width="0.8"/>'
  '<circle cx="7.5" cy="32.3" r="0.7" fill="#c9ced4"/>')

# 熔炉（2×2）：暗红褐炉体+橙黄炉火+砖烟囱+铁锭+通风口+控制台+矿/煤堆。
w('smelter.svg', B,
  # 地表与边框
  '<rect width="128" height="128" fill="#5a4a44"/>'
  '<rect x="0" y="0" width="128" height="8" fill="#463a35"/>'
  '<rect x="0" y="120" width="128" height="8" fill="#463a35"/>'
  '<rect x="0" y="0" width="8" height="128" fill="#463a35"/>'
  '<rect x="120" y="0" width="8" height="128" fill="#463a35"/>'
  '<circle cx="4" cy="4" r="2" fill="#6a5a52"/><circle cx="124" cy="4" r="2" fill="#6a5a52"/>'
  '<circle cx="4" cy="124" r="2" fill="#6a5a52"/><circle cx="124" cy="124" r="2" fill="#6a5a52"/>'
  '<circle cx="64" cy="4" r="1.8" fill="#6a5a52"/><circle cx="64" cy="124" r="1.8" fill="#6a5a52"/>'
  '<circle cx="4" cy="64" r="1.8" fill="#6a5a52"/><circle cx="124" cy="64" r="1.8" fill="#6a5a52"/>'
  # 石板地缝与炉灰
  '<g stroke="#51423c" stroke-width="1.5" fill="none"><path d="M8 46 H120 M8 88 H120 M46 8 V120 M88 8 V120"/></g>'
  '<g fill="#4a3a35"><circle cx="12" cy="84" r="1.5"/><circle cx="116" cy="46" r="1.6"/><circle cx="42" cy="14" r="1.3"/><circle cx="114" cy="112" r="1.8"/><circle cx="86" cy="106" r="1.4"/><circle cx="10" cy="30" r="1.3"/></g>'
  # 炉体八角基座+底部警示条+基座铆钉
  '<polygon points="40,32 72,32 90,48 90,88 72,104 40,104 22,88 22,48" fill="#3a2f2a" stroke="#241d19" stroke-width="2"/>'
  '<path d="M40 34 H72" stroke="#5a463c" stroke-width="2"/>'
  '<rect x="38" y="99" width="36" height="5" rx="1" fill="#e8c14a" stroke="#241d19" stroke-width="1.2"/>'
  '<path d="M41 104 l4 -5 h4 l-4 5 z M49 104 l4 -5 h4 l-4 5 z M57 104 l4 -5 h4 l-4 5 z M65 104 l4 -5 h4 l-4 5 z" fill="#2f343c"/>'
  '<circle cx="44" cy="35" r="1.8" fill="#7a5a4a"/><circle cx="68" cy="35" r="1.8" fill="#7a5a4a"/>'
  '<circle cx="44" cy="101" r="1.8" fill="#7a5a4a"/><circle cx="68" cy="101" r="1.8" fill="#7a5a4a"/>'
  # 烟囱→炉体的钢制烟道
  '<path d="M105 40 V52 H82" fill="none" stroke="#241d19" stroke-width="12" stroke-linecap="square"/>'
  '<path d="M105 40 V52 H82" fill="none" stroke="#6b7480" stroke-width="8" stroke-linecap="square"/>'
  '<path d="M103 43 V49 H86" fill="none" stroke="#98a0aa" stroke-width="2" stroke-linecap="square"/>'
  '<rect x="99" y="40.4" width="12" height="4" rx="1" fill="#3f4650" stroke="#1c2229" stroke-width="1"/>'
  '<rect x="82" y="47" width="4" height="10" rx="1" fill="#3f4650" stroke="#1c2229" stroke-width="1"/>'
  '<rect x="100.6" y="45.2" width="8.8" height="2" rx="1" fill="#e08a2e"/>'
  # 砖烟囱（方口+炉火反光）
  '<rect x="94" y="10" width="22" height="32" rx="2" fill="#6e4234" stroke="#241d19" stroke-width="1.6"/>'
  '<path d="M94 20 H116 M94 30 H116 M101 10 V20 M109 20 V30" stroke="#5a352b" stroke-width="1.2" fill="none"/>'
  '<rect x="92" y="36" width="26" height="7" rx="1.5" fill="#5a3a30" stroke="#241d19" stroke-width="1.4"/>'
  '<rect x="95.5" y="11.5" width="19" height="19" rx="2" fill="#2a1f1b" stroke="#8a5540" stroke-width="1.6"/>'
  '<ellipse cx="105" cy="21" rx="5.4" ry="4.6" fill="#ff7a29"/>'
  '<ellipse cx="105" cy="21" rx="3.1" ry="2.4" fill="#ffd27a"/>'
  '<circle cx="105" cy="21" r="1.1" fill="#fff3cf"/>'
  '<path d="M96.4 13.2 H113.4" stroke="#a3624a" stroke-width="1.4"/>'
  # 炉体：暗红褐外壳+热缝+铆钉+高光
  '<circle cx="56" cy="68" r="30" fill="#7a4a38" stroke="#241d19" stroke-width="2.2"/>'
  '<path d="M31 54 A28 28 0 0 1 49 41" stroke="#a3624a" stroke-width="2.4" stroke-linecap="round" fill="none"/>'
  '<path d="M80 82 A28 28 0 0 1 66 95" stroke="#5f382c" stroke-width="2.4" stroke-linecap="round" fill="none"/>'
  '<g fill="#3a2822">'
  '<circle cx="80.8" cy="78.3" r="1.7"/><circle cx="66.3" cy="92.8" r="1.7"/><circle cx="45.7" cy="92.8" r="1.7"/><circle cx="31.2" cy="78.3" r="1.7"/>'
  '<circle cx="31.2" cy="57.7" r="1.7"/><circle cx="45.7" cy="43.2" r="1.7"/><circle cx="66.3" cy="43.2" r="1.7"/><circle cx="80.8" cy="57.7" r="1.7"/>'
  '</g>'
  '<rect x="52" y="38.2" width="8" height="3.4" rx="1.7" fill="#ff9a3d" stroke="#241d19" stroke-width="0.8"/>'
  '<rect x="53.6" y="39" width="4.8" height="1.8" rx="0.9" fill="#ffd27a"/>'
  '<rect x="52" y="94.4" width="8" height="3.4" rx="1.7" fill="#ff9a3d" stroke="#241d19" stroke-width="0.8"/>'
  '<rect x="53.6" y="95.2" width="4.8" height="1.8" rx="0.9" fill="#ffd27a"/>'
  '<rect x="25.8" y="64" width="3.4" height="8" rx="1.7" fill="#ff9a3d" stroke="#241d19" stroke-width="0.8"/>'
  '<rect x="26.6" y="65.6" width="1.8" height="4.8" rx="0.9" fill="#ffd27a"/>'
  '<rect x="82.8" y="64" width="3.4" height="8" rx="1.7" fill="#ff9a3d" stroke="#241d19" stroke-width="0.8"/>'
  '<rect x="83.6" y="65.6" width="1.8" height="4.8" rx="0.9" fill="#ffd27a"/>'
  # 炉口与炉火（外焰尖+三层火芯）
  '<g transform="translate(56,68)">'
  '<circle r="23" fill="#2a1e1a"/>'
  '<g fill="#ff8a30">'
  '<polygon points="0,-23 5.6,-14 -5.6,-14"/>'
  '<polygon points="0,-23 5.6,-14 -5.6,-14" transform="rotate(45)"/>'
  '<polygon points="0,-23 5.6,-14 -5.6,-14" transform="rotate(90)"/>'
  '<polygon points="0,-23 5.6,-14 -5.6,-14" transform="rotate(135)"/>'
  '<polygon points="0,-23 5.6,-14 -5.6,-14" transform="rotate(180)"/>'
  '<polygon points="0,-23 5.6,-14 -5.6,-14" transform="rotate(225)"/>'
  '<polygon points="0,-23 5.6,-14 -5.6,-14" transform="rotate(270)"/>'
  '<polygon points="0,-23 5.6,-14 -5.6,-14" transform="rotate(315)"/>'
  '</g>'
  '<circle r="18.5" fill="#e85a1a"/>'
  '<g fill="#ffb03a">'
  '<polygon points="0,-19 4.6,-11 -4.6,-11" transform="rotate(22.5)"/>'
  '<polygon points="0,-19 4.6,-11 -4.6,-11" transform="rotate(67.5)"/>'
  '<polygon points="0,-19 4.6,-11 -4.6,-11" transform="rotate(112.5)"/>'
  '<polygon points="0,-19 4.6,-11 -4.6,-11" transform="rotate(157.5)"/>'
  '<polygon points="0,-19 4.6,-11 -4.6,-11" transform="rotate(202.5)"/>'
  '<polygon points="0,-19 4.6,-11 -4.6,-11" transform="rotate(247.5)"/>'
  '<polygon points="0,-19 4.6,-11 -4.6,-11" transform="rotate(292.5)"/>'
  '<polygon points="0,-19 4.6,-11 -4.6,-11" transform="rotate(337.5)"/>'
  '</g>'
  '<circle r="14.5" fill="#ffa24a"/>'
  '<circle r="11" fill="#ffc978"/>'
  '<circle r="7.5" fill="#ffdf9a"/>'
  '<circle r="4" fill="#fff3cf"/>'
  '<circle r="1.6" fill="#ffffff"/>'
  '</g>'
  '<g fill="#ffb56b"><circle cx="44" cy="49" r="1.4"/><circle cx="68" cy="48" r="1.2"/><circle cx="39" cy="79" r="1.3"/><circle cx="72" cy="83" r="1.1"/></g>'
  # 顶部控制台（仪表+指示灯+警示条）
  '<rect x="46" y="10" width="38" height="20" rx="3" fill="#3f322d" stroke="#241d19" stroke-width="1.6"/>'
  '<rect x="48" y="11.4" width="34" height="1.6" rx="0.8" fill="#5a463c"/>'
  '<rect x="49" y="14" width="32" height="13" rx="1.5" fill="#241c19"/>'
  '<circle cx="57" cy="20.5" r="5" fill="#2e2622" stroke="#8a8f98" stroke-width="1.6"/>'
  '<path d="M57 20.5 L60 17.5" stroke="#ff7a29" stroke-width="1.6" stroke-linecap="round"/>'
  '<circle cx="57" cy="20.5" r="1.3" fill="#c9ced4"/>'
  '<circle cx="68.5" cy="20.5" r="4.4" fill="#2e2622" stroke="#8a8f98" stroke-width="1.5"/>'
  '<path d="M68.5 20.5 L66.5 17.8" stroke="#ffb56b" stroke-width="1.5" stroke-linecap="round"/>'
  '<circle cx="68.5" cy="20.5" r="1.1" fill="#c9ced4"/>'
  '<circle cx="77.2" cy="17.8" r="1.9" fill="#ff7a29"/><circle cx="77.2" cy="17.8" r="0.8" fill="#ffd27a"/>'
  '<circle cx="77.2" cy="23.4" r="1.9" fill="#e8c14a"/><circle cx="77.2" cy="23.4" r="0.8" fill="#fff1b8"/>'
  '<rect x="47" y="27.6" width="36" height="2.2" fill="#e8c14a"/>'
  '<path d="M49 29.8 l2 -2.2 h2 l-2 2.2 z M56 29.8 l2 -2.2 h2 l-2 2.2 z M63 29.8 l2 -2.2 h2 l-2 2.2 z M70 29.8 l2 -2.2 h2 l-2 2.2 z M77 29.8 l2 -2.2 h2 l-2 2.2 z" fill="#2f343c"/>'
  # 左上通风口（百叶+热光）
  '<rect x="12" y="12" width="28" height="30" rx="3" fill="#3f322d" stroke="#241d19" stroke-width="1.6"/>'
  '<rect x="15" y="15" width="22" height="23" rx="1.5" fill="#221b18"/>'
  '<g fill="#ff8a30">'
  '<rect x="17" y="20.1" width="18" height="1.4"/><rect x="17" y="24.7" width="18" height="1.4"/>'
  '<rect x="17" y="29.1" width="18" height="1.4"/><rect x="17" y="33.5" width="18" height="1.4"/>'
  '</g>'
  '<g fill="#5a463c">'
  '<rect x="16" y="17" width="20" height="3" rx="1"/><rect x="16" y="21.6" width="20" height="3" rx="1"/>'
  '<rect x="16" y="26" width="20" height="3" rx="1"/><rect x="16" y="30.4" width="20" height="3" rx="1"/>'
  '<rect x="16" y="34.8" width="20" height="3" rx="1"/>'
  '</g>'
  '<circle cx="14.4" cy="14.4" r="1.4" fill="#7a5a4a"/><circle cx="37.6" cy="14.4" r="1.4" fill="#7a5a4a"/>'
  '<circle cx="14.4" cy="39.6" r="1.4" fill="#7a5a4a"/><circle cx="37.6" cy="39.6" r="1.4" fill="#7a5a4a"/>'
  # 左侧填充：木桶+木箱
  '<circle cx="15.5" cy="55" r="5.8" fill="#6b4f32" stroke="#241d19" stroke-width="1.4"/>'
  '<circle cx="15.5" cy="55" r="4.2" fill="none" stroke="#4a3624" stroke-width="1.4"/>'
  '<circle cx="15.5" cy="55" r="2" fill="#3a2c1e"/>'
  '<path d="M12 53 A4.2 4.2 0 0 1 16 50.8" stroke="#8a6a46" stroke-width="1.4" fill="none"/>'
  '<rect x="9.5" y="63" width="11.5" height="11.5" rx="1.5" fill="#7a5a3c" stroke="#241d19" stroke-width="1.4"/>'
  '<path d="M9.5 67.5 H21 M9.5 71.5 H21" stroke="#4a3624" stroke-width="1.2" fill="none"/>'
  '<path d="M11 65 L20 72 M20 65 L11 72" stroke="#4a3624" stroke-width="1.4" fill="none"/>'
  '<rect x="11" y="64" width="8" height="1.8" rx="0.8" fill="#a07a46"/>'
  # 右侧填充：工具柜
  '<rect x="94" y="58" width="22" height="21" rx="2" fill="#4a525d" stroke="#241d19" stroke-width="1.5"/>'
  '<rect x="96" y="59.4" width="18" height="3" rx="1" fill="#6b7480"/>'
  '<rect x="97" y="60.2" width="7" height="1.4" rx="0.7" fill="#e8c14a"/>'
  '<rect x="96" y="64" width="18" height="4.2" rx="1" fill="#3f4650"/>'
  '<rect x="96" y="69" width="18" height="4.2" rx="1" fill="#3f4650"/>'
  '<rect x="96" y="74" width="18" height="4" rx="1" fill="#3f4650"/>'
  '<rect x="102" y="65.6" width="6" height="1.3" rx="0.6" fill="#8a949e"/>'
  '<rect x="102" y="70.6" width="6" height="1.3" rx="0.6" fill="#8a949e"/>'
  '<rect x="102" y="75.6" width="6" height="1.3" rx="0.6" fill="#8a949e"/>'
  # 炉口→模具的熔融铁水槽 + 铸铁模
  '<path d="M77 88 H94" stroke="#241d19" stroke-width="8" stroke-linecap="butt"/>'
  '<path d="M77 88 H94" stroke="#ff7a29" stroke-width="4.2"/>'
  '<path d="M78 88 H92" stroke="#ffd27a" stroke-width="1.8"/>'
  '<circle cx="80" cy="88" r="1.4" fill="#ffb56b"/><circle cx="86" cy="87.4" r="1.2" fill="#fff3cf"/>'
  '<rect x="94" y="82" width="24" height="10" rx="1.5" fill="#3f322d" stroke="#241d19" stroke-width="1.4"/>'
  '<rect x="96" y="84" width="20" height="6" rx="1" fill="#ffb03a"/>'
  '<rect x="97" y="85" width="10" height="1.8" rx="0.9" fill="#ffd27a"/>'
  '<rect x="106" y="84" width="1.4" height="6" fill="#3f322d"/>'
  '<circle cx="90" cy="78" r="1.4" fill="#ffb56b"/><circle cx="96" cy="80.4" r="1.2" fill="#ff7a29"/>'
  # 铁锭垛（2×2 钢锭，冷色金属，与 items/iron-ingot 同色）
  '<polygon points="92,96 95,93 104,93 107,96 104,99 95,99" fill="#c9ced4"/>'
  '<rect x="95" y="99" width="9" height="3.4" fill="#8a929c"/>'
  '<rect x="92" y="96" width="3" height="6.4" fill="#5f666e"/>'
  '<rect x="107" y="96" width="2" height="6.4" fill="#6b7480"/>'
  '<rect x="95" y="99" width="9" height="1.2" fill="#5f666e"/>'
  '<path d="M96.4 94.2 H102" stroke="#eef2f5" stroke-width="1.1" fill="none"/>'
  '<polygon points="107,96 110,93 119,93 122,96 119,99 110,99" fill="#c9ced4"/>'
  '<rect x="110" y="99" width="9" height="3.4" fill="#8a929c"/>'
  '<rect x="107" y="96" width="3" height="6.4" fill="#5f666e"/>'
  '<rect x="122" y="96" width="2" height="6.4" fill="#6b7480"/>'
  '<rect x="110" y="99" width="9" height="1.2" fill="#5f666e"/>'
  '<path d="M111.4 94.2 H117" stroke="#eef2f5" stroke-width="1.1" fill="none"/>'
  '<polygon points="92,107 95,104 104,104 107,107 104,110 95,110" fill="#c9ced4"/>'
  '<rect x="95" y="110" width="9" height="3.4" fill="#8a929c"/>'
  '<rect x="92" y="107" width="3" height="6.4" fill="#5f666e"/>'
  '<rect x="107" y="107" width="2" height="6.4" fill="#6b7480"/>'
  '<rect x="95" y="110" width="9" height="1.2" fill="#5f666e"/>'
  '<path d="M96.4 105.2 H102" stroke="#eef2f5" stroke-width="1.1" fill="none"/>'
  '<polygon points="107,107 110,104 119,104 122,107 119,110 110,110" fill="#c9ced4"/>'
  '<rect x="110" y="110" width="9" height="3.4" fill="#8a929c"/>'
  '<rect x="107" y="107" width="3" height="6.4" fill="#5f666e"/>'
  '<rect x="122" y="107" width="2" height="6.4" fill="#6b7480"/>'
  '<rect x="110" y="110" width="9" height="1.2" fill="#5f666e"/>'
  '<path d="M111.4 105.2 H117" stroke="#eef2f5" stroke-width="1.1" fill="none"/>'
  # 左下矿/煤堆：木托盘+煤块+铁矿石
  '<rect x="8" y="112" width="38" height="7" rx="1" fill="#6b4f32" stroke="#3a2c1e" stroke-width="1.2"/>'
  '<g fill="#4a3624"><rect x="10" y="113.6" width="34" height="1.2"/><rect x="10" y="116" width="34" height="1.2"/></g>'
  '<polygon points="11,113 10,105 14,96 22,90 32,88 40,93 44,102 44,113" fill="#2f2622"/>'
  '<g fill="#3a302c"><circle cx="18" cy="108" r="5"/><circle cx="35" cy="107" r="5.5"/><circle cx="22" cy="96" r="4.5"/><circle cx="14" cy="100" r="4"/><circle cx="39" cy="101" r="4"/></g>'
  '<g fill="#2e2622"><circle cx="26" cy="103" r="6"/><circle cx="31" cy="96" r="4.2"/></g>'
  '<g fill="#4a3e38"><circle cx="24" cy="100" r="2.2"/><circle cx="33" cy="104" r="2"/><circle cx="16" cy="106" r="1.6"/><circle cx="28" cy="95" r="1.4"/><circle cx="37" cy="99" r="1.4"/></g>'
  '<polygon points="37,111 36,106 40,103 44,106 43,111" fill="#6b6f76" stroke="#2a2e33" stroke-width="1"/>'
  '<polygon points="38,106 40,103 41,106 39,107" fill="#9aa2ac"/>'
  '<rect x="38.8" y="107.4" width="2.6" height="1.3" rx="0.4" fill="#c9ced4" transform="rotate(30 40.1 108.1)"/>'
  '<polygon points="21,114 21,109 25,107 28,110 27,114" fill="#6b6f76" stroke="#2a2e33" stroke-width="1"/>'
  '<polygon points="22,109 25,107 26,110 23,110.8" fill="#9aa2ac"/>'
  '<rect x="23.4" y="110.4" width="2.4" height="1.2" rx="0.4" fill="#c9ced4" transform="rotate(-24 24.6 111)"/>'
  '<circle cx="44" cy="114" r="2.4" fill="#6b6f76" stroke="#2a2e33" stroke-width="0.9"/>'
  '<circle cx="43.4" cy="113.2" r="0.9" fill="#c9ced4"/>'
  '<circle cx="13" cy="93" r="2.2" fill="#6b6f76" stroke="#2a2e33" stroke-width="0.9"/>'
  '<circle cx="12.5" cy="92.3" r="0.8" fill="#c9ced4"/>', 128, 128)

# 炮塔基座（1×1 全铺）：钢平台+黄黑警示带+铆钉+中央座圈，中心留给旋转炮塔。
w('turret-post-base.svg', B,
  # 深色底边与钢平台
  '<rect width="64" height="64" fill="#353a42"/>'
  '<rect x="2" y="2" width="60" height="60" rx="6" fill="#6b7480" stroke="#1f242b" stroke-width="2"/>'
  '<rect x="5" y="5" width="54" height="54" rx="4" fill="#8a8f98" stroke="#3a3f4a" stroke-width="1.2"/>'
  '<path d="M8 12 V8 Q8 7 9 7 H56" stroke="#a3a8b0" stroke-width="1.8" fill="none"/>'
  '<path d="M56 52 V56 Q56 57 55 57 H9" stroke="#6b7480" stroke-width="1.8" fill="none"/>'
  # 上下黄黑警示带
  '<rect x="10" y="5.5" width="44" height="4.5" fill="#e8c14a" stroke="#1f242b" stroke-width="1"/>'
  '<path d="M11 10 l3.5 -4.5 h3.5 l-3.5 4.5 z M18 10 l3.5 -4.5 h3.5 l-3.5 4.5 z M25 10 l3.5 -4.5 h3.5 l-3.5 4.5 z M32 10 l3.5 -4.5 h3.5 l-3.5 4.5 z M39 10 l3.5 -4.5 h3.5 l-3.5 4.5 z M46 10 l3.5 -4.5 h3.5 l-3.5 4.5 z" fill="#2f343c"/>'
  '<rect x="10" y="54" width="44" height="4.5" fill="#e8c14a" stroke="#1f242b" stroke-width="1"/>'
  '<path d="M11 54 l3.5 4.5 h3.5 l-3.5 -4.5 z M18 54 l3.5 4.5 h3.5 l-3.5 -4.5 z M25 54 l3.5 4.5 h3.5 l-3.5 -4.5 z M32 54 l3.5 4.5 h3.5 l-3.5 -4.5 z M39 54 l3.5 4.5 h3.5 l-3.5 -4.5 z M46 54 l3.5 4.5 h3.5 l-3.5 -4.5 z" fill="#2f343c"/>'
  # 左右散热格栅
  '<rect x="6" y="21" width="5" height="22" rx="1.2" fill="#3f4650" stroke="#1f242b" stroke-width="1"/>'
  '<g fill="#6b7480"><rect x="7" y="23.6" width="3" height="1.8"/><rect x="7" y="27.6" width="3" height="1.8"/><rect x="7" y="31.6" width="3" height="1.8"/><rect x="7" y="35.6" width="3" height="1.8"/><rect x="7" y="39.6" width="3" height="1.8"/></g>'
  '<rect x="53" y="21" width="5" height="22" rx="1.2" fill="#3f4650" stroke="#1f242b" stroke-width="1"/>'
  '<g fill="#6b7480"><rect x="54" y="23.6" width="3" height="1.8"/><rect x="54" y="27.6" width="3" height="1.8"/><rect x="54" y="31.6" width="3" height="1.8"/><rect x="54" y="35.6" width="3" height="1.8"/><rect x="54" y="39.6" width="3" height="1.8"/></g>'
  # 四角大铆钉
  '<g stroke="#1f242b" stroke-width="1">'
  '<circle cx="11" cy="14" r="3" fill="#3a3f4a"/><circle cx="53" cy="14" r="3" fill="#3a3f4a"/>'
  '<circle cx="11" cy="50" r="3" fill="#3a3f4a"/><circle cx="53" cy="50" r="3" fill="#3a3f4a"/>'
  '</g>'
  '<g fill="#c9ced4">'
  '<circle cx="11" cy="14" r="1.8"/><circle cx="53" cy="14" r="1.8"/><circle cx="11" cy="50" r="1.8"/><circle cx="53" cy="50" r="1.8"/>'
  '</g>'
  '<g fill="#6b7480">'
  '<circle cx="11" cy="14" r="0.9"/><circle cx="53" cy="14" r="0.9"/><circle cx="11" cy="50" r="0.9"/><circle cx="53" cy="50" r="0.9"/>'
  '</g>'
  # 中央座圈（炮塔 r15 落在这圈上，转动时底座保持不动）
  '<circle cx="32" cy="32" r="20" fill="#3a3f4a" stroke="#1f242b" stroke-width="1.8"/>'
  '<circle cx="32" cy="32" r="18.5" fill="#6b7480" stroke="#2f343c" stroke-width="1.4"/>'
  '<circle cx="32" cy="32" r="16.2" fill="#4a525d"/>'
  '<circle cx="32" cy="32" r="15.2" fill="#2f343c"/>'
  '<path d="M17.5 24 A18.5 18.5 0 0 1 30.5 13.6" stroke="#a3a8b0" stroke-width="2" stroke-linecap="round" fill="none"/>'
  '<path d="M46.5 40 A18.5 18.5 0 0 1 33.5 50.4" stroke="#3a3f4a" stroke-width="2" stroke-linecap="round" fill="none"/>'
  # 座圈铆钉与四向黄色刻度
  '<g fill="#c9ced4" stroke="#2f343c" stroke-width="0.6">'
  '<circle cx="48" cy="38.6" r="1.2"/><circle cx="48" cy="25.4" r="1.2"/><circle cx="16" cy="38.6" r="1.2"/><circle cx="16" cy="25.4" r="1.2"/>'
  '<circle cx="38.6" cy="48" r="1.2"/><circle cx="25.4" cy="48" r="1.2"/><circle cx="38.6" cy="16" r="1.2"/><circle cx="25.4" cy="16" r="1.2"/>'
  '</g>'
  '<g fill="#e8c14a"><rect x="30.7" y="14.6" width="2.6" height="2.4"/><rect x="30.7" y="47" width="2.6" height="2.4"/><rect x="14.6" y="30.7" width="2.4" height="2.6"/><rect x="47" y="30.7" width="2.4" height="2.6"/></g>')

# 炮塔可旋转层（透明底，绕 (32,32)）：深灰钢重炮，炮管朝上，带防盾/舱盖/观瞄/弹药箱。
w('turret-post-turret.svg', B,
  # 炮管（单管重炮）
  '<rect x="28" y="11" width="8" height="17" fill="#3a3f4a" stroke="#1c2229" stroke-width="1.5"/>'
  '<rect x="29.4" y="11.6" width="2.4" height="15.4" fill="#6a7480"/>'
  '<rect x="34.2" y="11.6" width="1.4" height="15.4" fill="#2e333c"/>'
  # 复进机/护套
  '<rect x="24.6" y="13" width="3.6" height="13" rx="1.8" fill="#55606a" stroke="#1c2229" stroke-width="1.3"/>'
  '<rect x="35.8" y="13" width="3.6" height="13" rx="1.8" fill="#55606a" stroke="#1c2229" stroke-width="1.3"/>'
  '<rect x="25.4" y="14" width="1.2" height="10" rx="0.6" fill="#98a0aa"/>'
  '<rect x="36.6" y="14" width="1.2" height="10" rx="0.6" fill="#98a0aa"/>'
  # 炮口制退器（朝上）
  '<rect x="24" y="3.5" width="16" height="10" rx="2.2" fill="#3a3f4a" stroke="#1c2229" stroke-width="1.6"/>'
  '<rect x="25.8" y="4.8" width="12.4" height="2.2" rx="1.1" fill="#6a7480"/>'
  '<rect x="26.6" y="8" width="2.6" height="4" rx="0.9" fill="#1c2229"/>'
  '<rect x="30.7" y="8" width="2.6" height="4" rx="0.9" fill="#1c2229"/>'
  '<rect x="34.8" y="8" width="2.6" height="4" rx="0.9" fill="#1c2229"/>'
  '<ellipse cx="32" cy="4" rx="4.2" ry="1.7" fill="#14181c"/>'
  # 后部弹药箱/配重
  '<rect x="25" y="44.5" width="14" height="6" rx="2" fill="#3a3f4a" stroke="#1c2229" stroke-width="1.4"/>'
  '<rect x="27" y="45.6" width="1.6" height="4.6" fill="#2e333c"/>'
  '<rect x="35.4" y="45.6" width="1.6" height="4.6" fill="#2e333c"/>'
  '<rect x="29.6" y="46.8" width="4.8" height="1.8" rx="0.9" fill="#e8c14a"/>'
  # 炮塔 dome（中心即旋转中心 32,32）
  '<circle cx="32" cy="32" r="15" fill="#55606a" stroke="#1c2229" stroke-width="1.8"/>'
  '<circle cx="30.6" cy="30.4" r="11.8" fill="#6a7480"/>'
  '<path d="M21.6 26.5 A12 12 0 0 1 31.5 19.2" stroke="#98a0aa" stroke-width="2.2" stroke-linecap="round" fill="none"/>'
  '<path d="M42.6 39.5 A12 12 0 0 1 34 45.8" stroke="#3a3f4a" stroke-width="2.2" stroke-linecap="round" fill="none"/>'
  # 炮座防盾
  '<rect x="23" y="22" width="18" height="10" rx="3" fill="#3f4650" stroke="#1c2229" stroke-width="1.6"/>'
  '<rect x="25" y="23.5" width="14" height="2" rx="1" fill="#6a7480"/>'
  '<circle cx="25.8" cy="29.4" r="1.2" fill="#98a0aa"/>'
  '<circle cx="38.2" cy="29.4" r="1.2" fill="#98a0aa"/>'
  # 舱盖
  '<circle cx="35.4" cy="33" r="5.6" fill="#3a3f4a" stroke="#1c2229" stroke-width="1.4"/>'
  '<circle cx="35.4" cy="33" r="3.4" fill="#55606a"/>'
  '<circle cx="34.4" cy="32" r="1.3" fill="#98a0aa"/>'
  '<rect x="34.4" y="31.6" width="5" height="1.8" rx="0.9" fill="#2e333c" transform="rotate(20 36.9 32.5)"/>'
  # 左侧橙红观瞄镜 + 右侧观瞄口
  '<circle cx="22.6" cy="33.4" r="2.6" fill="#2e333c" stroke="#1c2229" stroke-width="1.2"/>'
  '<circle cx="22.6" cy="33.4" r="1.3" fill="#ff7a29"/>'
  '<circle cx="22.2" cy="32.9" r="0.5" fill="#ffe2a8"/>'
  '<rect x="40.8" y="33.4" width="3.9" height="2.4" rx="1.2" fill="#1f242b"/>'
  # dome 铆钉
  '<circle cx="22.2" cy="40.4" r="1.2" fill="#98a0aa"/><circle cx="41.8" cy="40.4" r="1.2" fill="#98a0aa"/>'
  # 天线
  '<path d="M43 40 L46 36" stroke="#1c2229" stroke-width="2.6" stroke-linecap="round"/>'
  '<path d="M43 40 L46 36" stroke="#3a3f4a" stroke-width="1.2" stroke-linecap="round"/>'
  '<circle cx="46.4" cy="35.4" r="1.8" fill="#2f333c"/>')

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

print('generated')
