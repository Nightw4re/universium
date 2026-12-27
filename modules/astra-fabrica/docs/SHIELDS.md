# Energy shields

Asked for by the owner on 2026-12-27. The first version is built (see below); the rest of this page is not.

## Built (2026-12-27)

The **energy shield** emitter: a ball of radius 3 to 12 (empty hand widens, sneaking changes the way) that stops
projectiles coming in, going out or both. A stopped shot vanishes without blasting. Where balls overlap there is no
wall between them. It draws power like the containment shield, from a source or an energy interface beside it, or,
when it is a block of a turret, from beside that turret's controller, and then goes round with the turret.

**A shape from blocks:** the drill on the emitter, then on a block, takes all of its kind that touch it by a face, edge
or corner (no more than `largest_group`, within 64 blocks); they vanish and are the shield exactly, gaps included. The
drill on the emitter gives them back. Such a shield joins no ball; "coming in" means moving towards the emitter.

A broken emitter keeps radius, way and shape on the item, in creative too. A stopped shot costs 100 energy. A shield
that runs out of power stays down for `shield_cooldown` seconds of `config/astrafabrica.json` (10).

Not stopped: players, mobs, blocks and blasts from outside.

## Asked for

- A shield that can be placed somewhere and enlarged.
- A shape other than a ball, also following a ship of Astra Navis.
- Shields that touch join, and one walks freely inside.
- A shape built from blocks, such as glass, that vanish and leave the shield. One click on a block takes every block
  that touches it, at least by a corner.
- Chosen in the settings of the shield: it lets through one way and not the other, or nothing either way, neither
  entities nor anything else, blocks included.

## Proposed for later, not confirmed

- **Joining.** Each emitter makes a ball; where two overlap, only the outer surface of both together stops anything.
- **Shape from blocks.** The click takes blocks of the **same kind** as the clicked one, touching by face, edge or
  corner, up to a limit; otherwise the choice would run into the ground. The emitter keeps them and gives them back
  when it is switched off or mined.
- **Enlarging.** Amplifiers in a row behind the emitter, as asked for engines and launchers; power grows with the
  surface.
- **Settings.** Direction: out only, in only, or neither. What it stops: players, mobs, projectiles, explosions, blocks.

## To decide

- Who may pass a shield that stops players: the owner only, a list, or a team.
- What happens without power.
