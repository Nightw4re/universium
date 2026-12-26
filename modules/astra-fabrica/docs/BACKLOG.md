# Open points of Astra Fabrica

Handed over on 2026-12-26, when the module was split off Astra Navis (commit 93ef558 on `feat/astra-navis`).

## State

- Blocks: energy interface, creative energy source, oxygen generator, containment shield; air and cold rules.
- Build, the JUnit tests and 5 game tests pass for NeoForge, Fabric and Forge on 26.3 and 26.4.1.
- A NeoForge 26.3 client ran once with both mods. It found the missing `hull` texture, added since with a test; no
  client has run after that fix.
- Installed for play: the NeoForge 26.3 jar, beside Astra Navis.

## Not verified

1. Forge has no id aliases: old `astranavis:` ids are remapped on load (`AstraFabricaForge`). Never tried on a saved
   world, and the game test of old ids does nothing on Forge.
2. Old worlds: only a creative source in a ship was checked (NeoForge 26.3). Not an energy interface with stored
   energy, not a container holding the old items, not flying a converted ship.
3. Taking `config/astranavis.json` over into `config/astrafabrica.json` has no test.
4. The energy ports of the loaders are tested only from Astra Navis (`an_energy_interface_feeds_a_flying_ship`).
   Fabrica has no test of its own that pushes energy as a cable does, and no client test.
5. Nobody has looked at the blocks and the guide pages in the game. Real Mekanism was never tried: no official 26.x
   build was found.

## Missing or wrong

1. Astra Mundis space protects nobody by these blocks: Mundis has its own suffocation (`Survival`, space suit or
   aboard a ship) and does not ask Fabrica; Fabrica does not know Mundis space as airless. The guide page `air.md`
   (both languages) says Mundis space has no air and is freezing: true in the game, but it reads as if a generator
   helps there. Decide with the owner which mod rules air in space; it needs a change in Astra Mundis too.
2. No crafting recipes (the guide book has one, on NeoForge only).
3. "Creative Energy Source" is also the name of Astra Porta's block; with both installed there are two.
4. An energy interface shows nowhere how much it holds.
5. The numbers live in `data/astrafabrica/ship_module/`, a format of Astra Navis (`ModuleData` there reads it too);
   `Holders` parses the three kinds Fabrica needs.
6. Sealed rooms are found twice: `core/Rooms.java` here, `rust/src/ship/fill.rs` in Navis for ships. They must agree.
7. Every working generator searches its room again every two seconds; the cost with many was never measured.
8. The root `README.md` does not list the module (it held someone else's uncommitted changes).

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
