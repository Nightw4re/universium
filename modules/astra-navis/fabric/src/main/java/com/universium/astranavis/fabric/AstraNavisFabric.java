package com.universium.astranavis.fabric;

import com.universium.astranavis.AstraNavis;
import com.universium.astranavis.Registrar;
import com.universium.astranavis.Setup;
import com.universium.astranavis.air.Breathing;
import com.universium.astranavis.drill.AssemblyDrill;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.world.InteractionResult;
import com.universium.astranavis.ship.ShipBlocks;
import com.universium.astranavis.ship.ShipAuto;
import com.universium.astranavis.ship.ShipGuns;
import com.universium.astranavis.ship.ShipStatus;
import com.universium.astranavis.ship.ShipEntity;
import com.universium.astranavis.ship.ShipKeys;
import com.universium.astranavis.ship.Shipyard;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class AstraNavisFabric implements ModInitializer {
    /** Registers at once, as Fabric does. */
    private static final class Registration implements Registrar {
        @Override
        @SuppressWarnings("unchecked")
        public <R, T extends R> Supplier<T> add(ResourceKey<Registry<R>> registry, String name,
                                                Function<ResourceKey<R>, T> create) {
            Registry<R> target = (Registry<R>) BuiltInRegistries.REGISTRY.getValue(registry.identifier());
            ResourceKey<R> key = ResourceKey.create(registry,
                    net.minecraft.resources.Identifier.fromNamespaceAndPath(AstraNavis.MOD_ID, name));
            T value = Registry.register(target, key, create.apply(key));
            return () -> value;
        }

        @Override
        public CreativeModeTab tab(Component title, Supplier<ItemStack> icon, List<Supplier<? extends Item>> items) {
            return FabricCreativeModeTab.builder().title(title).icon(icon)
                    .displayItems((parameters, output) -> items.forEach(entry -> output.accept(entry.get())))
                    .build();
        }
    }

    @Override
    public void onInitialize() {
        AstraNavis.init();
        Setup.register(new Registration());
        EnergyPort.register();
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            InteractionResult result = AssemblyDrill.onBlock(player, hand, hit.getBlockPos());
            return result == null ? InteractionResult.PASS : result;
        });
        PayloadTypeRegistry.clientboundPlay().register(ShipBlocks.TYPE, ShipBlocks.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ShipStatus.TYPE, ShipStatus.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ShipKeys.TYPE, ShipKeys.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ShipGuns.TYPE, ShipGuns.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ShipAuto.TYPE, ShipAuto.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ShipAuto.TYPE,
                (payload, context) -> Shipyard.auto(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(ShipGuns.TYPE,
                (payload, context) -> Shipyard.guns(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(ShipKeys.TYPE,
                (payload, context) -> Shipyard.keys(context.player(), payload));
        Shipyard.network((player, message) -> {
            if (ServerPlayNetworking.canSend(player, message.type())) {
                ServerPlayNetworking.send(player, message);
            }
        });
        EntityTrackingEvents.START_TRACKING.register((entity, player) -> {
            if (entity instanceof ShipEntity ship && ServerPlayNetworking.canSend(player, ShipBlocks.TYPE)) {
                ShipBlocks.pieces(ship.getId(), ship.parts())
                        .forEach(piece -> ServerPlayNetworking.send(player, piece));
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Shipyard.tick(server);
            Breathing.tick(server);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(Shipyard::stopping);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            Shipyard.stopped(server);
            Breathing.stopped(server);
        });
    }
}
