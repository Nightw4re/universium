# Decisions and open questions

## Decisions

| Date | Decision | Why |
| --- | --- | --- |
| 2026-12-24 | The project is a module of the Universium monorepo, not a repository `AstraPorta` of its own. | The owner asked for it. |
| 2026-12-24 | Mod id `astraporta`. | Specification §1. |
| 2026-12-24 | 26.3 is the default build target; 26.4 means the patch release 26.4.1. | §1; NeoForge for 26.4.1 is in beta. |
| 2026-12-24 | NeoForge only for now; `common/` stays free of loader imports for Fabric or Forge later. | Owner. |
| 2026-12-24 | MIT license. | Proposed in §1. |
| 2026-12-24 | The new Universum version builds on 26.3 and newer; the owner's mods it needs are upgraded to it. | Owner. |
| 2026-12-24 | Corner blocks are optional and do not count. So 9 required blocks need an opening with at least 9 places by face, for example 2x3 or 1x4 (10 places). | Owner; the sizes follow from §3.1. |
| 2026-12-24 | A closed connection frees both gates, with no cooldown. Dialing is slow, for example 2 s per character. | Owner. |

## Implemented provisionally

Suggestions from the open questions below that the code follows until the owner decides otherwise. Limits, costs and
times are server configuration.

- Questions 1, 2, 3, 5, 6, 7 and 8 work as suggested there.
- A Portal Interface reports a connection to a comparator, not as redstone power; its own signal would otherwise close
  the gate. A redstone signal into it closes the connection from the origin side.
- A charged Shield Module can be removed; the gate keeps the shield energy for when a module returns.
- Ender dragons and their parts do not pass through gates.
- The chunk limit counts the whole area a ticket loads; the default of 2048 covers 16 connections of small gates.

## Verified

**NeoForge 26.3.0.119 energy API.** `EnergyHandler` reports amount and capacity as `long`, but `insert` and `extract`
take `int`, so one call moves at most 2,147,483,647 FE. `SimpleEnergyHandler` stores an `int`. The Core therefore
needs its own `long` storage behind an `EnergyHandler` that accepts energy and always extracts 0 (§8.5). Not checked
on 26.4.1.

**Differences between 26.3 and 26.4.1 found so far.** The update tag of a block entity takes a different registry
lookup type (kept in `common/src/minecraft/<version>/`), and some sound constants moved.

## Not done yet

- Screens and rendering have only been compiled; see the README for what to check in a game.
- No dialing animation, shield effects beyond sparks and a sound, or own sounds. The camouflage is drawn over the
  whole block and does not merge with neighbouring blocks.
- Reserved gates are a fixed list of places (two ship with the mod). Gates inside generated structures (§6), puzzles
  beyond address fragments, and regeneration rules per dimension are not implemented.
- Portal Vision (§14.2), AE2 (§12.5), ship systems (§15), Supergates above the configured limits, Fabric or Forge,
  and everything beyond the empty Horizon skeleton (§2) are not started.

## Not verified

- Sunrise: nothing seen so far identifies this platform.
- Stargate Journey's handling of ungenerated destinations (§6.1), AE2 (§12.5), wrench tools (§12.2), Immersive Portals
  and shaders (§14.2), ship mods (§15).
- What the Horizon mod API allows: custom blocks with data, rendering and teleportation.

## Open questions

Each has a suggestion; none is decided until the owner agrees.

| # | Question | Suggestion |
| --- | --- | --- |
| 1 | After unlocking with a key, does the shield stay off for later connections? | Off until the connection ends, then back to what the owner set. |
| 2 | Is energy charged when dialing fails? | No, charge only when the connection opens. |
| 3 | Should the Transfer Rate be limited? | 0 to 100 %; above 100 % would create energy. |
| 4 | A return trip needs as much as the way there. An empty gate gets only the transferred share, so upkeep must add up to the activation cost, and its capacity must hold it. | Treat both as balancing rules and test them. |
| 5 | What happens when a reserved gate's chunk generates before anyone dials, or its Core is mined? | The gate takes its reserved identity when generated; a mined Core keeps it and nothing regenerates. |
| 6 | Which destinations get reserved? Structures of an endless world cannot all be reserved in advance. | A finite list defined by datapacks. |
| 7 | Entering A from the back: is the horizontal position mirrored, and on which side of B does one come out? | Keep left and right as the traveller sees them; exit on B's preferred side (§9.3). |
| 8 | Only destination chunks are required to be loaded (§9.5). When the last player leaves A, its chunks could unload while A still pays for the connection and shows the shield. | Hold tickets for the origin gate too while the connection is open, counted against the same limit. |

Left open by the specification itself: the use of the eighth Node and longer addresses (§5.1), the distance algorithm
(§8.3), costs and capacities (§8.2, §8.5), upgrade slots, recipes and tiers (§4.2), and removing capacitors from a
charged storage (§8.5).
