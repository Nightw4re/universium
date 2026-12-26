---
navigation:
  parent: blocks.md
  title: Power
  icon: astranavis:energy_interface
  position: 1
categories:
  - ship
item_ids:
  - astranavis:energy_interface
  - astranavis:creative_reactor
---

# Power

<Row>
  <BlockImage id="astranavis:energy_interface" scale="4" />
  <BlockImage id="astranavis:creative_reactor" scale="4" />
</Row>

A ship makes no power of its own.

## Energy Interface

Takes energy in from generators and cables of other mods, on any side, as fast as they give it. 10 FE make one unit of
ship energy. Each interface adds 10000 units to the store of the ship.

- On the ground it keeps up to 100000 FE. Charge it before you take off: a ship with an empty store does not fly.
- A generator you build into the ship goes on working in flight, if it can work inside the ship at all. One that needs
  the sky or the weather gets neither there.
- When you set the ship down, what is stored goes back into the interfaces, as far as it fits.

## Creative Energy Source

For trying ships out in creative. Its energy never runs out. The Creative Energy Source of Astra Porta does the same
when it is part of a ship.

Several sources add up. When there is too little, blocks are fed in this order: helm, gyroscopes, air, upright engines,
shields, level engines, travel drive.
