# Large ships

The owner's examples of what has to fly, two WorldEdit schematics (Minecraft 1.21.1, vanilla blocks only, not part of
this repository), measured on 2026-12-25:

| | Flying city | Space ship |
| --- | --- | --- |
| Size x, y, z | 161 x 139 x 161 | 167 x 65 x 210 |
| Blocks | 250,883 | 158,091 |
| Parts that touch by a face | 390, the largest 229,949 | 174, the largest 151,215 |
| Physics: build the body, once | 163 ms | 109 ms |
| Physics: one tick in the air | 18 µs | 14 µs |
| Physics: save | 13 ms, 5.0 MB | 10 ms, 3.2 MB |

Physics times are of a release build of the Rust code alone, without the game, without ground to collide with.

## What stands in the way

| Today | Needed |
| --- | --- |
| At most 4096 blocks. | About 500,000, configurable. |
| The ship is what touches the helm. | A chosen box: everything in it is the ship, loose parts included. |
| Soil, sand, stone and water stay behind. | Inside a chosen box they belong to the ship. |
| Blocks move in one tick. | Moved over many ticks, all or nothing, the ship locked meanwhile. |
| The ground is read for the whole box around a ship every tick: 3.6 million blocks for the city. | Only near the hull, and kept between ticks. |
| A client gets all blocks in one packet and draws each block by itself. | Sent in pieces, baked into meshes by section, only the faces that show. |
| The whole ship is saved every second. | Blocks saved when they change, the pose by itself. |

Each row is work of its own. The physics already holds such a ship; none of the game side has been tried with more
than a few dozen blocks.
