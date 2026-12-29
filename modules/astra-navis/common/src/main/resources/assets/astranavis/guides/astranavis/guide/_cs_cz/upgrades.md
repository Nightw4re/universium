---
navigation:
  title: Karty vylepšení
  icon: astranavis:strength_card_3
  position: 4
  parent: index.md
item_ids:
  - astranavis:strength_card_1
  - astranavis:strength_card_2
  - astranavis:strength_card_3
  - astranavis:strength_card_4
  - astranavis:strength_card_5
  - astranavis:strength_card_6
  - astranavis:efficiency_card_1
  - astranavis:efficiency_card_2
  - astranavis:efficiency_card_3
---

# Karty vylepšení

<Row>
  <ItemImage id="astranavis:strength_card_1" scale="3" />
  <ItemImage id="astranavis:strength_card_2" scale="3" />
  <ItemImage id="astranavis:strength_card_3" scale="3" />
  <ItemImage id="astranavis:strength_card_4" scale="3" />
  <ItemImage id="astranavis:strength_card_5" scale="3" />
  <ItemImage id="astranavis:strength_card_6" scale="3" />
</Row>
<Row>
  <ItemImage id="astranavis:efficiency_card_1" scale="3" />
  <ItemImage id="astranavis:efficiency_card_2" scale="3" />
  <ItemImage id="astranavis:efficiency_card_3" scale="3" />
</Row>

Motory, gyroskopy, stabilizátory a cestovní pohony berou dvě karty: **sílu** (I až IV, v motoru až VI) a **úspornost** (I až III,
která ubere 20, 35 nebo 50 % příkonu). Kartu na blok použij, nebo prázdnou rukou otevři jeho okno. Jde to i na
palubě letící lodi. Dřívější karta se vrátí; rozbitý blok karty vypustí.

Blok s kartou síly III je to, co byl v dřívější verzi těžký blok. Těžké bloky se v něj samy promění.

## Jak rychle

Na planetě letí každá loď nejvýš 50 bloků za sekundu. Ve vesmíru určuje strop nejlepší karta síly mezi motory: bez
karty 50, pak 70, 90, 120 a 150; V a VI letí stejně rychle jako IV.

Server nastavuje stropy v `config/astranavis-server.json`: pro dimenzi, pro skupinu dimenzí, pro beztížné
(`weightless`) nebo jako `default`; jedno číslo, nebo seznam podle karty, od 1 do 200. Změněný soubor platí během několika sekund.

```json
{
  "groups": { "planets": ["minecraft:overworld", "astramundis:mars"] },
  "top_speed": {
    "default": 50,
    "weightless": [50, 70, 90, 120, 150],
    "planets": 60,
    "minecraft:the_end": [50, 60, 70, 80, 90]
  }
}
```

## Výroba

<RecipeFor id="astranavis:strength_card_1" />
<RecipeFor id="astranavis:strength_card_2" />
<RecipeFor id="astranavis:strength_card_3" />
<RecipeFor id="astranavis:strength_card_4" />
<RecipeFor id="astranavis:efficiency_card_1" />
<RecipeFor id="astranavis:efficiency_card_2" />
<RecipeFor id="astranavis:efficiency_card_3" />

- **1 × Karta síly V** (molekulární fabrikátor, karta Q, 1200 FE/t, 400 t): 4 × Gravitační mřížka, 2 × Setrvačný tlumič, 2 × Reaktorová sběrnice, 1 × Fúzní vstřikovač
- **1 × Karta síly VI** (molekulární fabrikátor, karta T, 4000 FE/t, 1200 t): 8 × Segment pohonu, 4 × Superhustá deska, 1 × Kotva singularity, 1 × Srdce reaktoru, 2 × Semeno počátku, 2000 mB Fázové chladivo

## Co server lodi dovolí

Stejný soubor může omezit, co se složí a co opustí dimenzi; 0 nebo nic znamená bez omezení. `max_mass` je nejvíc bloků
lodi, `max_engines` nejvíc motorů, `travel_reserve` energie v FE, kterou loď musí mít, aby mohla do jiné dimenze.

```json
"ship": { "max_mass": 0, "max_engines": 0, "travel_reserve": 0 }
```

Loď, která by se objevila uvnitř něčeho, se objeví výš. Kormidlo, které pravidla vlastností vyhradí jen někomu, poslechne jen jeho: ostatní ho mohou zastavit a nechat klesnout, ale ne řídit ani přivolat.
