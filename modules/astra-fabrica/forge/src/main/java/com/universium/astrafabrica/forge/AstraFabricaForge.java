package com.universium.astrafabrica.forge;

import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import com.universium.astrafabrica.machine.MachineBlockEntity;
import com.universium.astrafabrica.api.PlayerProperties;
import com.universium.astrafabrica.Product;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import com.universium.astrafabrica.camo.Camouflage;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import com.universium.astrafabrica.shield.ShieldBlock;
import com.universium.astrafabrica.motion.Claims;
import com.universium.astrafabrica.forge.client.AstraFabricaForgeClient;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import com.universium.astrafabrica.motion.Motion;
import com.universium.astrafabrica.drill.Drill;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import com.universium.astrafabrica.block.CreativeSourceBlock;
import com.universium.astrafabrica.AstraFabrica;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.Setup;
import com.universium.astrafabrica.air.Breathing;
import net.minecraft.core.registries.Registries;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.MissingMappingsEvent;

@Mod(AstraFabrica.MOD_ID)
public final class AstraFabricaForge {
    public AstraFabricaForge(FMLJavaModLoadingContext context) {
        Registration registration = new Registration();
        registration.fluidTypes();
        Setup.register(registration);
        registration.register(context.getModBusGroup());
        Claims.loader = new ForgeClaims();
        EnergyPort.register();
        TankPort.register();
        ItemPort.register();
        if (FMLEnvironment.dist == Dist.CLIENT) {
            AstraFabricaForgeClient.register(context.getModBusGroup());
        }
        MachineBlockEntity.pipes = (level, pos, side, stack) -> {
            var entity = level.getBlockEntity(pos);
            if (entity == null) {
                return 0;
            }
            return entity.getCapability(ForgeCapabilities.ITEM_HANDLER, side).map(handler ->
                    stack.getCount() - ItemHandlerHelper.insertItemStacked(handler, stack.copy(), false).getCount())
                    .orElse(0);
        };
        MachineBlockEntity.pours = (level, pos, side, fluid, amount) -> {
            var entity = level.getBlockEntity(pos);
            return entity == null ? 0 : entity.getCapability(ForgeCapabilities.FLUID_HANDLER, side).map(handler ->
                    handler.fill(new FluidStack(fluid, amount), IFluidHandler.FluidAction.EXECUTE)).orElse(0);
        };
        ServerStartedEvent.BUS.addListener(event -> PlayerProperties.read(event.getServer()));
        OnDatapackSyncEvent.BUS.addListener(event -> {
            // Without a player it is a reload.
            if (event.getPlayer() == null) {
                PlayerProperties.read(event.getPlayerList().getServer());
            }
        });
        PlayerInteractEvent.RightClickItem.BUS.addListener(event -> {
            if (event.getEntity() instanceof ServerPlayer player && Product.refused(player, event.getItemStack())) {
                event.setCancellationResult(InteractionResult.FAIL);
                return true;
            }
            return false;
        });
        CreativeSourceBlock.feed = (level, pos, side, most) -> {
            var entity = level.getBlockEntity(pos);
            if (entity == null) {
                return 0;
            }
            int offered = (int) Math.min(most, Integer.MAX_VALUE);
            return entity.getCapability(ForgeCapabilities.ENERGY, side)
                    .map(energy -> energy.receiveEnergy(offered, false)).orElse(0);
        };
        PlayerInteractEvent.RightClickBlock.BUS.addListener(event -> {
            var result = Product.onBlock(event.getEntity(), event.getHand(), event.getHitVec());
            if (result == null) {
                result = Drill.onBlock(event.getEntity(), event.getHand(), event.getPos());
            }
            if (result == null) {
                result = Camouflage.onBlock(event.getEntity(), event.getHand(), event.getPos());
            }
            if (result == null) {
                return false;
            }
            event.setCancellationResult(result);
            return true;
        });
        // Spells have nothing flying that a shield could meet: they are met as they would hurt. True cancels.
        LivingAttackEvent.BUS.addListener((LivingAttackEvent event) ->
                ShieldBlock.wards(event.getEntity(), event.getSource()));
        Network.register();
        TickEvent.ServerTickEvent.Post.BUS.addListener(event -> Camouflage.tick(event.server()));
        ServerStoppedEvent.BUS.addListener(event -> Camouflage.stopped(event.getServer()));
        TickEvent.ServerTickEvent.Post.BUS.addListener(event -> Breathing.tick(event.server()));
        ServerStoppedEvent.BUS.addListener(event -> Breathing.stopped(event.getServer()));
        TickEvent.ServerTickEvent.Post.BUS.addListener(event -> Motion.tick(event.server()));
        ServerStoppedEvent.BUS.addListener(event -> Motion.stopped(event.getServer()));
        // Forge has no aliases: what a world knows under an old id is moved to the new one as it is read.
        MissingMappingsEvent.BUS.addListener(event -> {
            move(event, Registries.BLOCK);
            move(event, Registries.ITEM);
            move(event, Registries.BLOCK_ENTITY_TYPE);
        });
    }

    private static <T> void move(MissingMappingsEvent event,
                                 net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<T>> kind) {
        if (!event.getKey().equals(kind)) {
            return;
        }
        for (MissingMappingsEvent.Mapping<T> missing : event.getMappings(kind, "astranavis")) {
            String path = missing.getKey().getPath();
            String now = Content.FROM_NAVIS.get(path);
            if (now == null && kind.equals(Registries.ITEM)) {
                now = Content.ITEMS_FROM_NAVIS.get(path);
            }
            if (now != null) {
                T target = missing.getRegistry().getValue(Content.id(now));
                if (target != null) {
                    missing.remap(target);
                }
            }
        }
    }
}
