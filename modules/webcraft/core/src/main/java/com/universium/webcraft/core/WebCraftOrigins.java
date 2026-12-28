package com.universium.webcraft.core;

import com.universium.webcraft.core.wasm.CoreRules;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

final class WebCraftOrigins {
    private final Set<String> configured;

    WebCraftOrigins(List<? extends String> origins) {
        configured = origins.stream().map(value -> {
            String origin = CoreRules.origin(value);
            if (origin == null) {
                throw new IllegalArgumentException("websocketOrigins requires HTTP(S) origins without a path");
            }
            return origin;
        }).collect(Collectors.toUnmodifiableSet());
    }

    boolean permits(List<String> origins, List<String> hosts) {
        return origins.isEmpty() || CoreRules.originPermits(configured, origins, hosts);
    }
}
