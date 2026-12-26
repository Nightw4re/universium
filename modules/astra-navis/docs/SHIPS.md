# Ships

`rust/src/ship/` moves ships made of blocks, each with a mass, with [Rapier](https://rapier.rs) in double precision.
A `World` is a planet or a stretch of space, with its own gravity and drag. Ships of one world collide with each other
and with the solid boxes the game gives it, and can be moved to another world with everything their modules keep. A tick
takes four steps or more, so that the fastest ship goes less than half a block in one. The game gets back poses, speeds
and events. The code never touches a Minecraft world.

## Modules

A kind is code; a variant of it is only numbers, so a second engine needs no new code.

| Kind | Numbers | What it does |
| --- | --- | --- |
| Power | output, storage | Produces power and stores it. |
| Helm | turn, level, power | The control panel. Without a powered one the ship takes no orders. Holds it level and stops it turning; engines turn it. |
| Engine | thrust, ramp, power, hover, hover_power | Pushes either way along the line it faces. Standing upright it holds the ship with `hover`. See Engines below. |
| Shield | capacity, recharge, power | Takes damage before the hull. |
| Weapon | cooldown, energy, recoil | Raises a `Fire` event with a place and a direction, and pushes the ship back. |
| Drive | charge, cooldown, power, max mass | The travel drive. Charges while asked to, then raises a `Travel` event, or `TooHeavy`. |

| Oxygen | volume, power | Fills a sealed room with air (see below). |
| Containment | radius, power | Holds air in a ball with no walls. |

| Gyroscope | torque, power | Adds to the levelling of the helm, and to the turning of engines that can turn. |
| Stabiliser | force, power | Brakes movement along the sides nobody is ordering, up to its force. |

A ship's size tells by itself: helm and engines have a fixed strength, so a heavier ship speeds up and turns more
slowly and takes more energy to hold up, until more of them are fitted.

Power goes first to the helm and the gyroscopes, then the air holders, upright engines, shields, the other engines,
the drive and weapons.

## Engines

What moves a ship is where its engines are, seen from its centre of mass. The stronger side gives only as much as the
weaker, by thrust times distance, so that balanced engines move the ship without turning it. Those no further than 0.6
block from the middle are in the middle.

- **Ahead and astern:** engines on both sides drive and turn the ship, more and further out turn it faster. With one
  side left and one in the middle only the middle one works: ahead and back, no turning. With one side left and
  nothing in the middle the ship only spins.
- **Sideways:** balanced the same way, front to back. To turn, one at either end already helps.
- **Upright:** they hold the ship, left to right and front to back. With nothing under one side the ship goes down,
  that side first; on the ground it settles level again, so that it can be set down and repaired.
- **Without upright engines:** in air, speed ahead carries a ship, all of its weight at 14 blocks a second, so a plane
  takes off and sinks when it slows. It cannot hang in place. In space nothing has to be held.

## Speed and crashes

No ship goes faster than 30 blocks a second, and engines speed none up by more than 15 blocks a second each second.
A ship that loses 12 or more blocks a second at once has crashed: each block a second above that does 5 damage,
shields take it first, and every 10 that reaches the hull breaks a block off the side that struck, at most 16. The
helm destroys the ship. The ground is not harmed.

## Cushions

Cushions lying on the blocks of a ship fly with it and can be sat on. Set down, they lie where they belong again; one
whose block is lost drops.

## Autopilot and calling

K at the helm passes from steering to holding speed, heading and height, to landing and back; a steering key takes
over. The owner of a ship, who assembled it, may hold its compass and press U: a ship without a pilot, in the same
dimension, flies over and lands beside them, kept loaded on the way. The autopilot climbs over blocks it sees ahead in
loaded land; it does not plan a way round. It ends when nobody is aboard a ship that only holds its course, and is not saved: after a restart of the server it
is off. A ship from before owners were kept belongs to the first who takes a compass at its helm.

## The hull

What is not a player stands on a ship and travels with it too. Arrows and other shots stop on the hull without harm,
unless they reach somebody in front of it. Fireballs blow up on it. Explosions break the blocks of a ship: shields
take 10 for each block of their radius first, and every 10 that reaches the hull breaks one of the nearest blocks.

## Blocks and air

`fill` finds the blocks that make up a ship (those that touch by a face or an edge, up to a limit) and the air closed in around a
generator. The game says which cells count; an empty answer means too large or leaking.

## Saving

`World::save` gives the blocks, the modules with what they keep, the energy and the pose as bytes with a version;
`World::load` refuses anything else. Orders are not saved.

## In Minecraft

A ship is the helm and the blocks joined by the assembly drill that hang together with it over faces and edges, with
the other halves of doors and beds. It has at most 300,000 blocks and reaches 255 blocks above and below its helm.
Heavy engines, gyroscopes and stabilisers are for large ships.

The joined places are saved for each dimension as single positions: the drill marks the blocks of a box of up to
500,000 places. A block a player places against a joined one is joined too, and one placed anywhere else is not. A ship
that is set down or destroyed leaves its blocks joined. Ships built before the drill have to be joined once.

A client draws a ship from its open faces, found once when the ship arrives, and each frame only those in view and
turned towards the camera.

What a block does comes from `data/<mod>/ship_module/<block>.json`, read when a ship is put together. While a ship flies its blocks wait in the `astranavis:shipyard` dimension, one plot
for each ship, and an entity at the helm shows it. The physics is given the blocks around each ship as boxes. A ship
whose surroundings are not loaded rests where it is.

## Space

This mod has no space of its own: [Astra Mundis](../../astra-mundis/README.md) adds it, and takes a ship there when it
climbs high enough, and to a planet's dimension when it comes close. In `astramundis:space` and `astramundis:void` a
ship has no weight and no drag. Upright engines push only the way the pilot asks, so what speed a ship has it keeps;
a stabiliser still brakes drift. A travel drive has no destination and says so.

Other mods reach ships through `com.universium.astranavis.ShipApi`, which uses only types of the game so that it can be
called by name: whether a player is aboard and whose place counts for the ship, moving a ship with those aboard to
another dimension (it keeps its speed once the pilot is back at the helm), a speed limit for a dimension, and whether a
block belongs to a ship. Ships that were in `astranavis:space` move to the space of Astra Mundis, or to the Overworld.

## Shields and weapons

A pilot who holds the fire key (R) fires the cannons of the active weapon group that have ammunition; there are four
groups, every cannon starts in the first, B passes on and J sets them, saved with the ship. Another ship's shields take a blast first,
10 for each block of its radius; what comes through knocks off the nearest blocks, which drop with what was in them.
A cannon fires a fireball for a firework rocket (flight 1-3 is a blast of 2-4), an arrow cannon fires an arrow. Both
take from the ammunition stores of the ship only. The shots are the game's own projectiles with the speed of the ship
added; one passes its own ship for its first half second.

A blast that reaches the helm destroys the ship: the rest stays where it was as blocks, turned to the nearest quarter,
containers full as they were, and those aboard stay on it. The helm, and whatever has no room there, drops as items; in
space they do not fall. A ship is never an item: only its blocks are, so it can be rebuilt and changed but not carried
away. Recoil of a cannon off the middle line turns the ship a little, and nothing turns it back.

Sneaking, using the ship sets it down as blocks, level and turned to the nearest quarter. A leaning ship may go to
the nearest free place, up to 8 blocks aside or down and 32 up. A ship that lies leaning more than about 25 degrees
with nobody at the helm is set down by itself after five seconds, so that one without power is never stuck.

## Cargo

What is in containers and on signs travels with the ship and is there when it is set down. Containers cannot be opened
while the ship flies.

## Leaving and coming back

A player who leaves the game while on a ship, standing or at the helm, comes back to the same place aboard, wherever the
ship is by then. When the ship is no more, they appear where they would respawn.

## Air and cold

The blocks and rules of air and power are [Astra Fabrica](../../astra-fabrica/README.md)'s; ships add their own air to them
through `Breathing.supply`.

A player in a place without air loses the air bubbles as under water, lasts as long, and then drowns. In a cold place
frost comes over them as in powder snow: after seven seconds it hurts, and the leather armour that keeps powder snow
away keeps this away too. An oxygen generator fills the sealed room around it, up to its volume; a containment shield
holds a ball of air without walls, which is breathed under water too. Held air is warm. On a ship they take the ship's
power; standing in the world they work while an energy source or an energy interface with energy touches them.

## Power

A ship makes no energy. An energy interface takes it from other mods through the energy interface of the loader (FE,
or Team Reborn energy on Fabric), with no limit per tick; 10 FE are one unit of ship energy, and each interface adds
10000 units to the store. Every tick a flying ship empties its interfaces into the store and gives back what is left
when it is set down or destroyed. While a ship with an interface flies, the chunks of its plot keep ticking, so that
machines built into it go on working. The plot has no sky light and no weather. The creative energy sources of this mod
and of Astra Porta are endless modules of the kind `power`.

`config/astrafabrica.json` in the game directory of the server says which places are which. It is written with these
defaults when missing and read again every ten seconds:

```json
{
  "dimensions": {
    "minecraft:overworld": {"air": true, "cold": false},
    "minecraft:the_nether": {"air": true, "cold": false},
    "minecraft:the_end": {"air": true, "cold": false}
  },
  "biomes": {}
}
```

A biome goes before its dimension, each of `air` and `cold` by itself. A dimension that is not listed, such as one of
another mod, has air and is not cold. Data can list airless dimensions as well: `data/<mod>/airless/*.json` with a list
under `dimensions`; the config goes before it.

## Not done

- Horizon has the physics but nothing of the game is connected to it yet.
- Walking on a flying ship takes the deck to be about level.
  Two players on a NeoForge 26.3 server have been tried, one of them joining a ship in flight.
- Words on signs and other things only a block entity draws are not drawn on a flying ship. Blocks of a flying ship do
  not tick and cannot be used.
- A knocked-out block can leave parts of a ship touching nothing; they stay part of it. Explosions in the world do not
  harm a flying ship. Every hit on a very large ship makes the client find its faces anew, which stutters.
- In the space of Astra Mundis its own rules for air and cold apply: whoever is aboard is safe, so rooms and shields
  make no difference there yet.
- Only players run out of air. A door does not seal a room.
