package com.universium.astranavis.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Keeps energy for a flying ship. What the ship has left when it is set down stays in the block, in steps of
 * {@link #STEP}; a mined block is empty.
 */
public class PowerBankBlock extends ModuleBlock {
    /** The steps of charge a full bank holds, and the FE of one step. */
    public static final int STEPS = 64;
    public static final int STEP = 500_000;
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, STEPS);

    public PowerBankBlock(Properties properties) {
        super(properties, Aim.UP);
        registerDefaultState(defaultBlockState().setValue(CHARGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CHARGE);
    }
}
