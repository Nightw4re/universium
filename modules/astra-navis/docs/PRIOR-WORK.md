# Prior work

Looked at on 2026-12-24 from the repositories' sources and licence files. No code or assets of the ship mods are in this module. Rapier is used as a dependency of the Horizon mod; a released
build that contains it has to ship its Apache-2.0 licence text.

| Project | Licence | What matters here |
| --- | --- | --- |
| [Valkyrien Skies 2](https://github.com/ValkyrienSkies/Valkyrien-Skies-2) | LGPL-3.0 | The Minecraft side of moving ships. The physics is not in it: it depends on VS Core and Krunch. |
| VS Core and Krunch | closed source, according to the port below | The physics. The VS Core `api` and `impl` POMs name no licence. |
| [Eureka](https://github.com/ValkyrienSkies/Eureka) | Apache-2.0 | Ship modules on top of Valkyrien Skies: helm, engine, balloon, floater, ballast, anchor, ship control. Written in Kotlin against the VS Core API. |
| [Unofficial VS + Eureka port](https://github.com/BalloonKoala/valkyrien-skies-eureka-port) | LGPL-3.0, Apache-2.0 parts | Fabric 26.3 only. Adds cannons, wiring, a detacher and an assembly preview. Needs a jar of VS Core and Krunch cut out of the official release, which is not in its source. |
| [Sable](https://github.com/ryanhcode/sable) | PolyForm Shield 1.0.0 | Moving block structures with Rapier. The licence does not allow using it to provide a product that competes with it. Looked at for Minecraft 1.21.1. |
| [Rapier](https://github.com/dimforge/rapier) | Apache-2.0 | Physics engine in Rust. |
| [Jolt Physics](https://github.com/jrouwe/JoltPhysics) | MIT | Physics engine in C++. |

## Breathing in space

For ideas only; nothing is taken from them.

| Mod | Licence | What matters here |
| --- | --- | --- |
| [Ad Astra](https://github.com/terrarium-earth/Ad-Astra) | Terrarium License v1: code MIT, everything else all rights reserved | An oxygen distributor fills a sealed room by flood fill up to a block limit; an `OxygenApi` answers whether a place has oxygen. Latest branch looked at: 1.21.1. |
| [Stellaris](https://github.com/st0x0ef/stellaris) | CC BY-NC-SA 4.0 | An oxygen distributor, tanks and space suits. Latest release branches: 1.21. Its licence forbids commercial use and requires the same licence for adaptations, so no code of it goes into this MIT mod. |

## What follows

- Krunch cannot be put into this repository, and these sources give no way to use it on Rust, or on NeoForge or
  Forge for 26.3 and 26.4.1. Valkyrien Skies 2 itself has a Forge build for 1.20.1.
- Eureka can be used as a model for ship modules, or parts of it ported with its Apache-2.0 notices. It does not
  compile without the VS Core API.
- Copying LGPL-3.0 code of Valkyrien Skies into this module would put those files under LGPL-3.0 beside the MIT ones.

## Choices

| | What it gives | What it costs |
| --- | --- | --- |
| A: an add-on that needs the port installed beside it | Physics and modules soonest. | Fabric 26.3 only; no 26.4.1, NeoForge, Forge or Rust; depends on a closed physics core. |
| B (chosen): an own ship layer on Rapier, with Eureka as the model for modules | Can reach every required platform. | Much more work. A Horizon mod with Rapier builds. A Java native binding has not been tried. |

The first step for B is a small prototype: one rigid body of blocks moving on one Java loader and on Horizon.
