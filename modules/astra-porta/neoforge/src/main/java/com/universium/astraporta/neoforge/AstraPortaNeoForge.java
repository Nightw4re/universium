package com.universium.astraporta.neoforge;

import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.core.geometry.GateShape;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import com.universium.astraporta.connection.GateDataPort;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import com.universium.astraporta.ui.GateCommand;
import com.universium.astraporta.AstraPorta;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.ModList;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.BuiltInRegistries;
import com.universium.astraporta.Content;
import com.universium.astraporta.Platform;
import com.universium.astraporta.Settings;
import com.universium.astraporta.block.InterfaceBlock;
import com.universium.astraporta.core.energy.Costs;
import com.universium.astraporta.gate.GateRegistry;
import com.universium.astraporta.ui.GateActionPayload;
import com.universium.astraporta.ui.GateControl;
import com.universium.astraporta.ui.GateViewPayload;
import com.universium.astraporta.world.ReservedGates;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(AstraPorta.MOD_ID)
public final class AstraPortaNeoForge implements Platform {
    public AstraPortaNeoForge(IEventBus modBus, ModContainer container) {
        AstraPorta.init(this);
        Registration.register(modBus);
        FindModifier.register(modBus);
        container.registerConfig(ModConfig.Type.SYNCED, ServerConfig.SPEC);
        modBus.addListener(AstraPortaNeoForge::capabilities);
        modBus.addListener(AstraPortaNeoForge::payloads);
        if (ModList.get().isLoaded("ae2")) {
            modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(() ->
                    Ae2Link.register(BuiltInRegistries.ITEM.getValue(
                            Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "portal_tablet")))));
        }
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> tick(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> GateRegistry.get(event.getServer())
                .connections(event.getServer()).stop());
        NeoForge.EVENT_BUS.addListener(ExplorationData::addListeners);
        NeoForge.EVENT_BUS.addListener(Loot::add);
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, ViewFilter::join);
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class,
                event -> GateCommand.register(event.getDispatcher()));
    }

    private static void tick(MinecraftServer server) {
        GateRegistry registry = GateRegistry.get(server);
        if (server.getTickCount() % 20 == 0) {
            ReservedGates.tick(server, registry);
        }
        registry.connections(server).tick();
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Energy.BLOCK, Content.coreEntity.get(), (core, side) ->
                core.getLevel() instanceof ServerLevel level ? new GatePort(level.getServer(), core::bound) : null);
        event.registerBlock(Capabilities.Energy.BLOCK, (level, pos, state, entity, side) ->
                        level instanceof ServerLevel server
                                ? new GatePort(server.getServer(), () -> InterfaceBlock.gate(server, pos)) : null,
                Content.gateInterface.get());
        event.registerBlock(AstraPortaCapabilities.PORTAL_CONTROL, (level, pos, state, entity, context) ->
                        level instanceof ServerLevel server
                                ? new GateDataPort(server.getServer(), () -> InterfaceBlock.gate(server, pos)) : null,
                Content.gateInterface.get());
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(GateActionPayload.TYPE, GateActionPayload.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                GateControl.act(player, payload);
            }
        });
        registrar.playToClient(GateViewPayload.TYPE, GateViewPayload.CODEC);
    }

    @Override
    public String loaderName() {
        return "NeoForge";
    }

    @Override
    public Settings settings() {
        return ServerConfig.read();
    }

    @Override
    public boolean isRealPlayer(ServerPlayer player) {
        return !(player instanceof FakePlayer);
    }

    @Override
    public Costs.Point dimensionPoint(MinecraftServer server, String dimension) {
        return ExplorationData.point(dimension);
    }

    @Override
    public boolean openView(MinecraftServer server, GateRecord from, GateShape fromShape, GateRecord to,
                            GateShape toShape) {
        return ServerConfig.vision() && ModList.get().isLoaded("ipreforged")
                && PortalVision.open(server, from, fromShape, to, toShape);
    }

    @Override
    public void closeView(MinecraftServer server, GateRecord from, GateShape fromShape) {
        if (ModList.get().isLoaded("ipreforged")) {
            PortalVision.close(server, from, fromShape);
        }
    }

    @Override
    public boolean mayTravel(Entity entity) {
        return !entity.entityTags().contains("astraporta.no_travel");
    }

    @Override
    public void send(ServerPlayer player, CustomPacketPayload payload) {
        // A fake player or a test player has no client that could read it.
        if (player.connection.hasChannel(payload)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }
}
