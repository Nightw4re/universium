package com.universium.astranavis.neoforge;

import com.universium.astranavis.AstraNavis;
import com.universium.astranavis.Content;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import com.universium.astranavis.air.Breathing;
import com.universium.astranavis.drill.AssemblyDrill;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import com.universium.astranavis.ship.ShipBlocks;
import com.universium.astranavis.ship.ShipEntity;
import com.universium.astranavis.ship.ShipAuto;
import com.universium.astranavis.ship.ShipGuns;
import com.universium.astranavis.ship.ShipKeys;
import com.universium.astranavis.ship.ShipStatus;
import com.universium.astranavis.ship.Shipyard;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod(AstraNavis.MOD_ID)
public final class AstraNavisNeoForge {
    public AstraNavisNeoForge(IEventBus modBus) {
        AstraNavis.init();
        Registration.register(modBus);
        // Pipes and other mods' transporters reach the store through this; hoppers need nothing.
        modBus.addListener(RegisterCapabilitiesEvent.class, event -> event.registerBlockEntity(Capabilities.Item.BLOCK,
                Content.ammoStore.get(), (store, side) -> VanillaContainerWrapper.of(store)));
        modBus.addListener(RegisterCapabilitiesEvent.class, event -> event.registerBlockEntity(Capabilities.Energy.BLOCK,
                Content.energyInterface.get(), (port, side) -> new EnergyPort(port)));
        modBus.addListener(RegisterPayloadHandlersEvent.class, event -> event.registrar("1")
                .playToClient(ShipBlocks.TYPE, ShipBlocks.CODEC)
                .playToClient(ShipStatus.TYPE, ShipStatus.CODEC)
                .playToServer(ShipGuns.TYPE, ShipGuns.CODEC,
                        (payload, context) -> Shipyard.guns((ServerPlayer) context.player(), payload))
                .playToServer(ShipAuto.TYPE, ShipAuto.CODEC,
                        (payload, context) -> Shipyard.auto((ServerPlayer) context.player(), payload))
                .playToServer(ShipKeys.TYPE, ShipKeys.CODEC,
                        (payload, context) -> Shipyard.keys((ServerPlayer) context.player(), payload)));
        Shipyard.network((player, message) -> {
            if (player.connection.hasChannel(message.type())) {
                PacketDistributor.sendToPlayer(player, message);
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.StartTracking.class, event -> {
            if (event.getTarget() instanceof ShipEntity ship && event.getEntity() instanceof ServerPlayer player
                    // Not to a connection without the mod, such as the pretend ones of game tests.
                    && player.connection.hasChannel(ShipBlocks.TYPE)) {
                ShipBlocks.pieces(ship.getId(), ship.parts())
                        .forEach(piece -> PacketDistributor.sendToPlayer(player, piece));
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, event -> {
            var result = AssemblyDrill.onBlock(event.getEntity(), event.getHand(), event.getPos());
            if (result != null) {
                event.setCancellationResult(result);
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> {
            Shipyard.tick(event.getServer());
            Breathing.tick(event.getServer());
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> Shipyard.stopping(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> {
            Shipyard.stopped(event.getServer());
            Breathing.stopped(event.getServer());
        });
    }
}
