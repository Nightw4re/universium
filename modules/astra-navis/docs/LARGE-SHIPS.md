# Large ships

The owner's examples of what has to fly, two WorldEdit schematics (Minecraft 1.21.1, vanilla blocks only, not part of
this repository). Both assemble, fly with a pilot at a helm near the bow, turn, climb, are there again after leaving
and opening the world, and set down. Measured on 2026-12-25, NeoForge 26.3, single player, vsync off, render
distance 16:

| | Flying city | Space ship |
| --- | --- | --- |
| Size x, y, z | 161 x 139 x 161 | 167 x 65 x 210 |
| Blocks in the ship | 250,884 | 158,074 |
| Assemble (the server stands still meanwhile) | 3.1 s | 2.3 s |
| Client has the ship after | about 6 s | about 5 s |
| Frames per second with the whole ship in view | 27 to 35 | 68 |
| Frames per second at the helm | 84 to 460, by how much of the ship is in view | 310 to 680 |
| The same build as ordinary blocks | about 800 | about 900 |
| Server tick in flight | 1 to 3 ms | 1 to 5 ms |
| Back after opening the world | 13 s | 13 s |
| Set down | 1.6 s | 1.5 s |

## What a ship of this size takes

| Module | Flying city | Space ship |
| --- | --- | --- |
| Helm | 1 | 1 |
| Heavy lift | 99 | 63 |
| Heavy engine | 6 | 3 |
| Heavy gyroscope | 4 | 4 |

These counts are from before engines took over from lift blocks and energy interfaces over from reactors. The test now puts its engines in place of blocks
over the whole hull, since they have to be on every side of the centre of mass. The flying city was measured again
that way, with 99 upright and 6 other heavy engines: server tick 1 to 3 ms, back after opening the world in 13 s.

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
- A ship that climbed may stick out past the top of the world and then cannot be set down until it is lower.
- A ship set down touching the ground is taken to stand on it the next time: its own soil, plants and water then
  stay behind.
- At most 300,000 blocks, 255 above and below the helm.
- The faces are sent to the graphics card anew every frame, which is what a frame of a big ship costs. Keeping them
  on the card is the next step.
