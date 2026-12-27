# Energy shields

Asked for by the owner on 2026-12-27. The first version is built (see below); the rest of this page is not.

## Built (2026-12-27)

The **energy shield** emitter: a ball of radius 3 to 12 that stops projectiles and explosions coming in, going out or
both. A stopped shot vanishes without blasting. Where balls overlap there is no
wall between them. It draws power like the containment shield, from a source or an energy interface beside it, or,
when it is a block of a turret, from beside that turret's controller, and then goes round with the turret.

**A shape from blocks:** the drill on the emitter, then on a block, takes all of its kind that touch it by a face, edge
or corner (no more than `largest_group`, within 64 blocks); they vanish and are the shield exactly, gaps included. The
drill on the emitter gives them back. Such a shield joins no ball; "coming in" means moving towards the emitter.

A broken emitter keeps radius, way, redstone setting and shape on the item, in creative too.

**Window** (empty hand or a card): radius and way, the charge and four card slots; redstone (a signal stops it, is needed for it, or is ignored; the first by default), blocks made, FE a tick,
energy in the interfaces beside it and what it does now.

**Cost**, FE, all rates in `config/astrafabrica.json`: standing, `fe_per_block` (1) a tick for each block, the surface
of the ball, the cells of a shape or of the room. A shield that cannot pay goes down for `shield_cooldown` seconds (10).
The energy interfaces beside an emitter pay together.

**Charge** (energy shield): what it takes in before it goes down, `shield_charge` (2000) plus `shield_charge_per_card`
(4000) for each capacity card. A caught fireball takes `fe_per_blast_block` (5) times its blast power cubed, a caught
arrow 50 times its damage (a bullet a third of that), a blast `fe_per_blast_block` for every block and 4 times that for
every entity the shield spares. A blow beyond the charge gets through, empties it and takes the shield down. The charge
fills from the energy, `shield_recharge` (10) FE a tick plus `shield_recharge_per_card` (30) for each recharge card,
never using what standing needs the next tick; also while down, not while switched off by redstone. A new or replaced
emitter starts empty. Four card slots, any mix; the cards drop when the emitter is broken.

Explosions are reached by a mixin into `ServerExplosion` on each loader (`shield.Blast`).

**Entities** (off by default, in the window): whoever went through the surface since the last tick is put back where
they were, the way the shield is set to stop. That is on the server only, so a player is pulled back rather than
bumping into it; a wall the client knows of would need the shield told to the client and a collision mixin. Spectators,
riders and marker stands pass. 4 × `fe_per_blast_block` of energy each time, not of the charge.

Not stopped: blocks.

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
