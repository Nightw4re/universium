---
navigation:
  title: Engines and balance
  icon: astranavis:engine
  position: 20
item_ids:
  - astranavis:engine
  - astranavis:heavy_engine
  - astranavis:gyroscope
  - astranavis:heavy_gyroscope
  - astranavis:stabiliser
  - astranavis:heavy_stabiliser
---

# Engines and balance

An <ItemLink id="astranavis:engine" /> pushes both ways along the line you look when you place it.

- Placed **looking down or up**, it holds the ship in the air.
- Placed **level**, it drives it.

What counts is where the engines are, seen from the ship's **centre of mass**. The stronger side gives only as much as
the weaker, so a balanced ship goes straight. A weak engine far out can balance a strong one close in.

## Engines on both sides

The ship drives and turns. More engines, or further from the middle, turn it faster.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:oak_planks" x="0" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="2" />
  <Block id="astranavis:helm" x="2" y="1" z="1" p:facing="south" />
  <Block id="astranavis:engine" x="0" y="1" z="0" p:facing="south" />
  <Block id="astranavis:engine" x="4" y="1" z="0" p:facing="south" />
  <IsometricCamera yaw="225" pitch="35" />
</GameScene>

## Engines on one side only

The ship only spins. It cannot go straight.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:oak_planks" x="0" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="2" />
  <Block id="astranavis:helm" x="2" y="1" z="1" p:facing="south" />
  <Block id="astranavis:engine" x="0" y="1" z="0" p:facing="south" />
  <Block id="astranavis:engine" x="1" y="1" z="0" p:facing="south" />
  <IsometricCamera yaw="225" pitch="35" />
</GameScene>

## One engine in the middle

The ship drives ahead and back, but cannot turn.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:oak_planks" x="0" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="2" />
  <Block id="astranavis:helm" x="2" y="1" z="1" p:facing="south" />
  <Block id="astranavis:engine" x="2" y="1" z="0" p:facing="south" />
  <IsometricCamera yaw="225" pitch="35" />
</GameScene>

## Holding the ship up

- With nothing under one side the ship goes down, that side first. On the ground it settles level, so you can set it
  down and repair it.
- With no upright engine at all, a ship still flies by speed, like a plane: about 14 blocks a second carries all of its
  weight. It cannot hang in place. It needs a long runway.
- In space nothing has to be held up.

In a large ship the centre of mass is not where it looks. Put upright engines all over the hull, not in one spot.

## Easier handling

- A <ItemLink id="astranavis:gyroscope" /> helps the ship stay level, and helps it turn if its engines can turn it.
- A <ItemLink id="astranavis:stabiliser" /> brakes drift nobody ordered.

A bigger ship is slower to answer and takes more power. Use heavy blocks for large ships.
