# Server setup and operation

[WebCraft index](README.md)

## Install on a dedicated server

Select the Minecraft version in the [build targets](../../README.md#minecraft-build-targets) and assemble both server JARs from the Universium root.

1. Put the matching `webcraft-<version>.jar` in the server's `mods/` directory.
2. Install the matching `webcraft-essentials-<version>.jar` to use the built-in Minecraft feeds and account linking. Follow the [FTB Quests setup](api.md#ftb-quests) to activate the optional quest integration.
3. Start the server once to generate `config/webcraft-server.toml` and `config/webcraft-instance.toml`, then stop it and edit the file. A file at `<level-name>/serverconfig/webcraft-server.toml` takes precedence. Set `listenerEnabled = true` to start the API. Add the desired module IDs from the [module table](README.md) to `enabledModules` to activate routes from the installed add-ons. Leave the list empty for built-in feeds alone and enable those feeds in their own settings.
4. Complete any module-specific setup and restart the server. For inventory previews, install a [client-exported preview pack](exports.md#export-inventory-previews). For a basic vanilla fallback, put the official Minecraft 1.21.1 client JAR at `webcraft-assets/client.jar`, relative to the server working directory. Equipment item details are available without either archive.

The following example enables Equipment. Use the UUID the server assigns to a player who has agreed to share their equipment. Generate a random 32-byte secret with a command such as `openssl rand -hex 32` and pass it to the server process as `WEBCRAFT_TOKEN`. The accepted format is 43 to 128 URL-safe ASCII characters. Store the token in the trusted backend or proxy that calls WebCraft. The trusted backend controls which routes individual viewers may use.

```toml
listenerEnabled = true
enabledModules = ["webcraft_equipment:equipment"]
```

In `config/webcraft-instance.toml`:

```toml
bindAddress = "127.0.0.1"
port = 8765
viewerUuid = "00000000-0000-0000-0000-000000000000"
```

Replace the example UUID. The listener defaults to off, with an empty module list and no authorized viewer. Keep the loopback bind for a proxy on the same network namespace. Configure the API transport separately in the [server configuration](#api-transports).

### Instance settings and upgrades

Keep feature files (`webcraft-server.toml`, `webcraft-server-info.toml`, and `webcraft-server-status.toml`) portable. Configure the listener address and port, public server name and Minecraft join address, viewer UUID, WebSocket origins, account-link remote access, and feed exposure and loopback restrictions in [`webcraft-instance.toml`](examples/webcraft-instance.toml). Keep token secrets in the process environment. Do not distribute the instance file as a modpack feature template.

WebCraft loads `config/webcraft-instance.toml` and overlays any explicitly set keys in `<world>/serverconfig/webcraft-instance.toml`. On startup it automatically moves legacy keys from the three feature files to the instance file in the same directory; each world is migrated when opened. Existing instance keys in that directory take precedence. WebCraft writes the destination before cleaning up the source files and leaves the API listener closed if it cannot complete migration or load the instance settings. Back up the config directories before updating, and keep the instance files if you move an existing server.

### Reload WebCraft on a running server

Run `webcraft reload` in the server console, or use `/webcraft reload` in-game with permission level 4. WebCraft rereads the instance file and reapplies feature settings loaded by NeoForge's config watcher, refreshes the built-in feeds and add-on data, and reopens the WebCraft API listener. HTTP requests in flight may be interrupted and WebSocket clients need to reconnect. Minecraft players stay connected.

Install new or updated WebCraft mod JARs and change process environment variables such as `WEBCRAFT_TOKEN` through a server restart. To refresh an export on a running server, replace the complete archive where the filesystem permits replacement and then run the command. If the filesystem blocks replacement, install the archive with the server stopped.

## Enable HTTP in singleplayer

Install the same `webcraft-<version>.jar` in the client's `mods/` directory. Open a singleplayer world once to generate `config/webcraft-server.toml` and `config/webcraft-instance.toml`, then close the world to edit the config. A file at `saves/<world>/serverconfig/webcraft-server.toml` takes precedence for that world.

```toml
singleplayerEnabled = true
apiDocsEnabled = true
```

Start the Minecraft client with `WEBCRAFT_TOKEN` in its process environment before reopening the world. The listener closes when you leave the world. Swagger assets and the OpenAPI document require bearer authentication. Use a trusted local proxy that adds the authorization header if opening Swagger in a browser.

The singleplayer listener defaults to disabled. Once enabled it binds to `127.0.0.1`. To allow network connections, in `webcraft-instance.toml` set `singleplayerAllowNetwork = true` and set `bindAddress` to the interface you want to share. Route authentication, transport rules and per-feed loopback settings also apply in singleplayer. Set `enabled = true` in the [server information config](examples/webcraft-server-info.toml) to include that feed in the API.

## Upgrade a previous preview installation

1. Stop the server, replace the WebCraft JAR, and replace the old Equipment, Catalog, Designs, and FTB Quests add-on JARs with Essentials. WebCraft retains the `webcraft_core` mod ID. Essentials preserves the existing module namespaces and route paths.
2. For client exports, remove the legacy standalone Exporter JAR and install the matching WebCraft Core JAR on the client. Core includes the Exporter. Existing export archives remain readable.
3. Generate one new token and configure it as `WEBCRAFT_TOKEN` on the server and in each trusted backend. Remove the old viewer, feed and account-link environment variables. WebCraft ignores those variables and keeps the listener closed until a valid new token is present.
4. Send the bearer header on every HTTP request and the WebSocket upgrade. Standard browser WebSocket clients need a trusted proxy to attach the authorization header after the proxy authorizes the browser session. Keep the token in the backend.

Java integrations that use the preview pack reader can depend on Essentials and import `com.universium.webcraft.essentials.archive.WebCraftPreviewPack`. The core binary response API accepts an image through `WebCraftReadRoute.Image` or explicit bytes and media type.

Existing v1 export archives still work, including design manifests from the former namespace. The optional frontend stays off by default. Use the [development launch command](frontend/README.md) to start it locally.

## Wings and HTTPS

For direct HTTPS and WSS, set `tlsCertificate` to the PEM certificate chain and `tlsPrivateKey` to its PEM PKCS#8 private key in `webcraft-instance.toml`. Relative paths are resolved from the Minecraft instance directory. WebCraft uses TLS 1.2 and 1.3. Leaving both paths blank enables HTTP and WebSocket for loopback or proxy use.

Assign a second TCP allocation to the Minecraft server in Pterodactyl Wings and set `port` to that allocation's port. Bind on the appropriate container interface or use `0.0.0.0` inside the container when the proxy reaches it through the published allocation. Restrict the allocation to the reverse proxy or a private network at the host or firewall. Use a private or otherwise protected connection for the HTTP hop carrying the shared bearer token. [Wings allocation documentation](https://docs.pterodactyl.io/v1/wings/installing#node-allocations)

Serve the static frontend from the HTTPS web origin. Forward the REST paths it needs and, when WebSocket is enabled for frontend routes, forward the exact path `/api/v1/ws` with HTTP/1.1 upgrade headers. Add the frontend's HTTPS origin to `websocketOrigins` in `webcraft-instance.toml`. Preserve the request target and `Origin`. Authorize the browser session and inject the shared bearer header upstream. Disable proxy and CDN caching, and keep credentials and WebSocket message bodies out of logs. Apply request and connection limits at the proxy.

Exclude `/api/v1/internal/`, including `/api/v1/internal/ws`, from browser-facing forwarding. Also exclude any public REST path configured as loopback-only when the upstream proxy itself connects over loopback. The public WebSocket endpoint rejects all internal and loopback-only feeds, even when a proxy connects from loopback and the caller presents the shared bearer token.

These example locations belong inside a TLS-enabled nginx server. The private include must authorize the browser session and supply the upstream `Authorization` header from protected configuration. Expose the public WebSocket only to sessions authorized for all operations it makes available, or enforce authorization per operation in your proxy.

```nginx
location ^~ /api/v1/internal/ { return 404; }

location = /api/v1/ws {
    proxy_pass http://127.0.0.1:8765;
    proxy_http_version 1.1;
    proxy_set_header Upgrade $http_upgrade;
    proxy_set_header Connection "upgrade";
    proxy_set_header Host $http_host;
    proxy_set_header Origin $http_origin;
    include /etc/nginx/private/webcraft-auth.conf;
    proxy_read_timeout 90s;
    proxy_cache off;
}

location = /api/v1/server-info {
    proxy_pass http://127.0.0.1:8765;
    include /etc/nginx/private/webcraft-auth.conf;
    proxy_cache off;
}
```

Equipment uses single-viewer private access. Anyone who holds the token can read the configured player's currently equipped items, including custom item names. Removing the UUID or rotating the token and restarting revokes access. A public player-facing equipment rollout needs account authentication, a verified mapping from accounts to player UUIDs and server-side visibility and consent controls. Discovery and Item Catalog use public exposure and require the shared bearer token.

## API transports

In the world's `serverconfig/webcraft-server.toml`, set `apiTransport` to `HTTP` for REST only, `WEBSOCKET` for WebSocket only, or `BOTH`. An existing file without the setting defaults to `HTTP`. The global setting applies to discovery, module routes, previews, textures and enabled feeds. Restart the server or reopen the singleplayer world to apply changes.

The server uses the first applicable setting in this order.

1. An exact path in `routeTransports`, including the `/internal/` segment for internal feeds. Use the actual path and omit the query.
2. The feed's explicit selection. Use `transport` in the status or information config, or `playerHistoryTransport`, `onlinePlayersTransport`, `playerRosterTransport`, or `advancementsTransport` in the main config. `INHERIT` uses the global setting.
3. The global `apiTransport`.

For example, this keeps REST enabled for discovery and the internal online feed while switching the remaining API routes to WebSocket. See the [operator configuration example](examples/webcraft-server.toml).

```toml
apiTransport = "WEBSOCKET"
routeTransports = ["/api/v1/modules=BOTH"]
onlinePlayersTransport = "HTTP"
```

Transport settings leave listener and module enablement, feed exposure, bearer authentication and loopback requirements in force. REST clients receive `405 transport_disabled` with `X-WebCraft-Transport: websocket` when a route requires WebSocket and they pass any feed-level checks. Discovery returns the same `modules` and route links over either transport. If any module routes require WebSocket, its optional `websocketOnly` array lists those exact paths.
