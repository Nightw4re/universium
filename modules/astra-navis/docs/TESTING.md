# Testing

`cargo test` in `rust/` checks the physics prototype: a body of blocks falls, comes to rest on the ground, and the same
start gives the same result on one machine. The Java side has no tests yet; it is only built.

- Rules in `core/` get unit tests.
- Behaviour in the game gets game tests shared by the loaders, as in Astra Porta.
- Cases both Java and Rust have to pass go to `scenarios/`.
