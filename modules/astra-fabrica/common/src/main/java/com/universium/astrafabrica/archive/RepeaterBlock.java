package com.universium.astrafabrica.archive;

import com.universium.astrafabrica.block.FacingBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class RepeaterBlock extends FacingBlock implements EntityBlock {
    public RepeaterBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RepeaterBlockEntity(pos, state);
    }
}
