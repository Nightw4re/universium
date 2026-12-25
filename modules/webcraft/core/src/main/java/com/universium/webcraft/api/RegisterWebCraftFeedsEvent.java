package com.universium.webcraft.api;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.Event;

import java.util.Objects;
import java.util.Set;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/** Collects internal feeds when WebCraft opens or reloads its listener. */
public final class RegisterWebCraftFeedsEvent extends Event {
    private final MinecraftServer server;
    private final Consumer<Feed> registrar;
    private final Function<String, Policy> policies;
    private final Map<String, String> labels;
    private final boolean starting;
    private final Set<String> modules;

    public RegisterWebCraftFeedsEvent(MinecraftServer server, boolean starting, Map<String, String> labels,
                                      Function<String, Policy> policies, Consumer<Feed> registrar) {
        this(server, starting, labels, Set.of(), policies, registrar);
    }

    public RegisterWebCraftFeedsEvent(MinecraftServer server, boolean starting, Map<String, String> labels,
                                      Set<String> modules, Function<String, Policy> policies, Consumer<Feed> registrar) {
        this.server = Objects.requireNonNull(server);
        this.modules = Set.copyOf(modules);
        this.policies = Objects.requireNonNull(policies);
        this.registrar = Objects.requireNonNull(registrar);
        this.starting = starting;
        this.labels = Map.copyOf(labels);
    }

    public MinecraftServer server() {
        return server;
    }

    /** Reports whether the operator enabled this feed before an extension starts loading data. */
    public boolean enabled(String path) {
        return policies.apply(path).enabled();
    }

    /** Reports whether an installed module is enabled for this listener. */
    public boolean moduleEnabled(String id) {
        return modules.contains(id);
    }

    /** Indicates that WebCraft is collecting the early startup routes. */
    public boolean starting() {
        return starting;
    }

    /** Returns a non-secret instance label made available to the route registry. */
    public String label(String key, String fallback) {
        return labels.getOrDefault(key, fallback);
    }

    /** Registers an exact feed path with the configured access policy and default transport. */
    public void register(String path, WebCraftReadRoute.PublicRoute route) {
        register(path, route, Transport.INHERIT);
    }

    /** Registers an exact versioned path with a feed-level transport selection. */
    public void register(String path, WebCraftReadRoute.PublicRoute route, Transport transport) {
        if (!path.matches("/api/v1/[a-z0-9_-]+(?:/[a-z0-9_-]+)*")) {
            throw new IllegalArgumentException("Expected an exact v1 path");
        }
        var policy = policies.apply(path);
        if (!policy.enabled()) return;
        var effective = policy.transport() == Transport.INHERIT ? transport : policy.transport();
        registrar.accept(new Feed(path, Objects.requireNonNull(route), new Policy(true, policy.loopbackOnly(), effective)));
    }

    /** Transport selected by the operator for an internal feed. */
    public enum Transport { INHERIT, HTTP, WEBSOCKET, BOTH, HTTP_ONLY }

    /** Access settings for a registered feed. */
    public record Policy(boolean enabled, boolean loopbackOnly, Transport transport) {}

    public record Feed(String path, WebCraftReadRoute.PublicRoute route, Policy policy) {}
}
