package com.universium.astrafabrica.neoforge;

import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.fml.ModList;
import com.universium.astrafabrica.machine.MachineBlockEntity;
import com.universium.astrafabrica.api.PlayerProperties;
import com.universium.astrafabrica.Product;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import com.universium.astrafabrica.SyncedRecipes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import com.universium.astrafabrica.camo.Camouflage;
import com.universium.astrafabrica.api.Outlines;
import com.universium.astrafabrica.camo.CamoLooks;
import com.universium.astrafabrica.outline.ShownOutline;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import com.universium.astrafabrica.shield.ShieldBlock;
import com.universium.astrafabrica.motion.Claims;
import com.universium.astrafabrica.motion.Motion;
import com.universium.astrafabrica.drill.Drill;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import com.universium.astrafabrica.block.CreativeSourceBlock;
import com.universium.astrafabrica.AstraFabrica;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.air.Breathing;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod(AstraFabrica.MOD_ID)
public final class AstraFabricaNeoForge {
    public AstraFabricaNeoForge(IEventBus modBus) {
        Registration.register(modBus);
        Claims.loader = new NeoForgeClaims();
        MachineBlockEntity.pipes = (level, pos, side, stack) -> {
            var handler = level.getCapability(Capabilities.Item.BLOCK, pos, side);
            if (handler == null) {
                return 0;
            }
            try (Transaction transaction = Transaction.openRoot()) {
                int moved = ResourceHandlerUtil.insertStacking(handler, ItemResource.of(stack), stack.getCount(),
                        transaction);
                transaction.commit();
                return moved;
            }
        };
        MachineBlockEntity.pours = (level, pos, side, fluid, amount) -> {
            var handler = level.getCapability(Capabilities.Fluid.BLOCK, pos, side);
            if (handler == null) {
                return 0;
            }
            try (Transaction transaction = Transaction.openRoot()) {
                int moved = ResourceHandlerUtil.insertStacking(handler, FluidResource.of(fluid), amount, transaction);
                transaction.commit();
                return moved;
            }
        };
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, event -> PlayerProperties.read(event.getServer()));
        NeoForge.EVENT_BUS.addListener(OnDatapackSyncEvent.class, event -> {
            event.sendRecipes(SyncedRecipes.types());
            // Without a player it is a reload.
            if (event.getPlayer() == null) {
                PlayerProperties.read(event.getPlayerList().getServer());
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickItem.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player && Product.refused(player, event.getItemStack())) {
                event.setCancellationResult(InteractionResult.FAIL);
                event.setCanceled(true);
            }
        });
        if (ModList.get().isLoaded("ae2")) {
            modBus.addListener(RegisterCapabilitiesEvent.class, Ae2::register);
        }
        CreativeSourceBlock.feed = (level, pos, side, most) -> {
            var energy = level.getCapability(Capabilities.Energy.BLOCK, pos, side);
            if (energy != null) {
                try (Transaction transaction = Transaction.openRoot()) {
                    int taken = energy.insert((int) Math.min(most, Integer.MAX_VALUE), transaction);
                    transaction.commit();
                    return taken;
                }
            }
            return 0;
        };
        modBus.addListener(RegisterCapabilitiesEvent.class, event -> event.registerBlockEntity(Capabilities.Energy.BLOCK,
                Content.energyInterface.get(), (port, side) -> new EnergyPort(port, side)));
        modBus.addListener(RegisterCapabilitiesEvent.class, event -> {
            event.registerBlockEntity(Capabilities.Energy.BLOCK, Content.dynamo.get(),
                    (store, side) -> new EnergyPort(store, side));
            event.registerBlockEntity(Capabilities.Energy.BLOCK, Content.stellarGenerator.get(),
                    (store, side) -> new EnergyPort(store, side));
        });
        modBus.addListener(RegisterCapabilitiesEvent.class, event -> Content.machines.values().forEach(machine -> {
            event.registerBlockEntity(Capabilities.Energy.BLOCK, machine.get(), (store, side) -> new EnergyPort(store, side));
            event.registerBlockEntity(Capabilities.Item.BLOCK, machine.get(),
                    (store, side) -> new WorldlyContainerWrapper(store, side));
        }));
        modBus.addListener(RegisterCapabilitiesEvent.class, event -> {
            Content.machines.values().forEach(machine -> event.registerBlockEntity(Capabilities.Fluid.BLOCK,
                    machine.get(), (store, side) -> new TankPort(store, side)));
            event.registerBlockEntity(Capabilities.Fluid.BLOCK, Content.reservoir.get(),
                    (store, side) -> new TankPort(store, side));
            event.registerBlockEntity(Capabilities.Fluid.BLOCK, Content.stellarGenerator.get(),
                    (store, side) -> new TankPort(store, side));
        });
        // Pipes and other mods' transporters reach the store through this; hoppers need nothing.
        modBus.addListener(RegisterCapabilitiesEvent.class, event -> event.registerBlockEntity(Capabilities.Item.BLOCK,
                Content.ammoStore.get(), (store, side) -> VanillaContainerWrapper.of(store)));
        modBus.addListener(RegisterCapabilitiesEvent.class, event -> event.registerBlockEntity(Capabilities.Item.BLOCK,
                Content.dynamo.get(), (dynamo, side) -> VanillaContainerWrapper.of(dynamo)));
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, event -> {
            var result = Product.onBlock(event.getEntity(), event.getHand(), event.getHitVec());
            if (result == null) {
                result = Drill.onBlock(event.getEntity(), event.getHand(), event.getPos());
            }
            if (result == null) {
                result = Camouflage.onBlock(event.getEntity(), event.getHand(), event.getPos());
            }
            if (result != null) {
                event.setCancellationResult(result);
                event.setCanceled(true);
            }
        });
        // Spells have nothing flying that a shield could meet: they are met as they would hurt.
        NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, event -> {
            if (ShieldBlock.wards(event.getEntity(), event.getSource())) {
                event.setCanceled(true);
            }
        });
        modBus.addListener(RegisterPayloadHandlersEvent.class, event -> event.registrar("1").optional()
                .playToClient(CamoLooks.TYPE, CamoLooks.CODEC)
                .playToClient(ShownOutline.TYPE, ShownOutline.CODEC));
        Outlines.network((player, message) -> {
            if (player.connection.hasChannel(ShownOutline.TYPE)) {
                PacketDistributor.sendToPlayer(player, message);
            }
        });
        Camouflage.network((player, message) -> {
            if (!player.connection.hasChannel(CamoLooks.TYPE)) {
                return false;
            }
            PacketDistributor.sendToPlayer(player, message);
            return true;
        });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> Camouflage.tick(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> Camouflage.stopped(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> Breathing.tick(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> Breathing.stopped(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> Motion.tick(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> Motion.stopped(event.getServer()));
    }
}
