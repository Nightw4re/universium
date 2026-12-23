# Astra Porta

A Minecraft mod for Java Edition (NeoForge) and for [Horizon](https://github.com/horizon-rust/horizon), the Rust
rewrite of the game. It adds nothing to the game yet: this is the skeleton every target builds and loads from.

| Folder | What it is |
| --- | --- |
| `common/` | Java shared by every mod loader: vanilla Minecraft only, no loader imports. |
| `neoforge/` | The NeoForge mod: its entry point and whatever only NeoForge can do. |
| `rust/` | The Horizon mod, a Cargo project of its own on `horizon-mod-api`. |

The mod id is `astra_porta` everywhere. Worlds save it, so it must not change once something is released.
Java and Rust share no code; rules and data that both need are written in each.

## Java

Run from the repository root with JDK 25 available. It is a Gradle build of its own, like Additum's.

```powershell
.\gradlew.bat -p modules/astra-porta build
.\gradlew.bat -p modules/astra-porta '-PminecraftVersion=26.3' build
```

| Minecraft | NeoForge | Jar |
| --- | --- | --- |
| 26.4.1 (default) | 26.4.1.5-beta | `neoforge/build/mc26.4.1/libs/` |
| 26.3 | 26.3.0.119 | `neoforge/build/mc26.3/libs/` |

`26.4` here means 26.4.1, its current patch release; NeoForge for it is still in beta. The versions are listed in
`build.gradle`. Where an API differs between them, put the file under `src/minecraft/<version>/` beside `src/main/`;
only the selected folder is compiled.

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
cargo horizon-mod build   # target/horizon-mod/astra_porta.hmod
```

`rust/` has no `rust-toolchain.toml` on purpose: the pinned SDK chooses the toolchain.
