package com.universium.astrafabrica.motion;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Stands where a hidden group went in. The controller remembers the block that was here and draws it, with the edge of
 * the group on it. Breaking it loses nothing: closing puts the block back.
 */
public class FoldedBlock extends Block {
    public FoldedBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }
}
