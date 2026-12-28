# Astra Fabrica

Utility blocks of the Astra family that work without any other mod of it: energy interface, creative energy source,
oxygen generator, containment shield, and the rules of air and cold. Also the Assembly Drill, which picks blocks, and
the motion controller, the first part of [moving parts](docs/MOVING-PARTS.md): a group of picked blocks shifts into
free space on a redstone signal. Minecraft 26.3 and 26.4.1; NeoForge, Fabric and
Forge. [Astra Navis](../astra-navis/README.md) needs this mod.

## Build and test

From the repository root, with JDK 25:

```bash
./gradlew -p modules/astra-fabrica -PminecraftVersion=26.3 :core:test :neoforge:build :neoforge:runGameTestServer
modules/astra-fabrica/fabric/gradlew -p modules/astra-fabrica/fabric -PminecraftVersion=26.3 build runGameTestServer
modules/astra-fabrica/forge/gradlew -p modules/astra-fabrica/forge -PminecraftVersion=26.3 build runGameTestServer
```

## Horizon (Rust)

Java mods do not run on [Horizon](https://github.com/horizon-rust/horizon), so `rust/` is a mod of its own. The rules in `rust/src/rules/` are written once: the Horizon mod compiles them, and `native/` builds the same files into a library that `core/` calls from Java (charge, what a shield spends and where a shot meets it; the other rules are still in both languages). [`scenarios/rules.txt`](scenarios/rules.txt) holds what both have to answer.

Building the Java mod needs Cargo. With the cross-compiling tools below a jar carries the library for Windows on x86-64 and for Linux and macOS on x86-64 and ARM; without them only for the system it is built on, so build a release with `-PrequireAllPlatforms`. The Linux and macOS libraries have not been run on those systems, and Windows on ARM has none.

```powershell
$root = git rev-parse --show-toplevel
python -m venv "$root/.local-artifacts/tools/zig"
& "$root/.local-artifacts/tools/zig/Scripts/python.exe" -m pip install ziglang==0.17.1
cargo install --locked --root "$root/.local-artifacts/tools/zigbuild" cargo-zigbuild
rustup target add x86_64-unknown-linux-gnu aarch64-unknown-linux-gnu x86_64-apple-darwin aarch64-apple-darwin
```

| Minecraft | `horizon` to check against | Tool | Instance it was built into |
| --- | --- | --- | --- |
| 26.3 (the pin in `rust/horizon-mod.toml`) | `c666da0ce8ba97d5542e9d321d40f9df10455e29` | `.local-artifacts/tools/horizon-c666da0` | `testmods` |
| 26.4.1 | `fe2aeab55844548807f4d4569ef6d4eae54906b1` | `.local-artifacts/tools/horizon` (shared with Astra Porta) | `testmods26-4-1` (the launcher built it for the newer `0ee5716`) |

The first slice: the energy shield, the creative energy source, and the machine casing, control chip, power cell and field lens with their recipes. The shield stops shots coming in from outside, with a charge, a cooldown and overlap as on Java; right-clicking it steps the radius from 3 to 12 and shows its charge. On both versions it was tried on a local server with a scripted player, powered by the creative source (right-clicking was tried on 26.3 only); filling it with stored FE has not been tried. No game client has drawn it.

Missing on Horizon: the shield's window, cards, shapes, blasts, spells, holding back mobs and players, and a settings file for its numbers; a shield works only within 48 blocks of a player. Its numbers (2000 charge, 5 a tick, 10 s down, 1 FE a block) are written in `Climate.java` and `shield.rs` alike and no scenario checks them. Nothing is built for Sunrise, a fork of Horizon with its own mod format. Moving builds, turrets, oxygen, the drill and camouflage are not ported.

```powershell
python rust/tools/assets.py   # copies models, textures, recipes and names from common/; rerun after they change
cd rust
$root = git rev-parse --show-toplevel
& "$root/.local-artifacts/tools/horizon-c666da0/bin/cargo-horizon-mod.exe" horizon-mod check   # fetches the SDK into .horizon/sdk/
cargo test
$launcher = "$env:LOCALAPPDATA\Programs\Horizon Launcher\horizon-launcher.exe"   # a window program: wait for it
Start-Process $launcher -ArgumentList native-build, ".", --instance, testmods, --trust-native-code -NoNewWindow -Wait
```

For 26.4.1, copy `rust/` (without `target/` and `.horizon/`) and `scenarios/` side by side elsewhere, set `game = "26.4.1"` and the other `horizon` in the copy's `horizon-mod.toml`, then run the same steps there with the other tool and instance. No source change was needed.

## What other mods use

- `Breathing.holdsAir(level, point)`: whether held air is there; Astra Mundis asks it in space.
- `Breathing.supply(AirSupply)`: air that another mod holds, such as that of a flying ship.
- `core/Rooms.sealed`: the closed in air around a generator; Astra Navis uses it aboard ships.
- `data/<mod>/ship_module/<block>.json` with the kind `oxygen`, `containment` or `power`: what a block does for air.
- `data/<mod>/airless/<name>.json` with `{"dimensions": [...]}`: dimensions without air.
- `Drill.joining`: what the drill does with a box; Astra Navis joins it into a ship.
- `config/astrafabrica.json`: air and cold of dimensions and biomes; taken over from `config/astranavis.json` once.

Blocks that used to be of Astra Navis keep working under their old ids.
