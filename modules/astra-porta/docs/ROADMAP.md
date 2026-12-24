# Roadmap

A box is ticked only when the thing is done and verified. Section numbers refer to the
[Specification](SPECIFICATION.md).

## Stage 0: technical research

- [x] Build for 26.3 and 26.4.1 with Java 25; the empty mod loads in a test on both
- [x] Build an empty Horizon mod for 26.3 and 26.4.1
- [x] NeoForge 26.3 energy API and 64-bit limits (§8.5, see [Decisions](DECISIONS.md))
- [ ] Current NeoForge 26.3 API for blocks, saved data, networking, menus and rendering
- [ ] Teleportation between dimensions (§9)
- [ ] Chunk loading and tickets (§9.5)
- [ ] Persistent Core identity and carrying its data into the item (§4.1)
- [ ] Generating destinations that do not exist yet (§6.1)
- [ ] Irregular portal surfaces (§13.3)
- [ ] Dependencies and license limits
- [ ] Record technical blockers and limits

## Stage 1: portal foundation

- [ ] Construction blocks (§3.1)
- [ ] Portal Core (§4)
- [ ] Plane detection (§3.2)
- [ ] Validation of irregular frames (§3.3)
- [ ] Diagonal joining (§3.2)
- [ ] Persistent identity (§4.1)
- [ ] Automatic addresses (§5.1)
- [ ] Global registry (§5.2)
- [ ] Basic configuration (§17)

## Stage 2: wormhole engine

- [ ] Energy storage (§8)
- [ ] Capacitors (§8.5)
- [ ] Dialing (§7.3)
- [ ] Atomic reservation of a connection (§7.2)
- [ ] Chunk loading (§9.5)
- [ ] One-way teleportation (§7.1)
- [ ] Relative exit position (§9.2, §9.3)
- [ ] Collision and fit check (§9.4)
- [ ] Energy transfer (§8.4)
- [ ] Time limits (§7.4)
- [ ] Closing rules (§7.5, §7.6)
- [ ] Safe recovery from errors (§7.6)

## Stage 3: control and security

- [ ] Portal Controller (§12.2)
- [ ] Portal Interface (§12.3)
- [ ] Portal Tablet (§12.4)
- [ ] Address book (§12.4)
- [ ] Wireless control (§12)
- [ ] Access keys and permissions (§11)
- [ ] Portal Access Card (§11.3)
- [ ] Shield Module (§10.1)
- [ ] Separate shield energy (§10.2, §10.3)
- [ ] Remote projection of the shield (§10.1)
- [ ] Repelling entities (§10.4)
- [ ] Authenticated deactivation (§11.1, §11.2)

## Stage 4: visual customisation

- [ ] Block camouflage (§13.1)
- [ ] Inactive and active look (§13.2)
- [ ] Colours, light effects, particles (§13.2)
- [ ] Dialing animation
- [ ] Water portal surface (§13.3)
- [ ] Shield effects (§10.5)
- [ ] Own or license-compatible sounds

## Stage 5: world generation and exploration

- [ ] Pregenerated gates (§6)
- [ ] Reserved destinations (§6.1)
- [ ] Generating unvisited worlds (§6.1)
- [ ] Address scrolls and journals (§6.2)
- [ ] Archaeology and fishing (§6.2)
- [ ] Address fragments (§6.3)
- [ ] Data-driven puzzles (§6.3)
- [ ] Destination Scanner (§14.1)

## Stage 6: advanced rendering and integrations

- [ ] Portal Vision Module (§14.2)
- [ ] Optimised remote rendering (§14.2)
- [ ] Shader compatibility (§14.2)
- [ ] AE2 integration (§12.5)
- [ ] Automation integrations (§12.3)
- [ ] Ship system integration (§15)
- [ ] Supergates (§3.2)

## Stage 7: additional platforms

- [ ] Platform-independent specifications (§2)
- [ ] Shared test scenarios (§19)
- [ ] Horizon implementation
- [ ] Sunrise implementation
