# Astra Porta

A standalone technology mod for Minecraft: configurable interdimensional gates, energy-hungry wormholes, exploration,
automation and security. It is inspired by the idea of star gates, with its own code, assets and mechanics, and does
not depend on Stargate Journey. It is made primarily for the Universum modpack and has to work in any other pack.

**Status:** playable first version on NeoForge, Fabric and Forge. Gate logic is covered by tests in a running server; screens and
rendering run in an unattended client but have not been looked at by a person yet. See the [Roadmap](docs/ROADMAP.md) for what is missing.

## Playing

1. Build a closed frame around an opening, standing or lying: one Portal Core and 8 Portal Nodes, the rest Portal
   Frame or Portal Interface. Corner blocks do not count. The smallest openings are 2x3 and 1x4.
2. Give the Core energy (any cable or generator of the pack). Using the Core opens its modules as an inventory, with
   pages for the look, access and state of the gate.
3. Place a Dialing Console within 16 blocks, use it, enter the 7-character address of another gate and dial. The
   connection goes one way, from the dialing gate to the destination. With a Memory Module in the Core the console
   offers the last destinations again.
4. A Portal Tablet does more: address book, shield and keys. The Core itself only configures. With AE2 installed, put the
   tablet into a Wireless Access Point to link it: within range of that access point it also controls the gates near
   the access point.
5. Addresses are found on scrolls, journals, crystals and fragments in chests, by fishing and by archaeology.
   Rare ruins in the overworld hold a complete gate, its console and a chest.
6. Use a full block on a frame block to borrow its look; glowstone dust in the other hand sets the look of the
   connected gate; sneaking with an empty hand restores it.

7. Capacitors, efficiency, shield, wireless, security, automation, vision and memory modules go into the Core's
   slots. The *Look* page sets water, tint, light and particles.
8. Ruins with round and pointed gates stand in the Nether and the End; some writings hide their address in a puzzle.
9. A pack keeps entity types out of gates with the entity type tag `astraporta:no_travel`; operators read server
   figures with `/astraporta stats`.
10. On 26.3 with Immersive Portals Reforged, NightLib and Architectury installed, a gate with a Portal Vision Module shows the destination in its
    opening. Tried only by the automated tests; nobody has looked at it yet. On Fabric the same
    works with Immersive Portals (Continued) installed.

## To check in a game

- The screens of the Core, the console and the tablet; their layout at large GUI scales.
- The water surface on standing and lying gates, small and large, seen from both sides and from far away.
- Borrowed block looks, inactive and active, including biome-tinted blocks.
- Dialing, passage, shield sparks and sounds as a player sees them, on a client connected to a server.
- Ruined gates found while exploring new terrain.
- Linking the tablet in an AE2 Wireless Access Point by hand.

## Development checks

Run from the repository root; add `-PminecraftVersion=26.4.1` for the other version.

```
gradlew.bat -p modules/astra-porta build :neoforge:runGameTestServer
gradlew.bat -p modules/astra-porta :neoforge:runGameTestServer -PwithAe2
gradlew.bat -p modules/astra-porta :neoforge:runClientSmoke
gradlew.bat -p modules/astra-porta :neoforge:runClientSmoke -PwithIpr
modules\astra-porta\fabric\gradlew.bat -p modules/astra-porta/fabric build runGameTestServer
modules\astra-porta\fabric\gradlew.bat -p modules/astra-porta/fabric runClientSmoke
modules\astra-porta\forge\gradlew.bat -p modules/astra-porta/forge runGameTestServer
modules\astra-porta\forge\gradlew.bat -p modules/astra-porta/forge runClientSmoke
```

The client smoke test opens the game, muted, plays by itself in a new world and writes `SMOKE PASSED` or `SMOKE FAILED` to the log.

| Document | What it holds |
| --- | --- |
| [Specification](docs/SPECIFICATION.md) | How the mod has to behave. |
| [Architecture](docs/ARCHITECTURE.md) | How the code is laid out, and what is proposed for it. |
| [Roadmap](docs/ROADMAP.md) | Stages of work, ticked off as they are done. |
| [Testing](docs/TESTING.md) | What has to be tested, and the strategy. |
| [Decisions and open questions](docs/DECISIONS.md) | What was decided, what was verified, what is still open. |

## Platforms

| Platform | Folder | State |
| --- | --- | --- |
| Minecraft 26.3, NeoForge (primary) | `neoforge/` | first version |
| Minecraft 26.4.1, NeoForge (secondary) | `neoforge/` | first version; NeoForge for it is in beta |
| Minecraft 26.3 and 26.4.1, Fabric | `fabric/` | same game tests and client smoke test; no AE2 link; view through gates with Immersive Portals |
| Minecraft 26.3 and 26.4.1, Forge | `forge/` | same game tests and client smoke test; no AE2 link, no view through gates |
| Horizon (Rust, later) | `rust/` | partial; tried on a headless server with a scripted player; its looks never checked in a client |
| Sunrise (Rust, a Horizon fork, later) | - | kept in mind, not implemented |

