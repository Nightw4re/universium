# Testing

## Strategy

- Rules in plain code are covered by unit tests with no game running.
- What needs the game is covered by NeoForge tests in a loaded environment and by game tests.
- Performance is measured with repeatable load tests, before and after a change to a hot path.
- Manual visual checks only where automation cannot reasonably replace them.
- Scenarios are written so that the Rust implementation can run the same cases later.

Every change of behaviour comes with a test. A box is ticked when an automated test covers it and passes.

## Present

- [x] The mod loads on NeoForge 26.3 and 26.4.1
- [x] Rules in `core/`: unit tests
- [x] Gates built and used in a running server: game tests (`:neoforge:runGameTestServer`), on 26.3 and 26.4.1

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
- [ ] Damage to an active construction
- [x] Corner blocks are ignored

## Identity

- [x] Generating unique addresses
- [x] Address collisions
- [ ] Server restart
- [x] Mining and replacing the Core
- [x] Keeping energy and upgrades
- [x] Attempt to duplicate an identity
- [ ] Moving a gate between dimensions

## Energy

- [x] Activation cost
- [ ] Running cost
- [x] Transfer of 50 %
- [ ] Changed Transfer Rate
- [ ] Full destination storage
- [x] Empty destination gate
- [ ] Origin gate running out
- [x] Separate shield storage
- [x] No external extraction
- [ ] Large energy values
- [ ] Protection against energy exploits

## Connections

- [x] Concurrent dialing
- [ ] Time taken per dialed character
- [x] Both gates free right after closing
- [x] Busy destination
- [ ] Loading failure
- [x] Automatic closing
- [x] Maximum connection length
- [x] Reset of the idle time
- [x] Closing from the origin side
- [x] Refusing to close from the destination side before a player passed
- [x] Allowing to close after a real player passed
- [x] Projectiles, items and NPCs do not unlock closing
- [ ] Restart during an active connection

## Teleportation

- [x] Within one dimension
- [x] Between dimensions
- [x] Different gate sizes
- [ ] Different gate shapes
- [ ] Entity size preserved
- [x] Relative position from the bottom edge
- [ ] Entry from both physical sides
- [ ] Free passage through the exit surface
- [x] Invalid exit position
- [x] Passengers
- [x] Projectiles
- [ ] Player disconnecting during teleportation
- [ ] No loss and no duplication

## Shields and authentication

- [x] Projection only on the entry side
- [ ] Running cost
- [x] Impact cost
- [ ] Repelling different kinds of entities
- [ ] Shield energy running out
- [x] Valid security key
- [x] Invalid key
- [x] Revoked key
- [x] Global deactivation
- [x] A stranger's entity passing after deactivation
- [x] Deactivation independent of the key sender passing

## Generation and exploration

- [x] Dialing a destination not generated yet
- [ ] Generation failure
- [x] Taking over a reserved address
- [x] No regeneration of a destroyed gate
- [ ] Addresses from loot tables
- [x] Completing address fragments

## Performance

- [ ] Large constructions
- [ ] Many inactive gates
- [ ] Several active connections
- [ ] Many entities passing
- [ ] Frequent construction changes
- [ ] Chunk loading and releasing
- [ ] Network traffic
- [ ] Memory use
