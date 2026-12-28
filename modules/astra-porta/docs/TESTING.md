# Testing

## Strategy

- Rules in plain code are covered by unit tests with no game running.
- What needs the game is covered by game tests shared by all loaders, and by a client that plays by itself.
- Performance is measured with repeatable load tests, before and after a change to a hot path.
- Manual visual checks only where automation cannot reasonably replace them.
- Scenarios are written so that the Rust implementation can run the same cases later.

Every change of behaviour comes with a test. A box is ticked when an automated test covers it and passes.

## Present

- [x] The mod loads on NeoForge 26.3 and 26.4.1
- [x] Rules in `core/`: unit tests
- [x] Gates built and used in a running server: the same 90 game tests on NeoForge, Fabric and Forge, 26.3 and 26.4.1
- [x] Screens, drawing, a player passing and a restart: client smoke test on NeoForge, Fabric and Forge, 26.3 and 26.4.1

- [x] Borrowed looks through Astra Fabrica: a block in the hand, unlit and lit looks over a connection, a locked gate,
      a block whose look Astra Fabrica does not know yet (standing in for a move or an older world), and in the client
      that the looks of a frame block and of the Core arrive while the portal surface is still drawn

- [x] `/astraporta addresses`: an address for every dimension that leads there, no gates of players, refused without rights
      and allowed in creative

## Geometry

- [x] Rectangular gates
- [x] Diagonal frame
- [x] Irregular shapes
- [x] All three orientations
- [x] Open constructions
- [x] More than one Portal Core
- [x] Wrong number of Portal Nodes
- [x] Obstacles
- [x] Limits exceeded
- [x] Damage to an active construction
- [x] Corner blocks are ignored

## Identity

- [x] Generating unique addresses
- [x] Address collisions
- [x] Server restart
- [x] Mining and replacing the Core
- [x] Keeping energy and upgrades
- [x] Attempt to duplicate an identity
- [x] Moving a gate between dimensions
- [x] Core moved or copied by writing block data, also while its old place is not loaded
- [x] Registry older and world older than each other
- [x] Restoring a gate of the world, refused restore, old Cores revoked
- [x] Explosions, Silk Touch and the three settings for gates of the world

### Checked with other mods, NeoForge 26.3, 2026-12-25

A throwaway test, not part of the repository, with the jars from Modrinth:

| Mod | What was done | Result |
| --- | --- | --- |
| Carry On 2.12.4 | picked a Core up and put it down, through its handlers, with a fake player | same gate at the new place |
| WorldEdit 7.4.6 | copied and pasted a gate, through its API | the pasted Core is a copy, the original valid |
| Open Parties and Claims 0.34.1 | another player's claim on a block a restore would write | the check a restore makes says no; the refused restore itself is tested with a simulated claim only |
| Sophisticated Storage 1.5.147.2288 | Core into a chest, chest saved and loaded, Core out | same item |

Not tried: AE2 storage (26.3.3-alpha loads, nothing stored in it), Mekanism and Create (no 26.3 release found), Just
Dire Things and FTB Chunks (not found on Modrinth), any of these on Fabric or Forge, and anything with a game client.

## Energy

- [x] Activation cost
- [x] Running cost
- [x] Transfer of 50 %
- [x] Changed Transfer Rate
- [x] Full destination storage
- [x] Empty destination gate
- [x] Origin gate running out
- [x] Separate shield storage
- [x] No external extraction
- [x] Large energy values
- [x] Protection against energy exploits

## Connections

- [x] Concurrent dialing
- [x] Time taken per dialed character
- [x] Both gates free right after closing
- [x] Busy destination
- [x] Loading failure
- [x] Automatic closing
- [x] Maximum connection length
- [x] Reset of the idle time
- [x] Closing from the origin side
- [x] Refusing to close from the destination side before a player passed
- [x] Allowing to close after a real player passed
- [x] Projectiles, items and NPCs do not unlock closing
- [x] Restart during an active connection

## Teleportation

- [x] Within one dimension
- [x] Between dimensions
- [x] Different gate sizes
- [x] Different gate shapes
- [x] Entity size preserved
- [x] Relative position from the bottom edge
- [x] Entry from both physical sides
- [x] Free passage through the exit surface
- [x] Invalid exit position
- [x] Passengers
- [x] Projectiles
- [x] Player disconnecting during teleportation
- [x] No loss and no duplication

## Shields and authentication

- [x] Projection only on the entry side
- [x] Running cost
- [x] Impact cost
- [x] Repelling different kinds of entities
- [x] Shield energy running out
- [x] Valid security key
- [x] Invalid key
- [x] Revoked key
- [x] Global deactivation
- [x] A stranger's entity passing after deactivation
- [x] Deactivation independent of the key sender passing