`core/` holds the rules in plain Java, `common/` the Minecraft code every mod loader shares. The mod id is `astraporta` everywhere; worlds save it, so it
must not change once something is released. Java and Rust share no code, only behaviour, data formats and the cases in `scenarios/`.
The project uses the [MIT license](LICENSE).

## Java

Run from the repository root with JDK 25 available. It is a Gradle build of its own, like Additum's.

```powershell
.\gradlew.bat -p modules/astra-porta build
.\gradlew.bat -p modules/astra-porta '-PminecraftVersion=26.4.1' build
```

| Minecraft | NeoForge | Jar |
| --- | --- | --- |
| 26.3 (default) | 26.3.0.119 | `neoforge/build/mc26.3/libs/` |
| 26.4.1 | 26.4.1.5-beta | `neoforge/build/mc26.4.1/libs/` |

The versions are listed in `build.gradle`. Where an API differs between them, put the file under
`src/minecraft/<version>/` beside `src/main/`; only the selected folder is compiled.

### Fabric

`fabric/` is a build of its own with its own Gradle wrapper, because Fabric Loom needs a newer Gradle than the root.
It needs Fabric API; cables power gates through Team Reborn Energy (MIT), which is shipped inside the jar. Settings
are in `config/astraporta.properties`, read when a server starts. The jar is in `fabric/build/mc<version>/libs/`.

### Forge

`forge/` is a build of its own too. Its launcher runs on Java 8, which the Gradle toolchain resolver downloads when
none is installed. Forge energy is counted in `int`: a gate that holds more reports the largest `int`, one less while
it still has room. Settings are in the server configuration of the world. The jar is in
`forge/build/mc<version>/libs/`; the tests build into `build/mc<version>-test/`, so they never reach that jar.

### Adding a mod loader

A loader gets a folder beside `neoforge/`. It compiles the sources of `core/` and `common/` with its own build plugin,
calls `AstraPorta.init` with its own `Platform` and `Setup.register` with its own `Registrar`, and runs the shared
game tests through `TestLoader`. What `common/` needs from a loader is added to `Platform`.

## Horizon (Rust)

A Horizon mod is built against one exact build of the game. `rust/horizon-mod.toml` pins it:

| Minecraft | `horizon` | `mixins` |
| --- | --- | --- |
| 26.4.1 (pinned) | `fe2aeab55844548807f4d4569ef6d4eae54906b1` | `4b21053b491513f3991272cca1898e39889de06c` |
| 26.3 | `c666da0ce8ba97d5542e9d321d40f9df10455e29` | `4b21053b491513f3991272cca1898e39889de06c` |

For another build change `game`, `horizon` and `mixins` together. Install the tool from the same commit, once, from the repository root; the mods of the repository share it:

```powershell
cargo install --locked --git https://github.com/horizon-rust/horizon --rev <horizon> --root .local-artifacts/tools/horizon cargo-horizon-mod
```

Then in `rust/`:

```powershell
$tool = "$(git rev-parse --show-toplevel)/.local-artifacts/tools/horizon/bin/cargo-horizon-mod.exe"
& $tool horizon-mod check   # fetches and verifies the signed SDK into .horizon/sdk/
cargo test
& $tool horizon-mod build   # target/horizon-mod/astraporta.hmod
```

`rust/` has no `rust-toolchain.toml` on purpose: the pinned SDK chooses the toolchain.

The Horizon mod has the three gate blocks, the Interface, access cards, dialing and passage, owners, keys, the shield, the capacitors, input,
efficiency, shield and range upgrades, the wireless module, the Destination Scanner and the Security Module with its log. Ruins with writings are found in the world, and the reserved destinations they tell of, from data packs, are built when someone
comes or dials. The server's costs, limits and capacities are in `config/astraporta-server.toml`. A mined Core keeps its address, energy and upgrades. Using a Core opens its modules as a chest window: a click on a module takes it
out, a click on a module in the inventory puts it in; an upgrade can also be used on the Core, or removed with
`/astraporta remove <core> <upgrade>`. The other settings, the console and the tablet are the game's own dialogs. Connected gates light up;
their openings fill with water in the gate's colour; gate blocks
can be camouflaged as other blocks. The surface can glow or not, change its opacity, wave speed and ripples,
and tint the lit blocks. With the automation module a command block beside an Interface dials and closes. There is no
view through a gate. It was tried on a headless server with a scripted player; a game client was only run to see that
it draws the surface without errors, and nobody has looked at the picture.
