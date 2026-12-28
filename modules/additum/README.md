# Additum

NeoForge 26.3 mod (MIT). Adds armor sets, companions, placeable blocks and creatures with `.glb` models from JSON files.
MCglTF 26.3-2.5.4 on the client is optional: without it .glb models are not drawn. Server and clients need the mod; only the server needs the definitions.

The mod ships no models or items of its own: a server adds them, and players receive them when they
connect. **[Tutorial: adding your own content](docs/tutorial.md).**

The one exception are four pets drawn by the game itself. A fresh installation gets
`config/additum/companions/{baby_fox,baby_rabbit,phantom,squid}.json`. None can be crafted; each turns up in village
chests (3 % each). Edit `loot` or `recipes` to change that, or delete a file to remove the pet; it is not written again.

| Pet | Right click with an empty hand (as shipped) |
|---|---|
| Baby fox | stays or follows |
| Baby rabbit | the owner gets a carrot, once a minute |
| Phantom | anyone opens their **own** ender chest, once a minute |
| Squid | anyone gets darkness for 3 seconds |

A right click can be set for each combination of keys: `plain` (none), `sneak` (Shift), `sprint` (Ctrl) and `alt`
(Left Alt; players can rebind all three), joined with `+`. A combination that is not listed counts as `sneak` or
`plain`, so only what differs has to be written.

| Field | When | Values | Default |
|---|---|---|---|
| `clicks` | on a following pet | an action, see below | `plain`: `stay`, `sneak`: `pose` |
| `uses` | its item in hand | `toggle`, `ender_chest`, `crafting`, `none` | `toggle`; `sneak`: first of `abilities` |
| `place.keys` | on blocks and companions with `place` | keys that must be held | any |

```json
"clicks": {"plain": {"action": "give", "item": "minecraft:carrot", "cooldown": 60}, "sneak": {"action": "pose"}},
"uses": {"plain": "toggle", "sneak+alt": "none"},
"place": {"keys": "alt"}
```

Actions of `clicks`: `stay` (wait here or follow), `pose` (next pose it waits in), `none`, and the rewards `give`
(`item`, `count`; needs a `cooldown`), `effect` (`effect`, `seconds`, `amplifier`), `ender_chest` (always the chest of
the player who clicks) and `crafting`. A reward needs an empty hand; with something in hand the owner can still tell
the pet to stay. `"anyone": true` lets other players use a reward while the owner is nearby. `cooldown` is in seconds,
belongs to the clicking player and the kind of pet and ends when the server restarts.

`ender_chest` and `crafting` in `uses` must also be listed in `abilities`, which opens them by key without any wait.
`follow.hover` lets a pet float that many blocks above the ground; `follow.bob` (up to 1 block) makes it drift
up and down from there, once every `follow.bob_period` seconds.

Armor, and later tools and weapons, take no `place` and no click actions: they behave as in the game and get
into the world on an armor stand, an item frame or another mod's pedestal.

Everything else can be set down as a block if it has `place`, whether it has a model of its own or looks like
an entity or block of the game. The shipped pets and orbs use `"place": {"keys": "alt"}`.

## Creatures (mobs and bosses)

`config/additum/entities/<name>.json` makes a creature: friendly or hostile, with its own behaviour, trades, abilities
and phases. Nothing ships by default. Four to copy are in `examples/config/entities/`: a trader, a hostile brute, a
boss with three phases and a wild capybara, which needs a companion `kapybara` with its model. Get one with its spawn egg (creative tab, or
`/give @p additum:mob_egg[additum:definition="storm_warden"]`) or with
`/summon additum:hostile_mob ~ ~ ~ {definition:"storm_warden"}` (`additum:mob` for a friendly one).
The files stay on the server: players are told only what a creature looks like.

