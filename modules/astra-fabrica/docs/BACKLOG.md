# Open points of Astra Fabrica

Handed over on 2026-12-26, when the module was split off Astra Navis (commit 93ef558 on `feat/astra-navis`).

## Version 1.1.0-alpha.1: in progress

The whole assignment 0.2, on branch `feat/astra-fabrica-1.1`, one commit a milestone, each tested on all six targets.

- [x] 1. Machine base and the Alloy Press: a batch keeps what it took and what it makes, outputs are reserved at the
  start, energy from a cable, an Energy Interface or a source beside the machine. Recipe type `astrafabrica:pressing`:
  `items` (`item`, `count`), `results`, `power` (FE a tick), `time` (ticks). The parts p08-p12 and p15 are pressed.
- [x] F1. The sources s01, s03, s04, s06-s13, s15, s16, s22, s23 beside the two metals: blocks, items, textures and
  where they grow (`Source`, biome tags `has_<key>`; an empty tag stops one). Resin bulbs and transmitter wrecks are
  picked by hand and give again after twenty minutes. p09, p10, p15, p17 and p28 use them in place of vanilla things;
  f03 still stands as a honey bottle until the fluids. A broken machine gives back what its batch took.
  Not seen in a game: how often each grows is checked only as far as the placement finding ground.
- [x] 2. Fluids f01-f05 (brine, cryogel, dielectric resin, thermal flux, resonant fluid) with buckets, the Fluid
  Processor b08, the Fluid Reservoir b36 and p19. They do not stand in the world. Tanks count mB; Fabric moves whole mB
  only. Recipe type `astrafabrica:processing`; both types also take `fluids` (`fluid`: id or `#tag`, `amount`) and
  `fluid_result` (`fluid`, `amount`). A bucket by hand fills an input or takes out; a mined machine loses its fluids,
  the reservoir keeps them. Not checked: the pipes of another mod, and how fluids look in a tank of another mod.
- [x] 3. Molecular Fabricator b10 (9 inputs, 2 tanks, 4 outputs, 8 cards, 8 MFE) and technology cards A-T (one item,
  the key in `astrafabrica:technology`; unknown keys stay). Recipe type `astrafabrica:fabricating`, optional `card`.
  Cards sit apart from the rest, out of reach of pipes; asked only when a batch starts. The new parts p14, p18, p20,
  p21, p27, p29, p32, p33, p39, p40, p43, p45, p47, p50-p54, p56, p59 are made from the table of the assignment.
  Item ports on Forge added for the machines, the dynamo and the ammunition store (1.0.0 had none for the last two).
  Cards cannot be got in survival until steps 4 and 5.
- [x] 4. Data Scanner b07: a template that stays and a blank card. A card gives a copy (125 FE, 40 ticks); a spyglass
  gives card D (60 FE, 100 ticks), and other documents and blocks are recipes `astrafabrica:scanning` in data
  (`keep` marks the template). Fabrica ships no scannable blocks yet.
- [x] 5. Research Laboratory b11. A field is data (`astrafabrica:research`: `samples`, optional `fluid`, `cards` with
  `weight`, `chance`, `power`, `time`); the lab adds the lab sample and the blank card. The result is drawn at the start
  and kept, also by the mined block; after three failures in a field the fourth attempt is certain; only cards that a
  loaded recipe asks for and this lab has not found are given. Eight fields: Flight takes asterium instead of Navis's
  Caelium (override `data/astrafabrica/recipe/research_flight.json`). Orbital physics (Q, R) and Megastructures (S, T)
  take only Navis's materials and are left to it. Not done: the optional prototype mode; the archive's knowledge (7).
- [x] 6. p13, p16, p17, p24, p26, p28, p30, p55, b16, b17 and b19 are made in the fabricator with their cards, as
  the assignment gives them. The recipe test checks that every recipe and card can be reached without other mods.
