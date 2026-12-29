package com.universium.astraporta.forge;

import net.minecraftforge.registries.MissingMappingsEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Registry;
import com.universium.astraporta.Content;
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
        // Forge has no aliases: the old id is moved as a world is read.
        MissingMappingsEvent.BUS.addListener(event -> {
            moved(event, Registries.BLOCK);
            moved(event, Registries.ITEM);
        });
        FindModifier.register(modBus);
        context.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        Network.register();
        ForgePorts.register();
        TickEvent.ServerTickEvent.Post.BUS.addListener(event -> AstraPorta.serverTick(event.server()));
        ServerStoppingEvent.BUS.addListener(event -> AstraPorta.serverStopping(event.getServer()));
        com.universium.astraporta.gate.Claims.add((level, pos, player) -> {
            var state = level.getBlockState(pos);
            // Forge has no fake player of its own: without a player only the placing can be announced.
            return (player == null || !net.minecraftforge.event.level.BlockEvent.BreakEvent.BUS.post(
                    new net.minecraftforge.event.level.BlockEvent.BreakEvent(level, pos, state, player,
                            net.minecraftforge.common.util.Result.DEFAULT)))
                    && !net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent.BUS.post(
                            new net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent(
                                    net.minecraftforge.common.util.BlockSnapshot.create(level.dimension(), level, pos),
                                    state, player));
        });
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

    private static <T> void moved(MissingMappingsEvent event, ResourceKey<? extends Registry<T>> kind) {
        if (!event.getKey().equals(kind)) {
            return;
        }
        for (MissingMappingsEvent.Mapping<T> missing : event.getMappings(kind, AstraPorta.MOD_ID)) {
            if (missing.getKey().equals(Content.SOURCE_WAS) && missing.getRegistry().containsKey(Content.SOURCE_NOW)) {
                missing.remap(missing.getRegistry().getValue(Content.SOURCE_NOW));
            }
        }
    }
}