## Generation and exploration

- [x] Dialing a destination not generated yet
- [x] Generation failure
- [x] Taking over a reserved address
- [x] A destroyed gate of the world is made again only when dialed
- [x] Addresses from loot tables
- [x] Completing address fragments

## Performance

- [x] Large constructions
- [x] Many inactive gates
- [x] Several active connections
- [x] Many entities passing
- [x] Frequent construction changes
- [x] Chunk loading and releasing
- [x] Network traffic: the mod's own messages are the gate screen, asked once a second while it is open; the server
  counts them and their size (`/astraporta stats`), and a test reads the figures
- [x] Saved data: about 460 bytes a gate for 1066 gates, checked to stay under 2 kB
- [ ] Heap use over a long run (needs a server with players)

## Horizon with a player

No game client is needed: `rust/tools/scripted_player.py` (its usage is at its head) joins an offline-mode server on 127.0.0.1 over the game protocol (779)
and the console gives it items and reads what it holds. What a Horizon server asks of it in the configuration phase,
as seen at `fe2aeab`: the brand `horizon` and `horizon:build`, its own payload offer echoed on `horizon:payloads`,
the shared mods on `horizon:mod_list` and the server's `horizon:block_registry` sent back. Compression starts after
`login_acknowledged`, and a walking player sends one position and one `client_tick_end` per tick.

- [x] Setting a Core down, inserting an upgrade, carrying a mined Core elsewhere
- [x] Reading a scroll and three fragments
- [x] Walking from an overworld gate into the nether station
- [x] Energy through an Interface, its comparator and redstone pulse, a key given on a card and put into a Core
- [x] The module window of a Core: a module in, a second one refused, out again, two clicks at once on one of two
      capacitors taking out one, other kinds of click doing nothing, settings and back, an old window's click ignored, closed when the Core is gone
- [x] The window from a Core, a console and a tablet (run before the devices got their own parts; the console's and
      the tablet's new rules are covered on Horizon by unit tests only): dial, refresh, close, pairing, saving and forgetting an
      address, refusal from out of reach
- [x] A stranger is refused, gets the window once allowed, and after being denied again the old button does nothing
- [x] Unlocking a shield: a wrong key refused and logged, the right one accepted
- [x] Blocks light on connecting and go dark on closing and after a restart
- [x] The settings page: a new key on a card, revoking it, entry side, allowing a player, taking an upgrade out
- [x] A raised shield puts a player back in front of the gate (their thrown motion is not observed by the script)
- [x] Passage with a changed exit side; a walled exit keeps the traveller at the gate they entered
- [x] Passage with a changed entry side, and by a second player
- [x] Camouflage at the same place in two dimensions: taking one off leaves the other
- [ ] A scanner reporting a waterlogged block or the void (not tried)
- [x] A surface appears in both openings, goes on closing and is gone after a restart, while another display stays
- [x] Camouflage at rest and while connected, kept over a restart, taken off again, the block itself unchanged
- [x] Destination Scanner and Security Module put in by the owner; the scanner line and the shield share in the window
- [x] The gate log (a refusal and an incoming connection) and a scanner reporting lava
- [x] A destination from a data pack of the world: given an address, built on dialing and connected; a broken file is
      left out with a warning
- [x] Blocks light at the chosen level, follow a change while connected and go dark on closing
- [x] Light given off by a connected gate, measured with a light predicate in a sealed chamber without sky
- [x] Wireless module: a tablet in the Nether turns to the owner's gate in the Overworld and changes its setting
- [x] A destination of a data pack with a fixed address: no writing needed, built when a player came, dialed
- [x] Wireless module with the home gate unloaded: the tablet dialed from it and its chunks were released afterwards
- [x] Command block beside an Interface: refused without the automation module, dialing with it
- [x] A data pack tagging pigs `astraporta:no_travel`: the pig stayed, a cow travelled
- [x] Tint and glow: displays of dyed glass while open, none after closing
- [x] The commands behind the sounds and particles are accepted by the server (from the console)
- [x] A real game client receives a surface it has to draw, finds its model, draws it (emissive and lit by the
      world) without an error and is told when the gate closes; nobody has looked at the picture
- [x] The control capability of an Interface, asked for on a server, answered with the gate's status; its dial and
      close by unit test
- [x] Range module: a tablet 45 blocks away finds no gate, and opens its window once the module is in
- [x] A destination of a data pack 20 wide across chunk borders: built, dialed, its surface placed and removed
- [x] Zero Point Module: charges an unloaded gate by real time, not a carried one; an older gate of the world gets one
      once
- [ ] The window, the lit blocks, the camouflage and the portal surface as a game client draws them
