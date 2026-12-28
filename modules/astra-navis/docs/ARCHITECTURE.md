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
