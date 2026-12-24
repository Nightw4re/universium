# Ships

`rust/src/ship/` moves a ship made of blocks, each with a mass, with [Rapier](https://rapier.rs) in double precision,
four steps a game tick. The game gives it the blocks, solid ground, gravity, drag and the pilot's orders, and gets
back the pose, the speeds and the events. It never touches a world.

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

Power goes first to the helm, then lift, shields, engines, the drive and weapons.

## Not done

- Nothing calls it from Minecraft: no blocks, no assembly, no drawing, no standing on a ship.
- Projectiles, the damage they do and where `Travel` leads are the game's part.
- Module numbers are not read from data files yet.
- Solid ground is boxes the game has to give it.
