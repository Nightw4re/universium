# Astra Porta specification

This is the product specification as the project owner gave it (2026-12-24), translated into English. It says what
the mod has to do, not how a particular Minecraft API does it. Approved game mechanics are not changed without the
owner's explicit agreement; when a technical limit forces a change, describe the problem, the options and their
consequences in [Decisions](DECISIONS.md) first.

**Status of a statement.** Everything here is an **approved** requirement unless it carries one of these marks:

- **[Proposed]** a suggestion or working value that is not final.
- **[Unverified]** depends on an API or a third-party mod that nobody has checked yet.

Progress is ticked off in the [Roadmap](ROADMAP.md) and [Testing](TESTING.md), not here. Section numbers are stable,
so other documents cite them.

## 1. Purpose

Astra Porta is a technology mod for Minecraft (on the Java loaders it requires Astra Fabrica, see §13.1) providing configurable interdimensional gates, energy-hungry
wormholes, exploration, automation and security.

It is inspired by the concept of star gates but must use its own implementation, its own graphic assets and its own
game mechanics. It must not depend on Stargate Journey.

It is made primarily for the Universum modpack, and must be designed as a universal standalone mod usable in other
modpacks.

| | |
| --- | --- |
| Name | Astra Porta |
| Mod id | `astraporta` |
| Suggested repository name | `AstraPorta` **[Proposed]** (it lives in the Universium monorepo, see Decisions) |
| License | MIT **[Proposed]** |
| Primary platform | Minecraft Java 26.3, NeoForge |
| Secondary platform | Minecraft Java 26.4 |
| Future platforms | Horizon and Sunrise, implemented in Rust |

Support for Minecraft 26.3 has priority over 26.4.

The Universum modpack gets a new version built on Minecraft 26.3 and newer. The owner's own mods that it needs
are upgraded to that version.

## 2. Architectural requirements

The mod must be modular, fast and ready for later implementations on other platforms. In particular these are kept
apart:

- geometry and validation of constructions,
- identity and registration of gates,
- address management,
- the energy system,
- connection management,
- entity teleportation,
- security and authentication,
- wireless control,
- rendering,
- data storage,
- structure generation,
- integration with other mods,
- platform-specific Minecraft APIs.

Game rules must not be needlessly tied to the NeoForge API. The Java and Rust implementations are later to share
mainly behaviour specifications, data formats, algorithms and test scenarios.

