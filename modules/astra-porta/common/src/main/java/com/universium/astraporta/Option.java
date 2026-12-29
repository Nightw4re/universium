package com.universium.astraporta;

import com.universium.astraporta.core.energy.Costs;
import com.universium.astraporta.core.geometry.GateScanner;
import java.util.function.Function;

/** Every number a server owner can set, so that all loaders offer the same file. */
public enum Option {
    SPAN("gates", "maxSpan", Settings.DEFAULT.limits().span(), 3, 512, "Widest opening in blocks, in either direction"),
    AREA("gates", "maxArea", Settings.DEFAULT.limits().area(), 1, 262144, "Largest opening in blocks"),
    BLOCKS("gates", "maxBlocks", Settings.DEFAULT.limits().blocks(), 9, 16384, "Most construction blocks of a gate"),
    CONNECTIONS("connections", "maxConnections", Settings.DEFAULT.maxConnections(), 1, 1024, "Connections at once"),
    CHUNKS("connections", "maxLoadedChunks", Settings.DEFAULT.maxChunks(), 50, 100000,
            "Chunks all connections may keep loaded together"),
    IDLE("connections", "idleSeconds", (int) Settings.DEFAULT.idleTicks() / 20, 1, 86400,
            "Closes after this long without a teleportation"),
    LONGEST("connections", "maxSeconds", (int) Settings.DEFAULT.maxTicks() / 20, 1, 86400, "Longest connection"),
    CHARACTER("connections", "ticksPerCharacter", Settings.DEFAULT.ticksPerCharacter(), 0, 1200,
            "Time the gate takes for one character of an address, 20 ticks are a second"),
    TRANSFER("energy", "transferPercent", Settings.DEFAULT.transferPercent(), 0, 100,
            "Share of the charged energy that arrives at the destination"),
    BASE("energy", "baseCost", Settings.DEFAULT.costs().base(), "Cost of any opening"),
    PER_BLOCK("energy", "costPerBlock", Settings.DEFAULT.costs().perBlock(),
            "Added per block of distance within a dimension"),
    PER_UNIT("energy", "costPerDimensionUnit", Settings.DEFAULT.costs().perDimensionUnit(),
            "Added per unit of virtual distance between dimensions"),
    GALAXY("energy", "costBetweenGalaxies", Settings.DEFAULT.costs().betweenGalaxies(),
            "Added when the galaxies differ"),
    SIZE("energy", "sizeWeight", Settings.DEFAULT.costs().sizeWeight(), 0, 10,
            "Added share per square root of the opening area"),
    UPKEEP("energy", "upkeepSeconds", (int) Settings.DEFAULT.costs().upkeepSeconds(), 1, 100000,
            "Upkeep of this many seconds costs as much as the opening"),
    CAPACITY("energy", "baseCapacity", Settings.DEFAULT.baseCapacity(), "Storage of a Core without capacitors"),
    INPUT("energy", "baseInput", Settings.DEFAULT.baseInput(), "FE a Core takes per tick"),
    ZERO_POINT("energy", "zeroPointPerSecond", Settings.DEFAULT.zeroPointPerSecond(),
            "FE a Zero Point Module gathers each second of real time; 0 turns it off"),
    SLOTS("energy", "upgradeSlots", Settings.DEFAULT.upgradeSlots(), 0, 18, "Upgrade slots of a Core"),
    BATTERY_CAPACITY("energy", "batteryCapacity", 8_000_000L, "Storage of a Gate Battery"),
    BATTERY_TRANSFER("energy", "batteryTransfer", 4_096L, "FE a Gate Battery takes and gives each tick"),
    SHIELD_CAPACITY("shield", "capacity", Settings.DEFAULT.shieldCapacity(),
            "Shield storage of a module without capacitors"),
    MAINTENANCE("shield", "maintenancePerSecond", Settings.DEFAULT.shieldPerSecond(), "Cost of a raised shield"),
    IMPACT("shield", "impactCost", Settings.DEFAULT.shieldImpact(), "Cost of repelling something small and slow"),
    REPEL("shield", "repelStrength", Settings.DEFAULT.repelStrength(), 0, 5, "Strength of the push back"),
    CONSOLE("wireless", "consoleRange", Settings.DEFAULT.consoleRange(), 1, 512,
            "From a console to its Core"),
    TABLET("wireless", "tabletRange", Settings.DEFAULT.tabletRange(), 1, 512, "From a player with a tablet to a Core"),
    RECENT("wireless", "recentDestinations", Settings.DEFAULT.recentDestinations(), 1, 8,
            "Destinations a Core with a memory module offers again"),
    AUTOMATION_PROTECTED("connections", "automationDialsProtected", 0, 0, 1,
            "1: machines may dial destinations that ask a property of the player"),
    WHOLE("generated", "gates", 1, 0, 1,
            "0: the world makes no finished gates; ruins and their chests stay, without the gate"),
    IN_LOOT("found", "inLoot", 1, 0, 1, "0: chests hold no writings with addresses"),
    BY_FISHING("found", "byFishing", 1, 0, 1, "0: nothing is fished out"),
    BY_ARCHAEOLOGY("found", "byArchaeology", 1, 0, 1, "0: nothing is brushed out"),
    RETURN("connections", "emergencyReturn", 0, 0, 1,
            "1: players may use /astraporta return to get back to the gate they last went through"),
    BREAKABLE("generated", "breakable", 1, 0, 1, "1: players can break gates the world made"),
    MOVABLE("generated", "coreMovable", 1, 0, 1, "1: the Core of such a gate works away from where the world put it"),
    EDITABLE("generated", "editable", 1, 0, 1,
            "1: players can rebuild such a gate and change its look; 0 keeps frame, nodes, interfaces and camouflage");

