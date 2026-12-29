package com.universium.astrafabrica.api;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Asks whether a player has a property, without knowing who gives properties out. Nothing is restricted unless data
 * say so: {@code data/<mod>/property_rules/*.json} with {@code "use_machine": {block: property}} and
 * {@code "use_product": {item: property}}. A property that no provider knows is an error of the settings, logged when
 * data are read, and nobody has it. Taking things out, breaking a block and breathing are never asked about.
 */
public final class PlayerProperties {
    /** Who gives properties out. */
    public interface Provider {
        boolean knows(Identifier property);

        boolean has(ServerPlayer player, Identifier property);
    }

    private static final Logger LOG = LoggerFactory.getLogger("astrafabrica");
    private static final List<Provider> PROVIDERS = new CopyOnWriteArrayList<>();
    private static final Map<Identifier, Identifier> MACHINES = new ConcurrentHashMap<>();
    private static final Map<Identifier, Identifier> PRODUCTS = new ConcurrentHashMap<>();

    private PlayerProperties() {
    }

    public static void provide(Provider provider) {
        PROVIDERS.add(provider);
    }

    public static void withdraw(Provider provider) {
        PROVIDERS.remove(provider);
    }

    public static boolean has(ServerPlayer player, Identifier property) {
        return PROVIDERS.stream().anyMatch(one -> one.knows(property) && one.has(player, property));
    }

    public static boolean mayUseMachine(ServerPlayer player, Block block) {
        return MACHINES.isEmpty() || may(player, MACHINES.get(BuiltInRegistries.BLOCK.getKey(block)));
    }

    public static boolean mayUse(ServerPlayer player, ItemStack stack) {
        return PRODUCTS.isEmpty() || may(player, PRODUCTS.get(BuiltInRegistries.ITEM.getKey(stack.getItem())));
    }

    private static boolean may(ServerPlayer player, Identifier property) {
        return property == null || has(player, property);
    }

    /** Reads the rules of the data as they are now; when a server starts and after a reload. */
    public static void read(MinecraftServer server) {
        Map<Identifier, JsonObject> files = new TreeMap<>();
        server.getResourceManager().listResources("property_rules", id -> id.getPath().endsWith(".json"))
                .forEach((file, resource) -> {
                    try (Reader reader = resource.openAsReader()) {
                        files.put(file, JsonParser.parseReader(reader).getAsJsonObject());
                    } catch (IOException | RuntimeException e) {
                        LOG.error("Wrong property rules {}", file, e);
                    }
                });
        take(files).forEach(LOG::error);
    }

    /** Takes the rules of the files in place of those before and tells what is wrong with them. */
    public static List<String> take(Map<Identifier, JsonObject> files) {
        MACHINES.clear();
        PRODUCTS.clear();
        List<String> wrong = new ArrayList<>();
        files.forEach((file, rules) -> {
            for (String kind : List.of("use_machine", "use_product")) {
                try {
                    read(file, rules, kind, kind.equals("use_machine") ? MACHINES : PRODUCTS, wrong);
                } catch (RuntimeException e) {
                    wrong.add("Property rules " + file + ": " + kind + " cannot be read: " + e.getMessage());
                }
            }
        });
        return wrong;
    }

    private static void read(Identifier file, JsonObject rules, String kind, Map<Identifier, Identifier> into,
                             List<String> wrong) {
        if (!rules.has(kind)) {
            return;
        }
        rules.getAsJsonObject(kind).entrySet().forEach(rule -> {
            Identifier property = Identifier.parse(rule.getValue().getAsString());
            into.put(Identifier.parse(rule.getKey()), property);
            if (PROVIDERS.stream().noneMatch(one -> one.knows(property))) {
                wrong.add("Property rules " + file + ": " + kind + " of " + rule.getKey() + " asks for " + property
                        + ", which no installed mod provides; nobody can do it until one does or the rule goes");
            }
        });
    }
}