**All behaviour is to be implemented the same way in Java and in Rust** (the owner's requirement of 2026-12-24). The
two are separate code bases, so a change of behaviour is made in both: it is written here first, then implemented and
tested in Java (every loader and supported version) and in Rust, together with a shared scenario where a rule of the
core changes. Where a platform cannot do something, the difference and its reason are recorded in
[Decisions](DECISIONS.md) and stay open in the [Roadmap](ROADMAP.md).

External integrations must not be mandatory dependencies of the base mod.

The server is authoritative for every game operation. The client provides the user interface and visual effects and
sends requests.

## 3. Gate construction

### 3.1 Construction blocks

Every valid gate consists of:

| Block | Count | Function |
| --- | --- | --- |
| Portal Core | exactly 1 | main control unit |
| Portal Node | exactly 8 | dialing and synchronisation nodes |
| Portal Frame | depends on size | passive structural frame |
| Portal Interface | 0 to N | optional external interfaces |

Portal Core, Portal Nodes and Portal Interfaces are part of the gate's perimeter. They must not occupy its passable
opening. The Portal Core does not have to sit at a particular place on the perimeter.

Corner blocks, which touch the opening only diagonally and are not needed to close it, are not required. A player
may place them, but they do not count: not as a Node, a Core or an Interface, and not towards any limit.

Portal Nodes and Portal Frames have no ticking logic of their own. All central logic belongs to the Portal Core and
the server's connection system.

### 3.2 Geometry

Gates must support:

- vertical and horizontal orientation,
- all three basic planes XY, XZ and YZ,
- rectangular, square, circular, triangular, polygonal and irregular shapes,
- asymmetric constructions,
- any size within server limits,
- frame blocks joined by a shared face, or diagonally by a shared edge, within one plane.

A gate must form a closed passable opening. The first implementation assumes one connected closed opening per gate;
several openings are not required.

Maximum dimensions, opening area and number of construction blocks must be configurable.

Construction must support small personal gates as well as huge supergates meant for spaceships.

### 3.3 Validation

Before activation it must be verified that:

- the construction is closed,
- it is planar,
- it has exactly one Portal Core,
- it has exactly eight Portal Nodes,
- all construction blocks are valid,
- size limits are kept,
- the passable area has no obstacles,
- the destination gate is available.

A gate must not be activated, nor accept a connection, while there is a block in its opening. **[Proposed]** by
default the whole passable area must be air, which also rules out liquids and blocks without collision.

When the construction is damaged or an obstacle is placed into an active opening, the connection must be closed
safely. A gate must not destroy blocking blocks by itself.

Geometry is kept in an efficient internal representation and recomputed only on relevant changes.

## 4. Portal Core

The Portal Core is the autonomous heart of a gate: it keeps the gate running and is where the gate is configured. It
does not dial; that is done from a Dialing Console or a Portal Tablet (§12). It provides:

- the gate's identity,
- its public address,
- registration in the global registry,
- validation of the construction,
- energy management,
- connection management,
- upgrade management,
- authentication,
- security configuration,
- visual configuration,
- diagnostics,
- wireless communication.

### 4.1 Permanent identity

The Portal Core carries the gate's identity and address. The address is generated automatically; a player must not set
or change it by hand.

A mined Portal Core must keep:

- identity and address,
- stored energy,
- all inserted upgrades and items,
- security keys,
- configuration,
- other persistent data.

Moving a Portal Core must not change its address. After a repair or a change of size with the same Core, the address
stays. Taking a player's gate apart makes it only unavailable, however long its owner is away.

The server must prevent duplicating identity, energy and Core contents by copying items or block data, or with
external tools.

A gate has exactly one valid Core, and the Core item does not stack. The registry judges every Core against what
stands in the world: when a Core appears, when it is removed, and at both ends when dialing. Nothing is checked every
tick and nothing searches the world. A Core whose old place no longer holds it has moved; while the old place holds it,
the other one is a copy and does nothing; while the old place is not loaded, the other one waits until the gate is used.

The dropped Core of a player's gate never despawns and takes no damage; only the void destroys it.

### 4.3 Protection

Frame, node, Core and interface have hardness 50 and explosion resistance 1200, and are immune to the Wither and the
dragon. Frame and node drop only with Silk Touch; the Core always drops. Access to a base is left to claim mods.

### 4.2 Upgrades

The Portal Core must support modular extension through internal slots. Expected upgrade types:

- energy capacitors,
- energy input rate upgrades,
- energy efficiency upgrades,
- wireless communication modules,
- wireless range upgrades,
- Shield Module,
- Shield Capacitor,
- Destination Scanner,
- Portal Vision Module,
- security and authentication modules,
- automation and network interfaces,
- Memory Module,
- Zero Point Module.

The number of slots, upgrade compatibility, recipes and technology tiers are part of the implementation design and
balancing.

The **Zero Point Module** charges its gate slowly by itself, also while the gate is not loaded. Every gate of the
world comes with one; it has no recipe.

## 5. Address system

### 5.1 Address format

Each character of an address is one alphanumeric symbol out of `0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ`.

- Minimum length is 7 characters, which gives 78,364,164,096 combinations.
- Addresses are case-insensitive.
- Characters may repeat.
- An address is globally unique across dimensions.
- It is not derived from the gate's coordinates, size or shape.
- It is generated automatically and cannot be changed by hand.

Internally a permanent identifier independent of the public address is used as well, for example a UUID.

How exactly the eighth Portal Node is used, to confirm a connection or for longer addresses, is not settled yet.

### 5.2 Global registry

The server must keep a persistent registry of all known gates, holding mainly identity, address, dimension, location
of the Portal Core, registration state, availability, and what is needed to find a pregenerated gate.

The registry must not automatically reveal addresses of private gates to all players. Looking up an address must be
efficient and must not require searching all dimensions or all loaded chunks.

## 6. Pregenerated gates and exploration

The mod must support gates generated as parts of structures in the world. Pregenerated gates:

- may exist in any dimension,
- may have various shapes and sizes,
- may contain preconfigured upgrades,
- may start completely empty of energy,
- are not indestructible,
- work like player-built gates, except that they are made again (§6.4).

### 6.1 Destinations not generated yet

It must be possible to dial the address of a gate in a dimension or chunk that has not been generated yet.

**[Proposed]** distinguish a **Physical Gate**, which exists, from a **Reserved Gate**, a destination registered in
advance and waiting to be generated. When a Reserved Gate is dialed the server:

1. looks up the reserved address,
2. determines where the structure belongs,
3. loads or generates the chunks needed,
4. creates or finds the physical gate,
5. assigns it the reserved identity,
6. verifies that it is valid,
7. carries on establishing the connection.

A destroyed gate must not be regenerated through this mechanism again and again.

Before implementing, examine how similar problems are solved elsewhere, for example in Stargate Journey
**[Unverified]**. Do not take its code or assets without checking the license.

### 6.2 Discovering addresses

Addresses of pregenerated gates must be obtainable through exploration. Sources include archaeology, fishing, loot
chests, shipwrecks, dungeons, ancient ruins, technological structures and visits to existing gates.

**[Proposed]** items: Ancient Address Scroll, Lost Expedition Journal, Ancient Data Crystal, Address Fragment. Items
may carry addresses, descriptions of destinations, history, warnings and puzzles.

### 6.3 Fragments and puzzles

Addresses may be split into several fragments. A player may have to find all of them, combine parts of the address,
solve a puzzle and interpret what was found correctly.

The system must be data-driven, so that a modpack author can create their own address puzzles and exploration
progression. Use datapacks and loot tables where suitable.

### 6.4 Gates of the world stay available

Gates of a definition, ruins and gates whose Core block entity another mod marks with the boolean field `generated` are
gates of the world. Each dimension has at
least one: a dimension no definition names gets one, far from its entrance, with a chamber and some energy.

A player may rebuild such a gate, or move its Core into a prepared frame, while it works. If it lacks its Core or part
of its frame when it is dialed, it is written again where the world first made it, over whatever stands in the blocks
of the gate and its opening, with nothing around them touched. A gate that is busy, blocked or not loaded is not broken.
The restored gate has a new Core with the same address; every older Core disappears when placed, and its tooltip says
that it is no longer valid. Energy and upgrades are not given twice. A claim on any block to be written stops the
restore, and nothing changes.

The Core of a gate of the world works only in its dimension. The server settings `generated.breakable`,
`generated.coreMovable` and `generated.editable` (all on) let a server forbid breaking such gates, moving their Cores,
or changing their frame, nodes, interfaces and camouflage.

## 7. Wormholes and connections

### 7.1 One direction

A connection between gates A and B always goes one way. A is the origin gate, B the destination gate.

- Teleportation goes only A to B.
- Portal energy is transferred only A to B.
- Control communication may go both ways.
- The security shield is projected B to A.

The origin gate A can by default be entered from both physical sides of the portal surface. Restricting entry to one
side must be configurable.

The portal surface of the destination gate B is visual only: entities pass through it freely, with no teleportation,
collision or knockback.

To get back from B to A the connection has to be closed and a new one opened the other way.

### 7.2 Concurrent connections

Each gate can be part of at most one connection. The server must reserve both gates atomically before creating one.
These must be handled safely:

- several gates dialing the same destination,
- two gates dialing each other,
- a player cancelling a dialing in progress,
- the destination becoming unavailable,
- chunk loading failing,
- the construction being damaged.

Dialing is deliberately slow: the gate takes time for each character of the address, for example 2 seconds, so
a 7 character address takes about 14 seconds. **[Proposed]** the time per character is configurable, applies to
every way of entering the address, and the destination gate is reserved only when the whole address has been
dialed, so it can still dial out meanwhile.

### 7.3 Life cycle

**[Proposed]** states: `IDLE`, `DIALING`, `LOADING`, `VALIDATING`, `ESTABLISHING`, `OUTGOING`, `INCOMING`, `CLOSING`,
`ERROR`.

Diagnostics must tell apart an invalid construction, obstacles, lack of energy, a busy destination and other reasons
for failure.

### 7.4 Time limits

Default server configuration, both values configurable:

| Parameter | Default |
| --- | --- |
| Maximum idle time | 60 seconds |
| Maximum connection length | 300 seconds |

A successful teleportation of any supported entity resets the idle time. The maximum length counts from opening the
connection and passing entities never reset it. A bounce off the shield, a failed teleportation attempt and passing
through the inactive exit surface must not reset the idle time.

When a connection ends, both gates are disconnected and free at once. There is no cooldown before dialing again.

### 7.5 Closing by hand

The origin gate may close the connection at any time.

The destination gate may close it only after at least one real player has been teleported successfully. A flag such as
`hasSuccessfulPlayerTransit` serves this:

- false when the connection is created,
- set only by a successful teleportation of a real player,
- not set by NPCs, mobs, items, projectiles or FakePlayer entities,
- also set by a successful transfer of a vehicle or ship carrying a real player,
- stays set until the connection ends.

After that any authorised user of the destination gate may close it, not only the player who passed.

### 7.6 Automatic closing

A connection must be closed when:

- the maximum idle time is exceeded,
- the maximum length is exceeded,
- operating energy runs out,
- a construction is damaged,
- a passable area is blocked,
- the destination gate stops being available,
- a critical technical error occurs.

Automatic closing does not depend on a player having passed. **[Proposed]** after a server restart all previously
active connections are closed, as the safe default.

## 8. Energy system

### 8.1 Principle

All energy needed to open and hold a wormhole is provided by the origin gate. The destination gate needs no energy of
its own to accept a connection, but it must be structurally valid and available.

The energy system distinguishes activation cost, running upkeep, storage capacity, maximum input rate and transfer of
energy into the destination gate.

### 8.2 Cost

The distance between gates is the main factor. The size of the opening is a secondary factor and must not raise the
price disproportionately.

Costs are meant for a technology modpack able to produce millions, billions and trillions of FE.

**[Proposed]** at least 10-50 MFE for an ordinary opening and short upkeep of a distant connection, much more for
farther destinations. Exact values are not settled.

### 8.3 Distance between dimensions

Distances between dimensions must be configurable. **[Proposed]** a data-driven system of virtual space coordinates,
planets, star systems and galaxies.

A modpack must be able to define its own dimensions and their energy distance to each other. The exact distance
algorithm between gates in one dimension and in different dimensions is part of the technical design.

### 8.4 Energy transfer

The default Transfer Rate is 50 %. It is a server configuration value. Energy is transferred when a connection opens
successfully and continuously while it is held.

The transferred energy is part of the total amount charged, not an extra fee. Example (not final balancing):

- activation cost 2,000,000 FE, upkeep 100,000 FE per second, Transfer Rate 50 %,
- the destination gets 1,000,000 FE on opening and then 50,000 FE per second,
- the rest is consumed for good.

The energy goes only into the main portal storage of the destination gate. It must never charge the shield storage.

Transfer must not create energy from nothing: it is derived from energy actually taken from the origin gate. When the
destination storage lacks room, the surplus is not stored.

This lets an initially empty gate charge gradually and allows returning from an unknown planet.

### 8.5 Capacitors

Portal Core capacity is extended with capacitors. **[Proposed]** tiers may range from MFE to TFE.

Internal energy storage must support at least 64-bit integers. Check the current NeoForge 26.3 energy APIs and their
limits (see Decisions for the result).

Portal Core and Portal Interfaces can receive energy from external sources. External extraction of stored energy is
not allowed.

Capacitors extend one shared internal storage. The exact rules for removing capacitors from a charged storage are not
settled, but they must prevent losing or duplicating energy.

## 9. Teleportation

### 9.1 Preserving the entity

Teleportation must not change an entity's size, proportions, collision dimensions, inventory, equipment or relevant
persistent data. Different sizes or shapes of gates must not enlarge or shrink an entity.

Support players, mobs, items, projectiles, vehicles and their passengers. Transferring groups of entities must be safe
and must not lose or duplicate anything.

### 9.2 Relative exit position

The exit position is computed relative to the dimensions of the passable opening. For vertical gates the height is
measured from the bottom edge of the opening.

- Entering at height 50 of 100 blocks exits at height 50 of 100 blocks.
- Entering at height 50 of 100 blocks exits at height 25 of 50 blocks.
- A player walking in on the ground at the bottom edge exits at the bottom edge of the destination gate.

Use normalised local coordinates of the portal surface. The horizontal relative position is kept in the same way.
Define a consistent local coordinate system for horizontal portals.

### 9.3 Orientation

The Portal Core must support configuring a preferred exit direction. Passing between horizontal and vertical gates
must transform orientation and direction of movement correctly. **[Proposed]** keeping the speed is the default, to be
verified against Minecraft physics.

### 9.4 Fit check

Comparing areas or bounding rectangles of gates is not enough. It must be verified that the whole entity fits into the
actual irregular opening of the destination gate and into the space behind it. When the computed exit position is not
safe:

1. try to find the nearest suitable position inside the actual opening,
2. if there is none, refuse the teleportation,
3. the entity stays on the origin side.

An entity must never be teleported into a solid block or transferred partially.

Natural dangers at the destination, such as lava, enemies or a fall, are not removed automatically. Players may scout
for them with optional technology.

### 9.5 Chunk loading

Before a connection opens, load the chunks needed for the whole destination construction, its opening, a safe exit
space and any further needs of transferred entities. The number of chunks depends on the actual size of the gate and
the space needed.

Use temporary chunk tickets. After the connection ends release the tickets no longer needed, considering
teleportations in progress and ordinary loading by players. The server must be able to limit the number of chunks
loaded at once.

## 10. Energy shields

### 10.1 Principle

The energy shield is an optional feature provided by a Shield Module in the Portal Core. It exists only as a remote
projection of the destination gate onto the entry side of an active wormhole. For a connection from A to B:

- the Shield Module is installed in B,
- the shield is powered by B,
- the barrier appears physically at A,
- A needs no Shield Module of its own,
- there is no shield on the exit surface at B.

A local shield outside an active connection is not part of the design.

### 10.2 Separate energy

The shield must use a separate energy storage. Main portal energy and shield energy are independent. Energy
transferred through the wormhole must never charge the shield. Shield Capacitors extend shield capacity.

External supply may use a common physical interface, but the split between the storages must be controlled
explicitly.

### 10.3 Consumption

The shield consumes a **Maintenance Cost** while active and an additional **Impact Cost** when it repels an object. The
impact cost may be configured by type, size and speed of the object. One impact must not be charged again every tick.

When the energy runs out the shield switches off automatically. The wormhole itself stays open as long as its own
conditions are met.

### 10.4 Repelling

An active shield must block teleportation and repel objects on the origin side. This includes players, NPCs and mobs,
dropped items, falling blocks, arrows, fireballs, other projectiles, vehicles and, later, whole spaceships.

An entity must not be teleported first and then sent back; repelling happens before teleportation.

By default the shield does no damage. **[Proposed]** repel strength and other parameters may be configurable.

### 10.5 Look

The shield is almost transparent: fine energy sparks, occasional small discharges, a stronger effect on impact, an
energy wave or local deformation when repelling. By default it must not cover the view of the portal.

## 11. Authentication and security keys

### 11.1 Controlling the shield

The shield can be switched on and off from the destination gate. From the origin gate a remote deactivation can be
requested with a valid security key. The destination gate verifies the key and decides. The origin gate must not change
the state of another gate's shield without authentication.

### 11.2 Global deactivation

A successful authentication switches the whole shield off. Any entity may then pass, and the player who sent the key
does not have to pass at all. Not required:

- letting entities through selectively,
- telling friends from foes,
- tying the deactivation to a particular player passing,
- switching back on automatically after the authenticated player passes.

Securing an open passage is the players' responsibility. The first version only needs manual activation, manual
deactivation and remote unlocking with a valid key.

### 11.3 Portal Access Card

A separate item holding access data. It can be inserted into a Portal Core, or used to import access data into a
personal control device.

Access keys must be separate from public gate addresses. **[Proposed]** support several independent keys per gate,
each revocable on its own.

### 11.4 Permissions

Distinguish at least permissions to control the gate, dial addresses, close connections, manage configuration, manage
security keys, control the shield and receive remote scouting information. Every request must be verified by the
server.

## 12. Control devices

### 12.1 Portal Core

The Portal Core (the gate's core) is for configuration only: modules in slots, their settings, appearance, access and
diagnostics. It does not dial. (Changed by the owner on 2026-12-24; it used to offer complete basic control.) Its
screen looks like an inventory into which modules are moved.

### 12.2 Dialing Console

The block that was called Portal Controller. It stands apart from the gate, up to 16 blocks from its Core, paired with
a particular gate. It is a public and deliberately simple control: enter an address, dial, close, see the progress.
It saves no addresses and does not control the shield. Permissions of the gate still apply.

With a **Memory Module** in the Core the console also shows the last destinations dialed (**[Proposed]** 3,
configurable) for quick dialing. Everyone who can use the console sees them.

Check compatibility with wrench tools of other mods **[Unverified]**.

### 12.3 Portal Interface

An optional block placed in the gate's construction. It may provide external energy input, redstone communication, a
data interface, automation, external control and integration with other mods. Several interfaces work with the same
Portal Core and shared storages.

### 12.4 Portal Tablet

A portable personal device for wireless control of nearby gates. The advanced functions, the address book and the
shield among them, are here (or in a further interface), not in the Dialing Console. It must allow to:

- search for available gates nearby,
- choose one of several,
- enter a destination address,
- dial,
- close a connection,
- show the gate's state,
- show energy figures,
- show time limits,
- manage a personal address book,
- store access keys,
- send authentication requests,
- control the shield according to permissions,
- show results of scouting modules.

The range must be configurable and possibly extendable with upgrades. The tablet must not bypass the security rules of
the Portal Core.

### 12.5 AE2 integration

An optional integration with Applied Energistics 2: gate control inside the existing AE2 Wireless Terminal through a
separate tab or a compatible extension, with the functions of the Portal Tablet. Check the current AE2 API, remote
access and the Quantum Bridge **[Unverified]**. If a tab cannot be integrated directly, propose a compatible device
instead. AE2 must not be a mandatory dependency.

## 13. Visual configuration

### 13.1 Camouflage

On the Java loaders the borrowing and drawing of looks is Astra Fabrica's, which is therefore required. The Node and the
Console are also crafted from its Logic Board and Power Cell. There is no
second implementation; Astra Porta only remembers the unlit and lit look of each block (§13.2).

Every construction block must allow changing its look individually, on the principle of Elevator Mod: a player uses
another block on a construction block, which takes that look while keeping its physical identity and function, and
drops as the original construction block when mined.

Primarily full cube blocks are supported. Parts of a frame may use different materials. Use the textures of Minecraft
and of the active resource packs at run time; do not copy other people's textures into the distributed files.

### 13.2 Active and inactive look

Every construction block supports two independent visual states, Inactive Appearance and Active Appearance. The active
look may use another material, another colour or only a modified look of the original. No uniform symbol, light strip
or decorative frame may be required.

As far as technically possible **[Unverified]** support colour tinting, an emissive look, a configurable light level,
particles, transitions, activation of individual Portal Nodes and sounds.

Emissive rendering and a real light level are different features. Visual effects are mostly client side and must not
load the server needlessly.

### 13.3 Portal surface

The standard portal surface resembles an animated water surface, using the Minecraft water texture or the
corresponding assets of the active resource pack. Configurable: colour, transparency, animation, ripples and an
optional emissive look.

The surface must follow the irregular shape of the opening exactly. Prefer geometric rendering of the surface over
thousands of individually ticking portal blocks.

## 14. Scouting technology

### 14.1 Destination Scanner

An optional Portal Core upgrade that analyses the environment on the other side. **[Proposed]** it may report
obstacles, solid ground, fall danger, lava, water, fire, void, hostile entities and other dangers; later integrations
may add atmosphere, oxygen, radiation or temperature.

The basic technical collision check must not require this upgrade.

### 14.2 Portal Vision Module

An optional Portal Core upgrade showing the destination world live in the portal surface. Without it the portal shows
the water surface. With it the portal may show the real view into the remote dimension. Requirements:

- perspective matching the player's position,
- the actual shape of the opening,
- correct orientation of the remote view,
- limited render distance,
- configurable quality,
- can be disabled on client and server,
- security restrictions from the destination gate,
- fallback to the water surface when incompatible.

Render the remote world only when really needed. Recursive rendering of further portals is off by default.
Teleportation must not depend on this rendering. Examine similar technology, for example Immersive Portals, and shader
compatibility **[Unverified]**.

The Portal Vision Module is not required to complete the basic portal system.

## 15. Spaceships and other craft

Astra Porta does not build ships or aircraft. It has to let the craft that other mods provide fly or sail through a
gate that is large enough, as one object with its riders (the owner's clarification of 2026-12-24). No ship mod is a
dependency.

When a craft passes, its data, inventories, riders and orientation are preserved. It is not scaled; the whole of it
has to fit the destination opening and the space behind it, it never passes in part, and an active energy shield
stops all of it.

Craft that are entities go the way of other vehicles. A mod that keeps a ship as anything else than an entity is not
covered. **[Unverified]** for every particular mod until it has been run.

## 16. Performance and multiplayer

Performance is one of the project's main priorities.

- No independent ticking logic per frame block.
- No full geometry validation every tick.
- No needless duplicate data in all parts of a construction.
- An efficient representation of the passable area.
- Validate changes through events where possible.
- Minimise network traffic.
- Limit remote rendering.
- Use temporary chunk loading.
- Safe concurrent dialing.
- Prevent duplication of entities, energy and items.
- Prevent abuse of wireless requests.
- Limit spam of dialing and authentication requests.
- Provide diagnostics and operating metrics that can be profiled.

Server configuration must allow limiting gate size, number of active connections, number of loaded chunks, wireless
range, time limits, energy values, Transfer Rate, shield consumption, impact costs, remote rendering and other
potentially demanding features.

## 17. Configuration and data extensibility

The mod must not hard-code a progression specific to Universum. A modpack author must be able to adjust in particular
recipes, technology tiers, energy costs, capacities, distances of dimensions, pregenerated gates, structures, loot
tables, address fragments, puzzles, availability of upgrades, allowed entity types, size limits and visual settings.

Prefer standard Minecraft datapacks, resource packs and server configuration.

## 18. Stages

The stages are listed with their checkboxes in the [Roadmap](ROADMAP.md): research, portal foundation, wormhole
engine, control and security, visual customisation, world generation and exploration, advanced rendering and
integrations, additional platforms.

## 19. Testing

The required test scenarios are listed with their checkboxes in [Testing](TESTING.md). Prefer automated unit,
integration and performance tests. Do manual visual checks only where automation cannot reasonably replace them.

## 20. How to start

This document is a product specification, not a verified technical design against particular Minecraft APIs. Do not
start implementing all features at once. First:

1. examine the current state of the repository,
2. verify what Minecraft 26.3 and NeoForge can do,
3. identify dependencies and license limits,
4. split requirements into approved, proposed and technically unverified,
5. work out the architecture,
6. work out an implementation roadmap,
7. define the testing strategy,
8. identify critical technical prototypes,
9. record open questions and blockers.

The repository holds README.md, SPECIFICATION.md, ARCHITECTURE.md, ROADMAP.md, TESTING.md and a document of technical
decisions and open questions.

- Do not change approved game mechanics without the owner's explicit agreement.
- When a technical limit requires a change of the specification, describe the problem, the options and their
  consequences.
- Do not invent APIs that do not exist, or unconfirmed compatibility with external mods.
- Do not make external mods mandatory dependencies only for optional integrations.

The result of the first stage is a verified technical base, good project documentation and a realistic plan for
implementing Astra Porta.
