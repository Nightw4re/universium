# Astra Navis

A Minecraft mod about player-built flying ships that can also travel through space and between planets. It takes the
idea from Valkyrien Skies and similar mods, with its own code, assets and mechanics. It is part of the Universium
monorepo, beside [Astra Porta](../astra-porta/README.md), and does not depend on it.

**Status:** repository skeleton; there is no gameplay yet. The Java entry points are empty. The Horizon mod holds a first
physics prototype with Rapier, which builds and passes its tests but has not been run in a server or a game.

## Platforms

| Platform | Folder |
| --- | --- |
| Minecraft 26.3 and 26.4.1, NeoForge | `neoforge/` |
| Minecraft 26.3 and 26.4.1, Fabric | `fabric/` |
| Minecraft 26.3 and 26.4.1, Forge | `forge/` |
| Horizon (Rust) | `rust/` |

`core/` is for the rules in plain Java, `common/` for the Minecraft code every mod loader shares. The mod id is
`astranavis` everywhere. Java and Rust share no code.

## Build

Run from the repository root with JDK 25 available; add `-PminecraftVersion=26.4.1` for the other version.

```powershell
.\gradlew.bat -p modules/astra-navis build
modules\astra-navis\fabric\gradlew.bat -p modules/astra-navis/fabric build
modules\astra-navis\forge\gradlew.bat -p modules/astra-navis/forge build
```

The Fabric build needs Gradle itself to run on Java 25: point `JAVA_HOME` at a JDK 25 before it. NeoForge and Forge
need JDK 25 only as a toolchain.

Each jar is in `<loader>/build/mc<version>/libs/`. Where an API differs between the versions, put the file under
`src/minecraft/<version>/` beside `src/main/`; only the selected folder is compiled.

## Horizon (Rust)

`rust/horizon-mod.toml` pins the exact game build the mod is built against:

| Minecraft | `horizon` | `mixins` |
| --- | --- | --- |
| 26.4.1 (pinned) | `fe2aeab55844548807f4d4569ef6d4eae54906b1` | `4b21053b491513f3991272cca1898e39889de06c` |
| 26.3 | `c666da0ce8ba97d5542e9d321d40f9df10455e29` | `4b21053b491513f3991272cca1898e39889de06c` |

For another build change `game`, `horizon` and `mixins` together. The tool is shared by the mods of the repository;
install it from the same commit, once, from the repository root. One install serves one Horizon commit, so the mods
that share it have to keep the same pin.

```powershell
cargo install --locked --git https://github.com/horizon-rust/horizon --rev <horizon> --root .local-artifacts/tools/horizon cargo-horizon-mod
```

Then in `modules/astra-navis/rust/`:

```powershell
$tool = "$(git rev-parse --show-toplevel)/.local-artifacts/tools/horizon/bin/cargo-horizon-mod.exe"
& $tool horizon-mod check   # fetches and verifies the SDK into .horizon/sdk/
& $tool horizon-mod build
cargo test
```

## Documents

| Document | What it holds |
| --- | --- |
| [Specification](docs/SPECIFICATION.md) | What the mod has to do. |
| [Architecture](docs/ARCHITECTURE.md) | How the code is laid out. |
| [Roadmap](docs/ROADMAP.md) | Stages of work. |
| [Testing](docs/TESTING.md) | What is checked and how. |
| [Decisions and open questions](docs/DECISIONS.md) | What was decided and what is still open. |
| [Prior work](docs/PRIOR-WORK.md) | Existing ship mods and physics engines, and their licences. |

The project uses the [MIT license](LICENSE).
