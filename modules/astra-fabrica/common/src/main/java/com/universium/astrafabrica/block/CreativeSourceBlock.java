package com.universium.astrafabrica.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.Orientation;
import org.jspecify.annotations.Nullable;

/**
 * Endless power for creative mode. Air holders and ships that touch it simply have power; every tick it also fills what
 * takes power of the loader beside it, such as machines of other mods.
 */
public class CreativeSourceBlock extends FacingBlock {
    /**
     * Puts into a side of the block at a place as much as it takes of {@code most} and returns how much that was; each
     * loader sets its own.
     */
    @FunctionalInterface
    public interface Feed {
        long push(ServerLevel level, BlockPos pos, Direction side, long most);
    }

    public static Feed feed;

    public CreativeSourceBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        start(level, pos);
    }

    /** Also how a source that was placed before it fed anything starts. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                   @Nullable Orientation orientation, boolean moved) {
        start(level, pos);
    }

    private void start(Level level, BlockPos pos) {
        if (!level.isClientSide()) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, 1);
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            if (level.isLoaded(beside)) {
                feed.push(level, beside, side.getOpposite(), Long.MAX_VALUE);
            }
        }
    }
}
