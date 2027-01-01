# Changelog

All notable changes to the Omni Com monorepo are documented here. The format loosely
follows [Keep a Changelog](https://keepachangelog.com/), but the version headings follow
the project's own milestone names (Alpha 1.x for the original Omni Spring Library N
Service era, Alpha 2.x for Omni Com). Commits carry short subjects; the details live in
this file. English is the default language. Commit markers: **Update** opens a new
version, **Sync** is a mid-version progress snapshot, **Final** closes a version.

## [Unreleased]

### Added
- New `oc.engine.api.logistic` package with `OcEngineApiLogisticSystem`: a standalone
  (non-inheriting) description of a standing logistics policy. It carries `getCreationTime()`,
  `isEnabled()` (an order failure disables the system; deletion stays with the client),
  `getContentVersion()` (bumped with the description so a listener can tell it has become
  obsolete and remove itself) and `createOrder()` returning the `OcEngineApiOrder` the system
  wants published. The engine pre-registers an empty name-keyed observable registry for it
  (`getRegistries()` under `OcEngineApiLogisticSystem`, reachable through
  `registryOf(OcEngineApiLogisticSystem.class)`); there is no concrete implementation, trigger
  or listener machinery, commands or persistence yet.
- Relationship colours on the minimap and in the world. The radar and travel map now colour
  every unit dot and building marker by its relationship to the player: self = green,
  friendly = yellow, neutral = grey, enemy = red. In the world, every non-self unit and
  building is drawn with the same relationship colour overlaid on its sprite (plus its
  turret), while the player's own units and buildings keep their original textures. The
  overlay draws the sprite into an off-screen 128×128 canvas and fills the existing pixels with
  the relationship colour (`source-atop`, 55% opacity), so transparency, outlines and shading
  survive; results are cached per (sprite, colour) so zooming, rotating and frame animation
  cost nothing extra. Self-owned objects are recognised by ownerId (which also covers the
  player's neutral-team avatar and base buildings); other players in the player faction and
  their owned neutral objects count as friendly, the undead team counts as hostile, and
  unowned neutral or unknown teams count as neutral. Selection rings and turret-range rings
  now use the same relationship colours. No server or protocol changes.
- The camera can follow a unit. Selecting an entity shows a Follow toggle in its selection
  panel entry, and F follows the first selected entity (F again stops it, or switches to a
  different selected unit; with nothing selected and a follow active, F stops it). The
  camera centre is pinned to the unit's interpolated display position every frame, so the
  unit stays centred and moves smoothly; following works on any entity (not buildings or
  portals) and never persists across worlds. Manual camera input ends the follow: keyboard
  or edge-scroll panning, a radar click, the player locator, or the travel map's move-view /
  waypoint jump. The travel map pauses the follow while open and resumes it on close
  (unless one of its jumps already ended it); a followed unit dying, being removed or
  leaving the dimension stops the follow automatically. A small top-centre badge shows who
  is being followed with a × to stop, and the follower is cleared when leaving the world
  page. No server or protocol changes.
- The minimap remembers explored terrain. Every chunk the client loads has its 64×64 map
  colour tile (the same 1px-per-tile canvas the radar already paints) saved to IndexedDB, and
  the radar and travel map draw those saved tiles beneath the live chunks, so areas the player
  passed through but that are no longer loaded — or were evicted from the chunk LRU — still
  show their terrain. Saving is automatic ("save on load"): a chunk's tile is written when its
  canvas is painted or repainted after texture colours settle, deduplicated by a pixel hash
  and debounced into one IndexedDB transaction; a tile is write-once per session unless its
  colours change. Loading is lazy: visible chunks are looked up in a small in-memory LRU
  (1024 decoded tiles), missing tiles are read from IndexedDB through a capped queue at
  limited concurrency, and live `ready` chunks overwrite the remembered layer so terrain
  edits and texture changes win. Tiles are keyed by server + account + world + dimension +
  chunk coordinates (per-account, per-world isolation; terrain only — entities, buildings,
  portals and waypoints are never baked in). The travel map's sidebar gained a "Clear saved
  map" action (with confirmation) that drops every saved tile for the current account,
  server and world; failures (private mode, quota, no IndexedDB) silently fall back to the
  live map. No server or protocol changes.
- Fired bullets are now rendered by the client. The server pushes a per-tick `bullets` frame
  (one per dimension that has bullets, the full live set routed to that dimension's
  subscribers, plus repeated empty frames when the last one dies to clear the client's rows)
  carrying each bullet's id, type, position, facing, speed and shooter team; bullets stay
  out of `entity-changed`, the subscription snapshot and persistence. A new registry kind
  `bullet` lists bullet types with their `textureUrl` and `/public/oc/texture?kind=bullet`
  serves those textures, with a small projectile marker as the fallback for untextured
  types. The client keeps a per-id bullet table, dead-reckons between the 10 Hz frames from
  each row's speed and rotation so the motion stays smooth at 60 fps, and draws textured
  projectiles rotated along their flight direction; rows are dropped when a frame no
  longer lists them, on a fresh snapshot and on dimension change. `sidearm-shell`,
  `claw-swipe` and `hellfire` now have simple flat textures in the same style — the
  player's pistol shell, the zombie's three-talon rake and the demon's fireball — and the
  generator writes 33 textures.
- Second art pass over every texture except the `warehouse` and `arsenal` references:
  the 27 other sprites (nine units, four old buildings, iron ore/ingot, shells, laser
  defense, gate portal, iron pipe and the seven terrain tiles) were redrawn in the
  warehouse/arsenal style — flat solid colour blocks, a few readable details, no
  shadows or gradients, and a slightly oblique 3/4 top-down view. The humanoids and
  creatures read from above (helmet/shoulder tops, forward tools) instead of front faces;
  the tiles keep their average colours within a couple of RGB units so the map palette
  does not jump. The creative-mode player, which had no texture at all, now has its own
  `creative-player.svg` wired on the built-in type; the generator produced 30 textures at
  that point.
- Choosing a building to build now previews it under the cursor: the real footprint (from the
  build recipe's output building), the building texture at about half opacity, and one cell
  per footprint tile tinted green (buildable: the tile's tags match the building's
  `tilesCanBeOn` and no building stands there), red (wrong ground or occupied) or amber
  (chunk not loaded / old server), with the footprint outline and a small status chip in
  the same colour. The registry now carries `footprint` and `tilesCanBeOn` on building and
  build-recipe entries plus `output` on build recipes, and chunk views carry `paletteTags`
  (one tag list per palette entry); the creative building placement ghost reuses the same
  preview, and the build hint shows the recipe's display name. An older server keeps the
  old dashed 1x1 box.
- Right-clicking an unpaired gate no longer sends the selected units walking to it only to
  fail at the arrival tile: the client warns that the gate needs a second gate to pair with,
  and the selection panel's destination line says so too.
- The hostile units `zombie`, `demon` and `hellhound` now carry their own textures instead of
  the client's old vector fallback: three new 64x64 sprites drawn in the same straight-down
  view as the player units (round shoulders and head, claws or snout pointing up, no
  front-facing face), wired with `setTexture` on the three entity types. The generator now
  writes 29 textures.
- The turret layer draws its real texture instead of the hard-coded vector turret. Registry
  entries of turret-carrying entities and buildings now carry `turretTextureUrl` (the first
  turret's own texture) and `/public/oc/texture?kind=turret&name=...` serves turret-type
  textures; the client's `drawTurret` draws the loaded image rotating around the sprite
  centre and keeps the vector turret only as a fallback, so `tank-turret` and
  `turret-post-turret` finally show in game.
- Turret posts now belong to the player faction and actually fire. Building types carry an
  optional `team` (default neutral) that instances inherit from the type at instantiation;
  the turret post had stayed neutral, and a neutral shooter judges nobody hostile, so it
  never acquired a target. The turret post's own laser defense also no longer intercepts the
  shells its owner fired — before, it destroyed the post's cannon shells about five tiles
  out, capping the declared 16-tile range at roughly five tiles.
- The three humanoid units (`player`, `builder-unit`, `soldier`) are now read from
  straight above: the torso is a circle centred on the sprite with a slightly smaller
  helmet circle layered on top, and the wrench or rifle points forward out of the disc
  to show facing. No square torso, legs, faces or side-view limbs remain. Player keeps
  blue armour and a yellow helmet, the builder orange workwear with a white hard hat, the
  soldier military green with a dark green helmet. The other units, vehicles, buildings
  and all terrain/item/projectile textures are unchanged.
- Full art pass over the old textures: all 24 textures except the previous batch's
  `warehouse.svg` and `arsenal.svg` were redrawn in the same flat top-down style — the
  seven terrain tiles, the six units, the four old buildings (iron mine, smelter, turret
  post base and its rotating turret layer), the iron ore/ingot icons, the shells, laser
  defense, gate portal and the iron pipe. The seven terrain tiles keep averages within a
  few RGB units of the old ones so the palette colours do not jump. The Python generator
  (`textures-draft/_gen/gen.py`) now generates all 26 textures shipped at that point: it writes
  `turret-post-base.svg`/`turret-post-turret.svg` and `gate-portal.svg` (it used to emit
  a stray `turret-post.svg` and skip those two), and the draft and plugin-resource copies
  stay hash-identical.
- Carriers show a capacity bar. The entity snapshot now reports every carrier component as
  a list (`carriers`: `id`, `cargo`, `maxSize`, `usedSpace`) instead of only the first one
  as `carrier`; old documents carrying the legacy single `carrier` slot still load, while
  the wire emits only `carriers`. The canvas draws one teal capacity bar per carrier under
  the unit only while the carrier holds passengers (an empty base truck shows no bar), and
  the selection panel lists each carrier with its own bar, `used / max` text, passengers
  and per-carrier Board/Debark buttons; the panel's bar is hidden while empty too (the load
  text and the empty hint remain). Right-clicking a unit with several carriers boards the
  first one that still has free space.
- Units carry an explicit `crewSize` hold weight now (a Googology `OcGggIntegerNumber`
  natural number field on the entity type; `size` stays the unit's collision volume and
  `crewSize` is the separate carrier-slot weight). The boarding capacity check and the
  debark release read `crewSize` instead of `size`. Content weights: tank 50, soldier 5,
  player 5, engineer
  5, base truck 1000; the 100-slot truck bed therefore holds two tanks or twenty
  soldiers and never a base truck — a truck-into-truck boarding order is dropped at
  the capacity check like any other full-bed request. Types that set no weight default
  to one slot.
- The base truck's carrier can be used from the client now. Selecting units and
  right-clicking a non-hostile entity that carries a carrier boards them (`BOARD`; the
  carried vehicle itself is never its own rider). A carrier's panel section is always
  shown, lists its passengers from the live entity row, offers a Board button when
  other units are selected and a Debark button (`DEBARK`, all passengers step out
  around the vehicle). The old carrier section only appeared when it had cargo and
  its Unload button never sent `DEBARK`.
- The Arsenal — a new 2x2 military factory and the one building that trains units now.
  It assembles every player-faction body: the player, the engineer (`train-engineer`),
  the soldier, the tank, and the base truck. The base truck's missing recipe is added
  as `train-base-truck`: 10 iron ingots + 20 iron ore per truck. All five train
  recipes name `oc.testplugin.factory.arsenal-assembler` as their recipe user, so the
  client's train picker offers the full roster on the arsenal only. The arsenal has
  its own 1000-slot input/output stock floor, 500 HP, and a BUILD recipe
  `build-arsenal` costing 10 iron ingots + 10 iron ore (builders: both construction
  arms). The warehouse is pure storage again: its factory component is gone (the old
  `warehouse-assembler` type is removed), leaving only its 10000-slot stock floor.
  New art comes from the Python texture generator (`textures-draft/_gen/gen.py`):
  a new `arsenal.svg` (dark steel assembly floor with track, gear and hazard stripes)
  and a redrawn storage-only `warehouse.svg` (crates, pallets and a loading door), both
  copied into the plugin jar; the client's fallback building colours know the arsenal.

- Multi-unit movement now marches and lands in a formation, the way a classic RTS
  does it. Right-clicking the ground (or attack-moving) with several units selected
  sends one `move-group` command (payload: `entityIds`, `dimensionId`, `x`, `y`,
  `append`, optional `attackMove`) instead of one independent move per unit. The
  server (`OcServerFormationService`) lays out a box grid centred on the clicked
  tile — `ceil(sqrt(n))` columns across the direction of travel, rows behind — and
  gives every unit its own slot, assigning slots in the units' relative
  lateral/front order so nobody has to cross a neighbour. A slot on water, rock or a
  building footprint is nudged to the nearest free walkable tile (first ring
  outward, deterministic, distinct slots), and every entity is validated before
  anything is queued: the clicked tile must be walkable, each entity must be owned
  and reachable to its slot (a sealed-off slot yields 400 naming the entity and
  queues nothing). With `attackMove` true the per-entity orders are attack-moves
  (fight on the way, default 600-tick timeout) and the formation is the same. Single
  selection still sends a plain `move` / `attack-move`. Units keep their box on
  open ground and stand on their own tile when they arrive.

- A factory offers only the recipes it can actually run. Recipe registry entries
  carry `recipeUsers` (the factory type keys for produce/train, builder arm keys
  for build); factory details in entity/building rows carry `typeName`. The
  client's produce/train pickers filter by the selected factory's type and hide a
  section entirely when nothing is left (the smelter no longer offers training a
  player — unit training lives on the arsenal), and `TRAIN`/`PRODUCE` refuse a
  recipe naming another factory type with
  400 `recipe <key> cannot run on factory <type>`. A recipe naming no users at
  all stays open (older content).

- A chase at a goal beyond the planning radius (48 tiles) no longer starts as a straight march. The straight shortcut is gone: such a goal is approached in detour legs from the start — A* towards a middle point on the way, re-planned when the leg runs out — and A* directly once the goal is within the radius. A straight route is now given only when the ground in a straight line is clear (line of sight) or the walker stands on impassable ground.
- A chase at a far target gets a detour even when the straight line to it is all water or rock. The detour's middle point used to be sampled only along that line (three reaches, 0 degrees), so where the line crossed a lake every candidate was water, no detour was found, and the straight fallback marched the chaser into the shore for good. Candidates now fan out to both sides of the line (15 degrees a step up to 120), three reaches each, nearest heading first; the first walkable one A* reaches becomes the leg.
- A chase at a goal beyond the planning radius goes straight at it only when the ground in a straight line is clear. The far goal is now searched directly with A* (a larger expansion budget, 131072, because the passability probe loads chunks on demand) instead of the old straight march plus the fan-shaped detour only; the detour legs remain as the fallback when that search fails, and the straight march only when no route at all is found (the stall budget then ends the order). Remaining straight routes are: clear line of sight, the walker standing on impassable ground, and that last-resort fallback.
- A bullet flies its full lifespan. A shell spent its first tick on the lifespan decrement before its first step, so it travelled `(lifespan - 1) x speed` while the range was derived from `lifespan x speed`: a target on the outer edge of the range could never be hit, and a chaser that held at that edge (the zombie's claw: range 3, reach 2) stood there firing at nothing. The step now moves and hits first, then counts the tick, so reach equals the derived range.
- Creative right-click kill only applies with an empty selection. A selected unit's right click on a body stays the normal attack order; the instant kill is the shortcut for nothing selected.
- The OC world page no longer closes on an accidental Ctrl+W (Cmd+W on
  Mac). A capture-phase keydown handler swallows it and shows a hint;
  because Chrome does not honour that for Ctrl+W, a `beforeunload` guard
  is armed while the world page is active too — the browser then asks
  before leaving. Both are removed when the page is deactivated (KeepAlive
  or unmount), so other pages and deliberate navigation are unaffected.

- Creative mode. The engine registers a second built-in body,
  `oc.engine.entity.creative-player` (`OcEngineApiEntity.CREATIVE_PLAYER_ENTITY_KEY`,
  `OcEngine.CREATIVE_PLAYER_ENTITY_KEY`): invulnerable, a pack of `BEYOND` slots, a
  builder arm, and an invisible one-hit "creative strike" turret (range 8). The API
  gains `isInvulnerable()` on entities and buildings (default false; the combat
  system's `applyDamage` is the single gate, so bullets, splash and the building
  assault all pass through it), plus two tick-thread-only entry points:
  `OcEngineCombatSystem.kill(entity | building)` drives a body to zero through the
  combat death path ignoring invulnerability, and
  `OcEngineInstances.placeBuilding(engine, type, dimension, x, y)` stands a finished
  building on its anchor tile without materials or build time. The engine now ships
  a built-in zh-CN language pack beside en-US.
- **Creative mode has no endpoint that turns it on or off.** Whether a player is in
  it is one database fact: the `creative` flag on the player document
  (`ocServerApiPlayer`, `_id` = OSA user id; absent = false). The server only reads
  it and reconciles the avatar to it — on login/grounding and before every creative
  action, a body of the wrong type is replaced on the tick thread by the right one
  at the same position, with ownership, inventory claims, the player record and the
  persisted entity document following; after a restart the body is cast from the
  flag. To turn it on by hand:
  `db.ocServerApiPlayer.updateOne({_id: NumberLong(<user id>)}, {$set: {creative: true}})`
  and the player's next login/private request swaps the body.
- `/private/oc/creative` endpoints (every one but the read answers 400
  `creative mode is off` unless the caller's avatar is the creative player; no
  `toggle` route exists — 404):
  - `GET /private/oc/creative` → `{enabled, entityId}`.
  - `POST /private/oc/creative/give` `{itemName, amount}` → `{entityId,
    inventoryId, itemName, amount}` with the resulting total in the avatar's first
    pack; unknown item 404, non-natural or zero amount 400.
  - `POST /private/oc/creative/build` `{buildingName, dimensionId, x, y}` → `{id,
    x, y}`: the finished building stands on the next tick, the site verdict and the
    ownership bookkeeping identical to `BUILD`.
  - `POST /private/oc/creative/spawn` `{entityName, dimensionId, x, y, count?}` →
    `{entityIds}`: 1..64 bodies owned by the caller, spread from the tile outwards
    over passable ground (fewer ids when the ground runs out).
  - `POST /private/oc/creative/kill` `{dimensionId, x, y}` → `{id}`: the body at
    the coordinates picked as `ATTACK` picks it, killed through the combat death
    path; a player avatar is refused.
  Mutations reach the engine through the existing hand-off only; the request thread
  waits on the tick thread (10 s, then 503).
- Client creative panel (`V` or the 「创造模式」 toolbar button): a read-only state
  header (on / off, with a note that an administrator turns it on in the database)
  and three sections, each a search box over the registry and a list whose rows
  carry a button — give item (shared amount, the pack total echoed on the row),
  place building and spawn unit (a shared count; both enter a placing mode with a
  ghost, left click places, the mode stays for the next one, Esc / right click
  leaves). While creative, a right click on a unit or building kills it instead of
  attacking. The state is read from `GET /private/oc/creative` on entering the
  world, on a dimension switch and at a slow throttle; a 「创造模式」 badge sits in
  the top bar. All texts zh and en.
- Turrets have a `range` field (`OcEngineApiTurret.getRange()`, a
  `double`). `0` keeps the derived value — bullet lifespan x speed, the
  figure every range used to be computed from — and a positive value
  overrides it. One entry point, `OcEngineCombatSystem.rangeOf`, feeds
  the target acquisition, the engagement range and the `turretRange`
  the registry serves, so the circle the client draws for a selected
  unit is the range its turret really fires at. The circle is drawn
  for every selected unit the registry gives a `turretRange`, whether or
  not the type has a turret texture of its own (it used to be tied to
  the turret texture list, so a soldier or a demon showed none).
- The test content names its ranges: soldier 8 tiles, tank 12, turret
  post 16. The soldier and the turret post shared one cannon type, so
  the post now mounts its own (`oc.testplugin.turret.post-cannon`, the
  same shell, rate and barrel art, twice the reach); the turret registry
  has six types. Before, the ranges were the shells' flight distances —
  500, 480 and 500 tiles — which put the range circle far off screen
  and halted every attack order on the spot. The laser defence test's
  bait moved from 12 tiles out to 7, inside the soldier's new range.
- Selecting a unit on an `attack` order draws a line from the unit to
  its target (the target's interpolated position, or the footprint
  centre for a building). The target comes from the order snapshot's
  current order; the line goes out with the order, no state to clear.
- Client-side waypoints and a travel map (the JourneyMap pattern): `J`
  toggles the full map (wheel zoom, drag pan, right-click menu with
  "move the view here" and "create a waypoint"), `B` creates a waypoint
  under the cursor, the left column lists every waypoint of the current
  dimension with name, location and colour, and the radar draws the
  waypoints as coloured dots. Waypoints live in `localStorage`
  (`oc.waypoints.v1.<user>`, `oc.waypoints.v1` signed out) — nothing is
  sent to the server. All texts in zh and en.
- The registry serves `kind=tile` (`OcEngineApiTile` entries with their
  texture URL), so the client reads the tile types and their textures
  from one place like the other kinds.
- The radar colours the ground around the camera: a tile with a texture
  uses the texture's average colour (computed once per image, cached),
  a tile without one falls back to its palette colour.
- `GET /public/oc/ping` answers `tps` too: the ticks the server actually
  completed over the last second (a ring of tick timestamps, counted on
  demand), not the configured rate, so an overrunning tick shows as the
  figure dropping under 10. The F3 overlay shows it as a `TPS` row,
  sampled with the ping.
- Clicking the radar moves the camera centre to that point. The canvas
  point is mapped back with `radarToWorld`, the exact inverse of the
  radar's own `toX`/`toY` and sharing its scale, so the clicked point
  becomes the new centre.

### Fixed
- Frames pushed for the same session in the same tick no longer race and drop one another. The
  websocket event bus used to skip a session whose previous send was still in flight, so when a
  tick pushed `entity-changed` and `bullets` (or an order frame) together, roughly one of them was
  lost — moving units and flying bullets stuttered, and a short-lived bullet could miss its only
  frame. Every session now owns a small ordered FIFO (16 frames) drained by the sender pool:
  frames land in push order, and only a genuinely backed-up session drops frames (queue full) and
  is disconnected after 60 consecutive dropped pushes. A full executor queue still drops that
  session's queued backlog without blocking the tick thread.
- Bullets that vanish server-side (contact, lifespan, or a dead/missing/other-dimension target) no
  longer stay frozen on the client as ghost projectiles. The event bus could skip one of two frames
  competing for the same session in the same tick, and a target's death pushes an `entity-changed`
  frame alongside the clearing `bullets` frame — a single lost clearing frame left the shell on
  screen forever because an idle dimension stopped sending bullets frames. The server now repeats
  the empty bullets frame for `BULLET_CLEAR_FRAMES` (10) ticks after a dimension's last bullet
  dies, and the client drops any bullet row not refreshed by a frame for a second as a final
  safety net.
- A unit can no longer board its own carrier. The client's rider list compared the
  carrier component id with the entity id (they differ), so a selected base truck
  stayed in its own rider list: clicking Board, or right-clicking the truck with
  other units selected, sent `BOARD` for the truck itself. It left the world inside
  its own carrier with no chunk and no vehicle left to debark it, so it vanished
  (together with any passengers already aboard). The client now excludes the
  carrier's owner entity from the riders; the server refuses a self-board with 400
  `entity i<id> cannot board its own carrier`; and the engine drops such an order
  as a backstop. Both layers have tests.
- Boarded passengers keep their owner. The tick's claim cleanup saw a passenger as
  gone from every chunk (it rides inside the carrier) and released its entity and
  inventory claims, so a unit that got out of the base truck could not be commanded
  and its bag could not be a TRANSFER source (403). The server now recognises a body
  aboard a live carrier and holds its claims; they are released only when the vehicle
  itself is destroyed with the passengers still aboard (recursively for nested
  carriers).
- The carrier panel's Unload button acts on the right data: it used to send `UNLOAD`
  with only an entity id (the server answered `an inventory id is required`) and never
  sent `DEBARK`. It now sends `DEBARK` with the carrier component id.
- The pause / resume / cancel buttons on a building's queue work. The panel sent only
  the host id, and a building host has no queue of its own — the server refused with
  `a building host has no queue of its own: name its factory or builder arm's
  componentId`. The queue commands now carry the componentId of the factory or
  builder arm alongside the host (an entity-hosted arm is addressed through the
  host's builder slot, a building-hosted arm by its own component id).
- A training order can no longer sit at 0% forever without feedback. The engine's
  training advance simply waits while the factory owner's input pack cannot cover the
  recipe, so an unfunded TRAIN was queued and stayed `running` at 0% consuming
  nothing. TRAIN is now gated at command time like PRODUCE and BUILD: 400
  `insufficient inputs for <recipe>: ... the training materials must sit in the
  factory owner's input pack - transfer them there first`.
- The smelter no longer trains units — it only smelts. Tank and soldier assembly moved
  from the smelter assembler to the warehouse assembler, so the warehouse trains all
  four units (player, engineer, soldier, tank) and the smelter's panel shows only its
  smelt recipe (its training section is gone, as no train recipe lists it any more).

- REST lookups no longer answer 500 with a
  `ConcurrentModificationException`. `resolveBuilding` and
  `resolveComponent` walked the engine's live chunk tables from request
  threads (only `resolveEntity` retried); a request landing while a
  chunk loaded or a body crossed a border threw — forty such errors in
  one play session, from the panel's order lookups. Every lookup now
  goes through one walk that takes the chunk list from the tick
  thread's published snapshot, re-reads each chunk from its dimension
  by coordinates (the snapshot is a tick old; an evicted and reloaded
  chunk's object is stale), skips chunks no longer loaded, falls back
  to the live collection before the first tick, and restarts on a
  concurrent change. Reproduced under load: 1634 order lookups and 549
  chunk views against a changing chunk table, no error.
- The build beam goes out when the build ends. The builder-arm queue
  was fed by `order-update` frames only, and a build order lasts one or
  two ticks (builder speed 5): with the closing frame missed the
  snapshot stayed on `running` for good. Component queues (builder arms,
  factories) now get the same periodic set verification as the entity
  queue — `GET /private/oc/orders?entityId=&componentId=`, stored under
  the frame's key — so a stale `running` lasts at most one poll.

### Changed
- Item stack amounts are now observable. `OcEngineApiItemStack.getAmount()` returns
  `OccObservableValue<@NonNull OcGggIntegerNumber>` and the write method `setAmount` is gone:
  callers read `getAmount().get()` and write `getAmount().set(...)`, so every real quantity
  change fires the stack value's set subscription even while the stack stays in the same
  inventory slot. The inventory now follows both signals: it subscribes to each contained
  stack's amount, recomputes `usedSpace` from the stacks before dispatching (so direct amount
  writes keep `usedSpace` consistent too), and exposes a content version through
  `OcEngineApiInventoryInstance.getContentVersion()` /
  `subscribeOnContentChange(Runnable)` as a long counter (`OccObservableValue<Long>`), bumped
  once per real content change — a stack entering, leaving or being replaced, or a quantity
  changing — after `usedSpace` is in sync;
  a listener may close its own subscription from inside the callback. `OcEngineInventoryAccess`
  keeps enforcing non-negative amounts and capacity, but no longer writes `usedSpace` itself.
  Persisted inventory documents and wire rows are unchanged (they still carry the decimal
  amount string).
- Pipes are no longer chunk fields. `OcEngineChunk` lost its `pipes` list and
  `OcEngineApiChunk.getPipes()` is gone; a live pipe now hangs off the inventory whose output
  side it feeds (`OcEngineInventoryInstance.pipes`, an observable list, excluded from the
  inventory's `equals`/`hashCode`/`toString` because every pipe holds its output inventory —
  including the list would recurse). Pipe flow regeneration and `OcEngine.snapshot()`'s
  `pipe:<id>` render instructions now reach pipes by walking the inventories of the entities
  and buildings standing in each loaded chunk (new `OcEngineChunkAccess.pipesIn`), and the
  chunk LRU candidate test no longer treats pipes as chunk contents. No protocol or client
  changes.
- Projectile sprites are a quarter of their previous size. The five textured bullet SVGs in the
  test plugin have their `width`/`height` cut to one fourth (cannon-shell `16×32` → `4×8`,
  tank-shell `20×36` → `5×9`, sidearm-shell `12×28` → `3×7`, claw-swipe `32×32` → `8×8`,
  hellfire `24×28` → `6×7`) while their `viewBox` and artwork stay untouched, so the texture
  itself carries the new size. The client draws a bullet texture at its natural pixel size
  scaled by the camera zoom (`tileSize / BASE_TILE_PX`, 1:1 at zoom 1); it no longer hardcodes
  a bullet size and contains no per-type or per-instance special case. A bullet without a
  texture keeps the fallback marker and trail, scaled by the same camera factor.
- Bullets have a collision radius: `OcEngineBullet.size` (tiles, default 0.25; the test plugin's
  five bullet types and the engine's `creative-strike` set it explicitly to 0.25). Every bullet
  contact test now includes it — an entity is hit when the flight segment comes within
  `target radius + size`, a building footprint grows by `size`, and anti-bullet batteries reach
  `range + size`. The field stays server-side and is not part of the `bullets` wire rows.
- Bullets stop on their contact point and the hit settles on the next tick. When the swept
  segment first touches a hostile body or a building, the shell no longer runs on to the target
  centre: it stops at the first contact point (the segment's first intersection with the
  `target radius + size` circle, or the grown footprint boundary found by binary search) and
  reports that position in that tick's `bullets` frame. Damage, splash, the victim's death and
  the shell's removal are then resolved at the start of the next tick's bullet phase. A pending
  shell does not move, home, expire or get intercepted in between, and a victim that died
  or left the world before the settlement takes no second hit or splash. The splash stays centred
  on the step end the shell reached on its contact tick — the same impact point the old
  single-tick hit used — so splash geometry is unchanged. This replaces the first-step grace: a
  point-blank shot still shows the muzzle frame and the contact frame (two bullets frames) and
  still lands two ticks after firing, while any longer flight now lands one tick (100 ms) after
  the contact.
- The client no longer extrapolates bullets; it syncs them from the server samples only. Each
  `bullets` frame begins a 100 ms linear slide from the currently displayed position to the new
  server sample (rotation slides along the shortest arc), the same keyframe smoothing entities
  already use, with no prediction beyond the latest sample. The server's contact frame is
  therefore the shell's last reported position: the shell slides up to the victim's edge and
  disappears together with it on the settlement tick, so it is never drawn through or past the
  target. A freshly fired shell first appears at the muzzle and starts sliding when the next
  sample arrives (the display trails the server by one tick, like entities). The `bullets` row
  shape is unchanged — no new fields; `speed` is still sent but no longer used for drawing, and
  there is no per-type or per-instance client special case.
- Bullets now home on their target. Every turret shot — automatic acquisition and an explicit
  attack target alike — arms the shell with the resolved target, and each tick the shell turns
  toward the live target (updating its rotation, which the client renders) and steps up to its
  speed, landing on it when the flight segment touches the target's body radius. The hit sweep
  now uses the real segment flown this tick (it used to be reconstructed from the bullet's speed
  and heading, which breaks once a shell turns or steps short) and scores the aimed target
  alongside the bodies of the bullet's chunk, so contact across a chunk border still lands; a
  hostile body or building crossed first still blocks the shot. A shell whose armed target dies,
  is removed from the world, boards a carrier or leaves the dimension mid-flight is removed on
  its next step instead of flying on; only a shell that was never armed with a target (a
  same-camp explicit target or a manually staged shell) keeps flying straight along its last
  heading, and a shell fired at a non-hostile explicit target still never lands on an ally.
  Anti-bullet batteries are unchanged: an intercepted shell is removed immediately (and still
  never intercepts its owner's shells).
- A chase stops when its target enters weapon range. The stop distance
  is the reach of the attacker's longest-ranging turret
  (`OcEngineCombatSystem.chaseStopOf`, the `range` field or the derived
  lifespan x speed); an unarmed attacker keeps the old 0.75 tile close
  radius. The same figure expands a building's footprint for the
  contact test. Two combat tests gave their attackers an explicit short
  `range`, since the fixture shell's derived reach of 20 tiles now halts
  a chaser on the spot.
  The hold takes the ground into account too: a target inside the
  stop distance but behind impassable ground (no line of sight between
  the two tiles) does not hold the chase — it keeps rounding the
  obstacle until the ground is clear, then stops and fires. The
  distance-only hold parked a chaser behind a wall and it never
  path-found at all.
- A chase at a target beyond the planning radius (48 tiles) rounds the
  obstacle it wedges on. Such a goal got a straight one waypoint route
  ("march at it until it comes into range"); wedging did trigger a
  replan, but the replan saw the same far goal and handed back the same
  straight line — so a soldier ran into a lake and stood there for
  good. A wedged straight march now searches with A* towards a middle
  point on the line to the goal (at 3/4, 1/2 or 1/4 of the radius, the
  farthest walkable one the search reaches) and walks that detour to
  its end before planning again, so the straight shortcut cannot pull
  it back into the obstacle. No detour found keeps the straight march
  and its stall budget, as before.
- Chase routes replan sooner. The replan throttle for A* routes went
  from 20 to 5 ticks and a straight march counts as wedged after 3
  still ticks instead of 8; on top of that a progress check compares
  the distance to the goal every 6 moved ticks with the distance at the
  last check, and a stretch that closed less than one tile is replanned
  at once — the case the still-tick rule missed, a march sliding along
  an obstacle that moves every tick yet never rounds it.
- The portal flow bar slides instead of stepping. The server already
  pushed a `portal-update` on every flow change; the bar drew each
  sample as is, so it jumped a step per tick. The new `game/flow.ts`
  keeps a display value per gate and moves it from the previous sample
  to the new one over one tick, the way `interp.ts` does for positions;
  a repeated sample (the periodic re-send, the same row from the chunk
  view) does not restart the slide, and a bar sliding to full is drawn
  until it arrives.
- Spring Context 6.2.11 -> 7.0.11 in oc-engine, Gradle 8.14.8 -> 8.14.9, and the casts
  the newer generics made redundant removed across oc-engine, oc-server,
  oc-plugin-test and the FTP chunk dao.


- Every registered test-content type is its own class in the new
  `..oc.plugin.test.type` package (56 type classes plus `OcTestTypeContext`
  and `OcTestTypeResources`): one final class per type with a `create`
  factory, named by kind after the existing `OcTestTileTag` precedent
  (`OcTestSoldierEntity`, `OcTestCannonTurret`, `OcTestRoadTile`...).
  `OcTestContentFactory` keeps the entry points and the registration
  order (the registries are insertion ordered) and shrinks from 833 to
  488 lines; its `*_KEY` constants stay as aliases of the type classes'
  `KEY`, so no other file changes. Values, textures and language keys
  are moved verbatim.
- The oc-server-api daos no longer raise "Spring Data repository method"
  inspection errors in the IDE. The daos are not Spring Data repositories —
  each is implemented by hand on `MongoTemplate` and wired as a plain bean
  — but the hand-written `findBy..` queries sat on an interface extending
  `CrudRepository`, so the Spring inspection read them as derived queries
  and judged them against that contract (two warnings per query, eight
  queries). Each query set now lives on a sibling `..Queries` interface no
  Spring Data type is in sight of, and the dao extends both; callers, the
  implementations and the generic `CrudRepository` use keep their types.
  Nothing changes at run time — the runtime log never carried the warnings.

### Fixed
- The gate flow test asserts the gate's configured rate. It still
  expected `20 - 5` after the rate went to 10, and could not run at the
  time because the engine did not compile.

### Added
- Placed portals (the built gate) are selectable: the click hits entities
  first, then portals, then buildings; a selected portal shows its name,
  destination and flow in the panel and takes no orders. Double-click
  selection now covers buildings too.
- Placed portals (the built gate) persist: type, dimension, anchor,
  destination link and flow are saved to `ocServerApiPortal` with the
  same snapshot pipeline as entities and buildings, and stood back up at
  boot (idempotent; an unpaired gate returns to the pairing queue). A
  gate site that completed into nothing — the state every restart used to
  leave behind — is repaired at boot: the leftover site body is lifted,
  the gate re-minted on its anchor, the building document removed; a site
  whose ground the placement rule refuses is left as a building.
- `enter-portal`: right-clicking a portal (or a portal-carrying unit)
  sends the selected entities to it. Each walks to a free tile round the
  gate (spread over different tiles), then goes through its first portal;
  a gate short of flow waits for the recharge instead of failing, a gate
  without a destination ends the order as `failed`, and one that never
  recharges ends as `timeout`. The order shows its state on
  `order-update`, nothing fails silently. The gate is addressed as
  `portalId` (`componentId` names the same slot, as on `PORTAL`).
- Selected turreted units draw their turret range as a thin ring, from
  the registry's `turretRange` (bullet lifespan x speed, the widest turret
  of the type; absent on types without a turret).
- Move, attack-move and attack orders carry `append`: plain right-click
  interrupts, Shift+right-click queues. `append` false clears the mover's
  current and pending move / attack-move / attack orders (the chase's
  implicit route included) and leaves every other order and the pause
  flag alone; `append` true offers to the tail as before.

### Fixed
- A recipe picked on a factory or a builder runs. A produce or train
  command answered 200 and then nothing: the order reached a queue no
  system advanced. It now becomes the factory's current order and the
  output lands in the owner's inventory (covered end to end for produce
  and train). The ground, material and footprint checks for a build stay
  at the command and answer 400 with the reason.
- Queue commands reach component queues: `pause-orders`, `resume-orders`
  and `cancel-orders` take an optional `componentId` (a factory's or a
  builder arm's queue; cancelling a started build refunds and lifts the
  site), the host may be a building, and `GET /private/oc/orders` answers
  for a building host with the entity-host shape.
- `order-update` carries the queue's pending count.
- The pause reaches the client. It was only stamped on a running current
  order, so an empty or still-queued paused queue read as not paused and
  every pending order said `false` while frozen; the flag is the queue's
  and now rides the queue (`paused` on the snapshot and on the frame),
  and a pause or resume pushes a frame instead of waiting for the queue
  to move.
- Placed gates stand up after the content is registered, on the first
  tick that finds a portal type. The restore ran during boot, before a
  launcher installs its plugin, and skipped every document ("the portal
  type is not registered").
- The opening gate pair is not minted twice. Gates persist now, so the
  pair survives a restart, but the opening task's "placed" flag was
  process memory and minted a second pair on the same deterministic
  sites at every restart; any standing gate now counts as placed.
- Factory orders reach the panel: `order-update` frames with
  `hostKind:"factory"` were dropped whole, build orders were overwritten
  by the 250 ms poll of the entity's own queue (component snapshots are
  now stored apart), a building's factory component id could not be
  resolved so its produce/train buttons did nothing, a site under
  construction read as idle, and the construction flag is read from
  `isBuilding` or `building`.
### Added
- The dev launcher writes a log file: every line the merged process logs
  is mirrored into `logs/<yyyy-MM-dd_HH-mm-ss>.log` next to the launcher
  (one file per launch, a same-second relaunch gets a suffix; `-Doc.log.dir`
  moves the directory, `-Doc.log.file` fixes the name). The file is opened
  by the logging system before the context boots, so a failed start —
  MongoDB or FTP down — leaves its stack traces on disk. `logs/` and
  `*.log` are ignored.
### Added
- Portal flow bars. An instance carrying portal components shows one
  yellow bar per portal below its health and shield bars, empty when the
  flow is spent and not drawn while full. Rows carry `portals: [{id,
  flow, maxFlow}]`, and a placed portal (the built gate, a world object
  without a host) reports its flow on `portal-update` frames. Flow is
  quantized to a twentieth of the capacity (at least one unit), so a
  recharging portal only crosses a step about twice a second at the
  content's rate, and every placed portal is re-sent whole each 20 scans
  so a missed frame heals.
- Double-clicking a unit selects every unit of the same type on screen
  (same dimension, owned by the player); double-clicking a building or
  empty ground keeps its single-click behaviour.

### Changed
- Attack orders pathfind. A chase and a building assault used to step in
  a straight line through the movement step primitive and stopped in
  front of whatever stood between; they now hold an implicit move order
  and hand every marching tick to the movement system, so they get the
  same waypoints, turning-before-advancing, braking and collision
  resolution as a move. The route is an A* one when the target has no
  line of sight within 48 tiles (replanned at most every 20 ticks, or
  after 8 stuck ticks), a straight march otherwise; a target more than
  48 tiles away is marched at directly first. The old stall budget (600
  ticks) and the order timeout end a chase that cannot get through. The
  chaser still holds at 0.75 tiles from the target, not at weapon range.
- A turret without a texture of its own is no longer drawn: only the
  tank's and the gun post's turrets render (`TURRET_VISIBLE_TYPES`). The
  player's sidearm, the hellfire and the zombie claw still fire, they
  are just invisible. The two that render are still vector-drawn — the
  `tank-turret.svg` and `turret-post-turret.svg` files have no delivery
  path yet.

### Changed
- Unit positions are no longer simulated on the client and the
  `movement` frame is gone. A unit whose quantized position or facing
  changed joins the `entity-changed` frame's `ids` like any other detail
  change, and the client pulls the rows — in batches, through the new
  `GET /public/oc/entity?ids=..` form (up to 256 ids, request order kept,
  dead ids omitted, rows read from the tick thread's last whole scan).
  `interp.ts` stays the single place positions are written and now
  writes the server row straight through: the kinematic prediction, the
  calibration window, the velocity estimate and the delta/row trust
  guard are all removed. The display shows the server's 100 ms steps as
  they are, on purpose, as a baseline before any smoothing returns.
- Rows that arrive out of order are dropped by request issue time: a
  poll response that left before a batch pull no longer drags units back
  one tick when it lands late.
- `interp.ts` slides instead of snapping: every server row is a keyframe
  and the display moves from the previous one to it in a straight line at
  constant speed over one server tick (facing along the shortest arc). A
  jump over 12 tiles and a unit's first sample still land directly, and a
  repeated row for the same position does not restart the slide.
- A walking unit heads for its waypoint before it advances. The body
  used to turn and step on the same tick, so at a third of a circle per
  tick the turn was over before it could be seen; a tick that still ends
  more than 2° short of the heading now only turns. A type without a
  turn rate walks the way it faces as before, and the turret is not part
  of this.
- The tank hull turns a full circle in two seconds (`rotationSpeed`
  1/20 circle per tick; it was a third of a circle per tick).
- Every turret (gun post, tank cannon, player sidearm, hellfire, zombie
  claw) turns a full circle in one second (`rotationSpeed` 1/10 circle
  per tick).

### Fixed
- A placed portal recharges. The regeneration system only refilled the
  portals mounted on entities and buildings, so a built gate spent its
  flow on the first unit it sent and never got it back until a restart.
- A killed unit now leaves the client. Every periodic check is a set,
  not an add: the 250 ms entity poll answers with the complete id set of
  the covered chunks (building rows ride on `GET /public/oc/entities`
  after the entity rows, same shape as the `entityViewById` fallback),
  and the client drops every local entity and building that is absent
  from it — selected set, interpolators and order snapshots included.
  The `entity-changed` frame's `removed` list is still consumed, and a
  removal is settled only after a full engine scan, so a unit crossing a
  chunk border is neither reported as removed nor has its document
  deleted. Removals beyond 256 per frame carry over to the next cycle
  instead of being dropped. The set is keyed by dimension and chunk
  coordinates: an identity-keyed table answered an empty set for every
  chunk (a reader's chunk handle is not the scanned instance), which
  under set semantics would have deleted the whole world on the client.
- A command no longer answers 500 while chunks are restoring. The
  entity lookup behind ownership checks walked the live loaded-chunk
  tables of the tick thread; it restarts on a concurrent modification
  instead (read-only, idempotent).
- Warehouse, furnace and gate buildings can be built again. A build site
  was instantiated in the builder's chunk rather than at the order's
  destination (wrapping its anchor onto another tile and silently
  overwriting the building standing there), a 2x2 footprint only
  reserved its anchor tile, and a dropped order produced no feedback at
  all. The site now lands in the destination's own chunk, the whole
  footprint reserves its tiles (replacing any of them tears the
  building down), and a BUILD command is checked up front — missing
  inputs, unbuildable ground or an occupied footprint answer 400 with a
  description.
- The gate build recipe is registered. It was never added to the
  registry, its site texture path threw during content registration and
  its language pack entries were missing. Cost stays 20 iron ingots +
  20 iron ore, and the gate site reserves 2x2.
- Body and turret facing interpolate. The client replays the server's
  `rotateToward` from the registry's `rotationSpeed` (shortest-arc
  uniform lerp as the fallback), for the chassis and the turret alike.
- Tank and turret-post turrets are drawn again, and the 250 ms poll now
  carries `team`, `turretRotation`, `maxHealth`, `maxShield` and
  `isBuilding` into the local state — the poll is the main channel and
  dropped all of them, which is why turrets, translucent sites, team
  rings and bars could never show.
- The build beams and the translucent site show for every builder in
  view: order snapshots were only refreshed for the selected entity and
  `hostKind:"builder"` frames were discarded. A builder frame's `hostId`
  is now the builder entity id (it was the builder arm component's).

### Added
- Units and buildings show a health bar when not at full health and a
  shield bar when not at full shield, health above shield, below the
  body. A site under construction (full health and shield) shows none.
- The selection ring takes the owner's team colour instead of the theme
  accent; building rows carry `team` for it (a building type has no
  team, so an owned building's `neutral` row resolves through its owner).
- Unit-to-building collision: buildings never move, the unit takes the
  whole overlap push, footprints are impassable to pathing, a static
  unit is pushed out of a site placed under it, and a destination inside
  a building drops the order on the tick it is promoted instead of
  stalling for 600 ticks.

### Changed
- Units and turrets move and turn at a third of their former speed,
  factories produce at a third of the rate (`tickStride` 3, training
  included). Acceleration and deceleration are unchanged.
- Buildable ground is still grass only; an attempt elsewhere is now
  rejected with a description instead of silently doing nothing.

### Fixed
- The movement display no longer overshoots and flies back. Two client
  artifacts stacked on top of server stalls: two server positions arriving
  a few milliseconds apart (an event frame and a REST snapshot colliding,
  or a stalled burst flushing at once) divided a small displacement by a
  near-zero interval and estimated hundreds of tiles per second of
  velocity, whose extrapolation flung the display past the destination
  until the next sample eased it back; and a slow REST round ingested
  seconds-old positions after newer ones, dragging the display backward.
  Velocity estimates are now clamped to just above the fastest legitimate
  unit, and a chunk snapshot that took longer than 800 ms to arrive is
  discarded (the next round re-covers it).
- The selected unit's route line is no longer dependent on the event
  bus. The dashes read the order snapshot, whose only feed was the
  `order-update` frame stream — a client that reconnects (or gets
  disconnected by the slow-sender guard) misses frames and selects a
  walking unit to no route. The 250 ms entity poll now also refreshes
  the order snapshots of the selected entities (TTL-gated, one request
  per 1.5 s at most), so selecting a unit shows its destination line
  within a second and a half no matter what the socket is doing.
- The slow-sender disconnect now grants six seconds instead of one: ten
  skipped pushes (~1 s) cut off live browser tabs that pause for a
  garbage collection or a long main-thread render block, and the user's
  session kept being disconnected mid-play. Sixty skipped rounds still
  cut a genuinely dead TCP link.
- The view follows the player through a portal. The client only read the
  avatar's dimension once on entering the world and the event bus is
  subscribed to the viewed dimension, so after a crossing the body's frames
  in the new dimension never arrived and the screen stayed at the gate
  while the server had already moved the player (the "stuck after entering
  the portal" report). A 1 s poll of `/player/entity` now switches the
  view when the avatar's dimension changes, centers on it and selects it
  again: the dimension switch clears the selection, which is why the
  engineer could not be commanded after coming back from hell.
- Chunks the engine loads on its own are restored too: a chunk entered
  through a move, a path or a spawn (hell around the gate) was never
  requested through the chunk endpoint, so its documents stayed unloaded
  until something else touched the chunk. A per-tick scan queues such
  chunks for restore at one full-price load per tick.
- A replaced document is deleted only once its successor is stored: the
  save pass dropped the old document before the new one was written, and
  a pass that failed in between lost the unit for good.
- The save pass no longer freezes the simulation. It used to share the
  tick thread: every 30 s it wrote ~250 dirty documents to Mongo one by
  one and re-archived every loaded chunk's tiles over FTP (up to 8 serial
  FTP commands × 256 chunks), freezing the engine for tens of seconds so
  clients saw the world hang and then snap forward. The persistence pass
  moved to a dedicated save thread (`oc-server-save`), and the dirty map
  stayed the tick thread's own container: the save thread reads it as an
  immutable snapshot every interval and re-saves idempotently, so a
  payload a tick filed is carried by every later snapshot until Mongo
  holds it — dropping batches (which silently lost a restored host's
  forced document and a static avatar's last state) is gone by design.
  The FTP half re-archives only the chunks whose tile indices changed
  since the last archive — an untouched world costs zero FTP commands.
- Websocket pushes leave the tick thread too. Frames are serialized and
  enqueued to a small bounded sender pool, so one slow client's TCP
  backpressure parks a sender thread and drops frames past the queue cap
  instead of stalling the tick and every other player's pushes. A failed
  send closes and removes the dead session, a session whose previous send
  is still in flight is skipped for that round, and ten consecutive
  skipped rounds disconnect the wedged link.
- Entity-update frames carry 512 change lines (previously 128): ~250
  simultaneously moving units produce ~250 merged lines per tick, so the
  old cap pushed each unit's position at roughly half the tick rate.
- A failed chunk restore backs off instead of retrying at full price: the
  failure count doubles the retry delay from 10 ticks to a 600 tick cap,
  the whole restore pipeline (including the grounding site loads) spends
  at most one FTP+Mongo read per tick, and a failed grounding site load
  is re-parked with the same backoff instead of dropped.
- Restored hosts land their document promptly. A restored unit or building
  only re-saved on its next change, so a host at rest (a garrison, a
  turret post) never wrote its replacement document and the document it
  consumed stayed forever — every reload re-minted from the stale
  document and the population doubled across cycles (soldiers 82→164,
  turret posts 11→22, two documents at the same coordinates). The restore
  now force-saves every minted host on the next tick, skips a document
  whose id/type/tile already matches a standing body instead of minting a
  twin, and the delete pass tries every registration of a consumed
  document instead of giving up on the first dead one.
- A re-grounding consumes the stale avatar document: the avatar is never
  instance-restored, so the previous body's document used to survive
  every restart-plus-re-grounding and the player documents grew by one
  each time (2→3).
- The save thread no longer walks the engine's live chunk collection.
  Moving the persistence pass to its own thread left it iterating
  `OcEngineDimension.getLoadedChunks()` — the live `LinkedHashMap` view
  the tick thread mutates inside `engine.tick` (loads and LRU evictions)
  — and a pass died with a `ConcurrentModificationException` mid-walk,
  losing the whole save interval. The tick scan now re-publishes an
  immutable loaded-chunk snapshot the save thread walks instead; the
  removal-key drain removes per element (a bulk copy-then-clear could
  swallow a key filed mid-drain, and a lost key never deletes its
  document); the ownership-claim release decision moved to the tick
  thread because it needs a live-world walk; and a save pass with no
  staged batch reads the dirty map as a snapshot instead of draining it.
  A two-thread stress test (tick side churning chunks, save side
  consuming) asserts every save pass runs to completion.
- The entity registry now carries each type's movement kinematics
  (maxSpeed and the acceleration/deceleration ramps, in tiles per tick)
  on its entity entries; building/item/recipe/portal kinds answer null.
  The client's movement prediction replays the server's kinematic model
  from these values.
- The web client's entity interpolation graduated from pure position
  extrapolation to model-assisted prediction: with the registry's
  kinematics and a current move order the client integrates the server's
  movement model locally (desired speed, acceleration ramps, arrival
  radius all mirrored) and reconciles against every server sample —
  errors beyond 12 tiles snap hard and drop the prediction target,
  otherwise the prediction converges halfway each 100 ms sample. Without
  kinematics, without an order, or after a snap it falls back to the old
  observation-only extrapolation, which is kept intact.
- Move orders can no longer wedge forever at an obstacle edge. The
  strict stall counter (600 ticks without an epsilon improvement)
  reset itself on every micro gain, and a walk trapped against an
  obstacle corner oscillates precisely with such gains — the order sat
  at 33% forever and the serial queue behind it never moved. A second,
  jitter-proof backstop now demands half a tile of real goal closure per
  1200 ticks; the oscillation cannot reset it, and the order dies with
  the same failed-order semantics. Covered by engine tests for both the
  slide trap and a degenerately slow honest walk (the strict counter's
  blind spot).
- Move commands whose goal is provably unreachable are now rejected at
  command time instead of queueing a doomed route. A budgeted A* probe
  from the entity's tile reuses the planner's own search and answers
  three-valued: reachable (accept), sealed (the probe exhausted the
  goal's whole connected region — provable unreachability, refused with
  the shared 400 contract so the client shows the failure), or
  inconclusive (the budget ran out with the region still open — accepted,
  because a false rejection on a long legitimate detour is the worse
  failure and the movement windows handle a genuinely doomed walk). The
  probe is bounded (8192 expansions, sub-millisecond) and runs on the
  REST thread, never on the engine thread.
- The restore bookkeeping is keyed by chunk coordinates, fixing an
  infinite re-restore loop that minted 31 entities per tick forever on
  the pinned origin chunk (and ate its 36 ancient documents in the
  consume/delete churn). The loop came from two stacked defects: the
  restore dedupe kept a pending consumption registration alive after the
  minted body died, which blocked every reload (the previous fix), and
  the restore bookkeeping sets were keyed by chunk INSTANCE while
  `OcEngineChunk` is a mutable `@Data` type whose hashCode changes as
  entities come and go — once the re-mint unlocked the entity churn, the
  set membership silently broke and the sweep re-staged the origin chunk
  every tick. Both sets are now coordinate-keyed
  ("dimensionId:x:y", per process), the completion mark lands before the
  restore summary log, and "needs restore" depends only on that
  membership — never on document state, which persists forever by
  design.
- A chunk restore no longer loses bodies whose consumed document was
  never replaced. The restore's dedupe kept a per-document registration
  ("this document was consumed by that fresh body") — but the fresh body
  can die (chunk eviction, a server stop) before its replacement
  document ever lands, and the registration then blocked every later
  reload of that chunk silently: the entity was gone from the world
  while its stale document sat in Mongo, and the partial-restore pattern
  (only the documents whose forced save had already completed came back)
  matched the reported field observations exactly. The dedupe now checks
  liveness — a registration whose body is dead is cleared and the
  document restores a fresh body — consumption registers only after the
  body is fully stood (a mid-restore throw no longer marks the document
  consumed for deletion), and every restored chunk logs an
  entities/buildings/skipped summary so a partial restore is visible
  instead of silent.
- The movement sync channel became Minecraft-style incremental packets.
  Per cycle the server pushes one `{"event":"movement","d":[[id,dx,dy,dr],...]}`
  frame: quantized position/rotation deltas (3/4 decimals, rotation
  wrapped the short way across the 0/1 boundary) against a global
  pre-push baseline. Entities whose deltas quantize to zero are not in
  the frame at all — no movement, no traffic — and pure health/shield
  changes reclassified to the detail channel (pulled per id via
  entity-changed) instead of streaming on movement rows. The
  entity-update frame retired entirely: removals now ride
  entity-changed's `removed` list, building placements/damage ride its
  id list (the entity projection resolves buildings too), and the client
  interpolates deltas by applying them to the known entity and feeding
  the prediction/calibration as before. The client display layer dropped
  its exponential approach for linear motion: predicted units render at
  the corrected prediction position (calibration errors converge
  linearly over 200 ms, hard snap beyond 12 tiles), and fallback units
  glide at constant speed between the two server samples (duration =
  actual sample interval, clamped 100-300 ms). The movement baseline is
  global, not per client session — a missed movement frame leaves the
  client exactly one delta behind, and the 250 ms full-row verification
  heals it.
- The verification rows stopped fighting the delta stream. A full-row
  sample is generated server-side *before* the latest movement deltas,
  so ingesting it verbatim dragged a delta-advanced position backward
  and the next deltas pulled it forward again — a ±1 tile sawtooth the
  display layer passed straight through once the exponential approach
  was gone. Two changes: entities that received a movement delta within
  the last 500 ms only take a verification row's position when it
  disagrees by more than 3 tiles (real desync; otherwise the row still
  updates health/shield/details), and the prediction's calibration no
  longer re-anchors with a jump — the corrected target is chased at
  30% per frame, so the 1-tile staircase of server samples reads as an
  80 ms invisible glide.
- The entity-changed id channel stopped dropping building ids on both
  ends. The server's by-id endpoint only resolved entities, so every
  building notification (a transfer debiting the smelter's floor, a
  newly raised building, battle damage) fetched a 404 and the client
  never learned the change — the transfer receiver updated, the sender
  did not; a fresh building stayed off the map until its chunk was
  refetched. The endpoint now falls back to the building projection
  (width/height on the wire behind a shared marker view; the building
  document DTO itself is untouched — it doubles as the Mongo document),
  and the client's fetch scheduler no longer filters ids to entities:
  applyChange routes building rows into the building table by the
  width field the projection carries.
- The entity sync channel split by change frequency. The entity-update
  rows streamed the four component detail slots (factory/carrier/
  inventories/builder) on every tick for every moving unit — the bulk of
  a 45-90 KB frame — although details are low-frequency state. The rows
  now carry movement/scalar fields only (id, type, position, rotation,
  radius, health, shield; building rows keep their slots), and a new
  `entity-changed` frame carries the ids whose detail fields changed
  during the cycle (the tracker's per-tick diff distinguishes detail
  changes from position-only ones; capped at 256 ids per frame, the
  overflow re-reports next cycle). Clients pull the full projection per
  id from the new GET /public/oc/entity endpoint (same wire shape the
  old rows carried, across all loaded dimensions, 404 when gone) —
  event-driven, no TTL, no cache: unknown ids are ignored, in-flight ids
  deduplicated, fetches capped at 8 concurrent. Order snapshots swapped
  their TTL cache for a fixed-period verification (250 ms per round,
  unconditional re-fetch of selected entities, in-flight dedup kept):
  the snapshot map is a mirror fed by frames plus verification, not a
  cache. Details of entities neither in view nor selected no longer
  refresh automatically — that is the intended scope of the verification.
- Entity types gained a turning rate. `rotationSpeed` (circles per tick,
  1.0 = a full 360 degree turn in one tick, default 1.0) on entity and
  turret types integrates the facing towards its target instead of
  snapping: the walking facing, the load/board displacement facing and
  the turret barrel tracking all advance at most one rotationSpeed step
  per tick (with correct wrapping across the 0/1 boundary), so any
  up-to-one-circle turn still completes inside one tick at the default
  (backwards compatible) while a smaller rate turns over time. Bullets
  keep their instant launch direction. The registry entity entries
  carry the value for future client-side facing interpolation.
- Construction became a visible site: paying a build order now
  instantiates the building body immediately as a translucent
  under-construction site (full health, occupies the footprint, cannot be
  operated or regenerated — only destruction removes it, and a second
  order pointed at the same footprint now fails at the start gate instead
  of stacking a second body). Completion promotes the site in place; a
  site destroyed mid-build fails the order with the materials sunk. The
  builder faces the footprint centre at its configured turning rate, the
  entity/building wire rows carry `isBuilding` (the client renders sites
  translucent), and a construction document restores complete after a
  restart. New player commands pause, resume and cancel an entity's
  whole order queue (build cancel refunds the paid inputs and demolishes
  the site; production needs no refund — its payment is atomic per
  batch), and the order summaries carry the queue's paused state.
- Recipe registry entries now carry their family tag (`produce`/`train`/
  `build`) and their input rows (item key + exact amount string), so the
  client's pickers filter precisely and can show recipe costs — the
  server previously described a category field it never actually sent,
  and every recipe leaked into every picker.
- One login sequence mints at most one player body. Every private
  endpoint re-resolves the record through `currentPlayer`, whose opening
  base staging ran on two separate entries (the profile's lazy creation
  and the entity view two seconds later) with only a weak in-flight lock
  between them: once a parked spawn attempt completed, a second entry
  staged another spawn, and a body whose ownership claim had been lost
  passed every "already have one" check unclaimed — the world ended up
  with two bodies (one at the base, one out in the field), both claimed
  and both persisted. The mint now holds its lock across the grounding
  handshake, re-binds a live body the record names instead of minting a
  twin (on the tick thread at mint time, and at login resolution in the
  player service), and a two-login regression test pins one body and one
  document per sequence.
- Chunk restore reads stop listing the FTP directory three times per
  archive. `FtpTemplate.getFile` probes a path by listing its whole
  parent directory, so one chunk restore paid three full directory
  listings plus the retrieves — and the restore budget allows one full
  restore per tick, so the whole simulation slowed to the price of one
  restore: units crossed the map at one tile per several seconds (the
  movement type says one tile per tick; the ticks themselves were
  seconds apart). `OcServerFtpChunkDao` now keeps an in-memory index of
  the archive tree (one root listing plus one listing per dimension
  directory, built at boot), `exists`/`find` answer from the index and a
  hit retrieves only the bytes, writes file the triple into the index,
  and any FTP failure or reconnected session invalidates it so the next
  read re-lists before trusting it. A chunk restore is down to one
  retrieve plus the two Mongo range queries, and the tick is back to
  milliseconds.
- A `chunk` frame that arrives for a chunk the client already holds as
  ready triggers a refetch of that chunk instead of being ignored.
- Moving keeps a unit its owner's. The persistence pass released the
  ownership claims on every removal key, and a chunk crossing or a portal
  passage books the same key for a body that is still alive elsewhere.
  Trained units re-claimed themselves through their issuer; the avatar has
  none, so after one portal crossing the player's own body answered every
  command with `403 ... does not belong to player`. Claims now follow a
  body out of the world only when the body is really gone.
- Restarts no longer thin out or double a garrison. Two restore defects
  canceled out visibly until owners were persisted: the restore kept only
  one unit per type per tile, so every stack of trained units (they spawn
  on the same few tiles by their factory) lost all but one on each restart;
  and the re-minted instances were re-saved under new ids while the
  consumed documents stayed, so each restart also re-restored the previous
  generation. Units now restore by document identity, and the consumed
  documents are deleted one save pass after their replacements are written.
- The avatar checks read the entity type: a restored garrison is claimed
  for its player too, so "does this player own an entity" stopped meaning
  "has a body" (the player was never re-grounded and `/player/entity`
  answered with a tank). Buildings without an inventory (a turret post)
  record their owner as well.
- Portals draw their texture: the registry endpoint gained the `portal`
  kind (texture links for `OcEngineApiPortal` entries) and the client draws
  the gate's `gate-portal.svg` over its 2×2 footprint, falling back to the
  ring marker while the texture is unavailable.
- Hell tiles: the underworld recolor now covers every tile. It used to
  swap only water/sand/grass and leave forest, hill and rock in their
  surface colors, and since hell is mostly woodland the dimension read as
  green. Forest is charred crimson, hill dark basalt, rock blackened.
- Units keep their owner across a restart: the entity document carries
  `ownerId` and a restored unit is re-claimed for it. Before, every trained
  unit went back to nobody's after a restart and answered every command
  with `403 ... does not belong to player`.
- Entering the world follows the player's dimension: the view opens where
  the avatar is (a player who logged out in hell used to land on the
  surface, with the camera parked at the origin far from everything).
- Client sync: an entity that changes dimension or jumps more than 12
  tiles between two server positions (a portal crossing, a re-grounding)
  snaps its displayed position and drops the velocity estimate instead of
  easing over from the other dimension's coordinates; and the 250 ms entity
  poll now covers every chunk in the viewport (up to 3×3) rather than only
  the camera's center chunk, so units in neighboring chunks move as
  smoothly as the ones in the middle.
- Player-built buildings are owned by their builder: the BUILD command
  anchors an ownership claim on the site, the tick the building stands
  claims its inventories, and the claim persists as `ownerId` on the
  building document so a restored building answers the TRANSFER/LOAD source
  gates again. Before, the smelter a player raised was nobody's and its
  ingots could neither be taken out nor fed to a turret.
- Re-grounding after a restart no longer loses the player: the "base is
  still there" check now requires the persisted avatar id to resolve to a
  live **player** body (instance ids are one engine wide sequence shared
  with components and bullets, so a stale id used to land on somebody's
  restored tank and the avatar was never respawned); the grounding task
  waits for its site chunk to be loaded and restored (scheduler-thread
  handshake) and reuses the warehouse already standing on the site instead
  of stacking a twin with fresh supplies; and the player record's `entityId`
  follows the live avatar, so `/private/oc/player/entity` stops pointing at
  a stranger's unit.
 into the client building map on
  every fetch, so the opening warehouse and anything built while the client was
  away render and select correctly regardless of entity-update frames.
- Gradle housekeeping: `osftp-library` is a plain `java-library` now (the Boot
  plugin is dropped, the 3.5.6 Boot BOM is imported explicitly, module-path
  inference is on and the description is corrected), `oc-googology-library`
  resolves from Maven Central again like every sibling, and the READMEs match
  the live project list (no nonexistent `oc-client` or `calc` task;
  `oc-plugin-test` is documented).
- OSC admin shield: only the room owner may remove or mute an admin
  (`403 Only the room owner can remove/mute admins`); admins still moderate
  plain members and everyone may still leave on their own. Promoting and
  revoking admins was already owner-only. Covered by `OscServerModerationTest`.
- OSC member panel: admin status and mute state are now read correctly while
  the member panel is the active view (the moderation buttons used to vanish
  there), member operations (mute/unmute/kick/nickname/grant or revoke admin)
  run from the panel and keep it open, and closing the panel returns to the
  room chat instead of an empty page. No new UI strings; the server messages
  arrive through the `description` header.
- The world page no longer treats the player profile id (the OSA user id) as
  the avatar entity id: it reads `entityId` from `/private/oc/player/entity`
  instead, so entering or reloading `#/oc/world` centers the camera on the
  avatar. Before, the camera was left at the origin, far from the base, which
  looked like a black (unloaded) map until the locate button was pressed.
- Debug-mode command toasts translate the command type again (`移动：发送 1
  条，受理 1 条` instead of the raw wire name `move`); the label lookup
  pointed at a key path outside the plugin's `oc.` namespace. BUILD now
  reports its flow like the other commands and `portal` has a label.

### Added
- Fortress recipes in `oc-plugin-test`: `build-iron-mine` (2 ingots →
  iron mine), `build-turret-post` (10 ingots → turret post) on both builder
  arms, and `train-soldier` (3 ingots → soldier) on the smelter assembler.
  The mine is priced in ingots on purpose: ore only comes out of mines, so
  a mine priced in ore locked the economy for good once the opening ore was
  smelted. Registered in the recipe registries (the factory built them but
  never registered them), with a registration test.
 pulls its entities and
  buildings back out of Mongo (type/position/rotation/health/shield and
  the full untruncated inventory contents), so roaming past the streaming
  budget no longer dissolves the opening base. Player avatars stay on the
  provisioning path; unregistered types skip with a warning.
- A debug/normal toast mode: the F3 overlay gains a persisted toggle, and
  diagnostic toasts (order dropped, command sent/accepted flow) go
  through a debug-only channel that stays silent in normal mode.
- Command-time input pre-checks: PRODUCE and BUILD translate now reject
  with `400 insufficient inputs for <recipe>: <item x<shortfall>>` before
  the order enters any queue, so ordering without materials answers with
  the exact shortfall instead of a silently stalled order.
- Undetected order drops are visible: the order-frame scan classifies a
  cleared current order as `dropped` when the remaining work exceeds one
  executor tick's gain bound (completion paths always finish inside the
  clearing tick, so the bound keeps normal `done` frames intact), and the
  client toasts it per unit. Movement-family orders (move, attack-move,
  attack) exempt from the bound: a march's arrival tick consumes several
  waypoints and clears in the same breath, so every arrival misread as
  dropped — the owner's report, now fixed.
- Trained units are owned: the engine stamps the issuing player on every
  trained spawn and the server claims the unit on its first add frame —
  previously a freshly trained engineer answered 403 to every command,
  making the whole training path unusable.
- The gate portal admits the whole player faction: every player-faction
  body carries the crew tag now (previously only the base truck did, so
  the player's own units were locked out of hell).
- A full production loop for the army: the warehouse assembler trains the
  player and the new builder unit (train-engineer: iron ore x5), the
  smelter (now buildable through the new build-smelter recipe, iron ore
  x10) smelts ore and assembles tanks (train-tank: iron ingots x10), and
  the tank entity finally carries the player faction so its cannon fights
  for the player. All new recipes carry zh-CN/en-US language pack entries.
- Inventory drag-transfer now accepts buildings as the drop target: the
  canvas drop falls back from the entity hit to the building hit, so the
  player can throw ore back into the warehouse floor (the reverse of the
  warehouse-to-unit drag), with dedicated miss/no-target hints.
- The selection panel's order line reads the live order snapshot: order
  type label (move/attack/produce/train/build/board/...), state, progress
  percent while running, and a queued count (`+N`) — plus a new `dropped`
  order state (debug-mode warning toast, deduplicated per unit) so silent
  drops are visible.
- Building rows now carry component summaries end to end (`factory` with the
  component id / batch / running recipe, `inventories` with items truncated
  at 8 per floor), so the selection panel renders working produce/train and
  inventory-drag sections for selected buildings: `factory.id` rides
  PRODUCE/TRAIN as `componentId`, and dragging a stock-floor entry onto a
  friendly unit on the canvas issues TRANSFER from the warehouse floor.
  Building rows on the wire, the client building map, and the panel sections
  are shape-aligned (details nullable for servers without the feature).
- Placed portals are exposed end to end: chunk views carry a `portals`
  array, the event bus broadcasts `portal-update` frames (add/set/remove
  with the destination reference), and the client tracks them in a portal
  map with ground rendering and radar dots.
- Building payloads carry component summaries (factory batch/recipe,
  inventory floor items truncated at 8) so the selection panel renders
  produce/inventory sections for buildings too.

### Added
- Terrain generation rewritten as a multi-noise height map: three blended
  value-noise layers (base 0.012 / mid 0.03 / detail 0.08, weights
  0.55/0.30/0.15) produce a seed-robust elevation field banded by sea level
  into water / sand / grass-forest / hill / rock, with a variety-bit noise
  concatenation picking between candidate tiles inside a band. Tiles carry
  generation metadata now (`spawnHeightMin`/`spawnHeightMax` band and
  `spawnDimensionNames`), the origin blend targets mid-grass so the opening
  base and portal sites stay placeable, and measured land share is >= 90%
  per seed (the owner's Minecraft-style height-map proposal).

### Changed
- The `oc-plugin-test` entity templates move at one third of their previous
  max speed (base truck 2/3, builder 1/3, soldier 1/3, tank 1/3, zombie 1/3,
  demon 2/3, hellhound 4/3 tiles per tick), keeping their relative pace.
- Chunk archives are generation-stamped on top of the seed stamp: the meta
  records the generator version and loading invalidates archives whose
  seed or generation does not match the live engine, regenerating and
  overwriting them (generation 2 opens the height-map era; generation 3
  retires the mirrored-terrain archives the transposed apply window
  wrote — see below).
- The FTP tile palette is bound to the live dimension generator's tile
  objects after content registration: the construction-time palette held
  value copies of a throwaway generator, so the plugins' tile-tag
  enrichment (buildable) never reached archives served from FTP and every
  build order on restored ground was silently dropped by the ground gate.

### Fixed
- Chunk archive replay transposed the tile array (`i/WIDTH, i%WIDTH`
  against the codec's row-major `i = y*WIDTH + x` contract), so restored
  chunks were diagonally mirrored relative to the live view - a second,
  structural source of the owner's torn-map-at-chunk-boundaries report.
  Worse, the save pass then encoded those mirrored live tiles back, so a
  generation-2 window of archives holds mirrored terrain outright; the
  client and the engine stayed consistent per chunk while both disagreed
  with freshly generated neighbours (seams) and with the build gate's
  ground tags. Generation 3 regenerates the whole window.
- The FTP palette mirror rebuilt tiles without their generation metadata,
  so archives restored through it failed the value equality the fresh
  generator tiles carry; the palette now sources from the generator's own
  spawn palette (bound to the live instances after content registration).
- Walking units stream their movement now: the dirty tracker diffs entities
  by api id over the payload value (mirroring the buildings scan), so a
  position/health/rotation change emits a `set` line at tick rate. The old
  identity-only diff never pushed a movement — clients saw units teleport
  between chunk views — while stationary entities still push nothing.
  Removals frame from the stored payload, so a gone instance is never
  reconverted.
- Chunk archives are seed-stamped now: the chunk meta records the world seed
  it was generated under, and loading validates it against the live world
  seed - an archive from an older world regenerates instead of seaming
  against freshly generated chunks (the owner's torn-map report: this
  session's fresh world doc vs old-seed FTP archives).
- The opening base claims the warehouse stock floor's inventory ownership for
  the player, so TRANSFER commands out of the warehouse no longer answer 403.

### Changed
- The selection panel's build section renders for entities carrying the
  builder component (the player with the builder arm), not only for
  building entries - closing the "builder box missing" report. The building
  branch keeps its footprint info only.

### Fixed
- Noise-generated tiles carried no tile tags, so every BUILD order's ground
  check failed and the browser build test would have dropped all placements:
  the test content factory now tags the six generator tiles in place
  (land/buildable/water).
- Fast projectiles sampled only their endpoint each tick and could fly clean
  over a target standing right in front of the shooter: bullet hits now use
  a segment scan along the travelled path (buildings sampled at half-tile
  steps along the segment).

### Changed
- Terrain recalibrated: the elevation field is a bell centered near 0.225,
  and the old sea threshold 0.35 produced ~99.8% water on every seed.
  Thresholds moved (sea 0.17, sand 0.19, hill 0.31, rock 0.34, origin blend
  0.6 -> 0.25); across four seeds the land share is now 83-86% (grass ~41%,
  forest ~22%, sand ~9%, hill ~7%, rock ~4%), overworld and hell alike -
  same generator, whole-map rescale, determinism untouched.

### Added
- The test content plugin arms the opening for the six-point browser test:
  the built-in player gains a sidearm turret (25 damage, 5-tick cooldown -
  two shots drop a 50 HP zombie), zombies gain claw turrets (5 damage,
  1s cooldown - the player goes down in 20), and a `OcTestZombieHuntTask`
  makes zombies hunt the nearest player-faction entity within 16 tiles
  through the normal ATTACK order path every 40 ticks. The opening-base
  flow also spawns a linked gate portal pair (surface anchor near the
  warehouse, hell anchor on non-lava ground, both through
  `requirePortalSite`/`spawnPortal`, destinations set both ways, same-seed
  replays produce the same sites), so "go to hell" is walkable.
- Entity payloads now carry component summaries for the selection panel:
  `factory` (batchSize/recipe), `carrier` (cargo types+counts),
  `inventories` (items, truncated at 8 per inventory) and `builder` - on the
  REST entity list, chunk views, WS snapshots and entity-update rows alike.
- Placed portals are exposed: chunk views carry a `portals` array and the
  event bus broadcasts `portal-update` frames (add/set/remove with the
  destination reference); portals live in the dimension's portal list.

### Added
- Content i18n, full stack. Content types no longer carry display text: the
  type ancestor's `getName`/`getDescription` became `getNameKey`/
  `getDescriptionKey` (the key IS the registry identity, so snapshots,
  persistence and instruction matching keep one string), and language packs
  live in a proper engine registry (`OcEngineI18nRegistry`, same
  register/query/enumerate shape as the weather registry, last-registration
  wins per language code, bundles merge in registration order). The engine
  ships `lang/engine_en_US.properties` for its built-in content; the test
  plugin ships `lang/testplugin_zh_CN.properties` /
  `testplugin_en_US.properties` (~50 keys each, including Chinese for the
  engine keys) loaded from the plugin's own classloader via
  `ResourceBundle.getBundle`. New public endpoint
  `GET /public/oc/i18n?lang=<code>` answers the merged key/text map (404
  "Language pack not found" when nothing is registered for the code), and
  `GET /public/oc/registry?kind=X&lang=` resolves each entry's
  `displayName`/`description` through the language registry (falling back to
  the raw key), keeping `name` as the registry identity for the client's
  capability sniffing. The web client fetches the i18n map on world entry and
  on locale switch, the encyclopedia shows `displayName`/resolved
  descriptions, and selection/recipe/encyclopedia display names resolve
  through the registry cache (`displayName ?? name`). 123 engine / 104
  server / 58 plugin tests green, web-client build clean.

### Changed
- `oc-plugin-test`'s single-process dev launcher is `Main` now (was
  `OcPluginDevServer`), matching the plain `Main` style of the real servers;
  tests renamed to `MainTest` / `MainAssemblyTest`, the boot `mainClass`,
  yml comments and cross-module javadoc references updated.
- oc-server-api type prefixes corrected to `OcServerApi` (from the mistaken
  `OcApi`): all 16 classes across command/entity/instruction/player/world —
  `OcServerApiPlayer`, `OcServerApiCommand`, `OcServerApiChunkMeta`, the
  DAO interfaces and the rest — with every oc-server and oc-plugin-test
  reference following. Token-level rename only; JSON wire keys, `*_FIELD`
  constants, module names and logic untouched (504 references replaced,
  grep-clean).

### Fixed
- Terrain seams at chunk borders: the terrain tiles were drawn from float
  target rectangles, so sub-pixel rasterization blended chunk edges with the
  dark backdrop whenever the camera sat at a fractional position - the
  occasional tear exactly on a chunk border. Adjacent chunks now share
  rounded edge coordinates (a chunk's right/bottom edge is the same rounded
  expression as its neighbor's left/top), so chunks join pixel-exact. A
  `chunk-ready` frame arriving while the REST fetch is still in flight also
  marks the entry and retries immediately instead of waiting out the 5-second
  negative cache (that stale hole read as a torn 64x64 gap).
- Silent dead-selection moves: selected ids that no longer exist in the
  entity map made `selectedEntities()` return empty and `issueBatch` return
  without sending anything - no command, no toast, nothing. Batch command
  entries now prune the selection first: fully dead selections warn and
  clear, partially dead ones skip the dead ids (toast with the count) and
  still execute on the valid units, and the right-click gate uses the same
  cleanup. A defensive `entities.delete` in the building-branch of the frame
  handler now also deselects, closing one path that produced dead ids.

### Fixed
- The radar's viewport rectangle ignored the camera tile size entirely (it
  treated CSS pixels as tiles, skewing everything 12-72x and never reacting
  to zoom). It now converts the viewport through `camera.tileSize` and covers
  a fixed 320-tile world radius, so the white box tracks the camera and
  scales with zoom while chunk cells stay constant.

### Added
- The engine gained the portal site rule the owner specified: a portal is
  placed on a 2x2 footprint of connected buildable ground, and every tile of
  the footprint must pass the shared passability view - on hell that refuses
  the lava recolor of water, on the surface water and rock - so a portal can
  never spawn on lava. `OcEngineInstances.requirePortalSite` is the gate and
  `spawnPortal` the only sanctioned placement entry (the portal instance
  gained its anchor location), with site tests covering pass, straddling and
  one-tile-overlap rejections. No production path places portals yet; the
  rule is baked in for whoever implements that.

### Fixed
- A move order whose walk gets wedged (the world closed over the planned
  route, the greedy slide trapped the body in a pocket) blocked the entity's
  order queue forever - it stayed current, `promote()` never continued, and
  every later MOVE answered 200 while the entity never moved again (the
  reporter's batch moves died exactly this way after the first walk stalled
  11 tiles in). The movement system now kills a walk after 600 consecutive
  ticks without a measurable reduction of the goal distance (an honest long
  walk resets the counter every tick it closes distance, attack-move
  engagement pauses do not burn it, and a reused walk entry resets the
  bookkeeping when a new order takes over). Reproduced in a test (walled-off
  route, two orders: before the fix the second never ran, after it takes
  over).
- Movement tunnelling: a 2-tile-per-tick step only checked its landing tile,
  so a 1-tile-wide wall or water strip was jumped clean over (noclip).
  `resolveStep` now sub-steps in <=0.5-tile pieces, each passability-checked -
  movement, attack-move pursuit and boarding all benefit - and the built-in
  player speed dropped from 2 to 1 tile per tick (the owner called the old
  pace teleport-like).
- False "unreachable" on visually reachable destinations: the path finder's
  4096-expansion budget gave up on long open-ground detours (a real path
  exists but the admissible A* must expand a huge equal-cost band first);
  the budget is now 65536 with the exhaustion contract pinned by test, the
  missing f-then-remaining-heuristic tie-break is implemented (the search
  degrades to near-linear instead of sweeping the whole equal-cost band),
  the extra no-corner-cutting guard is dropped to match the steering centre
  rule (a diagonal gap between two obstacles stays walkable, pinned by
  test), and the binary heap grows on demand instead of silently dropping
  pushes past a fixed table size. The destination-vs-planner passability
  views were verified to be the same object.
- Entities crossing a chunk border while moving emitted a `remove` (old
  chunk's diff) followed by an `add` (new chunk's diff); the client's remove
  path deleted the entity and deselected it, so a walking unit flickered out
  of existence and lost its selection on every border crossing. The tick
  collector now merges changes per entity id to the final state within one
  push cycle - remove+add collapses to one add carrying the new position,
  set+remove collapses to one remove (a real death leaves no residue), and
  batch limits count merged entries rather than raw lines. The persistence
  bookkeeping reconciles the same way (a move lands exactly one save).
### Changed
- The world page's bottom overlay elements moved out of the gameplay
  corners: the selected-unit strip (SelectionPanel) shifted right
  (`left: 220px`, clearing the bottom-left corner for the tool buttons and
  any entities there), and the selection list raised off the bottom edge
  (`bottom: 60px`). The realtime-channel badge only renders while the
  connection is NOT open - the constant "connected" pill is gone.
- Entity info now flows REST-first on the OC world page: a 250 ms poll
  fetches the entities of the chunk containing the camera (the
  tile-coordinate endpoint fixed earlier) and ingests them, which is what
  makes movement render as a continuous walk - the interpolation module
  estimates velocity from the last two polls and extrapolates between them.
  The WebSocket delta frames remain as the auxiliary channel (spawns, deaths
  and removals reach the client faster through them), and the poll only
  adds/updates - removals still ride the WS frames. Interval timer cleaned up
  on unmount.

### Fixed
- A move order with no way to finish wedged the entity's order queue
  forever: the plan-then-walk pipeline terminates an order when its planning
  fails outright, but a walking order that got stuck (the world closed over
  the planned route, the greedy slide trapped the body in a pocket) had no
  termination at all - it stayed current, `promote()` never continued, and
  every later MOVE answered 200 while the entity never moved again (the
  reporter's batch moves died exactly this way after the first walk stalled
  11 tiles in). The movement system now kills a walk after 600 consecutive
  ticks without a measurable reduction of the goal distance (the family
  backstop of the attack-move budget, but measured on goal progress: an
  honest long walk resets the counter every tick it closes distance,
  engagement pauses of attack-move do not burn it, and a reused walk entry
  resets the bookkeeping when a new order takes over). Reproduced in a test
  (walled-off east route, two orders: before the fix the second never ran,
  after it takes over), plus a planner-fail control and an arrival control.
- `MOVE` / `ATTACK_MOVE` destinations on impassable tiles (water, rock) are
  rejected at command time now: 400 "Destination tile is impassable" through
  the shared description-header contract, using the same passability view as
  the opening-base site search and the planner.

### Added
- Texture serving, the server half of the texture chain: content registry
  entries (`/public/oc/registry?kind=...`) now carry optional `textureUrl` /
  `iconUrl` fields - relative paths to the new public endpoint
  `GET /public/oc/texture?kind=<entity|building|item>&name=<name>`, which
  reads the texture reference registered on that content type (the plugins'
  in-jar SVGs) and answers the bytes (`image/svg+xml`), cached per
  kind/name. Unknown names, types without a texture and unreadable
  references answer 404 "Texture not found"; unknown kinds answer 400. The
  web client (previous entry) consumes exactly these fields.

### Added
- The OC event bus now answers a `{"event":"subscribe","dimensionId":n}`
  frame with an immediate `snapshot` frame (`dimensionId`, `tick`,
  `entities`) listing every entity of that dimension's loaded chunks, built
  live from the engine (the supplier is wired to the engine service through
  `@Lazy` - the engine service needs the event bus for its push scan, so an
  eager reference would be a construction cycle). A client that reloads after
  entities already existed now sees them immediately instead of an empty
  world; only future deltas ride the `entity-update` frames as before.
- `GET /public/oc/entities?dimensionId&x&y` takes **world tile coordinates**
  now and serves the entities of the containing chunk (`floorDiv` by the
  chunk size): the coordinates used to be interpreted as chunk indices, so a
  client asking around its camera tile (-702, 570) queried chunk (-702, 570)
  and always received an empty list.

### Changed
- Every Spring bean of the three server modules (oc/osa/osc-server) is
  hand-wired now: all `@Service` / `@Component` / `@Repository` stereotypes
  are gone (47 removed across the modules) and every bean is constructed by
  an explicit `@Bean` method with explicit constructor arguments in its
  module's configuration classes - exactly the ambiguity class that let the
  dirty tracker's no-arg constructor win and null its tick collector.
  `@ConfigurationProperties` components moved to annotated `@Bean` methods
  (binding unchanged), the event bus receives the dimension-snapshot supplier
  as a constructor function, and the `@RestController` / Mongo repository
  interface / `@ConditionalOnMissingBean` annotations stay by design (MVC
  handler detection, interface proxies and the merged-chain conditional
  pairs need them). Tests construct services directly and are unaffected.

### Changed
- The OC game client now handles a `snapshot` event-bus frame: after a
  (re)subscribe the server sends the subscribing dimension's current entities
  in one frame, and the client clears that dimension's stale entries (with
  the same order/detail/interpolation cleanup as a removal) before replaying
  the fresh ones - a page reloaded after entities already existed no longer
  shows an empty world. Entities arriving through this path are treated as
  existing (no spawn animation).
- Entity, building and item rendering became texture-first: registry entries
  may carry an optional `textureUrl` / `iconUrl` (the server will serve the
  content plugins' SVG assets through a public texture endpoint), the client
  loads each URL once and draws the image for the entity/building (rotated
  and scaled exactly like the vector sprite, selected outline kept) and
  `<img>` icons for inventory items. A missing field, a still-loading or a
  failed texture falls back to the existing hardcoded vector sprites /
  fa-icons with zero behavior change, and a permanently failed URL never
  retries. Textures are reset on logout.

### Fixed
- The OC server's simulation was dead on arrival in every deployment: the
  dirty tracker bean carries both a no-args and a required-args constructor,
  Spring's multi-constructor resolution picked the no-arg one for the
  `@Import`-ed bean definition, `tickCollector` stayed null, and `afterTick`
  NPE'd on the first fresh chunk a tick produced. The unguarded
  `scheduleAtFixedRate` then silently cancelled the whole periodic task - no
  more ticks, no chunk saves, no push frames, from the first seconds of boot,
  while REST serving kept working so nothing looked broken until something
  that actually needs ticks (the opening-base spawn) exposed it. Fixes, in
  layers: the dirty tracker now only has the required-args constructor
  (the tick collector is always wired), `tickOnce` and `saveOnce` catch
  Throwable and keep scheduling (one failed pass logs instead of killing the
  loop forever), and the staged opening-base task catches Throwable too.
  Verified live: a clean boot has zero tick errors and the simulation
  answers, and the locate flow round-trips.
- An opening base whose spawn failed, or whose server restarted, left the
  player stuck at `baseSpawned=true` with a dead entity id forever. The
  re-stage decision is now evidence-based: staging is skipped only while the
  claimed entity id resolves to a live instance; stale or missing evidence
  (failed spawn, restart) stages a fresh base. Because the site is derived
  from seed + player id, the fresh base lands on the same spot the player
  knew.

### Changed
- The googology library's default transfinite ordinal notation switched from
  BMS to BTBMS (Bubby3's Transfinite Bashicu Matrix System), the strongest of
  the current extended BMS family (its limit sits beyond omega-Y; a
  well-ordering proof in ZFC + n-Mahlo cardinals exists). The new
  `internal/btbms` package implements the recursive notation (an item is a
  positive value carrying a whole height matrix, column labels shift by
  nesting level) with parse/render, legality checks, the last-column descent,
  the special one-item rule, the general expansion (minus-one remainder,
  order difference, simple increment, copy sections), bad matrices throwing,
  an expansion budget, and `OcGggBtbmsOrdinal` on the `OcGggOrdinal`
  contract - now the type `OcGggDefaultOrdinal` compares against. The
  expansion logic is a function-by-function port of the working Haskell
  expander Cream-CN/expander2.haskell (GPL-3.0, same as this repository;
  `src/OmegaY/Fam/Tree/Btbm.hs`), with the mapping table, the wiki definition
  (`documents/AI/btbms/`, revision 4705, CC BY-SA 4.0) and the two inline
  acceptance examples pinned as tests. 103 googology tests pass. The BMS and
  NRBMS notations stay in the library untouched (NRBMS depends on them);
  they are simply no longer the default. Known documented deviations: bad
  matrices throw instead of the reference's silent breakage, an expansion
  column budget guards runaway growth, and parse validates legality (the
  reference parser accepts garbage).

### Added
- The engine now ships built-in core content: the `player` entity (the API's
  only built-in entity - speed 2, radius 0.3, 100 HP, flat gold render),
  the `warehouse` building (2x2, 500 HP, one bidirectional 10000-capacity
  stock floor) and a minimal `iron-ore`/`iron-ingot` item pair, all
  registered by `init()` under shared name constants (the hell
  map/dimension names sunk here too). Content plugins enrich these types
  (textures, factions, components, tags) instead of replacing them.
- Opening base: the first time a player record is lazily created (or a
  pre-existing record without a base is seen), the server stages an engine
  task that picks a deterministic spot within +/-1000 tiles of the origin
  (seed + player id, passability-checked 2x2 footprint plus a standable
  neighbor, widening to 2000/4000/8000 and finally a spiral fallback),
  spawns the player entity next to a warehouse stocked with 50 iron ore and
  20 iron ingots, and claims ownership. Idempotent three ways: a persisted
  `baseSpawned` flag (staged before the flag is saved - a crash just re-runs
  the harmless spawn instead of locking the player out), an in-process
  staging set, and an in-task re-check. Hell never spawns a base.
- `GET /private/oc/player/entity` answers the player entity's live position
  (`{"entityId", "dimension", "x", "y"}`) for the client's locate button;
  404 "Player entity not found" when it is not spawned or not live (server
  restarts do not restore entities yet). The entity id is persisted on the
  player record and self-heals from the engine's owner map.

### Changed
- The hell dimension recolored: the same six-tile table with the same names
  and codec indices renders water as lava orange `#e25822`, sand as soul-sand
  red `#8a4a3a` and grass as netherrack deep red `#7a1f1f` (forest/hill/rock
  shared with the surface table). Colors are resolved per dimension at serve
  time, so FTP archives (indices only) need no migration and the client is
  unchanged.

### Changed
- The OC game view is keyboard-movable with WASD alongside the arrow keys
  (letter keys are normalized to lowercase so Shift+W releases correctly),
  holding Ctrl doubles the keyboard pan speed (the boost applies to the
  keyboard vector only - edge scrolling keeps its speed), and a lost window
  focus clears the pressed-key set (alt-tab no longer leaves the camera
  drifting). A round avatar button at the bottom-left of the world page
  (next to the WorldTools column) locates the player: it calls the new
  `GET /private/oc/player/entity` and teleports the camera - switching the
  viewed dimension too when the entity is elsewhere - while 404 ("Player
  entity not found", the entity has not spawned yet) answers with a friendly
  hint. Camera gained `teleportTo`; help text updated to match the new keys.

### Changed
- The OSC plugin no longer has a "My Profile" page: OSC-side profile fields
  belong to OSA now. The route, the nav entry, the page file, the
  `osc.nav.profile` messages and the now-unused `updateChatUser` client
  method are gone.
- OSA's sidebar no longer lists Logout and Delete Account - both stay in the
  avatar dropdown menu, so nothing is lost; the routes remain reachable by
  URL.
- The OSC requests page now distinguishes incoming from outgoing. A request
  you sent rendered the same accept/reject buttons as one you received
  (clicking them just 403s - the server only lets the target handle a friend
  request and only the owner/admins handle a room join); outgoing PENDING
  requests show "waiting for the other side" instead, worded "to <target>"
  rather than "from", and the buttons render only where the viewer can
  actually handle the request (target for BE_FRIENDS, owner/admin for
  JOIN_ROOM, mirroring the server rules). The nav badge now counts only
  requests that need the viewer, refreshes when the OSC home page mounts and
  live on the event bus's `request` push, so it no longer takes a visit to
  the requests page to appear. Friends and chats stay empty until a request
  is accepted - that part was never broken; the requests were on the
  requests page all along.

### Changed
- The sidebar no longer lists OSA's "Avatar" entry either (the profile page's
  hover-the-avatar pen covers it); the `/osa/avatar` route and page stay
  reachable by URL. Its `osa.nav.avatar` messages were removed in both
  locales.
- The profile page's edit-background pen moved from the profile card's
  bottom-right corner to the bottom-right corner of the whole page (it hangs
  off the page root now, over the background image).
- The dev Vite proxy now points the OSC plugin at the merged single-process
  launch (:8080) instead of the standalone :8081 - `#osc` could never connect
  while only the merged server runs. Going back to a standalone OSC on 8081
  means flipping `OSC_TARGET` back in `vite.config.ts` (or setting the OSC
  server address in the settings page), the same arrangement the OC target
  already documents.
- The single-process dev launch now hosts all three servers. `OcPluginDevServer`
  is annotated `@EnableOsaServer`, `@EnableOscServer`, `@EnableOcServer` (OSA,
  OSC and OC in one context on 8080), and the JWT filters of the family share a
  new marker interface `io.github.sob1234509876.osa.api.OsaApiJwtTokenFilter`.
  The ownership rule the owner specified: OSA's filter and chain are the
  priority pair and register unconditionally (OSA is the issuer - it verifies
  with the local key, no JWKS self-call inside the merged process); the OC and
  OSC filter and chain beans back off through `@ConditionalOnMissingBean`
  keyed on the chain / the marker, and their chain binds whichever
  `OsaApiJwtTokenFilter` survived, so the rules (`/public/**` open,
  `/private/**` authenticated) stay identical whichever face a request hits.
  The annotation declaration order is part of the contract and is pinned by an
  assembly test - a mis-ordered merge fails loudly instead of serving the
  wrong chain (two filters of one marker type leave the chain's filter
  parameter ambiguous, and Spring Security 6 refuses a second catch-all chain
  anyway). To make OSA's filter serve the whole merged surface it gained the
  two conventions the OC and OSC filters were built on: the token also travels
  as `?token=` (websocket handshakes cannot send an Authorization header) and
  the principal is the unified lightweight `OsaApiUser` (id and username both
  the OSA user id string) after the stored record proved the user still
  exists; its CORS config now exposes the `description` header for the OC and
  OSC faces riding the same chain. The OSC JWKS startup pull became
  best-effort like the OC one (a down OSA logs instead of failing the boot).
  The launcher test round-trips a real token: throwaway OSA accounts created
  through the context's own DAO, login on `/anonymous/osa/login`, private
  requests on all three faces with and without the token, and both event-bus
  websocket handshakes through `?token=`. Standalone-mode regression: each
  server still registers its own filter and chain when it is the only one in
  the context (assembly tests per server). The launcher also declares the
  merged ObjectMapper now: OC's bare `new ObjectMapper()` bean used to disable
  Boot's Jackson auto-configuration context-wide, so every OSC response with
  `java.time.Instant` fields answered 500 (each message push included); the
  override builds the mapper from Boot's own auto-configured builder.
- The osc-server build regains its plain jar variant (`jar` task re-enabled
  with the `plain` classifier) so the dev launcher can consume it as a project
  dependency like the OSA and OC servers.

### Fixed
- OSC's username search proxied OSA on the pre-namespacing path
  `/public/user/search`, which stopped existing when OSA's mappings moved
  under `/public/osa/user/search` - every search answered 500 "OSA search
  failed" (found while live-probing the merged launch; it affected standalone
  OSC against the current OSA just the same).

### Changed
- The sidebar no longer lists OSA's "Edit Profile" (the old `/osa/profile`
  form): the profile page edits the username, avatar, bio and background in
  place and the user center menu links the Security and Personal Info pages,
  so the entry was redundant. The route and the page itself stay reachable
  by URL for now. Its `osa.nav.profileEdit` messages were removed in both
  locales.
- The profile bio is written in a Markdown editor instead of being uploaded
  as a `.md` file. The pen in the bio area opens a wide dialog around
  `md-editor-v3` (split edit / live preview, toolbar, KaTeX for `$...$` and
  `$$...$$`), lazily loaded as its own chunk so the first paint never pays
  for it; the read-only profile shows the bio through the same library's
  preview, so what the editor previews is what the page renders. Saving
  posts the text as `bio.md` to the existing upload endpoint (over 256 KB is
  stopped client side with a message), an emptied bio goes through the new
  delete endpoint, and a failed save keeps the dialog open with the draft
  intact. The editor's KaTeX, highlight.js, prettier and screenfull assets
  are copied locally at dev/build time (`vite-plugin-static-copy` into
  `vendor/`) instead of a CDN - only mermaid and echarts still load from
  unpkg, and only for the editor or a bio that actually contains such a
  block. The library's colors are mapped onto the `--oc-*` tokens and follow
  the light / dark / omni theme, its language follows vue-i18n, the image
  upload button is gone (there is no endpoint for it) and native HTML in a
  bio stays escaped (the library builds markdown-it with `html: false`;
  verified against script, iframe, `onerror` and `javascript:` payloads).
  markdown-it and its KaTeX plugin are removed as direct dependencies.
- `.page-area` centers page roots through `display: flex` plus
  `.page-area > * { margin: auto }` instead of `place-items: center`
  (CODE STYLE 8.4 updated): centering alignment overflows a page taller than
  the viewport symmetrically, and the half above the scroll origin can never
  be scrolled to - a long bio made the top of the profile unreachable. Short
  pages still center; the three OSC pages now reach their top too.
- `UiDialog` gained a `wide` size, a `busy` flag (no dismissing while a
  request is in flight) and an `actions` slot; toasts now stack above the
  dialog overlay so an error raised behind an open dialog is visible.

### Fixed
- Every `pnpm install` / `add` / `remove` in `web-client` exited with
  `ERR_PNPM_IGNORED_BUILDS` because `pnpm-workspace.yaml` still carried the
  unfilled `allowBuilds.esbuild` placeholder ("set this to true or false").
  It is `true` now - esbuild is Vite's transform / minify engine and its
  postinstall only swaps in the native binary for faster startup - so the
  install is clean again and that optimisation actually runs.
- Logging in and then navigating in app was bounced back to the login page.
  The OC plugin's `requiresAuth` guard reads its own session store, which
  snapshots the `osa.jwt` localStorage key once at creation - and the
  sidebar creates that store on the login page, before the token exists, so
  after `router.replace("/osa/me")` the stale snapshot still said "logged
  out". The OSC store had the same snapshot. The token now has one reactive
  in-memory copy in the shell (`shared/auth/jwt.ts`, written only by the
  OSA store's login/logout, also following `storage` events from other
  tabs) and all three stores read it, so the guards, the nav visibility and
  the private request headers see a login or logout immediately. Verified in
  the real browser: a login followed by an in-app navigation stays on
  `/osa/me`, and a logout still bounces a protected route to the login page.
  (A getter reading localStorage directly would not do: Pinia getters are
  computed and cache a value with no reactive dependency.)
- The profile page could not scroll back to its top (see the `.page-area`
  change above).
- The background image request carried a second `?` (`?id=..?t=..`), so the
  server received `id` as `..?t=..` and failed to parse it as a number.
  Cache-busted URLs are now built by `withCacheBust`, used for the avatar and
  the background alike.
- The background edit button used a picture glyph while the username and bio
  buttons use a pen; it is a pen now, same size and style, still in the
  profile card's bottom-right corner.
- A set gender rendered as its raw i18n key (`osa.profileView.gender.male`)
  because the lookup did not match the `genderMale` / `genderFemale` /
  `genderOther` messages.
- Code block headers inside a bio floated above the editor dialog and stole
  clicks (the library gives them `z-index: 10000`); the bio area now isolates
  its stacking context, and the two pen buttons no longer overlap when the
  bio is empty or one line long.

### Fixed
- `FtpTemplate` (osftp-library) was not thread safe: one shared `FTPClient`
  (a single control connection) and no synchronisation, with the heartbeat
  timer calling `noop()` on it too. Concurrent FTP requests interleaved
  commands on the connection and read each other's replies - the profile page
  fetches the avatar, the bio and the background together and surfaced it as
  `MalformedServerReplyException: Could not parse passive host information.
  Server Reply: 250 Directory changed to /` thrown from `getFile`. Every
  public method now holds a `ReentrantLock` for its whole body (reentrant, so
  the overloads that call through stay correct), the heartbeat takes the lock
  with `tryLock()` and drops the beat while a request owns the connection,
  `connected` is `volatile`, and the reconnect after a failure happens under
  the lock. Two hazards found on the way are fixed too: `disconnect()` no
  longer lets a rejected `logout()` escape (it used to leave the template
  stuck on a dead session), and a `connect()` that fails midway closes the
  socket it opened. Covered by nine tests, among them a real `FTPClient`
  against an in-process FTP server with four threads reading, writing and
  deleting, a dropped-connection reconnect and the heartbeat cases; the
  pre-fix template fails eight of them.
- Deleting an OSA account now removes the FTP bio and background as well
  (after the password check, in the order avatar, background, bio, user);
  they used to be left behind as orphans.

### Added
- `DELETE /private/osa/profile/delete/bio` removes the bio (404 "Bio not
  found" when there is none). The bio editor saves an emptied bio through it,
  because the upload endpoint rejects empty files.

### Changed
- The web client now lands on the user profile page when opened: the root
  route redirects to the shell user center's `me` page (the first plugin
  providing a user center, currently OSA's `/osa/me`), falling back to the
  first plugin's home. Unauthenticated visitors are caught by the existing
  `requiresAuth` guard and bounced to the login page as before.
- The authentication principal is unified on OSA's `OsaApiUser` everywhere.
  The OC and OSC JWT filters now only verify the OSA-signed token and
  authenticate into a lightweight `OsaApiUser` (id and username both carry the
  JWT subject, the OSA user id string; empty password, no authorities) - they
  no longer lazily create the local extension types and no longer expose the
  `osa.jwt.subject` request attribute. The extensions moved behind services:
  `OcServerPlayerService.currentPlayer` and the new
  `OscServerChatUserService.currentChatUser` look the full record up (lazy
  creating on first sight, the exact logic the filters used to run), and every
  `@AuthenticationPrincipal` parameter is `@NonNull OsaApiUser` on the OC/OSC
  side and `@NonNull UserDetails` on the OSA side, resolving the extension or
  the full user through the services manually. This also fixes the merged
  single-process `NullPointerException: user is marked non-null but is null`
  on the OSA write endpoints (`profile/avatar` update/delete) and whoami: the
  merged chain's principal is now always a `UserDetails`, and OSA's handlers
  keep the 404 "User not found" contract via `userById`. The WS handshake
  interceptors and the event buses adapt to the new principal via
  `instanceof OsaApiUser`. Covered by the new player/chat-user lazy-create
  unit tests; the module-infos of oc-server/osc-server now require
  `osl.projects.osa.api`.

### Added
- New bilingual document `documents/Human/Set Theory/Layered Labels System`
  (English + `_zh_CN`) on an extension of ZFC, the Layered Labels System: a
  class predicate `x ∈ Set_α`, the definitions of rank and the ordinal-level
  function `Ord_α`, the Pseudo Absolute Infinites (indexed by ordinals, the
  one with index α being `Ord_α`) and 13 axioms. The README's `documents/`
  category note now lists set theory.
- OSA profiles grew rich content: a Markdown bio and a background image,
  both stored on the FTP server (`osa-bio/<id>.md`, `osa-background/<id>`)
  behind `GET /public/osa/profile/bio` / `GET /public/osa/profile/background`
  (magic-byte content sniffing) and the private write endpoints. Profile
  mutations are now grouped by prefix: writes under
  `/private/osa/profile/update/...` (bio, background, details, email,
  password; the pre-existing profile/avatar update endpoints keep their
  paths), deletes under `/private/osa/profile/delete/...`. `OsaApiUser` got
  nullable `gender` and `birthday` fields with a dedicated
  `POST /private/osa/profile/update/details` endpoint that needs no old
  password, while email and password changes got dedicated endpoints that
  verify the old password (`.../update/email`, `.../update/password`).
  Covered by 33 new server tests.
- The web client's profile page was redesigned around a new `ProfileView`
  component: background image with fallback, a profile card (avatar circle
  with hover edit overlay, inline-editable username with Enter/blur submit
  and rollback on failure, user id caption, markdown-rendered bio rendered
  with markdown-it - html escaping on - and file-upload edit icons) and a
  read-only details card (gender / masked email / birthday) top-aligned but
  detached from it. Edit affordances render only when viewing your own
  profile. Two new authenticated pages joined the user center menu:
  Security (email + password, old password required) and Personal Details
  (gender + birthday, page scrolls).
- The client got three color themes - Omni (the current palette, default),
  Dark (black/gray levels) and Light (white surfaces) - as `data-theme`
  variable sets in `tokens.css`, applied before first paint and switchable
  live. The settings page now lists shell/plugin sections with the setting
  name on the left and its control on the right (checkbox for booleans,
  select for enums, input for strings), plus Save (enabled only when dirty)
  and Restore buttons; the theme is the first shell setting.

### Added
- The server jar auto-scans a drop zone: every jar in `plugins/`
  (`oc.server.plugins-folder`, the folder silently optional) whose manifest
  carries `Oc-Engine-Plugin-Class` installs as a content plugin through the
  same `OcEnginePlugins.install` path, and every other jar in the folder rides
  each plugin's child classloader as a dependency library - no per-dependency
  configuration. Broken jars fail the start loudly; the explicit
  `oc.server.plugins[i]` yml list remains as the curated alternative, applied
  after the drop zone so it lands last.
- The content plugin module grew a single-process developer launch:
  `:projects:oc:oc-plugin-test:run` boots OSA and the OC server in ONE shared
  Spring context on port 8080 (OSA's controller/service/mongo beans join the
  OC configuration; the OC security chain is the only catch-all so its JWKS
  -validating filter covers the merged surface, with `/.well-known/**`
  permitAll so the chain can still fetch keys; duplicate infrastructure beans
  coexist via explicit bean-definition overriding - dev-acceptable, the
  collection names never collide), registers the test content plugin as a
  singleton bean and runs its registration. The jar manifest carries
  `Oc-Engine-Plugin-Class` for the prod drop-zone scan; module-info retired
  (the plugin jar always loaded as an unnamed module through
  `URLClassLoader`); both server modules re-enabled their plain `jar` variant
  so the launcher can consume them as project dependencies. The Vite proxy
  now targets the shared 8080 for the single-process flow (two-line change
  back to the split flow). `OcServerOsaJwksService` startup became
  best-effort (a down OSA warns instead of failing the boot; keys refresh on
  demand), which also removes a same-JVM JWKS self-call deadlock in the
  shared context. `OcEnginePlugins.load` closes its loader on the failure
  path so test temp dirs clean up on Windows.
### Changed
- Every controller path gained its service abbreviation segment for the shared
  -context deployment (`/[scope]/[service]/[endpoint]`): OSA's twelve mappings
  moved to `/anonymous/osa/*`, `/public/osa/*` and `/private/osa/*` (the
  RFC-standard `/.well-known/jwks.json` discovery path stays unprefixed), OC's
  eight mappings plus the event-bus WebSocket moved to `/public/oc/*` and
  `/private/oc/*`, and the osa Java client template plus the web client's
  endpoint tables (including the osc plugin's direct-to-OSA profile and avatar
  calls) followed. The security wildcards, the Vite proxy rules and the JWKS
  path needed zero changes. This retires the endpoint collision surface of the
  shared single-process deployment entirely.
### Changed
- The build taxonomy follows the owner's rule "servers are applications,
  only clients and libraries are libraries": `oc-server`, `osa-server` and
  `osc-server` dropped `java-library` (the Boot plugin brings the java base)
  and every `api` dependency became `implementation` - a terminal application
  exposes nothing to compile against. The consumers that mattered (none for
  the servers except the new dev launcher) were re-wired: the content plugin
  module now applies the Boot 3.5.6 plugin itself (with the implicit
  dependency-management for starter versions), keeps the `application` plugin
  (`run` boots OSA + OC server in one context), disables `bootJar` so the
  plain content-plugin jar with the `Oc-Engine-Plugin-Class` manifest keeps
  building, declares `osa-api` explicitly (a plain-java dependency's compile
  variant carries no transitive `api` dependencies, and the dev launcher's
  method signatures reference `OsaApiUserDao`), and retired its module-info
  (the plugin jar always loaded as an unnamed module through
  `URLClassLoader`). Module-info-less modules leave the module graph for the
  classpath, which also removes the Boot-plus-module-path sharp edge from the
  developer launch.
### Changed
- The player identity flowed through the merged security chain as a first-class
  UserDetails: `OcApiPlayer` now implements `UserDetails` (username = the OSA
  user id string, since OSA logs in by id; password stays on the OSA side;
  authorities empty; account flags true), with spring-security-core joining
  the `oc-server-api` module as an api dependency and
  `requires spring.security.core` in its module-info. The OSA controllers
  resolved the full OSA user by the principal's username-as-id through the new
  `userById` (parse failures and unknown ids answer 404 with the description
  header), the update/delete services now take the resolved `OsaApiUser`
  instead of the raw principal, and the whoami dual-form (standalone principal
  vs the subject-attribute fallback) landed in the read service. The read
  service also gained its first test class (Mockito against the DAO, no Spring
  context): `userById` answers empty for unknown ids and non-numeric
  usernames. The UserDetails
  implementation was rolled back per the owner's correction: user extensions
  carry only the OSA user id field (no UserDetails contract, no
  spring-security-core dependency on the API module) - extensions are located
  by the OSA user id alone.
### Fixed
- The merged single-process deployment's whoami NPE: `/private/whoami` is an
  OSA endpoint whose principal is an `OsaServerUser`, but in the shared context
  the request is authenticated by the game server's filter whose principal is
  an `OcApiPlayer` - the type-incompatible `@AuthenticationPrincipal` injection
  came back null and the `@NonNull` check blew up. `whoami` is now two-form:
  the standalone principal keeps working through the existing path, and the
  merged deployment falls back to the OSA user id stashed on the request
  attribute by the game server's filter (`osa.jwt.subject`, re-read by the new
  `whoamiById`, 404 + description when the id is unknown). The attribute name
  is a duplicated literal on both sides - no cross-module dependency.
### Fixed
- Splash and camp judgments in the combat system flipped to the owner's final
  ruling "our side judges whether the other is an enemy": the shooter's team is
  stamped onto the bullet at fire time (`OcEngineApiBulletInstance` now extends
  `OcEngineApiHasTeam`, the implementation carries a `team` field defaulting to
  the absolute neutral team so a shell that never saw a shooter camp splashes
  and lands on nothing), and `applySplash` picks victims via
  `bullet.getTeam().isEnemy(victim)` instead of the old target-as-anchor
  `victim.isAlly(anchor camp)` direction — under which the absolute ally team's
  always-true `isAlly` made enemy shells splash the ally camp's bystanders. The
  directly struck entity stays splash-exempt, victims stay entities only, the
  squared falloff and the chunk scope are unchanged.
- Turret automatic acquisition filters candidates by camp the same way
  (`nearestEntityTarget` and the shared `nearestInRange` both require
  `shooterTeam.isEnemy(candidate)`; the attack move cooperation query
  `engagementTarget` uses the walker's own camp): two units of one camp no
  longer shoot at each other, and an absolute enemy turret spares its own camp.

### Changed
- The build order ground gate checks the recipe output's whole footprint
  (width by height, anchored at the order location) tile by tile instead of the
  anchor only; every tile must carry one of the output's `tilesCanBeOn` tags by
  name, an empty list still means any ground, and the semantics stay
  (checked before the inputs are paid, unloaded chunks stay unrestricted).
- The test plugin's iron mine feeds the first inventory whose put actually
  raises the stored amount (a full inventory is skipped in favour of the next
  one, all full means no output) instead of adding one ore to every inventory,
  which minted ore out of thin air on multi inventory mines.
- The test plugin's living bodies (player, base-truck, soldier, builder-unit)
  wear a new `OcPlayerFactionTeam` ("player" faction, name based hostile set
  {undead}, same-name ally, everything else neutral) instead of the absolute
  ally template; zombie/demon/hellhound stay undead. The team joins the content
  registry, so the team registry holds two entries.
- The approved draft SVGs from `web-client/textures-draft/` (tiles, entities,
  buildings, projectiles, items) ride the test plugin jar under
  `/textures/<kind>/<name>.svg` and are wired into the `texture` fields
  (tile/entity/building/weather-typed types/turret/bullet/antibullet, plus the
  gate portal and the iron pipe, whose APIs grew a `HasTexture` extension) and
  the item `icon` fields; the URLs are pure data wiring for consumers to
  interpret later.

### Changed
- The googology rewrite began, owner-driven: the old 45-file library was
  replaced by an `OcGgg`-prefixed skeleton (`api.OcGggNaturalNumber` with the
  10^1000 exact-domain boundary, `OcGggHyperOperationNumber` standard towers,
  `OcGggOrdinal`, `OcGggBigIntegerNumber`, plus `internal` registries and a
  default big-integer implementation), and the module moved to
  `projects/oc/oc-googology-library`. oc-server, oc-engine, oc-server-api and
  oc-client were removed outright (owner call — too many problems to carry
  forward); oc-engine-api remains the consumer and was migrated to
  `OcGggNaturalNumber`.
- The tower comparison algorithm landed per the owner's specification:
  equal levels compare heights, one-level gaps demote through the plain base
  (`10{L+1}2 = 10{L}10`) so the heights decide, two-level gaps fold tall towers
  into instant dominance, three-or-more level gaps win outright, and limit
  ordinal levels unfold through the fundamental sequence under a depth-64
  counter — all memoised. Limits that cannot enumerate a fundamental sequence
  element fall back to the direct level order by convention.
  `OcGggOrdinal.getPredecessor()` was added for the
  level-gap tests, `OcGggDefaultBigIntegerNumber.compareTo` got a real exact
  vs-tower implementation, the `bigInteger` field is final, and the dangling
  `workbench`/`randomaudit`/`calc` JavaExec tasks (pointing at deleted classes)
  are gone. 6-test compare suite green. Addition and subtraction are now
  implemented over the signed domain (same-sign magnitude addition, opposite-sign
  magnitude difference signed by the dominant side, towers absorbing their
  exact-scale opponents), with a 40-case signed arithmetic suite. Multiplication
  followed the owner's spec: exact pairs multiply truly with grid overflow, a
  small tower that names an exact value (`10{1}1`/`10{1}2`) materialises before
  multiplying, and true towers live in log space (`c = log10 a + log10 b`,
  `a*b = 10^c`) — the level >= 2 log descent and the `10{2}2 * 7` case are
  parked behind a `@Disabled` test until log10 lands. Division mirrors it per
  the owner's spec (`a/b = 10^(log10 a - log10 b)`, sign XOR, truncation toward
  zero): exact pairs divide truly, small towers materialise first, true tower
  pairs subtract log10s, a negative exponent collapses to zero, and the old
  absorption shortcuts (including `divideTowerByExact`) are gone — level-0
  tower pairs now subtract heights exactly instead of keeping the dividend.
  Power follows the owner's spec (`a > 1: a^b = 10^(b * log10 a)`, `1^b = 1`
  for any exponent shape, `0^b = 0`, `0^0` undefined and now throwing): the
  zero-base checks moved ahead of the exponent shortcut so `0^0` no longer
  answers 1, and the magnitude path documents itself as the same log-space
  algebra (level-0 towers scale their height exactly, level >= 1 towers are
  grid-indistinguishable from their own log). Log picked up the owner's
  base-change formula (`log_a(b) = log10(b) / log10(a)`, result floored): the
  base-10-only `UnsupportedOperationException` is gone, the default base keeps
  its exact algebra, other exact bases > 1 run the ratio on a 12-decimal scaled
  log10 (double mantissa, exact at powers of ten) so `log_2(1024)` answers 10
  instead of dividing by the grid-floored `log10(2) = 0`, and a tower-shaped
  log10 absorbs the exact-scale denominator. log10 itself landed per the
  owner's spec: exact values answer the exact floor of the real log10 (the JDK
  has no big-integer log and `Math.log10` cannot hold 1000-digit values, so the
  digit count is that floor computed exactly), level 0 answers its height,
  level 1 steps one height down with the small folds, level 2 answers `10^^9`
  at height 2 and itself from height 3 on, level >= 3 always answers itself,
  and tower heights absorb their `-1` (the log of a beyond-height tower is the
  tower). The old L >= 2 demotion `10{L}(h - 1)` was wrong by a tower step and
  is gone along with `logDefaultBaseOfTower`; `canonicalize` now also
  canonicalises tower heights (stale shapes like `10{1}(10{2}1)` land on their
  plain form) and folds `10{L}0 = 1`, which composes with the level-1 demotion
  to give `log10(10{2}2) = 10^^9`. The parked `10{2}2 * 7` multiply test is
  re-enabled and green. hyperLog left its placeholder behind per the owner's
  slog spec (`slog(10, a, 1) = 0`, `slog(10, a, 10) = 1`, same-level towers
  round-trip their height, `slog(10, a, 10{a+1}b) = 10{a+1}(b-1)` exact,
  `slog(10, a, 10{a+2}b)` answers itself): below the level, values under
  `10{level}2` answer 1 and taller ones peel one exponentiation layer per step
  via the exact identity `f_L^-1(f_{L-1}(H)) = 1 + f_L^-1(H)`. The vestigial
  echo-height parameter left over from the placeholder contract is dropped from
  the API signature (`hyperLog(level)` now). The general-base slog landed as
  `hyperLog(base, level)`: level 0 delegates to the multiplicative base-change
  log, level >= 1 shifts by the base's own height per the owner's spec
  (`slog(a, k, c) = slog(10, k, c) - slog(10, k, a) + 1` - the inverse of the
  owner's `a{n}b ~= 10{n}(b + c - 1)` normalization), with `slog(a, k, a) = 1`,
  `slog(a, k, 1) = 0` and the degenerate bases 0 and 1 answering 0; the
  limit-ordinal-base case reduces to base 10 and cannot arise for integer-domain
  bases. The quantization edge cases are closed by a finite exact-ladder walk:
  with an exact receiver and base the rungs `a{level}h` are enumerated through
  the new `exactHyperOperation` evaluator (exact while they fit 10^1000, the
  matching grid floor from `powerMagnitudes`/`powerOfTenValue` beyond, early-
  outs on every boundary, so the walk terminates within a handful of steps) and
  the receiver is compared against them - `slog(2, 1, x)` now answers 3, 4, 4,
  4 for x = 16, 65536, 10^10, 10^500 instead of the shift formula's quantized
  values. Tower receivers keep the owner's shift semantics. A latent
  `powerOfTenValue` bug fell out of the walk: `10^(10{0}H)` kept the exponent
  tower as its own height (`of(0, c)`) instead of applying the level >= 1
  `+1` demotion, which is not an identity at level 0. The owner's
  hyperoperation rules then re-levelled the tower branch of `powerOfTenValue`:
  the tower is standardised first (`10^(10^^^2) = 10^(10^^10) = 10^^11` through
  the folds), one level up keeps the exact `+1` demotion
  (`10^(10^^H) = 10^^(H + 1)`), and two or more levels up the `+1` lands below
  the tower's own scale, so the exponent absorbs (`10^(10^^^n) = 10^^^n`,
  `10^(10{a}b) = 10{a}b`) - the exact inverse pair of the log10 spec's
  same-level round trip and self-answer, and it makes multiply and divide
  absorb across level >= 3 towers (10^^^5 * 10^^^3 = 10^^^3) instead of
  answering one whole level above the operands. Terminology unified per the owner: the standardization
  operation is named `standardize` everywhere (the `canonicalize` alias is
  gone), and the code and test prose speaks of standardizing instead of
  folding/canonicalising.

### Added
- Bashicu matrix ordinals are back, rebuilt for the OcGgg skeleton in the new
  `internal.bms` package (algorithms ported line-for-line from the Alpha 2.1
  implementation, which the reference's three expansion examples verify; the
  shell follows the current CODE STYLE - OcGgg prefixes, plain comments instead
  of javadoc, `of(...)` factories, Lombok `@RequiredArgsConstructor(PRIVATE)`):
  `OcGggBmsMatrix` (immutable columns, canonical trailing-zero form, strict
  `of` / loose `canonical` / `parse` / builder), `OcGggBmsAnalysis` (parent,
  ancestors, LNZ, bad root, ascension vector, bad-root ancestor exception,
  expansion), `OcGggBmsOrder` (the shared lexicographic order), and
  `OcGggNonRecursiveExpansion` (the non-recursive tail as a record). Both
  notations now implement the new `api.OcGggOrdinal`: `OcGggBmsOrdinal` and
  `OcGggNonRecursiveBms` answer the zero/finite/countable/aleph/regular/
  successor questions, expose `@Nullable` predecessors and the fundamental
  sequence under the 0-based `S[n]` convention (omega[n] = n is a test),
  refuse cross-notation comparison with a description (the roadmap's register
  mechanism will own it later), and `OcGggDefaultOrdinal.compareTo` delegates
  to BMS finite matrices instead of casting. Acceptance: the reference's three
  expansion examples pass column by column (including the ancestor-exception
  columns (11,5,0,0) and (18,8,0,0)), the NRBMS article's two non-recursive
  expansions render verbatim, and the strength-table spot checks
  (epsilon_0 = (0,0)(1,1) > omega^omega = (0)(1)(2)) hold. The roadmap's
  TBMS/TNRBMS/projection/PTO segments stay out of scope; cross-notation
  comparison waits for the register.
### Added
- The RTS engine is back as `projects/oc:oc-engine` (module `oc.projects.oc.engine`),
  rebuilt 1:1 from the archived implementation against the current
  `oc-engine-api` contract: 98 main files (engine core with the deterministic
  single-writer tick pipeline chunk-loading -> tasks -> movement -> combat ->
  order-progress -> logistic -> portal -> regeneration -> instructions, the
  registry-of-registries over Occ observable maps, all Type/Instance pairs
  including Team, the order-queue semantics with lazy move planning and
  timeout-from-current, the instruction system with rate limiting and
  self-unregistration, the render snapshot, and the sim algorithms - A* with
  no-corner-cutting and string pulling, splitmix64 determinism, formation
  planner, spatial index, LRU chunk streaming), 15 test files, 90 tests green.
  Numerals migrated from the retired `NaturalNumber` to `OcGggIntegerNumber`
  with the saturated arithmetic moved into `OcEngineAmounts`; the registry
  kinds grew 19 -> 20 (Team). The owner's plugin mechanism joined the engine:
  `OcEnginePlugin` (name + onRegister), `OcEnginePlugins.load` (URLClassLoader
  over the plugin jar plus dependency jars, class reloaded by name, loaders
  registered and never closed), `OcEnginePlugins.install` (Spring singleton
  bean registration through the ConfigurableApplicationContext bean factory,
  then onRegister), and `OcEnginePlugins.run(Class<?>, dependencies, args)` -
  the run entry takes the plugin's Class and resolves its own code source, so
  no jar copying; only the entry class reloads child first so the plugin shares
  the engine API types. spring-context 6.2.11 travels as an api dependency
  (module name `spring.context`, the automatic-module convention).
### Added
- The game server is back as the two-module pair `projects/oc:oc-server-api`
  (DTO/DAO contracts, 17 files) and `projects/oc:oc-server` (the Boot host,
  36 main + 14 test files, 57 tests), rebuilt 1:1 from the archived
  implementation with two architectural changes the owner ordered. First, the
  classic default content moved out of the server: `OcServerContentService` and
  the Jackson Natural module are gone, `OcEnginePlugins.install` loads content
  plugins through the new `oc.server.plugins[i].jar/dependencies/className`
  configuration right after `engine.init()` (a broken plugin fails the boot
  loudly), and `ensureAvatar` degrades gracefully when no plugin registers an
  "avatar" entity. The six noise tiles' palette moved to the new
  `OcServerTilePaletteService` for the chunk codec. Second, the numerals
  migrated to `OcGggIntegerNumber`: command amounts parse through
  `BigInteger` with a sign check, the DTO health/shield/amount stay decimal
  strings rendered through a `decimal(...)` helper, and the Jackson Natural
  module test retired with the module. Everything else ports line for line:
  the command translation's fifteen arms with ownership checks, the dirty
  tracker / tick collector / order frame pipeline, the dimension-subscribed
  event bus, JWT/JWKS security against OSA, the six Mongo DAOs, the FTP chunk
  archive, the chunk codec with fail-fast corruption errors, and the in-memory
  DAO stubs that keep the 57 tests free of real Mongo and FTP.
### Added
- The test content plugin `projects/oc:oc-plugin-test` grew from the blank
  template into the full coverage content set (13 files, 1875 lines, 35 tests):
  the classic content verbatim (metal/raw tags, iron-ore/iron-ingot, smelt-iron,
  the avatar entity with its bag, the 2x2 warehouse with stock and assembler,
  build-warehouse, train-avatar, rain) plus extension content that walks every
  remaining engine path - the hauler with a tag-filtered carrier (board/debark
  and filter refusal), the builder unit (build orders), the soldier with a
  turret (combat), the turret-post with point defense (interception and power
  regeneration), the iron pipe (flow regeneration), the gate portal
  (dimension-crossing with a filter), the salvage action, the road tile with
  walkable/buildable tile tags, storm weather, and render coverage in all three
  forms (text instructions, a plugin single-color render, and an animated
  keyframe-script render with set-animation-frame and sleep commands). The
  tests drive a real engine tick pipeline through every path and assert the
  content registration key by key; the full content/path/test matrix ships in
  the delivery report.
### Changed
- The test content plugin renamed its units per the owner: `avatar` -> `player`
  (player and engineer in one - it now also carries a builder component, so
  players can issue BUILD orders), `hauler` -> `base-truck` (the versatile base
  truck; its bay is `truck-bed`, its boarding whitelist tag is `crew`),
  `salvage` -> `recycle`, and the recipes follow (`train-player`). The server's
  per-player spawn lookup follows the rename (`OcServerEngineService` now looks
  up the "player" entity). New content: the `iron-mine` building auto-mines
  iron ore into its stock through a self-resubmitting engine task (one ore per
  20 ticks per loaded mine, capacity-clamped), the `sun` weather joins rain and
  storm, the plugin tiles split into `road` (dirt road, land), `grass` (land +
  buildable) and `water` (water only) under the `land`/`water`/`buildable` tile
  tags, `point-defense` became the Rust-style `laser-defense`, and the `tank`
  arrives with a turret that actually renders: its plugin render walks the
  turret instance's rotation into a set-environment command (the soldier's
  turret stays unrendered). Splash damage joined the bullet contract as an
  integer (`OcEngineApiBullet.getSplashDamage()`, zero = no splash; the
  tank-shell carries 2) - the owner corrected the earlier rational-number
  reading, so the drafted `OcGggRationalNumber` type never landed.

### Added
- The web client grew the owner's navigation framework: a fixed top navigator
  with left/center/right insertion zones (the Omni Com brand - the owner's own
  favicon art - lives left), a rebuilt side navigator as a 56px icon rail with
  top/bottom insertion whose plugins pop a child panel of sub-page buttons and
  groups to their right (collapses on re-click, outside click and navigation),
  a default settings entry at the rail's bottom (`fa-gear`) opening the
  shell-provided `/settings` placeholder, and the user-center element pinned to
  the top right - a circle that crops the user's avatar, falls back to a
  cropped `fa-user` icon when there is none, right-clicks to the personal
  center when logged in and to the login page otherwise, and on hover drops the
  personal-center/logout/delete-account menu (all i18n keys reuse the existing
  osa locale pairs). The user center is pluggable: `ClientPlugin.userCenter`
  (page paths, login state, avatar URL) with the OSA plugin as the default
  implementation over its existing session store, avatar endpoint and pages.
  Font Awesome arrived as `@fortawesome/fontawesome-free` 7.3.1 (full free
  webfont set); OSA/OSC/OC rail icons are `fa-user`, `fa-comments` and
  `fa-chess-rook` per the owner's picks. 15 files touched, `pnpm build`
  (vue-tsc + vite) green and the three user-center states verified in a
  browser. All three services now have a user-settable server address in the
  settings page: the OC plugin joined with `oc.base-url` (empty = the same
  -origin `/oc-api` proxy prefix, set = direct http(s)/ws(s) connection for
  both HTTP and the event-bus WebSocket, effective immediately - the oc store
  exposes the base url through the same accessor pattern as OSA/OSC).
### Added
- The web client's settings placeholder became the real settings page: plugins
  declare their settings on the ClientPlugin contract
  (`PluginSettingDef`: localStorage key, i18n label, placeholder) and the page
  renders one section per declaring plugin (OSA and OSC each expose their
  server address under `osa.base-url` / `osc.base-url`; OC declares none and
  does not appear), with every input pre-filled from the current localStorage
  value and a single save button at the bottom writing all changes back
  (empty values are removed from storage, matching the stores' own
  base-url convention). The stores snapshot base-url at startup, so a save
  toasts "reload the page to apply changes" instead of pretending instant
  effect; i18n keys ship in both zh-CN and en-US.
### Changed
- Movement arrival is now a kinematic brake: the approach speed into every
  waypoint is capped at `min(maxSpeed, sqrt(2 * decelerationSpeed *
  remaining))` (the highest speed the entity can still brake out of before the
  point) and the step is clamped to the remaining distance, so the last step
  lands on the waypoint and units of any maxSpeed converge instead of
  oscillating (the old ARRIVAL_SLOWDOWN_DISTANCE linear ramp is superseded;
  a non-positive deceleration degrades to the plain clamp). The engine gained
  tile and tile-tag registries (22 registry kinds now), and the build order
  checks `tilesCanBeOn` when a build order is promoted - before any inputs are
  paid, an anchor tile whose tags do not match the building's list (by name,
  empty list = unrestricted, anchor tile only) drops the order; the test
  content plugin migrated its tiles and tile tags into the engine registries
  and its warehouse scenarios now stamp buildable grass first. Bullets gained
  `getSplashRadius()` and the combat system resolves splash on impact: enemies
  of the struck anchor's alliance within the radius take
  `floor(splash * (1 - (d/r)^2))` (quadratic falloff, clamped non-negative,
  entities only, the direct target keeps eating only the direct hit, the
  shooter's own side and neutrals are immune, chunk-scoped like the other
  combat queries); tank-shell carries radius 2 with splash 2. The soldier
  movement test walked back to a single direct move - the livelock workaround
  is retired.
### Changed
- Server-side support batch for the game client: `OcEngineApiRender.getInstruction`
  dropped its x/y parameters (position travels with the payload instance; the
  text instruction shrank to `kind:id`, pipes are chunk-scoped so the client
  places them by their chunk), `OcApiEntity` gained `radius` (selection rings
  draw with the server-side radius, the tick-collector rows carry it), the
  server gained `GET /public/ping` (serverTime for RTT and clock alignment)
  and a richer bootstrap (`engineName`, `mapName`). The test content plugin
  turned hostile: an `undead` absolute-enemy team, the entities `zombie`
  / `demon` / `hellhound` (plus the `hellfire` bullet and `inferno` weather),
  a second `hell` map with its own dimension (deterministic derived seed), a
  1%-per-new-chunk hostile spawn roll (deterministic per chunk coordinates,
  world cap 64), and night zombie spawns under the fixed convention
  `time % 24000 in [13000, 23000)` (cap 32) - the engine dimension clock has
  no day/night semantics, so the content layer owns this convention and every
  consumer reads it through one gate. All spawns go through the engine handoff
  on the engine thread with per-event deterministic seeds.
### Added
- The OC plugin's temporary debug page became the real game client: a canvas
  world view (tile palette layer with per-chunk offscreen caching, vector
  sprites ported from the texture drafts for player/base-truck/builder-unit
  /soldier/zombie/demon/hellhound, buildings by footprint, tank hull plus an
  independently rotating turret layer, selection rings at the server radius,
  dashed order waypoints) inside a single rAF loop with frame-rate-independent
  interpolation (server positions are discrete; display positions exponentially
  approach an extrapolated target so movement looks continuous), camera zoom
  and edge/arrow-key panning, and a TopNav-integrated shell. Input: left click
  selects, drag box mass-selects, right click moves (or attacks a clicked
  enemy), double click attack-moves, empty click clears. The bottom selection
  panel lists type/health/shield/order state, factory details with produce and
  trainable recipe search, carrier contents with unload, inventory entries
  that drag onto friendly units to issue transfers, building entries with a
  searchable build placement mode; entries shrink per unit type (persisted);
  multi-select renders one representative and batch-dispatches commands to
  every capable unit. The right panel classifies the selection (combat ->
  engineer -> buildings), F3 opens the debug overlay (Server masked until
  hovered, Ping from the new /public/ping, Engine/Map from the enriched
  bootstrap, Dimension, and the mouse position in world coordinates), a radar
  minimap sits top right, and the left rail gained dimension-switcher, codex
  (searchable registries with creation-time-as-date) and local help panels.
  The event bus connects on login, subscribes per dimension, reconnects after
  3 s and re-subscribes automatically.
### Fixed
- The combat system no longer rotates an entity toward its attack target:
  entity rotation follows movement only (the movement system), while the
  turret instance's rotation tracks the target - an entity now faces the enemy
  only when it moves toward it. A new combat test pins the split (turret
  turns 0.25 revolutions north while the hull keeps its heading).
### Fixed
- Comparison SOE: `uncachedMagnitudeCompare` re-dispatched the raw (uncanonicalised)
  arguments to `compareUnsigned`, so a pair whose foldable tower labels canonicalise
  to exacts (`10{1}2` -> `10^10`, grid-fitted overflow towers `10^1000` -> exact)
  looped `compareUnsigned -> compareMagnitude -> uncachedMagnitudeCompare` forever;
  the canonical shapes now travel with the dispatch, clearing the
  add-overflow and subtract-negative-overflow StackOverflowErrors.
- 71 misused `@NonNull` annotations swept out of every library except
  oc-googology, verified against an IDEA-headless inspection run (same engine
  as the local one): the three client templates' body-reading layers now fail
  fast with `Objects.requireNonNull` instead of lying `@NonNull` declarations,
  `OcApiCommand.type` is honestly `@Nullable` (the service explicitly answers
  400 on a missing type), 26 annotations on primitive positions and five
  `Optional<@Nullable>` type arguments were removed, and nullable results of
  `Map.get`/`Queue.poll` are declared as such. IDEA warning counts after the
  sweep: NullableProblems 38 → 0, DataFlow 326 → 1 (a documented business call:
  whether a missing room-member row counts as a member in
  `OscServerUpdateService`). Repo at 253 tests green with a new fail-fast test
  for the empty-body path.

### Added
- Three new operation pieces for the engine surface: `OcEngineApiEntityRecipe`
  (unit-training recipes mirroring `Recipe` — recipe users, input stacks, the
  trained unit; `TrainOrder` now carries the recipe and pays its inputs at the
  factory before spawning, with the rally-chained MoveOrder kept); boarding —
  `BoardOrder` marches a unit to a carrier and stows it (capacity and entity-tag
  filters enforced, the passenger freezes inside the carrier until ordered out)
  and `DebarkOrder` pops passengers back into the world around the vehicle;
  and `AttackOrder` targets widened from entities to any instance — attacking a
  building marches to its footprint, batters shield-then-health, and lifts dead
  buildings off their tiles.
- The tick pipeline is orchestrated by an explicit ordered list (`order()` is
  gone — list position is execution order, insertion means putting a system in
  the list). Standing instructions gained `loops` (0 = infinite) and
  `intervalTicks` rate limiting (issuance-gated, packet-pacing semantics:
  only a real dispatch consumes the window) with loop exhaustion
  self-deregistering. Chunk streaming prefetches the chunks under movement and
  attack routes, and an LRU budget (`maxLoadedChunks`, default 256, wired to a
  server property) evicts entity-free chunks oldest-first — together closing
  the "streamed world" gap.
- The command channel speaks kebab-case end to end: `OcApiCommandType`
  serializes as `"move"` / `"attack-move"` / `"instruction-set"` …
  (`@JsonValue`/`@JsonCreator`, legacy uppercase still parses), with new
  `board`/`debark` types, `TRAIN` resolving `OcApiEntityRecipe` by name, and
  instruction persistence carrying `loops`/`intervalTicks` through Mongo
  restore. oc-client and the web console speak all fifteen commands (the
  console grows board/debark and loop/rate inputs). Repo at 252 tests green
  (engine 85, server 57, oc-client 18), client build clean.

### Changed
- Constructors swept across every library to the Lombok pair: pure
  field-assignment constructors became `@RequiredArgsConstructor` at their
  original access (twelve in oc-engine alone), `OsaServerVerificationCode`
  gained its missing `@RequiredArgsConstructor`, and every kept hand-written
  constructor now carries a why comment (super delegation, kind dispatch,
  derived state, singletons). Fields never hold `Optional` — concrete type +
  `@Nullable` only, Optional reserved for business-logic may-be-empty returns;
  the rule (plus "value types never take `@NoArgsConstructor`") is recorded in
  `CODE STYLE.md`.
- The engine API lost its duplicated declarations: a new `common` contract
  package now holds the shared method sets in a two-part taxonomy, finalized by
  hand — `common/container` for the collection-bearing mixins (the seven
  component containers `FactoryContainer`/`CarrierContainer`/… are
  instance-element-only with no generics, plus `ActionContainer` and the
  generic `TagContainer<T>`) and `common/field` for the field-level
  `OcEngineApiHasXxx` mixins (`HasRender`, `HasTexture`, `HasIcon`, `HasRotation`,
  `HasLocation<L>`, `HasTarget`, `HasTeam`, `HasHealth`, `HasShield`,
  `HasHealthMetadata`, `HasShieldMetadata`, `HasCapacity`, `HasFlow`,
  `HasFlowLimit`, `HasFilter<T>`, `HasTerrainBound`, `HasOrderQueue`,
  `InventoryHasEndpoints`). Interfaces re-declaring one of those sets just
  `extends` the mixin — the Type-level component lists moved back inline since
  containers are instance-only; targets and textures are plain `@Nullable URL`
  / `@Nullable EntityInstance` (no Optional); filter method names are unified on
  `getEntityWhiteList`/`getEntityBlackList` for both entity and item filters.
  The `ancestor` package stays the "what is it" base; `CODE STYLE.md` records
  the extraction rule; the `common` package deliberately ships without javadoc
  until the architecture settles. Engine 67 / server / repo tests green.

### Added
- The OrderQueue system, the unified model for every process operation: a new
  `order` contract package — `OcEngineApiOrder` (issuer, `OcGggNaturalNumber` totalWork,
  timeout ticks measured from when the order becomes current, 0 = unlimited) and
  the eight order types covering the full user operation surface (Move with lazy
  A* waypoints written back when the order starts and a 0.75 arrival radius;
  AttackMove pausing pathing for engagements; Attack pursuing with free fire;
  Build; Production; Train with a rally point that chains a MoveOrder onto the
  fresh unit; Load/Unload; Action skills). `OcEngineApiOrderQueue` extends
  `OccObservableQueue` (events, subscriptions and the Queue primitives ride
  along) with `current` and `progress` as `OccObservableValue`s, so lifecycle and
  per-tick progress flow out as events with zero glue; there is deliberately no
  cancel in the contract — implementations use the queue primitives. Queues are
  hosted on entity, factory and builder instances; `movementTarget` is gone.
- `OcEngineOrderProgressSystem` (phase 550) advances all work uniformly — lazy
  planning, timeout drops, completion handlers (produce into inventories, build
  onto tile instances, train + rally, load/unload with bus-flag backpack
  priority where the input/output flags only order the search, skill `run()`) —
  and Movement/Combat consume the movement-family orders (AttackMove pauses
  pathing while engaged, Attack pursuit steps toward the target). The five
  player-facing task types are retired; Transfer and Portal tasks stay as
  internal mechanics. Note: entity boarding rode out with the old tasks —
  Load/Unload orders move *items* between a location host and carrier bags.
- The command channel is pure JSON: `POST /private/command` takes a JSON body
  (no more thirteen form fields), answered with the stamped `OcApiCommand` as
  JSON; new `ATTACK_MOVE`/`TRAIN`/`ACTION` command types and their payload
  slots; a custom Jackson module round-trips `OcGggNaturalNumber` as strings; WS
  gains throttled `order-update` frames (hand-built JSON-safe maps, current
  changes immediately, progress every N ticks, configurable) and
  `GET /private/orders` returns a queue snapshot. oc-client submits JSON and
  reads order snapshots; the web console speaks JSON with the three new command
  types and shows per-entity order progress. Engine 67, server 53, oc-client
  17 tests — repo 229 green, client build clean.
- The API overhaul adaptation (owner-designed, ~71 files): tiles become a full
  Type/Instance pair — new `OcEngineApiTileInstance` (holds the optional standing
  `BuildingInstance`; chunks own a 64×64 instance grid, `setTile` swaps instances,
  buildings live on tiles instead of a chunk list) and `OcEngineApiTileTag`;
  `OcEngineApiPreciseLocation` replaces bare entity coordinates (cross-dimension
  position as one value object, re-bucketing on assignment); the `gt/team` package
  (`OcEngineApiTeam.isAlly/isEnemy/isNeutral/getColor` plus the three absolute
  ally/enemy/neutral implementations, default NEUTRAL on entities); `OcEngineApiAction`
  — client-callable skills as runnable types hanging off entities and buildings;
  `OcEngineApiLoadOrder`; attack/ movement targets lifted onto instances
  (`getTarget()` everywhere, tasks now mere state triggers); `OcEngineApiTask.cancel()`;
  the render layer rebuilt into animation scripts (`sprites` + before/after render
  command lists + `loops`, with `set-animation-frame` / `set-environment` / `sleep`
  commands); seven component interfaces moved to `gt/misc`.
- Adaptation across the stack: oc-engine implements the instance grid (per-chunk
  `t<n>` ids), tile-standing buildings with `buildingsIn`, precise locations with
  re-bucketing, teams/actions/targets, restored the instruction package against the
  moved misc imports and `EmptyTask.cancel`; oc-server maps DTOs from locations,
  tracks building dirt by tick-boundary tile scans (first-seen add, payload-diff set,
  vanished remove), re-fills `ChunkView.renders` (v2 per-palette-type single-color
  instructions — client unchanged, 4096-per-chunk drop), and keeps FTP tiles via
  per-cell `setTile` replay. oc-engine 58, oc-server 35, repo 199 tests green;
  web-client build green with zero changes.
- The render pipeline the API always intended: `OcEngineApiTile` gains
  `getRender()` and its `getTexture()` becomes `Optional<URL>` (empty by default —
  tile color now lives in the render, not a placeholder URL). New
  `OcEngineApiSingleColorRenderInstruction` in the render package: an immutable
  `{"type":"single-color","color":"#RRGGBB"}` bean, factory-validated
  hex, Jackson-serializable straight to the client (the API module itself stays
  Jackson-free).
- oc-engine: `OcEngineTile` carries its color and `OcEngineTileRender` (shared
  per-color singletons) emits the tile type's instruction; the six
  noise tiles pin deterministic colors (`*_COLOR` constants on the generator —
  water `#3b6ea5`, sand `#d8c690`, grass `#5a9e4b`, forest `#2e7d32`, hill
  `#8a8f98`, rock `#6b6f76`); the six retired tile placeholder URLs are removed
  from `OcEngineTextures`.
- oc-server: `OcServerChunkView` gains `renders` — one instruction per tile
  table entry, one to one with `palette` (loaded and unloaded paths both fill
  them); palette/indices and the FTP binary
  codec stay untouched for compatibility.
- web-client oc plugin: `ChunkCanvas` renders tiles from `renders` first (direct
  `instruction.color`, no local table) and keeps palette+indices as the fallback
  path — whose table is now aligned with the server's constants. Server/engine
  tests re-run: oc-engine 56, oc-server 34 (two new chunk-view contract tests
  asserting the Jackson output shape), full repo green.
- Temporary debug plugin `oc` in `web-client` (`src/plugins/oc/`, registered in
  `src/registry/plugins.ts` with a removal note): a single `/oc/world` console
  page against oc-server (:8082, new `/oc-api` Vite proxy with `ws: true`) —
  world bootstrap view, "enter world" (avatar spawn + event-bus connect +
  dimension-0 subscribe), 64x64 chunk canvas (palette-index tile colors,
  entity/building overlays, click-to-select), live entity table fed by WS
  `entity-update` add/set/remove, instruction panel (list + INSTRUCTION_SET form
  + per-row INSTRUCTION_CANCEL), a 13-slot raw command console and a WS frame
  log. Identity reuses the OSA JWT (`osa.jwt`), private REST calls auto-attach
  `Authorization: Bearer`, WS uses `?token=`. UI kept deliberately minimal — the
  official test plugin is yet to be designed.

### Changed
- oc render instructions redesigned to the type level contract (v2): a tile is a
  class, and all tiles of a class render identically, so
  `OcEngineApiSingleColorRenderInstruction` drops its `x`/`y` fields — the pinned
  JSON shape is now `{"type":"single-color","color":"#RRGGBB"}`, `renders[i]`
  maps one to one onto `palette[i]` (6 instructions per chunk instead of 4096)
  and the client instantiates the look per cell from the placement `indices`.
  The generic `OcEngineApiRender.getInstruction(x,y,payload)` signature stays for
  future per-instance renders; `OcEngineTileRender` ignores the coordinates,
  `OcServerEngineService.rendersOf` walks the tile table instead of the tile
  grid, and the loaded and unloaded chunk view paths emit the same 6-entry list.
  The web client's `renders` main path (4096-length check) now falls back to
  palette+indices until it adopts the v2 shape.
- oc-googology nullability sweep over all 32 main classes: 654 `@NonNull` and 30
  `@Nullable` placements, annotated by what the code actually guarantees — genuinely
  nullable spots only (the kind-dispatch inactive fields of LadderOrdinal/
  LadderArgument/InaccessibleCardinal/IndexLevel, Natural's volatile comparison
  caches, `Natural.parse(String)`, `CalcEngine.execute(String)` and three more
  parameters that really receive null). Primitives, `Optional` returns, enum
  constants and locals stay unannotated.
- oc-googology constructor sweep completed: the last pure-assignment constructor
  (`CalcEngine.Parser`) converted to `@RequiredArgsConstructor(PRIVATE)`; every
  remaining hand-written constructor (kind dispatch, enum, deriving tools) now
  carries a comment stating why. The module gained the JetBrains annotations `api`
  dependency plus `requires org.jetbrains.annotations`.
- Six pre-existing illegal Unicode escapes in oc-googology javadoc (`\uparrow`)
  fixed — they blocked every clean rebuild.
- ResponseEntity annotation positions fixed repo-wide: 101 method-level annotations
  across 24 controller/service files (oc-server, osa-server, osc-server) moved into
  the body type argument — `ResponseEntity<@Nullable T>` where a `.build()` error
  path exists, `ResponseEntity<@NonNull T>` where every path carries a body,
  `ResponseEntity<Void>` left bare; 18 files switched from Spring's `Nullable` to
  JetBrains `Nullable` per `CODE STYLE.md` §4.
- `CODE STYLE.md` updated: §4 gains the "annotations state facts, not hopes"
  discipline and the `ResponseEntity` body pattern; §6 codifies the
  `@RequiredArgsConstructor` sweep for pure field-assignment constructors and
  honest nullability on value types.
- `OcEngineTransferTask.isDone()` restored through Lombok (the field-level
  `@Getter(NONE)` suppressor retired alongside the hand-written accessor pair) so
  the instruction system compiles again after the Lombok retune.

### Fixed
- Repo housekeeping riding along: Gradle wrapper 8.13 → 8.14.8 and stale
  version-catalog entries (okhttp/cglib/math3/jocl/jsoup) removed.

### Removed
- The standing logistics instruction subsystem is gone. The `oc.engine.api.instruction`
  package (`OcEngineApiInstruction`, `OcEngineApiInstructionMode`,
  `OcEngineApiLogisticInstruction`), its engine implementation
  (`OcEngineInstructionSystem`, `OcEngineLogisticInstruction`), the `OcEngine` instruction
  registry and `register` / `cancelInstruction` handoff, and the `instructions` pipeline
  phase were removed; `OcEngineApiEngine.getInstructions()` is gone and the pipeline now
  ends at regeneration. On the server the `INSTRUCTION_SET` / `INSTRUCTION_CANCEL` commands,
  their payload slots, `OcServerApiInstruction` documents and DAO,
  `GET /private/oc/instructions`, the boot restore and the `instruction-update` WS frame
  were deleted; the client lost the matching types, endpoint and event union member. No
  instruction was ever persisted or issued on the live server (no
  `ocServerApiInstruction` collection and zero instruction commands in the command log), so
  no data migration is needed. Pipes (the inventory-owned `pipes` list, pipe flow
  regeneration and `pipe:<id>` render instructions) are untouched; direct `TRANSFER`
     command tasks and `OcEngineLogisticSystem` remain.
- The stale extensionless root `readme` from the pre-OC era was deleted; its Alpha 1.0–1.2
  notes already live in this file's Alpha 1.x sections, and README.md is now the single root
  readme. The root README's module notes were refreshed for the current tree (no instruction
  layer; the `OcEngineApiLogisticSystem` contract; the `oc` client plugin and the unified
  Vite proxy), and it now links TODO.md.

 ## Alpha 2.2 Final (2026-11-29)

### Added
- New `projects/oc/oc-client` module: `OcTemplate` (the `FtpTemplate` shape) over
  Spring `RestClient` covering the oc-server contract — `getWorld()` (bootstrap
  record), `getChunk()` (palette + row-major `int[]` indices matching the FTP
  codec), `getEntities()`, `submitCommand()` (single method with `@Nullable` slots
  mirroring the server's 13 form fields, `INSTRUCTION_SET`/`INSTRUCTION_CANCEL`
  included), `getPlayer()` (first call triggers avatar spawn on the server),
  `getInstructions()` — plus `OcTemplateEventBus`, the WebSocket client with
  per-event dispatch, idempotent subscriptions, dimension-interest subscribe frames
  re-sent on reconnect, and a 3-second reconnect delay. 14 tests, all green.
- Root quick-start task `runOc`: opens osa-server (:8080) and oc-server (:8082) in
  their own console windows, OC waiting for OSA (it pulls the OSA JWKS at startup).

### Changed
- Root README module table extended to the fifteen-module layout; the Chinese
  summary mentions the Alpha 2.2 stack build-out.

### Fixed
- oc-server wiring: `OcServerEngineService` was declared `@Service` but the module
  has no component scanning, and with two Lombok constructors Spring picked the
  no-args one leaving every dependency null. It is now created by a hand-written
  `@Bean` method in `OcServerEngineConfiguration` (the osc-server convention),
  with a comment explaining why an `@Import` would silently misbehave.

### Verified end to end
- With a local MongoDB and a throwaway FTP server (osftp defaults), `bootRun` of
  osa-server then oc-server came up cleanly; `/public/world/bootstrap` returned the
  persisted seed, `/public/chunk` served noise terrain (water/sand/grass/forest/
  hill/rock palette), unauthenticated `POST /private/command` was rejected 403, and
  the 30-second save cycle wrote `oc-chunk/0/0_0.bin` through osftp to disk.

## Alpha 2.2 Sync (2026-11-29)

### Added
- New `projects/oc/oc-server` module: a Spring Boot 3.5.6 game server (port 8082)
  hosting oc-engine, layered after osc-server. JWT authentication via the OSA JWKS
  endpoint (`Bearer` and `?token=` for the WebSocket handshake) with lazy
  `OcApiPlayer` creation; WebSocket `/private/event-bus` frames
  (`entity-update` per tick with per-session dimension interest, `chunk`,
  `instruction-update`); REST `GET /public/world/bootstrap`,
  `GET /public/chunk`, `GET /public/entities`, `POST /private/command` (13 form
  fields, ownership-checked, translated to engine tasks/instructions),
  `GET /private/player`, `GET /private/instructions` — all errors as status code +
  `description` header.
- Persistence per the approved data flow: MongoDB (`oc` database; hand-rolled
  `MongoTemplate` DAOs for player/world/entity/building/command/instruction,
  health/shield round-tripped as Natural-parseable strings) plus FTP chunk-tile
  blobs through osftp-library (`oc-chunk/<dim>/<x>_<y>.bin`, versioned int-palette
  codec with fast-fail). Tick and save run on one single-threaded scheduler
  (100 ms tick, 30 s save) so saves never race the engine; REST threads only touch
  the hand-off surface.
- A deterministic default content set: two items and tags, one smelting recipe, the
  per-player `avatar` entity with a bag inventory, a 2×2 warehouse building with
  stock and assembler components, a build recipe, rain weather (six noise tiles ship
  with the engine).
- Entity dirty-tracking samples the tick boundary (bullets share the entity list
  and filtered out — the library bridging cast would explode on them, verified via
  javap) while buildings keep real Occ subscriptions; removed ids are deleted from
  Mongo before the upserts of the same tick. Instructions persist and restore on
  startup (unresolvable ones are skipped with a warning until re-issued).
  Avatars auto-spawn on the first `/private/player` visit so ownership checks and
  MOVE have something to act on.
- 32 unit tests (codec round-trip, command translation, ownership, JWT filter,
  dirty tracker, tick collector, instruction restore) — two real defects caught and
  fixed in the process (`List.remove(Integer)` boxing trap; listener cast failure
  from bullets).

## Alpha 2.2 Update (2026-11-28)

The stack build-out: observable collection implementations, the engine that
implements oc-engine-api, the server contract module and the first two Template
client libraries.

### Added
- oc-collection-library now ships implementations for every `OccObservable*`
  interface: package-private `Default*` decorators adapted from the pre-rewrite
  implementation (snapshot dispatch, re-entrancy safety, real-change suppression,
  full leak-path interception on List/Map), a brand-new observable `Queue`
  (ArrayDeque-backed), unmodifiable views, the public `Occ` factory and additive
  `subscribeOnXxx(...)` methods returning the new `OccSubscription` (idempotent
  close). 170 JUnit assertions — the ported 127 self-check assertions one-to-one
  plus 43 new Queue checks — in 9 test classes; module READMEs restored.
- oc-engine-api gained the Instruction contract layer modeled on the render
  package: `OcEngineApiInstruction` marker, `OcEngineApiLogisticInstruction`
  (source/target inventories, item tag white/blacklists, `OcGggNaturalNumber` amount,
  mode), the `OcEngineApiInstructionMode` enum (`TRANSFER` / `KEEP_STOCKED`) and a
  type-safe `OcEngineApiEngine.getInstructions()` default over the registry
  mechanism. Its module-info now exports all packages (a latent defect: none were
  exported before).
- New `projects/oc/oc-engine` module implementing the whole engine API on
  algorithms ported from the pre-rewrite oc-rts-engine (commit `ee30417`):
  a deterministic single-threaded 9-phase tick pipeline (chunk loading, task
  routing, A* movement, combat with flying bullets and anti-bullet interception,
  production and building, logistic transfers, portals, regeneration,
  instructions); the one-shot task family (Move/Build/Produce/Attack/Transfer/
  Load/Unload/Portal, stamped with issuer and creation tick, unknown tasks falling
  back to `Runnable.run()`); `OcEngineLogisticInstruction` plus the instruction
  system (KEEP_STOCKED auto-refill, TRANSFER self-deregistration, cancel by name);
  render strategies producing text instructions; quantities throughout via
  `Natural`. 56-test suite including a byte-identical determinism double-run.
- New `projects/oc/oc-server-api` contract module: player / world / dimension /
  chunk meta / entity / building / command (10 command types including
  `INSTRUCTION_SET` / `INSTRUCTION_CANCEL`) / instruction DTOs and DAOs in the
  osc-api style, with `_FIELD` constants and Natural-parseable quantity strings.
- New `projects/osa/osa-client`: `OsaTemplate` (the `FtpTemplate` shape) over
  Spring `RestClient`, covering every OSA endpoint with automatic Bearer handling,
  plain-text JWT login, multipart avatar uploads and the status + `description`
  error contract (falling back to the `/error` JSON `error` field); 10 stubbed
  tests — one of which caught a missing Authorization header that was fixed.
- New `projects/osc/osc-client`: `OscTemplate` (all 30 OSC endpoints) plus
  `OscTemplateEventBus` — a Spring WebSocket client for `/private/event-bus` with
  per-event dispatch, idempotent subscriptions, a generation probe so failed
  handshakes still reconnect after 3 seconds, and manual disconnect suppression;
  12 tests.

### Changed
- osftp-library: the `lbi` package (library interface) is renamed to `api`
  (`OsftpLibraryProperty` class unchanged); the new client libraries follow this
  convention for their property SPI.

## Alpha 2.1 Update (2026-11-28)

### Changed
- Renamed `LICENSE` to `LICENSE.md` and `readme` to a full `README.md`.
- Added this `CHANGELOG.md` and a repo-wide `CODE STYLE.md`; the former
  `Client-Style-Spec.md` was merged into `CODE STYLE.md`.
- All projects that ship tests now uniformly use JUnit 5 (the Spring Boot default):
  the oc-googology self-check suite was ported from the in-repo check framework to
  JUnit Jupiter, and every Spring module wires `spring-boot-starter-test` with
  `useJUnitPlatform()`.
- oc-googology now uses Lombok and follows `CODE STYLE.md`.

## Alpha 2.1 Sync (2026-11-28)

- Working-tree sync point after the rewrite era; no functional changes.

## Alpha 2.1: Rewrite (2026-11-20 – 2026-11-28)

The monorepo rewrite: Omni Spring Library N Service and Clients were merged into this
repository, and the browser client was rebuilt as a Vue shell.

### Added
- Merged Omni-Spring-Library-N-Service into the monorepo as `projects/osa`,
  `projects/osc` and `projects/osftp`; adapted Gradle and README to the merged modules
  and untracked the coordination file.
- Merged the Clients repository into `web-client/` and adapted it to the monorepo.
- `osc-api` contract module (request/resource/social DTOs + DAO interfaces, `OscApi`
  prefix) for the Omni Spring Chat Server.
- `osc-server` 2.1a: OSA-companion chat server (WebSocket, rooms, files, social
  requests), OSA-aligned avatars, room member listing.
- `oc-collection-library`: the observable collections foundation of the rewrite
  (`OccObservableList/Map/Set/Queue/Value`).
- Root quick-start Gradle tasks `runOsa`, `runOsaOsc` and `runOsaOscClient` that open
  each service in its own console window and wait for readiness.
- `Client-Style-Spec.md` and the OSC fix-request handover sheet were tracked at the
  repo root.
- osa-server module README documenting endpoints, auth flow and conventions.
- Email field with code-verified registration, username search, a whoami endpoint and
  dual-mode profile update.

### Changed
- Unified licensing under one repo-wide GPLv3 `LICENSE` and removed the GPL-3 headers
  from the merged sources.
- osa/osc nullability pass: JetBrains `Nullable` with plain `requires` (a static
  `requires` broke Lombok), type positions annotated `@NonNull`, nullable fields marked
  Spring `Nullable` per actual emptiness.
- osa-server JWT switched to an Ed25519 key pair with a `kid` header; the public key
  endpoint became a standard JWKS via the jjwt Jwks API, moved to the RFC 8615 canonical
  `/.well-known/jwks.json`; CORS simplified to wildcard origins/methods/headers;
  multipart yml syntax fixed, Spring-managed `MongoClient` adopted, CORS unified in the
  security configuration; the Mongo URI missing its database name was fixed.
- Extracted `osa-api` 1.0a as a contract module with the `OsaApi` prefix, folding
  `SecurePair` into `OsaApiStringUserSecurePair`.
- `avatarFileId` dropped from the OSC chat user contract.
- The `extra-java-module-info` plugin switched to the gradlex ID.
- osftp-library fixes: heartbeat lifecycle, hidden `FtpTemplate` state setters, guarded
  `FtpPath.toParent`, normalized `Ftp` bean names.
- The five osc-server defects from the web-client handover report were fixed.
- Browser client rewritten as a Vue shell with a plugin registry.
- GraalVM native plugin removed from osa-server (upstream leftover, not planned for use).

## Pre-rewrite development run (2026-10-11 – 2026-11-15)

A long development run that built the OC game platform: headless RTS engine, game
server, browser client and the googology math core. These commits predate the monorepo
merge and are grouped by theme.

### Googology / oc-googology
- Added the googology number library and switched engine quantities to it, then extended
  it to hyperoperations at transfinite ordinal levels.
- Comparison machinery: bounded-budget transfinite tower comparison, a four-valued
  comparison with truncation, certificates and caching, more decided pairs (base ten log
  distance, recursive descent, level order), the collapse-law ruling, the base-ten
  promotion pin (step-by-step reduction stops at height eight), transfinite successors
  versus finite levels through an explicit lower bound, `PROBABLE_LESS` /
  `PROBABLE_GREATER` separating proofs from leans.
- Bashicu matrix ordinals in standard form with their order, expansion of Bashicu
  matrices plus the non-recursive variant, a register of named ordinals above the matrix
  limit, the transfinite matrix function starting the ordinal ladder, the non-recursive
  segment with arguments separated from values, the omega-alpha rungs, the cardinal
  register as the last ladder stage, functions replacing the register for the
  inaccessible hierarchy, omega values as subscripts of the omega step, recursion-type
  layering.
- Division, log and level-resolved inverses, ASCII/LaTeX export and the
  ordinal-rendering register; `OcGggNaturalNumber` interface with `BmsOrdinal` implementing
  `OcGggOrdinal`; Cantor normal form removed in favour of Bashicu matrix as the default.
- Debugging calculator REPL with a Gradle `calc` task, parentheses in its grammar and
  expression argument slots, the BMS bad-root expansion exposed as the `ordexp` command
  and a sharpened `ordcmp` verdict; hyperInverse tower proofs (structural-base anchoring,
  ladder descent, cross-base tower sandwich) and the structural logarithm floor fix.

### Engine (oc-engine-api / RTS engine)
- Headless RTS engine: chunked terrain, formations, production, warehouse economy and
  animation data; documented the engine and fixed the defects the documentation pass
  uncovered; oc-engine modules replaced by the `projects:oc:oc-rts-engine` scaffold
  after a WIP refactor.

### Game server
- Added the Omni Com game server: users, encrypted TCP, plugins and periodic saving; a
  read-only debug plugin with its CLI over a minimal request seam; server module docs and
  protocol translation.
- Pure JDK WebSocket plus static file endpoint with browser client and protocol;
  same-origin WebSocket clients and a hello-world plugin; textures served from plugins;
  account registration from the browser.
- World content driven by plugins, with the classic plugin (five tiers), its economy and
  an enemy AI; engine combat for melee units; a ticking world streaming snapshots to the
  browser.
- Dimensions: several independent maps per world, dimension travel, gateway shipping and
  per-dimension snapshots, with docs and reservation-gap fixes; cross-dimension supply
  claims corrected and pinned.
- Unbounded terrain: deterministic noise instead of a flat map, a chunk budget instead
  of a finite grid, the unbounded world hosted server-side, windowed snapshots streamed
  as the camera moves.
- Static world data served once via `/world/bootstrap`; versioned bootstrap payloads
  refetched when a dimension is added at runtime; `contentVersion` changes pushed via
  NOTIFY frames on the game WebSocket.
- Configurable bot system replacing the single hardcoded enemy.

### Browser client (pre-rewrite)
- Real game view: Canvas renderer, camera, atlas and the textures contract; a Minecraft
  style 16x16 terrain atlas as the tested default material set; all classic materials
  converted to SVG.
- RTS interface work across many rounds: unit selection (double click, marquee,
  prioritise units over buildings), control groups, command bar (Rusted Warfare style
  bottom bar), toasts replacing the permanent log, minimap, building-site legality,
  warehouse panel, income and queues, production/progress displays, translucent panels,
  hover tooltips and thumbnails, inventory and full resource page, engineer button,
  turrets, shift-queued build tasks, logistics surface, camera follow, crosshair and
  sweep flash, personal markers and a way home, batched upgrades, cooperative builders
  and pooled haulers, engineer repair/resume/reclaim with paths and waypoints,
  building upgrades, lumber camps as the wood source, attacks on buildings, warehouses
  with unreachable-site refusal, planned-site blocking, forced hauls, upgrade-only
  turret tiers, right-click assist, enemy outposts, building-aware pathing, hell gates,
  variant and unit upgrades, wild spawns, round-art assets.
- Accounts kept their faction, idle disconnects stopped, display names shown;
  resources displayed and units coloured by side; movement interpolated; chrome
  restyled in greys with the project icon; JetBrains Mono for the interface; settings
  page and a local music player matching the owner's stylesheet; KaTeX for LaTeX
  rendering; i18n registry with localized build/order labels and served-label resolution
  through the client dictionary; login pending state, unit trails, dimension-filtered
  markers and own cargo tags from playtester rounds; command grammar controls plus a
  starting base for joining players; faction anchors gated by dimension; sprite anchors
  centred against the server anchors; placement ghost driven by the served terrains
  table; the context gate counts the gateway section; bodies kept out of own footprints
  and wall clicks resolved beside the building; wall-face grind fixed, hell's buildable
  terrain served, travel and training gated through unfinished buildings; wall detours,
  body collision, gate pairing, fight resumes and the speed ramp fixed.
- Command grammar controls given to the browser, logged-in players commanding units and
  paying for buildings.

### Documentation / docs site
- Bilingual documents: large-cardinal reference and fake-googology exercise with Chinese
  versions; cardinal hierarchies built from limit points instead of fixed points; the
  Chinese inaccessible-cardinal extension; Bashicu matrix reference kept pinned to a
  revision and moved to `documents/AI/bms`; READMEs made bilingual with English as the
  default language; engine API appendix audited against the source; the classic gameplay
  stack documented with check counts refreshed; a bilingual handoff task document for
  the next contributor; owner Q&A recorded with doc drift fixed; todo list regrouped and
  the vanilla implementation plan written; the googology decoupling (item 72) recorded.

### Platform
- GNU GPL text removed from the two module build files.
- Gradle user home kept inside the checkout for sandboxed builds.

## Alpha 2.2 Indev: Omni Com Googology updates 1–5 (2026-04-02 – 2026-05-20)

- Five indev sync milestones of the Omni Com Googology work.

## Alpha 2.1: Omni Com Engine update (2026-03-15)

- Engine milestone after the OC creation.

## Alpha 2.0: Omni Com Api update (2026-02-04)

- API milestone after the OC creation.

## Created OC (2026-01-25)

- Omni Com was created; the repository restarted the version line at Alpha 2.x.

## Alpha 1.2 Sync (2025-11-16 – 2026-07-06)

- OSA refactors: JWT tokens added to OSA-Server (HTTP Basic plus form login removed),
  and the OSA client (served at `(host)/public/osa/index.html`) added from the Clients
  repository.
- Known bug fixed-era note: in Alpha 1.1 changing a user's name desynced avatar data
  from the FTP DAO; Alpha 1.2 tracked the follow-up syncs.
- Several later sync commits (2026-06-30 – 2026-07-06) uploaded the final Alpha 1.2
  state after the OC line had already started.

## Alpha 1.1 Sync (2025-11-16)

- Bug-era release: renaming a user desynced its avatar data and the FTP DAO could not
  recognize it (fixed in the Alpha 1.2 line).

## Alpha 1.0 (2025-04-20 – 2025-11-15)

- The original Omni Spring Library N Service: after deleting a number of toy projects
  (including the old OSP), two projects remained: OSFTP, a light-weight FTP client
  library used by OSA for storing user avatars, and OSA, a simple authorization and user
  information database server.
- Regular sync commits, ending with `Alpha 1.0 Final` and `Alpha 1.0 Quick Fix`.

## First Commit (2025-04-20)

- Repository created.
