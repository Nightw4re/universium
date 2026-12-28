---
navigation:
  parent: blocks.md
  title: Energie
  icon: astrafabrica:energy_interface
  position: 1
---

# Energie

<Row>
  <BlockImage id="astrafabrica:energy_interface" scale="4" />
  <BlockImage id="astrafabrica:thermal_dynamo" scale="4" />
  <BlockImage id="astrafabrica:creative_energy_source" scale="4" />
</Row>

Loď sama žádnou energii nevyrábí. Bere ji z energetických vstupů a zdrojů energie, které jsou v ní zabudované; obojí
jsou bloky Astra Fabrica.

- 10 FE je jedna jednotka energie lodi. Každý vstup přidá do zásobníku lodi 10000 jednotek.
- Na zemi pojme vstup až 100000 FE. Před vzletem ho nabij: s prázdným zásobníkem loď neletí.
- Generátor zabudovaný do lodi běží i za letu, pokud uvnitř lodi vůbec běžet může. Když potřebuje oblohu nebo počasí,
  nemá tam ani jedno.
- Když loď posadíš, uložená energie se vrátí do vstupů, kolik se vejde.
- Kreativnímu zdroji energie energie nikdy nedojde.

Víc zdrojů se sčítá. Když energie nestačí, bloky ji dostávají v tomto pořadí: kormidlo, gyroskopy, vzduch, svislé
motory, štíty, vodorovné motory, cestovní pohon.

## V survivalu

Tepelné dynamo z Astra Fabriky pálí totéž co pec a živí to, co stojí vedle něj. Postav ho vedle energetického
vstupu, před vzletem loď nabij, nebo dynamo zabuduj do lodi a přikládej za letu. Kreativní zdroj je jen pro
kreativní režim.

<RecipeFor id="astrafabrica:thermal_dynamo" />
<RecipeFor id="astrafabrica:energy_interface" />
