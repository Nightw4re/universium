package com.universium.astrafabrica.motion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Stands in a client's level for a block that is drawn spinning, so that it is not drawn twice. It is never in the
 * world of a server. It is in the way and picked out as the block it stands for.
 */
public class SpinningBlock extends Block {
    public SpinningBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        BlockState real = Spinning.hidden(level, pos);
        return real == null ? Shapes.block() : real.getShape(level, pos, context);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        BlockState real = Spinning.hidden(level, pos);
        return real == null ? Shapes.block() : real.getCollisionShape(level, pos, context);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        BlockState real = Spinning.hidden(level, pos);
        return real == null ? super.getDestroyProgress(state, player, level, pos)
                : real.getDestroyProgress(player, level, pos);
    }
}
