# Testing

- `cargo test` in `rust/` checks the physics and every module kind.
- `gradlew -p modules/astra-navis :core:test` checks that Java reaches them, with the library taken from the
  resources as the game takes it.
- Checked once by hand, on 2026-12-24: a server built with `horizon-launcher native-build rust --server-output <folder>`
  loaded the mod and ran the physics. The check code is not kept in the mod.
- `gradlew -p modules/astra-navis :neoforge:runGameTestServer` puts ships together, flies one and sets it down in a
  running server. That server leaves out the dimensions of data packs, so the test resources add the shipyard to its
  preset.
- `gradlew -p modules/astra-navis :neoforge:runClientSmoke` plays a muted client once: it builds a ship, sits down,
  flies, walks the deck of the moving ship, leaves the world and opens it again, takes screenshots into `neoforge/run/screenshots` and writes
  `SMOKE PASSED` or `SMOKE FAILED` to the log.
- Fabric and Forge run the same game tests and client smoke: `runGameTestServer` and `runClientSmoke` of
  `modules/astra-navis/fabric` and `modules/astra-navis/forge`. All three loaders passed both on 26.3 and 26.4.1 on
  2026-12-25. None of this was run on a dedicated server or with more than one player.
