package com.universium.astraporta.forge;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Platform;
import com.universium.astraporta.Setup;
import com.universium.astraporta.item.CoreItem;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import com.universium.astraporta.ui.GateCommand;
import com.universium.astraporta.Settings;
import com.universium.astraporta.forge.client.AstraPortaForgeClient;
import com.universium.astraporta.world.ExplorationData;
import com.universium.astraporta.world.Finds;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(AstraPorta.MOD_ID)
public final class AstraPortaForge implements Platform {
    public AstraPortaForge(FMLJavaModLoadingContext context) {
        var modBus = context.getModBusGroup();
        AstraPorta.init(this);
        Registration registration = new Registration();
        Setup.register(registration);
        registration.register(modBus);
        FindModifier.register(modBus);
        context.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        Network.register();
        ForgePorts.register();
        TickEvent.ServerTickEvent.Post.BUS.addListener(event -> AstraPorta.serverTick(event.server()));
        ServerStoppingEvent.BUS.addListener(event -> AstraPorta.serverStopping(event.getServer()));
        EntityJoinLevelEvent.BUS.addListener((EntityJoinLevelEvent event) -> {
            CoreItem.protect(event.getEntity());
        });
        AddReloadListenerEvent.BUS.addListener(
                event -> ExplorationData.listeners((id, listener) -> event.addListener(listener)));
        LootTableLoadEvent.BUS.addListener(event -> {
            var pool = Finds.pool(event.getName());
            if (pool != null) {
                event.getTable().addPool(pool.build());
            }
        });
        RegisterCommandsEvent.BUS.addListener(event -> GateCommand.register(event.getDispatcher()));
        if (FMLEnvironment.dist == Dist.CLIENT) {
            AstraPortaForgeClient.register(modBus);
        }
    }

    @Override
    public String loaderName() {
        return "Forge";
    }

    @Override
    public Settings settings() {
        return ServerConfig.read();
    }

    @Override
    public boolean isRealPlayer(ServerPlayer player) {
        // Forge has no class for fake players; the ones mods make are not on the player list of the server.
        return player.level().getServer().getPlayerList().getPlayer(player.getUUID()) == player;
    }

    @Override
    public void send(ServerPlayer player, CustomPacketPayload payload) {
        Network.send(player, payload);
    }
}
