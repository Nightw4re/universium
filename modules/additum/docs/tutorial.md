# Adding your own content

Additum ships **no models and no items of its own**. Everything comes from files on the server, and players receive
them when they connect. This walks from an empty server to a block, a pet, an orb and an armor set.
The full list of settings is in the [reference](../README.md).

## 1. Install

| Where | Needed |
|---|---|
| Server | `additum-<version>-neoforge-26.3.jar` in `mods/` |
| Every player | the same Additum jar, and MCglTF 26.3-2.5.4 to see `.glb` models |

Players put nothing in their config folder.

Start the server once and stop it. It creates `config/additum/` with `sets/`, `companions/` and `blocks/`. Create the
two other folders yourself if they are missing:

```text
config/additum/
  sets/         one armor set per .json
  companions/   one pet or orbiting object per .json
  blocks/       one decorative block per .json
  models/       your .glb files
  icons/        your .png inventory pictures
```

File names use only letters, digits, `-` and `_`.

## 2. Prepare a model

- Binary glTF 2 (`.glb`), one file, textures embedded as **PNG** (JPEG is refused).
- No glTF extensions (no Draco or meshopt compression).
- At most 16 MB and 100,000 triangles. A few thousand is a good size.
- Standing upright, facing +Z, feet at the origin, in blocks.

A large model or one with JPEG textures can be converted first (needs Python with Pillow). From the module folder:

```powershell
python examples/optimize_model.py original.glb models/boulder.glb
```

## 3. A decorative block

Copy your model to `models/boulder.glb` and write `blocks/mossy_rock.json`:

```json
{
  "id": "mossy_rock",
  "model": "boulder.glb",
  "name": {"en_us": "Mossy Rock"},
  "icon": "minecraft:item/mossy_cobblestone",
  "place": {"sound": "stone", "hardness": 1.5},
  "recipes": [
    {"type": "minecraft:crafting_shapeless", "ingredients": ["minecraft:cobblestone", "minecraft:moss_block"]}
  ]
}
```

Start the server, connect, and take it from the creative tab **Additum**, or:

```text
/give @p additum:block[additum:definition="mossy_rock"]
```

`icon` is either a texture the game has, or the name of your own picture in `icons/` (`"icon": "rock.png"`,
at most 512x512 and 1 MB).

## 4. A pet

Copy a model to `models/dog.glb` and write `companions/dog.json`:

```json
{
  "id": "dog",
  "model": "dog.glb",
  "type": "follow",
  "scale": 0.5,
  "name": {"en_us": "Dog"},
  "icon": "minecraft:item/bone",
  "follow": {"distance": 2.0, "speed": 0.32},
  "sounds": {"ambient": {"sound": "minecraft:entity.wolf.ambient", "every": 25, "volume": 0.3}},
  "bonus": [{"effect": "minecraft:night_vision", "strength": 0.3}],
  "abilities": ["crafting"]
}
```

The pet is active while its item is in your inventory. Right click the item to switch it off and on, right click the
pet to make it stay or follow. If your model has animations, name them in `animations` (see the reference).

### What the right clicks do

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

## 5. An orbiting orb, without any model

A companion may look like something the game already has, so no file is needed. `companions/orb_fire.json`:

```json
{
  "id": "orb_fire",
  "block": "minecraft:shroomlight",
  "type": "orbit",
  "scale": 0.22,
  "name": {"en_us": "Fire Orb"},
  "icon": "minecraft:item/blaze_powder",
  "orbit": {"shape": "circle", "radius": 1.0, "height": 1.2, "bob": 0, "tilt": 30, "period": 4},
  "glow": {"color": "#ff7a1a", "size": 0.8, "strength": 0.75, "pulse": 2},
  "light": 6
}
```

Use `"entity": "minecraft:warden"` instead of `"block"` for a creature, and add `"baby": true` for its young one
(see the `baby_fox.json` the mod writes on a fresh installation). Several orbs with one height, no bob and
different radii never collide.

Leave out `model`, `entity` and `block` for something that is only its `glow` and `particles` (with `light`
if wanted), such as a wisp circling the player. It cannot be set down.

With `"first_person": false` the owner does not see it in first person; in third person and for others it stays.

An orbiting thing can turn around all three axes: `"orbit": {"spin": 90, "spin_x": 55, "spin_z": 30}` (degrees per second).

