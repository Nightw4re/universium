# Astra Porta

A standalone technology mod for Minecraft: configurable interdimensional gates, energy-hungry wormholes, exploration,
automation and security. It is inspired by the idea of star gates, with its own code, assets and mechanics, and does
not depend on Stargate Journey. It is made primarily for the Universum modpack and has to work in any other pack.

**Status:** specification and skeleton. The mod loads and adds nothing to the game yet.

| Document | What it holds |
| --- | --- |
| [Specification](docs/SPECIFICATION.md) | How the mod has to behave. |
| [Architecture](docs/ARCHITECTURE.md) | How the code is laid out, and what is proposed for it. |
| [Roadmap](docs/ROADMAP.md) | Stages of work, ticked off as they are done. |
| [Testing](docs/TESTING.md) | What has to be tested, and the strategy. |
| [Decisions and open questions](docs/DECISIONS.md) | What was decided, what was verified, what is still open. |

## Platforms

| Platform | Folder | State |
| --- | --- | --- |
| Minecraft 26.3, NeoForge (primary) | `neoforge/` | skeleton |
| Minecraft 26.4.1, NeoForge (secondary) | `neoforge/` | skeleton; NeoForge for it is in beta |
| Horizon (Rust, later) | `rust/` | skeleton |
| Sunrise (Rust, later) | - | not identified yet |

`common/` holds the Java code every mod loader shares. The mod id is `astraporta` everywhere; worlds save it, so it
must not change once something is released. Java and Rust share no code, only behaviour, data formats and test cases.
The project uses the [MIT license](LICENSE).

## Java

Run from the repository root with JDK 25 available. It is a Gradle build of its own, like Additum's.

```powershell
.\gradlew.bat -p modules/astra-porta build
.\gradlew.bat -p modules/astra-porta '-PminecraftVersion=26.4.1' build
```

| Minecraft | NeoForge | Jar |
| --- | --- | --- |
| 26.3 (default) | 26.3.0.119 | `neoforge/build/mc26.3/libs/` |
| 26.4.1 | 26.4.1.5-beta | `neoforge/build/mc26.4.1/libs/` |

The versions are listed in `build.gradle`. Where an API differs between them, put the file under
`src/minecraft/<version>/` beside `src/main/`; only the selected folder is compiled.

### Adding a mod loader

Fabric or Forge gets a folder beside `neoforge/`, included in `settings.gradle`. It compiles the sources of `common/`
with its own build plugin, as `neoforge/build.gradle` does, and calls `AstraPorta.init` with its own `Platform`. What
`common/` needs from a loader is added to `Platform`.

## Horizon (Rust)

A Horizon mod is built against one exact build of the game. `rust/horizon-mod.toml` pins it:

| Minecraft | `horizon` | `mixins` |
| --- | --- | --- |
| 26.4.1 (pinned) | `fe2aeab55844548807f4d4569ef6d4eae54906b1` | `4b21053b491513f3991272cca1898e39889de06c` |
| 26.3 | `c666da0ce8ba97d5542e9d321d40f9df10455e29` | `4b21053b491513f3991272cca1898e39889de06c` |

For another build change `game`, `horizon` and `mixins` together. Install the tool from the same commit, once:

```powershell
cargo install --locked --git https://github.com/horizon-rust/horizon --rev <horizon> cargo-horizon-mod
```

Then in `rust/`:

```powershell
cargo horizon-mod check   # fetches and verifies the signed SDK into .horizon/sdk/
cargo test
cargo horizon-mod build   # target/horizon-mod/astraporta.hmod
```

`rust/` has no `rust-toolchain.toml` on purpose: the pinned SDK chooses the toolchain.
