package com.universium.astrafabrica.block;

import com.universium.astrafabrica.air.Breathing;
import com.universium.astrafabrica.air.Signal;
import com.universium.astrafabrica.screen.DeviceMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * An oxygen generator or a containment shield. Standing in the world it works while power reaches it and redstone lets
 * it, and looks after its air every two seconds. A use with an empty hand opens its window.
 */
public class AirBlock extends FacingBlock {
    public static final int PERIOD = 40;

    public AirBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(Signal.PROPERTY, Signal.STOPS));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(Signal.PROPERTY);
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

    /** A signal is followed at once, not only at the next look. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                   @Nullable Orientation orientation, boolean moved) {
        if (level instanceof ServerLevel server) {
            Breathing breathing = Breathing.of(server.getServer());
            boolean works = state.getValue(Signal.PROPERTY).works(server.hasNeighborSignal(pos));
            if (works != breathing.holds(server, pos)) {
                breathing.look(server, pos, state);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer one) {
            DeviceMenu.open(one, (ServerLevel) level, pos, this);
        }
        return InteractionResult.SUCCESS;
    }
}
