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

## Geometry

- [ ] Rectangular gates
- [ ] Diagonal frame
- [ ] Irregular shapes
- [ ] All three orientations
- [ ] Open constructions
- [ ] More than one Portal Core
- [ ] Wrong number of Portal Nodes
- [ ] Obstacles
- [ ] Limits exceeded
- [ ] Damage to an active construction
- [ ] Corner blocks are ignored

## Identity

- [ ] Generating unique addresses
- [ ] Address collisions
- [ ] Server restart
- [ ] Mining and replacing the Core
- [ ] Keeping energy and upgrades
- [ ] Attempt to duplicate an identity
- [ ] Moving a gate between dimensions

## Energy

- [ ] Activation cost
- [ ] Running cost
- [ ] Transfer of 50 %
- [ ] Changed Transfer Rate
- [ ] Full destination storage
- [ ] Empty destination gate
- [ ] Origin gate running out
- [ ] Separate shield storage
- [ ] No external extraction
- [ ] Large energy values
- [ ] Protection against energy exploits

## Connections

- [ ] Concurrent dialing
- [ ] Time taken per dialed character
- [ ] Both gates free right after closing
- [ ] Busy destination
- [ ] Loading failure
- [ ] Automatic closing
- [ ] Maximum connection length
- [ ] Reset of the idle time
- [ ] Closing from the origin side
- [ ] Refusing to close from the destination side before a player passed
- [ ] Allowing to close after a real player passed
- [ ] Projectiles, items and NPCs do not unlock closing
- [ ] Restart during an active connection

## Teleportation

- [ ] Within one dimension
- [ ] Between dimensions
- [ ] Different gate sizes
- [ ] Different gate shapes
- [ ] Entity size preserved
- [ ] Relative position from the bottom edge
- [ ] Entry from both physical sides
- [ ] Free passage through the exit surface
- [ ] Invalid exit position
- [ ] Passengers
- [ ] Projectiles
- [ ] Player disconnecting during teleportation
- [ ] No loss and no duplication

## Shields and authentication

- [ ] Projection only on the entry side
- [ ] Running cost
- [ ] Impact cost
- [ ] Repelling different kinds of entities
- [ ] Shield energy running out
- [ ] Valid security key
- [ ] Invalid key
- [ ] Revoked key
- [ ] Global deactivation
- [ ] A stranger's entity passing after deactivation
- [ ] Deactivation independent of the key sender passing

## Generation and exploration

- [ ] Dialing a destination not generated yet
- [ ] Generation failure
- [ ] Taking over a reserved address
- [ ] No regeneration of a destroyed gate
- [ ] Addresses from loot tables
- [ ] Completing address fragments

## Performance

- [ ] Large constructions
- [ ] Many inactive gates
- [ ] Several active connections
- [ ] Many entities passing
- [ ] Frequent construction changes
- [ ] Chunk loading and releasing
- [ ] Network traffic
- [ ] Memory use
