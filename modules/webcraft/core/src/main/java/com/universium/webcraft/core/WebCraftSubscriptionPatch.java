package com.universium.webcraft.core;

import com.google.gson.JsonObject;
import com.universium.webcraft.core.wasm.CoreRules;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

record WebCraftSubscriptionPatch(byte[] bytes, boolean unchanged) {
    private static final WebCraftSubscriptionPatch FULL_UPDATE = new WebCraftSubscriptionPatch(null, false);
    private static final WebCraftSubscriptionPatch UNCHANGED = new WebCraftSubscriptionPatch(null, true);

    static WebCraftSubscriptionPatch between(byte[] baseline, int status, JsonObject current, int fullSize) {
        byte[] result = CoreRules.patch(baseline, status, current.toString().getBytes(StandardCharsets.UTF_8), fullSize);
        if (result.length == 0) throw new IllegalStateException("The last message of a subscription is not valid JSON");
        return switch (result[0]) {
            case 0 -> FULL_UPDATE;
            case 1 -> UNCHANGED;
            default -> new WebCraftSubscriptionPatch(Arrays.copyOfRange(result, 1, result.length), false);
        };
    }
}
