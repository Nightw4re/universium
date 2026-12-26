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
  - astraporta:creative_energy_source
---

# Zařízení a energie

* **Portal Core**: adresa, energie a moduly; stránky pro moduly, vzhled, přístup a stav. Nevytáčí.
* **Dialing Console**: vytáčí a odpojuje.
* **Portal Tablet**: vytáčí, ukazuje bránu, přepíná štít, posílá klíče, vede adresář. Dosah 32 bloků. S AE2 ho rozšíří
  Wireless Access Point. Dokud ho držíš v ruce, modré jiskry označují bránu, na které se otevře.
* **Portal Interface**: součást rámu. Přijímá energii; komparátor při spojení čte 15; redstone zavře odchozí spojení; s
  Automation Module mohou vytáčet stroje.

Na stránce *Vzhled* v Core jsou tři sloty pro vzhled rámu, zámků a svítících zámků: přetáhni na ně plný blok. Když se na bránu díváš skrz vodu nebo sklo před ní, hladina brány za nimi vidět není.

## Psaní a kopírování adres

V konzoli i tabletu prostě piš na klávesnici počítače; písmena se převedou na velká. **Enter** vytočí, **Ctrl+V** vloží
zkopírovanou adresu. Kliknutím na adresu brány (stránka *Informace* v Core, záhlaví konzole a tabletu) ji zkopíruješ.

## Energie

Vytáčející brána platí nejméně 2 miliony FE za otevření, k tomu vzdálenost a trochu za velikost, a pak každou sekundu
udržování. Polovina spotřebované energie dorazí do zásobníku cíle. **Cesta zpět není zaručená**: ověř, že druhá strana
má energii. Core pojme 50 milionů FE a přijme 1 milion FE za tick.

**Na testování:** Kreativní zdroj energie (jen v kreativním inventáři) donekonečna plní bránu, jejíhož Core nebo
Interface se dotýká, mimo otvor. Jiné módy nenapájí.

<RecipeFor id="astraporta:portal_tablet" />

<RecipeFor id="astraporta:portal_interface" />
