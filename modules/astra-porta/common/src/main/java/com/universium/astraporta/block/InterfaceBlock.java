package com.universium.astraporta.block;

import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.GateRegistry;
import com.universium.astraporta.gate.Gates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import org.jspecify.annotations.Nullable;

/**
 * The optional connector in a gate. It takes energy for the gate, gives a redstone signal while the gate is connected,
 * and a redstone pulse into it closes the connection from the origin side.
 */
public class InterfaceBlock extends GateBlock {
    public static final BooleanProperty POWERED = BooleanProperty.create("powered");

    public InterfaceBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(POWERED);
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(ACTIVE) ? 15 : 0;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                   @Nullable Orientation orientation, boolean movedByPiston) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        boolean powered = level.hasNeighborSignal(pos);
        if (powered == state.getValue(POWERED)) {
            return;
        }
        level.setBlock(pos, state.setValue(POWERED, powered), 2);
        // Its own output must not count as a command.
        if (powered && !state.getValue(ACTIVE)) {
            return;
        }
        GateRecord gate = powered ? gate(server, pos) : null;
        if (gate != null) {
            var connections = GateRegistry.get(server.getServer()).connections(server.getServer());
            var session = connections.session(gate.id);
            if (session != null && session.origin.equals(gate.id)) {
                connections.close(gate);
            }
        }
    }

    /** The gate this interface is part of; it looks at the Cores near it. */
    public static @Nullable GateRecord gate(ServerLevel level, BlockPos pos) {
        String dimension = level.dimension().identifier().toString();
        for (GateRecord gate : GateRegistry.get(level.getServer()).all()) {
            if (gate.state() == GateRecord.State.PLACED && gate.dimension().equals(dimension)
                    && gate.pos().distSqr(pos) <= 128 * 128 && level.isLoaded(gate.pos())) {
                var scan = Gates.scan(level, gate.pos());
                if (scan.shape() != null && scan.shape().interfaces().contains(Gates.pos(pos))) {
                    return gate;
                }
            }
        }
        return null;
    }
}
