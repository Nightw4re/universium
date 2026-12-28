package com.universium.astraporta;

import com.universium.astrafabrica.api.Camouflages;
import com.universium.astraporta.block.CamoEntity;
import com.universium.astraporta.block.CoreEntity;
import com.universium.astraporta.block.GateBlock;
import com.universium.astraporta.gate.GateRegistry;
import com.universium.astraporta.world.ReservedGates;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** What every mod loader shares. */
public final class AstraPorta {
    public static final String MOD_ID = "astraporta";
    public static final Logger LOGGER = LoggerFactory.getLogger("Astra Porta");
    private static Platform platform;

    private AstraPorta() {
    }

    /** Called once by the entry point of the loader. */
    public static void init(Platform loader) {
        platform = loader;
        Camouflages.rule(GateBlock::disguise);
        LOGGER.info("Astra Porta loaded on {}", loader.loaderName());
    }

    public static Platform platform() {
        return platform;
    }

    /** To be run at the end of every server tick. */
    public static void serverTick(MinecraftServer server) {
        GateRegistry registry = GateRegistry.get(server);
        if (server.getTickCount() % 20 == 0) {
            ReservedGates.tick(server, registry);
            long now = System.currentTimeMillis();
            registry.all().forEach(gate -> gate.recharge(now));
        }
        CoreEntity.checkAppeared(server);
        CamoEntity.showAppeared();
        registry.connections(server).tick();
    }

    public static void serverStopping(MinecraftServer server) {
        GateRegistry.get(server).connections(server).stop();
        CamoEntity.forgetAppeared();
    }

    public static Settings settings() {
        return platform.settings();
    }
}
