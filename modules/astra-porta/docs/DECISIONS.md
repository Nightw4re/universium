# Decisions and open questions

## Decisions

| Date | Decision | Why |
| --- | --- | --- |
| 2026-12-24 | The project is a module of the Universium monorepo, not a repository `AstraPorta` of its own. | The owner asked for it. |
| 2026-12-24 | Mod id `astraporta`. | Specification §1. |
| 2026-12-24 | 26.3 is the default build target; 26.4 means the patch release 26.4.1. | §1; NeoForge for 26.4.1 is in beta. |
| 2026-12-24 | NeoForge only for now; `common/` stays free of loader imports for Fabric or Forge later. | Owner. |
| 2026-12-24 | Go on with Fabric and Forge. | Owner. |
| 2026-12-24 | MIT license. | Proposed in §1. |
| 2026-12-24 | The new Universum version builds on 26.3 and newer; the owner's mods it needs are upgraded to it. | Owner. |
| 2026-12-24 | Corner blocks are optional and do not count. So 9 required blocks need an opening with at least 9 places by face, for example 2x3 or 1x4 (10 places). | Owner; the sizes follow from §3.1. |
| 2026-12-24 | A closed connection frees both gates, with no cooldown. Dialing is slow, for example 2 s per character. | Owner. |

## Implemented provisionally

Suggestions from the open questions below that the code follows until the owner decides otherwise. Limits, costs and
times are server configuration.

- Questions 1, 2, 3, 5, 6, 7 and 8 work as suggested there.
- A Portal Interface reports a connection to a comparator, not as redstone power; its own signal would otherwise close
  the gate. A redstone signal into it closes the connection from the origin side.
- A charged Shield Module can be removed; the gate keeps the shield energy for when a module returns.
- Ender dragons and their parts do not pass through gates.
- The chunk limit counts the whole area a ticket loads; the default of 2048 covers 16 connections of small gates.
- The wireless, security and automation upgrades and the appearance settings have recipes, limits and defaults chosen here; the specification names none.
- A destination is not seen through until its owner allows it (off by default).

## Verified

**NeoForge 26.3.0.119 energy API.** `EnergyHandler` reports amount and capacity as `long`, but `insert` and `extract`
take `int`, so one call moves at most 2,147,483,647 FE. `SimpleEnergyHandler` stores an `int`. The Core therefore
needs its own `long` storage behind an `EnergyHandler` that accepts energy and always extracts 0 (§8.5). Not checked
on 26.4.1.

**Differences between 26.3 and 26.4.1 found so far.** The update tag of a block entity takes a different registry
lookup type (kept in `common/src/minecraft/<version>/`), and some sound constants moved.

## Not done yet

Checked against the specification on 2026-12-24. An unattended client run on 26.3 and 26.4.1 dials from the screen,
walks through the gate, reopens the world with a connection in it, compares the saved data and finds a naturally
generated ruin. Nobody has looked at the result yet, and no client has been tried against a dedicated server.
- Shield effects beyond sparks and a sound, and own sounds. A borrowed look does not merge with neighbouring blocks.
- One kind of puzzle (a concealed address: reversed or shifted) besides address fragments; no rules per dimension.
- Wrench tools of other mods with the Dialing Console (§12.2) were not examined.
- The Portal Interface offers energy, a comparator signal, a redstone input and a data interface for other mods
  (`PortalControl`: status; dial and close with the automation upgrade). No adapter for a particular automation mod.
- What the eighth Node is for beyond lighting in turn (§5.1) is still open.
- Test scenarios without an automated test are the unticked ones in [Testing](TESTING.md).
- A tab inside the AE2 Wireless Terminal (§12.5): no class for adding one was found in `appeng/api` of AE2 26.3.3.
  The compatible device the specification asks for instead is the Portal Tablet linked in a Wireless Access Point,
  compiled against AE2 26.3.3-alpha and 26.4.1-alpha and not tried with the Quantum Bridge.
