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

Java mods do not run on [Horizon](https://github.com/horizon-rust/horizon), so `rust/` is a mod of its own. It shares no code with the Java mod, only behaviour: `core/` and `rust/src/rules/` are the same rules written twice, with the same inputs, and both have to answer [`scenarios/rules.txt`](scenarios/rules.txt) alike. Change a rule on both sides and add its case there.

The first slice, built for Minecraft 26.3 (`c666da0`, the pin in `rust/horizon-mod.toml`): the energy shield, the creative energy source, and the machine casing, control chip, power cell and field lens with their recipes. The shield stops shots coming in from outside, with a charge, a cooldown and overlap as on Java; right-clicking it steps the radius from 3 to 12 and shows its charge. It was tried on a local server with a scripted player. No game client has drawn it.

Missing on Horizon: the shield's window, cards, shapes, blasts, spells, holding back mobs and players, and a settings file for its numbers; a shield works only within 48 blocks of a player. Moving builds, turrets, oxygen, the drill and camouflage are not ported.

```powershell
python rust/tools/assets.py   # copies models, textures, recipes and names from common/; rerun after they change
cd rust
cargo horizon-mod check       # the tool installed from the pinned Horizon commit; fetches its SDK into .horizon/sdk/
cargo test
& "$env:LOCALAPPDATA\Programs\Horizon Launcher\horizon-launcher.exe" native-build . --instance testmods --trust-native-code
```

## What other mods use

- `Breathing.holdsAir(level, point)`: whether held air is there; Astra Mundis asks it in space.
- `Breathing.supply(AirSupply)`: air that another mod holds, such as that of a flying ship.
- `core/Rooms.sealed`: the closed in air around a generator; Astra Navis uses it aboard ships.
- `data/<mod>/ship_module/<block>.json` with the kind `oxygen`, `containment` or `power`: what a block does for air.
- `data/<mod>/airless/<name>.json` with `{"dimensions": [...]}`: dimensions without air.
- `Drill.joining`: what the drill does with a box; Astra Navis joins it into a ship.
- `config/astrafabrica.json`: air and cold of dimensions and biomes; taken over from `config/astranavis.json` once.

Blocks that used to be of Astra Navis keep working under their old ids.
