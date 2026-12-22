# Additum

NeoForge 26.3 mod (MIT). Adds armor sets, companions and placeable blocks with `.glb` models from JSON files.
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
`follow.hover` lets a pet float that many blocks above the ground.

Armor, and later tools and weapons, take no `place` and no click actions: they behave as in the game and get
into the world on an armor stand, an item frame or another mod's pedestal.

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
