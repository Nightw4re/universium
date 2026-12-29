package com.universium.astrafabrica.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

import java.util.List;
import java.util.function.Supplier;

/**
 * Grows its crystal on every side that is free, as budding amethyst does, and never wears out. It comes away whole with
 * Silk Touch and is made by nothing, so a crystal farm is what was found and carried home.
 */
public class BuddingBlock extends Block {
    /** One random tick in this many does something, as for amethyst. */
    public static final int CHANCE = 5;

    private final List<Supplier<Block>> stages;

    /** @param stages the three buds and the cluster, smallest first */
    public BuddingBlock(List<Supplier<Block>> stages, Properties properties) {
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
        boolean water = there.getFluidState().is(Fluids.WATER) && there.getFluidState().isSource();
        Block next = null;
        if (there.isAir() || there.is(Blocks.WATER) && water) {
            next = stages.get(0).get();
        } else {
            for (int stage = 0; stage + 1 < stages.size(); stage++) {
                if (there.is(stages.get(stage).get()) && there.getValue(AmethystClusterBlock.FACING) == side) {
                    next = stages.get(stage + 1).get();
                }
            }
        }
        if (next != null) {
            level.setBlockAndUpdate(at, next.defaultBlockState().setValue(AmethystClusterBlock.FACING, side)
                    .setValue(AmethystClusterBlock.WATERLOGGED, water));
        }
    }
}
