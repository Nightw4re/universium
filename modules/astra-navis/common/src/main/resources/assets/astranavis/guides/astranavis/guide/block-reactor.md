---
navigation:
  title: Reactors
  icon: astranavis:reactor
  position: 2
  parent: blocks.md
item_ids:
  - astranavis:reactor
  - astranavis:heavy_reactor
  - astranavis:creative_reactor
---

# Reactors

<Row>
  <BlockImage id="astranavis:reactor" scale="4" />
  <BlockImage id="astranavis:heavy_reactor" scale="4" />
  <BlockImage id="astranavis:creative_reactor" scale="4" />
</Row>

Gives the whole ship its power. Without one nothing works. Where it sits and how it is turned does not matter.

| | Power a second | Stores |
| --- | --- | --- |
| Reactor | 200 | 400 |
| Heavy Reactor | 4000 | 8000 |

## Creative Reactor

Has practically endless power. It is for trying ships out in creative mode.

## When power is short

Several reactors add up. When there is too little, blocks are fed in this order: helm, gyroscopes, air, upright engines,
shields, other engines, then travel drive, weapons and stabilisers.

So a ship with too little power first loses guns and speed. But **gyroscopes come before the upright engines**: a heavy
gyroscope on a plain reactor leaves nothing to hold the ship up.
