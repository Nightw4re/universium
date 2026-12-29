package com.universium.astraporta.world;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Content;
import com.universium.astraporta.block.CoreEntity;
import com.universium.astraporta.core.address.Addresses;
import com.universium.astraporta.gate.Blueprint;
import java.util.ArrayList;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.GateRegistry;
import com.universium.astraporta.gate.Upgrade;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/**
 * Destinations that data packs define. Each one is registered with its address at once and built when it is first
 * needed: when dialed, or when its chunks are loaded anyway. It is built once; taking it apart ends it.
 */
public final class ReservedGates {
    /**
     * Rows are drawn from the top down: C Core, N Node, F frame, I interface, dot opening, space nothing. The plane is
     * xy or yz (standing) or xz (lying); origin is the block of the lower left character. A standing gate with a room
     * gets a chamber of that depth on both sides, so that one can arrive deep underground.
     */
    public record Definition(String id, String dimension, BlockPos origin, String plane, List<String> rows,
                             List<Upgrade> upgrades, long energy, String address, String description, String hint,
                             int fragments, int room, String history, String warning, String puzzle,
                             String property) {
        BlockPos at(int column, int row) {
            int up = rows.size() - 1 - row;
            return switch (plane) {
                case "yz" -> origin.offset(0, up, column);
                case "xz" -> origin.offset(column, 0, up);
                default -> origin.offset(column, up, 0);
            };
        }

        public @Nullable BlockPos core() {
            for (int row = 0; row < rows.size(); row++) {
                int column = rows.get(row).indexOf('C');
                if (column >= 0) {
                    return at(column, row);
                }
            }
            return null;
        }
    }

    public record Found(Definition definition, String address) {
    }

    private static volatile Map<String, Definition> definitions = Map.of();

    /** A dimension no data pack gives a gate gets this one, so that there is always a way out of it. */
    private static final String DEFAULT = "astraporta:default/";
    private static final List<String> DEFAULT_ROWS = List.of(" NNN ", "N...N", "N...N", "N...F", " FCF ");
    private static final int DEFAULT_ROOM = 4;
    private static final long DEFAULT_ENERGY = 40_000_000;
    /** Far from the point where dimensions put their entrance and players their first base. */
    private static final int DEFAULT_AWAY = 3_000;
    private static final int DEFAULT_HEIGHT = 64;
    /** A chunk players spent this long in may hold something of theirs. */
    private static final long USED_TICKS = 1_200;
    private static final int STEP_ASIDE = 512;

    private ReservedGates() {
    }

    public static void define(List<Definition> list) {
        Map<String, Definition> map = new LinkedHashMap<>();
        list.forEach(definition -> map.put(definition.id(), definition));
        definitions = map;
    }

    public static List<Definition> definitions() {
        return List.copyOf(definitions.values());
    }

    public static @Nullable Definition definition(String id) {
        return definitions.get(id);
    }

    /** Gives every definition that has none yet its record and address. */
    public static void register(MinecraftServer server, GateRegistry registry) {
        boolean whole = AstraPorta.settings().generatedGates();
        for (Definition definition : definitions.values()) {
            // The gates this mod brings are finished gates; those of other data are the profile's own choice.
            if (!whole && definition.id().startsWith(AstraPorta.MOD_ID + ":") || definition.core() == null
                    || registry.all().stream().anyMatch(g -> g.definition.equals(definition.id()))) {
                continue;
            }
            String wanted = Addresses.parse(definition.address()).orElse(null);
            GateRecord record = wanted != null && registry.byAddress(wanted) == null
                    ? registry.create(wanted) : registry.create();
            record.definition = definition.id();
            record.kind(GateRecord.Kind.GENERATED);
            record.access.open(true);
            record.place(definition.dimension(), definition.core());
            record.state(GateRecord.State.RESERVED);
        }
        for (ServerLevel level : whole ? server.getAllLevels() : List.<ServerLevel>of()) {
            String dimension = level.dimension().identifier().toString();
            String id = DEFAULT + dimension;
            if (definitions.values().stream().anyMatch(d -> d.dimension().equals(dimension))
                    || registry.all().stream().anyMatch(g -> g.definition.equals(id))) {
                continue;
            }
            GateRecord record = registry.create();
            record.definition = id;
            record.kind(GateRecord.Kind.GENERATED);
            record.access.open(true);
            WorldBorder border = level.getWorldBorder();
            int x = (int) Math.max(border.getMinX() + 64, Math.min(border.getMaxX() - 64, DEFAULT_AWAY));
            int z = (int) Math.max(border.getMinZ() + 64, Math.min(border.getMaxZ() - 64, DEFAULT_AWAY));
            int height = Math.clamp(DEFAULT_HEIGHT, level.getMinY() + 8, level.getMaxY() - 16);
            record.place(dimension, new BlockPos(x, height, z));
            record.state(GateRecord.State.RESERVED);
        }
    }