## Several looks from one model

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

## 6. An armor set

### Your own shape

The model holds one **named node per body part**. In Blender, the object name becomes the node name. A part is moved
with one bone of the player:

| Piece | Nodes (example names) | Bones |
|---|---|---|
| helmet | `Helmet` | `head` |
| chestplate | `Body`, `LeftArm`, `RightArm` | `body`, `left_arm`, `right_arm` |
| leggings | `LeftLeg`, `RightLeg` | `left_leg`, `right_leg` |
| boots | `LeftBoot`, `RightBoot` | `left_leg`, `right_leg` |

Armor models must not be skinned. Copy yours to `models/my_armor.glb` and write `sets/my_armor.json`; any pieces may
be left out:

```json
{
  "id": "my_armor",
  "model": "my_armor.glb",
  "material": {"durability": 37, "enchantability": 15, "toughness": 3},
  "repair": ["minecraft:netherite_ingot"],
  "pieces": {
    "helmet": {
      "name": {"en_us": "My Helmet"},
      "defense": 3,
      "parts": [{"node": "Helmet", "bone": "head", "scale": 1.0, "offset": [0, 0, 0], "rotation": [0, 0, 0]}],
      "hide": ["head"]
    },
    "boots": {
      "name": {"en_us": "My Boots"},
      "defense": 3,
      "parts": [
        {"node": "LeftBoot", "bone": "left_leg"},
        {"node": "RightBoot", "bone": "right_leg"}
      ]
    }
  }
}
```

Fit it in the game by changing each part and restarting the server:

- too small or large: `scale`;
- shifted: `offset` in blocks (+X the wearer's left, +Y up, +Z forward);
- turned: `rotation` in degrees (most often the middle value);
- the player shows through: add the bone to `hide`.

### A look the game already has

No model and no MCglTF needed; `"look": "minecraft:leather"` can also be dyed:

```json
{
  "id": "hide",
  "look": "minecraft:leather",
  "pieces": {
    "chestplate": {"name": {"en_us": "Tough Tunic"}, "defense": 8}
  }
}
```

## Particles on anything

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

## Download speed (server operators)

A player enters the world only once all files are there. `config/additum/download.json` (written at the first start,
read at each start) says how fast they are sent:

| Field | Default | Meaning |
|---|---|---|
| `chunk_kb` | 128 | size of one piece, 16 to 256 |
| `player_kb_per_second` | 2048 | per player |
| `total_kb_per_second` | 8192 | all downloading players together |
| `busy_tick_ms` | 45 | the server is busy when an average tick takes longer |
| `busy_share` | 0.25 | part of the speed left while busy |

## 7. Change something later

Replace the file or edit the JSON, **restart the server**, and have players reconnect. They download only what
changed. They restart the game only when the Additum jar itself changes.

## 8. When it does not work

| What you see | Look for |
|---|---|
| The server does not start | `Additum could not read` in `logs/latest.log`; the cause below it names the file and value |
| A player cannot join | `Additum: refused the server's definitions` in the player's log |
| The item works but nothing is drawn | the player has no MCglTF, or a `glTF`/`Additum` line in their log |
| A player sees an old model | reconnect; deleting `config/additum/server/` on their side forces a new download |

A player's own `config/additum/` is read at their start too, so a broken file there stops their game.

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

## A creature of your own

Save this as `config/additum/entities/farmer_joe.json` on the server and restart it:

```json
{
  "id": "farmer_joe",
  "name": {"en_us": "Farmer Joe"},
  "look": {"entity": "minecraft:villager"},
  "ai": {"stay_within": 8},
  "trades": [{"buy": {"item": "minecraft:emerald"}, "sell": {"item": "minecraft:bread", "count": 6}}]
}
```

Then `/give @p additum:mob_egg[additum:definition="farmer_joe"]`, place it and right click him. Make him an enemy with
`"hostile": true` and remove `ai`. All fields are in the [README](../README.md#creatures-mobs-and-bosses), and
`examples/config/entities/` shows a boss with phases.

To give a creature a model of your own, put `goblin.glb` into `config/additum/models/` and use
`"look": {"model": "goblin.glb"}`. If the model has animations, name them:
`"animations": {"idle": "Idle", "walk": "Walk"}`. Change its size with `"scale"`.
