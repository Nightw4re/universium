# Roadmap

A box is ticked only when the thing is done and verified. Section numbers refer to the
[Specification](SPECIFICATION.md).

## Stage 0: technical research

- [x] Build for 26.3 and 26.4.1 with Java 25; the empty mod loads in a test on both
- [x] Build an empty Horizon mod for 26.3 and 26.4.1
- [x] NeoForge 26.3 energy API and 64-bit limits (§8.5, see [Decisions](DECISIONS.md))
- [x] Current NeoForge 26.3 API for blocks, saved data, networking, menus and rendering
- [x] Teleportation between dimensions (§9)
- [x] Chunk loading and tickets (§9.5)
- [x] Persistent Core identity and carrying its data into the item (§4.1)
- [x] Generating destinations that do not exist yet (§6.1)
- [x] Irregular portal surfaces (§13.3)
- [x] Dependencies and license limits
- [x] Record technical blockers and limits

## Stage 1: portal foundation

- [x] Construction blocks (§3.1)
- [x] Portal Core (§4)
- [x] Plane detection (§3.2)
- [x] Validation of irregular frames (§3.3)
- [x] Diagonal joining (§3.2)
- [x] Persistent identity (§4.1)
- [x] Automatic addresses (§5.1)
- [x] Global registry (§5.2)
- [x] Basic configuration (§17)

## Stage 2: wormhole engine

- [x] Energy storage (§8)
- [x] Capacitors (§8.5)
- [x] Dialing (§7.3)
- [x] Atomic reservation of a connection (§7.2)
- [x] Chunk loading (§9.5)
- [x] One-way teleportation (§7.1)
- [x] Relative exit position (§9.2, §9.3)
- [x] Collision and fit check (§9.4)
- [x] Energy transfer (§8.4)
- [x] Time limits (§7.4)
- [x] Closing rules (§7.5, §7.6)
- [x] Safe recovery from errors (§7.6)

## Stage 3: control and security

- [x] Dialing Console (§12.2)
- [x] Portal Interface (§12.3)
- [x] Portal Tablet (§12.4)
- [x] Address book (§12.4)
- [x] Wireless control (§12)
- [x] Access keys and permissions (§11)
- [x] Portal Access Card (§11.3)
- [x] Shield Module (§10.1)
- [x] Separate shield energy (§10.2, §10.3)
- [x] Remote projection of the shield (§10.1)
- [x] Repelling entities (§10.4)
- [x] Authenticated deactivation (§11.1, §11.2)

## Stage 4: visual customisation

- [x] Block camouflage (§13.1)
- [x] Inactive and active look (§13.2)
- [x] Colours, light effects, particles (§13.2)
- [x] Dialing animation
- [x] Water portal surface (§13.3)
- [x] Shield effects (§10.5): sparks, a burst, a ring of sparks running outwards and a sound on impact; nobody has looked
- [x] License-compatible sounds: the game's own, none are distributed

## Stage 5: world generation and exploration

- [x] Pregenerated gates (§6)
- [x] Reserved destinations (§6.1)
- [x] Generating unvisited worlds (§6.1)
- [x] Address scrolls and journals (§6.2)
- [x] Archaeology and fishing (§6.2)
- [x] Address fragments (§6.3)
- [x] Data-driven puzzles (§6.3)
- [x] Destination Scanner (§14.1)

## Stage 6: advanced rendering and integrations

- [x] Portal Vision (§14.2) on NeoForge 26.3: created, drawn and removed in automated tests; looks not checked
- [x] Portal Vision on Fabric with Immersive Portals: created and removed in game tests; client drawing not run with
      this library, looks not checked
- [x] Portal Vision on NeoForge 26.4.1: drawn and removed in the client smoke test; looks not checked
- [ ] Portal Vision on Forge
- [x] Control as changed on 2026-12-24 (§12), rules in Java and Rust: the Core only configures, the Dialing Console
      only dials and closes, the tablet operates; Memory Module
