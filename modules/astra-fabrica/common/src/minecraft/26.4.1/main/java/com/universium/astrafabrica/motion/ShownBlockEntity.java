package com.universium.astrafabrica.motion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** A block entity that tells clients some of what it holds; the game asks for it differently in each version. */
abstract class ShownBlockEntity extends BlockEntity {
    ShownBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** What clients are told. */
    abstract CompoundTag shown();

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return shown();
    }
}
