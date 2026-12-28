# Decisions and open questions

## Decisions

| Date | Decision | Why |
| --- | --- | --- |
| 2026-12-24 | A module of the Universium monorepo, named Astra Navis. | The owner proposed both. |
| 2026-12-24 | Java 26.3 and 26.4.1, and Rust. | Owner. |
| 2026-12-24 | NeoForge, Fabric and Forge; mod id `astranavis`; MIT license; Horizon for Rust. | Follows Astra Porta; the owner can change it. |
| 2026-12-24 | An own ship layer on Rapier, with Eureka as the model for ship modules. | Owner chose option B of [Prior work](PRIOR-WORK.md). |
| 2026-12-24 | The rules are written once in Rust and Java calls them as a native library. | Replaced on 2026-12-28; the rules are still written once. |
| 2026-12-24 | Power and lift modules beside helm, engine, shield, weapon and travel drive; the helm levels the ship. | Provisional; the named modules need power, and a ship needs something to hold its weight. |
| 2026-12-24 | Oxygen is part of the mod, with no dependency on a space mod. | Owner. |
| 2026-12-24 | Two ways to hold air: a generator fills a sealed room up to a limit, a containment shield holds a bubble without walls and takes more power. | Provisional. |
| 2026-12-24 | Which dimensions have no breathable air is data, so that other mods' dimensions can be listed; an unlisted one is breathable. | Provisional. |
| 2026-12-25 | Larger ships answer slower and take more energy; gyroscopes and sensors counter the first; generators are blocks of the ship. | Owner. |
| 2026-12-25 | A gyroscope adds turning and levelling strength; a stabiliser brakes drift and spin that nobody ordered. Both draw power. | Provisional. |
| 2026-12-25 | Ships are improved with blocks; crafting them is left for later. | Owner. |
| 2026-12-25 | Flying city and space ship schematics of the owner are the measure of the size a ship has to reach. | Owner. |
| 2026-12-25 | Logs and leaves belong to a ship when they touch it, so that wooden ships and gardens fly. Soil, sand, stone and water still stay behind. | Provisional. |
| 2026-12-25 | What floats free is a ship as a whole; what reaches the ground (more than 20,000 blocks of it) leaves the ground behind. Bedrock never moves. | Provisional. A small floating island of up to 300,000 blocks would be taken whole. |
| 2026-12-25 | Blocks of a ship hang together over faces and edges; rooms of air over faces only. | Provisional; neither of the owner's ships holds together by faces alone. |
| 2026-12-25 | Blackstone is no longer ground: of the Nether only netherrack and basalt are. | Provisional; a third of the space ship is blackstone. |
| 2026-12-25 | A ship has at most 300,000 blocks and reaches 255 blocks above and below its helm. | Provisional. |
| 2026-12-25 | Heavy reactor, lift, engine, gyroscope and stabiliser for large ships. | Provisional numbers. |
| 2026-12-26 | A ship is only what the assembly drill has joined; nothing is taken for touching it. | Owner. |
| 2026-12-26 | No reactors: a ship takes energy through an energy interface, 10 FE a unit, no limit per tick. | Owner; the ratio and the store of 10000 units are provisional. |
| 2026-12-26 | The blocks that work without ships (energy interface, creative source, oxygen generator, containment shield, air and cold) are a mod of their own, Astra Fabrica, which Navis requires. | Owner; the name follows the owner's icon file. |
| 2026-12-25 | One space dimension of the mod; the travel drive takes a ship there and back, started with jump and sprint together. | Provisional. Planets and other mods' dimensions are open. |
| 2026-12-25 | Shots are instant rays; shields take 10 of each; a block that gets a shot through drops with what is in it; cannons fire on forward with back. | Provisional numbers and keys. |
| 2026-12-25 | NeoForge 26.3 comes first. A ship of a few blocks has to move, be drawn, carry a walking player and take them to another dimension and back before engines, weapons and large ships get more work. | Owner. |
| 2026-12-24 | The blocks of a ship are kept in a hidden dimension; an entity carries and draws them. | Provisional; built. |
| 2026-12-25 | Running out of air looks and lasts as under water; space also freezes. Dimensions and biomes are set in a config. | Owner. |
| 2026-12-25 | Overworld, Nether and End are mild; limits are for other dimensions. | Owner. |
| 2026-12-25 | By default only the mod's space is limited; dimensions of other mods are mild until listed. Held air is warm, and leather armour keeps the frost away. | Provisional. |
| 2026-12-25 | A ship is never an inventory item. A destroyed ship leaves its blocks and what it carried. | Owner. |
| 2026-12-25 | A ship is destroyed by a shot through its helm; the wreck stays where it was and does not fall. | Provisional. |
| 2026-12-25 | No lift blocks: upright engines hold a ship, and without them it flies only by speed. | Owner. |
| 2026-12-25 | Engines move a ship only balanced about its centre of mass; the stronger side holds back to the weaker. One side only spins the ship. | Owner. |
| 2026-12-25 | Turning takes engines on both sides; one engine drives ahead and astern. Take-off speed 14 blocks a second, middle 0.6 block. | Provisional. |
| 2026-12-26 | The mod's own space dimension is removed: space belongs to Astra Mundis, which calls `ShipApi`. Without that mod there is no space. | Owner. |
| 2026-12-26 | Without weight, upright engines only push the way asked, so a ship keeps its speed. | Follows the Astra Mundis assignment. |
| 2026-12-28 | Java runs the Rust as WebAssembly translated into classes by Chicory, as Astra Fabrica does. | One jar for every system, as the user asked. Measured on a ship of 97,000 blocks, warmed up: a tick of the physics about 3 ms against 0.1 ms native, a rebuild about 0.4 s against 0.1 s; a ship of 1,300 blocks costs about as much a tick. A panic is a trap, after which the physics of that game answers nothing more. |

## Open questions

1. **Can Horizon carry the chosen design?** The physics runs: on a headless `fe2aeab` server a ship of three blocks fell
   and came to rest. Drawing a moving ship and standing on it have not been tried.
2. **Where are planets?** In Astra Mundis. What should the travel drive do now, or should it go?
3. **Any link to Astra Porta?** For example ships passing through gates.
