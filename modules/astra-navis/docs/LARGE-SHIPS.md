# Large ships

The owner's examples of what has to fly, two WorldEdit schematics (Minecraft 1.21.1, vanilla blocks only, not part of
this repository). Both assemble, fly, hold their height and set down again. Measured on 2026-12-25, NeoForge 26.3,
single player, with vsync on:

| | Flying city | Space ship |
| --- | --- | --- |
| Size x, y, z | 161 x 139 x 161 | 167 x 65 x 210 |
| Blocks in the ship | 250,884 | 158,074 |
| Assemble | 3.1 s | 8.8 s, before the block map fix below |
| Client has the ship after | about 6 s | not measured after the fix |
| Frames per second, at rest and in flight | 26 to 28 | 30 |
| Server tick in flight | 2 ms | 1 ms |
| Set down | 1.0 s | 1.3 s |

The frame rates were taken with vsync on, so they say little about the real cost of a frame.

## What a ship of this size takes

| Module | Flying city | Space ship |
| --- | --- | --- |
| Helm | 1 | 1 |
| Heavy lift | 99 | 63 |
| Heavy reactor | 9 | 6 |
| Heavy engine | 6 | 3 |
| Heavy gyroscope | 4 | 4 |

The test puts them inside the ship in place of blocks next to the helm. Lifts act at the centre of mass, so where
they sit does not matter; an engine off the middle turns the ship.

## Run it

```powershell
.\gradlew.bat -p modules/astra-navis :neoforge:runClientSmoke "-Pschematic=C:\path\to\ship.schem"
```

## How it is done

- What floats free is taken whole; blocks hang together over faces and edges.
- Blocks go to the client in pieces of 32,768. The client finds the open faces once and each frame draws those in
  view and turned towards the camera.
- The map of a ship's blocks is a `HashMap`: the immutable maps of the JDK collide badly on positions of a grid and
  made assembling the city take 66 s.
- A sleeping ship's box is saved, so that it is read back only when its surroundings are loaded. While a pilot sits,
  the chunks under the ship and 32 blocks beyond are held loaded.

## Limits

- 18 loose blocks of the space ship touch nothing and stay behind.
- Water is carried but has no block model, so it is not drawn.
- A ship set down touching the ground is taken to stand on it the next time: its own soil, plants and water then
  stay behind.
- At most 300,000 blocks, 255 above and below the helm.
- The faces are sent to the graphics card anew every frame.
