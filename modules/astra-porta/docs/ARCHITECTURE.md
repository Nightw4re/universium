# Architecture

## What exists

| Folder | Contents |
| --- | --- |
| `core/` | Rules in plain Java without Minecraft: geometry and passage, addresses, energy and costs, connection life and reservations, permissions and keys. Unit tests. |
| `common/` | The mod against vanilla Minecraft: blocks, the gate registry (saved data), connections, chunk tickets, passage, device requests, items, registration, settings, data-pack readers, reserved gates, screen and renderers; the game tests and the client smoke test in `src/gametest`. Entry `AstraPorta.init(Platform)`. |
| `neoforge/` | Registrar, configuration file, energy capability, payloads, events. Compiles the sources of `core/` and `common/` into one jar. |
| `fabric/` | The same for Fabric; a Gradle build of its own. |
| `forge/` | The same for Forge; a Gradle build of its own. |
| `rust/` | First slice of the Horizon mod, pinned to one game build: a port of the rules in `src/rules`, the gates in `src/gates.rs`, the game behind them in `src/lib.rs`. |
| `scenarios/` | Cases of the rules that both the Java and the Rust tests read. |

A Core block holds only the id of its gate; energy, keys and upgrades live in the server registry, and the item of a
mined Core carries the id and a generation number, so that copies get nothing. Connections are never saved, so a restart
closes all of them.

The sections below were written before the implementation as the plan for it; where they differ, the code and
[Decisions](DECISIONS.md) hold.

## Proposed layers

| Layer | Depends on | Holds |
| --- | --- | --- |
| `core/` (new) | plain Java | rules: geometry, addresses, energy accounting, connection states, fit and position maths, permissions |
| `common/` | `core/`, vanilla | blocks, block entities, registry storage, teleportation, commands and screens |
| `neoforge/` | `common/` | registration, energy capability, chunk tickets, networking, configuration, events |

**Java and Rust behave the same** (§2). A change of behaviour is not finished until both have it, or until what one
of them cannot do is recorded in [Decisions](DECISIONS.md). Java loaders and versions share `core/` and `common/`;
Rust shares no code with them, only the specification and `scenarios/`, and keeps its own copies of assets and data.

`core/` has no Minecraft imports. That is what lets its rules be tested quickly and be written a second time in Rust
against the same test cases (§2).

## Proposed modules inside them

One package per concern of §2: `geometry`, `identity`, `address`, `energy`, `connection`, `teleport`, `security`,
`wireless`, `render`, `storage`, `worldgen`, `integration`, `platform`.

## Proposed central decisions

- **One owner per gate.** The Core's block entity is the only ticking part. Frames and nodes notify it of changes.
- **Server-side gate record.** A saved data registry keyed by UUID holds identity, address, location, energy,
  inventory and keys. The Core item carries only the UUID and a placement generation, so copying the item cannot
  copy the contents (§4.1).
- **Geometry as a plane mask.** A validated gate is a plane, an origin and a bit mask of the opening. Frame cells may
  touch by edge or corner; the opening is flood-filled by edges only, so a diagonal frame does not leak (§3.2).
- **Events, not ticks.** Block changes in or around a gate mark it for revalidation (§3.3, §16).
- **One connection manager** on the server reserves both gates atomically and drives the state machine (§7.2, §7.3).
- **Energy as `long`** in the gate record, with a narrow adapter to the loader's energy API (§8.5).
- **Integrations** live behind small interfaces and load only when the other mod is present (§2).

## Data formats

Modpack data (dimension distances, pregenerated gates, puzzles, loot) goes into datapacks as versioned JSON, so the
Java and Rust implementations can read the same files. Server limits go into the server configuration (§16, §17).

## Critical prototypes

1. Gate geometry on irregular and diagonal frames, including huge ones (§3).
2. Cross-dimension teleportation of players, passengers and projectiles without loss or duplication (§9).
3. Core identity through mining, placing and copying (§4.1).
4. Dialing a destination that is not generated yet (§6.1).
5. Rendering one water surface over an irregular opening (§13.3).
6. The shield repelling fast projectiles before they enter (§10.4).
