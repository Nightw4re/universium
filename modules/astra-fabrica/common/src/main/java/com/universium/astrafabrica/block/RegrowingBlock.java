package com.universium.astrafabrica.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.Supplier;

/** Picked by hand, it stays where it is and has something to give again twenty minutes later. */
public class RegrowingBlock extends Block {
    public static final BooleanProperty RIPE = BooleanProperty.create("ripe");
    public static final int AGAIN = 20 * 60 * 20;
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 13, 14);

    private final Supplier<Item> gives;

    public RegrowingBlock(Supplier<Item> gives, Properties properties) {
        super(properties);
        this.gives = gives;
        registerDefaultState(stateDefinition.any().setValue(RIPE, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RIPE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!state.getValue(RIPE) || !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            popResource(level, pos, new ItemStack(gives.get()));
            level.setBlockAndUpdate(pos, state.setValue(RIPE, false));
            level.scheduleTick(pos, this, AGAIN);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.setBlockAndUpdate(pos, state.setValue(RIPE, true));
    }
}
