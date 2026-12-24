package com.universium.astranavis.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** A part of a ship. What it does comes from the data file with its name. */
public class ModuleBlock extends Block {
    /** How a placed module is turned. */
    public enum Aim {
        /** Always upwards. */
        UP,
        /** The way the player looks, such as the way an engine pushes. */
        LOOK,
        /** The way the player looks, level: the front of a ship. */
        AHEAD
    }

    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;

    private final Aim aim;

    public ModuleBlock(Properties properties, Aim aim) {
        super(properties);
        this.aim = aim;
        registerDefaultState(stateDefinition.any().setValue(FACING, aim == Aim.UP ? Direction.UP : Direction.SOUTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, switch (aim) {
            case UP -> Direction.UP;
            case LOOK -> context.getNearestLookingDirection();
            case AHEAD -> context.getHorizontalDirection();
        });
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
