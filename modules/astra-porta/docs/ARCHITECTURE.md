# Architecture

## What exists

| Folder | Contents |
| --- | --- |
| `common/` | Java shared by mod loaders, compiled against vanilla Minecraft only. Entry `AstraPorta.init(Platform)`. |
| `neoforge/` | NeoForge entry point. Compiles the sources of `common/` into its jar. |
| `rust/` | Horizon mod on `horizon-mod-api`, pinned to one game build. |

Everything below is a **proposal**, to be confirmed by the stage 0 prototypes ([Roadmap](ROADMAP.md)).

## Proposed layers

| Layer | Depends on | Holds |
| --- | --- | --- |
| `core/` (new) | plain Java | rules: geometry, addresses, energy accounting, connection states, fit and position maths, permissions |
| `common/` | `core/`, vanilla | blocks, block entities, registry storage, teleportation, commands and screens |
| `neoforge/` | `common/` | registration, energy capability, chunk tickets, networking, configuration, events |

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