    private static boolean used(ServerLevel level, Definition definition) {
        BlockPos from = definition.origin().offset(-1, 0, -definition.room() - 1);
        BlockPos to = definition.origin().offset(5, 0, definition.room() + 1);
        for (int x = from.getX() >> 4; x <= to.getX() >> 4; x++) {
            for (int z = from.getZ() >> 4; z <= to.getZ() >> 4; z++) {
                if (level.getChunk(x, z).getInhabitedTime() > USED_TICKS) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void stepAside(ServerLevel level, GateRecord record) {
        WorldBorder border = level.getWorldBorder();
        int x = record.pos().getX() + STEP_ASIDE;
        if (x > border.getMaxX() - 64) {
            x = (int) border.getMinX() + 64;
        }
        record.place(record.dimension(), new BlockPos(x, record.pos().getY(), record.pos().getZ()));
        record.state(GateRecord.State.RESERVED);
    }

    private static @Nullable Definition definitionOf(GateRecord record) {
        if (!record.definition.startsWith(DEFAULT)) {
            return definitions.get(record.definition);
        }
        return new Definition(record.definition, record.dimension(), record.pos().offset(-2, 0, 0), "xy",
                DEFAULT_ROWS, List.of(), DEFAULT_ENERGY, "", "", "", 1, DEFAULT_ROOM, "", "", "", "");
    }

    /** The gate as its drawing has it, whatever players have made of it since it was built. */
    private static Blueprint plan(Definition definition) {
        BlockPos core = definition.core();
        List<Blueprint.Part> parts = new ArrayList<>();
        for (int row = 0; row < definition.rows().size(); row++) {
            for (int column = 0; column < definition.rows().get(row).length(); column++) {
                char kind = definition.rows().get(row).charAt(column);
                if (kind != ' ') {
                    parts.add(new Blueprint.Part(definition.at(column, row).subtract(core), kind));
                }
            }
        }
        return new Blueprint(new GateRecord.Place(definition.dimension(), core), parts);
    }

    public static @Nullable Found random(GateRegistry registry, RandomSource random, boolean fragment) {
        List<Found> found = registry.all().stream()
                .filter(g -> definitions.containsKey(g.definition))
                .map(g -> new Found(definitions.get(g.definition), g.address))
                .filter(f -> !fragment || f.definition().fragments() > 1)
                .toList();
        return found.isEmpty() ? null : found.get(random.nextInt(found.size()));
    }

    /** How many chunks around the Core the definition reaches. */
    public static int reach(GateRecord record) {
        Definition definition = definitionOf(record);
        if (definition == null) {
            return 1;
        }
        int size = definition.rows().size();
        for (String row : definition.rows()) {
            size = Math.max(size, row.length());
        }
        return (size + definition.room() >> 4) + 1;
    }

    /** Builds a reserved gate whose chunks are loaded. False when it cannot be built. */
    public static boolean place(ServerLevel level, GateRecord record) {
        Definition definition = definitionOf(record);
        if (definition == null || record.state() != GateRecord.State.RESERVED) {
            return false;
        }
        for (int row = 0; row < definition.rows().size(); row++) {
            for (int column = 0; column < definition.rows().get(row).length(); column++) {
                BlockPos pos = definition.at(column, row);
                if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos)) {
                    return false;
                }
            }
        }
        BlockPos core = definition.core();
        if (record.definition.startsWith(DEFAULT) && used(level, definition)) {
            stepAside(level, record);
            return false;
        }
        if (definition.room() > 0 && !definition.plane().equals("xz") && !room(level, definition)) {
            return false;
        }
        for (int row = 0; row < definition.rows().size(); row++) {
            for (int column = 0; column < definition.rows().get(row).length(); column++) {
                Block block = switch (definition.rows().get(row).charAt(column)) {
                    case 'C' -> Content.core.get();
                    case 'N' -> Content.node.get();
                    case 'F' -> Content.frame.get();
                    case 'I' -> Content.gateInterface.get();
                    case '.' -> Blocks.AIR;
                    default -> null;
                };
                if (block != null) {
                    level.setBlock(definition.at(column, row), block.defaultBlockState(), 3);
                }
            }
        }
        if (!(level.getBlockEntity(core) instanceof CoreEntity entity)) {
            return false;
        }
        record.place(level.dimension().identifier().toString(), core);
        // First, so that the upgrades of a data pack cannot take its slot.
        record.insert(Upgrade.ZERO_POINT);
        definition.upgrades().forEach(record::insert);
        record.energy.add(definition.energy());
        record.changed();
        entity.take(record);
        record.blueprint(plan(definition));
        return true;
    }

    /** A walled chamber around the gate, its floor level with the lower edge of the opening. */
    private static boolean room(ServerLevel level, Definition definition) {
        int width = definition.rows().stream().mapToInt(String::length).max().orElse(0);
        int height = definition.rows().size();
        int depth = definition.room() + 1;
        boolean alongZ = definition.plane().equals("yz");
        Map<BlockPos, Block> blocks = new LinkedHashMap<>();
        for (int column = -1; column <= width; column++) {
            for (int up = 0; up <= height; up++) {
                for (int off = -depth; off <= depth; off++) {
                    BlockPos pos = definition.origin().offset(alongZ ? off : column, up, alongZ ? column : off);
                    if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos)) {
                        return false;
                    }
                    boolean wall = column == -1 || column == width || up == 0 || up == height
                            || Math.abs(off) == depth;
                    // The drawing itself is built afterwards.
                    if (off != 0 || wall) {
                        blocks.put(pos, wall ? Blocks.STONE_BRICKS : Blocks.AIR);
                    }
                }
            }
        }
        blocks.forEach((pos, block) -> level.setBlock(pos, block.defaultBlockState(), 3));
        return true;
    }

    /** Builds the reserved gates whose chunks happen to be loaded. */
    public static void tick(MinecraftServer server, GateRegistry registry) {
        register(server, registry);
        for (GateRecord record : List.copyOf(registry.all())) {
            if (record.state() != GateRecord.State.RESERVED) {
                // Gates built before blueprints were kept.
                if (record.blueprint() == null && definitionOf(record) instanceof Definition built
                        && built.core() != null) {
                    record.blueprint(plan(built));
                }
                continue;
            }
            Identifier id = Identifier.tryParse(record.dimension());
            ServerLevel level = id == null ? null
                    : server.getLevel(ResourceKey.<Level>create(Registries.DIMENSION, id));
            if (level != null && level.isLoaded(record.pos()) && place(level, record)) {
                AstraPorta.LOGGER.info("Built reserved gate {}", record.definition);
            }
        }
    }
}
