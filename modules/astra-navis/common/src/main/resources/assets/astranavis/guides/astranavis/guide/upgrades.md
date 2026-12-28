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
</Row>
<Row>
  <ItemImage id="astranavis:efficiency_card_1" scale="3" />
  <ItemImage id="astranavis:efficiency_card_2" scale="3" />
  <ItemImage id="astranavis:efficiency_card_3" scale="3" />
</Row>

Engines, gyroscopes, stabilisers and travel drives take two cards: one of **strength** (I to IV) and one of
**efficiency** (I to III, which takes 20, 35 or 50 % less power). Use a card on the block, or open its window with an
empty hand. It works aboard a flying ship too. The card that was there comes back; a broken block drops its cards.

A block with a strength card III is what the heavy block of earlier versions was. Heavy blocks turn into that by
themselves.

## How fast

On a planet every ship flies at most 50 blocks a second. In space the best strength card among the engines sets the
limit: without a card 50, then 70, 90, 120 and 150.

A server sets the limits in `config/astranavis-server.json`, by dimension, by a group of dimensions, for `weightless`
ones or as the `default`; one number, or five by the card, from 1 to 200. A changed file takes hold within seconds.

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
