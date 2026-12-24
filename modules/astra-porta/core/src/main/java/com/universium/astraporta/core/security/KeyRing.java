package com.universium.astraporta.core.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/** The security keys of a gate, each with a name under which it can be revoked. */
public final class KeyRing {
    public static final int MOST = 32;
    private static final String SYMBOLS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final Map<String, String> keys = new LinkedHashMap<>();

    /** A new secret under that name, or null when the ring is full. Replaces a key of the same name. */
    public String create(String name, Random random) {
        if (keys.size() >= MOST && !keys.containsKey(name)) {
            return null;
        }
        StringBuilder secret = new StringBuilder();
        for (int i = 0; i < 24; i++) {
            secret.append(SYMBOLS.charAt(random.nextInt(SYMBOLS.length())));
        }
        keys.put(name, secret.toString());
        return secret.toString();
    }

    public boolean revoke(String name) {
        return keys.remove(name) != null;
    }

    public boolean matches(String secret) {
        boolean found = false;
        byte[] given = secret.getBytes(StandardCharsets.UTF_8);
        for (String key : keys.values()) {
            found |= MessageDigest.isEqual(key.getBytes(StandardCharsets.UTF_8), given);
        }
        return found;
    }

    public Map<String, String> keys() {
        return keys;
    }
}
