package com.universium.astraporta;

import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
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

/** How a mod loader puts things into the registries. */
public interface Registrar {
    /** The supplier answers once the loader has registered the thing. */
    <R, T extends R> Supplier<T> add(ResourceKey<Registry<R>> registry, String name,
                                     Function<ResourceKey<R>, T> create);

    /** Vanilla keeps the constructor to itself; every loader has its own way to it. */
    <T extends BlockEntity> BlockEntityType<T> blockEntityType(BiFunction<BlockPos, BlockState, T> factory,
                                                               Set<Block> blocks);

    /** The type of a menu that needs nothing but its number and the player's inventory. */
    <T extends net.minecraft.world.inventory.AbstractContainerMenu> net.minecraft.world.inventory.MenuType<T> menuType(
            BiFunction<Integer, net.minecraft.world.entity.player.Inventory, T> factory);

    /** Vanilla lets only itself fill a tab; the loaders open that up. */
    CreativeModeTab tab(Component title, Supplier<ItemStack> icon, List<Supplier<? extends Item>> items);
}
