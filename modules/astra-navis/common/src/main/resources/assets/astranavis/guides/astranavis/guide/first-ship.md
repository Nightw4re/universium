---
navigation:
  title: Your first ship
  icon: astranavis:helm
  position: 10
---

# Your first ship

A small ship that drives, turns and hangs in the air. Drag to look around it.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:oak_planks" x="0" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="3" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="4" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="3" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="4" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="3" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="4" />
  <Block id="astranavis:engine" x="1" y="0" z="2" p:facing="up" />
  <Block id="astranavis:helm" x="1" y="1" z="2" p:facing="south" />
  <Block id="astrafabrica:energy_interface" x="2" y="1" z="2" p:facing="up" />
  <Block id="astranavis:engine" x="0" y="1" z="0" p:facing="south" />
  <Block id="astranavis:engine" x="2" y="1" z="0" p:facing="south" />
  <IsometricCamera yaw="225" pitch="35" />
</GameScene>

1. Build it, then join its blocks with the [Assembly Drill](block-assembly-drill.md): use two opposite corners around it.
   Only joined blocks that hang together with the helm become the ship, up to 300,000.
2. The front of the ship is where you look when you place the <ItemLink id="astranavis:helm" />.
3. Add an <ItemLink id="astrafabrica:energy_interface" /> and feed it energy before you take off.
4. Add engines: one standing upright under the middle to hold the ship, two level at the back to drive and turn it.
5. Use the helm to put the ship together. Then use the ship where the helm is to sit down.

## Seats

Cushions lying on the ship fly with it, and passengers can sit on them.

## When it did not turn out

To change the ship, set it down first: sneak and use the helm. It turns back into blocks. A ship is never an item in
your inventory.

More in [When something goes wrong](problems.md).
