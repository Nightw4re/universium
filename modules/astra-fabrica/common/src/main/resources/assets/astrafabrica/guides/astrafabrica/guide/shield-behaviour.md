---
navigation:
  title: "Good to know"
  icon: astrafabrica:energy_shield
  position: 6
  parent: energy-shield.md
---

# Good to know

- Nothing happened? Without power a shield shows no sparks. And with a motion controller chosen, a plain use of the
  drill adds a block to its group: sneak on the emitter.
- A broken emitter keeps its radius, way and shape.
- It costs 1 FE a tick for every block it makes: the surface of the ball (314 at radius 5), or the blocks of your
  shape.
- Stopping costs more the stronger the thing: a caught rocket or fire charge grows with the space its blast would have
  filled, and a blast takes 10 for every block the shield saves. The strongest shots break through.
- A shield that runs out of power, or takes a blow beyond its charge, stays down for a while. `config/astrafabrica.json` sets the seconds (`shield_cooldown`) and
  both costs (`fe_per_block`, `fe_per_blast_block`).
- A redstone signal switches it off, unless its window says otherwise.
