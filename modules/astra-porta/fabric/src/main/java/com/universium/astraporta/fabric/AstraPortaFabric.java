package com.universium.astraporta.fabric;

import com.universium.astraporta.Content;
import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.portals.ImmersivePortalsVision;
import com.universium.astraporta.portals.Views;
import com.universium.astraporta.core.geometry.GateShape;
import com.universium.astraporta.gate.GateRecord;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import com.universium.astraporta.Platform;
import com.universium.astraporta.Registrar;
import com.universium.astraporta.Settings;
import com.universium.astraporta.Setup;
import com.universium.astraporta.ui.GateActionPayload;
import com.universium.astraporta.ui.GateCommand;
import com.universium.astraporta.ui.GateControl;
import com.universium.astraporta.ui.GateViewPayload;
import com.universium.astraporta.world.ExplorationData;
import com.universium.astraporta.world.Finds;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Astra Porta on Fabric. */
public final class AstraPortaFabric implements ModInitializer, Platform {
    /** Registers at once; Fabric keeps the registries open while mods initialise. */
    private static final class Registration implements Registrar {
        @Override
        @SuppressWarnings("unchecked")
        public <R, T extends R> Supplier<T> add(ResourceKey<Registry<R>> registry, String name,
                                                Function<ResourceKey<R>, T> create) {
            Registry<R> target = (Registry<R>) BuiltInRegistries.REGISTRY.getValue(registry.identifier());
            ResourceKey<R> key = ResourceKey.create(registry,
                    Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, name));
            T value = Registry.register(target, key, create.apply(key));
            return () -> value;
        }

        @Override
        public <T extends BlockEntity> BlockEntityType<T> blockEntityType(BiFunction<BlockPos, BlockState, T> factory,
                                                                          Set<Block> blocks) {
            return FabricBlockEntityTypeBuilder.<T>create(factory::apply, blocks.toArray(Block[]::new)).build();
        }

        @Override
        public <T extends net.minecraft.world.inventory.AbstractContainerMenu> net.minecraft.world.inventory.MenuType<T> menuType(
                BiFunction<Integer, net.minecraft.world.entity.player.Inventory, T> factory) {
            return new net.minecraft.world.inventory.MenuType<>(factory::apply,
                    net.minecraft.world.flag.FeatureFlags.VANILLA_SET);
        }

        @Override
        public CreativeModeTab tab(Component title, Supplier<ItemStack> icon, List<Supplier<? extends Item>> items) {
            return FabricCreativeModeTab.builder().title(title).icon(icon)
                    .displayItems((parameters, output) -> items.forEach(entry -> output.accept(entry.get())))
                    .build();
        }
    }

    private static final FabricSettings SETTINGS = new FabricSettings();

    /** For the game tests, which change settings while the server runs. */
    static FabricSettings settingsFile() {
        return SETTINGS;
    }

    @Override
    public void onInitialize() {
        AstraPorta.init(this);
        Setup.register(new Registration());
        BuiltInRegistries.BLOCK.addAlias(Content.SOURCE_WAS, Content.SOURCE_NOW);
        BuiltInRegistries.ITEM.addAlias(Content.SOURCE_WAS, Content.SOURCE_NOW);

        PayloadTypeRegistry.serverboundPlay().register(GateActionPayload.TYPE, GateActionPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GateViewPayload.TYPE, GateViewPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(GateActionPayload.TYPE,
                (payload, context) -> GateControl.act(context.player(), payload));
        PayloadTypeRegistry.serverboundPlay().register(com.universium.astraporta.ui.CoreQueryPayload.TYPE,
                com.universium.astraporta.ui.CoreQueryPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(com.universium.astraporta.ui.CoreStatusPayload.TYPE,
                com.universium.astraporta.ui.CoreStatusPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(com.universium.astraporta.ui.CoreQueryPayload.TYPE,
                (payload, context) -> com.universium.astraporta.item.CoreStatus.query(context.player(), payload));

        ServerLifecycleEvents.SERVER_STARTING.register(server -> SETTINGS.load());
        ServerTickEvents.END_SERVER_TICK.register(AstraPorta::serverTick);
        ServerEntityEvents.ENTITY_LOAD.register(Views::loaded);
        // Fabric announces no placing, only breaking; claim mods guard a place with it.
        com.universium.astraporta.gate.Claims.add((level, pos, player) ->
                net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level,
                        player != null ? player : net.fabricmc.fabric.api.entity.FakePlayer.get(level), pos,
                        level.getBlockState(pos), level.getBlockEntity(pos)));
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) ->
                com.universium.astraporta.item.CoreItem.protect(entity));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> Views.stopped());
        ServerLifecycleEvents.SERVER_STOPPING.register(AstraPorta::serverStopping);
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registries, selection) -> GateCommand.register(dispatcher));

        ExplorationData.listeners(ResourceLoader.get(PackType.SERVER_DATA)::registerReloadListener);
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            var pool = Finds.pool(key.identifier());
            if (pool != null) {
                table.withPool(pool);
            }
        });
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> table.unwrapKey()
                .ifPresent(key -> Finds.dig(key.identifier(), context.getRandom(), drops)));

        FabricPorts.register();
    }

    @Override
    public String loaderName() {
        return "Fabric";
    }

    @Override
    public Settings settings() {
        return SETTINGS.get();
    }

    @Override
    public boolean isRealPlayer(ServerPlayer player) {
        return !(player instanceof FakePlayer);
    }

    @Override
    public boolean viewsAvailable() {
        return FabricLoader.getInstance().isModLoaded(Views.LIBRARY);
    }

    @Override
    public boolean openView(MinecraftServer server, GateRecord from, GateShape fromShape, GateRecord to,
                            GateShape toShape) {
        return SETTINGS.vision() && FabricLoader.getInstance().isModLoaded(Views.LIBRARY)
                && ImmersivePortalsVision.open(server, from, fromShape, to, toShape);
    }

    @Override
    public void closeView(MinecraftServer server, GateRecord from, GateShape fromShape) {
        Views.close(server, from);
    }

    @Override
    public void send(ServerPlayer player, CustomPacketPayload payload) {
        // A fake player or a test player has no client that could read it.
        if (ServerPlayNetworking.canSend(player, payload.type())) {
            ServerPlayNetworking.send(player, payload);
        }
    }
}
