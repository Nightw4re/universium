---
navigation:
  title: Energy Shield
  icon: astrafabrica:energy_shield
  position: 31
item_ids:
  - astrafabrica:warding_card
  - astrafabrica:energy_shield
  - astrafabrica:capacity_card
  - astrafabrica:recharge_card
  - astrafabrica:advanced_capacity_card
  - astrafabrica:advanced_recharge_card
  - astrafabrica:elite_capacity_card
  - astrafabrica:netherite_capacity_card
  - astrafabrica:elite_recharge_card
  - astrafabrica:netherite_recharge_card
---

# Energy Shield

While power reaches it, shots and explosions do not get through. It is either a ball about the emitter or a shape you build.

## 1. Give it power

Put an energy source, or a filled energy interface, right beside the emitter.

Use it with an empty hand to open its window: the radius of the ball (3 to 12 blocks), whether it stops what comes in,
what goes out or both, what redstone does to it, its charge and cards, and how much energy there is and it uses.

## Charge and cards

The shield has a **charge**, the bar in its window. Every shot and blast it stops takes from the charge what it would
have done. One that needs more than is there gets through and empties it. The charge fills from your energy while the
shield is on. While it recovers from going down it stays at nothing and fills only afterwards. A new shield starts empty.

Its window has two places for cards: the first for capacity, the second for recharge. Each comes in four levels, each twice the one below. A higher card is made of four of the one below and rare things.

| Card | Basic | Advanced | Elite | Netherite |
| --- | --- | --- | --- | --- |
| <ItemLink id="astrafabrica:capacity_card" />: more charge than the 2000 without cards | 2000 | 4000 | 8000 | 16000 |
| <ItemLink id="astrafabrica:recharge_card" />: FE a tick faster than the 5 without cards | 15 | 30 | 60 | 120 |

An arrow takes 300, an iron bullet 280, a netherite one 490, a wither skull or a fireball at least 500, a blast 10
for every block the shield saves. The colour of the shield tells its
charge: light blue when full, turning white, all white under a fifth.

<RecipeFor id="astrafabrica:capacity_card" />
<RecipeFor id="astrafabrica:advanced_capacity_card" />
<RecipeFor id="astrafabrica:elite_capacity_card" />
<RecipeFor id="astrafabrica:netherite_capacity_card" />
<RecipeFor id="astrafabrica:recharge_card" />
<RecipeFor id="astrafabrica:advanced_recharge_card" />
<RecipeFor id="astrafabrica:elite_recharge_card" />
<RecipeFor id="astrafabrica:netherite_recharge_card" />

## 2. Build your shape

Build the shape from **one kind of block**, anywhere within 64 blocks: oak planks, glass, anything solid. Blocks only
have to touch, a corner is enough. Holes you leave stay holes.

<GameScene zoom="3" interactive={true}>
  <Block id="astrafabrica:creative_energy_source" />
  <Block id="astrafabrica:energy_shield" y="1" />
  <Block id="minecraft:oak_planks" x="-1" z="-3" />
  <Block id="minecraft:oak_planks" x="-1" y="1" z="-3" />
  <Block id="minecraft:oak_planks" x="-1" y="2" z="-3" />
  <Block id="minecraft:oak_planks" z="-3" />
  <Block id="minecraft:oak_planks" y="2" z="-3" />
  <Block id="minecraft:oak_planks" x="1" z="-3" />
  <Block id="minecraft:oak_planks" x="1" y="1" z="-3" />
  <Block id="minecraft:oak_planks" x="1" y="2" z="-3" />
  <IsometricCamera yaw="45" pitch="30" />
</GameScene>

## 3. Give the shape to the emitter

Hold the <ItemLink id="astrafabrica:assembly_drill" />.

1. **Sneak** and use it on the emitter. The message says to pick a block.
2. Use it on **one** block of your shape.

All of that kind that touch it vanish. They are the shield now, and sparks show where:

<GameScene zoom="3" interactive={true}>
  <Block id="astrafabrica:creative_energy_source" />
  <Block id="astrafabrica:energy_shield" y="1" />
  <BoxAnnotation min="-1 0 -3" max="0 1 -2" color="#40d0ff">
    A part of the shield: shots are stopped here
  </BoxAnnotation>
  <BoxAnnotation min="-1 1 -3" max="0 2 -2" color="#40d0ff">
    A part of the shield: shots are stopped here
  </BoxAnnotation>
  <BoxAnnotation min="-1 2 -3" max="0 3 -2" color="#40d0ff">
    A part of the shield: shots are stopped here
  </BoxAnnotation>
  <BoxAnnotation min="0 0 -3" max="1 1 -2" color="#40d0ff">
    A part of the shield: shots are stopped here
  </BoxAnnotation>
  <BoxAnnotation min="0 2 -3" max="1 3 -2" color="#40d0ff">
    A part of the shield: shots are stopped here
  </BoxAnnotation>
  <BoxAnnotation min="1 0 -3" max="2 1 -2" color="#40d0ff">
    A part of the shield: shots are stopped here
  </BoxAnnotation>
  <BoxAnnotation min="1 1 -3" max="2 2 -2" color="#40d0ff">
    A part of the shield: shots are stopped here
  </BoxAnnotation>
  <BoxAnnotation min="1 2 -3" max="2 3 -2" color="#40d0ff">
    A part of the shield: shots are stopped here
  </BoxAnnotation>
  <BoxAnnotation min="0 1 -3" max="1 2 -2" color="#ff4040">
    The hole stays open
  </BoxAnnotation>
  <IsometricCamera yaw="45" pitch="30" />
</GameScene>

Use the drill on the emitter again to get the blocks back.

## Good to know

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
- **Filter** in its window: shots and blasts only (the first), mobs too, or players too. The third also stops dropped
  items, boats and carts. Who is stopped is pushed back, at 40 FE each time; a being is
  thrown off and stung for one heart; things are only put back. Spectators pass. A redstone signal lets
  you through.
- **Sparks** in its window: seen all the time, or only for a moment when something runs into the shield, which is
  then unseen otherwise.
- Picked into a turret's group, it goes round with the turret and draws on its power.

<RecipeFor id="astrafabrica:energy_shield" />

## What the window counts

Under the bar: how many shots the charge stops now, of iron bullets, arrows, the shortest firework rocket and fire
charges. The button beside them says how many cannons of a row fire them: a row hits that many times harder, and a
blast grows with the cube of its strength. A fire charge takes 1,750 from one cannon, 10,500 from two in a row.

## Spells

With the <ItemLink id="astrafabrica:warding_card" /> in its third place the shield also takes spells cast from outside at somebody inside: the sonic boom of a warden (500 of the charge), the
fangs of an evoker and the beam of a guardian (100 each hit, and a beam hits twice). Whoever casts from inside is not held back by it.

<RecipeFor id="astrafabrica:warding_card" />
