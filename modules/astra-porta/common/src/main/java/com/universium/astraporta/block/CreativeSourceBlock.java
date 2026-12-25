package com.universium.astraporta.block;

import com.universium.astraporta.gate.EnergyIntake;
import com.universium.astraporta.gate.GateRecord;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Endless energy for testing, from the creative inventory only. It fills every gate whose Core or Portal Interface it
 * touches, at most by the input of the gate per tick. It is not a generator for other mods.
 */
public class CreativeSourceBlock extends Block {
    public CreativeSourceBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean movedByPiston) {
        if (!level.isClientSide()) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, 1);
        for (Direction side : Direction.values()) {
            feed(level, pos.relative(side));
        }
    }

    private static void feed(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return;
        }
        Supplier<@Nullable GateRecord> gate;
        if (level.getBlockEntity(pos) instanceof CoreEntity core) {
            gate = core::bound;
        } else if (level.getBlockState(pos).getBlock() instanceof InterfaceBlock) {
            gate = () -> InterfaceBlock.gate(level, pos);
        } else {
            return;
        }
        EnergyIntake intake = EnergyIntake.find(level.getServer(), gate);
        if (intake != null && intake.insert(Long.MAX_VALUE) > 0) {
            intake.commit();
        }
    }
}