| Field | Meaning | Default |
|---|---|---|
| `id`, `name` | definition name and names by language | required, the id |
| `hostile` | a monster: gone on peaceful, golems attack it | `false` |
| `look` | one of `entity` or `block` (of the game or of another mod), `model` (a `.glb` of its own, see below) or `companion` (the model and animations of an Additum companion); `scale`, `baby` (only for an `entity`) | required |
| `attributes` | `max_health` (up to 1024), `movement_speed`, `attack_damage`, `attack_knockback`, `armor`, `follow_range`, `knockback_resistance` | a villager-sized mob |
| `ai` | see below | a hostile one hunts players, a friendly one wanders |
| `abilities` | `area`, `shoot`, `dash`, `effect`, `summon`, `heal`; used on its target every `every` seconds within `range` | none |
| `phases` | each starts at `below` (part of full health) and may change `look`, `attributes`, `ai`, `abilities`, `equipment`, and have `invulnerable` seconds, a `message` and a `sound` | none |
| `equipment` | what it holds and wears: `mainhand`, `offhand`, `head`, `chest`, `legs`, `feet`, each as `{"item" or "definition"}`. It never drops them; a phase with `equipment` replaces them all. A held weapon or worn armor adds to `attributes`, as for any mob of the game. Drawn only on an `entity` look that can hold or wear | nothing |
| `trades`, `restock` | `buy`, `buy2`, `sell` as `{"item" or "definition", "count"}`, `uses`, `xp`; seconds to restock | none, 1200 |
| `drops`, `xp` | `item` or `definition`, `min`, `max`, `chance` | none, 5 |
| `boss_bar` | its colour | no bar |
| `reset_after` | seconds without a target before it heals, returns home and starts over | 0, never |
| `persistent`, `fire_immune` | | `true`, `false` |
| `natural` | appears by itself near players: `biomes`, `chance` per player every 10 s, `max_nearby`, `dark` | only eggs and commands |

A `model` is a file in `config/additum/models/`, sent to players like any other. It may have `animations` (the names
of `idle`, `walk`, `extra` and `rest` inside it, as for a following companion), `yaw` in degrees for a model that does
not look towards +Z, and `wear`, `variant` and `mirror`. It is as large as the file says times `scale`, and so is what
can be hit (from 0.2 to 8 blocks, before `scale`). Without MCglTF it is not drawn.

```json
"look": {"model": "capybara.glb", "scale": 0.6, "animations": {"idle": "Blink", "walk": "Walk"}}
```

`ai`: `attack` (`none`, `melee`, `ranged`), `targets` and `flee` (`"players"`, `"monsters"` for targets, or entity ids),
`retaliate`, `alert_allies`, `follows` (an item), `wander` (0 stays put), `stay_within` (blocks around where it first
stood), `look_at_players`, `swim`, `panic`, `attack_speed`, `shot_every`. An `ai` replaces the usual behaviour as a
whole; in a phase it replaces the one before.

Editing a file changes the creatures already in the world after a restart. Removing a file leaves them standing,
inert, until the file returns. A wrong id of an item, entity or effect stops the server with its name.

