package com.universium.astraporta.forge;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Registrar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

/** Registers through the deferred registers of Forge. */
final class Registration implements Registrar {
    private final Map<ResourceKey<?>, DeferredRegister<?>> registers = new LinkedHashMap<>();

    void register(BusGroup modBus) {
        registers.values().forEach(register -> register.register(modBus));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <R, T extends R> Supplier<T> add(ResourceKey<Registry<R>> registry, String name,
                                            Function<ResourceKey<R>, T> create) {
        DeferredRegister<R> register = (DeferredRegister<R>) registers.computeIfAbsent(registry,
                key -> DeferredRegister.create(registry, AstraPorta.MOD_ID));
        ResourceKey<R> key = register.key(name);
        var holder = register.register(name, () -> create.apply(key));
        return holder::get;
    }

    @Override
    public <T extends BlockEntity> BlockEntityType<T> blockEntityType(BiFunction<BlockPos, BlockState, T> factory,
                                                                      Set<Block> blocks) {
        return new BlockEntityType<>(factory::apply, blocks);
    }

    @Override
    public <T extends net.minecraft.world.inventory.AbstractContainerMenu> net.minecraft.world.inventory.MenuType<T> menuType(
            BiFunction<Integer, net.minecraft.world.entity.player.Inventory, T> factory) {
        return net.minecraftforge.common.extensions.IForgeMenuType.create((id, inventory, data) -> factory.apply(id, inventory));
    }

    @Override
    public CreativeModeTab tab(Component title, Supplier<ItemStack> icon, List<Supplier<? extends Item>> items) {
        return CreativeModeTab.builder().title(title).icon(icon)
                .displayItems((parameters, output) -> items.forEach(entry -> output.accept(entry.get())))
                .build();
    }
}
