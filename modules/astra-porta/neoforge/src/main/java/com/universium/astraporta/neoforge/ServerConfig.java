package com.universium.astraporta.neoforge;

import com.universium.astraporta.Settings;
import com.universium.astraporta.core.energy.Costs;
import com.universium.astraporta.core.geometry.GateScanner;
import net.neoforged.neoforge.common.ModConfigSpec;

/** The server configuration of the mod. */
final class ServerConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final Settings D = Settings.DEFAULT;

    static {
        BUILDER.comment("Size of gates").push("gates");
    }

    static final ModConfigSpec.IntValue SPAN = integer("maxSpan", D.limits().span(), 3, 512,
            "Widest opening in blocks, in either direction");
    static final ModConfigSpec.IntValue AREA = integer("maxArea", D.limits().area(), 1, 262144,
            "Largest opening in blocks");
    static final ModConfigSpec.IntValue BLOCKS = integer("maxBlocks", D.limits().blocks(), 9, 16384,
            "Most construction blocks of a gate");

    static {
        BUILDER.pop().comment("Connections").push("connections");
    }

    private static final ModConfigSpec.IntValue CONNECTIONS = integer("maxConnections", D.maxConnections(), 1, 1024,
            "Connections at once");
    static final ModConfigSpec.IntValue CHUNKS = integer("maxLoadedChunks", D.maxChunks(), 50, 100000,
            "Chunks all connections may keep loaded together");
    private static final ModConfigSpec.IntValue IDLE = integer("idleSeconds", (int) D.idleTicks() / 20, 1, 86400,
            "Closes after this long without a teleportation");
    private static final ModConfigSpec.IntValue LONGEST = integer("maxSeconds", (int) D.maxTicks() / 20, 1, 86400,
            "Longest connection");
    private static final ModConfigSpec.IntValue CHARACTER = integer("ticksPerCharacter", D.ticksPerCharacter(), 0,
            1200, "Time the gate takes for one character of an address, 20 ticks are a second");

    static {
        BUILDER.pop().comment("Energy, in FE").push("energy");
    }

    static final ModConfigSpec.IntValue TRANSFER = integer("transferPercent", D.transferPercent(), 0, 100,
            "Share of the charged energy that arrives at the destination");
    private static final ModConfigSpec.LongValue BASE = number("baseCost", D.costs().base(), "Cost of any opening");
    private static final ModConfigSpec.LongValue PER_BLOCK = number("costPerBlock", D.costs().perBlock(),
            "Added per block of distance within a dimension");
    private static final ModConfigSpec.LongValue PER_UNIT = number("costPerDimensionUnit",
            D.costs().perDimensionUnit(), "Added per unit of virtual distance between dimensions");
    private static final ModConfigSpec.LongValue GALAXY = number("costBetweenGalaxies", D.costs().betweenGalaxies(),
            "Added when the galaxies differ");
    private static final ModConfigSpec.DoubleValue SIZE = BUILDER
            .comment("Added share per square root of the opening area")
            .defineInRange("sizeWeight", D.costs().sizeWeight(), 0, 10);
    private static final ModConfigSpec.IntValue UPKEEP = integer("upkeepSeconds", (int) D.costs().upkeepSeconds(), 1,
            100000, "Upkeep of this many seconds costs as much as the opening");
    private static final ModConfigSpec.LongValue CAPACITY = number("baseCapacity", D.baseCapacity(),
            "Storage of a Core without capacitors");
    private static final ModConfigSpec.LongValue INPUT = number("baseInput", D.baseInput(), "FE a Core takes per tick");
    private static final ModConfigSpec.IntValue SLOTS = integer("upgradeSlots", D.upgradeSlots(), 0, 64,
            "Upgrade slots of a Core");

    static {
        BUILDER.pop().comment("Energy shield").push("shield");
    }

    private static final ModConfigSpec.LongValue SHIELD_CAPACITY = number("capacity", D.shieldCapacity(),
            "Shield storage of a module without capacitors");
    private static final ModConfigSpec.LongValue MAINTENANCE = number("maintenancePerSecond", D.shieldPerSecond(),
            "Cost of a raised shield");
    private static final ModConfigSpec.LongValue IMPACT = number("impactCost", D.shieldImpact(),
            "Cost of repelling something small and slow");
    private static final ModConfigSpec.DoubleValue REPEL = BUILDER.comment("Strength of the push back")
            .defineInRange("repelStrength", D.repelStrength(), 0, 5);

    static {
        BUILDER.pop().comment("Wireless control, in blocks").push("wireless");
    }

    private static final ModConfigSpec.IntValue CONTROLLER = integer("controllerRange", D.controllerRange(), 1, 512,
            "From a controller to its Core");
    private static final ModConfigSpec.IntValue TABLET = integer("tabletRange", D.tabletRange(), 1, 512,
            "From a player with a tablet to a Core");

    static {
        BUILDER.pop();
    }

    private static final ModConfigSpec.BooleanValue VISION = BUILDER
            .comment("Whether destinations may be seen through gates, where a mod that draws it is installed")
            .define("portalView", true);

    static final ModConfigSpec SPEC = BUILDER.build();

    static boolean vision() {
        return SPEC.isLoaded() && VISION.get();
    }

    private static ModConfigSpec.IntValue integer(String name, int value, int min, int max, String comment) {
        return BUILDER.comment(comment).defineInRange(name, value, min, max);
    }

    private static ModConfigSpec.LongValue number(String name, long value, String comment) {
        return BUILDER.comment(comment).defineInRange(name, value, 0L, Long.MAX_VALUE / 4);
    }

    private ServerConfig() {
    }

    static Settings read() {
        if (!SPEC.isLoaded()) {
            return D;
        }
        return new Settings(new GateScanner.Limits(SPAN.get(), AREA.get(), BLOCKS.get()), CONNECTIONS.get(),
                CHUNKS.get(), IDLE.get() * 20L, LONGEST.get() * 20L, CHARACTER.get(), TRANSFER.get(),
                new Costs(BASE.get(), PER_BLOCK.get(), PER_UNIT.get(), GALAXY.get(), SIZE.get(), UPKEEP.get()),
                CAPACITY.get(), INPUT.get(), SLOTS.get(), SHIELD_CAPACITY.get(), MAINTENANCE.get(), IMPACT.get(),
                REPEL.get(), CONTROLLER.get(), TABLET.get());
    }
}
