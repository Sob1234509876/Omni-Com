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
  '<path d="M0 18 Q16 12 32 18 T64 18" stroke="#2d5a8c" stroke-width="3" fill="none"/>'
  '<path d="M0 44 Q16 38 32 44 T64 44" stroke="#2d5a8c" stroke-width="3" fill="none"/>'
  '<path d="M4 30 Q14 26 24 30" stroke="#5a86b8" stroke-width="2" fill="none"/>'
  '<path d="M40 56 Q50 52 60 56" stroke="#5a86b8" stroke-width="2" fill="none"/>')

w('sand.svg', T,
  '<rect width="64" height="64" fill="#d8c690"/>'
  '<circle cx="12" cy="14" r="2" fill="#c9b47a"/><circle cx="34" cy="8" r="1.6" fill="#c9b47a"/>'
  '<circle cx="52" cy="22" r="2" fill="#c9b47a"/><circle cx="22" cy="36" r="1.6" fill="#c9b47a"/>'
  '<circle cx="48" cy="46" r="2" fill="#c9b47a"/><circle cx="10" cy="52" r="1.6" fill="#c9b47a"/>'
  '<path d="M0 26 Q20 20 40 26 T64 24" stroke="#c4b078" stroke-width="2" fill="none"/>')

w('grass.svg', T,
  '<rect width="64" height="64" fill="#5a9e4b"/>'
  '<g stroke="#4a8a3e" stroke-width="2">'
  '<path d="M10 14 l3 -6 M14 14 l0 -7 M18 14 l-3 -6"/>'
  '<path d="M40 30 l3 -6 M44 30 l0 -7 M48 30 l-3 -6"/>'
  '<path d="M14 48 l3 -6 M18 48 l0 -7 M22 48 l-3 -6"/></g>'
  '<ellipse cx="50" cy="14" rx="9" ry="5" fill="#63aa57"/>'
  '<ellipse cx="8" cy="34" rx="7" ry="4" fill="#63aa57"/>')

w('forest.svg', T,
  '<rect width="64" height="64" fill="#2e7d32"/>'
  '<circle cx="14" cy="14" r="11" fill="#1f6626"/><circle cx="46" cy="10" r="9" fill="#1f6626"/>'
  '<circle cx="30" cy="34" r="12" fill="#1f6626"/><circle cx="10" cy="50" r="9" fill="#1f6626"/>'
  '<circle cx="50" cy="48" r="11" fill="#1f6626"/>'
  '<path d="M8 10 a9 9 0 0 1 10 -3" stroke="#43a047" stroke-width="2.5" fill="none"/>'
  '<path d="M24 30 a11 11 0 0 1 11 -4" stroke="#43a047" stroke-width="2.5" fill="none"/>'
  '<path d="M44 44 a10 10 0 0 1 9 -4" stroke="#43a047" stroke-width="2.5" fill="none"/>')

w('hill.svg', T,
  '<rect width="64" height="64" fill="#8a8f98"/>'
  '<path d="M0 22 Q32 14 64 22" stroke="#7d828c" stroke-width="3" fill="none"/>'
  '<path d="M0 42 Q32 34 64 42" stroke="#7d828c" stroke-width="3" fill="none"/>'
  '<path d="M0 8 Q32 2 64 8" stroke="#9ba0a8" stroke-width="3" fill="none"/>'
  '<circle cx="20" cy="32" r="2" fill="#7d828c"/><circle cx="44" cy="52" r="2" fill="#7d828c"/>')

w('rock.svg', T,
  '<rect width="64" height="64" fill="#6b6f76"/>'
  '<polygon points="8,52 18,30 34,44 30,56" fill="#5a5e66"/>'
  '<polygon points="38,20 54,16 60,34 44,40" fill="#5a5e66"/>'
  '<polygon points="18,30 34,44 28,50 12,44" fill="#7d828c"/>'
  '<polygon points="44,40 60,34 56,48 42,50" fill="#7d828c"/>')

