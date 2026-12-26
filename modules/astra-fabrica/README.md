# Astra Fabrica

Utility blocks of the Astra family that work without any other mod of it: energy interface, creative energy source,
oxygen generator, containment shield, and the rules of air and cold. Also the Assembly Drill, which picks blocks, and
the motion controller, the first part of [moving parts](docs/MOVING-PARTS.md): a group of picked blocks shifts into
free space on a redstone signal, without animation yet. Minecraft 26.3 and 26.4.1; NeoForge, Fabric and
Forge. [Astra Navis](../astra-navis/README.md) needs this mod.

## Build and test

From the repository root, with JDK 25:

```bash
./gradlew -p modules/astra-fabrica -PminecraftVersion=26.3 :core:test :neoforge:build :neoforge:runGameTestServer
modules/astra-fabrica/fabric/gradlew -p modules/astra-fabrica/fabric -PminecraftVersion=26.3 build runGameTestServer
modules/astra-fabrica/forge/gradlew -p modules/astra-fabrica/forge -PminecraftVersion=26.3 build runGameTestServer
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