- [x] 7. Blueprint Archive b12 (64 card places, serves its owner, their team or everyone) and Archive Repeater b35.
  Machines and laboratories within 32 blocks, carried on by repeaters, have its cards; loaded chunks of one dimension.
  Machines placed before 1.1 have no owner and are served by public and unowned archives only. Others can still mine a
  private archive and get the cards: protection of the block is not done.
- [x] 8. Portable Respirator, Thermal Mantle, Shielded Suit, Unsealed Flight Suit, Expedition Suit (b13-15, b37, b38)
  and Hull Seal p48. A vacuum (`"vacuum": true` in the settings, or `vacuum` beside `dimensions` in an airless list)
  stops respirator and shielded suit. Energy is put back by sneak-using the suit on an Energy Interface or the creative
  source. Open: the assignment also names fog for the expedition suit, which nothing defines yet; no energy capability
  of the suits for other mods' chargers; how they look on a player was not seen in a game.
- [x] 9. Stellar Generator b32. Fuels are data (`astrafabrica:stellar_fuel`: `fluid`, `power`, `time`). Void
  Condensate of Astra Navis gives 16 000 FE/t; so that it burns something without Navis, resonant fluid gives
  2 000 FE/t for 200 ticks a bucket (`data/astrafabrica/recipe/fuel_resonant_fluid.json`, an addition of ours).
- [x] 10. Sides of the machines (sneak-click with an empty hand: in and out, in, out, closed), recipe lock, products
  pushed out through output faces, `api/PlayerProperties` with rules in `data/*/property_rules/*.json`, tests through
  the item and fluid ports of each loader.
- [x] 11. Energy Interface by side (input as it starts, output up to 8 192 FE/t, closed). Optional AE2 adapter on
  NeoForge (`Ae2.java`): a pattern provider hands a whole batch over at once or nothing. Tested with AE2 26.3.3-alpha
  and 26.4.1-alpha in the run (`-Pae2`); not tried with a real pattern provider and network in a game.
- [x] 12. Prototype mode of the laboratory (`prototypes` in a research file; only `flight` has a list, with the ion
  nozzle; Astra Navis may add its Lift Chamber and Ion Thruster), a scan of the nozzle gives card G. A pattern
  provider gets products and fluids back through the face it hands a batch over by.
- [ ] 13. Left open: fog for the expedition suit and who protects from heat and contamination (`atlas.md`; the
  assignment defines neither). AE2 was tried only with its alphas, a lone pattern provider and no network.

## State

- Blocks: energy interface, creative energy source, oxygen generator, containment shield; air and cold rules. All but
  the creative source can be crafted. An empty hand on an energy interface shows what it holds.
- Build, the JUnit tests and 8 game tests pass for NeoForge, Fabric and Forge on 26.3 and 26.4.1. The game tests push
  energy as a cable does, take `config/astranavis.json` over and read old ids from saved data (not on Forge).
- A NeoForge 26.3 client ran once with both mods, before the `hull` fix and the new textures.
- Installed for play: an older NeoForge 26.3 jar, beside Astra Navis.

## Version 1.0.0 and assignment 0.2

1.0.0 brings what was already in the mod in line with assignment 0.2 (`zadani-0.2`, not in the repository); new things wait for later
versions. The ids stay. `machine_casing` is p05, `power_cell` p07, `control_chip` p03 (Logic Board), `field_lens` p09
(Precision Lens), `servo_motor` p30 (Control Servo); `energy_interface` b06, `oxygen_generator` b16,
`containment_shield` b17, `assembly_drill` b19. New for their recipes: p01, p02 and p06.

Every existing thing and the parts it stands on are crafted with the inputs and counts of the assignment, at the
crafting table for now: b05 (the thermal dynamo, the source of power in survival), p01 to p13, p15, p16, p17, p24, p26, p28, p30, p55, b06, b16, b17 and b19 (without p14). Stand-ins
until the fabricator: field coil and oxygen membrane take a honey bottle for f03.
They are data only, so changing them later touches no saved world. Later: the
workshop (F2), knowledge cards, scanner and archive (F3), laboratory (F4), automation and the property query (F5), the
sources and fluids, suits and the generator. p49 belongs to Astra Navis.

