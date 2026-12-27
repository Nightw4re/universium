---
navigation:
  title: Shields, cannons and damage
  icon: astrafabrica:cannon
  position: 50
---

# Shields, cannons and damage

## Weapon groups

Every cannon starts in group 1, and only the active group fires. <KeyBind id="key.astranavis.group" /> at the helm
passes to the next of the four groups. <KeyBind id="key.astranavis.guns" /> lists the cannons, each with a button for
every group; a cannon may be in several. The helm display shows the group and the ammunition left.

## Fighting

A <ItemLink id="astrafabrica:cannon" /> shoots fireballs and an <ItemLink id="astrafabrica:arrow_cannon" /> bullets the way they
face. Both take their ammunition from an <ItemLink id="astrafabrica:ammunition_store" />. Press
<KeyBind id="key.astranavis.fire" />.

The pilot fires the cannons that are not part of a turret. A cannon picked into a turret group of a controller
belongs to that turret; a turret cannot be steered aboard a ship yet.

An <ItemLink id="astrafabrica:energy_shield" /> joined into the ship is its shield: it takes blasts before the hull
does and recharges. It holds 100, a shot takes 10, and it recharges 5 a second for 10 of the ship's power. Several
add up. Aboard, its own settings and cards do not count.

- A blast that gets through knocks off the blocks nearest to it. They drop, with what was in them.
- A blast through the helm destroys the ship. The rest stays where it was as blocks, chests still full. The helm drops.
- Bullets and arrows stop on the hull without harm.
- Losing engines changes how the ship flies: see [Engines and balance](engines.md).
