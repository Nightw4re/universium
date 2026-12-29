package com.universium.astraporta;

import com.universium.astraporta.core.energy.Costs;
import com.universium.astraporta.core.geometry.GateScanner;

/** The server configuration as the shared code reads it. */
public record Settings(
        GateScanner.Limits limits,
        int maxConnections,
        int maxChunks,
        long idleTicks,
        long maxTicks,
        int ticksPerCharacter,
        int transferPercent,
        Costs costs,
        long baseCapacity,
        long baseInput,
        int upgradeSlots,
        long shieldCapacity,
        long shieldPerSecond,
        long shieldImpact,
        double repelStrength,
        int consoleRange,
        int tabletRange,
        int recentDestinations,
        boolean generatedBreakable,
        boolean generatedCoreMovable,
        boolean generatedEditable,
        long zeroPointPerSecond,
        long batteryCapacity,
        long batteryTransfer,
        boolean automationDialsProtected,
        boolean generatedGates,
        boolean foundInLoot,
        boolean foundByFishing,
        boolean foundByArchaeology,
        boolean emergencyReturn) {

    public static final Settings DEFAULT = new Settings(new GateScanner.Limits(64, 2048, 512), 16, 2048, 1200, 6000,
            40, 50, Costs.DEFAULT, 50_000_000L, 1_000_000L, 8, 10_000_000L, 100_000L, 50_000L, 0.8, 16, 32, 3,
            true, true, true, 100L, 8_000_000L, 4_096L, false, true, true, true, true, false);
}
