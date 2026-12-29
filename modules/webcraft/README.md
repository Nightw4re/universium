# WebCraft

WebCraft exposes Minecraft server data over HTTP and WebSocket on the same port. The [build targets](../../README.md#minecraft-build-targets) support Minecraft 1.21.1, 26.1.2 and 26.4.1. `smoke/server-smoke.py` starts an installed server with the built JARs and exercises the API. Other server mods can impose their own client requirements.

| Mod | Purpose | Gradle project | NeoForge mod ID | Entries for `enabledModules` |
| --- | --- | --- | --- | --- |
| [WebCraft](core) | HTTP, WebSocket, authentication, Java API and the [client-only Exporter](exports.md) | `:webcraft-core` | `webcraft_core` | Listener and route policies |
| [WebCraft Essentials](essentials) | Server metrics, players, advancements, account linking, equipment, catalogs, designs, mod attribution, and optional [FTB Quests](api.md#ftb-quests) | `:webcraft-essentials` | `webcraft_essentials` | `webcraft_equipment:equipment`<br>`webcraft_catalog:items`, `webcraft_catalog:recipes`, `webcraft_catalog:tooltips`<br>`webcraft_designs:banners`, `webcraft_designs:armor`<br>`webcraft_quests:quests` |

The [reference frontend](frontend/README.md) is an independent web client.

## Mod loaders

Minecraft 26.4.1 has NeoForge, Fabric and Forge builds; earlier versions have NeoForge only. The HTTP API, the configuration file names and the export archive are the same.

| | NeoForge | Fabric | Forge |
| --- | --- | --- | --- |
| Needs installed | nothing else | Fabric API | nothing else |
| Server settings | `config/`, a world's `syncedconfig/` overrides | `config/`, a world's `syncedconfig/` overrides | `config/`; a world's `serverconfig/` supplies instance settings and `worldStartTimestamp` only |
| Machine recipes from JEI | yes | yes | no, JEI has no Forge build |
| Custom armor models of other mods in exports | yes | no | yes |

The Fabric and Forge JARs contain [Forge Config API Port](https://github.com/Fuzss/forgeconfigapiport) (MPL-2.0, unmodified; its sources are at that link), which provides the configuration classes. The Fabric JAR also contains Apache Maven Artifact (Apache-2.0). They compile the NeoForge sources: `loader/shim` stands in for the NeoForge classes those sources name, and `fabric/` or `forge/` connects it to the loader. An add-on outside NeoForge uses the same API classes. `RegisterWebCraftModulesEvent` arrives on the add-on's own bus, `com.universium.webcraft.loader.fml.ModList.get().getModContainerById("<id>").orElseThrow().modBus()`; the other API events arrive on `com.universium.webcraft.loader.neoforge.common.NeoForge.EVENT_BUS`. Register during the add-on's initialization, after calling `com.universium.webcraft.fabric.WebCraftFabric.initialize()` on Fabric.

To check a server, install it in an empty folder, accept the EULA there and run `smoke/server-smoke.py --server <folder> --jar <core> --jar <essentials> -- java ... nogui`. It deletes that folder's world, configuration and mods. Files in `<folder>/loader-mods/` are installed with them, which is where Fabric API goes. `--previews <previews.zip>` also checks the routes that need a client export.

For an automatic client export from a development run, add `-PautomaticExport` to `gradlew :webcraft-core:runClient` in `fabric/` (with `-PwithJei` to install JEI) or `forge/`.

## Documentation

### [Server setup and operation](server.md)

- <a name="install-on-a-dedicated-server"></a>[Install on a dedicated server](server.md#install-on-a-dedicated-server)
  - <a name="reload-webcraft-on-a-running-server"></a>[Reload WebCraft on a running server](server.md#reload-webcraft-on-a-running-server)
- <a name="enable-http-in-singleplayer"></a>[Enable HTTP in singleplayer](server.md#enable-http-in-singleplayer)
- <a name="upgrade-a-previous-preview-installation"></a>[Upgrade a previous preview installation](server.md#upgrade-a-previous-preview-installation)
- <a name="wings-and-https"></a>[Wings and HTTPS](server.md#wings-and-https)
- <a name="api-transports"></a>[API transports](server.md#api-transports)

### [WebCraft API contracts](api.md)

- <a name="account-linking"></a>[Account linking](api.md#account-linking)
  - <a name="capycraft-backend-integration"></a>[CapyCraft backend integration](api.md#capycraft-backend-integration)
- <a name="websocket-v1"></a>[WebSocket v1](api.md#websocket-v1)
  - <a name="delta-updates"></a>[Delta updates](api.md#delta-updates)
- <a name="rest-v1"></a>[REST v1](api.md#rest-v1)
  - <a name="server-information"></a>[Server information](api.md#server-information)
  - <a name="server-status-and-polling"></a>[Server status and polling](api.md#server-status-and-polling)
  - <a name="player-history"></a>[Player history](api.md#player-history)
  - <a name="online-players-and-player-roster"></a>[Online players and player roster](api.md#online-players-and-player-roster)
  - <a name="advancements"></a>[Advancements](api.md#advancements)
  - <a name="mod-attribution-inventory"></a>[Mod attribution inventory](api.md#mod-attribution-inventory)
  - <a name="ftb-quests"></a>[FTB Quests](api.md#ftb-quests)
  - <a name="module-discovery-and-routes"></a>[Module discovery and routes](api.md#module-discovery-and-routes)
- <a name="add-on-api"></a>[Add-on API](api.md#add-on-api)
- [Asynchronous operations](api.md#asynchronous-operations)

### [Preview and Ponder exports](exports.md)

- <a name="export-inventory-previews"></a>[Export inventory previews](exports.md#export-inventory-previews)
  - <a name="static-preview-atlases"></a>[Static preview atlases](exports.md#static-preview-atlases)
  - <a name="run-a-curseforge-export-from-the-command-line"></a>[Run a CurseForge export from the command line](exports.md#run-a-curseforge-export-from-the-command-line)
- <a name="export-ponder-scenes"></a>[Export Ponder scenes](exports.md#export-ponder-scenes)
  - <a name="export-legacy-ponder-frames"></a>[Export legacy Ponder frames](exports.md#export-legacy-ponder-frames)
  - <a name="export-ponder-definitions"></a>[Export Ponder definitions](exports.md#export-ponder-definitions)
- <a name="ponder-scene-api"></a>For integrations that used the former Ponder server API, [import the client-exported ZIP](exports.md#export-ponder-scenes).

### [Catalog and design data](catalog.md)

- <a name="item-data-feeds"></a>[Item data feeds](catalog.md#item-data-feeds)
  - <a name="bundled-catalog-documents"></a>[Bundled catalog documents](catalog.md#bundled-catalog-documents)
  - <a name="compact-recipe-documents"></a>[Compact recipe documents](catalog.md#compact-recipe-documents)
- <a name="banner-and-armor-design-data"></a>[Banner and armor design data](catalog.md#banner-and-armor-design-data)

The [repository development guide](../../AI.md) covers shared build and verification workflows. The [WebCraft requirements](AGENTS.md) cover API boundaries and export retention.
