package com.universium.additum;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Keeps the placed item, with its definition, enchantments and damage. */
final class PlacedBlockEntity extends BlockEntity {
    private ItemStack stack = ItemStack.EMPTY;
    /** For the client: the entity it shows, and the definition that one was made for. */
    Object standIn;
    Object standInFor;

    PlacedBlockEntity(BlockPos pos, BlockState state) {
        super(AdditumMod.PLACED.get(), pos, state);
    }

    void hold(ItemStack placed) {
        stack = placed;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    ItemStack stack() {
        return stack;
    }

    /** Null when the definition is unknown, for example after it was removed. The item itself is kept. */
    Definitions.Def definition() {
        return GenericItem.definition(definitions(), stack);
    }

    Definitions definitions() {
        return Definitions.of(level != null && level.isClientSide());
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!stack.isEmpty()) output.store("item", ItemStack.CODEC, stack);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        stack = input.read("item", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }

    /** Clients need the item to know what to draw. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Covers every way the block can disappear: mining, explosions, commands. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !stack.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
            stack = ItemStack.EMPTY;
        }
    }
}
