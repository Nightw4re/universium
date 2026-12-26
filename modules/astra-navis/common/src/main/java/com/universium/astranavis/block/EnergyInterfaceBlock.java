package com.universium.astranavis.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Where a ship takes energy from: generators and cables of other mods feed it. It makes none itself. */
public class EnergyInterfaceBlock extends ModuleBlock implements EntityBlock {
    public EnergyInterfaceBlock(Properties properties) {
        super(properties, Aim.UP);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnergyInterfaceBlockEntity(pos, state);
    }
}
