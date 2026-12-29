package com.universium.astrafabrica.block;

import org.jspecify.annotations.Nullable;
import com.universium.astrafabrica.stellar.StellarGeneratorBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import com.universium.astrafabrica.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * What an energy interface was given and has not passed on yet, in the energy unit of the loader (FE and the like).
 * A flying ship of Astra Navis empties it into its store every tick, so how fast it charges depends only on the source.
 */
public class EnergyInterfaceBlockEntity extends BlockEntity implements EnergyStore {
    /** External units that make one unit of ship energy. */
    public static final int PER_SHIP_UNIT = 10;
    public static final long CAPACITY = 100_000;

    /** What a side set to give passes on in a tick, as the assignment says to begin with. */
    public static final long GIVE = 8192;

    /** How a side passes energy: in as before, out, or not at all. */
    public enum Way {
        IN, OUT, OFF
    }

    private long stored;
    /** Two bits a side. */
    private int ways;

    public EnergyInterfaceBlockEntity(BlockPos pos, BlockState state) {
        this(Content.energyInterface.get(), pos, state);
    }

    protected EnergyInterfaceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public Way way(Direction side) {
        return Way.values()[ways >> 2 * side.ordinal() & 3];
    }

    public void way(Direction side, Way way) {
        ways = ways & ~(3 << 2 * side.ordinal()) | way.ordinal() << 2 * side.ordinal();
        setChanged();
    }

    @Override
    public boolean accepts(@Nullable Direction side) {
        return side == null || way(side) == Way.IN;
    }

    @Override
    public boolean gives(@Nullable Direction side) {
        return side != null && way(side) == Way.OUT;
    }

    /** Passes on through the sides set to give. */
    void pass() {
        for (Direction side : Direction.values()) {
            BlockPos beside = worldPosition.relative(side);
            if (stored() > 0 && way(side) == Way.OUT && level.isLoaded(beside)) {
                store(stored() - CreativeSourceBlock.feed.push((ServerLevel) level, beside, side.getOpposite(),
                        Math.min(stored(), GIVE)));
            }
        }
    }

    @Override
    public long capacity() {
        return CAPACITY;
    }

    public long stored() {
        return stored;
    }

    /** Sets what is kept, within what fits. Also how a loader takes back an insert that was not committed. */
    public void store(long amount) {
        stored = Math.clamp(amount, 0, capacity());
        setChanged();
    }

    /** Takes in as much of {@code amount} as fits and returns that. */
    public long insert(long amount) {
        long taken = Math.clamp(amount, 0, capacity() - stored);
        if (taken > 0) {
            store(stored + taken);
        }
        return taken;
    }

    /** Gives what a generator keeps to whatever stands beside it and takes power. */
    protected void give() {
        for (Direction side : Direction.values()) {
            if (stored() == 0) {
                return;
            }
            BlockPos beside = worldPosition.relative(side);
            // Two generators would only hand the same energy to and fro.
            if (level.isLoaded(beside) && !(level.getBlockEntity(beside) instanceof ThermalDynamoBlockEntity)
                    && !(level.getBlockEntity(beside) instanceof StellarGeneratorBlockEntity)) {
                store(stored() - CreativeSourceBlock.feed.push((ServerLevel) level, beside,
                        side.getOpposite(), stored()));
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        stored = input.getLongOr("energy", 0);
        ways = input.getIntOr("ways", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("energy", stored);
        output.putInt("ways", ways);
    }
}
