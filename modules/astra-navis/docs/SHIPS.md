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
| Helm | turn, level, power | The control panel. Without a powered one the ship takes no orders. Turns the ship and holds it level. |
| Lift | force, power | Holds the weight against gravity, climbs and sinks. |
| Engine | thrust, ramp, power | Pushes towards the side it faces, at its own place, so an engine off the middle turns the ship. |
| Shield | capacity, recharge, power | Takes damage before the hull. |
| Weapon | cooldown, energy, recoil | Raises a `Fire` event with a place and a direction, and pushes the ship back. |
| Drive | charge, cooldown, power, max mass | The travel drive. Charges while asked to, then raises a `Travel` event, or `TooHeavy`. |

| Oxygen | volume, power | Fills a sealed room with air (see below). |
| Containment | radius, power | Holds air in a ball with no walls. |

Power goes first to the helm, then the air holders, lift, shields, engines, the drive and weapons.

## Blocks and air

`fill` finds the blocks that make up a ship (those that touch by a face, up to a limit) and the air closed in around a
generator. The game says which cells count; an empty answer means too large or leaking.

## Saving

`World::save` gives the blocks, the modules with what they keep, the energy and the pose as bytes with a version;
`World::load` refuses anything else. Orders are not saved.

## Not done

- Nothing calls it from Minecraft: no blocks, no assembly, no drawing, no standing on a ship.
- Projectiles, the damage they do and where `Travel` leads are the game's part.
- Nothing reads module data files yet; `ModuleKind.of` turns one into a module.
- Solid ground is boxes the game has to give it.
