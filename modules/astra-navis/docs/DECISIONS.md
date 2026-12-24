# Decisions and open questions

## Decisions

| Date | Decision | Why |
| --- | --- | --- |
| 2026-12-24 | A module of the Universium monorepo, named Astra Navis. | The owner proposed both. |
| 2026-12-24 | Java 26.3 and 26.4.1, and Rust. | Owner. |
| 2026-12-24 | NeoForge, Fabric and Forge; mod id `astranavis`; MIT license; Horizon for Rust. | Follows Astra Porta; the owner can change it. |
| 2026-12-24 | An own ship layer on Rapier, with Eureka as the model for ship modules. | Owner chose option B of [Prior work](PRIOR-WORK.md). |

## Open questions

1. **How is a moving ship represented?** For example blocks kept in a hidden region and drawn where the ship is, or an
   entity that holds its blocks. It decides collisions, standing on deck, machines from other mods and saving.
2. **How does Java reach Rapier?** Rust can use it directly; Java needs a native binding, built for each operating
   system. How Java and Rust stay equivalent without shared code is open too.
3. **Can Horizon carry the chosen design?** A mod that uses Rapier 0.36.1 builds for Horizon `fe2aeab`. Running it in a
   server, and drawing and standing on a moving ship, have not been tried.
4. **Where are planets and space?** Own dimensions, or those of other mods.
5. **Any link to Astra Porta?** For example ships passing through gates.
6. **Which platform comes first?**
