package com.universium.astranavis.block;

import com.universium.astranavis.air.Breathing;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * An oxygen generator or a containment shield. Standing in the world it works while a reactor touches it, and looks
 * after its air every two seconds.
 */
public class AirBlock extends ModuleBlock {
    public static final int PERIOD = 40;

    public AirBlock(Properties properties) {
        super(properties, Aim.UP);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        if (!level.isClientSide()) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Breathing.of(level.getServer()).look(level, pos, state);
        level.scheduleTick(pos, this, PERIOD);
    }
}
