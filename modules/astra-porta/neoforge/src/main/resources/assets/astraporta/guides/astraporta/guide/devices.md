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
  - astraporta:creative_energy_source
---

# Devices and energy

* **Portal Core**: address, energy and modules; pages for modules, look, access and state. It does not dial.
* **Dialing Console**: dials and disconnects.
* **Portal Tablet**: dials, shows the gate, switches the shield, sends keys, keeps an address book. Reaches gates within
  32 blocks. With AE2, a Wireless Access Point extends it. While you hold it, blue sparks mark the gate it will open on.
* **Portal Interface**: part of the ring. Takes energy; a comparator reads 15 while connected; redstone power closes the
  outgoing connection; with an Automation Module machines can dial.

The Core's *Look* page has three slots for the look of the ring, the locks and the lit locks: drag a full block onto one. A gate seen through water or glass in front of it is hidden behind them.

## Typing and copying addresses

In the Console and the Tablet just type on your keyboard; letters become capitals. **Enter** dials, **Ctrl+V** pastes a
copied address. Click a gate's address (Core page *Info*, top of the Console and Tablet) to copy it.

## Energy

The dialing gate pays at least 2 million FE per opening, plus the distance and a little for size, then an upkeep every
second. Half of the spent energy arrives in the destination's storage. **You cannot always return**: check that the other
side has energy. A Core stores 50 million FE and takes 1 million FE per tick.

**For testing:** the Creative Energy Source (creative inventory only) endlessly fills a gate whose Core or Interface it
touches, outside the opening. It does not power other mods.

<RecipeFor id="astraporta:portal_tablet" />

<RecipeFor id="astraporta:portal_interface" />
