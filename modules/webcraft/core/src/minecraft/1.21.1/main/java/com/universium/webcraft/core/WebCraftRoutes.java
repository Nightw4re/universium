package com.universium.webcraft.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.universium.webcraft.api.WebCraftChanges;
import com.universium.webcraft.api.WebCraftLiveRoute;
import com.universium.webcraft.api.WebCraftLifecycleFeed;
import com.universium.webcraft.api.WebCraftOperation;
import com.universium.webcraft.api.WebCraftWritableFeed;
import com.universium.webcraft.api.WebCraftReadRoute;
import com.universium.webcraft.api.WebCraftReadRoute.Response;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;

import java.net.InetAddress;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.ConcurrentHashMap;

final class WebCraftRoutes {
    static final String MODULES_PATH = "/api/v1/modules";
    private static final String INTERNAL_MODULES_PATH = "/api/v1/internal/modules";
    static final String JSON = "application/json; charset=utf-8";
    private static final Logger LOGGER = LogUtils.getLogger();

    enum Scope { HTTP, PUBLIC_SOCKET, RESTRICTED_SOCKET }

    record Request(URI target, String method, InetAddress peer, List<String> authorization, Scope scope, String body) {
        Request(URI target, String method, InetAddress peer, List<String> authorization, Scope scope) {
            this(target, method, peer, authorization, scope, null);
        }
    }

    record Result(Response response, Map<String, String> headers, List<WebCraftChanges> signals) {
        Result(Response response) {
            this(response, Map.of(), List.of());
        }
    }

    private record Route(WebCraftReadRoute handler, WebCraftHttpServer.Feed feed, ApiTransport transport) {
        boolean internal() {
            return handler instanceof WebCraftReadRoute.InternalRoute
                    || feed != null && feed.exposure() == FeedExposure.INTERNAL;
        }

        boolean permitsAddress(InetAddress peer) {
            if (handler instanceof WebCraftReadRoute.InternalRoute) return peer.isLoopbackAddress();
            return feed == null || feed.permitsAddress(peer);
        }

        boolean restricted() {
            return internal() || feed != null && feed.loopbackOnly();
        }
    }

    private final Map<String, Route> routes;
    private final WebCraftLifecycleFeed lifecycle;
    private final MinecraftServer server;
    private final WebCraftHttpServer.ViewerAccess access;
    private final WebCraftHttpServer.BearerToken feedToken;
    private final Set<String> allowedWrites;
    private final int operationTimeoutMillis;
    private final Semaphore operations;
    private final Set<CompletableFuture<Response>> activeOperations = ConcurrentHashMap.newKeySet();
    private volatile boolean closed;

    WebCraftRoutes(MinecraftServer server, Map<ResourceLocation, Map<String, WebCraftReadRoute>> modules,
                   WebCraftHttpServer.ViewerAccess access, List<WebCraftHttpServer.Feed> feeds,
                   WebCraftHttpServer.BearerToken feedToken, ApiTransport.Policy policy) {
        this(server, modules, access, feeds, feedToken, policy, Set.of(), 5000, 32);
    }

