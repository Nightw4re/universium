package com.universium.additum;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The keys held with a right click, written as "plain" or as "sneak", "sprint" and "alt" joined with "+".
 * No Minecraft classes, so it can be tested alone.
 */
final class Keys {
    static final String PLAIN = "plain";
    private static final List<String> ALL = List.of("sneak", "sprint", "alt");

    static String of(boolean sneak, boolean sprint, boolean alt) {
        List<String> held = new ArrayList<>();
        if (sneak) held.add("sneak");
        if (sprint) held.add("sprint");
        if (alt) held.add("alt");
        return held.isEmpty() ? PLAIN : String.join("+", held);
    }

    /** The same combination written in the usual order. */
    static String normal(String combination, String where) throws IOException {
        if (PLAIN.equals(combination)) return PLAIN;
        List<String> parts = combination == null ? List.of() : Arrays.asList(combination.split("\\+", -1));
        Guard.require(!parts.isEmpty() && ALL.containsAll(parts) && parts.stream().distinct().count() == parts.size(),
                where + ": keys are plain, or sneak, sprint and alt joined with +");
        return of(parts.contains("sneak"), parts.contains("sprint"), parts.contains("alt"));
    }

    static <T> Map<String, T> normal(Map<String, T> set, String where) throws IOException {
        Guard.require(set != null && set.size() <= 8, where + ": at most 8 key combinations");
        Map<String, T> result = new LinkedHashMap<>();
        for (var entry : set.entrySet()) {
            Guard.require(entry.getValue() != null && result.put(normal(entry.getKey(), where), entry.getValue()) == null,
                    where + ": each key combination once, with a value");
        }
        return result;
    }

    /**
     * What is set for the held keys. A combination that names nothing counts as sneak or plain alone, so that
     * sprinting does not change what an ordinary click does.
     */
    static <T> T pick(Map<String, T> set, String held, T plain, T sneaking) {
        T exact = set.get(held);
        if (exact != null) return exact;
        boolean sneak = held.startsWith("sneak");
        T base = set.get(sneak ? "sneak" : PLAIN);
        return base != null ? base : sneak ? sneaking : plain;
    }

    /** True when every key of {@code needed} is among the held ones. */
    static boolean covers(String held, String needed) {
        return needed.equals(PLAIN) || Arrays.asList(held.split("\\+")).containsAll(Arrays.asList(needed.split("\\+")));
    }
}
