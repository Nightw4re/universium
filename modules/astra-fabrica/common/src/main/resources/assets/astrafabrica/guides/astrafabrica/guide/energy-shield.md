---
navigation:
  title: Energy Shield
  icon: astrafabrica:energy_shield
  position: 31
item_ids:
  - astrafabrica:energy_shield
  - astrafabrica:capacity_card
  - astrafabrica:recharge_card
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
shield is on, also while it recovers. A new shield starts empty.

Put up to four cards in its window, in any mix:

- <ItemLink id="astrafabrica:capacity_card" />: 4000 more charge. Without cards 2000.
- <ItemLink id="astrafabrica:recharge_card" />: fills 30 FE a tick faster. Without cards 10.

An iron bullet takes 134, an arrow 100, a blast 5 for every block the shield saves.

<RecipeFor id="astrafabrica:capacity_card" />
<RecipeFor id="astrafabrica:recharge_card" />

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
  filled, and a blast costs 5 FE for every block the shield saves. The strongest shots break through.
- A shield that runs out of power, or takes a blow beyond its charge, stays down for a while. `config/astrafabrica.json` sets the seconds (`shield_cooldown`) and
  both costs (`fe_per_block`, `fe_per_blast_block`).
- A redstone signal switches it off, unless its window says otherwise.
- Its window can set it to stop players, mobs and dropped items too, the same way as shots. It pushes them back, at
  20 FE each time. Spectators pass. A redstone signal lets you through.
- Picked into a turret's group, it goes round with the turret and draws on its power.

<RecipeFor id="astrafabrica:energy_shield" />
