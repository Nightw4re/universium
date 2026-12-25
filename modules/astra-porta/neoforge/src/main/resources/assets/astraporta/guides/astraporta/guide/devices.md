---
navigation:
  title: "Devices and energy"
  icon: astraporta:dialing_console
  position: 2
  parent: index.md
item_ids:
  - astraporta:dialing_console
  - astraporta:portal_tablet
  - astraporta:portal_interface
---

# Devices and energy

* **Portal Core**: address, energy and modules; pages for modules, look, access and state. It does not dial.
* **Dialing Console**: dials and disconnects.
* **Portal Tablet**: dials, shows the gate, switches the shield, sends keys, keeps an address book. Reaches gates within
  32 blocks. With AE2, a Wireless Access Point extends it.
* **Portal Interface**: part of the ring. Takes energy; a comparator reads 15 while connected; redstone power closes the
  outgoing connection; with an Automation Module machines can dial.

## Energy

The dialing gate pays at least 2 million FE per opening, plus the distance and a little for size, then an upkeep every
second. Half of the spent energy arrives in the destination's storage. **You cannot always return**: check that the other
side has energy. A Core stores 50 million FE and takes 1 million FE per tick.

<RecipeFor id="astraporta:portal_tablet" />

<RecipeFor id="astraporta:portal_interface" />