- Portal Vision (§14.2): for 26.3 with [Immersive Portals Reforged](https://github.com/nightsult/Immersive-Portals-Reforged)
  0.1.0-alpha.1 (Apache-2.0; it needs NightLib, which declares All Rights Reserved, so neither is shipped with the
  mod; NightLib also needs Architectury). Run with it on 26.3 (`-PwithIpr`): the server tests see the two faces of
  a view appear and go, and the client draws them without errors. How it looks has not been checked. Only upright
  gates between two dimensions are shown. NeoForge 26.3 uses this library; Fabric and NeoForge 26.4.1 use Immersive
  Portals Continued, see below. Shader compatibility was not
  examined.
- Ship systems (§15): not started; see below.
- The Horizon mod (§2) has the Frame, Node and Core, addresses, players and entities passing through, saved gates
  and chunk tickets, energy kept by the gate with capacitors and upgrades, opening cost, upkeep and transfer, a mined
  Core that keeps its gate, an owner, a list of allowed players, access keys and a shield. It is operated by
  `/astraporta` commands: `address`, `dial`, `close`, `public`, `allow`, `key`, `revoke`, `unlock`, `shield`,
  `status`, `remove`, and by using an upgrade on the Core.
- Still missing on Horizon: allowing a gate to be viewed, Portal Vision, ships.
- Portal Vision on Horizon (not required by §14.2): the pinned SDK can draw the world a second time from another
  camera (`world_views`), but only the level the player is in (other levels are refused as not drawn yet) and only
  the chunks the client holds. Between two dimensions, which is what the Java loaders show, it cannot be done, so
  neither the view nor the setting that allows it was added.
- Automation on Horizon (§11.1): with the automation module in the Core, a command block touching a Portal Interface
  may dial, close and ask for status.
- Other mods (§12.3) on Horizon: the Interface answers the block capability `astraporta:portal_control`, a function
  of the server host and a request (`status`, `dial <address>`, `close`) that returns `key=value` lines, an empty text
  for done or nothing for a refusal; dial and close need the automation module. The type is made of the SDK's own, so
  a caller needs no code of this mod. It was asked for by the mod itself only; no second mod has called it.
- `astraporta:no_travel` is read from the entity tag on Horizon, besides a fixed list of what cannot move.
- Horizon appearance (§14): emissive, tint, glow and particles are done by the server with the game's own displays
  and particles. Opacity, wave speed and ripples cannot be done that way: while one of them differs from its default
  (opacity 70 %, ripples 0; speed only moves ripples) the server places no display for that gate and tells the players of the dimension over an optional
  payload channel, and their client lays the surface model over the opening each frame. A client without the mod
  sees no surface there; travel does not depend on it. Such a surface takes its light from the corner of the opening. The Java loaders ripple by default (1); Horizon
  starts at 0, so that a default gate needs no drawing on the client.
- A modpack's own ruins on Horizon: yes in principle, since structures and loot tables are the game's data and a
  scroll, fragment or crystal is written when first used; no modpack ruin has been tried.
- On Horizon every reserved destination has its gate and address from the first tick of its dimension, as on the Java
  loaders, and is built once its chunks are loaded.
- On Horizon camouflage is a `block_display` of the borrowed block, a hair larger than the construction block,
  saved with the gates. As on the Java loaders any full block in the main hand lends its look, glowstone dust in the
  other hand makes it the connected look, and sneaking with empty hands takes it off. A display inside its own block
  would be drawn black, so it is lit as if open to the sky: outdoors it follows the day, underground it is brighter
  than its surroundings. No game client has drawn it.
- On Horizon the portal surface is made of the game's `block_display` entities showing a block of the mod that is
  never placed: a thin slab of the active resource pack's water, stretched over the opening. Ones loaded from a save
  are refused, so a restart leaves none. Its colour is water's or one of the sixteen dyes, not any RGB as on the Java
  loaders, and is given by the mod's block tint source on the client, which no test has run.
- On Horizon a level's blocks can be written only during its own tick, so a reserved destination is built by the
  tick of its dimension while it is being dialed.
- On Horizon reserved destinations are a datapack registry of the mod that reads the same files as the Java loaders.
  A file without a single Core or with a drawing over 64 by 64 is left out with a warning; a drawing that would not
  make a gate that can connect is warned about. An unknown upgrade in a file is ignored.
  `/astraporta reserve <destination>`, for the server console only, gives an address without a writing; a destination
  of another namespace is named with it (`pack:name`).
- A gate's light level is a state of its blocks on Horizon, 0, 5, 10 (default) or 15, as on the Java loaders.
- On Horizon the server console may operate any gate (`key` and `unlock` stay with players, so that no secret reaches
  the log). A gate nobody set down, from a ruin or a command, has no owner: anyone may use it, and whoever mines its Core and
  sets it down owns it, as on the Java loaders. Entities cannot, and command blocks only through an Interface with
  the automation module.
- Checked on a headless Horizon server (26.4.1, `fe2aeab`), from the console: addresses, dialing, opening cost,
  transfer within and between the overworld and the Nether, an item and an armor stand through a gate, an item into
  the Nether, an unloaded destination loaded by dialing, a broken gate closing, and gates kept over a restart, energy taken over from a Core block, and a removed Core leaving its item.
- On Horizon what Interfaces are asked has a lock of its own: the game asks a comparator's value from inside the
  level tick, which already holds the gates' lock, and one lock for both stopped the server.
- On Horizon an access card used on a Core leaves its key there, and `/astraporta unlock <core>` offers it. Used with a
  tablet in the other hand, the tablet keeps the key instead.
- On Horizon the gate window is a dialog the server writes (`show_dialog`) and reads back (`custom_click_action`),
  so it needs no client code. It does not refresh by itself; a Refresh button does. Every press carries the gate and
  the device it came from, and the server asks reach and permission again.
- On Horizon travellers now come out on the gate's configured side, the front by default, as on the Java loaders,
  and no longer on the side they happened to enter from. A player is allowed by name while they are on the
  server; the window lists everyone allowed, so one who has left can still be denied.
- Checked the same way with a scripted player: setting a Core down, inserting an upgrade, carrying a mined Core to
  another place with its address and upgrade, reading a scroll from a pile, three fragments giving the vault's
  address, and walking through a gate from the overworld into the nether station. Not run with a player: allowed
  players, keys, the shield, taking an upgrade out, and anything a person has to see.
- On Horizon the level tick notices that a gate's Core is gone and leaves the item itself, so creative mode, the
  wrong tool and commands keep the gate, as on the Java loaders. A block drop hook would have missed them.
- The Horizon mod holds one lock over its gates, also while it moves travellers and leaves items. None of those calls
  runs a hook of the mod; whether Horizon ticks levels in parallel has not been checked.
- Horizon limits: the game cannot move some entities to another dimension (armor stands among them); riders travel
  only with their vehicle; after a restart the gates of a dimension are unknown until it has opened.
- Portal Vision Module (§14.2, decided by the owner on 2026-12-24): the gate that dials needs the module to show the
  destination and can turn its own view off. Any gate can be seen into, unless it has the module too and has turned
  being seen off. Without a mod that draws views the module has no recipe, is not in the creative tab and its settings
  are not shown. Horizon has no module, because it cannot draw another dimension.
- Craft of other mods (§15): the size of what passes is taken from its bounding box, not from the size of its type,
  so that a hull larger than the type says has to fit. Two mods with ships as entities exist for 26.3:
  [Shippy Ships](https://modrinth.com/mod/shippy-ships) and
  [Sails and Airships](https://modrinth.com/mod/sails-and-airships). Neither has been run with Astra Porta. Sails and
  Airships places blocks of its own around a ship, which may count as an obstacle in an opening; this is untested.
- What is shipped of others: only Team Reborn Energy (MIT), inside the Fabric jar. AE2, Immersive Portals
  Reforged, NightLib, Architectury, Fabric API and the loaders are installed by the player, never shipped.
- Fabric (26.3 and 26.4.1, loader 0.20.1): done, without the AE2 link (AE2 has no Fabric release).
- Portal Vision with [Immersive Portals Continued](https://www.curseforge.com/minecraft/mc-mods/ipc) (Apache-2.0,
  installed by the player, taken from cursemaven to compile and test; `-PwithIpr` installs it in the test runs). On
  Fabric 26.3 and 26.4.1 the game tests pass with it, with two portals made and removed, and without it. Its client
  drawing was last run on Fabric with Immersive Portals Updated, before the code moved to `common/src/portals`; it
  has not been run with this library. On NeoForge 26.4.1 the code compiles and the tests pass without the library;
  with it the game test server stops, because NeoForge refuses the library's payload to a test player that has no
  connection; the client smoke test, with a real player, does draw the view and removes it. Forge has no view yet.
- Forge (26.3 with 66.1.13, 26.4.1 with 68.0.2): done, without the AE2 link and Portal Vision. Forge 26 has no event
  that adds tests from code, so the tests are written out as a data pack; no class for fake players, so a player
  who is not on the server's list counts as one; and on 26.4.1 no renderer event, so renderers go into the client
  registry.
- Test server pitfalls: it runs ticks unthrottled, so test gates keep their surroundings loaded; its batches run in
  no fixed order, so a test must not rely on an earlier one; Fabric reuses the world unless it is deleted.

## Control devices, 2026-12-24

- Each device may do only its own part, checked by the server: the Core configures, the console dials and closes, the
  tablet dials, closes, unlocks, raises the shield and keeps the address book.
- A console is public. It is told nothing of its gate but the connection and, with a Memory Module, the last
  destinations (three, `recentDestinations`). Only who may configure the paired gate can pair it to another.
- On the Java loaders the Core's modules are an inventory: one module per slot, taken and put by hand or shift-click,
  no dragging of stacks over slots. On Horizon they are the game's chest window, which needs no client
  code: its clicks move nothing by themselves, so a click on a module takes it out and a click on a module in the
  inventory puts it in; nothing is carried on the cursor. A module keeps its slot while the window is open. The other
  settings are a dialog behind a button of that window. Horizon opens a Core only when its gate is complete or was
  known before; the Java loaders open any Core. A module is put in by using it on the Core on every platform.
- A Core has at most 18 upgrade slots (`upgradeSlots`), what the window holds.

## External mods and platforms, checked 2026-12-24

From web search results and project pages; check the project page before relying on a version.

- [Immersive Portals Continued](https://www.curseforge.com/minecraft/mc-mods/ipc) (Apache-2.0, mod id
  `immersive_portals`) has files for Fabric, NeoForge and Forge on both 26.3 (26.3.0-beta.4) and 26.4.1
  (26.4.1-beta.1), dated 2026-12-21.

- [AE2](https://modrinth.com/mod/ae2): alpha releases for 26.3 and 26.4.1 on NeoForge.
- Immersive Portals Reforged: NeoForge 26.3 in its Maven repository (0.1.0-alpha.1), no 26.4.1. Its flags let a portal
  be visible only; that version has no interaction through portals.
- Modrinth search on 2026-12-24 restricted to versions 26.3 and 26.4.1 found no release of Valkyrien Skies, Create
  Aeronautics, Clockwork or Sable (queries `valkyrien`, `aeronautics`, `clockwork`, `sable`).
- Ship mods: [Create Aeronautics](https://www.curseforge.com/minecraft/mc-mods/create-aeronautics) lists 1.21.1; an
  [unofficial Valkyrien Skies port](https://modrinth.com/mod/valkyrien-skies-unnof-port/changelog) reaches 26.2 and is
  archived.
- Sunrise is a fork of Horizon (github.com/sunrise-org/sunrise). Horizon is the Rust target; Sunrise is a later one,
  to be kept in mind but not implemented now. Its FAQ says native Rust mods work; the Astra Porta mod has not been
  tried on it.
- Stargate Journey's handling of ungenerated destinations (§6.1) and wrench tools (§12.2) were not examined.
- Horizon mod API (the SDK pinned in `rust/`): it has parts for blocks and block entities, energy capabilities,
  menus, payloads, structures and chunk tickets, and entities can be teleported to another level. The port is not
  blocked by the platform as far as this search went.

## Address, restore and protection, 2026-12-25

Approved by the owner: the Core of a gate of the world is placed only in its own dimension; the Core always drops and
only frame and nodes need Silk Touch; a player's Core on the ground is destroyed by nothing but the void. The rules are
in `CoreRules`.

Chosen while implementing, open to change:

- A gate has an ID of its Core besides its own; restoring changes it. It replaces the placement counter.
- The default gate of a dimension stands at x and z 3000, moves 512 further if players spent more than a minute in its
  chunks, has a chamber and 40 million FE. Notes in chests never name its address.
- `editable` off keeps frame, nodes, interfaces and camouflage; the Core may still be mined while `breakable` is on.
- `breakable` and `editable` stop players. Machines that break blocks without asking the player's progress may not be
  stopped.
- Fabric announces only breaking before a restore, Forge without a dialing player only placing.
- Ruins generated by earlier versions carry no mark and count as player-built.
- The Horizon mod does not follow these rules yet.

It also settles the former open question 5.

## Camouflage through Astra Fabrica, 2026-12-28

- Astra Fabrica is required on the Java loaders, and draws and takes the looks of gate blocks (its tag
  `astrafabrica:camouflage`). Astra Porta's own renderer of borrowed looks and its `camo` block state are gone.
- Astra Fabrica keeps one look per place. Astra Porta keeps both looks in the block entity and hands over the one that
  goes with the block's state, so a look also survives a move and gates built before keep theirs.
- A flying Astra Navis ship draws its own blocks, and mods that replace the chunk mesher, such as Sodium, are not
  handled by Astra Fabrica: there a gate block shows its own look.
- A client knows the looks of its own dimension only: a gate in another dimension seen through Immersive Portals
  shows its own blocks.
- Before a release: the tagged Astra Fabrica 1.0.0-alpha.1 has no camouflage yet, although the range Astra Porta
  declares accepts it. Astra Fabrica needs a new version, and the minimum of all three loaders must be raised to it.
  Astra Porta can reach main only after that camouflage is there.
- Horizon keeps its own camouflage.

## Addresses by command, 2026-12-28

- `/astraporta addresses` lists the gates made by the game or data packs, at least one for every dimension, for
  operators and players in creative. Gates of players are left out.
- Horizon has no such list, and no gate for a dimension without a definition; its console has
  `/astraporta reserve <destination>` only.

## Zero Point Module, 2026-12-28

- Gates made by the game or data packs come with a Zero Point Module (the name nods to Stargate), so that they gather
  energy without being opened or fed. Gates built before get one once, when the world is read.
- 100 FE a second (`energy.zeroPointPerSecond`): the owner wants about two days of real time for one opening. That is
  about 17 million FE, a trip to the Nether. Far less than the upkeep, so it does not hold a connection open.
- Counted by the wall clock from the last charge, whether the gate is loaded or the server runs at all.
- The exception to "Astra Porta makes no energy of its own": it has no recipe. It can be taken out and used in another
  gate, a player's too, as any module.
- Energy still only goes into a gate; no cable draws it out.
- Horizon has no such module.

## Open questions

Each has a suggestion; none is decided until the owner agrees.

| # | Question | Suggestion |
| --- | --- | --- |
| 1 | After unlocking with a key, does the shield stay off for later connections? | Off until the connection ends, then back to what the owner set. |
| 2 | Is energy charged when dialing fails? | No, charge only when the connection opens. |
| 3 | Should the Transfer Rate be limited? | 0 to 100 %; above 100 % would create energy. |
| 4 | A return trip needs as much as the way there. An empty gate gets only the transferred share, so upkeep must add up to the activation cost, and its capacity must hold it. | Treat both as balancing rules and test them. |
| 6 | Which destinations get reserved? Structures of an endless world cannot all be reserved in advance. | A finite list defined by datapacks. |
| 7 | Entering A from the back: is the horizontal position mirrored, and on which side of B does one come out? | Keep left and right as the traveller sees them; exit on B's preferred side (§9.3). |
| 8 | Only destination chunks are required to be loaded (§9.5). When the last player leaves A, its chunks could unload while A still pays for the connection and shows the shield. | Hold tickets for the origin gate too while the connection is open, counted against the same limit. |

Left open by the specification itself: the use of the eighth Node and longer addresses (§5.1), the distance algorithm
(§8.3), costs and capacities (§8.2, §8.5), upgrade slots, recipes and tiers (§4.2), and removing capacitors from a
charged storage (§8.5).

## Release 1.0.0, 2026-12-28

- 1.0.0 holds what the mod already does. From assignment 0.2 it takes the recipes of the Frame, the Node and the
  Console, which use Astra Fabrica's Logic Board and Power Cell, so Fabrica 1.0.0 or newer is required.
- The Portal Core keeps its recipe: the new one needs a fabricator, research cards and materials that neither mod has.
- The Horizon mod takes only the new Frame recipe, as it has no Astra Fabrica.
- No stand-in textures: the key card, the four writings and all the gate blocks were redrawn; the console has its
  keypad on top and its screen on the sides.
- It keeps the version 1.0.0 and is published in the beta channel.

## Version 1.1.0-alpha.1, 2026-12-29

- 1.1.0-alpha.1 takes the whole assignment 0.2, as Astra Fabrica 1.1 does; 1.0.0 stays the release meant for the beta channel.
- The crafting table no longer makes a new Core: it is repaired from a damaged one or built in the fabricator.
  Without Astra Mundis the damaged Core comes from the chests of Porta's own ruins, one chest in four.
- The Gate Battery is a block of its own (8 million FE, 4,096 FE/t, direct contact), not one more capacitor. It only
  feeds Cores and Interfaces it touches and never makes energy; cables can also draw from it.
- Astra Fabrica 1.1.0-alpha.1 or newer is required, for the recipes of its machines.
- A destination file may name a `property`; dialing there asks Astra Fabrica's `PlayerProperties`. It guards dialing
  only: passage, administration and the way back stay as they were, and no shipped destination asks for one.
- Other mods get the address of a destination from `api.GateAddresses` by the id of its file.
- Finished gates, and writings in chests, by fishing and by archaeology each have a switch, all on by default. Without
  finished gates the ruins stand without their gate, and the gates this mod brings by data are not reserved; gates of
  other data packs are.
- The emergency return is a command, off by default because a standalone world never had a free way home; the profile
  of a pack turns it on. It does not dial and does not pass a shield the traveller may not switch.