    WebCraftRoutes(MinecraftServer server, Map<ResourceLocation, Map<String, WebCraftReadRoute>> modules,
                   WebCraftHttpServer.ViewerAccess access, List<WebCraftHttpServer.Feed> feeds,
                   WebCraftHttpServer.BearerToken feedToken, ApiTransport.Policy policy,
                   Set<String> allowedWrites, int operationTimeoutMillis, int pendingOperationLimit) {
        this.server = server;
        this.access = access;
        this.feedToken = feedToken;
        this.allowedWrites = Set.copyOf(allowedWrites);
        this.operationTimeoutMillis = operationTimeoutMillis;
        this.operations = new Semaphore(pendingOperationLimit);
        var registered = new HashMap<String, Route>();
        var discovery = new JsonArray();
        var websocketOnly = new JsonArray();
        modules.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            ResourceLocation id = entry.getKey();
            var module = new JsonObject();
            module.addProperty("id", id.toString());
            var links = new JsonObject();
            entry.getValue().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(route -> {
                boolean internal = route.getValue() instanceof WebCraftReadRoute.InternalRoute;
                String prefix = internal ? INTERNAL_MODULES_PATH : MODULES_PATH;
                String path = prefix + "/" + id.getNamespace() + "/" + id.getPath() + "/" + route.getKey();
                if (route.getValue() instanceof WebCraftOperation operation && operation.kind() != WebCraftOperation.Kind.QUERY
                        && !this.allowedWrites.contains(path)) return;
                ApiTransport transport = policy.resolve(path, ApiTransport.INHERIT);
                registered.put(path, new Route(route.getValue(), null, transport));
                if (!internal) {
                    if (transport == ApiTransport.WEBSOCKET) websocketOnly.add(path);
                    links.addProperty(route.getKey(), path);
                }
            });
            if (links.size() > 0 || entry.getValue().isEmpty()) {
                module.add("routes", links);
                discovery.add(module);
            }
        });
        var document = new JsonObject();
        document.add("modules", discovery);
        if (!websocketOnly.isEmpty()) document.add("websocketOnly", websocketOnly);
        WebCraftReadRoute.PublicRoute discover = query -> query == null
                ? Response.ok(document) : Response.error(400, "unsupported_query");
        registered.put(MODULES_PATH, new Route(discover, null, policy.resolve(MODULES_PATH, ApiTransport.INHERIT)));

        WebCraftLifecycleFeed status = null;
        for (var feed : feeds) {
            boolean httpOnly = feed.httpOnly() || feed.handler() instanceof WebCraftWritableFeed;
            var transport = httpOnly ? ApiTransport.HTTP : policy.resolve(feed.path(), feed.transport());
            if (registered.putIfAbsent(feed.path(), new Route(feed.handler(), feed, transport)) != null) {
                throw new IllegalArgumentException("Duplicate feed path: " + feed.path());
            }
            if (feed.handler() instanceof WebCraftLifecycleFeed route) {
                if (status != null) throw new IllegalArgumentException("Only one readiness gate can be registered");
                status = route;
            }
        }
        lifecycle = status;
        routes = Map.copyOf(registered);
    }

    static URI target(String raw) {
        URI uri = URI.create(raw);
        if (uri.isAbsolute() || uri.getRawAuthority() != null || uri.getRawFragment() != null
                || !raw.startsWith("/") || raw.startsWith("//")) {
            throw new IllegalArgumentException("Expected an origin-form request target");
        }
        return uri;
    }

    boolean supportsSocket(Scope scope) {
        return routes.values().stream().anyMatch(route -> route.transport.websocket()
                && route.restricted() == (scope == Scope.RESTRICTED_SOCKET));
    }

    boolean hasLifecycleGate() {
        return lifecycle != null;
    }

    Map<String, WebCraftReadRoute> documentedRoutes() {
        var documented = new HashMap<String, WebCraftReadRoute>();
        routes.forEach((path, route) -> {
            if (route.transport.http() && !route.internal()) {
                documented.put(path, route.handler);
            }
        });
        return documented;
    }

    Result dispatch(Request request, boolean subscribe) {
        try {
            return read(request, subscribe);
        } catch (RuntimeException exception) {
            LOGGER.error("WebCraft API handler failed", exception);
            return new Result(Response.error(500, "internal_error"));
        }
    }

    boolean asynchronous(Request request) {
        var route = routes.get(request.target.getRawPath());
        return route != null && route.handler instanceof WebCraftOperation;
    }

    CompletionStage<Result> dispatchAsync(Request request, boolean subscribe) {
        if (!asynchronous(request)) return CompletableFuture.completedFuture(dispatch(request, subscribe));
        var route = routes.get(request.target.getRawPath());
        var operation = (WebCraftOperation) route.handler;
        boolean http = request.scope == Scope.HTTP;
        if (!http && route.restricted() != (request.scope == Scope.RESTRICTED_SOCKET)) {
            return CompletableFuture.completedFuture(new Result(Response.error(404, "not_found")));
        }
        String method = operation.kind() == WebCraftOperation.Kind.QUERY ? "GET" : "POST";
        Result denied = authorize(request, feedToken, "feed_access_disabled");
        if (denied != null) return CompletableFuture.completedFuture(denied);
        if (subscribe || !method.equals(request.method) || (http ? !route.transport.http() : !route.transport.websocket())) {
            return CompletableFuture.completedFuture(new Result(Response.error(405, "operation_not_allowed")));
        }
        if (lifecycle != null) {
            var unavailable = lifecycle.unavailable();
            if (unavailable != null) return CompletableFuture.completedFuture(new Result(unavailable));
        }
        if (!operations.tryAcquire()) {
            return CompletableFuture.completedFuture(new Result(Response.error(429, "operation_limit")));
        }
        UUID id = UUID.randomUUID();
        var response = new CompletableFuture<Response>();
        activeOperations.add(response);
        response.orTimeout(operationTimeoutMillis, TimeUnit.MILLISECONDS);
        if (closed) {
            response.complete(Response.error(503, "server_stopping"));
        } else {
            try {
                operation.handler().handle(new WebCraftOperation.Request(id, server, request.target.getRawQuery(), request.body))
                        .whenComplete((value, error) -> {
                            if (error == null && value != null) response.complete(value);
                            else response.completeExceptionally(error == null ? new IllegalStateException("Missing response") : error);
                        });
            } catch (RuntimeException exception) {
                response.completeExceptionally(exception);
            }
        }
        return response.handle((value, error) -> {
            activeOperations.remove(response);
            operations.release();
            var result = error == null ? value : error instanceof TimeoutException
                    ? Response.error(504, "operation_timeout") : Response.error(500, "operation_failed");
            return new Result(result, Map.of("X-WebCraft-Request-Id", id.toString()), List.of());
        });
    }

    void stopOperations() {
        closed = true;
        activeOperations.forEach(response -> response.complete(Response.error(503, "server_stopping")));
    }

    private Result read(Request request, boolean subscribe) {
        Route route = routes.get(request.target.getRawPath());
        boolean http = request.scope == Scope.HTTP;
        if (route == null || (!http && route.restricted() != (request.scope == Scope.RESTRICTED_SOCKET))) {
            return new Result(Response.error(404, "not_found"));
        }
        var writable = route.handler instanceof WebCraftWritableFeed feed ? feed : null;
        boolean readable = writable == null || writable.readable();
        boolean writesAllowed = writable != null && route.internal() && allowedWrites.contains(request.target.getRawPath());
        if (!readable && (!writesAllowed || !http)) return new Result(Response.error(404, "not_found"));
        boolean update = writesAllowed && http && writable.writeMethod().name().equals(request.method);
        if (!(readable && "GET".equals(request.method)) && !update) {
            String allow = writesAllowed ? (readable ? "GET, " : "") + writable.writeMethod().name() : "GET";
            return new Result(Response.error(405, "method_not_allowed"), Map.of("Allow", allow), List.of());
        }
        if (!route.permitsAddress(request.peer)) {
            return new Result(Response.error(403, "loopback_required"));
        }
        if (route.internal()) {
            Result denied = authorize(request, feedToken, "feed_access_disabled");
            if (denied != null) return denied;
        }
        if (http ? !route.transport.http() : !route.transport.websocket()) {
            if (http) {
                return new Result(Response.error(405, "transport_disabled"),
                        Map.of("X-WebCraft-Transport", "websocket"), List.of());
            }
            return new Result(Response.error(405, "transport_disabled"));
        }
        if (http && route.handler == lifecycle && "/api/v1/internal/server-status".equals(request.target.getRawPath())
                && "include=info".equals(request.target.getRawQuery())) {
            return readDirectory(request);
        }
        if (lifecycle != null && route.handler != lifecycle) {
            Response unavailable = lifecycle.unavailable();
            if (unavailable != null) return new Result(unavailable);
        }
        String query = request.target.getRawQuery();
        if (update) {
            var response = writable.update(query, request.body == null ? "" : request.body);
            return response.status() == 429 && writable.retryAfterSeconds() > 0
                    ? new Result(response, Map.of("Retry-After", Integer.toString(writable.retryAfterSeconds())), List.of())
                    : new Result(response);
        }
        if (route.handler instanceof WebCraftReadRoute.InternalRoute internal) {
            return new Result(subscribe ? Response.error(405, "subscriptions_unsupported") : internal.readInternal(server, query));
        }
        boolean isPublic = route.handler instanceof WebCraftReadRoute.PublicRoute;
        if (!isPublic) {
            if (query != null) return new Result(Response.error(400, "unsupported_query"));
            Result denied = authorize(request, access == null ? null : access.token(), "viewer_access_disabled");
            if (denied != null) return denied;
        }
        if (subscribe && !(route.handler instanceof WebCraftLiveRoute)) {
            return new Result(Response.error(405, "subscriptions_unsupported"));
        }
        Response response = isPublic ? ((WebCraftReadRoute.PublicRoute) route.handler).readPublic(query)
                : route.handler.read(server, access.viewer());
        if (subscribe && response.status() >= 200 && response.status() < 300) {
            var signals = ((WebCraftLiveRoute) route.handler).changes();
            return new Result(response, Map.of(), lifecycle == null || route.handler == lifecycle
                    ? List.of(signals) : List.of(signals, lifecycle.changes()));
        }
        return new Result(response);
    }

    private Result readDirectory(Request request) {
        String infoPath = "/api/v1/internal/server-info";
        var info = routes.get(infoPath);
        if (info == null || !(info.handler instanceof WebCraftReadRoute.PublicRoute)
                || !info.transport.http() || !info.permitsAddress(request.peer)) {
            return new Result(Response.error(400, "unsupported_query"));
        }
        var status = lifecycle.readPublic(null);
        if (status.status() != 200 || !(status.body() instanceof JsonObject state)) return new Result(status);
        var directory = state.deepCopy();
        var information = read(new Request(URI.create(infoPath + "?iconFormat=webp"), request.method,
                request.peer, request.authorization, request.scope), false).response();
        if (information.status() == 400) {
            information = read(new Request(URI.create(infoPath), request.method,
                    request.peer, request.authorization, request.scope), false).response();
        }
        directory.add("information", information.status() == 200 ? information.body() : com.google.gson.JsonNull.INSTANCE);
        return new Result(Response.ok(directory));
    }

    private static Result authorize(Request request, WebCraftHttpServer.BearerToken token, String disabledError) {
        if (token == null) {
            return new Result(Response.error(403, disabledError));
        }
        if (!token.permits(request.authorization)) {
            return new Result(Response.error(401, "unauthorized"), Map.of("WWW-Authenticate", "Bearer"), List.of());
        }
        return null;
    }
}
