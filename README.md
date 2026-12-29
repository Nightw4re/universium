# Universium

Universium is a Minecraft mod monorepo. The same Gradle project builds WebCraft Core and Essentials for Minecraft 1.21.1, 26.1.2 and 26.4.1. WebCraft Core includes the client-only Exporter.

[Additum](modules/additum/README.md) is a separate MIT mod for Minecraft 26.3 with its own Gradle build in the module folder.

[Astra Fabrica](modules/astra-fabrica/README.md) is a separate MIT mod with utility blocks for power and air, for Minecraft 26.3 and 26.4.1; Astra Navis needs it.

[Astra Navis](modules/astra-navis/README.md) is a separate MIT mod about flying ships for Minecraft 26.3 and 26.4.1 and for Rust. Ship physics and modules work outside the game; nothing is playable yet.

## Minecraft build targets

Run these commands from the same checkout with the Gradle 9.2.1 wrapper. Install JDK 21 and JDK 25 so Gradle can select the toolchain for each target.

| Minecraft | NeoForge | Java | Build outputs in each module |
| --- | --- | --- | --- |
| 1.21.1 (default) | 21.1.230 | 21 | `build/libs/` |
| 26.1.2 | 26.1.2.130 | 25 | `build/mc26.1.2/libs/` |
| 26.4.1 | 26.4.1.5-beta | 25 | `build/mc26.4.1/libs/` (no FTB Quests integration: FTB has no 26.4 release) |

```powershell
.\gradlew.bat '-PminecraftVersion=1.21.1' :webcraft-core:assemble :webcraft-essentials:assemble
.\gradlew.bat '-PminecraftVersion=26.1.2' :webcraft-core:assemble :webcraft-essentials:assemble
```

The commands above build for NeoForge. Minecraft 26.4.1 also has Fabric and Forge builds of both WebCraft mods. Each is a separate Gradle build in its own folder, with its own wrapper, and needs JDK 25 to run Gradle:

```powershell
cd modules\webcraft\fabric   # or modules\webcraft\forge
$env:JAVA_HOME = '<path to a JDK 25>'
.\gradlew.bat build
```

The JARs are in `webcraft-core/build/mc26.4.1/libs/` and `webcraft-essentials/build/mc26.4.1/libs/` inside that folder. See [mod loaders](modules/webcraft/README.md#mod-loaders) for what differs between them.

Shared Java sources and resources live in `src/main/`. Files that depend on a particular Minecraft or NeoForge API live under `src/minecraft/<version>/`. Gradle adds only the selected directory. For an installed CurseForge instance, the [export launcher](modules/webcraft/exports.md#run-a-curseforge-export-from-the-command-line) selects the build target from the profile.

| Task | Start here |
| --- | --- |
| Repository rules and verification scope | [AGENTS.md](AGENTS.md) |
| Coding, Gradle, Git and hosted workflows | [Development guide](AI.md) |
| Local mod builds, changelogs and CurseForge publication | [Release guide](docs/releases.md) |
| WebCraft server, add-ons, API contracts, export pipeline and static client | [WebCraft index](modules/webcraft/README.md) |
| Additum: armor, pets and blocks from JSON and `.glb` | [Additum](modules/additum/README.md) |
| Astra Fabrica: blocks for power and air | [Astra Fabrica](modules/astra-fabrica/README.md) |
| Astra Navis: flying ships, specification and open questions | [Astra Navis](modules/astra-navis/README.md) |
| Astra Porta: a mod for NeoForge and for Horizon (Rust), with its own builds | [Astra Porta](modules/astra-porta/README.md) |
| Maintain or measure documentation | [Documentation maintenance](docs/documentation.md) |
| Original bridge direction and Marketplace prototype | [Historical references](docs/documentation.md#historical-references) |

## License

The WebCraft Core and WebCraft Essentials distributions for Minecraft 26.1.2 and 26.4.1 use the [MIT License](licenses/WebCraft-MIT.txt). The Minecraft 1.21.1 distributions retain the [existing license notice](LICENSE). Bundled third-party components retain their respective licenses and notices.
