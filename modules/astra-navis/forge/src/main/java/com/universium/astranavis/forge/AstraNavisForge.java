package com.universium.astranavis.forge;

import com.universium.astranavis.AstraNavis;
import com.universium.astranavis.Setup;
import com.universium.astranavis.air.Breathing;
import com.universium.astranavis.drill.AssemblyDrill;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.universium.astranavis.forge.client.AstraNavisForgeClient;
import com.universium.astranavis.ship.ShipEntity;
import com.universium.astranavis.ship.Shipyard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(AstraNavis.MOD_ID)
public final class AstraNavisForge {
    public AstraNavisForge(FMLJavaModLoadingContext context) {
        var modBus = context.getModBusGroup();
        AstraNavis.init();
        Registration registration = new Registration();
        Setup.register(registration);
        registration.register(modBus);
        Network.register();
        EnergyPort.register();
        Shipyard.network((player, message) -> Network.send(player, message));
        // Returning true cancels the use of the block, so that a chest or a door can be a corner of a box.
        PlayerInteractEvent.RightClickBlock.BUS.addListener(event -> {
            var result = AssemblyDrill.onBlock(event.getEntity(), event.getHand(), event.getPos());
            if (result == null) {
                return false;
            }
            event.setCancellationResult(result);
            return true;
        });
        TickEvent.ServerTickEvent.Post.BUS.addListener(event -> {
            Shipyard.tick(event.server());
            Breathing.tick(event.server());
        });
        ServerStoppingEvent.BUS.addListener(event -> Shipyard.stopping(event.getServer()));
        ServerStoppedEvent.BUS.addListener(event -> {
            Shipyard.stopped(event.getServer());
            Breathing.stopped(event.getServer());
        });
        PlayerEvent.StartTracking.BUS.addListener(event -> {
            if (event.getTarget() instanceof ShipEntity ship && event.getEntity() instanceof ServerPlayer player) {
                Network.send(player, ship);
            }
        });
        if (FMLEnvironment.dist == Dist.CLIENT) {
            AstraNavisForgeClient.register(modBus);
        }
    }
}