s02 and s05 are real: ferrite and trinium ores (stone and deepslate) drop `raw_ferrite` and `raw_trinium`, need a
diamond pickaxe and grow in the Overworld by default (owner's decision on 2026-12-28, over the assignment's "no
automatic generation"). Moving them to planets is Astra Mundis's job and takes data only: replace the biome tags
`astrafabrica:has_ferrite_ore` and `has_trinium_ore` (`"replace": true`), and override
`worldgen/placed_feature/ore_ferrite` or `ore_trinium` for other depths. Chunks already explored keep what they have.

## Not verified

1. Forge has no id aliases: old `astranavis:` ids are remapped on load (`AstraFabricaForge`). Never tried on a saved
   world, and the game test of old ids does nothing on Forge.
2. Old worlds: only a creative source in a ship was checked in a real save (NeoForge 26.3). A stack, a placed block and
   the stored energy are read back from data in a game test; a real container and flying a converted ship are not.
3. Nobody has looked at the blocks, the textures, the energy readout and the guide pages in the game. Real Mekanism was
   never tried: no official 26.x build was found.

## Open, for the owner to decide

1. Moving parts (doors, landing gear, turrets): specified, not built. The plan and the open questions are in
   [MOVING-PARTS.md](MOVING-PARTS.md).
2. The crafting costs are a first proposal (`data/astrafabrica/recipe/`).

## Missing

1. The root `README.md` lists the module on `feat/astra-navis` only; the one in the primary checkout holds someone
   else's uncommitted changes and was left as it is.
2. The creative energy source is gone from Astra Porta on `feat/astra-porta-one-source`, not merged yet. Porta keeps the
   old id pointing here; never tried on a saved world.
3. The change that lets Astra Mundis ask for held air (`FabricaAir`) is in `modules/astra-mundis`, which is in no commit.

## Known limits

- `data/<mod>/ship_module/` is shared with Astra Navis on purpose: Navis reads every kind for its physics
  (`ModuleData`), `Holders` here the three that hold air or give power. Data packs and Astra Porta use the path too,
  so it stays where it is.
- Every working generator searches its room again every two seconds. Measured on 2026-12-26 (NeoForge 26.3, one
  desktop PC): about 0.12 ms for a sealed room of 440 blocks and 0.36 ms for a leaking one. No need to change it now;
  but holders placed together look in the same tick, so 100 leaking ones would take about 36 ms of that tick.

## Shared with Astra Navis: change only together

- Ids of the four blocks and their items, and `Content.FROM_NAVIS`.
- `Breathing.of`, `Breathing.supply`, `AirSupply`; `EnergyInterfaceBlockEntity` (`stored`, `store`, `insert`,
  `PER_SHIP_UNIT`, `CAPACITY`); the class `AirBlock`; the block state property `facing`; `Content.energyInterface`.
- The kinds `oxygen`, `containment` and `power` in `ship_module` files.
- `core/Rooms.sealed`: the sealed rooms of blocks in the world and of rooms aboard ships.
- Navis builds against the jar in `<loader>/build/mc<version>/libs/`: build Fabrica first. On Forge run `build` and
  `runGameTestServer` apart.

## Working here

- The branch is `feat/astra-navis`, shared with Astra Navis; the primary checkout stays on `main`, where the module
  shows as untracked. Commit only `modules/astra-fabrica` through a temporary index (`GIT_INDEX_FILE`, `read-tree`,
  `add`, `commit-tree`, `update-ref`), and push without forcing.
- After moving or deleting resources, delete the module's `build/` directories: Gradle leaves stale copies there.
- Do not stop the user's game, and replace jars in the instance only while it is not running.
