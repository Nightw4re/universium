---
navigation:
  title: "Zařízení a energie"
  icon: astraporta:dialing_console
  position: 2
  parent: index.md
item_ids:
  - astraporta:dialing_console
  - astraporta:portal_tablet
  - astraporta:portal_interface
---

# Zařízení a energie

* **Portal Core**: adresa, energie a moduly; stránky pro moduly, vzhled, přístup a stav. Nevytáčí.
* **Dialing Console**: vytáčí a odpojuje.
* **Portal Tablet**: vytáčí, ukazuje bránu, přepíná štít, posílá klíče, vede adresář. Dosah 32 bloků. S AE2 ho rozšíří
  Wireless Access Point.
* **Portal Interface**: součást rámu. Přijímá energii; komparátor při spojení čte 15; redstone zavře odchozí spojení; s
  Automation Module mohou vytáčet stroje.

## Energie

Vytáčející brána platí nejméně 2 miliony FE za otevření, k tomu vzdálenost a trochu za velikost, a pak každou sekundu
udržování. Polovina spotřebované energie dorazí do zásobníku cíle. **Cesta zpět není zaručená**: ověř, že druhá strana
má energii. Core pojme 50 milionů FE a přijme 1 milion FE za tick.

<RecipeFor id="astraporta:portal_tablet" />

<RecipeFor id="astraporta:portal_interface" />