w('road.svg', T,
  '<rect width="64" height="64" fill="#8b6f47"/>'
  '<path d="M22 0 L22 64" stroke="#7a5f3c" stroke-width="4" stroke-dasharray="10 6"/>'
  '<path d="M42 0 L42 64" stroke="#7a5f3c" stroke-width="4" stroke-dasharray="10 6"/>'
  '<circle cx="12" cy="18" r="2.5" fill="#9c825e"/><circle cx="52" cy="30" r="2" fill="#9c825e"/>'
  '<circle cx="10" cy="46" r="2" fill="#9c825e"/><circle cx="34" cy="52" r="2.5" fill="#9c825e"/>'
  '<ellipse cx="32" cy="10" rx="8" ry="4" fill="#7a5f3c"/><ellipse cx="50" cy="58" rx="7" ry="3" fill="#7a5f3c"/>')

E = 'entities'

w('player.svg', E,
  '<rect x="22" y="8" width="20" height="14" rx="4" fill="#6d8fc3"/>'
  '<rect x="20" y="18" width="24" height="30" rx="10" fill="#3f6fb5"/>'
  '<circle cx="17" cy="32" r="5" fill="#3f6fb5"/><circle cx="47" cy="32" r="5" fill="#3f6fb5"/>'
  '<rect x="18" y="26" width="8" height="5" rx="2" fill="#e0b34c"/>'
  '<rect x="38" y="26" width="8" height="5" rx="2" fill="#e0b34c"/>'
  '<circle cx="32" cy="30" r="11" fill="#f4c542"/>'
  '<ellipse cx="32" cy="30" rx="14" ry="4" fill="#d9ad34"/>'
  '<rect x="28" y="24" width="8" height="3" rx="1.5" fill="#f7d76d"/>')

w('base-truck.svg', E,
  '<rect x="10" y="8" width="10" height="12" rx="3" fill="#2b2b2b"/>'
  '<rect x="44" y="8" width="10" height="12" rx="3" fill="#2b2b2b"/>'
  '<rect x="10" y="44" width="10" height="12" rx="3" fill="#2b2b2b"/>'
  '<rect x="44" y="44" width="10" height="12" rx="3" fill="#2b2b2b"/>'
  '<rect x="14" y="6" width="36" height="52" rx="8" fill="#5a7d9a"/>'
  '<rect x="17" y="10" width="30" height="14" rx="4" fill="#bcd8e8"/>'
  '<rect x="18" y="30" width="28" height="24" rx="4" fill="#8a99a6"/>'
  '<rect x="22" y="34" width="20" height="16" rx="2" fill="#b98a4a"/>'
  '<path d="M22 34 h20" stroke="#8a6a34" stroke-width="2"/>'
  '<rect x="16" y="26" width="32" height="3" fill="#e8c14a"/>')

w('builder-unit.svg', E,
  '<rect x="21" y="18" width="22" height="28" rx="9" fill="#e08a2e"/>'
  '<circle cx="17" cy="32" r="5" fill="#e08a2e"/><circle cx="47" cy="32" r="5" fill="#e08a2e"/>'
  '<circle cx="32" cy="28" r="10" fill="#e8e4da"/>'
  '<ellipse cx="32" cy="28" rx="13" ry="3.5" fill="#d5d0c4"/>'
  '<g transform="translate(46,40) rotate(45)" stroke="#8a8f98" stroke-width="3">'
  '<path d="M0 0 L0 14"/><path d="M-5 -4 h10"/></g>'
  '<rect x="24" y="20" width="16" height="6" rx="3" fill="#f2a94f"/>')

