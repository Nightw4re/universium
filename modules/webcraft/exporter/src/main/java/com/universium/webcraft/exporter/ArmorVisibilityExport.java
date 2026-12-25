package com.universium.webcraft.exporter;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

final class ArmorVisibilityExport {
    private static final List<String> SLOTS = List.of("head", "chest", "legs", "feet");
    private static final Pattern ARMOR_SUFFIX = Pattern.compile("_(helmet|chestplate|bodyarmou?r|leggings|pants|boots)$");
    private static final int EXTRA_LOADOUTS = 256;
    private final Minecraft minecraft;
    private final Map<String, String> items = new LinkedHashMap<>();
    private final JsonArray loadouts = new JsonArray();
    private List<Map<String, String>> samples;
    private JsonObject classicBaseline;
    private JsonObject slimBaseline;
    private int index;
    private boolean loggedFailure;

    ArmorVisibilityExport(Minecraft minecraft) {
        this.minecraft = minecraft;
    }

    void register(String id, String slot) {
        if (SLOTS.contains(slot)) items.put(id, slot);
    }

    boolean captureNext() {
        if (samples == null) {
            samples = plan(items);
            if (!samples.isEmpty()) {
                classicBaseline = capture(Map.of(), false);
                slimBaseline = capture(Map.of(), true);
                if (classicBaseline.isEmpty() && slimBaseline.isEmpty()) samples = List.of();
            }
            return !samples.isEmpty();
        }
        if (index >= samples.size()) return false;
        var equipment = samples.get(index++);
        var row = new JsonObject();
        var ids = new JsonObject();
        equipment.forEach(ids::addProperty);
        row.add("equipment", ids);
        row.add("classic", compare(classicBaseline, capture(equipment, false)));
        row.add("slim", compare(slimBaseline, capture(equipment, true)));
        loadouts.add(row);
        return true;
    }

    private JsonObject capture(Map<String, String> equipment, boolean slim) {
        try {
            return ClientArmorVisibility.capture(minecraft, equipment, slim);
        } catch (RuntimeException | LinkageError failure) {
            if (!loggedFailure) {
                LogUtils.getLogger().warn("Could not observe player visibility for an armor loadout", failure);
                loggedFailure = true;
            }
            return new JsonObject();
        }
    }

    void write(JsonObject manifest, JsonArray pieces) {
        var published = new LinkedHashSet<String>();
        pieces.forEach(row -> published.add(row.getAsJsonObject().get("id").getAsString()));
        var rows = new JsonArray();
        for (var entry : loadouts) {
            var row = entry.getAsJsonObject();
            if (row.getAsJsonObject("equipment").entrySet().stream().allMatch(item -> published.contains(item.getValue().getAsString()))) {
                rows.add(row);
            }
        }
        if (rows.isEmpty()) return;
        var data = new JsonObject();
        data.addProperty("version", 1);
        data.add("loadouts", rows);
        manifest.add("playerVisibility", data);
    }

    static JsonObject compare(JsonObject baseline, JsonObject sample) {
        var states = new JsonObject();
        for (String part : PlayerVisibilityProbe.PARTS) {
            var expected = baseline.get(part);
            var observed = sample.get(part);
            if (expected != null && expected.getAsString().equals("visible") && observed != null) states.add(part, observed);
        }
        return states;
    }

    static List<Map<String, String>> plan(Map<String, String> items) {
        var selection = new LinkedHashSet<Map<String, String>>();
        var cohorts = new TreeMap<String, Map<String, String>>();
        new TreeMap<>(items).forEach((id, slot) -> {
            selection.add(Map.of(slot, id));
            var matcher = ARMOR_SUFFIX.matcher(id);
            if (matcher.find()) {
                String group = id.substring(0, matcher.start());
                cohorts.computeIfAbsent(group, ignored -> new LinkedHashMap<>()).putIfAbsent(slot, id);
            }
        });
        var complete = cohorts.values().stream().filter(set -> set.size() > 1).map(ArmorVisibilityExport::ordered).toList();
        for (var set : complete) selection.add(set);
        int limit = Math.min(4096, selection.size() + EXTRA_LOADOUTS);
        var reference = cohorts.getOrDefault("minecraft:iron", Map.of());
        // Sample a mixed outfit and the same-set subsets. Unobserved combinations remain unknown.
        for (var set : complete) {
            if (selection.size() >= limit) break;
            if (set.values().stream().allMatch(id -> id.startsWith("minecraft:"))) continue;
            for (String slot : SLOTS) {
                if (selection.size() >= limit) break;
                if (!set.containsKey(slot) || !reference.containsKey(slot)) continue;
                var mixed = new LinkedHashMap<>(set);
                mixed.put(slot, reference.get(slot));
                selection.add(ordered(mixed));
            }
        }
        for (int mask = 1; mask < 16 && selection.size() < limit; mask++) {
            for (var set : complete) {
                if (selection.size() >= limit) break;
                var subset = new LinkedHashMap<String, String>();
                for (int i = 0; i < SLOTS.size(); i++) {
                    var slot = SLOTS.get(i);
                    if ((mask & (1 << i)) != 0 && set.containsKey(slot)) subset.put(slot, set.get(slot));
                }
                if (subset.size() > 1) selection.add(ordered(subset));
            }
        }
        return selection.stream().limit(4096).toList();
    }

    private static Map<String, String> ordered(Map<String, String> items) {
        var ordered = new LinkedHashMap<String, String>();
        for (var slot : SLOTS) {
            if (items.containsKey(slot)) ordered.put(slot, items.get(slot));
        }
        return Collections.unmodifiableMap(ordered);
    }
}
