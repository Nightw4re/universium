---
navigation:
  parent: blocks.md
  title: Energie
  icon: astranavis:energy_interface
  position: 1
categories:
  - ship
item_ids:
  - astranavis:energy_interface
  - astranavis:creative_reactor
---

# Energie

<Row>
  <BlockImage id="astranavis:energy_interface" scale="4" />
  <BlockImage id="astranavis:creative_reactor" scale="4" />
</Row>

Loď sama žádnou energii nevyrábí.

## Energetický vstup

Bere energii z generátorů a kabelů jiných modů, z kterékoli strany a tak rychle, jak ji dávají. 10 FE je jedna
jednotka energie lodi. Každý vstup přidá do zásobníku lodi 10000 jednotek.

- Na zemi pojme až 100000 FE. Před vzletem ho nabij: s prázdným zásobníkem loď neletí.
- Generátor zabudovaný do lodi běží i za letu, pokud uvnitř lodi vůbec běžet může. Když potřebuje oblohu nebo počasí,
  nemá tam ani jedno.
- Když loď posadíš, uložená energie se vrátí do vstupů, kolik se vejde.

## Kreativní zdroj energie

Na zkoušení lodí v kreativním režimu. Energie mu nikdy nedojde. Totéž dělá Creative Energy Source z Astra Porta, když
je součástí lodi.

Víc zdrojů se sčítá. Když energie nestačí, bloky ji dostávají v tomto pořadí: kormidlo, gyroskopy, vzduch, svislé
motory, štíty, vodorovné motory, cestovní pohon.