Not yet: attack animations of a `.glb` model or of a look that does not swing an arm (such as an iron golem's),
dialogue; see the [roadmap](docs/roadmap.md).

## Build and test

A Gradle build of its own, run with the repository's wrapper from the repository root. It needs JDK 25 and the MCglTF
jar (compile only):

```powershell
.\gradlew.bat -p modules/additum "-PmcgltfJar=<path to MCglTF-NeoForge-26.3-2.5.4.jar>" build
```

The jar appears in `modules/additum/build/libs/`. The checks that need real models run when you add
`-PadditumConfig=<config/additum folder>` (and `-PadditumPetConfig=<folder>` for the animated pet).

The game tests run the creatures on a server: add `runGameTestServer` instead of `build`; `runClientSmoke` plays a muted client once and writes
`SMOKE PASSED` or `FAILED` to its log. What is unfinished is in the [roadmap](docs/roadmap.md).

`examples/config/` holds definitions; their `.glb` models and pictures are not in the repository, except the icons of
the invisible "holy" set.

## Servers

While a player connects, the server sends its definitions, models and icons. The client keeps them in
`config/additum/server/` (cache by hash, one file at a time, at most 256 MB with the longest unused dropped
first; speed in `config/additum/download.json`, see the tutorial), draws them until it disconnects and then returns to its own.
Recipes, loot and drops stay on the server. Definition changes apply after a server restart.

Items are generic: `additum:helmet`, `chestplate`, `leggings`, `boots`, `companion`, `block`. The component
`additum:definition` says which definition a stack is, e.g.
`/give @p additum:helmet[additum:definition="void_helmet"]`. The creative tab "Additum" lists them all.

### What a client accepts from a server

The server is treated as untrusted. A join is refused if anything below is broken.

- only `.json`, `.glb` and `.png` files with plain names (letters, digits, `-`, `_`), never paths
- every file is checked against its SHA-256; limits: 200 files, 64 MB together, model 16 MB, definition 256 KB
- models are not passed on: they are rebuilt from static triangles (at most 100,000), simple materials and
  embedded PNG images (at most 4096 px, 8 bit). Animated companions are posed by the mod into static frames (20 per
  second, at most 500). External references, extensions, skins and animations never reach
  MCglTF; images are decoded completely before anything is loaded
- all definitions together: 1,000,000 triangles and 128 million texture pixels
- numbers and names in definitions are range-checked; `null`, `NaN` and unknown values are refused

## Files (`<instance>/config/additum/`)

| Path | Content |
|---|---|
| `sets/<name>.json` | one armor set |
| `companions/<name>.json` | one companion |
| `models/*.glb` | models (no glTF extensions; skins and animations only for animated companions) |
| `icons/*.png` | inventory icons |
| `generated/` | rebuilt on every start, do not edit |
| `server/` | what servers sent, safe to delete |

File names use only letters, digits, `-` and `_`.

Changes apply after restarting the game.

## Set definition

- `id` (a-z, 0-9, `_`): definitions are named `<id>_helmet`, `_chestplate`, `_leggings`, `_boots`
- `model`, `fire_resistant`, `rarity` (`common`, `uncommon`, `rare`, `epic`)
- `material`: `durability` (netherite 37), `enchantability` (15), `toughness` (3.0), `knockback_resistance` (0.1), `equip_sound`
- `repair`: item ids usable on an anvil
- `transform`: `scale` and `offset` `[x, y, z]` for the whole set, in blocks (+X wearer's left, +Y up, +Z forward)
- `pieces.<helmet|chestplate|leggings|boots>`:
  - `name`: per language, e.g. `en_us`, `cs_cz`
  - `defense`, `icon` (PNG in `icons/` or a texture id)
  - `parts`: `node` (name in the model), `bone` (`head`, `body`, `left_arm`, `right_arm`, `left_leg`, `right_leg`),
    optional `scale`, `offset` and `rotation` `[x, y, z]` in degrees around the bone pivot
  - `hide`: bones of the wearer's body not drawn while the piece is worn. While another piece of the set that
    belongs on the same bone is missing, the body part is drawn thinner instead (`"shrink": 0.7` on the set).
    A node may be listed in two pieces (a waist in the chestplate and the leggings): it is drawn once.
    A bone is only hidden when every piece of the set with a part on it is worn (e.g. torso: chestplate and leggings)
  - `recipes`: ordinary datapack recipes without `result`
  - `loot`: `{"table": "minecraft:chests/end_city_treasure", "chance": 0.03}`
  - `drops`: `{"entity": "minecraft:warden", "chance": 0.25}`

The model is expected to stand upright, facing +Z, feet at the origin, in blocks (player height 2).

## Companions

Decorative models that accompany a player. No entity is created, so they cannot be hit and block nothing.

- `id` (also the definition name), `model`, `name`, `icon`, `rarity`, `recipes`, `loot`, `drops`
- `type`: `orbit` or `follow`; `scale`; `yaw` (facing correction in degrees)
- `first_person`: `false` hides it, its glow and its particles from its owner in first person; others still see it
- `show`: `inventory` (carried; players nearby see it too), `hand`, or `always`
- `orbit`: `shape`, `radius`, `height`, `period` (seconds), `spin`, `spin_x`, `spin_z` (degrees/s around the upright axis and the two level ones); shapes are `figure8`
  (around the body, height varies by `wave`), `figure8_flat` (crosses above the head; `depth`, `bob`) and `circle`
- `follow`: `distance`, `speed` (blocks/tick), `teleport`, `hop`

### Animated pets

A `follow` companion may name animations of its model in `animations` (all optional):

```json
"animations": {
  "idle": "Blink", "walk": "Walk", "extra": "Eat", "extra_every": 14, "walk_speed": 1.6,
  "rest": [
    {"animation": "Sit", "after": 8},
    {"animation": "Lie Down", "after": 22},
    {"animation": "Sleep", "after": 40, "from": 1.5}
  ]
}
```

`walk` advances with the distance covered (`walk_speed`: blocks per second at its recorded pace, `walk_max`:
the fastest it plays, as a multiple). `rest` stages are
played once after `after` seconds of standing still and held; `from` starts a stage later in its animation when the
previous one already ends in that pose. The pet gets up by playing the stage backwards. Skinned models are supported
(linear or step keys). Large textures can be shrunk with `python examples/optimize_model.py in.glb out.glb`.

Right click with a companion's item (without placing it) switches it off and on again, together with its bonus.
The state is kept on the item.

### Several looks from one model

One `.glb` can hold extra parts and extra skins; every look is its own definition, and so its own item.

```json
{"id": "capy_christmas", "model": "capybara.glb", "wear": ["Opt_SantaHat"], "variant": "ChristmasSocks"}
```

- **Parts:** an object named `Opt_...` (or with the extra `defaultVisible: false`) is drawn only when `wear` names it,
  together with everything under it. Parent it to a bone (the head, for a hat) so that it moves with it.
- **Skins:** `variant` is a name from the glTF `KHR_materials_variants` extension (Blender exports it as material
  variants). Without it the model has its ordinary materials.
- The file is downloaded once. Each look is prepared on the client by itself, with only the textures it uses, and
  counts towards the limit of 1,000,000 triangles over all models and animation frames.
- Textures must be PNG.

### Looks from the game

Leave out `model`, `entity` and `block` for something that is only its `glow` and `particles` (with `light`
if wanted), such as a wisp circling the player. It cannot be set down.

Instead of `"model"`, a companion (following or orbiting) may name something the game or another installed mod has:

```json
"entity": "minecraft:warden", "scale": 0.35
"block": "minecraft:grass_block", "scale": 0.4
```

`"baby": true` shows an entity as its young one (`"entity": "minecraft:fox", "baby": true`).

`block` also takes block entities with a special item model (chests, shulker boxes) and plain items. It is drawn as
its item, so a block without one (fire, water) shows nothing and flat items stay flat. An entity is only a picture:
it has no behaviour and takes no data. It can be set down like any other
(`place`), with its glow, light and particles. `animations` need a `model`, except that an entity may have
`"animations": {"rest": [{"animation": "sit", "after": 8}, {"animation": "sleep", "after": 30}]}`: foxes sit and
sleep; wolves, cats and parrots only sit.

### Orbit, glow and entity animations

```json
"orbit": {"shape": "circle", "radius": 1.5, "height": 1.2, "period": 5, "tilt": 25, "turn": 90, "phase": 0.5,
          "reverse": false},
"glow": {"color": "#33ccff", "size": 0.9, "strength": 0.6, "pulse": 3, "bright": true}
```

`scale` sets the size, `period` the seconds per lap; `tilt` leans the path and `turn` rotates it around the player.
Circles with one `height`, no `bob` and different radii never meet. The glow is drawn around the object and does not
light the world. An entity look can play the entity's own animations (public `...AnimationState` fields):

```json
"gestures": [{"animation": "sniff", "every": 12}, {"animation": "roar", "every": 45}],
"sounds": {"sniff": {"sound": "minecraft:entity.warden.sniff", "volume": 0.3}}
```

### Invisible armor and own icons

A set without `"model"` (and pieces without `"parts"`) is not drawn on the wearer: only its stats, light and icons
remain. `"icon"` may name a PNG in `config/additum/icons` (up to 1 MB); the server sends it to the client. This works
for armor pieces, companions and blocks alike.

### Without .glb

MCglTF is optional: without it `.glb` models are simply not drawn. A set does not need a model at all:
`"look": "minecraft:leather"` (or `iron`, `gold`, `diamond`, ...) makes the game draw that armor with the set's own
stats. The leather look is dyed in a crafting grid and washed in a cauldron like real leather.

### Light

`"light": 6` (0-15) on a companion or on an armor piece makes it light up its surroundings like a torch. The light
exists only on the client: it is white, mobs still spawn in it, and nothing is written to the world.

### Sounds

```json
"sounds": {
  "ambient": {"sound": "minecraft:entity.cat.ambient", "every": 15, "volume": 0.5},
  "walk": {"sound": "minecraft:block.wool.step", "every": 0.9},
  "stay": {"sound": "minecraft:entity.cat.purreow"},
  "Sleep": {"sound": "minecraft:entity.fox.sleep", "every": 4, "volume": 0.4}
}
```

Keys: `on`, `off`, `stay`, `follow`, `ability` (played by the server, at most twice a second per player), `ambient`,
`walk` (`every` = blocks between steps) and the name of any of the companion's animations. Sounds are ids the game
or a mod already has; sound files cannot be sent.

### Stay

As set in `clicks`; by default right click on your own following pet makes it wait where it stands, and again has it
follow. A waiting pet takes its `rest` stages one after another; sneak + right click switches to the next by hand.
The order is kept on the item; switching the companion off and on ends it, which fetches a pet left behind.

### Abilities

```json
"abilities": ["ender_chest", "crafting"]
```

While the companion's item is in the inventory and switched on, the owner can open their ender chest (key H) or a
crafting grid (key J) anywhere; by default sneak + right click with the item in the air uses the first one (see
`uses`). The server checks the
inventory itself.

### Bonuses

Any companion may give its owner status effects while it is with them (as `show` says):

```json
"bonus": [{"effect": "minecraft:night_vision", "strength": 0.3}]
```

`effect` is an effect id, `amplifier` 0-4. `strength` (night vision only) makes it dimmer than a potion. The server
applies the effects from its own definitions; potions are left alone.

MCglTF draws every triangle each frame; keep models to a few thousand. `examples/voxelize.py` reduces blocky models.
`python examples/make_companions.py <rock.glb> <dog.glb> <instance>/config/additum` recreates the two companions.

## Bows

A weapon works like the game's own: it is drawn and loosed, uses arrows and wears out, takes bow enchantments and is
never set down. Its files come from the server like any other: `weapons/<name>.json` with a model in `models/`.

```json
{"id": "void_bow", "model": "void_bow.glb", "icon": "void_bow.png", "trim_icon": "void_bow_trim.png",
 "durability": 384, "bend": 32, "name": {"en_us": "Void Bow"}}
```

- **Model:** skinned, limbs along X with joints named `Limb_Left...` and `Limb_Right...`, the string side towards +Y,
  the grip at the origin, and nodes `StringAnchor_Left` and `StringAnchor_Right` at the tips. The mod bends the
  limbs, adds the string and puts the game's arrow on it. Textures are PNG.
- **Recolouring:** the part named `Trim` (`trim`) takes another colour at a smithing table: the bow and the material,
  no template; enchantments and wear stay. `trims` maps item ids to `#RRGGBB` (default: the materials of armor
  trims), `trim_default` is amethyst. `trim_icon` is a white picture of only the trim, tinted over `icon`.
  Any number of colours costs no more memory than one.
- `thickness` (0 to 0.05, in model units) gives a slender model more body.
- `mirror` shows one side of the model on the other too, see *Half models and mirroring*.
- `scale` (default 1.8) is how large others see it in the hand, `first_person_scale` (1.2) how large you do.
- While drawn, the bow in the hotbar shows the model instead of `icon`.
- Without MCglTF only the icon is shown.

## Placing as blocks

Add `place` to a companion or a block and its item can be set down, whether it has a model or looks like something of
the game. Armor cannot. The block faces the player, keeps the exact item (enchantments, damage) and drops it when
removed.

- `keys` (keys that must be held, such as `alt`), `scale`, `yaw`, `hardness`, `light` (0-15), `solid`, `sound`
  (`stone`, `wood`, `metal`, `wool`, `glass`, `grass`)

Standalone decorative blocks: `blocks/<name>.json` with `id`, `model`, `name`, `icon`, `rarity`, `recipes`, `loot`,
`drops` and `place`.

## Particles

Any definition (a pet, an orbiting object, a placed block, one armor piece) may give off particles, up to 4 kinds:

```json
"particles": [{"type": "minecraft:end_rod", "color": "#c06bff", "rate": 6,
               "offset": [0, 0.3, 0], "velocity": [0, 0.5, 0], "outward": 0.4}]
```

| Field | Meaning |
|---|---|
| `type` | `minecraft:dust` or any particle without settings of its own, such as `flame`, `end_rod`, `heart` |
| `color` | `#rrggbb`. Exact for `dust`; for others it tints their picture, best on white ones |
| `rate` | particles a second, up to 40 |
| `offset` | where they start: to the object's left, up, forward |
| `velocity` | direction and speed in blocks a second, along the same directions |
| `outward`, `spread` | speed in a random direction; size of the area they start in |
| `size`, `lifetime` | size factor; seconds (0: the usual) |
| `when` | `always`, `moving` or `standing` |

Armor particles go on the piece (`"pieces": {"boots": {"particles": [...]}}`). Each player's "Particles" video setting
applies. Screen-covering and self-multiplying particles are refused.

## Half models and mirroring

Any definition with a `model` (armor, pet, block, bow) may mirror it: `"mirror": ["+z"]` keeps the side the list
names, flattens what reaches past the model's origin and shows that side on the other one too. Sides are `+x`,
`-x`, `+y`, `-y`, `+z`, `-z`, at most one per axis, so `["+x", "+z"]` builds a whole out of a quarter.

- Use it for a model with one good side, or model only one half to make the file smaller. It saves geometry,
  not textures, and the client still draws the whole model.
- Model the half so that the plane of symmetry goes through the origin. For a bow, `z` goes through the
  string anchors instead.
- Both halves look the same: leave it off for a model with details on one side only, such as a bag or a text.
- A reflected half follows the same joints as the original. On an animated or worn model mirror `z` (front and
  back), not `x`, where left and right limbs move differently.
