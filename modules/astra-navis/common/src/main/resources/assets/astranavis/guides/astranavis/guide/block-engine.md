---
navigation:
  title: Engines
  icon: astranavis:engine
  position: 3
  parent: blocks.md
item_ids:
  - astranavis:engine
  - astranavis:heavy_engine
---

# Engines

<Row>
  <BlockImage id="astranavis:engine" scale="4" />
  <BlockImage id="astranavis:heavy_engine" scale="4" />
</Row>

Holds or drives the ship. Which of the two depends on how you place it.

## Which way to place it

What counts is **where you look while placing it**. An engine pushes both ways, so only its line matters.

| How it lies | How to place it | What it does |
| --- | --- | --- |
| Upright | look steeply down or up | holds the ship and lets it climb |
| Level, along the ship | look towards the bow or the stern | drives ahead and back, turns the ship |
| Level, across the ship | look towards a side | only helps turning |

The bow is where you looked when you placed the helm.

## Numbers

| | Holds up | Power upright | Thrust level | Power level | Full thrust after |
| --- | --- | --- | --- | --- | --- |
| Engine | about 150 blocks | up to 10 | 150 | up to 20 | 1 s |
| Heavy Engine | about 3000 blocks | up to 200 | 50000 | up to 1000 | 2 s |

## Margin

Leave a margin: a ship near the limit hovers but hardly climbs.

## Common mistake

All upright engines on one side. The ship goes down, that side first. See
[Engines and balance](engines.md).