w('soldier.svg', E,
  '<rect x="20" y="16" width="24" height="32" rx="10" fill="#4a5d3a"/>'
  '<circle cx="16" cy="32" r="5" fill="#4a5d3a"/><circle cx="48" cy="32" r="5" fill="#4a5d3a"/>'
  '<rect x="30" y="8" width="5" height="26" rx="2" fill="#333333"/>'
  '<rect x="26" y="14" width="12" height="5" rx="2" fill="#2a2a2a"/>'
  '<circle cx="32" cy="26" r="11" fill="#5a6b45"/>'
  '<ellipse cx="32" cy="26" rx="14" ry="4" fill="#4a5d3a"/>'
  '<circle cx="32" cy="24" r="3" fill="#6b7a55"/>')

w('tank-hull.svg', E,
  '<rect x="6" y="6" width="12" height="52" rx="5" fill="#3a3a3a"/>'
  '<rect x="46" y="6" width="12" height="52" rx="5" fill="#3a3a3a"/>'
  '<g stroke="#4d4d4d" stroke-width="2">'
  '<path d="M8 12 h8 M8 22 h8 M8 32 h8 M8 42 h8 M8 52 h8"/>'
  '<path d="M48 12 h8 M48 22 h8 M48 32 h8 M48 42 h8 M48 52 h8"/></g>'
  '<rect x="18" y="10" width="28" height="44" rx="7" fill="#6b7a4a"/>'
  '<path d="M18 18 L46 18" stroke="#7d8c5a" stroke-width="3"/>'
  '<circle cx="32" cy="46" r="6" fill="#5d6b40"/>')

w('tank-turret.svg', E,
  '<rect x="26" y="4" width="12" height="30" rx="3" fill="#4d5836"/>'
  '<rect x="28" y="4" width="8" height="4" fill="#3a4229"/>'
  '<circle cx="32" cy="40" r="15" fill="#77865a"/>'
  '<circle cx="32" cy="40" r="9" fill="#8a9a6a"/>'
  '<rect x="26" y="36" width="12" height="4" rx="2" fill="#5d6b40"/>')

B = 'buildings'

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

w('smelter.svg', B,
  '<rect width="128" height="128" fill="#5a4a44"/>'
  '<rect x="0" y="0" width="128" height="8" fill="#4a3e38"/>'
  '<rect x="0" y="120" width="128" height="8" fill="#4a3e38"/>'
  '<rect x="14" y="14" width="26" height="26" fill="#4a3e38"/>'
  '<rect x="20" y="20" width="14" height="14" fill="#3a302c"/>'
  '<circle cx="64" cy="72" r="26" fill="#2e2622"/>'
  '<circle cx="64" cy="72" r="18" fill="#ff7a29"/>'
  '<circle cx="64" cy="72" r="10" fill="#ffb56b"/>'
  '<path d="M46 40 L82 40" stroke="#ff7a29" stroke-width="4" opacity="0.6"/>'
  '<rect x="100" y="16" width="14" height="96" fill="#4a3e38"/>'
  '<g stroke="#e8c14a" stroke-width="3"><path d="M100 30 h14 M100 50 h14 M100 70 h14"/></g>', 128, 128)

w('turret-post.svg', B,
  '<rect width="64" height="64" fill="#9a9a92"/>'
  '<rect x="4" y="4" width="56" height="56" rx="8" fill="#8a8a80"/>'
  '<g fill="#8a7a55">'
  '<rect x="6" y="14" width="14" height="8" rx="3"/><rect x="44" y="14" width="14" height="8" rx="3"/>'
  '<rect x="6" y="42" width="14" height="8" rx="3"/><rect x="44" y="42" width="14" height="8" rx="3"/></g>'
  '<circle cx="32" cy="32" r="14" fill="#55606a"/>'
  '<rect x="28" y="8" width="8" height="18" rx="2" fill="#3a3f4a"/>'
  '<circle cx="32" cy="32" r="7" fill="#2e333c"/>')

