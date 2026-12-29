# Roadmap

## Open points

- "No room at" is also what a ship above the build height says; give it a message of its own.
- Forge logs that `astranavis.mixins.json` lacks `minVersion`.
- A dry "Sit" client run once stood 2 blocks off after rejoining; likely the 2 block tolerance of `bring()`, not proven.
  The role is gone, and the game test does not check that the player stays put.
- What [Ships](SHIPS.md) lists as not done, Horizon not connected among it.

## Stages

What is open for 1.1.0 is in [Assignment](ASSIGNMENT-1.1.md). The order below is a proposal.

- [x] Repository skeleton for NeoForge, Fabric, Forge and Horizon
- [x] Physics and modules outside the game, reached from Rust and from Java
- [x] One jar for every system: the rules reach Java as WebAssembly
- [ ] Decide how a moving ship is represented
- [ ] Assemble a ship from blocks and move it; a player can stand on it
- [ ] Engines and steering
- [ ] Cargo
- [ ] Space and travel between planets
- [ ] Oxygen: sealed rooms, containment shields, dimensions without air, under water
- [ ] Gyroscopes and stabilisation; handling and energy that depend on the size of a ship
- [ ] [Large ships](LARGE-SHIPS.md): hundreds of thousands of blocks
- [ ] Shields
- [ ] Weapons
- [ ] Game tests and a client smoke test on every loader
