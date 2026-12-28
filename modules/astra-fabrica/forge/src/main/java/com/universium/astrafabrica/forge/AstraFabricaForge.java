package com.universium.astrafabrica.forge;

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
            var result = Drill.onBlock(event.getEntity(), event.getHand(), event.getPos());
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