    public final String section;
    public final String key;
    /** An Integer, a Long or a Double; the file holds the same kind. */
    public final Number fallback;
    public final Number min;
    public final Number max;
    public final String comment;

    Option(String section, String key, Number fallback, Number min, Number max, String comment) {
        this.section = section;
        this.key = key;
        this.fallback = fallback;
        this.min = min;
        this.max = max;
        this.comment = comment;
    }

    /** An amount of energy: anything from nothing up. */
    Option(String section, String key, long fallback, String comment) {
        this(section, key, fallback, 0L, Long.MAX_VALUE / 4, comment);
    }

    public static String sectionComment(String section) {
        return switch (section) {
            case "gates" -> "Size of gates";
            case "connections" -> "Connections";
            case "energy" -> "Energy, in FE";
            case "shield" -> "Energy shield";
            case "found" -> "Where writings about gates are found";
            case "generated" -> "Gates made by the world, such as ruins";
            default -> "Wireless control, in blocks";
        };
    }

    public static Settings settings(Function<Option, Number> v) {
        return new Settings(
                new GateScanner.Limits(v.apply(SPAN).intValue(), v.apply(AREA).intValue(), v.apply(BLOCKS).intValue()),
                v.apply(CONNECTIONS).intValue(), v.apply(CHUNKS).intValue(), v.apply(IDLE).intValue() * 20L,
                v.apply(LONGEST).intValue() * 20L, v.apply(CHARACTER).intValue(), v.apply(TRANSFER).intValue(),
                new Costs(v.apply(BASE).longValue(), v.apply(PER_BLOCK).longValue(), v.apply(PER_UNIT).longValue(),
                        v.apply(GALAXY).longValue(), v.apply(SIZE).doubleValue(), v.apply(UPKEEP).intValue()),
                v.apply(CAPACITY).longValue(), v.apply(INPUT).longValue(), v.apply(SLOTS).intValue(),
                v.apply(SHIELD_CAPACITY).longValue(), v.apply(MAINTENANCE).longValue(), v.apply(IMPACT).longValue(),
                v.apply(REPEL).doubleValue(), v.apply(CONSOLE).intValue(), v.apply(TABLET).intValue(),
                v.apply(RECENT).intValue(), v.apply(BREAKABLE).intValue() != 0, v.apply(MOVABLE).intValue() != 0,
                v.apply(EDITABLE).intValue() != 0, v.apply(ZERO_POINT).longValue(),
                v.apply(BATTERY_CAPACITY).longValue(), v.apply(BATTERY_TRANSFER).longValue(),
                v.apply(AUTOMATION_PROTECTED).intValue() != 0,
                v.apply(WHOLE).intValue() != 0, v.apply(IN_LOOT).intValue() != 0,
                v.apply(BY_FISHING).intValue() != 0, v.apply(BY_ARCHAEOLOGY).intValue() != 0,
                v.apply(RETURN).intValue() != 0);
    }
}
