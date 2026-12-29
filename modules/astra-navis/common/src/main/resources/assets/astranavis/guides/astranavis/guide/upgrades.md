---
navigation:
  title: Upgrade cards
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

# Upgrade cards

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

Engines, gyroscopes, stabilisers and travel drives take two cards: one of **strength** (I to IV, in an engine up to VI) and one of
**efficiency** (I to III, which takes 20, 35 or 50 % less power). Use a card on the block, or open its window with an
empty hand. It works aboard a flying ship too. The card that was there comes back; a broken block drops its cards.

A block with a strength card III is what the heavy block of earlier versions was. Heavy blocks turn into that by
themselves.

## How fast

On a planet every ship flies at most 50 blocks a second. In space the best strength card among the engines sets the
limit: without a card 50, then 70, 90, 120 and 150; V and VI fly as fast as IV.

A server sets the limits in `config/astranavis-server.json`, by dimension, by a group of dimensions, for `weightless`
ones or as the `default`; one number, or a list by the card, from 1 to 200. A changed file takes hold within seconds.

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

## Crafting

<RecipeFor id="astranavis:strength_card_1" />
<RecipeFor id="astranavis:strength_card_2" />
<RecipeFor id="astranavis:strength_card_3" />
<RecipeFor id="astranavis:strength_card_4" />
<RecipeFor id="astranavis:efficiency_card_1" />
<RecipeFor id="astranavis:efficiency_card_2" />
<RecipeFor id="astranavis:efficiency_card_3" />

- **1 × Strength card V** (molecular fabricator, card Q, 1200 FE/t, 400 t): 4 × Gravity Lattice, 2 × Inertial Damper, 2 × Reactor Bus, 1 × Fusion Injector
- **1 × Strength card VI** (molecular fabricator, card T, 4000 FE/t, 1200 t): 8 × Drive Segment, 4 × Superdense Plate, 1 × Singularity Anchor, 1 × Reactor Heart, 2 × Origin Seed, 2000 mB Phase Coolant

## What a server allows a ship

The same file may limit what is put together and what leaves a dimension; 0 or nothing is no limit. `max_mass` is the
most blocks of a ship, `max_engines` the most engines, `travel_reserve` the energy in FE a ship has to hold to travel
to another dimension.

```json
"ship": { "max_mass": 0, "max_engines": 0, "travel_reserve": 0 }
```

A ship that would arrive inside something comes out higher up. A helm the property rules keep to some players answers only to them: others can stop it and let it sink, but not drive or call it.
