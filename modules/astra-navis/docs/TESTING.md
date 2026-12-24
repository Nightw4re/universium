# Testing

- `cargo test` in `rust/` checks the physics and every module kind.
- `gradlew -p modules/astra-navis :core:test` checks that Java reaches them, with the library taken from the
  resources as the game takes it.
- Checked once by hand, on 2026-12-24: a server built with `horizon-launcher native-build rust --server-output <folder>`
  loaded the mod and ran the physics. The check code is not kept in the mod.
- Behaviour in the game gets game tests shared by the loaders, as in Astra Porta.
