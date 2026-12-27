---
navigation:
  title: Turrets
  icon: astrafabrica:arrow_cannon
  position: 32
---

# Turrets

A turret is built from your own blocks and steered by you.

<GameScene zoom="3" interactive={true}>
  <Block id="minecraft:stone_brick_wall" />
  <Block id="minecraft:stone_brick_wall" y="1" />
  <Block id="minecraft:iron_block" y="2" />
  <Block id="astrafabrica:cannon" x="-1" y="2" p:facing="north" />
  <Block id="astrafabrica:cannon" x="1" y="2" p:facing="north" />
  <Block id="astrafabrica:cannon" x="-1" y="2" z="-1" p:facing="north" />
  <Block id="astrafabrica:cannon" x="1" y="2" z="-1" p:facing="north" />
  <Block id="minecraft:stone_brick_wall" z="1" />
  <Block id="astrafabrica:ammunition_store" y="1" z="1" />
  <Block id="astrafabrica:motion_controller" y="2" z="1" p:facing="south" />
  <Block id="astrafabrica:creative_energy_source" y="2" z="2" />
  <BoxAnnotation min="0 2 0" max="1 3 1" color="#ff9020">
    The pivot: sneak and use the drill on it
  </BoxAnnotation>
  <BoxAnnotation min="0 2 1" max="1 3 2" color="#ffdd00">
    The motion controller: you sit on it
  </BoxAnnotation>
  <BoxAnnotation min="0 1 1" max="1 2 2" color="#60ff60">
    The ammunition store
  </BoxAnnotation>
  <BoxAnnotation min="0 2 2" max="1 3 3" color="#40d0ff">
    Power, at the back of the controller
  </BoxAnnotation>
  <IsometricCamera yaw="45" pitch="30" />
</GameScene>

## Steps

1. Build a support, a pivot block on it, cannons beside the pivot and the controller right behind it.
2. With the drill, use the controller, then each block that is to turn: the pivot and the cannons.
3. Sneak and use the drill on the pivot.
4. Use the controller with an empty hand while sneaking and set the group's kind to **Turret**.
5. Put ammunition in the store.
6. Use the controller with an empty hand: look to aim, Space fires, Shift leaves.

## Good to know

- Ammunition: firework rockets or fire charges for cannons, bullets for bullet cannons.
- Energy comes from a source or an energy interface beside the controller: 200 a rocket, 50 a bullet.
- Cannons one behind another, facing alike, fire once from the front, as many times as strong, as the two pairs above.
- A store picked into the turret goes round with it; otherwise it has to stand beside the controller.
