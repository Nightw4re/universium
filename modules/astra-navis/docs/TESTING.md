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
  2026-12-25.
- 2026-12-26, after the space dimension was removed: game tests passed on all three loaders on 26.3 and 26.4.1, the
  NeoForge client smoke on 26.3. The tests put an empty `astramundis:space` in their own data. The two-player smoke of
  `runJoin` was changed to leave space out and has not been run since. The flight with Astra Mundis is tested there
  (`-PwithNavis`).
- Two players on a dedicated server, NeoForge 26.3: start the server with the built jar, listening on 127.0.0.1 with
  both players as operators, then `gradlew -p modules/astra-navis :neoforge:runJoin -Prole=Pilot` and, once it sits at
  the helm, `-Prole=Watcher`. The pilot builds a small ship and flies it to space and back; the watcher stands and walks
  on it, and sees their air and warmth go in space. Both write `SMOKE PASSED` or `SMOKE FAILED`. On the way the pilot shoots a block off
  a second ship, and the watcher sees it go.
- A large ship on the same server: with a saved world that holds one, `-Prole=Big "-Pship=x y z"` joins, takes the helm
  and flies. Tried with 250,884 blocks. A restart of the server is not covered, and no other loader or version was
  tried on a server.
- Leaving and coming back: `-Prole=Captain -Pname=Captain` builds and flies, while a guest joins twice with
  `-Pname=Guest` and the roles `Board` and `Rejoin`, to see that a real client is carried on a ship it comes back to.
  What the server decides (the place on the deck, the seat, the respawn once the ship is gone) is a game test.

Build and test [Astra Fabrica](../../astra-fabrica/README.md) first: Navis takes its jar and does not start without it.

Put a new check in a game test or a Rust or JUnit test where it can be one: they run headless in about two minutes. Keep
a client run for what only a client shows: drawing, keys, screens, the camera and movement on a moving deck.
