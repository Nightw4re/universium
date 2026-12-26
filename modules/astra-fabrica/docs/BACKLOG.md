# Open points of Astra Fabrica

Handed over on 2026-12-26, when the module was split off Astra Navis (commit 93ef558 on `feat/astra-navis`).

## State

- Blocks: energy interface, creative energy source, oxygen generator, containment shield; air and cold rules. All but
  the creative source can be crafted. An empty hand on an energy interface shows what it holds.
- Build, the JUnit tests and 7 game tests pass for NeoForge, Fabric and Forge on 26.3 and 26.4.1. The game tests push
  energy as a cable does, take `config/astranavis.json` over and read old ids from saved data (not on Forge).
- A NeoForge 26.3 client ran once with both mods, before the `hull` fix and the new textures.
- Installed for play: an older NeoForge 26.3 jar, beside Astra Navis.

## Not verified

1. Forge has no id aliases: old `astranavis:` ids are remapped on load (`AstraFabricaForge`). Never tried on a saved
   world, and the game test of old ids does nothing on Forge.
2. Old worlds: only a creative source in a ship was checked in a real save (NeoForge 26.3). A stack, a placed block and
   the stored energy are read back from data in a game test; a real container and flying a converted ship are not.
3. Nobody has looked at the blocks, the textures, the energy readout and the guide pages in the game. Real Mekanism was
   never tried: no official 26.x build was found.

## Open, for the owner to decide

1. Astra Mundis space protects nobody by these blocks: Mundis has its own suffocation (`Survival`, space suit or
   aboard a ship) and does not ask Fabrica; Fabrica does not know Mundis space as airless. The guide page `air.md`
   says so now. Changing it needs a change in Astra Mundis too.
2. "Creative Energy Source" is also the name of Astra Porta's block; with both installed there are two. A new name
   (such as "Creative Power Core") also changes a guide page of Astra Navis.
3. The crafting costs are a first proposal (`data/astrafabrica/recipe/`).
4. The textures of the Astra Navis blocks are still plain shapes, and its `hull` no longer matches this one.

## Missing

1. The root `README.md` does not list the module (it held someone else's uncommitted changes).

## Known limits

- The numbers live in `data/astrafabrica/ship_module/`, a format of Astra Navis (`ModuleData` there reads it too);
  `Holders` parses the three kinds Fabrica needs.
- Sealed rooms are found twice: `core/Rooms.java` here, `rust/src/ship/fill.rs` in Navis for ships. They must agree;
  on 2026-12-26 the walk was the same in both.
- Every working generator searches its room again every two seconds. Measured on 2026-12-26 (NeoForge 26.3, one
  desktop PC): about 0.12 ms for a sealed room of 440 blocks and 0.36 ms for a leaking one. No need to change it now;
  but holders placed together look in the same tick, so 100 leaking ones would take about 36 ms of that tick.

## Shared with Astra Navis: change only together

- Ids of the four blocks and their items, and `Content.FROM_NAVIS`.
- `Breathing.of`, `Breathing.supply`, `AirSupply`; `EnergyInterfaceBlockEntity` (`stored`, `store`, `insert`,
  `PER_SHIP_UNIT`, `CAPACITY`); the class `AirBlock`; the block state property `facing`; `Content.energyInterface`.
- The kinds `oxygen`, `containment` and `power` in `ship_module` files.
- Navis builds against the jar in `<loader>/build/mc<version>/libs/`: build Fabrica first. On Forge run `build` and
  `runGameTestServer` apart.

## Working here

- The branch is `feat/astra-navis`, shared with Astra Navis; the primary checkout stays on `main`, where the module
  shows as untracked. Commit only `modules/astra-fabrica` through a temporary index (`GIT_INDEX_FILE`, `read-tree`,
  `add`, `commit-tree`, `update-ref`), and push without forcing.
- After moving or deleting resources, delete the module's `build/` directories: Gradle leaves stale copies there.
- Do not stop the user's game, and replace jars in the instance only while it is not running.
