# Decisions and open questions

## Decisions

| Date | Decision | Why |
| --- | --- | --- |
| 2026-12-24 | The project is a module of the Universium monorepo, not a repository `AstraPorta` of its own. | The owner asked for it. |
| 2026-12-24 | Mod id `astraporta`. | Specification §1. |
| 2026-12-24 | 26.3 is the default build target; 26.4 means the patch release 26.4.1. | §1; NeoForge for 26.4.1 is in beta. |
| 2026-12-24 | NeoForge only for now; `common/` stays free of loader imports for Fabric or Forge later. | Owner. |
| 2026-12-24 | MIT license. | Proposed in §1. |

## Verified

**NeoForge 26.3.0.119 energy API.** `EnergyHandler` reports amount and capacity as `long`, but `insert` and `extract`
take `int`, so one call moves at most 2,147,483,647 FE. `SimpleEnergyHandler` stores an `int`. The Core therefore
needs its own `long` storage behind an `EnergyHandler` that accepts energy and always extracts 0 (§8.5). Not checked
on 26.4.1.

## Not verified

- Sunrise: nothing seen so far identifies this platform.
- Stargate Journey's handling of ungenerated destinations (§6.1), AE2 (§12.5), wrench tools (§12.2), Immersive Portals
  and shaders (§14.2), ship mods (§15).
- What the Horizon mod API allows: custom blocks with data, rendering and teleportation.

## Open questions

Each has a suggestion; none is decided until the owner agrees.

| # | Question | Suggestion |
| --- | --- | --- |
| 1 | Which Minecraft version will the Universum modpack run? WebCraft in this repository targets 1.21.1 and 26.1.2, this mod 26.3+. | Decide before stage 1, it changes the APIs used. |
| 2 | Smallest gate: Core and 8 Nodes are 9 blocks, but a 1x2 opening has 6 frame places by edge (10 with corners). Do corner blocks belong to the gate? | Yes, corners are part of the frame; the smallest gate then fits 9 blocks. |
| 3 | B cannot close a connection before a player passed, and its active shield stops players. An attacker can hold B for 300 s and redial. Wanted? | A configurable cooldown before the same origin may dial the same gate again. |
| 4 | After unlocking with a key, does the shield stay off for later connections? | Off until the connection ends, then back to what the owner set. |
| 5 | Is energy charged when dialing fails? | No, charge only when the connection opens. |
| 6 | Should the Transfer Rate be limited? | 0 to 100 %; above 100 % would create energy. |
| 7 | A return trip needs as much as the way there. An empty gate gets only the transferred share, so upkeep must add up to the activation cost, and its capacity must hold it. | Treat both as balancing rules and test them. |
| 8 | What happens when a reserved gate's chunk generates before anyone dials, or its Core is mined? | The gate takes its reserved identity when generated; a mined Core keeps it and nothing regenerates. |
| 9 | Which destinations get reserved? Structures of an endless world cannot all be reserved in advance. | A finite list defined by datapacks. |
| 10 | Entering A from the back: is the horizontal position mirrored, and on which side of B does one come out? | Keep left and right as the traveller sees them; exit on B's preferred side (§9.3). |
| 11 | Only destination chunks are required to be loaded (§9.5). When the last player leaves A, its chunks could unload while A still pays for the connection and shows the shield. | Hold tickets for the origin gate too while the connection is open, counted against the same limit. |

Left open by the specification itself: the use of the eighth Node and longer addresses (§5.1), the distance algorithm
(§8.3), costs and capacities (§8.2, §8.5), upgrade slots, recipes and tiers (§4.2), and removing capacitors from a
charged storage (§8.5).
