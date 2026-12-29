package com.universium.astranavis.block;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/**
 * Grows crystals on its sides as budding amethyst does: now and then one side gets a bud, or what stands on it gets one
 * stage larger.
 */
public class BuddingCrystalBlock extends Block {
    /** One random tick in this many grows something. */
    private static final int CHANCE = 5;

    /** The stages from the small bud to the grown crystal. */
    private final List<Supplier<Block>> stages;

    public BuddingCrystalBlock(Properties properties, List<Supplier<Block>> stages) {
        super(properties);
        this.stages = stages;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(CHANCE) != 0) {
            return;
        }
        Direction side = Direction.values()[random.nextInt(Direction.values().length)];
        BlockPos at = pos.relative(side);
        BlockState there = level.getBlockState(at);
        boolean water = there.getFluidState().is(Fluids.WATER);
        Block next = null;
        if (there.isAir() || water && there.getFluidState().isSource() && there.is(net.minecraft.world.level.block.Blocks.WATER)) {
            next = stages.get(0).get();
        } else {
            for (int stage = 0; stage + 1 < stages.size(); stage++) {
                if (there.is(stages.get(stage).get()) && there.getValue(AmethystClusterBlock.FACING) == side) {
                    next = stages.get(stage + 1).get();
                }
            }
        }
        if (next != null) {
            level.setBlockAndUpdate(at, next.defaultBlockState()
                    .setValue(AmethystClusterBlock.FACING, side)
                    .setValue(AmethystClusterBlock.WATERLOGGED, water));
        }
    }
}
