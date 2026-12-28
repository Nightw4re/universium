---
navigation:
  parent: blocks.md
  title: Power
  icon: astrafabrica:energy_interface
  position: 1
---

# Power

<Row>
  <BlockImage id="astrafabrica:energy_interface" scale="4" />
  <BlockImage id="astrafabrica:thermal_dynamo" scale="4" />
  <BlockImage id="astrafabrica:creative_energy_source" scale="4" />
</Row>

A ship makes no power of its own. It takes it from the energy interfaces and energy sources built into it; both are
blocks of Astra Fabrica.

- 10 FE make one unit of ship energy. Each interface adds 10000 units to the store of the ship.
- On the ground an interface keeps up to 100000 FE. Charge it before you take off: a ship with an empty store does not
  fly.
- A generator you build into the ship goes on working in flight, if it can work inside the ship at all. One that needs
  the sky or the weather gets neither there.
- When you set the ship down, what is stored goes back into the interfaces, as far as it fits.
- The energy of a Creative Energy Source never runs out.

Several sources add up. When there is too little, blocks are fed in this order: helm, gyroscopes, air, upright engines,
shields, level engines, travel drive.

## In survival

The Thermal Dynamo of Astra Fabrica burns what a furnace does and feeds what stands beside it. Put it beside an
energy interface and charge the ship before you take off, or build it into the ship and feed it in flight. The
creative source is for creative mode only.

<RecipeFor id="astrafabrica:thermal_dynamo" />
<RecipeFor id="astrafabrica:energy_interface" />
