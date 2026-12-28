# Architecture

The layout follows Astra Porta.

| Folder | Holds |
| --- | --- |
| `core/` | Plain Java without Minecraft: the calls into the physics (`ShipWorld`). |
| `common/` | The mod against vanilla Minecraft. Entry `AstraNavis.init()`. |
| `neoforge/` | What NeoForge needs; compiles `core/` and `common/` into its jar. |
| `fabric/` | The same for Fabric; a Gradle build of its own. |
| `forge/` | The same for Forge; a Gradle build of its own. |
| `rust/` | The Horizon mod, pinned to one game build. `src/ship/` holds the physics and module rules. |
| `wasm/` | The WebAssembly interface around `rust/src/ship/` that Java calls. |

The rules exist once, in `rust/src/ship/`. They are a folder inside the mod and not a crate of their own because a
Horizon package refuses a nested `Cargo.toml`.

The design of moving ships is open, see [Decisions](DECISIONS.md).

## WebAssembly as the core

A rule that needs no Minecraft belongs in `rust/src/ship/`; Java only asks. A port to Rust then takes the rules as
they are and writes the other side of the calls again.

| In `rust/src/ship/` | |
| --- | --- |
| `mod.rs` | The bodies and their forces; what a shot, a blast and a crash break; the speed limit; saving a ship. |
| `modules.rs` | What a module of each kind does with its numbers. |
| `pilot.rs` | The autopilot, with what it sees below and ahead. |
| `around.rs` | What hangs together, sealed rooms, shields aboard, what a ship carries. |
| `warnings.rs` | What is wrong with a ship as it was assembled. |

Where a rule has to know the world, it asks the caller. The WebAssembly module imports `takes(cell)` and
`solid(place)`; `rust/src/ship/` takes them as closures, which a Rust mod gives it directly.

What is left in Java is the side a port writes again:

| Java | What the Rust side needs for it |
| --- | --- |
| `Shipyard`: assembly, disassembly, wreck | Reading, moving and placing blocks with their data. |
| `Shipyard`: passengers, windows, use of blocks | Players, entities and container menus. |
| `Shipyard`: sleeping and waking, tickets | Chunk loading and the saved records of the game. |
| `Shipyard`: explosions, sounds, shots; `Guns`, `Cargo` | World effects and items. |
| `EnergyInterface*`, `Upgrades`, `ModuleData` | Block entities, block states and data packs. |
| `client/` | Drawing, keys and screens. |

The share of power a card of efficiency leaves (`Upgrades`) and the standing thrust of an engine (`ShipWorld.fit`) are
still Java: the windows of the blocks show the same numbers. Move them together with module data.
