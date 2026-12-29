package com.universium.astrafabrica.fabric;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import com.universium.astrafabrica.machine.MachineBlockEntity;
import com.universium.astrafabrica.api.PlayerProperties;
import com.universium.astrafabrica.Product;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.server.level.ServerPlayer;
import com.universium.astrafabrica.tech.TechnologyCard;
import com.universium.astrafabrica.Source;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import com.universium.astrafabrica.camo.Camouflage;
import com.universium.astrafabrica.api.Outlines;
import com.universium.astrafabrica.camo.CamoLooks;
import com.universium.astrafabrica.outline.ShownOutline;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import com.universium.astrafabrica.shield.ShieldBlock;
import com.universium.astrafabrica.motion.Claims;
import com.universium.astrafabrica.motion.Motion;
import com.universium.astrafabrica.drill.Drill;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.world.InteractionResult;
import team.reborn.energy.api.EnergyStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import com.universium.astrafabrica.block.CreativeSourceBlock;
import com.universium.astrafabrica.AstraFabrica;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.Registrar;
import com.universium.astrafabrica.Setup;
import com.universium.astrafabrica.SyncedRecipes;
import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;
import com.universium.astrafabrica.air.Breathing;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class AstraFabricaFabric implements ModInitializer {
    /** Registers at once, as Fabric does. */
    private static final class Registration implements Registrar {
        @Override
        @SuppressWarnings("unchecked")
        public <R, T extends R> Supplier<T> add(ResourceKey<Registry<R>> registry, String name,
                                                Function<ResourceKey<R>, T> create) {
            Registry<R> target = (Registry<R>) BuiltInRegistries.REGISTRY.getValue(registry.identifier());
            ResourceKey<R> key = ResourceKey.create(registry,
                    net.minecraft.resources.Identifier.fromNamespaceAndPath(AstraFabrica.MOD_ID, name));
            T value = Registry.register(target, key, create.apply(key));
            return () -> value;
        }

        @Override
        public CreativeModeTab tab(Component title, Supplier<ItemStack> icon, List<Supplier<? extends Item>> items) {
            return FabricCreativeModeTab.builder().title(title).icon(icon)
                    .displayItems((parameters, output) -> items.forEach(entry -> TechnologyCard.listed(entry.get()).forEach(output::accept)))
                    .build();
        }
    }

    @Override
    public void onInitialize() {
        Setup.register(new Registration());
        // A client is told the recipes of the machines, for a recipe viewer.
        SyncedRecipes.serializers().forEach(RecipeSynchronization::synchronizeRecipeSerializer);
        // NeoForge and Forge read the same from their biome_modifier files.
        for (String ore : new String[] {"ferrite", "trinium"}) {
            BiomeModifications.addFeature(
                    BiomeSelectors.tag(TagKey.create(Registries.BIOME, Content.id("has_" + ore + "_ore"))),
                    GenerationStep.Decoration.UNDERGROUND_ORES,
                    ResourceKey.create(Registries.PLACED_FEATURE, Content.id("ore_" + ore)));
        }
        for (Source source : Source.values()) {
            BiomeModifications.addFeature(
                    BiomeSelectors.tag(TagKey.create(Registries.BIOME, Content.id("has_" + source.key))),
                    source.form == Source.Form.REGROWS ? GenerationStep.Decoration.VEGETAL_DECORATION
                            : GenerationStep.Decoration.UNDERGROUND_ORES,
                    ResourceKey.create(Registries.PLACED_FEATURE, Content.id("source_" + source.key)));
        }
        EnergyPort.register();
        TankPort.register();
        Claims.loader = new FabricClaims();
        MachineBlockEntity.pipes = (level, pos, side, stack) -> {
            var storage = ItemStorage.SIDED.find(level, pos, side);
            if (storage == null) {
                return 0;
            }
            try (Transaction transaction = Transaction.openOuter()) {
                int moved = (int) storage.insert(ItemVariant.of(stack), stack.getCount(), transaction);
                transaction.commit();
                return moved;
            }
        };
        MachineBlockEntity.pours = (level, pos, side, fluid, amount) -> {
            var storage = FluidStorage.SIDED.find(level, pos, side);
            if (storage == null) {
                return 0;
            }
            long droplets = FluidConstants.BUCKET / 1000;
            try (Transaction transaction = Transaction.openOuter()) {
                long moved = storage.insert(FluidVariant.of(fluid), amount * droplets, transaction);
                // Only whole thousandths leave the machine.
                if (moved % droplets != 0) {
                    return 0;
                }
                transaction.commit();
                return (int) (moved / droplets);
            }
        };
        ServerLifecycleEvents.SERVER_STARTED.register(PlayerProperties::read);
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> PlayerProperties.read(server));
        UseItemCallback.EVENT.register((player, level, hand) -> player instanceof ServerPlayer server
                && Product.refused(server, player.getItemInHand(hand)) ? InteractionResult.FAIL : InteractionResult.PASS);
        CreativeSourceBlock.feed = (level, pos, side, most) -> {
            EnergyStorage energy = EnergyStorage.SIDED.find(level, pos, side);
            if (energy != null && energy.supportsInsertion()) {
                try (Transaction transaction = Transaction.openOuter()) {
                    long taken = energy.insert(most, transaction);
                    transaction.commit();
                    return taken;
                }
            }
            return 0;
        };
        Content.FROM_NAVIS.forEach((old, now) -> {
            BuiltInRegistries.BLOCK.addAlias(Content.navisId(old), Content.id(now));
            BuiltInRegistries.ITEM.addAlias(Content.navisId(old), Content.id(now));
        });
        BuiltInRegistries.BLOCK_ENTITY_TYPE.addAlias(Content.navisId("energy_interface"), Content.id("energy_interface"));
        BuiltInRegistries.BLOCK_ENTITY_TYPE.addAlias(Content.navisId("ammunition_store"), Content.id("ammunition_store"));
        Content.ITEMS_FROM_NAVIS.forEach((old, now) ->
                BuiltInRegistries.ITEM.addAlias(Content.navisId(old), Content.id(now)));
        // Spells have nothing flying that a shield could meet: they are met as they would hurt.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !ShieldBlock.wards(victim, source));
        PayloadTypeRegistry.clientboundPlay().register(CamoLooks.TYPE, CamoLooks.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ShownOutline.TYPE, ShownOutline.CODEC);
        Outlines.network((player, message) -> {
            if (ServerPlayNetworking.canSend(player, ShownOutline.TYPE)) {
                ServerPlayNetworking.send(player, message);
            }
        });
        Camouflage.network((player, message) -> {
            if (!ServerPlayNetworking.canSend(player, CamoLooks.TYPE)) {
                return false;
            }
            ServerPlayNetworking.send(player, message);
            return true;
        });
        ServerTickEvents.END_SERVER_TICK.register(Camouflage::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(Camouflage::stopped);
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            InteractionResult result = Product.onBlock(player, hand, hit);
            if (result == null) {
                result = Drill.onBlock(player, hand, hit.getBlockPos());
            }
            if (result == null) {
                result = Camouflage.onBlock(player, hand, hit.getBlockPos());
            }
            return result == null ? InteractionResult.PASS : result;
        });
        ServerTickEvents.END_SERVER_TICK.register(Breathing::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(Breathing::stopped);
        ServerTickEvents.END_SERVER_TICK.register(Motion::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(Motion::stopped);
    }
}
