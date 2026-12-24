# Architecture

The layout follows Astra Porta.

| Folder | Holds |
| --- | --- |
| `core/` | Rules in plain Java without Minecraft, with unit tests. |
| `common/` | The mod against vanilla Minecraft. Entry `AstraNavis.init()`. |
| `neoforge/` | What NeoForge needs; compiles `core/` and `common/` into its jar. |
| `fabric/` | The same for Fabric; a Gradle build of its own. |
| `forge/` | The same for Forge; a Gradle build of its own. |
| `rust/` | The Horizon mod, pinned to one game build. |

`scenarios/` will be added with the first rules: cases that both the Java and the Rust tests read.

The design of moving ships is open, see [Decisions](DECISIONS.md).