- [x] New screens on the Java loaders: Core modules as an inventory, console keypad, tablet; looks not checked
- [x] Core modules as a window on Horizon: tried with a scripted player on a server; looks not checked
- [ ] On Horizon, open a Core whose gate is not complete, as the Java loaders do
- [x] A Dialing Console stands in every generated gate structure; ruins generated earlier have none
- [x] Portal Vision Module (§14.2): the looking gate needs it; a gate that has one too can refuse to be seen
- [ ] Portal Vision Module on Horizon: left out while Horizon cannot draw another dimension
- [ ] Optimised remote rendering (§14.2): drawing is left to Immersive Portals Reforged; not measured
- [ ] Shader compatibility (§14.2): deferred, needs a person looking at a game with shaders
- [x] AE2 integration (§12.5): the tablet linked to a Wireless Access Point; no terminal tab
- [x] Automation integrations (§12.3)
- [x] Craft are measured by their real size when they pass (§15); riders tested with a minecart
- [ ] Another mod's ship flies through a gate (§15): not yet run with any ship mod
- [x] Supergates (§3.2)

## Stage 7: additional platforms

- [ ] Platform-independent specifications (§2): rules and scenarios are shared with Rust; the rest is the specification
- [x] Shared test scenarios (§19)
- [ ] Horizon implementation: tried on a headless server, from its console and with a scripted player
  - [x] Blocks, dialing, passage, owners, keys, saving
  - [x] Energy kept by the gate, capacitors and the input, efficiency and shield upgrades
  - [x] Server configuration, `config/astraporta-server.toml`, with the names of the Java loaders
  - [x] Ruins in the three vanilla dimensions with their chests, the structures of the Java loaders
  - [x] The two reserved destinations, with their address from the start, built when someone comes or dials, and the
        writings that tell of them; writings were read
    by a scripted player
  - [x] Writings in vanilla chests, fishing and archaeology
  - [x] The Portal Interface (energy, a redstone pulse closing, a comparator) and access cards
  - [x] Gate windows from the Core, the console and the tablet; the address book and keys stay on the tablet
  - [x] A settings page: keys, allowing players, entry and exit side
  - [x] A raised shield and a walled-up exit push travellers back
  - [x] Window: shield share, colour, the gate log, Destination Scanner, refusals in plain words
  - [x] Window and messages: translation keys, with English sent along for who has no language file
  - [x] Blocks take their active look: nodes one by one while dialing, both gates once open
  - [x] A portal surface in open gates
  - [x] The surface is water of the active resource pack, in a colour the gate chooses
  - [x] Camouflage: a full block lends its look, with another for the connected gate
  - [x] Light level of a connected gate (0, 5, 10, 15)
  - [x] Range and wireless modules: the tablet reaches further, or gates in any dimension
  - [x] Places of dimensions from data packs, as on the Java loaders
  - [x] Automation module: a command block touching a Portal Interface dials, closes and asks
  - [x] Control of a gate by other mods through the Interface (§12.3), not yet called by a second mod
  - [x] Entity types that stay behind from the `astraporta:no_travel` tag
  - [x] Appearance settings: emissive surface, tint and glow of the lit blocks, particles, opacity, wave speed and
    ripples; the last three are drawn by the client and have not been looked at
  - [ ] Allowing a gate to be viewed, and Portal Vision (not required by §14.2; see the decisions)
  - [x] Destinations of a modpack on Horizon: the same data pack files as on the Java loaders, for drawings up to
        64 by 64
  - [x] A Core that is gone, however it was removed, leaves an item naming its gate, and the gate moves with it
    (§4.1)
- [ ] Sunrise implementation
- [x] Fabric, 26.3 and 26.4.1
- [x] Forge, 26.3 and 26.4.1

## 1.1.0-alpha.1 (assignment 0.2, not started)

- [ ] Damaged Portal Core and its repair (with Sculk Shriekers instead of Echo Shards)
- [ ] Portal Core made in the fabricator, Gate Stabilizer, Gate Battery
- [ ] Server interface for the address of a destination by a lasting key, and the archive entry that leads to it
- [ ] Separate switches for generated gates, archaeology, fishing and addresses in loot
- [ ] A safe return point for each traveller
- [ ] Protected dialing tied to a property of the player
