# Astra Navis

A Minecraft mod about player-built flying ships that can also travel through space and between planets. It takes the
idea from Valkyrien Skies and similar mods, with its own code, assets and mechanics. It is part of the Universium
monorepo, beside [Astra Porta](../astra-porta/README.md), and does not depend on it.

**Status:** early. On NeoForge, Fabric and Forge a ship can be built, put together, flown and set
down again; [Astra Mundis](../astra-mundis/README.md) takes ships to space; cannons and shields work in a simple form. Ships of a quarter of a million blocks fly (tried on NeoForge
26.3, see [large ships](docs/LARGE-SHIPS.md)). See [ships](docs/SHIPS.md) for what is missing. On Horizon only the
physics is there. On a dedicated server only NeoForge 26.3 has been tried, with two players (see
[testing](docs/TESTING.md)).

Needs [Astra Fabrica](../astra-fabrica/README.md), the mod of the same family with the blocks that work without ships:
energy interface, creative energy source, oxygen generator, containment shield, and the rules of air and cold.

## Flying a ship

1. Build from any blocks and join them with the Assembly Drill of Astra Fabrica: use it on two opposite corners around the ship. Only
   joined blocks that hang together with the helm are the ship, up to 300,000. The front of the ship is where you look
   when you place the helm. A ship needs power and engines: an energy interface fed by generators of other mods, or the
   creative energy source.
2. Use the helm to put the ship together, then use the ship where the helm is to sit down at it.
3. Forward and back drive the engines, left and right turn, jump climbs, sprint descends. Sneak gets you up. R fires the cannons of the active weapon group, B passes to
   the next group and J sets them, K is the autopilot. U calls a ship of yours while you
   hold its compass. All can be rebound. In third person the camera shows the
   whole ship.
4. Sneak and use the helm to set the ship down as blocks, turned to the nearest quarter.

Off the helm you can stand and walk on the ship while it flies.

In the game, [GuideME](https://modrinth.com/mod/guideme) (NeoForge, optional) shows a player guide in English and Czech:
craft it from a book and oak planks. Its pages are in `common/src/main/resources/assets/astranavis/guides/`; change them
with what players see change.

## Platforms

| Platform | Folder |
| --- | --- |
| Minecraft 26.3 and 26.4.1, NeoForge | `neoforge/` |
| Minecraft 26.3 and 26.4.1, Fabric | `fabric/` |
| Minecraft 26.3 and 26.4.1, Forge | `forge/` |
| Horizon (Rust) | `rust/` |

`rust/src/ship/` holds the physics and module rules for every platform: the Horizon mod compiles it, and `wasm/`
builds the same files into WebAssembly that `core/` calls from Java. `common/` is for the Minecraft code every mod
loader shares. The mod id is `astranavis` everywhere.

## Build

Run from the repository root with JDK 25 available; add `-PminecraftVersion=26.4.1` for the other version. Build Astra
Fabrica for the same loader and version first, the same way: Navis takes its jar. On Forge run `build` and tests of
Fabrica apart, as a test run puts its output in another folder.

```powershell
.\gradlew.bat -p modules/astra-navis :core:test :neoforge:build
modules\astra-navis\fabric\gradlew.bat -p modules/astra-navis/fabric build
modules\astra-navis\forge\gradlew.bat -p modules/astra-navis/forge build
```

The Fabric build needs Gradle itself to run on Java 25: point `JAVA_HOME` at a JDK 25 before it. NeoForge and Forge
need JDK 25 only as a toolchain.

Building needs Cargo and its WebAssembly target (`rustup target add wasm32-unknown-unknown`). The physics is built
from `wasm/` and translated into Java classes with Chicory, so one jar runs on every system. So far it has only been
tried on Windows on x86-64. A tick of a flying ship costs a few milliseconds that way, far more than as a native
library.

Each jar is in `<loader>/build/mc<version>/libs/`, one for each loader and version: a successful build deletes the ones
before it ([single-build.gradle](../../gradle/single-build.gradle)). What cargo builds for Java is in `build/cargo/`,
and the worlds of development and test runs are in `run/<loader>/`. Nothing of the mod goes to `.local-artifacts/`.
`cargo test --manifest-path modules/astra-navis/wasm/Cargo.toml --target-dir modules/astra-navis/build/cargo` runs the
tests of the rules. Where an API differs between the versions, put the file under
`src/minecraft/<version>/` beside `src/main/`; only the selected folder is compiled.

## Horizon (Rust)

`rust/horizon-mod.toml` pins the exact game build the mod is built against:

| Minecraft | `horizon` | `mixins` |
| --- | --- | --- |
| 26.4.1 (pinned) | `fe2aeab55844548807f4d4569ef6d4eae54906b1` | `4b21053b491513f3991272cca1898e39889de06c` |
| 26.3 | `c666da0ce8ba97d5542e9d321d40f9df10455e29` | `4b21053b491513f3991272cca1898e39889de06c` |

For another build change `game`, `horizon` and `mixins` together. The tool is shared by the mods of the repository;
install it from the same commit, once, into cargo's own folder. One install serves one Horizon commit, so the mods
that share it have to keep the same pin.

```powershell
cargo install --locked --git https://github.com/horizon-rust/horizon --rev <horizon> cargo-horizon-mod
```

Then in `modules/astra-navis/rust/`:

```powershell
cargo horizon-mod check   # fetches and verifies the SDK into .horizon/sdk/
cargo horizon-mod build
cargo test
```

## Documents

| Document | What it holds |
| --- | --- |
| [Specification](docs/SPECIFICATION.md) | What the mod has to do. |
| [Architecture](docs/ARCHITECTURE.md) | How the code is laid out. |
| [Ships](docs/SHIPS.md) | Ship physics and modules. |
| [Large ships](docs/LARGE-SHIPS.md) | Measurements and limits of ships of a quarter million blocks. |
| [Roadmap](docs/ROADMAP.md) | Stages of work. |
| [Testing](docs/TESTING.md) | What is checked and how. |
| [Decisions and open questions](docs/DECISIONS.md) | What was decided and what is still open. |
| [Prior work](docs/PRIOR-WORK.md) | Existing ship mods and physics engines, and their licences. |

The project uses the [MIT license](LICENSE).
