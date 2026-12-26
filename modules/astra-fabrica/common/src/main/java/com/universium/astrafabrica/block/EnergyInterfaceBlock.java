package com.universium.astrafabrica.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Where power comes in, for air holders and for ships: generators and cables of other mods feed it. It makes none itself. */
public class EnergyInterfaceBlock extends FacingBlock implements EntityBlock {
    public EnergyInterfaceBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnergyInterfaceBlockEntity(pos, state);
    }
}
