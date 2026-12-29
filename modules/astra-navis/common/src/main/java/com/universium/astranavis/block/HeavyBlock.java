package com.universium.astranavis.block;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A heavy module of earlier versions. It is now the plain one with a card of the third tier, and turns into that
 * wherever it is met, so that what was built keeps flying as it did.
 */
public class HeavyBlock extends ModuleBlock {
    /** The tier of strength that is what a heavy module was. */
    public static final int TIER = 3;

    private final Supplier<Block> plain;

    public HeavyBlock(Properties properties, Aim aim, Supplier<Block> plain) {
        super(properties, aim);
        this.plain = plain;
    }

    public BlockState upgraded(BlockState state) {
        return plain.get().defaultBlockState().setValue(FACING, state.getValue(FACING))
                .setValue(UpgradeBlock.STRENGTH, TIER);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean movedByPiston) {
        if (!level.isClientSide()) {
            level.setBlock(pos, upgraded(state), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.setBlock(pos, upgraded(state), Block.UPDATE_ALL);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide()) {
            level.setBlock(pos, upgraded(state), Block.UPDATE_ALL);
        }
        return InteractionResult.SUCCESS;
    }
}