w('iron-mine.svg', B,
  '<rect width="64" height="64" fill="#6a5a4a"/>'
  '<path d="M14 64 L14 34 Q32 22 50 34 L50 64 Z" fill="#2a221c"/>'
  '<rect x="12" y="30" width="6" height="34" fill="#7a5a32"/>'
  '<rect x="46" y="30" width="6" height="34" fill="#7a5a32"/>'
  '<rect x="12" y="28" width="40" height="7" fill="#8a6a3c"/>'
  '<circle cx="24" cy="14" r="6" fill="#6b6f76"/><circle cx="44" cy="18" r="5" fill="#6b6f76"/>'
  '<rect x="22" y="12" width="4" height="3" fill="#c9ced4"/><rect x="42" y="16" width="4" height="3" fill="#c9ced4"/>'
  '<circle cx="52" cy="50" r="4" fill="#6b6f76"/><circle cx="10" cy="52" r="3.5" fill="#6b6f76"/>')

P = 'projectiles'

w('cannon-shell.svg', P,
  '<rect x="5" y="12" width="6" height="14" rx="2" fill="#8a8f98"/>'
  '<path d="M5 12 L8 4 L11 12 Z" fill="#b0b5bc"/>'
  '<rect x="5" y="24" width="6" height="4" fill="#55595e"/>', 16, 32)

w('tank-shell.svg', P,
  '<rect x="6" y="12" width="8" height="18" rx="2" fill="#6b7a4a"/>'
  '<path d="M6 12 L10 2 L14 12 Z" fill="#8a9464"/>'
  '<rect x="6" y="24" width="8" height="3" fill="#4d4d4d"/>'
  '<rect x="6" y="28" width="8" height="3" fill="#4d4d4d"/>', 20, 36)

w('laser-defense.svg', P,
  '<circle cx="32" cy="32" r="26" fill="#3a3f4a"/>'
  '<circle cx="32" cy="32" r="20" fill="#2e333c"/>'
  '<circle cx="32" cy="32" r="13" fill="#3a3f4a"/>'
  '<circle cx="32" cy="32" r="7" fill="#ff4444"/>'
  '<circle cx="32" cy="32" r="3.5" fill="#ff8888"/>'
  '<g fill="#55606a">'
  '<rect x="28" y="2" width="8" height="8" rx="2"/><rect x="28" y="54" width="8" height="8" rx="2"/>'
  '<rect x="2" y="28" width="8" height="8" rx="2"/><rect x="54" y="28" width="8" height="8" rx="2"/></g>', 64, 64)

w('iron-pipe.svg', P,
  '<rect x="10" y="4" width="12" height="56" fill="#7a828c"/>'
  '<rect x="13" y="4" width="4" height="56" fill="#98a0aa"/>'
  '<rect x="7" y="0" width="18" height="7" rx="2" fill="#5a6068"/>'
  '<rect x="7" y="57" width="18" height="7" rx="2" fill="#5a6068"/>'
  '<rect x="7" y="28" width="18" height="7" rx="2" fill="#5a6068"/>', 32, 64)

I = 'items'

w('iron-ore.svg', I,
  '<polygon points="4,22 10,8 22,10 28,20 20,28 8,27" fill="#6b6f76"/>'
  '<polygon points="10,8 22,10 16,16" fill="#8a8f98"/>'
  '<polygon points="4,22 8,27 10,15" fill="#5a5e66"/>'
  '<rect x="13" y="17" width="5" height="2.5" fill="#c9ced4" transform="rotate(20 15 18)"/>'
  '<rect x="19" y="20" width="4" height="2" fill="#c9ced4" transform="rotate(-15 21 21)"/>', 32, 32)

w('iron-ingot.svg', I,
  '<polygon points="4,18 8,10 24,10 28,18 24,24 8,24" fill="#7a828c"/>'
  '<polygon points="8,10 24,10 26,14 6,14" fill="#c9ced4"/>'
  '<polygon points="6,14 26,14 24,18 8,18" fill="#9aa2ac"/>'
  '<path d="M9 20 h9" stroke="#d5dae0" stroke-width="1.5"/>', 32, 32)

print('generated')
